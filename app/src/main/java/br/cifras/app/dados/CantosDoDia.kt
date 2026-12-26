package br.cifras.app.dados

import br.cifras.nucleo.semAcentos

/** Partes da Missa, na ordem em que acontecem. As que têm [classe] recebem sugestões de músicas. */
enum class Momento(val rotulo: String, val classe: Classe? = null) {
    ENTRADA("Entrada", Classe.ENTRADA), PERDAO("Perdão", Classe.PERDAO), GLORIA("Glória", Classe.GLORIA),
    PRIMEIRA("Primeira leitura"), SALMO("Salmo"), SEGUNDA("Segunda leitura"), EXTRAS("Outros textos"), ACLAMACAO("Aclamação", Classe.ACLAMACAO), EVANGELHO("Evangelho"),
    OFERTORIO("Ofertório", Classe.OFERTORIO), SANTO("Santo", Classe.SANTO), CORDEIRO("Cordeiro", Classe.CORDEIRO),
    COMUNHAO("Comunhão", Classe.COMUNHAO), ADORACAO("Adoração", Classe.ADORACAO), NOSSA_SENHORA("Nossa Senhora", Classe.NOSSA_SENHORA), FINAL("Final", Classe.FINAL),
}

/** Músicas que só cabem nestes tempos ou dias. */
private val SO_NO_TEMPO = mapOf(
    "apresentacao da santa cruz" to setOf("PAIXAO"),
    "bate o sino" to setOf("NATAL"),
    "cantai cristaos afinal" to setOf("PASCOA"),
    "como o sol nasce da aurora" to setOf("ADVENTO"),
    "cristaos vinde todos" to setOf("NATAL"),
    "da cepa brotou a rama" to setOf("ADVENTO"),
    "deus nos espera em belem" to setOf("ADVENTO", "NATAL"),
    "e dom de amor" to setOf("ADVENTO"),
    "eis o lenho da cruz" to setOf("PAIXAO"),
    "eis o tempo de converacao" to setOf("QUARESMA"),
    "eis o tempo de conversao" to setOf("QUARESMA"),
    "espirito de deus" to setOf("PENTECOSTES"),
    "hosana" to setOf("RAMOS"),
    "hosana hei" to setOf("RAMOS"),
    "hosana hosana ao rei" to setOf("RAMOS"),
    "isaias" to setOf("ADVENTO"),
    "louvor e gloria a ti senhor" to setOf("QUARESMA"),
    "nasceu em belem a casa do pao" to setOf("ADVENTO", "NATAL"),
    "nasceu nos hoje um menino" to setOf("NATAL"),
    "noite feliz" to setOf("NATAL"),
    "ouro incenso e mirras" to setOf("EPIFANIA"),
    "preparai o caminho" to setOf("ADVENTO"),
    "que germine o salvador" to setOf("ADVENTO"),
    "salve o cristo obediente" to setOf("RAMOS", "PAIXAO"),
    "senhor vem salvar" to setOf("ADVENTO"),
    "simplesmente amar" to setOf("NATAL"),
    "vigia esperando a aurora" to setOf("ADVENTO"),
    "vinde alegres cantemos" to setOf("SAO_JOSE"),
    "vinde cristaos" to setOf("NATAL"),
    "vitoria tu reinaras" to setOf("PAIXAO", "RAMOS"),
)

/** Músicas que servem sempre, mas vêm antes nestes tempos ou dias. */
private val COMBINA = mapOf(
    "a viagem" to setOf("QUARESMA"),
    "alegrai vos" to setOf("ADVENTO"),
    "alma de cristo" to setOf("CORPUS"),
    "antes da morte e ressurreicao" to setOf("CEIA", "PASCOA"),
    "bendita e louvada seja" to setOf("QUARESMA", "PAIXAO"),
    "cantar a beleza da vida" to setOf("ADVENTO"),
    "confissoes" to setOf("ADVENTO"),
    "conheco um coracao" to setOf("QUARESMA"),
    "derrama o teu amor aqui" to setOf("PENTECOSTES"),
    "eis o pao da vida" to setOf("CORPUS"),
    "em procissao" to setOf("PASCOA"),
    "envia tua palavra" to setOf("QUARESMA"),
    "estar em tuas maos" to setOf("PASCOA"),
    "este pranto em minhas maos" to setOf("QUARESMA"),
    "eu creio em deus" to setOf("PASCOA"),
    "eu navegarei" to setOf("PENTECOSTES"),
    "forca e vitoria" to setOf("CRISTO_REI"),
    "gloria a jesus na hostia santa" to setOf("CORPUS", "CRISTO_REI"),
    "lava me" to setOf("QUARESMA"),
    "luz que vem brilhar" to setOf("APRESENTACAO"),
    "majestosa eucaristia" to setOf("CORPUS"),
    "o povo de deus" to setOf("QUARESMA"),
    "oracao pela paz" to setOf("QUARESMA"),
    "perdao senhor" to setOf("QUARESMA"),
    "povo de deus foi assim" to setOf("ADVENTO"),
    "prova de amor maior nao ha" to setOf("QUARESMA", "RAMOS", "CEIA", "PAIXAO"),
    "que santidade de vida" to setOf("ADVENTO"),
    "quero mergulhar nas profundezas" to setOf("PENTECOSTES"),
    "se bendito senhor" to setOf("QUARESMA"),
    "segura na mao de deus" to setOf("QUARESMA"),
    "senhor que vieste salvar" to setOf("ADVENTO"),
    "senhor quem entrara" to setOf("QUARESMA"),
    "sobe a jerusalem" to setOf("APRESENTACAO"),
    "tao sublime sacramento" to setOf("CEIA", "CORPUS"),
    "tende misericordia de nos" to setOf("QUARESMA"),
    "teu sou" to setOf("QUARESMA"),
    "tomai comei" to setOf("CEIA"),
    "tu es o rei dos reis" to setOf("CRISTO_REI"),
    "tudo e do pai" to setOf("QUARESMA"),
    "vejam eu andei pelas vilas" to setOf("PASCOA"),
    "vem eu mostrarei" to setOf("ADVENTO"),
    "vem o senhor com o teu povo" to setOf("ADVENTO"),
    "venho senhor" to setOf("ADVENTO"),
)

private val VARIAS = setOf(Classe.GLORIA, Classe.SANTO, Classe.CORDEIRO)

/** Têm "aleluia", que não se canta na Quaresma. */
private val COM_ALELUIA = setOf("aleluia alguem do povo exclama", "como sao belos os pes do mensageiro")

/** Os dias marcados da Semana Santa também aceitam o que é da Quaresma, e os outros, o que é do seu tempo. */
private fun ocasioes(d: DiaLiturgico): Set<String> = setOfNotNull(d.marca, if (d.tempo == Tempo.TRIDUO) "QUARESMA".takeIf { d.marca != "VIGILIA" } else d.tempo.name, "PASCOA".takeIf { d.marca == "VIGILIA" })

fun semAleluia(d: DiaLiturgico): Boolean = d.tempo == Tempo.QUARESMA || d.marca == "CEIA" || d.marca == "PAIXAO"

/** O Glória é dos domingos fora do Advento e da Quaresma, das festas e das solenidades. */
fun temGloria(d: DiaLiturgico): Boolean = when {
    d.marca in setOf("PAIXAO", "CINZAS", "FINADOS") -> false
    d.marca in setOf("CEIA", "VIGILIA") -> true
    d.grau == Grau.SOLENIDADE || d.grau == Grau.FESTA -> true
    d.grau == Grau.DOMINGO -> d.tempo != Tempo.ADVENTO && d.tempo != Tempo.QUARESMA
    else -> "Oitava" in d.nome || "oitava" in d.nome
}

fun momentos(d: DiaLiturgico): List<Momento> = Momento.entries.filter {
    when (it) {
        Momento.GLORIA -> temGloria(d)
        Momento.PERDAO -> d.marca != "CINZAS" && d.marca != "PAIXAO"
        Momento.NOSSA_SENHORA -> d.marca == "MARIA"
        Momento.ENTRADA, Momento.OFERTORIO, Momento.SANTO, Momento.CORDEIRO, Momento.FINAL -> d.marca != "PAIXAO" // não há Missa na Sexta-feira Santa
        else -> true
    }
}

/**
 * Músicas da pasta para um momento da Missa: primeiro as próprias do dia, depois as do tempo litúrgico e então as que
 * servem sempre. Dentro de cada grupo a ordem muda de um dia para o outro, para não repetir as mesmas.
 */
fun sugerir(d: DiaLiturgico, classe: Classe, musicas: List<Musica>, classes: Map<String, Set<Classe>>): List<Musica> {
    val hoje = ocasioes(d)
    fun peso(m: Musica, nome: String): Int? {
        val so = SO_NO_TEMPO[nome]
        if (so != null && so.none { it in hoje }) return null
        if (semAleluia(d) && nome in COM_ALELUIA) return null
        val bom = so ?: COMBINA[nome].orEmpty()
        val deMaria = Classe.NOSSA_SENHORA in classes[m.id].orEmpty()
        return when {
            d.marca != null && d.marca in bom -> 0
            d.marca == "MARIA" && deMaria -> 0
            bom.any { it in hoje } -> 1
            deMaria && classe != Classe.FINAL && classe != Classe.NOSSA_SENHORA -> 3
            else -> 2
        }
    }
    return musicas.filter { classe in classes[it.id].orEmpty() }
        .mapNotNull { m -> val nome = nomeSimples(m.titulo); peso(m, nome)?.let { Triple(it, nome, m) } }
        .sortedWith(compareBy({ it.first }, { (it.second.hashCode() * 31 + d.data.toEpochDay().toInt()) * -1640531527 }, { it.third.titulo.length }))
        // Versões da mesma música contam uma vez; já "Santo", "Glória" e "Cordeiro" de mesmo nome são músicas diferentes.
        .distinctBy { (_, nome, m) -> if (classe in VARIAS) m.titulo.semAcentos().removePrefix("copia de ").trim() else nome }.map { it.third }
}
