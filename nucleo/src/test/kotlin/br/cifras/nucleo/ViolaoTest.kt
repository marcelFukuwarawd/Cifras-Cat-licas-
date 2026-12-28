package br.cifras.nucleo

import kotlin.test.*

private fun Forma.texto() = casas.joinToString("") { if (it < 0) "x" else if (it > 9) "($it)" else "$it" }
private val CORDAS = listOf(4, 9, 2, 7, 11, 4)

class ViolaoTest {
    /** Inspeção manual: ACORDES="G C7M" ./gradlew :nucleo:test --tests '*ViolaoTest*' -i */
    @Test fun mostrar() {
        (System.getenv("ACORDES") ?: return).split(' ').forEach { a -> println("FORMAS $a  " + Violao.formas(a).joinToString("  ") { it.texto() + (if (it.pestana != null) "p" else "") + ":" + it.dedos.joinToString("") }) }
    }

    @Test fun comecaPelaFormaClassica() = mapOf(
        "C" to "x32010", "D" to "xx0232", "E" to "022100", "F" to "133211", "G" to "320003", "A" to "x02220", "B" to "x24442", "Bb" to "x13331",
        "Am" to "x02210", "Bm" to "x24432", "C#m" to "x46654", "Dm" to "xx0231", "Em" to "022000", "F#m" to "244222", "Gm" to "355333", "Cm" to "x35543",
        "A7" to "x02020", "B7" to "x21202", "C7" to "x32310", "D7" to "xx0212", "E7" to "020100", "G7" to "320001", "D7M" to "xx0222", "A4" to "x02230",
        "G/B" to "x20003", "D/F#" to "200232", "A9" to "x02200", "C4" to "x33011", "A#" to "x13331",
    ).forEach { (a, f) -> assertEquals(f, Violao.formas(a).first().texto(), a) }

    @Test fun variaPeloBraco() {
        assertEquals(listOf("320003", "355433"), Violao.formas("G").take(2).map { it.texto() })
        for (a in listOf("C", "D", "E", "F", "G", "A", "B", "Am", "Em", "Dm")) assertTrue(Violao.formas(a).size >= 2, a)
    }

    @Test fun qualquerTomTemFormaTocavelComAsNotasCertas() {
        val tipos = mapOf(
            "" to setOf(0, 4, 7), "m" to setOf(0, 3, 7), "7" to setOf(0, 4, 7, 10), "m7" to setOf(0, 3, 7, 10), "7M" to setOf(0, 4, 7, 11), "7+" to setOf(0, 4, 7, 11), "maj7" to setOf(0, 4, 7, 11),
            "4" to setOf(0, 5, 7), "sus" to setOf(0, 5, 7), "7/4" to setOf(0, 5, 7, 10), "9" to setOf(0, 2, 4, 7), "m7(5-)" to setOf(0, 3, 6, 10), "ø" to setOf(0, 3, 6, 10), "º" to setOf(0, 3, 6, 9), "°" to setOf(0, 3, 6, 9), "dim" to setOf(0, 3, 6, 9),
            "6" to setOf(0, 4, 7, 9), "m6" to setOf(0, 3, 7, 9), "5+" to setOf(0, 4, 8), "7(9)" to setOf(0, 2, 4, 7, 10), "7/9" to setOf(0, 2, 4, 7, 10), "7(b9)" to setOf(0, 1, 4, 7, 10), "m7/11" to setOf(0, 3, 5, 7, 10), "7(13)" to setOf(0, 4, 7, 9, 10), "5" to setOf(0, 7),
        )
        for (raiz in listOf("C", "C#", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")) for ((tipo, notas) in tipos) {
            val a = raiz + tipo; val formas = Violao.formas(a); val tonica = indiceDaNota(raiz)
            assertTrue(formas.isNotEmpty(), a)
            for (f in formas) {
                val sons = f.casas.mapIndexedNotNull { i, c -> if (c < 0) null else Math.floorMod(CORDAS[i] + c - tonica, 12) }
                assertTrue(notas.containsAll(sons), "$a ${f.texto()}"); assertEquals(0, sons.first(), "$a ${f.texto()}")
                assertTrue((notas - sons.toSet() - setOf(7, if (tipo == "9") 4 else 7)).isEmpty(), "falta nota em $a ${f.texto()}")
                assertTrue(f.dedos.all { it in 0..4 } && f.dedos.indices.filter { f.dedos[it] > 1 }.groupBy { f.dedos[it] }.values.all { g -> g.size == 1 || g == listOf(3, 4, 5) && g.map { f.casas[it] }.toSet().size == 1 }, "$a ${f.texto()} ${f.dedos}")
                assertTrue(f.casas.all { it < f.inicio + Forma.CASAS }, "$a ${f.texto()}")
            }
        }
    }

    @Test fun baixoTrocadoFicaNaCordaMaisGrave() {
        for (r in listOf("C", "D", "E", "F", "G", "A", "B", "Am", "Dm", "F#m")) for (b in listOf("C", "D", "E", "F#", "G", "A", "B")) {
            val formas = Violao.formas("$r/$b")
            assertTrue(formas.isNotEmpty(), "$r/$b")
            for (f in formas) { val i = f.casas.indexOfFirst { it >= 0 }; assertEquals(indiceDaNota(b), (CORDAS[i] + f.casas[i]) % 12, "$r/$b") }
        }
        assertTrue(Violao.formas("final").isEmpty()); assertTrue(Violao.formas("2x").isEmpty())
    }

    @Test fun somAfinado() {
        // Uma corda por vez: o período medido tem de ser o da nota
        for ((corda, hz) in listOf(0 to 82.41, 1 to 110.0, 3 to 196.0, 5 to 329.63)) for (casa in listOf(0, 7, 12)) {
            val s = Violao.som(Forma(List(6) { if (it == corda) casa else -1 }, List(6) { 0 }, null))
            assertTrue(s.maxOf { Math.abs(it.toInt()) } in 20000..32000)
            val f = hz * Math.pow(2.0, casa / 12.0); val esperado = 44100 / f; val voltas = 20
            fun igual(d: Int) = (0 until 6000).sumOf { s[8000 + it].toDouble() * s[8000 + it + d] }
            val melhor = ((esperado * voltas * 0.985).toInt()..(esperado * voltas * 1.015).toInt()).maxBy(::igual)
            assertEquals(1.0, melhor / (esperado * voltas), 0.004, "corda $corda casa $casa") // menos de 7 centésimos de semitom
        }
    }
}
