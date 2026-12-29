package br.cifras.nucleo

/**
 * Um jeito de fazer o acorde no violão. [casas] e [dedos] vão da corda mais grave (Mi) à mais aguda:
 * casa -1 é corda que não se toca, 0 é corda solta; dedo 1 é o indicador e 0 é nenhum.
 */
data class Forma(val casas: List<Int>, val dedos: List<Int>, val pestana: IntRange?) {
    private val presas = casas.filter { it > 0 }
    /** Primeira casa que aparece no desenho. */
    val inicio: Int = if ((presas.maxOrNull() ?: 0) <= CASAS) 1 else presas.min()
    val temSolta: Boolean = 0 in casas
    /** Casa mais baixa em que se põe um dedo. */
    val casa: Int = presas.minOrNull() ?: 0

    companion object { /** Quantas casas cabem no desenho. */ const val CASAS = 4 }
}

/** Calcula as formas de qualquer acorde, em qualquer tom, sem guardar desenhos: o aplicativo não cresce. */
object Violao {
    private val CORDAS = listOf(4, 9, 2, 7, 11, 4) // Mi Lá Ré Sol Si Mi
    /** Formas que todo violonista aprende primeiro: quando servem para o acorde, passam na frente. */
    private val CLASSICAS = ("x32010 320003 xx0232 x02220 022100 x02210 022000 xx0231 133211 x21202 x02020 020100 320001 xx0212 x32310 " +
        "xx0222 x02120 021100 x32000 320002 xx3210 x02010 022030 xx0211 x02200 xx0230 x32030 x02230 022200 xx0233 x33011 022102 x02030 020200 " +
        "x20003 200232 x42220 x42100 332010 032010 x00232 xx0003 302210 302220 x30232 x30231 x20202 xx0101 xx1212")
        .split(' ').map { f -> f.map { if (it == 'x') -1 else it.digitToInt() } }.toSet()

    private val PARTE = Regex("maj|M|sus|add|(?:no|omit)\\s*\\d+|dim|aug|[º°øΔ]|[#b]?\\d{1,2}[M+-]?|\\+")

    /** Notas a partir da tônica: [obrigatorias] têm de soar, [dispensaveis] podem faltar. */
    private class Notas(val raiz: Int, val baixo: Int, val obrigatorias: Set<Int>, val dispensaveis: Set<Int>)

    private fun ler(acorde: String): Notas? {
        if (!Acordes.ehAcorde(acorde)) return null
        var t = Acordes.limpar(acorde).replace('♯', '#').replace('♭', 'b')
        val raiz = Acordes.raiz(t) ?: return null
        val baixo = Regex("/([A-G][#b]?)$").find(t)
        if (baixo != null) t = t.substring(0, baixo.range.first)
        var s = t.drop(if (t.getOrNull(1) == '#' || t.getOrNull(1) == 'b') 2 else 1).replace("min", "m")
        val menor = s.startsWith("m") && !s.startsWith("maj") || s.startsWith("-")
        if (menor) s = s.drop(1)

        var terca: Int? = if (menor) 3 else 4
        var quinta: Int? = 7
        var setima: Int? = null
        var maior = false; var soma = false; var semTerca = false; var leve = false
        val outras = mutableSetOf<Int>()
        for (m in PARTE.findAll(s)) {
            val p = m.value
            when {
                p == "maj" || p == "M" -> { maior = true; if (setima == 10) setima = 11 }
                p == "Δ" -> setima = 11
                p == "sus" -> { semTerca = true }
                p == "add" -> soma = true
                p.startsWith("no") || p.startsWith("omit") -> if (p.last() == '3') terca = null else quinta = null
                p == "dim" || p == "º" || p == "°" -> { terca = 3; quinta = 6; setima = 9 }
                p == "ø" -> { terca = 3; quinta = 6; setima = 10 }
                p == "aug" || p == "+" -> quinta = 8
                else -> {
                    val grau = p.filter { it.isDigit() }.toInt()
                    val desvio = when { p[0] == '#' || p.last() == '+' -> 1; p[0] == 'b' || p.last() == '-' -> -1; else -> 0 }
                    when (grau) {
                        7 -> if (setima != 9) setima = if (maior || desvio == 1 || p.last() == 'M') 11 else 10
                        5 -> if (desvio != 0) quinta = 7 + desvio else if (s.trim('(', ')') == "5") terca = null
                        6 -> outras += 9 + desvio
                        2 -> { outras += 2; semTerca = !soma }
                        4 -> { outras += 5 + desvio; if (desvio == 0 && !menor && !soma) semTerca = true }
                        9 -> { outras += Math.floorMod(2 + desvio, 12); if (desvio == 0 && setima == null && !menor && !soma && s.trim('(', ')') == "9") leve = true }
                        11 -> outras += 5 + desvio
                        13 -> { outras += 9 + desvio; if (setima == null && !soma) setima = 10 }
                    }
                }
            }
        }
        if (maior && setima == null) setima = 11
        if (semTerca) { terca = null; if (2 !in outras) outras += 5 }
        val dispensaveis = buildSet { if (quinta == 7) add(7); if (leve) add(4) } // no "A9" a terça costuma ficar de fora
        val todas = setOfNotNull(0, terca, quinta, setima) + outras
        return Notas(raiz, baixo?.let { indiceDaNota(it.groupValues[1]) } ?: raiz, todas - dispensaveis, dispensaveis)
    }

    /** O baixo e todas as notas do acorde, de 0 (C) a 11 (B), ou null se o texto não for um acorde. */
    internal fun notas(acorde: String): Pair<Int, Set<Int>>? = ler(acorde)?.let { n -> n.baixo to (n.obrigatorias + n.dispensaveis).map { (it + n.raiz) % 12 }.toSet() }

    /** As melhores formas do acorde, da pestana do violão para o corpo. Vazia se o texto não for um acorde. */
    fun formas(acorde: String): List<Forma> {
        val n = ler(acorde) ?: return emptyList()
        for (folga in 0..2) {
            val achadas = (1..MAIS_ALTA).mapNotNull { melhor(n, it, folga) }.distinctBy { it.first.casas }.sortedBy { it.first.casa }
            if (achadas.isEmpty()) continue
            // Formas com corda solta fora das clássicas só entram quando são mais fáceis que as fechadas.
            val fechada = achadas.filter { !it.first.temSolta }.maxOfOrNull { (f, p) -> if (f.casas in CLASSICAS) p - CLASSICA else p }
            val teto = fechada ?: achadas.maxOf { it.second }
            val temClassica = achadas.any { it.first.casas in CLASSICAS }
            val boas = achadas.filter { (f, p) -> f.casas in CLASSICAS || if (f.temSolta) !temClassica && p >= teto else p >= teto - TOLERANCIA }.toMutableList()
            // Formas em casas vizinhas são quase a mesma: fica a mais fácil.
            while (true) {
                val i = (1 until boas.size).firstOrNull { boas[it].first.casa - boas[it - 1].first.casa < 2 && boas[it - 1].first.casas !in CLASSICAS } ?: break
                boas.removeAt(if (boas[i].second > boas[i - 1].second) i - 1 else i)
            }
            return boas.map { it.first }
        }
        return emptyList()
    }

    private const val MAIS_ALTA = 10
    private const val CLASSICA = 5.0
    private const val TOLERANCIA = 3.6

    /** A melhor forma cujo dedo mais baixo está em [casa]. [folga] afrouxa as regras para os acordes difíceis. */
    private fun melhor(n: Notas, casa: Int, folga: Int): Pair<Forma, Double>? {
        val notas = n.obrigatorias + n.dispensaveis
        val opcoes = CORDAS.map { corda ->
            buildList {
                add(-1)
                (listOf(0) + (casa..casa + 3)).forEach { c ->
                    val pc = (corda + c) % 12
                    if (Math.floorMod(pc - n.raiz, 12) in notas || pc == n.baixo) add(c)
                }
            }
        }
        var melhor: Pair<Forma, Double>? = null
        val casas = IntArray(6)
        fun tentar(i: Int) {
            if (i == 6) { avaliar(n, casas, casa, folga)?.let { if (it.second > (melhor?.second ?: -1e9)) melhor = it }; return }
            for (c in opcoes[i]) { casas[i] = c; tentar(i + 1) }
        }
        tentar(0)
        return melhor
    }

    private val SOLTAS = doubleArrayOf(82.41, 110.0, 146.83, 196.0, 246.94, 329.63) // Hz

    /** O som da forma, com as cordas tocadas da grave para a aguda (Karplus-Strong: um ruído que ecoa no comprimento da corda). */
    fun som(forma: Forma, taxa: Int = 44100): ShortArray {
        val saida = FloatArray((taxa * 2.6).toInt())
        val acaso = kotlin.random.Random(7)
        var inicio = 0
        forma.casas.forEachIndexed { i, casa ->
            if (casa < 0) return@forEachIndexed
            val freq = SOLTAS[i] * Math.pow(2.0, casa / 12.0)
            val volta = taxa / freq - 0.5 // o filtro da média já atrasa meia amostra
            val n = (volta - 0.1).toInt()
            val resto = (volta - n).toFloat()
            val afina = (1 - resto) / (1 + resto)
            // Palhetada: ruído amaciado e sem o componente do ponto em que a corda é tocada
            val ruido = FloatArray(n); var suave = 0f
            for (k in 0 until n) { suave += 0.45f * (acaso.nextFloat() * 2 - 1 - suave); ruido[k] = suave }
            val media = ruido.average().toFloat(); val ponto = maxOf(1, n / 6)
            val corda = FloatArray(n) { (ruido[it] - media) - 0.8f * (ruido[(it + n - ponto) % n] - media) }
            val perda = Math.pow(0.001, 1 / (freq * (4.2 - i * 0.35))).toFloat() // as graves soam por mais tempo
            var p = 0; var antes = 0f; var x1 = 0f; var y1 = 0f
            for (k in inicio until saida.size) {
                val x = corda[p]
                saida[k] += x
                val filtrado = perda * 0.5f * (x + antes); antes = x
                val y = afina * filtrado + x1 - afina * y1; x1 = filtrado; y1 = y
                corda[p] = y
                p = (p + 1) % n
            }
            inicio += (taxa * 0.045).toInt()
        }
        val pico = saida.maxOf { Math.abs(it) }.coerceAtLeast(1e-6f)
        val fim = taxa / 4
        return ShortArray(saida.size) { (saida[it] / pico * 26000 * minOf(1f, (saida.size - it) / fim.toFloat())).toInt().toShort() }
    }

    private fun avaliar(n: Notas, casas: IntArray, casa: Int, folga: Int): Pair<Forma, Double>? {
        val soam = casas.indices.filter { casas[it] >= 0 }
        if (soam.size < (if (folga == 2) 3 else 4) || casas.filter { it > 0 }.minOrNull() != casa) return null
        val grave = soam.first()
        fun nota(i: Int) = (CORDAS[i] + casas[i]) % 12
        if (nota(grave) != n.baixo) return null
        // Corda muda no meio atrapalha a batida: só quando não há outro jeito.
        val mudasNoMeio = (grave..soam.last()).count { casas[it] < 0 }
        if (mudasNoMeio > folga) return null
        val graus = soam.map { Math.floorMod(nota(it) - n.raiz, 12) }
        val baixoDeFora = Math.floorMod(n.baixo - n.raiz, 12) !in n.obrigatorias + n.dispensaveis
        if (baixoDeFora && folga == 0 && graus.drop(1).any { it == graus[0] }) return null
        // Nos acordes cheios de notas, a tônica pode ficar com o baixo.
        val faltam = n.obrigatorias - graus.toSet()
        if (faltam.isNotEmpty() && !(folga == 2 && faltam == setOf(0) && n.obrigatorias.size >= 4)) return null

        val presas = casas.indices.filter { casas[it] > 0 }
        val solta = casas.any { it == 0 }
        val maior = presas.maxOf { casas[it] }
        if (solta && (maior > 4 || casa > 3)) return null
        // Pestana: o indicador cobre da primeira à última corda presa na casa mais baixa.
        val naCasa = presas.filter { casas[it] == casa }
        val trecho = naCasa.first()..naCasa.last()
        val cabePestana = naCasa.size > 1 && trecho.all { casas[it] != 0 }
        val pestana = trecho.takeIf { cabePestana && (presas.size > 4 || (!solta && casa > 0 && naCasa.size > 1 && trecho.last == 5)) }
        val soltos = if (pestana != null) presas.filter { casas[it] > casa } else presas
        // Sem pestana, o anelar pode deitar nas três cordas agudas, como em C7(9)
        val deitado = if (pestana == null && soltos.size == 5 && maior > casa) (3..5).filter { casas[it] == maior }.takeIf { it.size == 3 }.orEmpty() else emptyList()
        val usados = soltos.size + (if (pestana != null) 1 else 0) - if (deitado.isEmpty()) 0 else 2
        if (usados > 4) return null

        val dedos = IntArray(6)
        if (pestana != null) naCasa.forEach { dedos[it] = 1 }
        var proximo = if (pestana != null) 2 else 1
        soltos.filter { it !in deitado.drop(1) }.sortedWith(compareBy({ casas[it] }, { it })).forEachIndexed { k, i ->
            proximo = maxOf(proximo, minOf(casas[i] - casa + 1, 4 - (usados - (if (pestana != null) 2 else 1) - k)))
            dedos[i] = proximo++
        }
        deitado.drop(1).forEach { dedos[it] = dedos[deitado[0]] }
        var pontos = soam.size * 1.6 - usados * 0.7 - (maior - casa) * 0.9 - mudasNoMeio * 3 - (5 - soam.last()) * 1.5
        if (pestana != null) pontos -= 0.6
        if (solta) pontos += 0.5
        // Corda solta entre cordas presas pede dedo bem em pé
        pontos -= soam.count { casas[it] == 0 && it > presas.first() && it < presas.last() } * 2
        if (solta && maior - casa == 3) pontos -= 1
        if (casas.toList() in CLASSICAS) pontos += CLASSICA
        pontos -= n.dispensaveis.count { it !in graus } * (if (4 in n.dispensaveis) 0.8 else 1.6)
        pontos -= graus.groupingBy { it }.eachCount().entries.sumOf { (g, q) -> if (g != 0 && g != 7 && q > 1) (q - 1) * (if (g == 3 || g == 4) 0.4 else 0.9) else 0.0 } // nota de cor repetida pesa
        if (baixoDeFora && graus.drop(1).any { it == graus[0] }) pontos -= 3
        // Dedos espalhados em casas diferentes na mesma corda vizinha são mais difíceis
        pontos -= soltos.zipWithNext().count { (a, b) -> Math.abs(casas[a] - casas[b]) > 2 } * 0.8
        return Forma(casas.toList(), dedos.toList(), pestana) to pontos
    }
}
