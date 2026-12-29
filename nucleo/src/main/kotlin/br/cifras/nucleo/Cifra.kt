package br.cifras.nucleo

data class AcordePos(val coluna: Int, val texto: String)

enum class TipoLinha { SECAO, LETRA, ACORDES, TABLATURA, NOTA, AUTOR, VAZIA }

/**
 * LETRA: [texto] é a letra e [acordes] ficam sobre as colunas dela.
 * ACORDES: linha só de acordes (introdução, solo); [texto] é a linha original.
 * [repetida]: não está no arquivo; é o refrão escrito de novo onde ele só diz "(Refrão)".
 */
data class Linha(val tipo: TipoLinha, val texto: String = "", val acordes: List<AcordePos> = emptyList(), val repetida: Boolean = false)

data class Cifra(val linhas: List<Linha>, val tomOriginal: Tom?) {
    val temAcordes: Boolean get() = linhas.any { it.acordes.isNotEmpty() }
}

object LeitorCifra {
    /** Sinal invisível que o extrator põe antes do nome do autor. */
    internal const val MARCA_AUTOR = "\u2063"

    private val TOKEN = Regex("\\S+")
    private val NEUTRO = Regex("(?:[|/%.,+\\-–—:()\\[\\]*~]+|\\(?\\d{1,2}[xX]\\)?|\\(?[xX]\\d{1,2}\\)?|\\(?bis\\)?)", RegexOption.IGNORE_CASE)
    /** Avisos que acompanham os acordes ("2x", "final") e aparecem junto deles. */
    private val AVISO = Regex("\\(?(?:\\d{1,2}\\s?[xX]|[xX]\\d{1,2}|bis|final)\\)?", RegexOption.IGNORE_CASE)
    private val ROTULO = Regex("^\\s*(?:\\[[^\\]]{2,40}\\]|\\(?[\\p{L}][\\p{L}\\d ºª\\-]{1,24}:)\\s*")
    private val TAB = Regex("^\\s*[A-Ga-g]?[#b]?\\s*[|:)\\]]?[-|\\dhpbrsxX/\\\\~()^*. ]{6,}$")
    private const val NOMES_SECAO =
        "intro(?:du[cç][aã]o)?|ref|refr\\p{L}{1,3}o|estribilho|ponte|estrofe|verso|pr[eé][- ]?refr[aã]o|p[oó]s[- ]?refr[aã]o|final|solo|parte|interl[uú]dio|instrumental|coda"
    private val SECAO = Regex("^\\s*(?:\\[([^\\]]{2,40})\\]|\\(?((?:$NOMES_SECAO)(?:\\s+[\\divxa-e]{1,3})?)\\s*[:.]?\\)?)\\s*(\\(?\\d{1,2}[xX]\\)?)?\\s*$", RegexOption.IGNORE_CASE)
    private val REFRAO = Regex("(?:ref|refr\\p{L}{1,3}o|estribilho)", RegexOption.IGNORE_CASE)
    private val TOM = Regex("^\\s*(?:tom|key)\\s*(?:original)?\\s*[:=\\-]\\s*([A-G][#b♯♭]?m?)(?![\\p{L}\\d]).*$", RegexOption.IGNORE_CASE)
    private val FORMA = Regex("(?:forma|shape)[^\\n]*?\\s([A-G][#b♯♭]?m?)\\s*\\)?\\s*$")
    private val NOTA = Regex("^\\s*(?:capo(?:traste)?|afina[cç][aã]o|ritmo|bpm|compasso)\\b.*", RegexOption.IGNORE_CASE)
    private val EMBUTIDO = Regex("\\[([^\\]\\s]{1,14})\\]")
    private val DIRETIVA = Regex("^\\s*\\{\\s*([\\w_]+)\\s*:?\\s*(.*?)\\s*\\}\\s*$")

    private fun ehTablatura(linha: String) = TAB.inteiro(linha) && linha.contains("--")

    /** Acordes da linha, ou null se ela não for uma linha só de acordes. */
    fun acordesDaLinha(linha: String): List<AcordePos>? {
        if (linha.isBlank() || ehTablatura(linha)) return null
        val inicio = ROTULO.find(linha)?.takeIf { !Acordes.ehAcorde(it.value.trim().trim('[', ']')) }?.range?.last?.plus(1) ?: 0
        val achados = mutableListOf<AcordePos>()
        for (m in TOKEN.findAll(linha, inicio)) {
            val t = m.value
            when {
                Acordes.ehAcorde(t) -> achados += AcordePos(m.range.first, t)
                inicio == 0 && achados.isNotEmpty() && AVISO.inteiro(t) -> achados += AcordePos(m.range.first, t)
                NEUTRO.inteiro(t) -> {}
                // "A    7": o complemento escapou do acorde ao ajustar os espaços
                achados.isNotEmpty() && Regex("(?:7M?|9|m7?)").inteiro(t) -> achados[achados.lastIndex] = achados.last().let { it.copy(texto = it.texto + t) }
                // "G-D" ou "G|D": vários acordes colados
                else -> {
                    val partes = Regex("[^|–—\\-]+").findAll(t).toList()
                    if (partes.size < 2 || !partes.all { Acordes.ehAcorde(it.value) }) return null
                    partes.forEach { achados += AcordePos(m.range.first + it.range.first, it.value) }
                }
            }
        }
        return achados.ifEmpty { null }
    }

    /** Converte acordes embutidos ("[Am]Senhor") em linha de acordes + letra. */
    private fun expandirChordPro(linhas: List<String>): List<String> = linhas.flatMap { linha ->
        DIRETIVA.matchEntire(linha)?.let { d ->
            val (nome, valor) = d.destructured
            return@flatMap when (nome.lowercase()) {
                "key" -> listOf("Tom: $valor")
                "soc", "start_of_chorus" -> listOf("[Refrão]")
                "c", "comment" -> listOf("[$valor]")
                else -> emptyList()
            }
        }
        val embutidos = EMBUTIDO.findAll(linha).filter { Acordes.ehAcorde(it.groupValues[1]) }.toList()
        if (embutidos.isEmpty()) return@flatMap listOf(linha)
        val letra = StringBuilder()
        val topo = StringBuilder()
        var pos = 0
        for (m in embutidos) {
            letra.append(linha, pos, m.range.first)
            pos = m.range.last + 1
            while (letra.length < topo.length + (if (topo.isEmpty()) 0 else 1)) letra.append(' ')
            topo.append(" ".repeat(letra.length - topo.length)).append(m.groupValues[1])
        }
        letra.append(linha.substring(pos))
        if (letra.isBlank()) listOf(topo.toString()) else listOf(topo.toString(), letra.toString())
    }

    /** Moldura que ficou na mesma linha do título: "Noite Feliz        _      ______". */
    private val MOLDURA_NO_FIM = Regex("\\s{3,}_[_\\s]*$")
    private val ENFEITE = Regex("[\\s_=*–—-]{4,}")

    /**
     * Tira a moldura e o título do topo, que o app já mostra na barra. Muitas músicas começam com um
     * verso igual ao título: só sai a primeira ocorrência, antes de qualquer acorde e se não emendar em letra.
     */
    private fun semCabecalho(linhas: List<String>, titulo: String): List<String> {
        fun chave(s: String) = s.semAcentos().filter { it.isLetter() }
        val nome = chave(titulo)
        val semMoldura = linhas.filter { it.isBlank() || !ENFEITE.inteiro(it) }.map { it.replace(MOLDURA_NO_FIM, "") }
        val topo = semMoldura.indices.filter { semMoldura[it].isNotBlank() }.take(4).takeWhile { acordesDaLinha(semMoldura[it]) == null }
        val doTitulo = topo.firstOrNull { i ->
            val k = chave(semMoldura[i])
            val igual = k.length >= 3 && (k == nome || quaseIgual(k, nome) || (k in nome && k.length * 2 >= nome.length) || (k.startsWith(nome) && nome.isNotEmpty() && semMoldura[i].contains("__")))
            igual && !semMoldura.getOrElse(i + 1) { "" }.let(::ehLetra)
        }
        return semMoldura.filterIndexed { i, _ -> i != doTitulo }
    }

    private fun ehRefrao(l: Linha) = l.tipo == TipoLinha.SECAO && l.texto.startsWith("Refrão")

    private val NUMERADA = Regex("^\\s*\\d{1,2}\\s*[.)ªº\\-–].*")

    /**
     * Um "REF" sozinho depois da estrofe manda repetir o refrão: escreve-o por extenso para a leitura seguir reta.
     * Só vale quando o refrão foi rotulado com o texto logo abaixo; sem isso não dá para saber qual estrofe é ele.
     */
    private fun repetirRefrao(linhas: List<Linha>): List<Linha> {
        fun corpo(i: Int) = linhas.drop(i + 1).takeWhile { it.tipo != TipoLinha.VAZIA && it.tipo != TipoLinha.SECAO }
        var refrao = emptyList<Linha>()
        return linhas.flatMapIndexed { i, l ->
            if (!ehRefrao(l)) return@flatMapIndexed listOf(l)
            val c = corpo(i)
            if (c.isEmpty()) return@flatMapIndexed listOf(l) + refrao.map { it.copy(repetida = true) }
            if (refrao.isEmpty() && c.any { it.tipo == TipoLinha.LETRA } && !NUMERADA.inteiro(c.first().texto)) refrao = c
            listOf(l)
        }
    }

    /** "Comunhão", "Entrada" no topo da folha: é o momento da missa, não letra. */
    private fun marcarMomento(linhas: MutableList<Linha>) {
        val l = linhas.firstOrNull() ?: return
        // "Final" no alto é o canto final, não o fim da música
        if (l.tipo == TipoLinha.SECAO && l.texto == "Final") linhas[0] = Linha(TipoLinha.NOTA, l.texto)
        if (l.tipo == TipoLinha.LETRA && l.acordes.isEmpty() && linhas.getOrNull(1)?.tipo == TipoLinha.VAZIA && l.texto.split(' ').size <= 3)
            linhas[0] = Linha(TipoLinha.NOTA, l.texto)
    }

    /** O autor abre a música, sempre com um respiro antes da letra; o momento da missa, se houver, vem logo abaixo dele. */
    private fun porAutor(linhas: MutableList<Linha>, autor: String) {
        val abre = if (linhas.firstOrNull()?.tipo == TipoLinha.NOTA) 1 else 0
        if (linhas.isNotEmpty() && linhas.getOrNull(abre)?.tipo != TipoLinha.VAZIA) linhas.add(abre, Linha(TipoLinha.VAZIA))
        linhas.add(0, Linha(TipoLinha.AUTOR, autor))
    }

    /** Remove o recuo que o acorde e a letra têm em comum, sem mexer na posição relativa. */
    private fun linhaDeLetra(texto: String, acordes: List<AcordePos>): Linha {
        val recuo = minOf(texto.indexOfFirst { !it.isWhitespace() }, acordes.first().coluna)
        return Linha(TipoLinha.LETRA, texto.drop(recuo), acordes.map { it.copy(coluna = it.coluna - recuo) })
    }

    fun ler(texto: String, titulo: String = ""): Cifra {
        val (doAutor, daMusica) = texto.replace("\r\n", "\n").replace('\r', '\n').split('\n').partition { it.startsWith(MARCA_AUTOR) }
        val brutas = expandirChordPro(semCabecalho(daMusica.map { it.limpo() }, titulo).map(::expandirTabs))
        val saida = mutableListOf<Linha>()
        var tomDeclarado: Tom? = null
        var i = 0
        while (i < brutas.size) {
            val linha = brutas[i].trimEnd()
            i++
            val tom = TOM.matchEntire(linha)
            if (tom != null) {
                // "Tom: G (forma dos acordes no tom de F)": o que está escrito é a forma.
                val escrito = FORMA.find(linha)?.groupValues?.get(1) ?: tom.groupValues[1]
                tomDeclarado = tomDeclarado ?: Tom.ler(escrito.replaceFirstChar { it.uppercase() })
                continue
            }
            if (linha.isBlank()) {
                if (saida.isNotEmpty() && saida.last().tipo != TipoLinha.VAZIA) saida += Linha(TipoLinha.VAZIA)
                continue
            }
            if (ehTablatura(linha)) { saida += Linha(TipoLinha.TABLATURA, linha); continue }
            val acordes = acordesDaLinha(linha)
            if (acordes != null) {
                val seguinte = brutas.getOrNull(i)?.trimEnd()
                val temRotulo = ROTULO.find(linha) != null
                if (!temRotulo && seguinte != null && ehLetra(seguinte)) {
                    saida += linhaDeLetra(seguinte, acordes)
                    i++
                } else {
                    val recuo = linha.indexOfFirst { !it.isWhitespace() }
                    saida += Linha(TipoLinha.ACORDES, linha.drop(recuo), acordes.map { it.copy(coluna = it.coluna - recuo) })
                }
                continue
            }
            val secao = SECAO.matchEntire(linha)
            saida += when {
                secao != null -> Linha(
                    TipoLinha.SECAO,
                    (secao.groupValues[1].ifEmpty { secao.groupValues[2] }.trim().let { if (REFRAO.inteiro(it)) "Refrão" else it } + " " + secao.groupValues[3]).trim().replaceFirstChar { it.uppercase() },
                )
                NOTA.inteiro(linha) -> Linha(TipoLinha.NOTA, linha.trim())
                else -> Linha(TipoLinha.LETRA, linha.trim())
            }
        }
        while (saida.lastOrNull()?.tipo == TipoLinha.VAZIA) saida.removeAt(saida.lastIndex)
        marcarMomento(saida)
        doAutor.firstOrNull()?.let { por -> porAutor(saida, por.limpo().trim()) }
        val tom = tomDeclarado ?: tomDoTitulo(titulo) ?: Acordes.detectarTom(saida.flatMap { l -> l.acordes.map { it.texto } })
        return Cifra(repetirRefrao(saida), tom)
    }

    private fun ehLetra(l: String) =
        l.isNotBlank() && !ehTablatura(l) && acordesDaLinha(l) == null && !SECAO.inteiro(l) && !TOM.inteiro(l) && !NOTA.inteiro(l)

    private fun expandirTabs(l: String): String {
        if ('\t' !in l) return l
        val sb = StringBuilder()
        for (c in l) if (c == '\t') do sb.append(' ') while (sb.length % 8 != 0) else sb.append(c)
        return sb.toString()
    }
}

/** Título legível a partir do nome do arquivo. */
fun tituloDoArquivo(nome: String): String =
    nome.replace(Regex("\\.(pdf|docx?|odt|rtf|txt|cho|chordpro|pro|crd)$", RegexOption.IGNORE_CASE), "")
        .replace('_', ' ').replace(Regex("\\s+"), " ").trim()

/** Tom indicado no nome do arquivo, como em "Mãe do céu morena (C)". */
fun tomDoTitulo(titulo: String): Tom? =
    Regex("\\(\\s*([A-G][#b♯♭]?m?)\\s*\\)").find(titulo)?.let { Tom.ler(it.groupValues[1]) }

/** Trecho de letra que não pode ser quebrado; cada pedaço começa sob o seu acorde (se houver). */
data class Pedaco(val acorde: String?, val texto: String)

/** Divide a linha em palavras (com os espaços que as seguem) e estas nos pontos onde há acorde. */
fun Linha.palavras(): List<List<Pedaco>> {
    val fim = maxOf(texto.length, (acordes.maxOfOrNull { it.coluna } ?: -1) + 1)
    val t = texto.padEnd(fim)
    val porColuna = acordes.associateBy { it.coluna }
    val saida = mutableListOf<List<Pedaco>>()
    var palavra = mutableListOf<Pedaco>()
    var inicio = 0
    fun cortar(ate: Int) { if (ate > inicio) palavra += Pedaco(porColuna[inicio]?.texto, t.substring(inicio, ate)); inicio = ate }
    for (i in 1..fim) {
        val novaPalavra = i == fim || (t[i - 1] == ' ' && (t[i] != ' ' || i in porColuna))
        if (novaPalavra || i in porColuna) cortar(i)
        if (novaPalavra && palavra.isNotEmpty()) { saida += palavra; palavra = mutableListOf() }
    }
    return saida
}
