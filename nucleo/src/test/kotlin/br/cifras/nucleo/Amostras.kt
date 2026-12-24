package br.cifras.nucleo

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import java.io.File
import kotlin.test.Test

/** Mesma leitura de glifos que o app faz com o PDFBox do Android. */
fun glifosDoPdf(dados: ByteArray): List<List<MontadorPdf.Glifo>> = PDDocument.load(dados).use { doc ->
    val paginas = List(doc.numberOfPages) { mutableListOf<MontadorPdf.Glifo>() }
    object : PDFTextStripper() {
        override fun processTextPosition(t: TextPosition) {
            paginas[currentPageNo - 1] += MontadorPdf.Glifo(t.unicode, t.xDirAdj.toDouble(), t.yDirAdj.toDouble(), t.widthDirAdj.toDouble(), t.fontSizeInPt.toDouble())
        }
    }.getText(doc)
    paginas
}

fun Cifra.desenhar(): String = "tom=${tomOriginal?.nome}\n" + linhas.joinToString("\n") { l ->
    val topo = StringBuilder()
    if (l.tipo == TipoLinha.LETRA) l.acordes.forEach { topo.append(" ".repeat(maxOf(0, it.coluna - topo.length))).append(it.texto) }
    (if (topo.isEmpty()) "" else "L^ $topo\n") + l.tipo.name.take(1) + ": " + l.texto
}

/** Inspeção manual: AMOSTRAS=/pasta ./gradlew :nucleo:test --tests '*Amostras*' */
class Amostras {
    @Test fun mostrar() {
        val pasta = System.getenv("AMOSTRAS") ?: return
        // nomes.tsv (opcional): código do arquivo e nome dele no Drive
        val titulos = File(pasta, "nomes.tsv").takeIf { it.exists() }?.readLines().orEmpty().associate { it.substringBefore('\t') to tituloDoArquivo(it.substringAfter('\t')) }
        File(pasta).listFiles()!!.filter { it.extension in setOf("pdf", "docx", "doc", "rtf", "odt") }.sorted().forEach { f ->
            val texto = if (f.extension == "pdf") MontadorPdf.montar(glifosDoPdf(f.readBytes())) else Extratores.extrair(f.name, f.readBytes())
            println("######## ${f.name}\n" + LeitorCifra.ler(texto, titulos[f.nameWithoutExtension] ?: f.nameWithoutExtension).desenhar())
        }
    }
}

/** Compara as posições calculadas do DOCX com as do mesmo arquivo desenhado em PDF pelo LibreOffice. */
class PosicoesReais {
    @Test fun acordesFicamNaMesmaSilabaDoArquivo() {
        val docs = System.getenv("AMOSTRAS") ?: return
        val pdfs = System.getenv("RENDER") ?: return
        var total = 0; var iguais = 0; var perto = 0
        File(pdfs).listFiles()!!.filter { it.extension == "pdf" }.sorted().forEach { pdf ->
            fun pares(c: Cifra) = c.linhas.filter { it.tipo == TipoLinha.LETRA && it.acordes.isNotEmpty() }
            val real = pares(LeitorCifra.ler(MontadorPdf.montar(glifosDoPdf(pdf.readBytes()))))
            val nosso = pares(LeitorCifra.ler(Extratores.extrair("a.docx", File(docs, pdf.nameWithoutExtension + ".docx").readBytes())))
            fun chave(l: Linha) = l.texto.filter { it.isLetter() } + l.acordes.joinToString { it.texto }
            val porChave = real.groupBy(::chave).mapValues { ArrayDeque(it.value) } // versos repetidos, na ordem
            var t = 0; var ig = 0
            nosso.forEach { n ->
                val r = porChave[chave(n)]?.removeFirstOrNull() ?: return@forEach
                // coluna medida em letras à esquerda, imune a espaços repetidos
                fun pos(l: Linha, a: AcordePos) = l.texto.take(a.coluna).count { !it.isWhitespace() }
                n.acordes.zip(r.acordes).forEach { (x, y) ->
                    val d = Math.abs(pos(n, x) - pos(r, y)); t++
                    if (d == 0) ig++ ; if (d <= 1) perto++ else println("  ${pdf.name} dif=$d ${x.texto} em '${n.texto}'")
                }
            }
            println("${pdf.name}: linhas ${nosso.size}, acordes comparados $t, iguais $ig"); total += t; iguais += ig
        }
        println("TOTAL $total iguais $iguais até 1 letra $perto")
    }
}

/** Mede o acompanhamento com hipóteses gravadas do Vosk (linha real, definitiva, texto). VOZ=/pasta com letra.txt e h*.tsv */
class VozReal {
    @Test fun medir() {
        val pasta = File(System.getenv("VOZ") ?: return)
        val letra = LeitorCifra.ler(File(pasta, "letra.txt").readText())
        pasta.listFiles()!!.filter { it.extension == "tsv" }.sorted().forEach { f ->
            val s = Seguidor(letra.linhas)
            val dif = f.readLines().map { it.split("\t") }.map { (real, fim, h) -> s.ouvir(h, fim == "1") - real.toInt() }
            println("VOZ ${f.name}: na linha certa ${dif.count { it == 0 } * 100 / dif.size}%, até 1 linha ${dif.count { it in -1..1 } * 100 / dif.size}%, pior ${dif.minOf { it }}..${dif.maxOf { it }}, final ${dif.last()}  $dif")
        }
    }
}
