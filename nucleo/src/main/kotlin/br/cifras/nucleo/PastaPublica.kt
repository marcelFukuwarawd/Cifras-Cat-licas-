package br.cifras.nucleo

import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/** Item de uma pasta do Drive. [modificado] é 0 quando o Google não informa a data. */
data class ItemPasta(val id: String, val nome: String, val tipo: Tipo, val modificado: Long, val mime: String = "") {
    enum class Tipo { PASTA, DOCUMENTO, ARQUIVO, OUTRO }
}

/** Lê a página pública de uma pasta do Drive (a que o Google oferece para incorporar em sites, em inglês). */
object PastaPublica {
    private val LINK_PASTA = Regex("""https?://drive\.google\.com/\S*?(?:folders/|[?&]id=)([\w-]{15,})""")
    private val ENTRADA = Regex("""id="entry-([\w-]+)"""")
    private val DESTINO = Regex("""href="([^"]+)"""")
    private val TITULO = Regex("""class="flip-entry-title"[^>]*>([^<]*)<""")
    private val DATA = Regex("""class="flip-entry-last-modified"[^>]*>\s*(?:<div[^>]*>)?([^<]*)<""")
    private val MIME = Regex("""googleusercontent\.com/\d+/type/([^"]+)"""")
    private val ENTIDADE = Regex("""&(#x[0-9a-fA-F]+|#\d+|amp|lt|gt|quot|apos|nbsp);""")

    /** Código da pasta dentro do link colado, ou null. */
    fun idDoLink(texto: String): String? = LINK_PASTA.find(texto)?.groupValues?.get(1)

    /** Itens da página, ou null se ela não for a de uma pasta. */
    fun ler(html: String, hoje: LocalDate = LocalDate.now()): List<ItemPasta>? {
        val inicios = ENTRADA.findAll(html).toList()
        if (inicios.isEmpty() && "flip-" !in html) return null
        return inicios.mapIndexedNotNull { i, m ->
            val trecho = html.substring(m.range.first, inicios.getOrNull(i + 1)?.range?.first ?: html.length)
            val nome = TITULO.find(trecho)?.groupValues?.get(1)?.let(::semEntidades)?.trim() ?: return@mapIndexedNotNull null
            val destino = DESTINO.find(trecho)?.groupValues?.get(1).orEmpty()
            val tipo = when {
                "/folders/" in destino -> ItemPasta.Tipo.PASTA
                "/document/" in destino -> ItemPasta.Tipo.DOCUMENTO
                "/file/" in destino -> ItemPasta.Tipo.ARQUIVO
                else -> ItemPasta.Tipo.OUTRO
            }
            ItemPasta(m.groupValues[1], nome, tipo, dia(DATA.find(trecho)?.groupValues?.get(1)?.trim().orEmpty(), hoje), MIME.find(trecho)?.groupValues?.get(1).orEmpty())
        }
    }

    private fun semEntidades(t: String) = ENTIDADE.replace(t) { m ->
        when (val e = m.groupValues[1]) {
            "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"; "nbsp" -> " "
            else -> String(Character.toChars(if (e[1] == 'x') e.drop(2).toInt(16) else e.drop(1).toInt()))
        }
    }

    private fun formato(p: String): DateTimeFormatter = DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(p).toFormatter(Locale.US)
    private val COM_ANO = listOf("M/d/yy", "MMM d, yyyy", "M/d/yyyy").map(::formato)
    private val SEM_ANO = formato("MMM d")
    private val HORA = Regex("""\d{1,2}:\d{2}\s*([ap]m)?""", RegexOption.IGNORE_CASE)

    /** "3:15 pm" (hoje), "Dec 3" (este ano) ou "12/5/23". Ao meio-dia UTC, para o fuso não trocar o dia. */
    private fun dia(t: String, hoje: LocalDate): Long {
        val d = when {
            HORA.matches(t) -> hoje
            else -> COM_ANO.firstNotNullOfOrNull { f -> runCatching { LocalDate.parse(t, f) }.getOrNull() }
                ?: runCatching { MonthDay.parse(t, SEM_ANO).atYear(hoje.year) }.getOrNull()?.let { if (it > hoje.plusDays(1)) it.minusYears(1) else it }
        }
        return d?.atTime(12, 0)?.toInstant(ZoneOffset.UTC)?.toEpochMilli() ?: 0
    }
}
