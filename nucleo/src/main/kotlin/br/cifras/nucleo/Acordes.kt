package br.cifras.nucleo

/** Um tom, maior ou menor. [indice] vai de 0 (C) a 11 (B). */
data class Tom(val indice: Int, val menor: Boolean) {
    /** Tons cuja escrita usual é com bemóis. */
    val usaBemol: Boolean get() = if (menor) indice in BEMOL_MENOR else indice in BEMOL_MAIOR
    val nome: String get() = nomeDaNota(indice, usaBemol) + if (menor) "m" else ""

    fun transpor(semitons: Int) = Tom(Math.floorMod(indice + semitons, 12), menor)

    companion object {
        private val BEMOL_MAIOR = setOf(1, 3, 5, 8, 10)  // Db Eb F Ab Bb
        private val BEMOL_MENOR = setOf(0, 2, 3, 5, 7, 10) // Cm Dm Ebm Fm Gm Bbm

        fun ler(texto: String): Tom? {
            val m = Regex("([A-G][#b♯♭]?)(m?)").matchEntire(texto.trim()) ?: return null
            return Tom(indiceDaNota(m.groupValues[1]), m.groupValues[2] == "m")
        }
    }
}

private val SUSTENIDOS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
private val BEMOIS = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")

fun nomeDaNota(indice: Int, bemol: Boolean): String = (if (bemol) BEMOIS else SUSTENIDOS)[Math.floorMod(indice, 12)]

fun indiceDaNota(nota: String): Int {
    val base = when (nota[0]) { 'C' -> 0; 'D' -> 2; 'E' -> 4; 'F' -> 5; 'G' -> 7; 'A' -> 9; else -> 11 }
    val acidente = when (nota.getOrNull(1)) { '#', '♯' -> 1; 'b', '♭' -> -1; else -> 0 }
    return Math.floorMod(base + acidente, 12)
}

object Acordes {
    private const val NOTA = "[A-G][#b♯♭]?"
    private const val SUFIXO =
        "(?:maj|min|dim|aug|sus|add|omit|no(?=\\d)|m|M|º|°|ø|Δ|\\+|-(?=\\d|$|/|\\))|[#b♯♭](?=\\d)|\\d{1,2}[+-]?|/(?=[#b♯♭]?\\d)|\\([\\d#b♯♭+\\-/,Mmajdsu]*\\))*"
    private val ACORDE = Regex("($NOTA)($SUFIXO)(?:/($NOTA))?")

    fun ehAcorde(texto: String): Boolean = ACORDE.inteiro(limpar(texto))

    /** Tira parênteses soltos em volta do acorde, como em "(Em" ou "(C)". */
    fun limpar(texto: String): String {
        var t = texto.trim().trimEnd(',', ';', '.')
        if (t.startsWith("(")) t = t.drop(1)
        if (t.endsWith(")") && t.count { it == '(' } < t.count { it == ')' }) t = t.dropLast(1)
        return t
    }

    fun ehMenor(acorde: String): Boolean {
        val s = ACORDE.matchEntire(limpar(acorde))?.groupValues?.get(2) ?: return false
        return (s.startsWith("m") && !s.startsWith("maj")) || s.startsWith("-")
    }

    fun raiz(acorde: String): Int? = ACORDE.matchEntire(limpar(acorde))?.let { indiceDaNota(it.groupValues[1]) }

    fun transpor(texto: String, semitons: Int, bemol: Boolean): String {
        if (Math.floorMod(semitons, 12) == 0) return texto
        val nucleo = limpar(texto)
        val m = ACORDE.matchEntire(nucleo) ?: return texto
        fun mover(n: String) = nomeDaNota(indiceDaNota(n) + semitons, bemol)
        val (raiz, sufixo, baixo) = m.destructured
        val novo = mover(raiz) + sufixo + if (baixo.isEmpty()) "" else "/" + mover(baixo)
        return texto.replaceFirst(nucleo, novo)
    }

    /** Tom mais provável, pelas notas do campo harmônico e pelo primeiro e último acordes. */
    fun detectarTom(acordes: List<String>): Tom? {
        val lista = acordes.mapNotNull { a -> raiz(a)?.let { it to ehMenor(a) } }
        if (lista.isEmpty()) return null
        fun peso(tom: Tom, raiz: Int, menor: Boolean): Double {
            val grau = Math.floorMod(raiz - tom.indice, 12)
            return if (!tom.menor) when (grau to menor) {
                0 to false -> 1.6; 7 to false -> 1.2; 5 to false -> 1.1
                9 to true -> 0.9; 2 to true -> 0.9; 4 to true -> 0.8
                2 to false, 9 to false, 4 to false -> 0.2 // dominantes secundárias
                else -> -0.8
            } else when (grau to menor) {
                0 to true -> 1.6; 7 to false -> 1.3; 5 to true -> 1.1; 7 to true -> 0.8
                8 to false -> 0.9; 3 to false -> 0.9; 10 to false -> 0.8
                else -> -0.8
            }
        }
        val n = lista.size.toDouble()
        return (0..11).flatMap { listOf(Tom(it, false), Tom(it, true)) }.maxByOrNull { tom ->
            fun tonica(a: Pair<Int, Boolean>) = a.first == tom.indice && a.second == tom.menor
            lista.sumOf { (r, m) -> peso(tom, r, m) } / n +
                (if (tonica(lista.first())) 0.25 else 0.0) + (if (tonica(lista.last())) 0.35 else 0.0)
        }
    }
}
