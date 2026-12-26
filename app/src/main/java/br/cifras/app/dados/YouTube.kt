package br.cifras.app.dados

import br.cifras.nucleo.Cifra
import br.cifras.nucleo.TipoLinha
import br.cifras.nucleo.palavrasDe
import java.net.URLEncoder

/** Endereço da busca no YouTube Music, que é só de música: basta o nome. */
fun buscaNoYouTubeMusic(titulo: String, cifra: Cifra?): String = "https://music.youtube.com/search?q=" + URLEncoder.encode(nomeParaBuscar(titulo, cifra), "UTF-8")

/** Endereço da busca no YouTube, onde "música católica" ajuda a separar dos outros vídeos. */
fun buscaNoYouTube(titulo: String, cifra: Cifra?): String = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(nomeParaBuscar(titulo, cifra) + " música católica", "UTF-8")

/**
 * Títulos curtos ("Santo", "Rainha da Paz") servem para muitas
 * músicas, então o começo da letra vai junto para achar a certa.
 */
private fun nomeParaBuscar(titulo: String, cifra: Cifra?): String {
    val nome = nomeSimples(titulo).ifEmpty { titulo }
    val verso = if (nome.split(' ').size > 3) "" else cifra?.linhas.orEmpty().asSequence()
        .filter { it.tipo == TipoLinha.LETRA && nomeSimples(it.texto) != nome }
        .map { palavrasDe(it.texto) }.firstOrNull { it.size >= 2 }.orEmpty().take(7).joinToString(" ")
    return "$nome $verso".trim()
}
