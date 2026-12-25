package javax.xml.parsers

import java.io.ByteArrayInputStream
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

class SAXParserFactory {
    var isNamespaceAware = false
    fun newSAXParser() = SAXParser()
    companion object { fun newInstance() = SAXParserFactory() }
}

/** Leitor de XML em sequência, o bastante para DOCX e ODT (sem DTD). */
class SAXParser {
    fun parse(entrada: ByteArrayInputStream, leitor: DefaultHandler) {
        val s = entrada.dados.decodeToString()
        fun texto(t: String) { if (t.isNotEmpty()) t.toCharArray().let { leitor.characters(it, 0, it.size) } }
        var i = 0
        while (i < s.length) {
            val abre = s.indexOf('<', i).let { if (it < 0) s.length else it }
            if (abre > i) texto(semEntidades(s.substring(i, abre).replace("\r\n", "\n")))
            if (abre == s.length) break
            i = when {
                s.startsWith("<!--", abre) -> depois(s, "-->", abre)
                s.startsWith("<![CDATA[", abre) -> depois(s, "]]>", abre).also { texto(s.substring(abre + 9, it - 3)) }
                s.startsWith("<?", abre) -> depois(s, "?>", abre)
                s.startsWith("<!", abre) -> depois(s, ">", abre)
                s.startsWith("</", abre) -> depois(s, ">", abre).also { leitor.endElement(null, null, s.substring(abre + 2, it - 1).trim()) }
                else -> elemento(s, abre, leitor)
            }
        }
    }

    private fun depois(s: String, fim: String, de: Int): Int =
        s.indexOf(fim, de).let { if (it < 0) throw IllegalArgumentException("XML incompleto") else it + fim.length }

    private fun elemento(s: String, abre: Int, leitor: DefaultHandler): Int {
        var i = abre + 1
        fun nome(): String { val k = i; while (i < s.length && s[i] !in " \t\r\n=/>") i++; return s.substring(k, i) }
        fun espacos() { while (i < s.length && s[i] in " \t\r\n") i++ }
        val q = nome()
        val valores = mutableMapOf<String, String>()
        while (true) {
            espacos()
            when {
                i >= s.length -> throw IllegalArgumentException("XML incompleto")
                s[i] == '>' -> { leitor.startElement(null, null, q, Attributes(valores)); return i + 1 }
                s[i] == '/' -> { leitor.startElement(null, null, q, Attributes(valores)); leitor.endElement(null, null, q); return depois(s, ">", i) }
            }
            val chave = nome()
            espacos()
            if (chave.isEmpty() || s.getOrNull(i) != '=') throw IllegalArgumentException("XML inválido")
            i++
            espacos()
            val fim = s.indexOf(s[i], i + 1)
            if (fim < 0) throw IllegalArgumentException("XML incompleto")
            valores[chave] = semEntidades(s.substring(i + 1, fim))
            i = fim + 1
        }
        @Suppress("UNREACHABLE_CODE") return i
    }

    private val ENTIDADE = Regex("&(#x?[0-9a-fA-F]+|\\w+);")
    private fun semEntidades(t: String) = if ('&' !in t) t else ENTIDADE.replace(t) { m ->
        when (val e = m.groupValues[1]) {
            "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"
            else -> if (e[0] != '#') m.value else codigo(if (e[1] == 'x') e.drop(2).toInt(16) else e.drop(1).toInt())
        }
    }
    private fun codigo(n: Int) = if (n < 0x10000) n.toChar().toString() else charArrayOf(((n - 0x10000 shr 10) + 0xD800).toChar(), ((n - 0x10000 and 0x3FF) + 0xDC00).toChar()).concatToString()
}
