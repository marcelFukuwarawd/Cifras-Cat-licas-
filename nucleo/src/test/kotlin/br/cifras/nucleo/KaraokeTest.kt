package br.cifras.nucleo

import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.*

private const val CANTO = "D                  A7        Bm\nLuz da estrela, vem guiar\n       G        A7      D    D7\nNosso barco sobre o mar\n"
private const val TAXA = 44100

class KaraokeTest {
    private val sons = mutableMapOf<String, ShortArray?>()
    private fun banda(c: Cifra, m: Compasso, t: Timbre, tom: Int = 0) = Banda(c.passos(m), m, TAXA) { a -> sons.getOrPut(a) { Violao.formas(a).firstOrNull()?.let { Violao.som(it, TAXA) } } }.also { it.timbre = t; it.tom = tom }
    private fun tudo(b: Banda, limite: Int = 60): ShortArray {
        val partes = mutableListOf<ShortArray>()
        while (!b.acabou && partes.size * 2048 < TAXA * limite) partes += ShortArray(2048).also(b::preencher)
        return ShortArray(partes.size * 2048) { partes[it / 2048][it % 2048] }
    }
    /** Força da nota [midi] num trecho do som. */
    private fun forca(s: ShortArray, de: Double, midi: Int): Double {
        val f = 440 * Math.pow(2.0, (midi - 69) / 12.0); val i0 = (de * TAXA).toInt(); val n = 16384
        var re = 0.0; var im = 0.0
        for (i in 0 until n) { val w = 0.5 - 0.5 * cos(2 * PI * i / n); val x = s[i0 + i] * w; re += x * cos(2 * PI * f * i / TAXA); im += x * sin(2 * PI * f * i / TAXA) }
        return sqrt(re * re + im * im) / n
    }

    @Test fun cadaLinhaOcupaCompassosInteiros() {
        val c = LeitorCifra.ler(CANTO)
        for (m in Compasso.entries) {
            val p = c.passos(m)
            assertEquals(listOf("D", "A7", "Bm", "G", "A7", "D", "D7"), p.map { it.acorde }, m.rotulo)
            assertTrue(p.all { it.tempos > 0 })
            for ((l, doVerso) in p.groupBy { it.linha }) {
                assertEquals(0, doVerso.sumOf { it.tempos } % m.tempos, "${m.rotulo} linha $l $p")
                var t = 0
                for (x in doVerso) { if (x.tempos >= m.tempos) assertEquals(0, t % m.tempos, "${m.rotulo} $p"); t += x.tempos }
            }
        }
    }

    @Test fun versoQueComecaAntesDoAcordeTambemToca() {
        val c = LeitorCifra.ler("      D            A\n1. Um dia de alegria,\n     G        D\nCantarei ao Senhor\n")
        assertEquals(listOf("D", "A", "G", "D"), c.passos(Compasso.QUATRO).map { it.acorde })
    }

    @Test fun estrofeSemCifraUsaOsAcordesDaAnterior() {
        val c = LeitorCifra.ler("C      G\n1. Vem cantar comigo\nF     C\nVem louvar ao Pai\n\nAm    Dm\nRefrao diferente aqui\n\n2. Vem rezar comigo\nVem servir ao Pai\n\nIntro: G  D  2x\n")
        val porLinha = c.passos(Compasso.QUATRO).groupBy({ c.linhas[it.linha].texto }, { it.acorde })
        assertEquals(listOf("C", "G"), porLinha["2. Vem rezar comigo"]); assertEquals(listOf("F", "C"), porLinha["Vem servir ao Pai"])
        assertEquals(listOf("G", "D"), porLinha.values.last()) // o "2x" não é acorde
        assertEquals(Compasso.TRES, LeitorCifra.ler("Compasso: 3/4\nC\nUm verso").compassoEscrito()); assertNull(c.compassoEscrito())
    }

    @Test fun duracaoSegueOAndamento() {
        val c = LeitorCifra.ler(CANTO)
        for (m in Compasso.entries) for (t in Timbre.entries) {
            val s = tudo(banda(c, m, t)); val esperado = c.passos(m).sumOf { it.tempos } * 60.0 / m.andamento + 1.8
            assertEquals(esperado, s.size / TAXA.toDouble(), 0.1, "${m.rotulo} $t")
            assertTrue(s.maxOf { Math.abs(it.toInt()) } in 8000..31000, "$t ${s.maxOf { Math.abs(it.toInt()) }}")
            assertTrue(s.takeLast(2000).all { Math.abs(it.toInt()) < 400 }, "$t termina em silêncio")
        }
    }

    @Test fun tocaAsNotasDoAcordeNoTomEscolhido() {
        val c = LeitorCifra.ler("C\nLa la la la la la la la\n")
        for (t in listOf(Timbre.ORGAO, Timbre.VIOLINO)) for (tom in listOf(0, 2, -3)) {
            val s = tudo(banda(c, Compasso.QUATRO, t, tom))
            val classes = (0..11).map { n -> (64..75).filter { it % 12 == n }.sumOf { forca(s, 1.0, it) } }
            val certas = listOf(0, 4, 7).map { Math.floorMod(it + tom, 12) }
            val fraca = certas.minOf { classes[it] }; val errada = (0..11).filter { it !in certas }.maxOf { classes[it] }
            assertTrue(fraca > errada * 2.5, "$t $tom $classes")
        }
    }

    @Test fun mudaTomETimbreNoMeio() {
        val c = LeitorCifra.ler("C\nLa la la la la la la la\n")
        val b = banda(c, Compasso.QUATRO, Timbre.ORGAO)
        val s = ShortArray(TAXA).also(b::preencher); assertTrue(forca(s, 0.4, 64) > 5 * forca(s, 0.4, 66))
        b.tom = 2; b.preencher(ShortArray(TAXA / 2)); b.preencher(s)
        assertTrue(forca(s, 0.0, 66) > 5 * forca(s, 0.0, 64)); assertEquals(0, b.atual)
        b.timbre = Timbre.VIOLAO; b.preencher(s); assertTrue(s.any { it > 2000 })
        b.irPara(0); assertFalse(b.acabou); b.irPara(99); assertTrue(tudo(b).size < TAXA * 2)
    }

    /** SOM=/pasta [SOM_CIFRA=arquivo]: grava os três timbres para ouvir. */
    @Test fun gravar() {
        val pasta = File(System.getenv("SOM") ?: return)
        val c = LeitorCifra.ler(System.getenv("SOM_CIFRA")?.let { Extratores.extrair(it, File(it).readBytes()) } ?: CANTO)
        for (m in listOf(Compasso.QUATRO, Compasso.TRES)) for (t in Timbre.entries) {
            val b = banda(c, m, t); val t0 = System.nanoTime(); val s = tudo(b)
            println("SOM ${m.rotulo} $t ${s.size / TAXA} s, calculado em ${(System.nanoTime() - t0) / 1_000_000} ms")
            File(pasta, "${t.name}-${m.tempos}.raw").outputStream().buffered().use { o -> s.forEach { o.write(it.toInt() and 255); o.write(it.toInt() shr 8) } }
        }
    }

    /** CIFRAS=/pasta/com/docx: confere a sequência das músicas de verdade. */
    @Test fun musicasReais() {
        val pasta = File(System.getenv("CIFRAS") ?: return)
        for (f in pasta.listFiles()!!.filter { it.extension == "docx" }) {
            val c = LeitorCifra.ler(Extratores.extrair(f.name, f.readBytes()), f.nameWithoutExtension)
            val p = c.passos(Compasso.QUATRO)
            val comAcorde = c.linhas.indices.filter { i -> c.linhas[i].acordes.any { Violao.notas(it.texto) != null } }
            for (m in Compasso.entries) assertEquals(emptyList(), comAcorde - c.passos(m).map { it.linha }.toSet(), "${f.name} ${m.rotulo}: linha com acorde que não toca")
            println("REAL ${p.size} acordes ${p.sumOf { it.tempos } * 60 / 76} s ${c.linhas.count { it.tipo == TipoLinha.LETRA }} versos ${comAcorde.size} com acorde: ${c.linhas.firstOrNull { it.tipo == TipoLinha.LETRA }?.texto?.take(40)}")
        }
    }
}
