package br.cifras.nucleo

/**
 * Em arquivos com fonte proporcional os acordes são posicionados visualmente, então contar
 * caracteres os desloca. Aqui cada acorde vai para a coluna da letra que está embaixo dele.
 */
object Alinhador {
    class LinhaMedida(val texto: String, val x: DoubleArray)

    fun alinhar(linhas: List<LinhaMedida>): List<String> {
        val saida = linhas.map { it.texto }.toMutableList()
        for (i in linhas.indices) {
            val acordes = LeitorCifra.acordesDaLinha(linhas[i].texto) ?: continue
            val letra = linhas.getOrNull(i + 1) ?: continue
            if (letra.texto.isBlank() || LeitorCifra.acordesDaLinha(letra.texto) != null) continue
            if (acordes.first().coluna > linhas[i].texto.indexOfFirst { !it.isWhitespace() }) continue // tem rótulo
            val sb = StringBuilder()
            for (a in acordes) {
                val alvo = colunaEm(letra, linhas[i].x[a.coluna])
                val coluna = maxOf(alvo, if (sb.isEmpty()) 0 else sb.length + 1)
                sb.append(" ".repeat(coluna - sb.length)).append(a.texto)
            }
            saida[i] = sb.toString()
        }
        return saida
    }

    private fun colunaEm(l: LinhaMedida, x: Double): Int {
        val n = l.texto.length
        if (n == 0) return 0
        val largura = if (n > 1) (l.x[n - 1] - l.x[0]) / (n - 1) else 6.0
        if (x > l.x[n - 1] + largura) return n + ((x - l.x[n - 1] - largura) / largura.coerceAtLeast(0.1)).toInt()
        return l.texto.indices.minByOrNull { Math.abs(l.x[it] - x) }!!
    }

    /** Acumula caracteres com sua fonte e guarda onde cada um cai na linha, em pontos. */
    internal class Medidor {
        private val sb = StringBuilder()
        private val xs = mutableListOf<Double>()
        private var pos = 0.0
        val vazio: Boolean get() = sb.isEmpty()

        /** Distância da margem até o começo da linha, em pontos. */
        var recuo = 0.0

        fun por(c: Char, corpo: Double = 11.0, negrito: Boolean = false, fonte: Medidas.Fonte = Medidas.Fonte.ARIAL) {
            if (invisivel(c)) return
            if (sb.isEmpty()) pos = recuo
            sb.append(if (c == '\t' || espaco(c)) ' ' else c)
            xs += pos
            pos = if (c == '\t') (Math.floor(pos / TABULACAO + 1e-6) + 1) * TABULACAO else pos + Medidas.largura(c, corpo, negrito, fonte)
        }

        fun fechar(): LinhaMedida = LinhaMedida(sb.toString(), xs.toDoubleArray()).also { sb.clear(); xs.clear(); pos = 0.0 }
    }

    private const val TABULACAO = 36.0

    fun ehMonoespacada(fonte: String) = Regex("courier|consol|mono|menlo|lucida c|source code|typewriter|fixed", RegexOption.IGNORE_CASE).containsMatchIn(fonte)

    /** Para formatos em que só se conhece a fonte do documento todo. */
    fun ajustar(linhas: List<String>, monoespacada: Boolean): String {
        if (monoespacada) return linhas.joinToString("\n")
        val m = Medidor()
        return alinhar(linhas.map { l -> l.forEach { m.por(it) }; m.fechar() }).joinToString("\n")
    }
}

/** Remonta as linhas de um PDF a partir da posição de cada caractere na página. */
object MontadorPdf {
    data class Glifo(val texto: String, val x: Double, val y: Double, val largura: Double, val corpo: Double)

    fun montar(paginas: List<List<Glifo>>): String {
        val vazia = Alinhador.LinhaMedida("", DoubleArray(0))
        val tudo = mutableListOf<Alinhador.LinhaMedida>()
        for (bloco in paginas.flatMap(::colunas).map(::medirColuna).filter { it.isNotEmpty() }) {
            // Linha cortada no pé da página: o resto dela reaparece inteiro no topo da seguinte.
            val fim = tudo.lastOrNull()
            val acordeNoFim = fim != null && LeitorCifra.acordesDaLinha(fim.texto) != null
            val cortada = fim != null && !acordeNoFim && ehPedacoDe(fim.texto, bloco.first().texto)
            if (cortada) tudo.removeAt(tudo.lastIndex)
            if (tudo.isNotEmpty() && !cortada && !acordeNoFim) tudo += vazia
            tudo += bloco
        }
        return Alinhador.alinhar(tudo).joinToString("\n")
    }

    private fun ehPedacoDe(pedaco: String, inteira: String): Boolean {
        val p = pedaco.filter { it.isLetter() }
        val t = inteira.filter { it.isLetter() }
        if (p.length < 3 || p.length > t.length) return false
        var i = 0
        for (c in t) if (i < p.length && p[i] == c) i++
        return i == p.length
    }

    private fun agrupar(glifos: List<Glifo>): List<List<Glifo>> {
        val linhas = mutableListOf<MutableList<Glifo>>()
        for (g in glifos.sortedBy { it.y }) {
            val atual = linhas.lastOrNull()
            if (atual != null && Math.abs(atual[0].y - g.y) < 0.4 * maxOf(g.corpo, 4.0)) atual += g else linhas += mutableListOf(g)
        }
        return linhas.filter { l -> l.any { it.texto.isNotBlank() } }.map { l -> l.sortedBy { it.x }.dropLastWhile { it.texto.isBlank() } }
    }

    /** Páginas impressas em duas colunas são lidas uma coluna de cada vez. */
    private fun colunas(glifos: List<Glifo>): List<List<Glifo>> {
        val linhas = agrupar(glifos)
        if (linhas.size < 6) return listOf(glifos)
        val esq = glifos.minOf { it.x }
        val dir = glifos.maxOf { it.x + it.largura }
        // Começos de bloco à direita que se repetem na mesma posição
        val inicios = linhas.flatMap { l -> l.filter { it.texto.isNotBlank() }.zipWithNext().filter { (a, b) -> b.x - a.x - a.largura > 1.5 * b.corpo }.map { it.second.x } }
            .filter { it > esq + 0.3 * (dir - esq) && it < esq + 0.75 * (dir - esq) }
        val corte = inicios.maxByOrNull { x -> inicios.count { Math.abs(it - x) < 3 } } ?: return listOf(glifos)
        val alinhados = inicios.count { Math.abs(it - corte) < 3 }
        val cruzam = linhas.count { l -> l.any { it.x < corte - 2 && it.x + it.largura > corte - 1 } || l.filter { it.texto.isNotBlank() }.zipWithNext().any { (a, b) -> a.x < corte - 2 && b.x >= corte - 2 && b.x - a.x - a.largura < 0.8 * b.corpo } }
        if (alinhados < maxOf(4, linhas.size / 4) || cruzam > linhas.size / 10) return listOf(glifos)
        return glifos.partition { it.x < corte - 2 }.toList()
    }

    private fun medirColuna(glifos: List<Glifo>): List<Alinhador.LinhaMedida> {
        val grupos = agrupar(glifos)
        if (grupos.isEmpty()) return emptyList()
        val margem = glifos.minOf { it.x }
        // Com espaços de verdade no arquivo, vãos pequenos são só letras espaçadas do layout.
        val temEspacos = glifos.count { it.texto.isBlank() } > glifos.size / 20
        val medidas = grupos.map { medir(it, margem, if (temEspacos) 1.0 else 0.15) }
        val passos = grupos.zipWithNext { a, b -> b[0].y - a[0].y }
        val passo = passos.sorted().getOrNull(passos.size / 2) ?: 0.0
        val comVazias = mutableListOf<Alinhador.LinhaMedida>()
        medidas.forEachIndexed { i, m ->
            comVazias += m
            if (i < passos.size && passos[i] > 1.5 * passo) comVazias += Alinhador.LinhaMedida("", DoubleArray(0))
        }
        return comVazias
    }

    private fun medir(l: List<Glifo>, margem: Double, limite: Double): Alinhador.LinhaMedida {
        val sb = StringBuilder()
        val xs = mutableListOf<Double>()
        var fim = margem
        for (g in l) {
            val vao = g.x - fim
            val espaco = 0.5 * g.corpo
            if (vao > limite * g.corpo) repeat(maxOf(1, Math.round(vao / espaco).toInt())) { k -> sb.append(' '); xs += fim + k * espaco }
            g.texto.forEachIndexed { k, c -> if (!invisivel(c)) sb.append(if (espaco(c)) ' ' else c) else return@forEachIndexed; xs += g.x + g.largura * k / g.texto.length }
            fim = g.x + g.largura
        }
        return Alinhador.LinhaMedida(sb.toString(), xs.toDoubleArray())
    }
}
