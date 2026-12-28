package br.cifras.nucleo

import java.text.Normalizer

private val MARCAS = Regex("\\p{Mn}+")

/** Minúsculas e sem acentos, para comparar e buscar. */
fun String.semAcentos(): String =
    MARCAS.replace(Normalizer.normalize(this, Normalizer.Form.NFD), "").lowercase()

/** Sílabas esticadas na cifra: "ra…ças", "Apare_cida", "more….na". */
private val ESTICADA = Regex("(?<=\\p{L})(?:_+|…\\.*|\\.{2,})(?=\\p{L})")

private val PALAVRA = Regex("[\\p{L}\\p{M}]+")

/** Palavras de um trecho de letra ("nasceu-nos" são duas: o modelo de voz não conhece a forma com hífen), em minúsculas e com acentos (como o modelo de voz espera). */
fun palavrasDe(texto: String): List<String> =
    PALAVRA.findAll(ESTICADA.replace(Normalizer.normalize(texto, Normalizer.Form.NFC), "")).map { it.value.lowercase() }.toList()

private val TERCO = Regex("\\bterco\\b")

/** Os arquivos de músicas do terço ficam fora da biblioteca, a pedido do dono da pasta. */
fun entraNaBiblioteca(nome: String): Boolean = !TERCO.containsMatchIn(nome.replace('_', ' ').semAcentos())

/** Chave alfabética: ignora acentos, números e sinais do começo ("04 - Vem, ó Senhor" fica no V). */
fun chaveAlfabetica(titulo: String): String = titulo.semAcentos().let { t -> t.dropWhile { !it.isLetter() }.ifEmpty { t } }

/** Caracteres sem largura que vêm junto de textos copiados da internet e não aparecem no documento. */
internal fun invisivel(c: Char) = c in '\u200B'..'\u200F' || c in '\u202A'..'\u202E' || c in '\u2060'..'\u2064' || c == '\uFEFF' || c == '\u00AD'

internal fun espaco(c: Char) = c == '\u00A0' || c in '\u2000'..'\u200A' || c == '\u202F' || c == '\u205F' || c == '\u3000'

/** Tira o que é invisível e troca os espaços especiais pelo comum. */
internal fun String.limpo() = if (none { invisivel(it) || espaco(it) }) this else filterNot(::invisivel).map { if (espaco(it)) ' ' else it }.joinToString("")

/**
 * Se o texto todo segue o padrão. (No navegador, o "matches" do Kotlin para na primeira alternativa que serve
 * ao começo, e as alternativas precisam estar dentro de "(?:…)".)
 */
internal fun Regex.inteiro(texto: String) = matchEntire(texto) != null

/** Quantas letras é preciso trocar, tirar ou pôr para ir de um texto ao outro. */
fun levenshtein(a: String, b: String): Int {
    var ant = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val cur = IntArray(b.length + 1)
        cur[0] = i
        for (j in 1..b.length) cur[j] = minOf(ant[j] + 1, cur[j - 1] + 1, ant[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        ant = cur
    }
    return ant[b.length]
}

/** Mesmo nome com um erro de digitação, como "Converção" e "Conversão": uma letra trocada a cada dez. */
fun quaseIgual(a: String, b: String): Boolean = minOf(a.length, b.length) >= 10 && levenshtein(a, b) <= maxOf(a.length, b.length) / 10
