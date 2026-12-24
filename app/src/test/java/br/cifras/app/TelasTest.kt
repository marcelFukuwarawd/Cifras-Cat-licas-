package br.cifras.app

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.Drive
import br.cifras.app.dados.Filtro
import br.cifras.app.dados.Formato
import br.cifras.app.dados.Musica
import br.cifras.app.dados.Ordem
import br.cifras.app.ui.ConteudoTom
import br.cifras.app.ui.FolhaCifra
import br.cifras.app.ui.Tema
import br.cifras.nucleo.LeitorCifra
import br.cifras.nucleo.Tom
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

private const val CANTO = "Tom: D\nREF\nD                  A7        Bm\nLuz da estrela, vem guiar\n       G        A7      D    D7\nNosso barco sobre o mar\n\n" +
    "     G              D/F#      Em7(5-)\n1. Quando a manhã clareia o monte\nREF\n\n2. Quando a tarde cobre a serra\nEu descanso o coração\nREF"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class TelasTest {
    @get:Rule val tela = createComposeRule()

    private fun foto(nome: String) {
        val pasta = System.getenv("FOTOS") ?: return
        val v = (tela.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        tela.runOnIdle { v.draw(android.graphics.Canvas(b)) }
        File(pasta, "$nome.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val abertos = java.util.Collections.synchronizedList(mutableListOf<String>())

    /** Servidor local que responde como o Google Drive: página da pasta e download dos arquivos. */
    private fun comDrive(arquivos: MutableMap<String, Pair<String, String>>, pastaInicial: String? = null, bloco: (Biblioteca) -> Unit) {
        val s = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!s.isClosed) runCatching {
                s.accept().use { c ->
                    val pedido = c.getInputStream().bufferedReader().readLine()
                    val id = Regex("id=(\\w+)").find(pedido)!!.groupValues[1]
                    val pasta = "embeddedfolderview" in pedido
                    if (!pasta) abertos += id
                    fun pagina(itens: Map<String, Pair<String, String>>, extra: String = "") = "<div class=\"flip-entries\">$extra" + itens.entries.joinToString("") { (i, a) -> entrada(i, "file/d/$i/view", a.first) } + "</div>"
                    val r = when {
                        id == "fechada" -> null
                        id == "PASTA" -> pagina(arquivos.filterKeys { it != "sub" }, if ("sub" in arquivos) entrada("SUB", "drive/folders/SUB", "Subpasta") else "")
                        id == "SUB" -> pagina(arquivos.filterKeys { it == "sub" }, entrada("PASTA", "drive/folders/PASTA", "Volta"))
                        else -> arquivos[id]!!.second
                    }?.toByteArray()
                    c.getOutputStream().write("HTTP/1.1 ${if (r == null) "401 Unauthorized" else "200 OK"}\r\nConnection: close\r\nContent-Length: ${r?.size ?: 0}\r\n\r\n".toByteArray() + (r ?: ByteArray(0)))
                }
            }
        }
        val u = "http://127.0.0.1:${s.localPort}"
        try { bloco(Biblioteca(ApplicationProvider.getApplicationContext<CifrasApp>(), Drive(u, u, u), pastaInicial)) } finally { s.close() }
    }

    private fun entrada(id: String, caminho: String, nome: String) =
        """<div class="flip-entry" id="entry-$id"><a href="https://drive.google.com/$caminho"><div class="flip-entry-title">$nome</div></a><div class="flip-entry-last-modified"><div>6/25/22</div></div></div>"""

    @Test fun fluxoCompleto() {
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        val arquivos = mutableMapOf(
            "a" to ("Luz da Estrela (D).txt" to CANTO), "b" to ("Ação de Graças.txt" to "C   G\nObrigado, Senhor\n"),
            "c" to ("04 - Vem à Mesa.txt" to "Am   E7\nVem à mesa\n"), "d" to ("Musicas do terço - 01.txt" to "C\nAve"), "e" to ("Só Letra.txt" to "Um canto sem acordes\nPara rezar"), "g" to ("foto.jpg" to "x"), "sub" to ("Noite Feliz.txt" to "C\nNoite"),
        )
        comDrive(arquivos) { b ->
            val recusa = runCatching { runBlocking { b.conectar("fechada") } }.exceptionOrNull()
            assertTrue("$recusa", "Qualquer pessoa com o link" in recusa!!.message!!)
            assertNull(b.pessoal.value.pasta)
            runBlocking { b.conectar("PASTA") }
            assertEquals(setOf("a", "b", "c", "e", "sub"), b.musicas.value.map { it.id }.toSet()) // o terço fica de fora
            // Música nova no Drive, outra alterada e outra apagada
            arquivos["f"] = "Zelo.txt" to "C\nNova"; arquivos["b"] = "Ação de Graças.txt" to "D   A   D\nObrigado, Senhor\n"; arquivos.remove("e")
            runBlocking { b.atualizar() }
            assertEquals(setOf("a", "b", "c", "f", "sub"), b.musicas.value.map { it.id }.toSet())
            assertTrue(abertos.isEmpty()) // listar não baixa nenhuma letra
            // Só ao abrir a música o conteúdo vem do Drive, e nada dele fica gravado
            val aberta = runBlocking { b.abrir(b.musicas.value.first { it.id == "b" }) }
            assertEquals("D", aberta.cifra.tomOriginal?.nome)
            assertEquals(listOf("b"), abertos.toList())
            assertTrue((app.filesDir.walk() + app.cacheDir.walk()).filter { it.isFile }.none { "Obrigado" in it.readText() })

            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("Ação de Graças").fetchSemanticsNodes().isNotEmpty() }
            foto("1-lista")
            tela.onNodeWithContentDescription("Ordenar e filtrar").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Última edição").assertIsDisplayed()
        }
    }

    @Test fun musicaTomEPlaylist() {
        comDrive(mutableMapOf("a" to ("Luz da Estrela (D).txt" to CANTO), "b" to ("Ação de Graças.txt" to "C   G\nObrigado, Senhor\n"))) { b ->
            runBlocking { b.conectar("PASTA") }
            b.criarPlaylist("Missa de Natal")
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("Luz da Estrela (D)").fetchSemanticsNodes().isNotEmpty() }
            tela.onNode(hasSetTextAction()).performTextInput("estrela")
            tela.waitForIdle()
            assertEquals(0, tela.onAllNodesWithText("Ação de Graças").fetchSemanticsNodes().size)
            tela.onNodeWithText("Luz da Estrela (D)").performClick(); tela.waitForIdle()
            tela.waitUntil(5000) { tela.onAllNodesWithText("original").fetchSemanticsNodes().isNotEmpty() }; foto("2-musica")
            tela.onNodeWithContentDescription("Subir meio tom").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Eb").assertIsDisplayed()
            tela.onNodeWithContentDescription("Subir meio tom").performClick(); tela.waitForIdle()
            assertEquals(2, b.pessoal.value.tons["a"]); foto("3-transposta")
            tela.onNodeWithContentDescription("Voltar ao tom original").performClick(); tela.waitForIdle()
            assertNull(b.pessoal.value.tons["a"])
            tela.onNodeWithContentDescription("Adicionar à playlist").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Missa de Natal").performClick(); tela.waitForIdle()
            assertEquals(listOf("a"), b.pessoal.value.playlists.first { it.nome == "Missa de Natal" }.musicas)
        }
    }

    @Test fun seguindoOCanto() {
        var atual by mutableIntStateOf(-1)
        val c = LeitorCifra.ler(CANTO + "\n\n3. Mais uma estrofe longa\nQue enche a tela toda\nREF\n\n4. Outra estrofe ainda\nPara poder rolar\nREF")
        tela.setContent { Tema { androidx.compose.material3.Surface { FolhaCifra(c, 0, 24f, atual) {} } } }
        tela.waitForIdle()
        val alvo = c.linhas.indexOfFirst { it.texto.startsWith("Eu descanso") }
        for (i in listOf(1, 4, alvo)) { tela.runOnIdle { atual = i }; tela.waitForIdle() }
        foto("4-seguindo")
        val y = tela.onNodeWithContentDescription("Eu descanso o coração").fetchSemanticsNode().boundsInRoot.top
        val h = tela.onRoot().fetchSemanticsNode().size.height
        assertTrue("linha cantada em ${y / h}", y / h in 0.22f..0.36f) // no terço de cima, com o próximo verso à vista
    }

    @Test fun escolhaDeTom() {
        tela.setContent { Tema(escuro = true) { androidx.compose.material3.Surface { ConteudoTom(Tom.ler("D")!!, 3) {} } } }
        tela.waitForIdle(); foto("5-tons")
    }

    @Test fun playlistOrdemEConexao() {
        comDrive(mutableMapOf("a" to ("Alfa.txt" to "C\nUm"), "b" to ("Beta.txt" to "C\nDois"))) { b ->
            runBlocking { b.conectar("PASTA") }
            val id = b.criarPlaylist("Ensaio"); b.mudarPlaylist(id) { it.copy(musicas = listOf("a", "sumiu", "b")) }
            var conexao by androidx.compose.runtime.mutableStateOf(false)
            tela.setContent { Tema { androidx.compose.material3.Surface { if (conexao) br.cifras.app.ui.TelaConectar(b) {} else br.cifras.app.ui.TelaPlaylist(b, id, {}) {} } } }
            tela.onNodeWithContentDescription("Opções de Beta").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Mover para cima").performClick(); tela.waitForIdle()
            assertEquals(listOf("b", "sumiu", "a"), b.pessoal.value.playlists.first { it.id == id }.musicas)
            foto("7-playlist")
            tela.runOnIdle { conexao = true }; tela.waitForIdle(); foto("8-conectar")
        }
    }

    /** FOTOS=/pasta REAL=/pasta/com/docx: desenha uma cifra real para conferência visual. */
    @Test fun cifraReal() {
        val f = File(System.getenv("REAL") ?: return)
        val c = LeitorCifra.ler(br.cifras.nucleo.Extratores.extrair(f.name, f.readBytes()), f.nameWithoutExtension)
        tela.setContent { Tema { androidx.compose.material3.Surface { FolhaCifra(c, 0, 18f, -1) {} } } }
        tela.waitForIdle(); foto("6-real")
    }

    @Test fun abreComAPastaEmbutidaEDeixaTrocar() {
        comDrive(mutableMapOf("a" to ("Alfa.txt" to "C\nUm"), "sub" to ("Beta.txt" to "C\nDois")), "PASTA") { b ->
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("Alfa").fetchSemanticsNodes().isNotEmpty() } // sem colar nada
            tela.onNodeWithContentDescription("Mais opções").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Pasta das músicas").performClick(); tela.waitForIdle()
            tela.onNodeWithText("https://drive.google.com/drive/folders/PASTA").assertIsDisplayed()
            runBlocking { b.conectar("SUB") }
            val app = ApplicationProvider.getApplicationContext<CifrasApp>()
            tela.waitUntil(5000) { "SUB" in File(app.filesDir, "pessoal.json").let { if (it.exists()) it.readText() else "" } }
            assertEquals("SUB", Biblioteca(app, pastaInicial = "PASTA").pessoal.value.pasta) // a escolhida vale mais que a embutida
        }
    }

    /** EMBUTIDA=1: instalação nova, com a pasta que veio no aplicativo e o Google de verdade. */
    @Test fun pastaEmbutidaDeVerdade() {
        if (System.getenv("EMBUTIDA") == null) return
        val b = ApplicationProvider.getApplicationContext<CifrasApp>().biblioteca
        runBlocking { b.atualizar() }
        println("EMBUTIDA ${b.musicas.value.size} músicas, ${b.andamento.value}, nova: ${b.musicas.value.any { it.titulo.startsWith("Nasceu em Belém") }}")
        assertTrue(b.musicas.value.isNotEmpty())
    }

    @Test fun exportarMantemOTomEscolhido() {
        comDrive(mutableMapOf("a" to ("Luz da Estrela (D).txt" to CANTO))) { b ->
            runBlocking { b.conectar("PASTA") }
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("Luz da Estrela (D)").fetchSemanticsNodes().isNotEmpty() }
            tela.onNodeWithText("Luz da Estrela (D)").performClick()
            tela.waitUntil(5000) { tela.onAllNodesWithText("original").fetchSemanticsNodes().isNotEmpty() }
            repeat(2) { tela.onNodeWithContentDescription("Subir meio tom").performClick(); tela.waitForIdle() }
            tela.onNodeWithContentDescription("Exportar em PDF").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Uma folha A4, no tom de E").assertIsDisplayed()
            tela.onNodeWithText("Imprimir").assertIsDisplayed(); tela.onNodeWithText("Salvar o arquivo").assertIsDisplayed()
        }
    }

    @Test fun exportarDentroDaPlaylist() {
        comDrive(mutableMapOf("a" to ("Luz da Estrela (D).txt" to CANTO))) { b ->
            runBlocking { b.conectar("PASTA") }
            val id = b.criarPlaylist("Ensaio"); b.mudarPlaylist(id) { it.copy(musicas = listOf("a")) }
            tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.TelaMusica(b, "a", id, {}) {} } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("original").fetchSemanticsNodes().isNotEmpty() }; foto("10-na-playlist")
            tela.onNodeWithContentDescription("Mais opções").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Adicionar à playlist").assertIsDisplayed()
            tela.onNodeWithText("Exportar em PDF").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Uma folha A4, no tom de D").assertIsDisplayed()
        }
    }

    @Test fun opcoesDoPdf() {
        val c = LeitorCifra.ler(CANTO)
        tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.ConteudoPdf("Luz da Estrela (D)", br.cifras.app.dados.Conteudo(c), 2) {} } } }
        tela.waitForIdle(); foto("9-pdf")
    }

    /** A folha A4 usa o tom escolhido, não repete o refrão que o arquivo só indica e cabe em uma página. */
    @Test fun folhaA4() {
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        fun textos(cifra: br.cifras.nucleo.Cifra, tom: Int) = mutableListOf<String>().also { l ->
            br.cifras.app.dados.FolhaA4(app, "Luz da Estrela (D)", br.cifras.app.dados.Conteudo(cifra), tom).desenhar(object : android.graphics.Canvas() {
                override fun drawText(t: String, x: Float, y: Float, p: android.graphics.Paint) { l += t; assertTrue("$t em $x, $y", y < 842 - 30 && x + p.measureText(t) <= 595 - 40) }
            })
        }
        val c = LeitorCifra.ler(CANTO)
        val original = textos(c, 0); val acima = textos(c, 2)
        assertTrue("$original", "D" in original && "A7" in original && "Bm" in original)
        assertTrue("$acima", "E" in acima && "B7" in acima && "C#m" in acima && "Bm" !in acima)
        assertTrue("$original $acima", "Luz da Estrela (D)" in original && "Luz da Estrela (E)" in acima)
        assertEquals("Luz da Estrela (E).pdf", br.cifras.app.dados.FolhaA4.nomeDoArquivo("Luz da Estrela (D)", c, 2))
        assertEquals(3, original.count { it == "(Refrão)" })
        assertEquals(1, original.joinToString(" ").split("estrela").size - 1)
        textos(LeitorCifra.ler(List(14) { "D      A7\nVerso comprido número $it para encher bem a folha\nMais um verso\nE outro verso ainda\n" }.joinToString("\n")), 1)
        assertEquals("A - B - tom E.pdf", br.cifras.app.dados.FolhaA4.nomeDoArquivo("A / B", c, 2))
    }

    /** FOLHAS=/pasta/com/docx SAIDA=/pasta: desenha a folha A4 de cada música e mostra o tamanho de letra que coube. */
    @Test fun folhasReais() {
        val pasta = File(System.getenv("FOLHAS") ?: return); val saida = File(System.getenv("SAIDA")!!)
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        val nomes = File(pasta, "nomes.tsv").readLines().associate { it.substringBefore('\t') to br.cifras.nucleo.tituloDoArquivo(it.substringAfter('\t')) }
        val fotos = System.getenv("QUAIS").orEmpty().split(',')
        for (f in pasta.listFiles()!!.filter { it.extension == "docx" }) {
            val t = nomes[f.nameWithoutExtension]!!
            val a = br.cifras.app.dados.FolhaA4(app, t, br.cifras.app.dados.Conteudo(LeitorCifra.ler(br.cifras.nucleo.Extratores.extrair(f.name, f.readBytes()), t)), 0)
            println("FOLHA ${a.corpoEColunas.first} ${a.corpoEColunas.second} $t")
            if (f.nameWithoutExtension !in fotos) continue
            val b = Bitmap.createBitmap(595 * 2, 842 * 2, Bitmap.Config.ARGB_8888); b.eraseColor(-1)
            a.desenhar(android.graphics.Canvas(b).apply { scale(2f, 2f) })
            File(saida, f.nameWithoutExtension + ".png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun filtros() {
        fun m(t: String, dia: Long, f: Formato = Formato.PDF) = Musica(t, t, f, dia)
        val l = listOf(m("Ésta", 3), m("abba", 1), m("Zelo", 2, Formato.GOOGLE), m("04 - Bem", 4))
        fun Filtro.t() = aplicar(l, 5).map { it.titulo }
        assertEquals(listOf("abba", "04 - Bem", "Ésta", "Zelo"), Filtro().t())
        assertEquals(listOf("04 - Bem", "Ésta", "Zelo", "abba"), Filtro(ordem = Ordem.MODIFICADO, decrescente = true).t())
        assertEquals(listOf("Ésta"), Filtro(letra = 'E').t())
        assertEquals(listOf("Ésta"), Filtro(busca = "ESTA").t())
        assertEquals(listOf("Zelo"), Filtro(formatos = setOf(Formato.GOOGLE)).t())
    }

    /** Mesmas linhas da imagem que o usuário mandou como modelo. */
    @Test @Config(qualifiers = "pt-rBR-w490dp-h870dp-xhdpi") fun modeloDaLista() {
        val nomes = listOf("A Escolhida (509).pdf", "A Força da Comunhão", "A Força da Eucaristia", "A Ti Meu Deus", "A Treze de Maio", "A viagem ( 430 )", "Agusta Rainha ( 794 )", "Alegrai-vos (864).pdf", "Bendito", "Cristo", "Deus", "Eis", "Fica")
        val l = nomes.map { Musica(it, it, if (it.endsWith("pdf")) Formato.PDF else Formato.GOOGLE, 1_773_576_000_000) }
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        File(app.filesDir, "lista.json").writeText(kotlinx.serialization.json.Json.encodeToString(l))
        File(app.filesDir, "pessoal.json").writeText("""{"pasta":"x"}""")
        val b = Biblioteca(app)
        var escuro by androidx.compose.runtime.mutableStateOf(false)
        tela.setContent { Tema(escuro) { androidx.compose.material3.Surface { br.cifras.app.ui.TelaInicio(b, {}, {}, {}) } } }
        tela.waitForIdle(); foto("0-modelo")
        tela.runOnIdle { escuro = true }; tela.waitForIdle(); foto("0-escuro")
    }

    /** PASTA_REAL=código [DOC_REAL=código]: confere com o Google de verdade. */
    @Test fun driveDeVerdade() {
        val pasta = System.getenv("PASTA_REAL") ?: return
        runBlocking {
            val l = Drive().listar(pasta)
            println("REAL ${l.size} ${l.groupingBy { it.formato }.eachCount()} sem data: ${l.count { it.modificado == 0L }}")
            val b = Biblioteca(ApplicationProvider.getApplicationContext<CifrasApp>()); b.conectar(pasta)
            val amostra = l.groupBy { it.formato }.flatMap { it.value.take(4) } + listOfNotNull(System.getenv("DOC_REAL")?.let { Musica(it, "Doc", Formato.GOOGLE, 0) })
            for (m in amostra) println("REAL ${m.formato} ${m.nome}: " + runCatching { "${b.abrir(m).cifra.linhas.size} linhas" }.getOrElse { it.toString() })
        }
    }
}
