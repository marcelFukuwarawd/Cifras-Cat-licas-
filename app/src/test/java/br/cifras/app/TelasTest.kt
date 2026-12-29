package br.cifras.app

import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import br.cifras.app.dados.Classe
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
import br.cifras.nucleo.passos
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
        // O pop-up é outra janela: entra por cima, no lugar em que está
        val vistas = tela.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().map { (it.root as ViewRootForTest).view }
        val b = Bitmap.createBitmap(vistas[0].width, vistas[0].height, Bitmap.Config.ARGB_8888)
        tela.runOnIdle { vistas.forEach { v -> v.draw(android.graphics.Canvas(b).apply { (v.rootView.layoutParams as? android.view.WindowManager.LayoutParams)?.takeIf { v !== vistas[0] }?.let { translate(it.x.toFloat(), it.y.toFloat()) } }) } }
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

    @Test fun desenhoDoAcorde() {
        val c = LeitorCifra.ler("G          D\nLuz da estrela, vem guiar\nIntro: C  Am\n")
        var tocada = -1
        tela.setContent { Tema { androidx.compose.material3.Surface { FolhaCifra(c, 0, 20f, -1) { tocada = it } } } }
        tela.waitForIdle()
        fun naTela(t: String) = tela.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
        // Fora dos acordes o toque continua sendo da linha
        tela.onNodeWithContentDescription("Luz da estrela, vem guiar").performTouchInput { click(androidx.compose.ui.geometry.Offset(right - 4f, bottom - 4f)) }; tela.waitForIdle()
        assertEquals(0, tocada); assertTrue(!naTela("Com cordas soltas")); tocada = -1
        tela.onNodeWithContentDescription("Luz da estrela, vem guiar").performTouchInput { click(androidx.compose.ui.geometry.Offset(26f, 22f)) }; tela.waitForIdle()
        assertEquals(-1, tocada)
        tela.onNodeWithText("Com cordas soltas").assertIsDisplayed()
        tela.onNodeWithContentDescription("6ª corda casa 3, 5ª corda casa 2, 4ª corda solta, 3ª corda solta, 2ª corda solta, 1ª corda casa 3").assertIsDisplayed()
        foto("10-popup")
        tela.onNodeWithContentDescription("Tocar o acorde").performClick(); tela.waitForIdle()
        tela.onNodeWithContentDescription("Próxima posição").performClick(); tela.waitForIdle()
        tela.onNodeWithText("Pestana na 3ª casa").assertIsDisplayed()
        tela.onNodeWithContentDescription("Posição anterior").performClick(); tela.waitForIdle()
        tela.onNodeWithText("Com cordas soltas").assertIsDisplayed()
    }

    @Test fun fotosDosAcordes() {
        if (System.getenv("FOTOS") == null) return
        val nomes = listOf("G", "F", "Bm", "D7M", "D/F#", "F#m7/11")
        tela.setContent { Tema { androidx.compose.foundation.layout.FlowRow { nomes.forEach { br.cifras.app.ui.CartaoAcorde(it) } } } }
        tela.waitForIdle(); foto("9-acordes")
        for (i in nomes.indices) tela.onAllNodes(androidx.compose.ui.test.hasContentDescription("Próxima posição"))[i].performClick()
        tela.waitForIdle(); foto("9-acordes2")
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

    @Test fun classificarEFiltrar() {
        comDrive(mutableMapOf("a" to ("Alfa.txt" to "C\nUm verso"), "b" to ("Beta.txt" to "C\nDois"), "c" to ("Casa.txt" to "C\nTres")), "PASTA") { b ->
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            fun ha(t: String) = tela.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
            tela.waitUntil(5000) { ha("Alfa") }
            b.classificar("b", Classe.COMUNHAO)
            // Pela tela da música, duas classificações ao mesmo tempo
            tela.onNodeWithText("Alfa").performClick()
            tela.waitUntil(5000) { ha("Seguir") }
            tela.onNodeWithText("Classificar").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Comunhão").performClick(); tela.onNodeWithText("Entrada").performClick(); tela.waitForIdle()
            assertEquals(setOf(Classe.ENTRADA, Classe.COMUNHAO), b.pessoal.value.classes["a"])
            assertTrue(ha("Entrada, Comunhão"))
        }
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        // Continua depois de fechar e abrir; tirar todas não deixa resto
        tela.waitUntil(5000) { "ENTRADA" in File(app.filesDir, "pessoal.json").readText() }
        val b = Biblioteca(app)
        assertEquals(setOf(Classe.ENTRADA, Classe.COMUNHAO), b.pessoal.value.classes["a"])
        fun Classe.t(letra: Char? = null) = Filtro(classe = this, letra = letra).aplicar(b.musicas.value, b.pessoal.value.classes).map { it.titulo }
        assertEquals(listOf("Alfa", "Beta"), Classe.COMUNHAO.t())
        assertEquals(listOf("Beta"), Classe.COMUNHAO.t('B'))
        assertEquals(listOf("Alfa"), Classe.ENTRADA.t())
        assertEquals(emptyList<String>(), Classe.GLORIA.t())
        b.classificar("b", Classe.COMUNHAO)
        assertEquals(setOf("a"), b.pessoal.value.classes.keys)
    }

    @Test fun classificacaoNoNomeDoArquivo() {
        fun m(n: String, f: Formato = Formato.GOOGLE) = Musica(n, n, f, 0)
        fun e(vararg c: Classe) = br.cifras.app.dados.esconder(c.toSet())
        m("Canto Inventado (12)" + e(Classe.ADORACAO)).let { assertEquals("Canto Inventado (12)", it.titulo); assertEquals(setOf(Classe.ADORACAO), it.sugeridas) }
        m("Canto Inventado (D)${e(Classe.ENTRADA, Classe.FINAL)}.pdf", Formato.PDF).let { assertEquals("Canto Inventado (D)", it.titulo); assertEquals("D", it.tom); assertEquals(setOf(Classe.ENTRADA, Classe.FINAL), it.sugeridas) }
        assertEquals(setOf(Classe.FINAL), m("Ao Único (1439)" + e(Classe.FINAL)).sugeridas) // vale mais que a lista do app
        // O nome que está no Drive (Espírito, Enche)
        assertEquals(setOf(Classe.ADORACAO), m("X\u2060" + "\u200B".repeat(8) + "\u200C\u200B\u200B\u2060").sugeridas)
        // Mudar o nome no Drive basta: a classificação chega ao atualizar a lista, e a escolhida no aparelho vale mais
        val arquivos = mutableMapOf("a" to ("Canto Inventado.txt" to "C\nLá"))
        comDrive(arquivos) { b ->
            fun classes() = br.cifras.app.dados.classesDe(b.musicas.value, b.pessoal.value.classes)["a"]
            runBlocking { b.conectar("PASTA") }; assertEquals(emptySet<Classe>(), classes())
            arquivos["a"] = "Canto Inventado${e(Classe.ENTRADA)}.txt" to "C\nLá"
            runBlocking { b.atualizar() }; assertEquals(setOf(Classe.ENTRADA), classes()); assertEquals("Canto Inventado", b.musicas.value[0].titulo)
            b.classificar("a", Classe.FINAL); assertEquals(setOf(Classe.ENTRADA, Classe.FINAL), classes())
        }
    }

    @Test fun classificacaoPronta() {
        fun c(t: String) = br.cifras.app.dados.classesSugeridas(t)
        assertEquals(setOf(Classe.ENTRADA, Classe.NOSSA_SENHORA, Classe.FINAL), c("A Escolhida (509)"))
        assertEquals(setOf(Classe.COMUNHAO), c("Ré -  Tomai, Comei (212)"))
        assertEquals(setOf(Classe.ADORACAO), c("D -  Noites Traiçoeiras (1562)"))
        assertEquals(setOf(Classe.ADORACAO), c("Ao Único (1439)"))
        assertEquals(setOf(Classe.OFERTORIO), c("Cópia de A Ti Meu Deus"))
        assertEquals(setOf(Classe.GLORIA), c("Glória a Deus nas Alturas  1647"))
        assertEquals(setOf(Classe.PERDAO), c("Senhor que Vieste salvar… (244)"))
        assertEquals(setOf(Classe.COMUNHAO), c("Oração pela Paz   ( 846 ) em D"))
        assertEquals(setOf(Classe.ADORACAO), c("Em Tua  Presença - C  (1117)"))
        assertEquals(setOf(Classe.OFERTORIO), c("V2  Este Pranto Em Minhas Mãos ( 314 )"))
        assertEquals(setOf(Classe.ENTRADA), c("Eis o Tempo de Converção (2022)"))
        assertEquals(setOf(Classe.OFERTORIO), c("Um Coração para Amar ( 520 )"))
        assertEquals(emptySet<Classe>(), c("Música que ninguém conhece"))
        System.getenv("NOMES")?.let { n -> File(n).readLines().forEach { println("CLASSE\t$it\t" + c(br.cifras.nucleo.tituloDoArquivo(it)).sorted().joinToString { it.rotulo }) } }
        comDrive(mutableMapOf("a" to ("Santo (2075).txt" to "C\nUm verso"), "b" to ("Beta.txt" to "C\nDois")), "PASTA") { b ->
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            fun ha(t: String) = tela.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
            tela.waitUntil(5000) { ha("Beta") }
            tela.onNodeWithText("Santo (2075)").performClick()
            tela.waitUntil(5000) { ha("Seguir") }
            assertTrue(ha("Santo")) // aparece embaixo do título
            b.classificar("a", Classe.SANTO); tela.waitForIdle()
            assertEquals(emptySet<Classe>(), b.pessoal.value.classes["a"]) // tirar vale mais que a pronta
            assertTrue(ha("Classificar"))
            b.classificar("a", Classe.SANTO); b.classificar("a", Classe.COMUNHAO)
            assertEquals(setOf(Classe.SANTO, Classe.COMUNHAO), b.pessoal.value.classes["a"])
        }
    }

    @Test fun filtroDeClassesNaLista() {
        comDrive(mutableMapOf("a" to ("Alfa (C).txt" to "C\nUm verso"), "b" to ("Beta.txt" to "C\nDois"), "c" to ("Casa.txt" to "C\nTres")), "PASTA") { b ->
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            fun ha(t: String) = tela.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
            tela.waitUntil(5000) { ha("Beta") }
            tela.onNodeWithText("Beta").performTouchInput { longClick() }; tela.waitForIdle()
            assertTrue(ha("Classificar")) // segurar o dedo abre a classificação sem abrir a música
            assertTrue(tela.onAllNodesWithText("Abrindo do Google Drive").fetchSemanticsNodes().isEmpty())
            b.classificar("a", Classe.ENTRADA); b.classificar("a", Classe.PERDAO); b.classificar("c", Classe.NOSSA_SENHORA)
        }
    }

    @Test fun fotosDaClassificacao() {
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        val l = listOf("A Escolhida (509)", "A Força da Eucaristia", "A Ti Meu Deus", "Agusta Rainha ( 794 )", "Bendito", "Cristo").map { Musica(it, it, Formato.GOOGLE, 1_773_576_000_000) }
        File(app.filesDir, "lista.json").writeText(kotlinx.serialization.json.Json.encodeToString(l))
        File(app.filesDir, "pessoal.json").writeText("""{"pasta":"x","classes":{"A Escolhida (509)":["ENTRADA","NOSSA_SENHORA"],"A Força da Eucaristia":["COMUNHAO"],"Bendito":["COMUNHAO","OFERTORIO","ADORACAO"]}}""")
        val b = Biblioteca(app)
        var folha by androidx.compose.runtime.mutableStateOf(false)
        tela.setContent { Tema { androidx.compose.material3.Surface { if (folha) br.cifras.app.ui.ConteudoClasses("Bendito", b.pessoal.value.classes["Bendito"]!!) {} else br.cifras.app.ui.TelaInicio(b, {}, {}, {}) } } }
        tela.waitForIdle(); foto("20-classes")
        tela.onNodeWithText("Comunhão, Adoração", substring = true).assertExists()
        tela.onAllNodesWithText("Entrada").onFirst().performClick(); tela.waitForIdle(); foto("21-entrada")
        tela.onNodeWithText("1 música").assertIsDisplayed(); tela.onNodeWithText("Bendito").assertDoesNotExist()
        tela.onAllNodesWithText("Entrada").onFirst().performClick(); tela.onNodeWithText("Perdão").performClick(); tela.waitForIdle(); foto("22-vazio")
        tela.onNodeWithText("Nada encontrado").assertIsDisplayed()
        tela.runOnIdle { folha = true }; tela.waitForIdle(); foto("23-folha")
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

    @Test fun ouvirNoYouTube() {
        fun q(t: String, letra: String) = java.net.URLDecoder.decode(br.cifras.app.dados.buscaNoYouTube(t, LeitorCifra.ler(letra)).substringAfter("search_query="), "UTF-8")
        assertEquals("nasceu em belem a casa do pao música católica", q("Nasceu em Belém, a Casa do Pão (C)", "C\nAs nossas mãos se abrem"))
        assertEquals("romaria uma linha qualquer de teste música católica", q("Romaria", "C\nRomaria\n\nC\n1. Uma linha qualquer de teste"))
        comDrive(mutableMapOf("a" to ("Luz da Estrela (D).txt" to CANTO))) { b ->
            runBlocking { b.conectar("PASTA") }
            tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.TelaMusica(b, "a", null, {}) {} } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("original").fetchSemanticsNodes().isNotEmpty() }; foto("30-youtube")
            for ((botao, inicio) in listOf("YouTube Music" to "https://music.youtube.com/search?q=luz+da+estrela+", "YouTube" to "https://www.youtube.com/results?search_query=luz+da+estrela+")) {
                tela.onNodeWithText(botao).performClick(); tela.waitForIdle()
                val i = org.robolectric.Shadows.shadowOf(ApplicationProvider.getApplicationContext<CifrasApp>()).nextStartedActivity
                assertEquals(android.content.Intent.ACTION_VIEW, i.action)
                assertTrue(i.dataString!!, i.dataString!!.startsWith(inicio)); assertEquals(botao == "YouTube", "cat%C3%B3lica" in i.dataString!!)
            }
        }
    }

    @Test fun karaoke() {
        comDrive(mutableMapOf("a" to ("Luz da Estrela (D).txt" to CANTO), "b" to ("So Letra.txt" to "Um canto sem acordes\nPara rezar"))) { b ->
            runBlocking { b.conectar("PASTA") }
            var qual by androidx.compose.runtime.mutableStateOf("a")
            tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.TelaMusica(b, qual, null, {}) {} } } }
            fun ha(t: String) = tela.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
            tela.waitUntil(5000) { ha("original") }
            tela.onNodeWithText("Karaokê").performClick(); tela.waitForIdle(); foto("31-karaoke")
            for (t in listOf("Violino", "Violão", "Órgão")) { tela.onNodeWithText(t).performClick(); tela.waitForIdle() }
            assertEquals(br.cifras.nucleo.Timbre.ORGAO, b.pessoal.value.timbre)
            tela.onNodeWithText("3/4").performClick(); tela.waitForIdle()
            tela.onNodeWithContentDescription("Mais rápido").performClick(); tela.waitForIdle()
            assertEquals(br.cifras.app.dados.Ritmo(br.cifras.nucleo.Compasso.TRES, 100), b.pessoal.value.ritmos["a"])
            assertEquals(b.pessoal.value, Biblioteca(ApplicationProvider.getApplicationContext<CifrasApp>()).pessoal.value) // fica guardado
            tela.onNodeWithText("Tocar").performClick(); tela.waitForIdle()
            tela.waitUntil(20000) { ha("Tocar") } // toca até o fim e para sozinho
            tela.onNodeWithContentDescription("Fechar o karaokê").performClick(); tela.waitForIdle(); assertTrue(!ha("Compasso"))
            tela.runOnIdle { qual = "b" }
            tela.waitUntil(5000) { ha("Só letra, sem acordes") }; assertTrue(!ha("Karaokê")) // sem acordes não há o que tocar
        }
    }

    /** A sequência vai para a saída de som inteira e avisa cada linha. */
    @Test fun acompanhamentoTocaAteOFim() {
        val c = LeitorCifra.ler(CANTO); val linhas = mutableListOf<Int>()
        val m = br.cifras.nucleo.Compasso.QUATRO; val passos = c.passos(m)
        for (t in br.cifras.nucleo.Timbre.entries) {
            linhas.clear()
            runBlocking { br.cifras.app.som.Acompanhamento(ApplicationProvider.getApplicationContext<CifrasApp>(), passos, m).apply { timbre = t; tom = 2 }.tocar({ linhas += it }, {}) }
            assertEquals(passos.map { it.linha }.distinct(), linhas)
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

    @Test fun trocaDePastaLevaTudo() {
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        File(app.filesDir, "lista.json").writeText(kotlinx.serialization.json.Json.encodeToString(listOf(Musica("a", "Santo", Formato.GOOGLE, 0))))
        File(app.filesDir, "pessoal.json").writeText("""{"pasta":"velha","playlists":[{"id":"p","nome":"Missa","musicas":["b","a","fora"]}],"tons":{"a":2},"classes":{"b":["SANTO"]},"tamanhoLetra":22.0}""")
        val trocas = mapOf("velha" to "nova", "a" to "a2", "b" to "b2")
        fun abrir() = Biblioteca(app, pastaInicial = "nova", trocas = trocas)
        for (b in listOf(abrir(), abrir())) b.pessoal.value.let { p -> // a segunda lê o que a primeira gravou
            assertEquals("nova", p.pasta); assertEquals(listOf("b2", "a2", "fora"), p.playlists.single().musicas); assertEquals("Missa", p.playlists.single().nome)
            assertEquals(mapOf("a2" to 2), p.tons); assertEquals(mapOf("b2" to setOf(Classe.SANTO)), p.classes); assertEquals(22f, p.tamanhoLetra)
            assertEquals("a2", b.musicas.value.single().id)
        }
        File(app.filesDir, "pessoal.json").let { it.writeText(it.readText().replace("nova", "velha")) }
        assertEquals("velha", abrir().pessoal.value.pasta) // quem voltar à pasta antiga fica nela
    }

    @Test fun filtros() {
        fun m(t: String, dia: Long, f: Formato = Formato.PDF) = Musica(t, t, f, dia)
        val l = listOf(m("Ésta", 3), m("abba", 1), m("Zelo", 2, Formato.GOOGLE), m("04 - Bem", 4))
        fun Filtro.t() = aplicar(l, agora = 5).map { it.titulo }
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
            l.filter { br.cifras.app.dados.classesDoNome(it.nome) != null }.forEach { println("REAL [${it.titulo}] ${it.sugeridas}") }
            val b = Biblioteca(ApplicationProvider.getApplicationContext<CifrasApp>()); b.conectar(pasta)
            val amostra = l.groupBy { it.formato }.flatMap { it.value.take(4) } + listOfNotNull(System.getenv("DOC_REAL")?.let { Musica(it, "Doc", Formato.GOOGLE, 0) })
            for (m in amostra) println("REAL ${m.formato} ${m.nome}: " + runCatching { "${b.abrir(m).cifra.linhas.size} linhas" }.getOrElse { it.toString() })
        }
    }

    private val idA = "aaaaaaaaaaaa"; private val idB = "bbbbbbbbbbbb"
    private fun duas() = mutableMapOf(idA to ("Luz da Estrela (D).txt" to CANTO), idB to ("Ação de Graças.txt" to "C   G\nObrigado, Senhor\n"))

    @Test fun soALetraValeParaTodas() {
        comDrive(duas()) { b ->
            runBlocking { b.conectar("PASTA") }
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("Ação de Graças").fetchSemanticsNodes().isNotEmpty() }
            tela.onNodeWithText("Só a letra").performClick(); tela.waitForIdle(); foto("40-chave")
            assertTrue(b.pessoal.value.soLetra)
            tela.onNodeWithText("Ação de Graças").performClick()
            tela.waitUntil(5000) { tela.onAllNodesWithText("Só a letra, sem cifras").fetchSemanticsNodes().isNotEmpty() }
            tela.onNodeWithText("Só a letra, sem cifras").assertIsDisplayed()
            tela.onNodeWithContentDescription("Voltar").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Luz da Estrela (D)").performClick()
            tela.waitUntil(5000) { tela.onAllNodesWithText("Só a letra, sem cifras").fetchSemanticsNodes().isNotEmpty() }; foto("41-so-letra")
            tela.onAllNodes(androidx.compose.ui.test.hasContentDescription("Nosso barco sobre o mar"))[0].assertIsDisplayed()
            assertEquals(0, tela.onAllNodesWithText("A7", useUnmergedTree = true).fetchSemanticsNodes().size)
        }
    }

    @Test fun rolagemAutomatica() {
        val longa = (1..60).joinToString("\n") { "C      G\nVerso numero $it da letra" }
        comDrive(mutableMapOf(idA to ("Longa.txt" to longa))) { b ->
            runBlocking { b.conectar("PASTA") }
            tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.TelaMusica(b, idA, null, {}) {} } } }
            tela.waitUntil(5000) { tela.onAllNodesWithText("Rolagem").fetchSemanticsNodes().isNotEmpty() }
            tela.onNodeWithText("Rolagem").performClick(); tela.waitForIdle()
            repeat(3) { tela.onNodeWithContentDescription("Mais rápido").performClick(); tela.waitForIdle() }
            assertEquals(7, b.pessoal.value.rolagens[idA]); foto("42-rolagem")
            tela.mainClock.autoAdvance = false
            tela.onNodeWithText("Iniciar").performClick(); tela.mainClock.advanceTimeBy(300)
            tela.onNodeWithText("Parar").assertIsDisplayed()
            fun primeiro() = tela.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("rolagem") { androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange in it.config }).fetchSemanticsNodes().first().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
            val antes = primeiro(); tela.mainClock.advanceTimeBy(20_000); assertTrue(primeiro() > antes)
            b.mudar { it.copy(rolagens = mapOf(idA to 20)) }
            tela.mainClock.advanceTimeBy(150_000) // chega ao fim e desliga sozinha
            tela.onNodeWithText("Iniciar").assertIsDisplayed()
            tela.mainClock.autoAdvance = true
        }
    }

    @Test fun mandarEReceberPlaylist() {
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        comDrive(duas()) { b ->
            runBlocking { b.conectar("PASTA") }
            val id = b.criarPlaylist("Missa"); b.mudarPlaylist(id) { it.copy(musicas = listOf(idB, idA)) }
            b.mudar { it.copy(tons = mapOf(idA to 2)) }
            var chegou by androidx.compose.runtime.mutableStateOf<br.cifras.nucleo.Convite?>(null)
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b, chegou) { chegou = null } } } }
            tela.onNodeWithText("Playlists").performClick(); tela.waitForIdle(); foto("43-playlists")
            tela.onNodeWithText("Missa").performClick(); tela.waitForIdle()
            tela.onNodeWithContentDescription("Opções da playlist").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Enviar pelo WhatsApp").performClick(); tela.waitForIdle()
            val i = org.robolectric.Shadows.shadowOf(app).nextStartedActivity
            assertEquals("com.whatsapp", i.`package`)
            val texto = i.getStringExtra(android.content.Intent.EXTRA_TEXT)!!
            assertTrue(texto, "1. Ação de Graças\n2. Luz da Estrela (E)" in texto)

            // Quem recebe: outro tom e sem a playlist
            b.mudar { it.copy(playlists = emptyList(), tons = mapOf(idB to 1)) }
            tela.waitForIdle()
            val c = br.cifras.nucleo.Convite.ler(texto)!!
            tela.runOnIdle { chegou = c.copy(musicas = c.musicas + ("naoexiste123" to 0)) }; tela.waitForIdle()
            tela.onNodeWithText("1 música não está na sua pasta e fica de fora.").assertIsDisplayed()
            tela.onNodeWithText("Adicionar").performClick(); tela.waitForIdle()
            val p = b.pessoal.value
            assertEquals(listOf("Missa" to listOf(idB, idA)), p.playlists.map { it.nome to it.musicas }); assertEquals(mapOf(idA to 2), p.tons); assertNull(chegou)
            b.receber(c); assertEquals("Missa (2)", b.pessoal.value.playlists.last().nome)
        }
    }

    @Test fun colarAMensagem() {
        val area = ApplicationProvider.getApplicationContext<CifrasApp>().getSystemService(android.content.ClipboardManager::class.java)
        var veio: br.cifras.nucleo.Convite? = null
        tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.ConteudoColar { veio = it } } } }
        area.setPrimaryClip(android.content.ClipData.newPlainText("", "bom dia")); tela.onNodeWithText("Colar a mensagem").performClick(); tela.waitForIdle(); foto("46-colar")
        tela.onNodeWithText("Não achei uma playlist no que foi copiado. Copie a mensagem inteira e tente de novo.").assertIsDisplayed(); assertNull(veio)
        val c = br.cifras.nucleo.Convite("Ensaio", listOf(idA to -1))
        area.setPrimaryClip(android.content.ClipData.newPlainText("", c.mensagem { "x" })); tela.onNodeWithText("Colar a mensagem").performClick(); tela.waitForIdle()
        assertEquals(c, veio)
    }

    @Test fun abrePeloLink() {
        val link = br.cifras.nucleo.Convite("Vigília", listOf(idA to 0)).link()
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        for (u in listOf(link, "cifras://receber?" + link.substringAfter('#'))) {
            val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u)).addCategory(android.content.Intent.CATEGORY_BROWSABLE)
            assertEquals(MainActivity::class.java.name, app.packageManager.queryIntentActivities(i, 0).first { it.activityInfo.packageName == app.packageName }.activityInfo.name)
            assertEquals("Vigília", br.cifras.nucleo.Convite.ler(i.dataString!!)!!.nome)
        }
    }

    @Test fun folheto() {
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        comDrive(duas()) { b ->
            runBlocking { b.conectar("PASTA") }
            val ms = b.musicas.value.sortedBy { it.id } + br.cifras.app.dados.Musica("sumiu", "Sumiu.txt", br.cifras.app.dados.Formato.TEXTO, 0)
            tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.ConteudoFolheto(b, "Missa: 10h", ms, mapOf(idA to 2)) {} } } }
            tela.waitUntil(8000) { tela.onAllNodesWithText("2 folhas A4, na ordem e nos tons da playlist").fetchSemanticsNodes().isNotEmpty() }; foto("47-folheto")
            tela.onNodeWithText("Não consegui abrir e vão ficar de fora: Sumiu.").assertIsDisplayed()
            // O simulador não grava PDF: aqui confere só a entrega do arquivo ao outro aplicativo
            val onde = br.cifras.app.dados.Folheto.oferecer(app, "Missa- 10h.pdf", ByteArray(900) { 7 })
            assertEquals("application/pdf", app.contentResolver.getType(onde))
            app.contentResolver.query(onde, null, null, null, null)!!.use { it.moveToFirst(); assertEquals("Missa- 10h.pdf", it.getString(0)); assertTrue(it.getInt(1) > 500) }
            // Nada com letra fica gravado
            for (pasta in listOf(app.filesDir, app.cacheDir)) pasta.walk().filter { it.isFile && it.extension != "ttf" && it.length() < 5_000_000 }.forEach { f -> assertTrue(f.path, "Nosso barco" !in f.readText(Charsets.ISO_8859_1) && !f.name.endsWith("pdf")) }
            // As duas folhas, com e sem as cifras
            for (so in listOf(false, true)) {
                val folhas = ms.take(2).map { m -> br.cifras.app.dados.FolhaA4(app, m.titulo, runBlocking { b.abrir(m) }, if (m.id == idA) 2 else 0, so) }
                val pasta = System.getenv("FOTOS")
                if (pasta != null) folhas.forEachIndexed { n, f -> val x = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888); android.graphics.Canvas(x).apply { drawColor(-1); f.desenhar(this) }; File(pasta, "48-$so-$n.png").outputStream().use { x.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            }
        }
    }

    @Test fun arrastarNaPlaylist() {
        val nomes = ('A'..'Z').map { "Canto $it" }
        val ids = nomes.indices.map { "musica%06d".format(it) }
        comDrive(ids.zip(nomes).associateTo(mutableMapOf()) { (i, n) -> i to ("$n.txt" to "C\nx") }) { b ->
            runBlocking { b.conectar("PASTA") }
            val p = b.criarPlaylist("Missa")
            fun ordem() = b.pessoal.value.playlists.first { it.id == p }.musicas
            b.mudarPlaylist(p) { it.copy(musicas = listOf(ids[0], "sumiu", ids[1], ids[2], ids[3])) }
            tela.setContent { Tema { androidx.compose.material3.Surface { br.cifras.app.ui.TelaPlaylist(b, p, {}) {} } } }
            tela.waitForIdle()
            fun arrastar(nome: String, linhas: Float, soltar: Boolean = true) {
                tela.onNodeWithContentDescription("Arrastar $nome", useUnmergedTree = true).performTouchInput {
                    down(center); val passo = 73.dp.toPx() * linhas / 40
                    repeat(40) { moveBy(androidx.compose.ui.geometry.Offset(0f, passo)) }
                    if (soltar) up()
                }
            }
            arrastar("Canto A", 2.1f); tela.waitForIdle(); foto("50-alca")
            assertEquals(listOf(ids[1], "sumiu", ids[2], ids[0], ids[3]), ordem())
            arrastar("Canto D", -3.3f); tela.waitForIdle()
            assertEquals(listOf(ids[3], "sumiu", ids[1], ids[2], ids[0]), ordem())
            arrastar("Canto D", 0.3f); tela.waitForIdle()
            assertEquals(ids[3], ordem().first())

            // Lista longa: perto do fim da tela ela anda sozinha
            b.mudarPlaylist(p) { it.copy(musicas = listOf(ids[3]) + (ids - ids[3])) }; tela.waitForIdle()
            tela.mainClock.autoAdvance = false
            arrastar("Canto D", 10f, soltar = false); tela.mainClock.advanceTimeBy(300); foto("51-levando")
            tela.mainClock.advanceTimeBy(8000)
            tela.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { up() }
            tela.mainClock.autoAdvance = true; tela.waitForIdle()
            assertEquals(ids - ids[3] + ids[3], ordem())
        }
    }
}
