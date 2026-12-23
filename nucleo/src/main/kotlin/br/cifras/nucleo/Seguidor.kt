package br.cifras.nucleo

/**
 * Descobre em que ponto da letra o cantor está, a partir das palavras reconhecidas.
 *
 * Alinha as últimas palavras ouvidas com a letra inteira tolerando erros e palavras perdidas,
 * preferindo a continuação mais próxima: numa letra com refrão repetido vale a próxima
 * ocorrência. Saltos longos só são aceitos com evidência forte e confirmada.
 */
class Seguidor(linhas: List<Linha>) {
    private class Palavra(val texto: String, val linha: Int)

    private val letra: List<Palavra> = linhas.flatMapIndexed { i, l ->
        if (l.tipo == TipoLinha.LETRA) palavrasDe(l.texto).map { Palavra(it.semAcentos(), i) } else emptyList()
    }

    /** Frases da letra, para restringir o vocabulário do reconhecedor. */
    val frases: List<String> = linhas.filter { it.tipo == TipoLinha.LETRA }
        .map { palavrasDe(it.texto).joinToString(" ") }.filter { it.isNotEmpty() }.distinct()

    private val historico = ArrayDeque<String>()
    private var ultima = -1 // índice da última palavra cantada
    private var saltoPendente = -1
    private var ultimaEscuta: List<String> = emptyList()

    /** Linha da última palavra reconhecida (-1 se ainda não começou). */
    val linhaCantada: Int get() = letra.getOrNull(ultima)?.linha ?: -1

    /** Linha a destacar: terminado um verso, já é o próximo, para o cantor ler adiantado. */
    val linhaAtual: Int get() {
        if (ultima < 0) return -1
        val seguinte = letra.getOrNull(ultima + 1) ?: return letra[ultima].linha
        return seguinte.linha
    }

    /** O cantor tocou numa linha: continua a partir dela. */
    fun irPara(linha: Int) {
        ultima = letra.indexOfFirst { it.linha >= linha }.let { if (it < 0) letra.lastIndex else it } - 1
        historico.clear()
        ultimaEscuta = emptyList()
        saltoPendente = -1
    }

    /** Recebe a hipótese atual do trecho; devolve a linha a destacar (-1 se ainda não começou). */
    fun ouvir(hipotese: String, definitiva: Boolean): Int {
        val novas = palavrasDe(hipotese.replace("[unk]", " ")).map { it.semAcentos() }
        val escuta = (historico + novas).takeLast(JANELA)
        if (novas.isNotEmpty() && escuta != ultimaEscuta) {
            ultimaEscuta = escuta
            localizar(escuta)
        }
        if (definitiva) {
            historico.addAll(novas)
            while (historico.size > JANELA) historico.removeFirst()
        }
        return linhaAtual
    }

    private fun localizar(ouvidas: List<String>) {
        val n = letra.size
        if (n == 0) return
        var anterior = DoubleArray(n + 1)
        for (o in ouvidas) {
            val atual = DoubleArray(n + 1)
            for (j in 1..n) {
                val s = semelhanca(o, letra[j - 1].texto)
                val par = anterior[j - 1] + if (s > 0) 2 * s * peso(o) else -1.0
                atual[j] = maxOf(par, anterior[j] - 0.7, atual[j - 1] - 0.6).coerceAtLeast(0.0)
            }
            anterior = atual
        }
        var melhor = -1
        var nota = 0.0
        for (j in 1..n) {
            val valor = anterior[j] - custo(j - 1 - ultima)
            if (valor > nota + 1e-9) { nota = valor; melhor = j - 1 }
        }
        if (melhor < 0) return
        val distancia = melhor - ultima
        // Avançar tem de explicar as palavras novas bem melhor do que ficar parado.
        if (ultima >= 0 && distancia > 0 && nota - anterior[ultima + 1] < 1.0) return
        when {
            distancia in -RECUO..0 -> saltoPendente = -1 // mesma palavra ou correção do reconhecedor
            distancia in 1..PERTO -> if (nota >= 1.6 + 0.12 * distancia) mover(melhor)
            nota >= 5.0 -> if (saltoPendente >= 0 && melhor - saltoPendente in 0..4) mover(melhor) else saltoPendente = melhor
        }
    }

    private fun mover(i: Int) { ultima = i; saltoPendente = -1 }

    private fun custo(d: Int): Double = when {
        d in -RECUO..0 -> 0.0
        d > 0 -> minOf(0.05 * d, 2.5)
        else -> minOf(1.5 + 0.03 * -d, 3.0)
    }

    private fun peso(p: String) = when { p.length <= 2 -> 0.4; p.length <= 4 -> 0.9; else -> 1.2 }

    private fun semelhanca(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.length < 4 || b.length < 4) return 0.0
        val r = 1 - levenshtein(a, b).toDouble() / maxOf(a.length, b.length)
        return if (r >= 0.65) r * 0.8 else 0.0
    }

    private fun levenshtein(a: String, b: String): Int {
        var ant = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(ant[j] + 1, cur[j - 1] + 1, ant[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            ant = cur
        }
        return ant[b.length]
    }

    private companion object {
        const val JANELA = 8
        const val PERTO = 20
        const val RECUO = 6
    }
}
