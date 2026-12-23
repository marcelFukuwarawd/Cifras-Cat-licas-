package br.cifras.app.dados

import br.cifras.nucleo.ItemPasta
import br.cifras.nucleo.PastaPublica
import br.cifras.nucleo.entraNaBiblioteca
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Mensagem pronta para mostrar ao usuário. */
class ErroDrive(mensagem: String) : IOException(mensagem)

/** Lê uma pasta do Drive compartilhada com "qualquer pessoa com o link". Só leitura, sem conta nem senha. */
class Drive(
    private val paginas: String = "https://drive.google.com",
    private val documentos: String = "https://docs.google.com",
    private val arquivos: String = "https://drive.usercontent.google.com",
) {
    /** Músicas da pasta e das subpastas. Só os nomes: nenhum arquivo é baixado. */
    suspend fun listar(pasta: String): List<Musica> = withContext(Dispatchers.IO) {
        val achadas = LinkedHashMap<String, Musica>()
        val vistas = mutableSetOf(pasta)
        val fila = ArrayDeque(vistas)
        while (fila.isNotEmpty()) {
            val pagina = pedir("$paginas/embeddedfolderview?id=${fila.removeFirst()}&hl=en").toString(Charsets.UTF_8)
            for (i in PastaPublica.ler(pagina) ?: throw ErroDrive(FECHADA)) {
                if (i.tipo == ItemPasta.Tipo.PASTA) { if (vistas.add(i.id)) fila += i.id; continue }
                val formato = formato(i) ?: continue
                if (entraNaBiblioteca(i.nome)) achadas[i.id] = Musica(i.id, i.nome, formato, i.modificado)
            }
        }
        achadas.values.toList()
    }

    suspend fun baixar(m: Musica): ByteArray = withContext(Dispatchers.IO) {
        val exportar = "$documentos/document/d/${m.id}/export?format=docx"
        if (m.formato == Formato.GOOGLE) return@withContext arquivo(exportar)
        try { arquivo("$arquivos/download?id=${m.id}&export=download&confirm=t") } catch (e: ErroDrive) {
            // Um Google Docs pode ter "nome.docx" como título; esse só sai por exportação.
            if (m.formato == Formato.WORD) arquivo(exportar) else throw e
        }
    }

    private fun arquivo(endereco: String): ByteArray {
        val dados = pedir(endereco)
        // Sem permissão, o Google manda uma página de login ou de aviso no lugar do arquivo.
        val comeco = String(dados, 0, minOf(dados.size, 200), Charsets.ISO_8859_1).trimStart().lowercase()
        if (comeco.startsWith("<!doctype html") || comeco.startsWith("<html")) throw ErroDrive(ARQUIVO_FECHADO)
        return dados
    }

    private fun pedir(endereco: String): ByteArray {
        val c = URL(endereco).openConnection() as HttpURLConnection
        c.connectTimeout = 20_000
        c.readTimeout = 60_000
        c.useCaches = false
        try {
            when (val r = c.responseCode) {
                in 200..299 -> return c.inputStream.readBytes()
                401, 403, 404 -> throw ErroDrive(if (endereco.startsWith("$paginas/embedded")) FECHADA else ARQUIVO_FECHADO)
                429 -> throw ErroDrive("O Google pediu para esperar um pouco. Tente de novo em alguns minutos.")
                else -> throw ErroDrive("O Google Drive respondeu com erro $r. Tente de novo daqui a pouco.")
            }
        } finally { c.disconnect() }
    }

    private fun formato(i: ItemPasta): Formato? = if (i.tipo == ItemPasta.Tipo.DOCUMENTO && !WORD.containsMatchIn(i.nome)) Formato.GOOGLE else when {
        i.tipo == ItemPasta.Tipo.OUTRO -> null
        i.nome.endsWith(".pdf", true) || i.mime == "application/pdf" -> Formato.PDF
        WORD.containsMatchIn(i.nome) || "word" in i.mime || "opendocument.text" in i.mime || "rtf" in i.mime -> Formato.WORD
        TEXTO.containsMatchIn(i.nome) || i.mime == "text/plain" -> Formato.TEXTO
        else -> null
    }

    private companion object {
        val WORD = Regex("\\.(docx?|odt|rtf)$", RegexOption.IGNORE_CASE)
        val TEXTO = Regex("\\.(txt|cho|chordpro|pro|crd)$", RegexOption.IGNORE_CASE)
        const val FECHADA = "Não consegui abrir a pasta. No Google Drive, toque em Compartilhar e mude o acesso geral para “Qualquer pessoa com o link”."
        const val ARQUIVO_FECHADO = "O Google não liberou este arquivo. Confira se ele está compartilhado com “Qualquer pessoa com o link” e se o download é permitido."
    }
}
