package br.cifras.nucleo

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Uma playlist mandada a outra pessoa: o nome e, na ordem, cada música (código no Drive) com o tom escolhido, em semitons. */
data class Convite(val nome: String, val musicas: List<Pair<String, Int>>) {
    /**
     * Endereço que leva a playlist inteira dentro dele, sem passar por servidor nenhum: o que vem depois do # não sai do aparelho.
     * Cada música é o código dela seguido de uma letra para o tom ("a" = -5 … "f" = original … "l" = +6).
     */
    @OptIn(ExperimentalEncodingApi::class)
    fun link(): String = PAGINA + "#lista=" + (listOf(Base64.UrlSafe.encode(nome.encodeToByteArray()).trimEnd('=')) +
        musicas.map { (id, tom) -> id + ('a' + ((tom + 5) % 12 + 12) % 12) }).joinToString(".")

    /** A mensagem do WhatsApp: a lista, que se lê até sem o aplicativo, e o link. */
    fun mensagem(titulo: (String) -> String?): String = buildString {
        append("*").append(nome.replace("*", "")).append("*\n")
        musicas.mapNotNull { (id, tom) -> titulo(id)?.let { tituloNoTom(it, tom) } }.forEachIndexed { i, t -> append(i + 1).append(". ").append(t).append('\n') }
        append("\nToque para receber esta playlist no Cifras Católicas:\n").append(link())
    }

    companion object {
        const val PAGINA = "https://marcelfukuwarawd.github.io/Cifras-Cat-licas-/"
        private val CODIGO = Regex("lista=([\\w-]*)\\.([\\w.-]+)")
        private val MUSICA = Regex("([\\w-]{10,100})([a-l])")
        private const val MAXIMO = 500

        /** Lê o link ou a mensagem inteira em que ele veio; null se não houver uma playlist ali. */
        @OptIn(ExperimentalEncodingApi::class)
        fun ler(texto: String): Convite? {
            val (nome, lista) = CODIGO.find(texto)?.destructured ?: return null
            val musicas = lista.trim('.').split('.').take(MAXIMO).map { m -> MUSICA.matchEntire(m)?.destructured?.let { (id, tom) -> id to tom[0] - 'a' - 5 } ?: return null }
            val lido = runCatching { Base64.UrlSafe.decode(nome + "=".repeat((4 - nome.length % 4) % 4)).decodeToString() }.getOrNull() ?: return null
            return Convite(lido.filter { it >= ' ' }.trim().take(80).ifEmpty { "Playlist" }, musicas.distinctBy { it.first })
        }

        private val TOM = Regex("\\(\\s*[A-G][#b♯♭]?m?\\s*\\)")
        private fun tituloNoTom(titulo: String, tom: Int): String {
            val novo = tomDoTitulo(titulo)?.takeIf { tom != 0 }?.transpor(tom)?.nome ?: return titulo
            return TOM.replace(titulo) { "($novo)" }
        }
    }
}
