// O que a página (docs/) chama das regras do aplicativo.
package br.cifras.app.dados

import br.cifras.nucleo.CifraLida
import br.cifras.nucleo.objeto
import br.cifras.nucleo.tituloDoArquivo

class Musica(val id: String, val titulo: String, val sugeridas: Set<Classe>, val etiquetas: Etiquetas?)

/** Todas as classificações, na ordem da Missa: {id, rotulo}. */
@JsExport fun todasAsClasses(): Array<dynamic> = Classe.entries.map { objeto("id" to it.name, "rotulo" to it.rotulo) }.toTypedArray()
@JsExport fun sugeridasPara(nome: String): Array<String> = (classesDoNome(nome) ?: classesSugeridas(tituloDoArquivo(nome))).sorted().map { it.name }.toTypedArray()

@JsExport fun enderecoYouTubeMusic(titulo: String, c: CifraLida?): String = buscaNoYouTubeMusic(titulo, c?.cifra)
@JsExport fun enderecoYouTube(titulo: String, c: CifraLida?): String = buscaNoYouTube(titulo, c?.cifra)

/** Um dia do calendário litúrgico, a partir da linha dele em docs/liturgia. */
@JsExport
class DiaDaMissa(ano: Int, linha: String) {
    private val d = lerDia(ano, linha)
    val dia: Int = d.data.dayOfMonth
    val mes: Int = d.data.monthValue
    val nome: String = d.nome
    val grau: String = d.grau.rotulo
    val cor: String = d.cor.rotulo
    val ordemDaCor: Int = d.cor.ordinal
    val tempo: String = d.tempo.rotulo
    val anoLiturgico: String = d.ano.toString()
    val facultativas: Array<String> = d.facultativas.toTypedArray()
    val destaque: Boolean = d.destaque
    val semAleluia: Boolean = semAleluia(d)
    val domingoSemGloria: Boolean = d.grau == Grau.DOMINGO && !temGloria(d)
    /** {id, rotulo, classe}, na ordem em que acontecem; classe só nos que recebem músicas. */
    val momentos: Array<dynamic> = momentos(d).map { objeto("id" to it.name, "rotulo" to it.rotulo, "classe" to it.classe?.name) }.toTypedArray()

    /** Códigos das músicas sugeridas. [musicas]: {id, titulo, nome}; [classes]: as classificações de cada uma, na mesma ordem.
     *  [leituras]: evangelho, refrão do salmo, primeira e segunda leituras; vazio se ainda não chegaram. */
    fun sugerir(classe: String, musicas: Array<dynamic>, classes: Array<Array<String>>, leituras: Array<String>): Array<String> {
        val delas = musicas.indices.associate { (musicas[it].id as String) to classes[it].map(Classe::valueOf).toSet() }
        fun l(i: Int) = leituras.getOrNull(i).orEmpty()
        val temas = temasDoDia(d, l(0), l(1), l(2), l(3))
        return sugerir(d, Classe.valueOf(classe), musicas.map { Musica(it.id as String, it.titulo as String, emptySet(), etiquetasDoNome(it.nome as String)) }, delas, temas).map { it.id }.toTypedArray()
    }
}
