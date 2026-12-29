package br.cifras.app.dados

import br.cifras.nucleo.soLetra
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import br.cifras.nucleo.Acordes
import br.cifras.nucleo.Cifra
import br.cifras.nucleo.Linha
import br.cifras.nucleo.TipoLinha
import br.cifras.nucleo.palavras
import br.cifras.nucleo.tomDoTitulo
import java.io.OutputStream

/**
 * A música em uma folha A4, com a diagramação das folhas da pasta: título azul entre duas linhas,
 * letra preta e cifras em vermelho escuro. O corpo da letra diminui até tudo caber na página.
 */
class FolhaA4(contexto: Context, tituloOriginal: String, private val conteudo: Conteudo, private val semitons: Int, soLetra: Boolean = false) {
    private class Texto(val t: String, val x: Float, val y: Float, val estilo: Paint)
    private class Bloco(val altura: Float, val largura: Float, val textos: List<Texto>, val vazio: Boolean = false)
    private class Arranjo(val corpo: Float, val colunas: List<List<Bloco>>)

    // A mesma letra das folhas (Liberation Sans tem as medidas da Arial)
    private val arial = Typeface.createFromAsset(contexto.assets, "com/tom_roush/pdfbox/resources/ttf/LiberationSans-Regular.ttf")
    private val cifra: Cifra = conteudo.cifra
    private val titulo = tituloNoTom(tituloOriginal, cifra, semitons)
    private val bemol = cifra.tomOriginal?.transpor(semitons)?.usaBemol ?: (semitons < 0)

    /** Só o que está no arquivo: o refrão que o app repete na tela continua como "(Refrão)" no papel. */
    private val linhas = (if (soLetra) cifra.soLetra() else cifra).linhas.filter { !it.repetida && it.tipo != TipoLinha.AUTOR }

    /** O autor fica pequeno, à direita, logo abaixo do título, como nas folhas da pasta. */
    private val autor = cifra.linhas.firstOrNull { it.tipo == TipoLinha.AUTOR }?.texto
    private val maior = if (soLetra) MAIOR_SO_LETRA else MAIOR
    private val inicio = if (autor == null) INICIO else INICIO + 12f

    /** "Comunhão", "Entrada": o momento da missa fica no alto, à esquerda, antes do título. */
    private val momento = linhas.firstOrNull()?.takeIf { it.tipo == TipoLinha.NOTA }
    private val arranjo by lazy { arrumar(linhas.drop(if (momento != null) 1 else 0).dropWhile { it.tipo == TipoLinha.VAZIA }) }

    fun gravar(saida: OutputStream) = gravar(listOf(this), saida)

    private fun por(pdf: PdfDocument) {
        fun pagina(desenhar: (Canvas) -> Unit) {
            val p = pdf.startPage(PdfDocument.PageInfo.Builder(LARGURA, ALTURA, pdf.pages.size + 1).create())
            desenhar(p.canvas)
            pdf.finishPage(p)
        }
        if (conteudo.paginas.isEmpty()) pagina(::desenhar)
        else for (b in conteudo.paginas) pagina { c ->
            val e = minOf(LARGURA / b.width.toFloat(), ALTURA / b.height.toFloat())
            val x = (LARGURA - b.width * e) / 2
            c.drawBitmap(b, null, RectF(x, 0f, x + b.width * e, b.height * e), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }

    private fun estilo(cor: Int, corpo: Float, negrito: Boolean = false, italico: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        typeface = arial; color = cor; textSize = corpo; isFakeBoldText = negrito; if (italico) textSkewX = -0.21f
    }

    fun desenhar(c: Canvas) {
        if (momento != null) c.drawText(momento.texto, MARGEM, TOPO - 8f, estilo(PRETO, 10f))
        val traco = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINHA_AZUL; strokeWidth = 0.9f }
        val nome = estilo(AZUL, 15f, negrito = true, italico = true)
        while (nome.measureText(titulo) > UTIL) nome.textSize -= 0.5f
        c.drawLine(LARGURA / 2f - 165f, TOPO, LARGURA / 2f + 165f, TOPO, traco)
        c.drawText(titulo, (LARGURA - nome.measureText(titulo)) / 2, TOPO + 24f, nome)
        c.drawLine(LARGURA / 2f - 165f, TOPO + 37f, LARGURA / 2f + 165f, TOPO + 37f, traco)

        if (autor != null) {
            val por = estilo(PRETO, 10f)
            while (por.measureText(autor) > UTIL) por.textSize -= 0.5f
            c.drawText(autor, LARGURA - MARGEM - por.measureText(autor), TOPO + 50f, por)
        }

        val a = arranjo
        val largura = (UTIL - VAO * (a.colunas.size - 1)) / a.colunas.size
        a.colunas.forEachIndexed { i, coluna ->
            var y = inicio
            for (b in coluna) {
                for (t in b.textos) c.drawText(t.t, MARGEM + i * (largura + VAO) + t.x, y + t.y, t.estilo)
                y += b.altura
            }
        }
    }

    /** Tamanho da letra escolhido, para os testes. */
    internal val corpoEColunas: Pair<Float, Int> get() = arranjo.let { it.corpo to it.colunas.size }

    /** Prefere uma coluna sem quebrar versos; se a letra ficar miúda, tenta quebrar versos ou usar duas colunas. */
    private fun arrumar(corpo: List<Linha>): Arranjo {
        var melhor: Arranjo? = null
        for ((colunas, quebra) in listOf(1 to false, 2 to false, 1 to true, 2 to true)) {
            var tamanho = maior
            while (tamanho >= MENOR && tamanho > (melhor?.corpo ?: 0f)) {
                tentar(corpo, tamanho, colunas, quebra)?.let { melhor = it }
                if (melhor?.corpo == tamanho) break
                tamanho -= 0.25f
            }
            if ((melhor?.corpo ?: 0f) >= CONFORTAVEL) break
        }
        return melhor ?: Arranjo(MENOR, listOf(blocos(corpo, MENOR, UTIL)))
    }

    private fun tentar(corpo: List<Linha>, tamanho: Float, colunas: Int, quebra: Boolean): Arranjo? {
        val largura = (UTIL - VAO * (colunas - 1)) / colunas
        val blocos = blocos(corpo, tamanho, if (quebra) largura else Float.MAX_VALUE)
        if (blocos.any { it.largura > largura }) return null
        val altura = FIM - inicio
        val saida = mutableListOf(mutableListOf<Bloco>())
        fun usado() = saida.last().sumOf { it.altura.toDouble() }.toFloat()
        // Estrofes inteiras; só divide a que não couber sozinha em uma coluna
        var i = 0
        while (i < blocos.size) {
            val estrofe = blocos.drop(i).let { r -> r.takeWhile { !it.vazio }.ifEmpty { r.take(1) } }
            val h = estrofe.sumOf { it.altura.toDouble() }.toFloat()
            val partes = if (h > altura) estrofe.map(::listOf) else listOf(estrofe)
            for (p in partes) {
                if (usado() + p.sumOf { it.altura.toDouble() }.toFloat() > altura) {
                    if (p.all { it.vazio }) continue
                    if (saida.size == colunas) return null
                    saida += mutableListOf<Bloco>()
                }
                if (saida.last().isNotEmpty() || !p.all { it.vazio }) saida.last() += p
            }
            i += estrofe.size
        }
        return Arranjo(tamanho, saida)
    }

    private fun blocos(corpo: List<Linha>, tamanho: Float, largura: Float): List<Bloco> {
        val letra = estilo(PRETO, tamanho)
        val acorde = estilo(VERMELHO, tamanho)
        val rotulo = estilo(VERMELHO, tamanho, negrito = true)
        val linha = tamanho * 1.15f
        return corpo.map { l ->
            when (l.tipo) {
                TipoLinha.VAZIA -> Bloco(linha, 0f, emptyList(), vazio = true)
                TipoLinha.SECAO -> "(${l.texto})".let { Bloco(linha, rotulo.measureText(it), listOf(Texto(it, 0f, tamanho, rotulo))) }
                TipoLinha.LETRA -> verso(l, letra, acorde, linha, largura)
                TipoLinha.ACORDES -> soAcordes(l, letra, acorde, linha, largura)
                TipoLinha.NOTA, TipoLinha.AUTOR -> verso(Linha(TipoLinha.LETRA, l.texto), letra, acorde, linha, largura)
                TipoLinha.TABLATURA -> estilo(PRETO, tamanho * 0.8f).apply { typeface = Typeface.MONOSPACE }.let { Bloco(linha, it.measureText(l.texto), listOf(Texto(l.texto, 0f, tamanho, it))) }
            }
        }
    }

    /** Cada acorde começa exatamente sobre a sua sílaba; a letra só se afasta se dois acordes fossem se encostar. */
    private fun verso(l: Linha, letra: Paint, acorde: Paint, linha: Float, max: Float): Bloco {
        val folga = letra.textSize * 0.35f
        val textos = mutableListOf<Texto>()
        val alturaAcorde = if (l.acordes.isEmpty()) 0f else linha
        var x = 0f; var y = 0f; var fimAcorde = -folga; var largura = 0f
        for (palavra in l.palavras()) {
            fun posicionar(inicio: Float, fimAnterior: Float): Triple<List<Float>, Float, Float> {
                var px = inicio; var fim = fimAnterior; var direita = inicio
                val xs = palavra.map { p ->
                    p.acorde?.let { a -> px = maxOf(px, fim + folga); fim = px + acorde.measureText(mudar(a)); direita = maxOf(direita, fim) }
                    direita = maxOf(direita, px + letra.measureText(p.texto.trimEnd()))
                    px.also { px += letra.measureText(p.texto) }
                }
                return Triple(xs, fim, direita)
            }
            var r = posicionar(x, fimAcorde)
            if (r.third > max && x > 0f) { y += alturaAcorde + linha; r = posicionar(0f, -folga) }
            palavra.forEachIndexed { i, p ->
                p.acorde?.let { textos += Texto(mudar(it), r.first[i], y + acorde.textSize, acorde) }
                if (p.texto.isNotBlank()) textos += Texto(p.texto.trimEnd(), r.first[i], y + alturaAcorde + letra.textSize, letra)
            }
            x = r.first.last() + letra.measureText(palavra.last().texto)
            fimAcorde = r.second
            largura = maxOf(largura, r.third)
        }
        return Bloco(y + alturaAcorde + linha, largura, textos)
    }

    private fun soAcordes(l: Linha, letra: Paint, acorde: Paint, linha: Float, max: Float): Bloco {
        val textos = mutableListOf<Texto>()
        var x = 0f; var y = 0f; var largura = 0f; var pos = 0
        fun por(t: String, e: Paint) {
            if (t.isBlank()) return
            if (x > 0f && x + e.measureText(t) > max) { x = 0f; y += linha }
            textos += Texto(t, x, y + letra.textSize, e)
            x += e.measureText(t); largura = maxOf(largura, x); x += letra.textSize
        }
        for (a in l.acordes) {
            por(l.texto.substring(minOf(pos, l.texto.length), minOf(maxOf(a.coluna, pos), l.texto.length)).trim(), letra)
            por(mudar(a.texto), acorde)
            pos = a.coluna + a.texto.length
        }
        por(l.texto.drop(pos).trim(), letra)
        return Bloco(y + linha, largura, textos)
    }

    private fun mudar(a: String) = Acordes.transpor(a, semitons, bemol)

    companion object {
        /** Um PDF só, com as folhas na ordem. */
        fun gravar(folhas: List<FolhaA4>, saida: OutputStream) {
            val pdf = PdfDocument()
            try { folhas.forEach { it.por(pdf) }; pdf.writeTo(saida) } finally { pdf.close() }
        }

        /** Tira o que o Android não aceita em nome de arquivo. */
        fun nomeSeguro(nome: String) = nome.replace(Regex("[\\\\/:*?\"<>|]"), "-") + ".pdf"

        /** A4 em pontos. */
        const val LARGURA = 595
        const val ALTURA = 842
        private const val MARGEM = 56f
        private const val TOPO = 58f
        private const val INICIO = TOPO + 54f
        private const val FIM = ALTURA - 42f
        private const val UTIL = LARGURA - MARGEM * 2
        private const val VAO = 22f
        private const val MAIOR = 12f
        private const val MAIOR_SO_LETRA = 16f
        private const val CONFORTAVEL = 9f
        private const val MENOR = 4f
        private const val PRETO = 0xFF000000.toInt()
        private const val VERMELHO = 0xFF990000.toInt()
        private const val AZUL = 0xFF3D85C6.toInt()
        private const val LINHA_AZUL = 0xFF3C78D8.toInt()

        private fun novoTom(cifra: Cifra, semitons: Int) = cifra.tomOriginal?.takeIf { semitons != 0 && cifra.temAcordes }?.transpor(semitons)?.nome

        /** "Noite Feliz (C)" tocada em Ré vira "Noite Feliz (D)". */
        fun tituloNoTom(titulo: String, cifra: Cifra, semitons: Int): String {
            val novo = novoTom(cifra, semitons) ?: return titulo
            return if (tomDoTitulo(titulo) == null) titulo else titulo.replaceFirst(TOM_NO_TITULO, "($novo)")
        }

        private val TOM_NO_TITULO = Regex("\\(\\s*[A-G][#b♯♭]?m?\\s*\\)")

        /** Nome de arquivo com o tom, sem os caracteres que o Android não aceita. */
        fun nomeDoArquivo(titulo: String, cifra: Cifra, semitons: Int): String {
            val tom = novoTom(cifra, semitons).takeIf { tomDoTitulo(titulo) == null }
            return nomeSeguro(tituloNoTom(titulo, cifra, semitons) + (tom?.let { " - tom $it" } ?: ""))
        }
    }
}
