package br.cifras.nucleo

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

private val CP1252: Charset = Charset.forName("windows-1252")

/** Extrai o texto de cada formato que não depende do Android (PDF fica no app). */
object Extratores {
    fun extrair(nome: String, dados: ByteArray): String {
        fun comeca(vararg b: Int) = dados.size > b.size && b.indices.all { dados[it].toInt() and 0xFF == b[it] }
        return when {
            comeca(0x50, 0x4B, 3, 4) -> zipado(dados)
            comeca(0xD0, 0xCF, 0x11, 0xE0) -> ExtratorDoc(dados).texto()
            comeca('{'.code, '\\'.code, 'r'.code, 't'.code) -> rtf(dados)
            Regex("\\.(txt|cho|chordpro|pro|crd|text)$", RegexOption.IGNORE_CASE).containsMatchIn(nome) || '.' !in nome -> txt(dados)
            else -> throw IllegalArgumentException("Formato não reconhecido: $nome")
        }
    }

    fun txt(dados: ByteArray): String {
        if (dados.size >= 2 && dados[0] == 0xFF.toByte() && dados[1] == 0xFE.toByte()) return String(dados, 2, dados.size - 2, Charsets.UTF_16LE)
        val utf8 = String(dados, Charsets.UTF_8)
        return (if ('\uFFFD' in utf8) String(dados, CP1252) else utf8).removePrefix("\uFEFF")
    }

    private fun zipado(dados: ByteArray): String {
        val partes = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(dados)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name in setOf("word/document.xml", "word/styles.xml", "content.xml")) partes[e.name] = zip.readBytes()
            }
        }
        partes["word/document.xml"]?.let { doc ->
            val estilos = EstilosDocx().also { p -> partes["word/styles.xml"]?.let { xml(it, p) } }
            val leitor = LeitorDocx(estilos).also { xml(doc, it) }
            val linhas = Alinhador.alinhar(leitor.semQuebrasSoltas()).toMutableList()
            leitor.autor?.let { a -> linhas.indexOfFirst { it.trim() == a }.takeIf { it >= 0 }?.let { linhas[it] = LeitorCifra.MARCA_AUTOR + a } }
            return linhas.joinToString("\n")
        }
        val odt = partes["content.xml"] ?: throw IllegalArgumentException("Documento sem texto")
        return LeitorOdt().also { xml(odt, it) }.resultado()
    }

    private fun xml(dados: ByteArray, leitor: DefaultHandler) {
        SAXParserFactory.newInstance().apply { isNamespaceAware = false }.newSAXParser().parse(ByteArrayInputStream(dados), leitor)
    }

    private data class Fonte(val corpo: Double? = null, val familia: Medidas.Fonte? = null, val negrito: Boolean? = null) {
        fun sobre(base: Fonte) = Fonte(corpo ?: base.corpo, familia ?: base.familia, negrito ?: base.negrito)
        fun com(q: String, a: Attributes): Fonte = when (q) {
            "w:sz" -> copy(corpo = a.getValue("w:val")?.toDoubleOrNull()?.div(2) ?: corpo)
            "w:b" -> copy(negrito = a.getValue("w:val") !in setOf("0", "false", "off"))
            "w:rFonts" -> copy(familia = a.getValue("w:ascii")?.let(Medidas::fonte) ?: familia)
            else -> this
        }
    }

    /** Fontes dos estilos do Word, resolvidas pela herança (basedOn). */
    private class EstilosDocx : DefaultHandler() {
        private var padrao = Fonte()
        private val estilos = mutableMapOf<String, Fonte>()
        private val pais = mutableMapOf<String, String>()
        private var paragrafoPadrao: String? = null
        private var id: String? = null
        private var emPadrao = false

        fun fonte(estilo: String?): Fonte {
            var f = Fonte()
            var e = estilo ?: paragrafoPadrao
            repeat(20) { e?.let { f = f.sobre(estilos[it] ?: Fonte()); e = pais[it] } }
            return f.sobre(padrao).sobre(Fonte(11.0, Medidas.Fonte.ARIAL, false))
        }
        fun soDoEstilo(estilo: String): Fonte = estilos[estilo] ?: Fonte()

        override fun startElement(u: String?, l: String?, q: String, a: Attributes) {
            when (q) {
                "w:docDefaults" -> emPadrao = true
                "w:style" -> {
                    id = a.getValue("w:styleId")
                    if (a.getValue("w:type") == "paragraph" && a.getValue("w:default") in setOf("1", "true")) paragrafoPadrao = id
                }
                "w:basedOn" -> id?.let { pais[it] = a.getValue("w:val") }
                else -> if (emPadrao) padrao = padrao.com(q, a) else id?.let { estilos[it] = (estilos[it] ?: Fonte()).com(q, a) }
            }
        }
        override fun endElement(u: String?, l: String?, q: String) { if (q == "w:docDefaults") emPadrao = false; if (q == "w:style") id = null }
    }

    private const val LINHAS_DO_TOPO = 6
    private val ESPALHADOS = Regex(" {10,}\\S")

    private class LeitorDocx(private val estilos: EstilosDocx) : DefaultHandler() {
        val linhas = mutableListOf<Alinhador.LinhaMedida>()
        private val quebrasSoltas = mutableSetOf<Alinhador.LinhaMedida>()
        private val atual = Alinhador.Medidor()
        private var emTexto = false
        private var emTrecho = false
        private var inicioDoParagrafo = 0
        private var margem = 0.0
        private var ignorar = 0
        private var aDireita = false

        /** O nome do autor: a linha encostada à direita no alto da folha, logo abaixo do título. */
        var autor: String? = null
            private set
        private var paragrafo = estilos.fonte(null)
        private var fonte = paragrafo

        /**
         * Com entrelinha apertada, uma quebra solta no começo ou no fim do parágrafo quase não aparece no documento.
         * Entre os acordes e a letra deles, ela não pode separar os dois. Até dois parágrafos vazios também não separam
         * acordes espalhados sobre a letra; já os juntinhos, como os de uma introdução, continuam à parte.
         */
        fun semQuebrasSoltas(): List<Alinhador.LinhaMedida> {
            val fora = mutableSetOf<Int>()
            for (i in linhas.indices) {
                val acordes = linhas[i].texto
                if (LeitorCifra.acordesDaLinha(acordes) == null) continue
                val vazias = linhas.drop(i + 1).takeWhile { it.texto.isBlank() }
                val abaixo = linhas.getOrNull(i + 1 + vazias.size)?.texto ?: continue
                if (vazias.isEmpty() || vazias.size > 2 || LeitorCifra.acordesDaLinha(abaixo) != null) continue
                if (vazias.singleOrNull() in quebrasSoltas || ESPALHADOS.containsMatchIn(acordes.trimEnd())) vazias.indices.forEach { fora += i + 1 + it }
            }
            return linhas.filterIndexed { i, _ -> i !in fora }
        }

        private fun fecharParagrafo() {
            linhas += atual.fechar()
            val dele = linhas.subList(inicioDoParagrafo, linhas.size)
            if (dele.any { it.texto.isNotBlank() }) dele.filterTo(quebrasSoltas) { it.texto.isBlank() }
            val texto = dele.singleOrNull()?.texto?.trim().orEmpty()
            if (aDireita && autor == null && texto.isNotEmpty() && LeitorCifra.acordesDaLinha(texto) == null &&
                linhas.count { it.texto.isNotBlank() } <= LINHAS_DO_TOPO) autor = texto
            inicioDoParagrafo = linhas.size
        }

        override fun startElement(u: String?, l: String?, q: String, a: Attributes) {
            if (q == "mc:Fallback") ignorar++
            if (ignorar > 0) return
            when (q) {
                "w:p" -> { paragrafo = estilos.fonte(null); margem = 0.0; atual.recuo = 0.0; aDireita = false }
                "w:jc" -> aDireita = a.getValue("w:val") in setOf("right", "end")
                "w:ind" -> {
                    fun pontos(nome: String) = (a.getValue("w:$nome")?.toDoubleOrNull() ?: 0.0) / 20
                    margem = pontos("left") + pontos("start")
                    atual.recuo = margem + pontos("firstLine") - pontos("hanging")
                }
                "w:pStyle" -> paragrafo = estilos.fonte(a.getValue("w:val"))
                "w:r" -> { emTrecho = true; fonte = paragrafo }
                "w:rStyle" -> if (emTrecho) fonte = estilos.soDoEstilo(a.getValue("w:val")).sobre(fonte)
                "w:t" -> emTexto = true
                "w:tab" -> if (emTrecho) atual.por('\t') // fora de um trecho é definição de parada
                "w:br", "w:cr" -> { linhas += atual.fechar(); atual.recuo = margem }
                else -> if (emTrecho) fonte = fonte.com(q, a)
            }
        }
        override fun endElement(u: String?, l: String?, q: String) {
            if (q == "mc:Fallback") ignorar--
            if (ignorar > 0) return
            when (q) { "w:t" -> emTexto = false; "w:r" -> emTrecho = false; "w:p" -> fecharParagrafo() }
        }
        override fun characters(c: CharArray, i: Int, n: Int) {
            if (emTexto && ignorar == 0) for (k in i until i + n) atual.por(c[k], fonte.corpo!!, fonte.negrito!!, fonte.familia!!)
        }
    }

    private class LeitorOdt : DefaultHandler() {
        private val linhas = mutableListOf<String>()
        private val atual = StringBuilder()
        private var mono = 0
        private var proporcional = 0
        private var nivel = 0
        private fun quebrar() { linhas += atual.toString(); atual.clear() }
        fun resultado() = Alinhador.ajustar(linhas, mono > proporcional)
        override fun startElement(u: String?, l: String?, q: String, a: Attributes) {
            when (q) {
                "text:p", "text:h" -> nivel++
                "text:s" -> atual.append(" ".repeat(a.getValue("text:c")?.toIntOrNull() ?: 1))
                "text:tab" -> atual.append('\t')
                "text:line-break" -> quebrar()
                "style:text-properties" -> a.getValue("style:font-name")?.let { if (Alinhador.ehMonoespacada(it)) mono++ else proporcional++ }
            }
        }
        override fun endElement(u: String?, l: String?, q: String) { if (q == "text:p" || q == "text:h") { nivel--; quebrar() } }
        override fun characters(c: CharArray, i: Int, n: Int) { if (nivel > 0) atual.append(c, i, n) }
    }

    private val DESTINOS_IGNORADOS = setOf(
        "fonttbl", "colortbl", "stylesheet", "info", "pict", "header", "footer", "headerl", "headerr", "footerl", "footerr",
        "listtable", "listoverridetable", "generator", "themedata", "latentstyles", "datastore", "fldinst", "object", "xmlnstbl", "rsidtbl",
    )

    fun rtf(dados: ByteArray): String {
        val s = String(dados, Charsets.ISO_8859_1)
        val sb = StringBuilder()
        val pilha = ArrayDeque<Pair<Boolean, Int>>()
        var ignorar = false
        var uc = 1
        var pular = 0
        var i = 0
        fun por(c: Char) { if (pular > 0) pular-- else if (!ignorar) sb.append(c) }
        while (i < s.length) {
            when (val c = s[i]) {
                '{' -> { pilha.addLast(ignorar to uc); pular = 0; i++ }
                '}' -> { pilha.removeLastOrNull()?.let { ignorar = it.first; uc = it.second }; pular = 0; i++ }
                '\r', '\n' -> i++
                '\\' -> {
                    val prox = s.getOrElse(i + 1) { ' ' }
                    if (prox == '\'') {
                        val b = s.substring(i + 2, minOf(i + 4, s.length)).toIntOrNull(16) ?: 32
                        por(String(byteArrayOf(b.toByte()), CP1252)[0]); i += 4
                    } else if (prox.isLetter()) {
                        var j = i + 1
                        while (j < s.length && s[j] in 'a'..'z' || j < s.length && s[j] in 'A'..'Z') j++
                        val nome = s.substring(i + 1, j)
                        val k = j
                        if (j < s.length && s[j] == '-') j++
                        while (j < s.length && s[j].isDigit()) j++
                        val num = s.substring(k, j).toIntOrNull()
                        if (j < s.length && s[j] == ' ') j++
                        i = j
                        when (nome) {
                            "par", "line", "page", "row" -> if (!ignorar) sb.append('\n')
                            "tab", "cell" -> if (!ignorar) sb.append('\t')
                            "uc" -> uc = num ?: 1
                            "u" -> { if (!ignorar && num != null) sb.append((num and 0xFFFF).toChar()); pular = uc }
                            "endash", "emdash" -> por('-')
                            "lquote", "rquote" -> por('\'')
                            "ldblquote", "rdblquote" -> por('"')
                            "bin" -> i += num ?: 0
                            in DESTINOS_IGNORADOS -> ignorar = true
                        }
                    } else {
                        when (prox) {
                            '*' -> ignorar = true
                            '~' -> por(' ')
                            '_' -> por('-')
                            '\\', '{', '}' -> por(prox)
                            '\n', '\r' -> if (!ignorar) sb.append('\n')
                        }
                        i += 2
                    }
                }
                else -> { por(c); i++ }
            }
        }
        return Alinhador.ajustar(sb.toString().split('\n'), Alinhador.ehMonoespacada(s.substringAfter("\\fonttbl", "").substringBefore("}}")))
    }
}

/** Word 97-2003: contêiner OLE2 com a tabela de pedaços de texto (piece table). */
internal class ExtratorDoc(dados: ByteArray) {
    private val b: ByteBuffer = ByteBuffer.wrap(dados).order(ByteOrder.LITTLE_ENDIAN)
    private val tamSetor = 1 shl b.getShort(0x1E).toInt()
    private val tamMini = 1 shl b.getShort(0x20).toInt()
    private val limiteMini = b.getInt(0x38)
    private val fat: IntArray
    private val miniFat: IntArray
    private val mini: ByteArray
    private data class Entrada(val nome: String, val inicio: Int, val tamanho: Int)
    private val entradas: List<Entrada>

    init {
        val setores = mutableListOf<Int>()
        for (i in 0 until 109) b.getInt(0x4C + 4 * i).takeIf { it >= 0 }?.let(setores::add)
        var d = b.getInt(0x44)
        repeat(b.getInt(0x48).coerceIn(0, 10_000)) {
            if (d < 0) return@repeat
            val o = desloc(d)
            for (i in 0 until tamSetor / 4 - 1) b.getInt(o + 4 * i).takeIf { it >= 0 }?.let(setores::add)
            d = b.getInt(o + tamSetor - 4)
        }
        fat = inteiros(setores)
        val dir = ByteBuffer.wrap(cadeia(b.getInt(0x30))).order(ByteOrder.LITTLE_ENDIAN)
        entradas = (0 until dir.capacity() / 128).mapNotNull { i ->
            val o = i * 128
            val n = dir.getShort(o + 64).toInt()
            if (n < 2 || n > 64) null
            else Entrada(String(dir.array(), o, n - 2, Charsets.UTF_16LE), dir.getInt(o + 116), dir.getInt(o + 120))
        }
        miniFat = b.getInt(0x3C).let { if (it < 0) IntArray(0) else inteiros(setoresDe(it)) }
        mini = entradas.first { it.nome == "Root Entry" }.let { if (it.inicio < 0) ByteArray(0) else cadeia(it.inicio) }
    }

    private fun desloc(setor: Int) = (setor + 1) * tamSetor
    private fun inteiros(setores: List<Int>) = IntArray(setores.size * tamSetor / 4) { b.getInt(desloc(setores[it / (tamSetor / 4)]) + 4 * (it % (tamSetor / 4))) }
    private fun setoresDe(inicio: Int, tabela: IntArray = fat): List<Int> {
        val l = mutableListOf<Int>()
        var s = inicio
        while (s >= 0 && s < tabela.size && l.size <= tabela.size) { l += s; s = tabela[s] }
        return l
    }
    private fun cadeia(inicio: Int): ByteArray {
        val setores = setoresDe(inicio)
        val r = ByteArray(setores.size * tamSetor)
        setores.forEachIndexed { i, s ->
            val o = desloc(s)
            System.arraycopy(b.array(), o, r, i * tamSetor, minOf(tamSetor, b.capacity() - o).coerceAtLeast(0))
        }
        return r
    }
    private fun fluxo(nome: String): ByteArray {
        val e = entradas.firstOrNull { it.nome == nome } ?: throw IllegalArgumentException("Documento .doc sem $nome")
        if (e.tamanho >= limiteMini) return cadeia(e.inicio).copyOf(e.tamanho)
        val setores = setoresDe(e.inicio, miniFat)
        val r = ByteArray(setores.size * tamMini)
        setores.forEachIndexed { i, s -> System.arraycopy(mini, s * tamMini, r, i * tamMini, tamMini) }
        return r.copyOf(e.tamanho)
    }

    fun texto(): String {
        val doc = ByteBuffer.wrap(fluxo("WordDocument")).order(ByteOrder.LITTLE_ENDIAN)
        val opcoes = doc.getShort(0x0A).toInt()
        require(opcoes and 0x0100 == 0) { "Documento protegido por senha" }
        val tabela = ByteBuffer.wrap(fluxo(if (opcoes and 0x0200 != 0) "1Table" else "0Table")).order(ByteOrder.LITTLE_ENDIAN)
        val total = doc.getInt(0x4C)
        var p = doc.getInt(0x01A2)
        while (tabela.get(p).toInt() == 1) p += 3 + (tabela.getShort(p + 1).toInt() and 0xFFFF)
        val lcb = tabela.getInt(p + 1)
        p += 5
        val n = (lcb - 4) / 12
        val bruto = StringBuilder()
        for (i in 0 until n) {
            val tam = tabela.getInt(p + 4 * (i + 1)) - tabela.getInt(p + 4 * i)
            val fc = tabela.getInt(p + 4 * (n + 1) + 8 * i + 2)
            if (fc and 0x40000000 != 0) bruto.append(String(doc.array(), (fc and 0x3FFFFFFF) / 2, tam, CP1252))
            else bruto.append(String(doc.array(), fc, tam * 2, Charsets.UTF_16LE))
        }
        val sb = StringBuilder()
        var emCampo = 0
        for (c in bruto.take(total)) when (c.code) {
            0x13 -> emCampo++
            0x14 -> emCampo--
            0x15 -> {}
            0x0D, 0x0B, 0x0C, 0x07 -> sb.append('\n')
            0x1E -> sb.append('-')
            else -> if (emCampo <= 0 && (c.code >= 32 || c == '\t')) sb.append(c)
        }
        val fontes = String(tabela.array(), Charsets.UTF_16LE) + String(tabela.array().drop(1).toByteArray(), Charsets.UTF_16LE)
        return Alinhador.ajustar(sb.toString().split('\n'), Regex("Courier|Consolas|Lucida Console").containsMatchIn(fontes))
    }
}
