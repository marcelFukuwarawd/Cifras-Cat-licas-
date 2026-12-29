// O que a página (docs/) chama do núcleo.
package br.cifras.nucleo

internal fun objeto(vararg campos: Pair<String, Any?>): dynamic {
    val o: dynamic = js("({})")
    campos.forEach { (k, v) -> o[k] = v }
    return o
}

private fun tom(t: Tom?): dynamic = t?.let { objeto("indice" to it.indice, "menor" to it.menor, "nome" to it.nome, "bemol" to it.usaBemol) }

/** Uma música lida. Cada linha tem tipo, texto, acordes ({coluna, texto}), repetida e palavras ([{acorde, texto}]). */
@JsExport
class CifraLida internal constructor(internal val cifra: Cifra) {
    val temAcordes: Boolean = cifra.temAcordes
    val tom: dynamic = tom(cifra.tomOriginal)
    val linhas: Array<dynamic> = cifra.linhas.map { l ->
        objeto(
            "tipo" to l.tipo.name, "texto" to l.texto, "repetida" to l.repetida,
            "acordes" to l.acordes.map { objeto("coluna" to it.coluna, "texto" to it.texto) }.toTypedArray(),
            "palavras" to if (l.tipo == TipoLinha.LETRA) palavrasDaLinha(l) else null,
        )
    }.toTypedArray()
}

private fun palavrasDaLinha(l: Linha) = l.palavras().map { p -> p.map { objeto("acorde" to it.acorde, "texto" to it.texto) }.toTypedArray() }.toTypedArray()

/** Palavras de um texto sem acordes, para a folha A4. */
@JsExport fun palavrasDoTexto(texto: String): Array<dynamic> = palavrasDaLinha(Linha(TipoLinha.LETRA, texto)).unsafeCast<Array<dynamic>>()

@JsExport fun lerCifra(texto: String, titulo: String): CifraLida = CifraLida(LeitorCifra.ler(texto, titulo))
@JsExport fun extrair(nome: String, dados: ByteArray): String = Extratores.extrair(nome, dados)

/** [paginas]: para cada página, os caracteres como {texto, x, y, largura, corpo}. */
@JsExport fun montarPdf(paginas: Array<Array<dynamic>>): String = MontadorPdf.montar(paginas.map { p ->
    p.map { g -> MontadorPdf.Glifo(g.texto as String, g.x as Double, g.y as Double, g.largura as Double, g.corpo as Double) }
})

@JsExport fun transpor(acorde: String, semitons: Int, bemol: Boolean): String = Acordes.transpor(acorde, semitons, bemol)
@JsExport fun tomTransposto(indice: Int, menor: Boolean, semitons: Int): dynamic = tom(Tom(indice, menor).transpor(semitons))
@JsExport fun tomNoTitulo(titulo: String): dynamic = tom(tomDoTitulo(titulo))
@JsExport fun tituloDe(nome: String): String = tituloDoArquivo(br.cifras.app.dados.semClasses(nome))
@JsExport fun chaveDe(titulo: String): String = chaveAlfabetica(titulo)
@JsExport fun paraBusca(texto: String): String = texto.semAcentos()
@JsExport fun ehDaBiblioteca(nome: String): Boolean = entraNaBiblioteca(nome)
@JsExport fun larguraArial(texto: String, corpo: Double): Double = texto.sumOf { Medidas.largura(it, corpo, false, Medidas.Fonte.ARIAL) }

/** Um jeito de fazer o acorde no violão, da corda grave à aguda; ver [Forma]. */
@JsExport
class DesenhoDoAcorde internal constructor(private val forma: Forma) {
    val casas: Array<Int> = forma.casas.toTypedArray()
    val dedos: Array<Int> = forma.dedos.toTypedArray()
    /** Primeira e última corda da pestana, ou nada. */
    val pestana: Array<Int>? = forma.pestana?.let { arrayOf(it.first, it.last) }
    val inicio: Int = forma.inicio
    val casa: Int = forma.casa
    val temSolta: Boolean = forma.temSolta
    fun som(taxa: Int): ShortArray = Violao.som(forma, taxa)
}
@JsExport fun formasDoAcorde(acorde: String): Array<DesenhoDoAcorde> = Violao.formas(acorde).map(::DesenhoDoAcorde).toTypedArray()
@JsExport fun nomeDoAcorde(acorde: String): String = Acordes.limpar(acorde)

/** Acompanha o canto: diz a linha a destacar a partir do que foi ouvido. */
@JsExport
class SeguidorDaLetra(c: CifraLida) {
    private val seguidor = Seguidor(c.cifra.linhas)
    val frases: Array<String> = seguidor.frases.toTypedArray()
    fun ouvir(hipotese: String, definitiva: Boolean): Int = seguidor.ouvir(hipotese, definitiva)
    fun irPara(linha: Int) = seguidor.irPara(linha)
}
