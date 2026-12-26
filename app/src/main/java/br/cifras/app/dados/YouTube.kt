package br.cifras.app.dados

import br.cifras.nucleo.Cifra
import br.cifras.nucleo.TipoLinha
import br.cifras.nucleo.palavrasDe
import java.net.URLEncoder

/**
 * Endereço da busca da música no YouTube. Títulos curtos ("Santo", "Rainha da Paz") servem para muitas
 * músicas, então o começo da letra vai junto para achar a certa.
 */
fun buscaNoYouTube(titulo: String, cifra: Cifra?): String {
    val nome = nomeSimples(titulo).ifEmpty { titulo }
    val verso = if (nome.split(' ').size > 3) "" else cifra?.linhas.orEmpty().asSequence()
        .filter { it.tipo == TipoLinha.LETRA && nomeSimples(it.texto) != nome }
        .map { palavrasDe(it.texto) }.firstOrNull { it.size >= 2 }.orEmpty().take(7).joinToString(" ")
    val busca = listOf(nome, verso, "música católica").filter { it.isNotEmpty() }.joinToString(" ")
    return "https://www.youtube.com/results?search_query=" + URLEncoder.encode(busca, "UTF-8")
}
