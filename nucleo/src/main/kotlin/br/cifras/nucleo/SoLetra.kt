package br.cifras.nucleo

/**
 * As linhas para quem só vai cantar, sem as cifras. Tem o mesmo tamanho de [Cifra.linhas], com null no lugar das
 * que somem (introduções, solos e tablaturas, com o rótulo delas), para a posição das outras não mudar.
 */
fun Cifra.linhasSoLetra(): List<Linha?> {
    val saida = arrayOfNulls<Linha>(linhas.size)
    var ultima = TipoLinha.VAZIA
    linhas.forEachIndexed { i, l ->
        val nova = when (l.tipo) {
            TipoLinha.ACORDES, TipoLinha.TABLATURA -> null
            TipoLinha.LETRA -> l.copy(texto = l.texto.trim().replace(Regex(" {2,}"), " "), acordes = emptyList())
            TipoLinha.SECAO -> l.takeIf { rotulaLetra(i) }
            TipoLinha.VAZIA -> l.takeIf { ultima != TipoLinha.VAZIA }
            TipoLinha.NOTA, TipoLinha.AUTOR -> l
        }
        if (nova != null) { saida[i] = nova; ultima = nova.tipo }
    }
    return saida.toList()
}

fun Cifra.soLetra(): Cifra = copy(linhas = linhasSoLetra().filterNotNull())

/** "Introdução" seguida só de acordes não rotula letra nenhuma; "(Refrão)" sozinho continua. */
private fun Cifra.rotulaLetra(secao: Int): Boolean {
    val dela = linhas.drop(secao + 1).takeWhile { it.tipo != TipoLinha.SECAO }.dropWhile { it.tipo == TipoLinha.VAZIA }.takeWhile { it.tipo != TipoLinha.VAZIA }
    return dela.isEmpty() || dela.any { it.tipo == TipoLinha.LETRA || it.tipo == TipoLinha.NOTA }
}
