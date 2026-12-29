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
    val linhas: Array<dynamic> = paraPagina(cifra.linhas)
    /** As mesmas, sem as cifras; null nas que somem, para as posições não mudarem. */
    fun linhasSoLetra(): Array<dynamic> = paraPagina(cifra.linhasSoLetra())
}

private fun paraPagina(linhas: List<Linha?>): Array<dynamic> = linhas.map { l ->
        if (l == null) null else objeto(
            "tipo" to l.tipo.name, "texto" to l.texto, "repetida" to l.repetida,
            "acordes" to l.acordes.map { objeto("coluna" to it.coluna, "texto" to it.texto) }.toTypedArray(),
            "palavras" to if (l.tipo == TipoLinha.LETRA) palavrasDaLinha(l) else null,
        )
    }.toTypedArray()

private fun convite(nome: String, ids: Array<String>, tons: Array<Int>) = Convite(nome, ids.toList().zip(tons.toList()))
/** Mensagem do WhatsApp com a playlist; [titulos] na mesma ordem de [ids]. */
@JsExport fun mensagemDaPlaylist(nome: String, ids: Array<String>, titulos: Array<String>, tons: Array<Int>): String =
    ids.zip(titulos).toMap().let { t -> convite(nome, ids, tons).mensagem { t[it] } }
@JsExport fun linkDaPlaylist(nome: String, ids: Array<String>, tons: Array<Int>): String = convite(nome, ids, tons).link()
/** { nome, musicas: [{ id, tom }] } ou null. */
@JsExport fun lerPlaylist(texto: String): dynamic = Convite.ler(texto)?.let { c -> objeto("nome" to c.nome, "musicas" to c.musicas.map { (id, tom) -> objeto("id" to id, "tom" to tom) }.toTypedArray()) }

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

private fun ritmo(c: Compasso) = objeto("id" to c.name, "rotulo" to c.rotulo, "andamento" to c.andamento)
@JsExport fun compassosDoKaraoke(): Array<dynamic> = listOf(Compasso.DOIS, Compasso.TRES, Compasso.QUATRO, Compasso.SEIS).map(::ritmo).toTypedArray()
@JsExport fun timbresDoKaraoke(): Array<dynamic> = Timbre.entries.map { objeto("id" to it.name, "rotulo" to it.rotulo) }.toTypedArray()
/** O compasso escrito no arquivo, ou 4/4. */
@JsExport fun compassoDaCifra(c: CifraLida): dynamic = ritmo(c.cifra.compassoEscrito() ?: Compasso.QUATRO)
@JsExport fun temKaraoke(c: CifraLida): Boolean = c.cifra.passos(Compasso.QUATRO).isNotEmpty()

/** O acompanhamento da música, em pedaços de som; ver [Banda]. */
@JsExport
class Karaoke(c: CifraLida, compasso: String, private val taxa: Int) {
    private val passos = c.cifra.passos(Compasso.valueOf(compasso))
    private val sons = mutableMapOf<String, ShortArray?>()
    private fun violao(acorde: String) = sons.getOrPut(acorde) { Violao.formas(acorde).firstOrNull()?.let { Violao.som(it, taxa) } }
    private val banda = Banda(passos, Compasso.valueOf(compasso), taxa, ::violao)
    val acabou: Boolean get() = banda.acabou
    val linha: Int get() = passos.getOrNull(banda.atual)?.linha ?: -1
    fun ajustar(tom: Int, timbre: String, andamento: Int) { banda.tom = tom; banda.timbre = Timbre.valueOf(timbre); banda.andamento = andamento }
    fun irPara(linha: Int) = banda.irPara(linha)
    fun preencher(saida: ShortArray) = banda.preencher(saida)
    /** Deixa pronto o som do próximo acorde do violão que ainda falta, para a troca não atrasar. */
    fun adiantar() {
        if (banda.timbre != Timbre.VIOLAO) return
        for (i in banda.atual until passos.size) { val a = Acordes.transpor(passos[i].acorde, banda.tom, false); if (a !in sons) { violao(a); return } }
    }
}
