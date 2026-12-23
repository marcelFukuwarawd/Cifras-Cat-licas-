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
import java.util.Base64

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

    /** Servidor local que responde como o script do Drive. */
    private fun comDrive(arquivos: MutableMap<String, Pair<String, String>>, bloco: (String) -> Unit) {
        val s = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!s.isClosed) runCatching {
                s.accept().use { c ->
                    val pedido = c.getInputStream().bufferedReader().readLine()
                    val id = Regex("id=(\\w+)").find(pedido)?.groupValues?.get(1)
                    if (id != null) abertos += id
                    val r = if (id == null) arquivos.entries.joinToString(",", "{\"arquivos\":[", "]}") { (i, a) ->
                        """{"id":"$i","nome":"${a.first}","tipo":"text/plain","tamanho":${a.second.length},"enviado":${1_790_000_000_000 + i.hashCode() * 86_400_000L},"modificado":${a.second.hashCode()}}"""
                    } else """{"dados":"${Base64.getEncoder().encodeToString(arquivos[id]!!.second.toByteArray())}"}"""
                    c.getOutputStream().write(("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Length: ${r.toByteArray().size}\r\n\r\n" + r).toByteArray())
                }
            }
        }
        try { bloco("http://127.0.0.1:${s.localPort}/exec") } finally { s.close() }
    }

    @Test fun fluxoCompleto() {
        val app = ApplicationProvider.getApplicationContext<CifrasApp>()
        val b = Biblioteca(app)
        val arquivos = mutableMapOf(
            "a" to ("Luz da Estrela (D).txt" to CANTO), "b" to ("Ação de Graças.txt" to "C   G\nObrigado, Senhor\n"),
            "c" to ("04 - Vem à Mesa.txt" to "Am   E7\nVem à mesa\n"), "d" to ("Musicas do terço - 01.txt" to "C\nAve"), "e" to ("Só Letra.txt" to "Um canto sem acordes\nPara rezar"),
        )
        comDrive(arquivos) { link ->
            runBlocking { b.conectar(link) }
            assertEquals(setOf("a", "b", "c", "e"), b.musicas.value.map { it.id }.toSet()) // o terço fica de fora
            // Música nova no Drive, outra alterada e outra apagada
            arquivos["f"] = "Zelo.txt" to "C\nNova"; arquivos["b"] = "Ação de Graças.txt" to "D   A   D\nObrigado, Senhor\n"; arquivos.remove("e")
            runBlocking { b.atualizar() }
            assertEquals(setOf("a", "b", "c", "f"), b.musicas.value.map { it.id }.toSet())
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
            tela.onNodeWithText("Data de envio").assertIsDisplayed()
        }
    }

    @Test fun musicaTomEPlaylist() {
        val b = Biblioteca(ApplicationProvider.getApplicationContext<CifrasApp>())
        comDrive(mutableMapOf("a" to ("Luz da Estrela (D).txt" to CANTO), "b" to ("Ação de Graças.txt" to "C   G\nObrigado, Senhor\n"))) { link ->
            runBlocking { b.conectar(link) }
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
        val b = Biblioteca(ApplicationProvider.getApplicationContext<CifrasApp>())
        comDrive(mutableMapOf("a" to ("Alfa.txt" to "C\nUm"), "b" to ("Beta.txt" to "C\nDois"))) { link ->
            runBlocking { b.conectar(link) }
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

    @Test fun filtros() {
        fun m(t: String, env: Long, tam: Long, f: Formato = Formato.PDF) = Musica(t, t, f, tam, env, env)
        val l = listOf(m("Ésta", 3, 10), m("abba", 1, 30), m("Zelo", 2, 5, Formato.GOOGLE), m("04 - Bem", 4, 20))
        fun Filtro.t() = aplicar(l, 5).map { it.titulo }
        assertEquals(listOf("abba", "04 - Bem", "Ésta", "Zelo"), Filtro().t())
        assertEquals(listOf("04 - Bem", "Ésta", "Zelo", "abba"), Filtro(ordem = Ordem.ENVIO, decrescente = true).t())
        assertEquals(listOf("Zelo", "Ésta", "04 - Bem", "abba"), Filtro(ordem = Ordem.TAMANHO).t())
        assertEquals(listOf("Ésta"), Filtro(letra = 'E').t())
        assertEquals(listOf("Ésta"), Filtro(busca = "ESTA").t())
        assertEquals(listOf("Zelo"), Filtro(formatos = setOf(Formato.GOOGLE)).t())
    }

    @Test fun linkDaConexao() {
        assertEquals("https://script.google.com/macros/s/AKf-x_1/exec", Drive.linkValido(" https://script.google.com/macros/s/AKf-x_1/exec?x=1 "))
        assertNull(Drive.linkValido("https://exemplo.com/macros/s/1/exec"))
    }
}
