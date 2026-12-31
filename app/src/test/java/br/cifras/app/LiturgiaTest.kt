package br.cifras.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import br.cifras.app.dados.*
import br.cifras.app.ui.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.time.LocalDate
import java.time.YearMonth
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class LiturgiaTest {
    @get:Rule val tela = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<CifrasApp>()

    private fun hasClickLabel(t: String) = SemanticsMatcher("ação $t") { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.OnClick)?.label == t }

    private fun foto(nome: String) {
        val pasta = System.getenv("FOTOS") ?: return
        val v = tela.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        tela.runOnIdle { v.draw(Canvas(b)) }
        File(pasta, "$nome.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun musicas(vararg t: String) = t.map { Musica(it, it, Formato.GOOGLE, 0) }
    private fun nomes(d: DiaLiturgico, c: Classe, m: List<Musica>) = sugerir(d, c, m, classesDe(m, emptyMap())).map { it.titulo }

    @Test fun calendarioCompletoECorreto() {
        val c = CalendarioLiturgico(app)
        var d = LocalDate.of(2026, 1, 1)
        while (d.year < 2036) { assertEquals(d, c.dia(d)!!.data); d = d.plusDays(1) }
        assertNull(c.dia(LocalDate.of(2036, 1, 1)))
        fun ver(a: Int, m: Int, dia: Int) = c.dia(LocalDate.of(a, m, dia))!!
        ver(2027, 3, 28).let { assertEquals("Domingo da Páscoa", it.nome); assertEquals(Tempo.PASCOA, it.tempo); assertEquals('B', it.ano) }
        assertEquals("Domingo da Páscoa", ver(2026, 4, 5).nome); assertEquals("Domingo da Páscoa", ver(2030, 4, 21).nome)
        assertEquals("CINZAS", ver(2027, 2, 10).marca)
        assertEquals(CorLiturgica.ROSA, ver(2026, 12, 13).cor); assertEquals(CorLiturgica.ROSA, ver(2027, 3, 7).cor)
        assertEquals('A', ver(2026, 11, 28).ano); assertEquals('B', ver(2026, 11, 29).ano)
        assertEquals(CorLiturgica.VERMELHO, ver(2027, 5, 16).cor); assertEquals("Corpus Christi", ver(2027, 5, 27).nome)
        assertTrue("Aparecida" in ver(2027, 10, 12).nome); assertEquals("MARIA", ver(2027, 10, 12).marca)
        val dez = c.mes(YearMonth.of(2026, 12)).filter { it.destaque }.map { it.data.dayOfMonth }
        assertEquals(listOf(6, 8, 13, 20, 24, 25, 27), dez) // as mesmas da imagem de referência
    }

    @Test fun sugestoesRespeitamOTempo() {
        val c = CalendarioLiturgico(app)
        fun dia(a: Int, m: Int, d: Int) = c.dia(LocalDate.of(a, m, d))!!
        val m = musicas("Vigia Esperando a Aurora ( 588 )", "Cristãos, Vinde Todos", "Eis o Tempo de Converação (2022)", "Manda Teus Anjos", "Hosana Hei (415)", "Aleluia! Alguém do Povo Exclama!", "Louvor e Glória a Ti, Senhor", "Povo de Deus foi Assim", "Povo de Deus, foi assim", "Manda Teus Anjos (C)")
        assertEquals(listOf("Vigia Esperando a Aurora ( 588 )", "Manda Teus Anjos"), nomes(dia(2026, 12, 6), Classe.ENTRADA, m))
        assertEquals(listOf("Cristãos, Vinde Todos", "Manda Teus Anjos"), nomes(dia(2026, 12, 27), Classe.ENTRADA, m))
        assertEquals("Eis o Tempo de Converação (2022)", nomes(dia(2027, 2, 21), Classe.ENTRADA, m).first())
        assertEquals("Hosana Hei (415)", nomes(dia(2027, 3, 21), Classe.ENTRADA, m).first())
        assertEquals(listOf("Louvor e Glória a Ti, Senhor"), nomes(dia(2027, 2, 21), Classe.ACLAMACAO, m))
        assertEquals(listOf("Aleluia! Alguém do Povo Exclama!"), nomes(dia(2027, 7, 11), Classe.ACLAMACAO, m))
        assertEquals(setOf("Santo (2075)", "Santo (Pe. Cleidimar)"), nomes(dia(2027, 7, 11), Classe.SANTO, musicas("Santo (2075)", "Cópia de Santo (2075)", "Santo  (Pe. Cleidimar)")).map { it.removePrefix("Cópia de ") }.toSet())
        assertFalse(temGloria(dia(2026, 12, 6))); assertFalse(temGloria(dia(2027, 2, 21))); assertFalse(temGloria(dia(2027, 7, 14)))
        assertTrue(temGloria(dia(2026, 12, 27))); assertTrue(temGloria(dia(2026, 12, 8))); assertTrue(temGloria(dia(2027, 3, 25))); assertTrue(temGloria(dia(2027, 7, 11)))
        assertFalse(Momento.ENTRADA in momentos(dia(2027, 3, 26))); assertTrue(Momento.NOSSA_SENHORA in momentos(dia(2027, 10, 12)))
        System.getenv("NOMES")?.let { n ->
            val l = File(n).readLines().map { Musica(it, it, Formato.GOOGLE, 0) }
            for ((a, b, e) in listOf(Triple(2026, 12, 13), Triple(2026, 12, 25), Triple(2027, 1, 3), Triple(2027, 2, 10), Triple(2027, 2, 21), Triple(2027, 3, 21), Triple(2027, 3, 25), Triple(2027, 3, 26), Triple(2027, 3, 28), Triple(2027, 5, 16), Triple(2027, 7, 11), Triple(2027, 7, 18), Triple(2027, 10, 12))) {
                println("SUG == ${dia(a, b, e).data} ${dia(a, b, e).nome}")
                for (x in momentos(dia(a, b, e))) x.classe?.let { k -> println("SUG ${x.rotulo}: " + nomes(dia(a, b, e), k, l).let { z -> z.take(5).joinToString(" / ") + " (${z.size})" }) }
            }
        }
    }

    @Test fun sugestoesSeguemOsTemasDasLeituras() {
        val c = CalendarioLiturgico(app)
        val d = c.dia(LocalDate.of(2027, 7, 18))!! // domingo do Tempo Comum
        val m = musicas("Pelos Prados e Campinas (593)", "Pescador de Homens (2072)", "Eu Sou o Pão da Vida", "Tudo É do Pai", "Vigia Esperando a Aurora ( 588 )")
        val todas = m.associate { it.id to setOf(Classe.COMUNHAO) }
        fun primeira(evangelho: String, refrao: String = "") = sugerir(d, Classe.COMUNHAO, m, todas, temasDoDia(d, evangelho, refrao)).first().titulo
        assertEquals("Pelos Prados e Campinas (593)", primeira("O pastor chama as ovelhas. As ovelhas ouvem o pastor.", "O Senhor é o pastor"))
        assertEquals("Pescador de Homens (2072)", primeira("Segui-me. Eles eram pescadores e o seguiram."))
        assertEquals("Eu Sou o Pão da Vida", primeira("Partiu os pães. O pão matou a fome."))
        assertEquals("Tudo É do Pai", primeira("O pai teve compaixão. Perdoai. Há alegria por um pecador que se converte."))
        assertFalse("Vigia Esperando a Aurora ( 588 )" in sugerir(d, Classe.COMUNHAO, m, todas, temasDoDia(d, "Vigiai! Ficai preparados e vigilantes.")).map { it.titulo }) // só no Advento
        // O nome da celebração já dá o tema, mesmo sem internet.
        assertTrue(Tema.FAMILIA in temasDoDia(c.dia(LocalDate.of(2026, 12, 27))!!))
        // Na Quaresma as do tempo continuam na frente.
        val q = c.dia(LocalDate.of(2027, 2, 21))!!
        assertEquals("Perdoa-me", sugerir(q, Classe.COMUNHAO, musicas("Eu Sou o Pão da Vida", "Perdoa-me"), listOf("Eu Sou o Pão da Vida", "Perdoa-me").associateWith { setOf(Classe.COMUNHAO) }, temasDoDia(q, "Pão, pães, pão e pão.")).first().titulo)
    }

    @Test fun etiquetasEscondidasNoNome() {
        val e = Etiquetas(setOf("QUARESMA", "PAIXAO"), true, setOf(Tema.CRUZ, Tema.TRINDADE))
        val nome = "Canto Inventado (12)" + esconder(setOf(Classe.COMUNHAO)) + esconderEtiquetas(e)
        for (n in listOf(nome, "$nome.pdf")) Musica("x", n, Formato.PDF, 0).let { assertEquals("Canto Inventado (12)", it.titulo); assertEquals(setOf(Classe.COMUNHAO), it.sugeridas); assertEquals(e, it.etiquetas) }
        assertNull(etiquetasDoNome("Canto" + esconder(setOf(Classe.COMUNHAO))))
        val c = CalendarioLiturgico(app); val m = Musica("x", nome, Formato.GOOGLE, 0)
        assertEquals(0, sugerir(c.dia(LocalDate.of(2027, 7, 18))!!, Classe.COMUNHAO, listOf(m), classesDe(listOf(m), emptyMap())).size)
        assertEquals(1, sugerir(c.dia(LocalDate.of(2027, 2, 21))!!, Classe.COMUNHAO, listOf(m), classesDe(listOf(m), emptyMap())).size)
    }

    /** Só com LEITURAS (pasta de respostas do serviço) e NOMES: mostra as sugestões de dias de verdade. */
    @Test fun diasDeVerdade() {
        val pasta = System.getenv("LEITURAS") ?: return
        val c = CalendarioLiturgico(app)
        val l = File(System.getenv("NOMES")!!).readLines().map { Musica(it, it, Formato.GOOGLE, 0) }
        File(pasta).listFiles()!!.sorted().forEach { f ->
            val j = org.json.JSONObject(f.readText()).getJSONObject("leituras"); val d = c.dia(LocalDate.parse(f.nameWithoutExtension))!!
            fun t(p: String, k: String = "texto") = j.optJSONArray(p)?.optJSONObject(0)?.optString(k).orEmpty()
            val temas = temasDoDia(d, t("evangelho"), t("salmo", "refrao"), t("primeiraLeitura"), t("segundaLeitura"))
            println("DIA ${d.data} ${d.nome} [${t("evangelho", "referencia")}] ${temas.keys.joinToString(" ")}")
            for (k in listOf(Classe.ENTRADA, Classe.OFERTORIO, Classe.COMUNHAO, Classe.FINAL)) println("DIA    ${k.rotulo}: " + sugerir(d, k, l, classesDe(l, emptyMap()), temas).take(3).joinToString(" / ") { it.titulo })
        }
    }

    @Test fun numerosDosVersiculos() {
        assertEquals(listOf("12", "3b", "16", "3", "4", "24"), VERSICULO.findAll("12Vós sois 3bNinguém 16mas 3e disse-me, 4a Palavra.,24Antes. Narrador 1: 40 dias").map { it.value }.toList())
    }

    /** Serviço de mentira, com textos inventados. */
    private fun comLeituras(bloco: (Biblioteca) -> Unit) {
        val s = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        var quedas = 1
        thread(isDaemon = true) {
            while (!s.isClosed) runCatching {
                s.accept().use { c ->
                    val q = c.getInputStream().bufferedReader().readLine()
                    val (d, m, a) = Regex("dia=(\\d+)&mes=(\\d+)&ano=(\\d+)").find(q)!!.destructured
                    fun l(r: String, x: String = "") = """{"referencia":"$r","titulo":"Leitura de teste","texto":"Naquele tempo: 12Palavra inventada para o teste. 13Outra frase."$x}"""
                    val (codigo, corpo) = when {
                        d == "28" && quedas-- > 0 -> "500 Erro" to "{}"
                        d == "29" -> "404 Not Found" to """{"erro":"nada"}"""
                        else -> "200 OK" to """{"data":"${d.padStart(2, '0')}/${m.padStart(2, '0')}/$a","novo":1,"leituras":{"primeiraLeitura":[${l("Is 1, 1-3")}],"salmo":[{"referencia":"Sl 127(128)","refrao":"Refrão inventado!","texto":"— Verso"}],"segundaLeitura":[${l("Cl 3, 12-21")}],"evangelho":[${l("Lc 2, 22-40 (mais longo)")},${l("Lc 2, 22.39-40 (mais breve)")}],"extras":null}}"""
                    }
                    val b = corpo.toByteArray()
                    c.getOutputStream().write("HTTP/1.1 $codigo\r\nConnection: close\r\nContent-Length: ${b.size}\r\n\r\n".toByteArray() + b)
                }
            }
        }
        try { bloco(Biblioteca(app, leituras = LeiturasOnline(System.getenv("REAL") ?: "http://127.0.0.1:${s.localPort}"))) } finally { s.close() }
    }

    private fun gravarLista() {
        val nomes = System.getenv("NOMES")?.let { File(it).readLines() } ?: listOf("Cristãos, Vinde Todos", "Manda Teus Anjos", "Kyrie Eleison", "Vinde Cristãos", "Santo (2075)", "Cordeiro de Deus", "Eis o Pão da Vida")
        File(app.filesDir, "lista.json").writeText(kotlinx.serialization.json.Json.encodeToString(nomes.map { Musica(it, it, Formato.GOOGLE, 0) }))
        File(app.filesDir, "pessoal.json").writeText("""{"pasta":"x"}""")
    }

    @Test fun doCalendarioAteAMusica() {
        gravarLista()
        comLeituras { b ->
            var escuro by mutableStateOf(false); var data by mutableStateOf<LocalDate?>(null); var musica: String? = null
            tela.setContent { Tema(escuro) { androidx.compose.material3.Surface {
                if (data == null) androidx.compose.foundation.layout.Column { CalendarioDaLiturgia(b.calendario, { data = it }, LocalDate.of(2026, 12, 26)) }
                else TelaMissa(b, data!!, { data = null }) { musica = it }
            } } }
            tela.waitForIdle(); foto("40-calendario")
            tela.onNodeWithText("Dezembro 2026").assertIsDisplayed()
            tela.runOnIdle { escuro = true }; tela.waitForIdle(); foto("41-escuro"); tela.runOnIdle { escuro = false }
            repeat(3) { tela.onNodeWithContentDescription("Próximo mês").performClick(); tela.waitForIdle() }; foto("42-marco")
            tela.onNodeWithText("Março 2027").performClick(); tela.waitForIdle() // volta para hoje
            tela.onNodeWithContentDescription("27, Sagrada Família, Branco").performClick()
            tela.waitForIdle(); foto("43-missa")
            tela.onNodeWithText("Tempo do Natal • Ano B • Festa • Cor: branco").assertIsDisplayed()
            val lista = tela.onAllNodes(hasScrollAction()).onFirst()
            fun ir(t: String) { lista.performScrollToNode(hasText(t, substring = true)); tela.waitForIdle() }
            tela.waitUntil(30000) { runCatching { ir("Primeira leitura") }.isSuccess }
            tela.onAllNodes(hasClickLabel("Ler")).onFirst().performClick(); tela.waitForIdle(); foto("47-leitura"); ir("Salmo")
            tela.onAllNodesWithText("Sl 127", substring = true).onFirst().performClick(); tela.waitForIdle(); foto("44-salmo")
            tela.onNodeWithText("— ", substring = true).assertExists()
            ir("mais longo"); ir("Comunhão"); foto("45-fim"); ir("Leituras do serviço")
            ir("Cristãos, Vinde Todos"); tela.onAllNodesWithText("Cristãos, Vinde Todos").onFirst().performClick(); tela.runOnIdle { assertEquals("Cristãos, Vinde Todos", musica) }
            if (System.getenv("REAL") == null) {
                tela.onNodeWithContentDescription("Próximo dia").performClick()
                tela.waitUntil(5000) { tela.onAllNodesWithContentDescription("Voltar").fetchSemanticsNodes().isNotEmpty() }
                lista.let { tela.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Leituras")) }
                tela.waitUntil(5000) { tela.onAllNodesWithText("Tentar de novo").fetchSemanticsNodes().isNotEmpty() }
                tela.onNodeWithText("Tentar de novo").performClick()
                tela.waitUntil(5000) { tela.onAllNodesWithText("Is 1, 1-3").fetchSemanticsNodes().isNotEmpty() }
                tela.onNodeWithContentDescription("Próximo dia").performClick(); tela.waitForIdle()
                tela.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Leituras"))
                tela.waitUntil(5000) { tela.onAllNodesWithText("As leituras deste dia ainda não foram publicadas na internet.").fetchSemanticsNodes().isNotEmpty() }
            }
        }
    }

    @Test fun abaNoInicio() {
        gravarLista()
        comLeituras { b ->
            tela.setContent { Tema { androidx.compose.material3.Surface { Navegacao(b) } } }
            tela.onNodeWithText("Liturgia").performClick(); tela.waitForIdle()
            tela.onNodeWithText("Celebrações em destaque").assertExists(); foto("46-aba")
        }
    }
}
