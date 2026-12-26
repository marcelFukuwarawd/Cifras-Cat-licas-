// Sem nada do Android: este arquivo também é compilado para o navegador (módulo :web).
package br.cifras.app.dados

import java.time.LocalDate

/** Momento da missa ou tema, na ordem da missa. Cada música pode ter vários. */
enum class Classe(val rotulo: String) {
    ENTRADA("Entrada"), PERDAO("Perdão"), GLORIA("Glória"), ACLAMACAO("Aclamação"), OFERTORIO("Ofertório"), SANTO("Santo"),
    CORDEIRO("Cordeiro"), COMUNHAO("Comunhão"), ADORACAO("Adoração"), NOSSA_SENHORA("Nossa Senhora"), FINAL("Final"),
}

/** "Entrada, Comunhão", sempre na mesma ordem. */
fun Set<Classe>?.rotulos(): String = orEmpty().sorted().joinToString { it.rotulo }

enum class CorLiturgica(val rotulo: String, val sigla: Char) { BRANCO("Branco", 'B'), VERDE("Verde", 'V'), ROXO("Roxo", 'R'), VERMELHO("Vermelho", 'E'), ROSA("Rosa", 'O') }

enum class Tempo(val rotulo: String, val sigla: Char) {
    ADVENTO("Tempo do Advento", 'A'), NATAL("Tempo do Natal", 'N'), COMUM("Tempo Comum", 'C'), QUARESMA("Tempo da Quaresma", 'Q'), TRIDUO("Tríduo Pascal", 'T'), PASCOA("Tempo Pascal", 'P')
}

enum class Grau(val rotulo: String, val sigla: Char) { SOLENIDADE("Solenidade", 'S'), DOMINGO("", 'D'), FESTA("Festa", 'F'), MEMORIA("Memória", 'M'), DIA("", '-') }

/** Um dia do calendário litúrgico do Brasil. [marca]: dias com cantos próprios ("RAMOS", "MARIA"...). */
data class DiaLiturgico(
    val data: LocalDate, val nome: String, val grau: Grau, val cor: CorLiturgica, val tempo: Tempo,
    val ano: Char, val semanal: Char, val marca: String?, val facultativas: List<String>,
) {
    /** Entra na lista de celebrações em destaque do mês. */
    val destaque: Boolean get() = grau == Grau.DOMINGO || (grau == Grau.SOLENIDADE && "Oitava" !in nome) || tempo == Tempo.TRIDUO || marca == "CINZAS" || data.dayOfWeek.value == 7
}

/** Uma linha dos arquivos de assets/liturgia. */
fun lerDia(a: Int, linha: String): DiaLiturgico {
    val p = linha.split('|')
    return DiaLiturgico(
        LocalDate.of(a, p[0].take(2).toInt(), p[0].drop(3).toInt()), p[1], Grau.entries.first { it.sigla == p[2][0] }, CorLiturgica.entries.first { it.sigla == p[3][0] },
        Tempo.entries.first { it.sigla == p[4][0] }, p[5][0], p[6][0], p[7].ifEmpty { null }, p[8].split(';').filter { it.isNotEmpty() },
    )
}
