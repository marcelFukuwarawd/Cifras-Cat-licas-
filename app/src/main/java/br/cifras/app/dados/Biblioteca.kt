package br.cifras.app.dados

import br.cifras.nucleo.Convite
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import br.cifras.nucleo.Extratores
import br.cifras.nucleo.LeitorCifra
import br.cifras.nucleo.MontadorPdf
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

sealed interface Andamento {
    data object Parado : Andamento
    data object Atualizando : Andamento
    data class Falhou(val mensagem: String) : Andamento
}

/**
 * Acesso à pasta do Drive. Nenhuma letra ou cifra é gravada no aparelho: o arquivo guarda só a lista
 * de nomes (para a tela inicial abrir na hora) e o que é do usuário, como playlists e tons escolhidos.
 * [pastaInicial] é a pasta usada enquanto a pessoa não escolher outra.
 * [trocas] diz o código novo da pasta e de cada música quando elas mudam de lugar.
 */
class Biblioteca(private val contexto: Context, private val drive: Drive = Drive(), pastaInicial: String? = null, trocas: Map<String, String> = emptyMap(), val leituras: LeiturasOnline = LeiturasOnline()) {
    val calendario = CalendarioLiturgico(contexto)
    private val arqLista = File(contexto.filesDir, "lista.json")
    private val arqPessoal = File(contexto.filesDir, "pessoal.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gravacao = Mutex()
    private val atualizacao = Mutex()

    private val _musicas = MutableStateFlow(ler<List<Musica>>(arqLista) ?: emptyList())
    val musicas: StateFlow<List<Musica>> = _musicas
    private val _pessoal = MutableStateFlow((ler<Pessoal>(arqPessoal) ?: Pessoal()).let { it.copy(pasta = it.pasta ?: pastaInicial) })
    val pessoal: StateFlow<Pessoal> = _pessoal
    private val _andamento = MutableStateFlow<Andamento>(Andamento.Parado)
    val andamento: StateFlow<Andamento> = _andamento

    /** Últimas músicas abertas, só em memória, para ir e voltar numa playlist sem esperar. */
    private val abertas = object : LinkedHashMap<String, Conteudo>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Conteudo>) = size > 6
    }

    init {
        if (trocas.isNotEmpty() && !_pessoal.value.trocou) {
            _musicas.update { l -> l.map { it.copy(id = trocas[it.id] ?: it.id) } }
            _pessoal.update { it.trocar(trocas) }
            gravar(arqLista, json.encodeToString(_musicas.value))
            gravar(arqPessoal, json.encodeToString(_pessoal.value))
        }
    }

    private inline fun <reified T> ler(f: File): T? = runCatching { if (f.exists()) json.decodeFromString<T>(f.readText()) else null }.getOrNull()

    /** Grava por arquivo temporário: uma queda no meio não perde o que já existia. */
    private fun gravar(f: File, conteudo: String) {
        val tmp = File(f.path + ".tmp")
        tmp.writeText(conteudo)
        if (!tmp.renameTo(f)) { f.writeText(conteudo); tmp.delete() }
    }

    fun mudar(alteracao: (Pessoal) -> Pessoal) {
        _pessoal.update(alteracao)
        escopo.launch { gravacao.withLock { gravar(arqPessoal, json.encodeToString(_pessoal.value)) } }
    }

    /** Põe ou tira uma classificação da música. */
    fun classificar(musica: String, classe: Classe) = mudar { p ->
        val prontas = _musicas.value.find { it.id == musica }?.sugeridas.orEmpty()
        val atuais = p.classes[musica] ?: prontas
        val novas = if (classe in atuais) atuais - classe else atuais + classe
        p.copy(classes = if (novas == prontas) p.classes - musica else p.classes + (musica to novas))
    }

    fun criarPlaylist(nome: String, comMusica: String? = null): String {
        val p = Playlist(UUID.randomUUID().toString(), nome.trim(), listOfNotNull(comMusica))
        mudar { it.copy(playlists = it.playlists + p) }
        return p.id
    }

    /** Guarda como playlist nova a que outra pessoa mandou, com os tons dela, e devolve o código. Músicas que não estão na pasta ficam de fora. */
    fun receber(c: Convite): String {
        val tem = _musicas.value.map { it.id }.toSet()
        val dela = c.musicas.filter { it.first in tem }
        val nomes = pessoal.value.playlists.map { it.nome }
        val nome = if (c.nome !in nomes) c.nome else generateSequence(2) { it + 1 }.map { "${c.nome} ($it)" }.first { it !in nomes }
        val id = criarPlaylist(nome)
        mudar { p -> p.copy(tons = p.tons - dela.map { it.first }.toSet() + dela.filter { it.second != 0 }) }
        mudarPlaylist(id) { it.copy(musicas = dela.map { m -> m.first }) }
        return id
    }

    fun mudarPlaylist(id: String, alteracao: (Playlist) -> Playlist) =
        mudar { p -> p.copy(playlists = p.playlists.map { if (it.id == id) alteracao(it) else it }) }

    fun apagarPlaylist(id: String) = mudar { p -> p.copy(playlists = p.playlists.filter { it.id != id }) }

    /** Confere a pasta antes de guardá-la; lança [ErroDrive] se não servir. */
    suspend fun conectar(pasta: String) {
        receber(drive.listar(pasta))
        mudar { it.copy(pasta = pasta) }
    }

    fun atualizarEmSegundoPlano() { escopo.launch { atualizar() } }

    /** Relê a lista da pasta: músicas novas aparecem, as apagadas somem. */
    suspend fun atualizar() {
        val pasta = _pessoal.value.pasta ?: return
        if (!atualizacao.tryLock()) return
        _andamento.value = Andamento.Atualizando
        try {
            receber(drive.listar(pasta))
            _andamento.value = Andamento.Parado
        } catch (e: CancellationException) {
            _andamento.value = Andamento.Parado
            throw e
        } catch (e: ErroDrive) {
            _andamento.value = Andamento.Falhou(e.message!!)
        } catch (e: Exception) {
            _andamento.value = Andamento.Falhou("Sem conexão com o Google Drive. É preciso internet para abrir as músicas.")
        } finally {
            atualizacao.unlock()
        }
    }

    private fun receber(lista: List<Musica>) {
        // Uma lista vazia é quase sempre engano; não limpa a tela por causa dela.
        if (lista.isEmpty()) throw ErroDrive("Não encontrei músicas em formato de texto nessa pasta.")
        _musicas.value = lista
        // O Google informa só o dia da edição: relê do Drive o que for aberto daqui em diante.
        synchronized(abertas) { abertas.clear() }
        gravar(arqLista, json.encodeToString(lista))
    }

    fun dispensarAviso() { _andamento.update { if (it is Andamento.Falhou) Andamento.Parado else it } }

    /** Busca o arquivo no Drive e monta a cifra. */
    suspend fun abrir(m: Musica): Conteudo {
        synchronized(abertas) { abertas[m.id] }?.let { return it }
        val dados = drive.baixar(m)
        val conteudo = withContext(Dispatchers.Default) {
            val ehPdf = dados.size > 4 && String(dados, 0, 4, Charsets.ISO_8859_1) == "%PDF"
            val texto = if (ehPdf) textoDoPdf(dados) else Extratores.extrair(m.nome, dados)
            val escaneado = ehPdf && texto.count { it.isLetter() } < 20
            Conteudo(LeitorCifra.ler(texto, m.titulo), if (escaneado) desenharPaginas(dados) else emptyList())
        }
        synchronized(abertas) { abertas[m.id] = conteudo }
        return conteudo
    }

    private fun textoDoPdf(dados: ByteArray): String = PDDocument.load(dados).use { doc ->
        val paginas = List(doc.numberOfPages) { mutableListOf<MontadorPdf.Glifo>() }
        object : PDFTextStripper() {
            override fun processTextPosition(t: TextPosition) {
                paginas[currentPageNo - 1] += MontadorPdf.Glifo(t.unicode, t.xDirAdj.toDouble(), t.yDirAdj.toDouble(), t.widthDirAdj.toDouble(), t.fontSizeInPt.toDouble())
            }
        }.getText(doc)
        MontadorPdf.montar(paginas)
    }

    /** O Android só desenha PDF a partir de arquivo; o temporário é apagado assim que é aberto. */
    private fun desenharPaginas(dados: ByteArray): List<Bitmap> {
        val tmp = File.createTempFile("pagina", ".pdf", contexto.cacheDir)
        val aberto = try { tmp.writeBytes(dados); ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY) } finally { tmp.delete() }
        return PdfRenderer(aberto).use { pdf ->
            (0 until minOf(pdf.pageCount, 8)).map { i ->
                pdf.openPage(i).use { p ->
                    Bitmap.createBitmap(1200, 1200 * p.height / p.width, Bitmap.Config.ARGB_8888).also {
                        it.eraseColor(Color.WHITE)
                        p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    }
}
