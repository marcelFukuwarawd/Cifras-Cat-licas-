// Sem nada do Android: este arquivo também é compilado para o navegador (módulo :web).
package br.cifras.app.dados

import br.cifras.nucleo.semAcentos

/**
 * Assuntos das leituras e das músicas. [forca]: quanto mais raro o assunto nas leituras do ano, mais ele diz sobre o dia.
 * [palavras] procura nos textos sem acentos e em minúsculas. Temas novos só podem entrar no fim da lista (veja [Etiquetas]).
 */
enum class Tema(val forca: Double, palavras: String) {
    PASTOR(2.6, "\\bpastor|ovelha|rebanho"),
    LUZ(2.3, "\\bluz|\\btrevas|lampada|ilumin|\\bcegos?\\b|resplandec"),
    AGUA(2.3, "agua viva|\\bfontes?\\b|\\bpoco\\b|batiz|batism|\\bsede de\\b|\\bjordao"),
    PAO(2.3, "\\bpao\\b|\\bpaes\\b|\\bmana\\b|\\bfome\\b|banquete|\\bcalice\\b|\\bceia\\b|minha carne"),
    CHAMADO(2.6, "segui-me|segue-me|sigam-me|seguir-me|seguiram|vinde apos|vem e segue|pescador|\\bmesse\\b|chamou|\\beis que venho\\b|eis-me aqui"),
    MISSAO(1.8, "\\benvi(?:o|ou|ei|ado|ar)\\b|\\bide\\b|anunci|evangeliz|testemunh|proclam|discipulos meus"),
    PERDAO(1.8, "perdo|pecad|misericord|arrepend|convert|compadec|compaix|piedade"),
    CRUZ(3.2, "\\bcruz|crucific|calvario|renuncie a si|derramado|cordeiro de deus"),
    AMOR(2.7, "\\bamor\\b|\\bamar|\\bamai|\\bamou|\\bamei|caridade"),
    CONFIANCA(2.3, "\\bmedo|coragem|\\bconfi|preocup|refugio|rochedo|tempestade|\\bbarca?\\b|\\bbarco\\b|vento|\\btemas\\b|temais|fortaleza"),
    CURA(2.3, "\\bcur(?:a|ou|ar|ado|ados|ai)\\b|doente|enferm|lepros|paralitic|\\bfebre|\\bsurdo|demonios?\\b|\\bcegos?\\b"),
    PALAVRA(1.4, "\\bpalavras?\\b|\\bescutai|\\bouvi hoje|a voz d|\\bescritura|\\blei\\b|mandamento|ensin"),
    ESPIRITO(2.5, "espirito santo|vosso espirito|teu espirito|paraclito|defensor|linguas de fogo|pentecostes|espirito da verdade|o espirito"),
    MARIA(2.5, "\\bmaria\\b(?! madalena)|\\bvirgem|minha alma engrandece|gabriel"),
    REI(2.4, "\\brei\\b|\\breis\\b|\\btrono|majestade|reinara"),
    REINO(1.6, "\\breino\\b|tesouro"),
    PAZ(3.2, "\\bpaz\\b"),
    SERVICO(2.4, "\\bservi(?:r|do|co|dor|dores)\\b|\\bservo|humil|lavar os pes|\\bcriancas?\\b|pequeninos|\\bultimos?\\b"),
    POBRES(2.6, "\\bpobres?\\b|justica|oprimid|\\bviuva|\\borfa|estrangeiro|\\bnu\\b|faminto"),
    LOUVOR(2.7, "\\blouv|dai gracas|cantai|cantico novo|canto novo|aclamai|bendi(?:ze|rei|to)|gratid|agradec"),
    ALEGRIA(2.2, "\\balegr|exult|jubil|felizes|bem-aventurad"),
    ORACAO(3.2, "\\borar\\b|\\borai|\\boracao|\\boracoes|clam(?:o|ei|ou|ar)\\b|\\bpedi\\b|\\bpedir"),
    VIDA(2.2, "ressusc|ressurrei|vida eterna|\\bmorada|\\btumulo|\\bsepulcro|ultimo dia|vivera|venceu a morte"),
    OFERTA(2.5, "\\boferec|\\boferta|talento|partilh|esmola"),
    COLHEITA(2.5, "\\bvinha|videira|semente|semea|trigo|\\bgraos?\\b|colheita|\\bfrutos?\\b"),
    IGREJA(2.1, "\\bigreja\\b|\\btemplo\\b|casa do senhor|casa de deus|\\bpedra|reunid|um so corpo|comunidade"),
    FAMILIA(3.2, "\\bfamilia\\b|\\besposo|\\besposa|casament|\\bnupci|\\blar\\b|bodas"),
    VIGIA(3.4, "vigia|vigil|preparad|preparai|\\baplain|\\bdesperta"),
    FE(2.3, "\\bfe\\b|\\bcre(?:r|io|des|em|ste)\\b|acredit"),
    CAMINHO(1.6, "\\bcaminh"),
    ANJOS(2.6, "\\banjos?\\b|arcanjo"),
    MONTE(4.0, "transfigur|\\btabor\\b|\\bmoises e elias"),
    TRINDADE(4.0, "trindade|em nome do pai e do filho"),
    ;

    val regex = Regex(palavras)
    fun conta(texto: String): Int = regex.findAll(texto).count()
}

private fun simples(t: String) = t.semAcentos().lowercase()

/**
 * Os assuntos principais da Missa do dia, com o peso de cada um. O Evangelho vale mais, depois o refrão do salmo e então
 * as outras leituras. Sem as leituras (sem internet, por exemplo), sobra o nome da celebração.
 */
fun temasDoDia(d: DiaLiturgico, evangelho: String = "", refrao: String = "", primeira: String = "", segunda: String = ""): Map<Tema, Double> {
    val nome = simples(d.nome); val e = simples(evangelho); val r = simples(refrao); val p = simples(primeira); val s = simples(segunda)
    return Tema.entries.associateWith { t ->
        val vezes = minOf(t.conta(e), 4) * 3 + minOf(t.conta(r), 1) * 4 + minOf(t.conta(p), 3) + minOf(t.conta(s), 2) + if (t.conta(nome) > 0) 6 else 0
        if (vezes >= 4) vezes * t.forca else 0.0
    }.entries.filter { it.value >= 9 }.sortedByDescending { it.value }.take(5).associate { it.key to it.value }
}

/** Tempos e dias que uma etiqueta pode ter, na ordem em que são escritos. Novos só no fim, até [VAGAS]. */
private val OCASIOES = listOf(
    "ADVENTO", "NATAL", "QUARESMA", "PASCOA", "EPIFANIA", "APRESENTACAO", "CINZAS", "SAO_JOSE", "RAMOS", "CEIA", "PAIXAO", "VIGILIA", "PENTECOSTES", "CORPUS", "CRISTO_REI", "FINADOS", "MARIA",
)
private const val VAGAS = 24

/** Quando e sobre o que é uma música. [so]: só cabe nas [ocasioes]; senão, apenas vem antes nelas. */
data class Etiquetas(val ocasioes: Set<String> = emptySet(), val so: Boolean = false, val temas: Set<Tema> = emptySet())

private val BLOCO = Regex("\\u2060([\\u200B\\u200C]+)\\u2060")

/** As etiquetas escondidas no nome do arquivo, logo depois da classificação (veja [esconder]). */
fun etiquetasDoNome(nome: String): Etiquetas? = BLOCO.findAll(nome).drop(1).firstOrNull()?.groupValues?.get(1)?.let { b ->
    fun tem(i: Int) = b.getOrNull(i) == '\u200C'
    Etiquetas(OCASIOES.filterIndexed { i, _ -> tem(1 + i) }.toSet(), tem(0), Tema.entries.filter { tem(1 + VAGAS + it.ordinal) }.toSet())
}

/** Escreve as etiquetas para pôr no nome do arquivo, depois de [esconder]. */
fun esconderEtiquetas(e: Etiquetas): String = (listOf(e.so) + List(VAGAS) { OCASIOES.getOrNull(it) in e.ocasioes } + Tema.entries.map { it in e.temas })
    .joinToString("", "\u2060", "\u2060") { if (it) "\u200C" else "\u200B" }

/** Os assuntos de uma música: os da lista ou, se ela não está lá, os que o próprio título diz. */
fun temasDaMusica(nome: String): Set<Tema> = TEMAS[nome] ?: Tema.entries.filter { it.conta(nome) > 0 }.toSet()

private val TEMAS: Map<String, Set<Tema>> = buildMap<String, MutableSet<Tema>> {
    fun em(tema: Tema, titulos: String) = titulos.trim().lines().flatMap { it.split(',') }.map { it.trim() }.filter { it.isNotEmpty() }.forEach { getOrPut(it) { mutableSetOf() } += tema }
    em(Tema.PASTOR, "sou bom pastor, ovelha perdida, pelos prados e campinas, e o senhor que me conduz")
    em(Tema.LUZ, """
        deixa a luz do ceu entrar, luz que vem brilhar, o senhor e a minha luz, de maos estendidas, louco de amor por jesus, peregrinos da esperanca, so podia ser jesus
        sacramento da comunhao, tao perto de mim, uma estrela ira brilhar, oracao de sao francisco, vigia esperando a aurora
    """)
    em(Tema.AGUA, "es agua viva, fonte de agua viva, fonte de vida, batiza me senhor, lava me, terra seca, inunda meu ser, quero mergulhar nas profundezas")
    em(Tema.PAO, """
        a forca da eucaristia, daqui do meu lugar, e bom estarmos juntos, eis o pao da vida, em procissao, entre nos, eu sou o pao da vida, majestosa eucaristia, meu coracao e para ti senhor
        minha vida tem sentido, nasceu em belem a casa do pao, o povo de deus, os graos que formam a espiga, pao da vida, pao e vinho apresentamos, pao e vinho pai poremos, senhor vem dar nos
        tomai comei, verbum panis, venho senhor, tao sublime sacramento, gloria a jesus na hostia santa, no silencio do altar, fica senhor comigo, alma de cristo, sacramento da comunhao, em teu altar
    """)
    em(Tema.CHAMADO, """
        pescador de homens, o senhor me chamou, tu es a razao da jornada, vocacao, alma missionaria, eu seguirei, o senhor necessitou de bracos, quero ouvir teu apelo, ida, a ti meu deus, vem eu mostrarei
        jesus o chama meu amigo, deus precisa de ti, um novo caminho, eis o tempo de conversao, mostra me senhor, tenho minhas maos, teu sou, eu e minha casa serviremos ao senhor, vem amigo vem
        um coracao para amar, quero dizer meu sim, conduza me
    """)
    em(Tema.MISSAO, """
        alma missionaria, vou evangelizar, anuncia me, como sao belos os pes do mensageiro, o senhor necessitou de bracos, ida, envia tua palavra, isaias, tu es a razao da jornada, espirito de deus
        eu e minha casa serviremos ao senhor, tenho minhas maos, forca e vitoria, vejam eu andei pelas vilas, mestre
    """)
    em(Tema.PERDAO, """
        contrito, perdao senhor, perdoa me, este pranto em minhas maos, tudo e do pai, eu te levantarei, senhor que vieste salvar, tende misericordia de nos, coracao igual ao teu, renova me
        ovelha perdida, eu me rendo a ti, eis o tempo de conversao, aos pes da tua cruz, a viagem, anuncia me, nao trates mal teu coracao, conheco um coracao, ceu na terra, redencao, vaso novo
        lava me, oracao de sao francisco, se bendito senhor
    """)
    em(Tema.CRUZ, """
        aos pes da tua cruz, apresentacao da santa cruz, bendita e louvada seja, eis o lenho da cruz, vitoria tu reinaras, ninguem te ama como eu, prova de amor maior nao ha, foi por voce, redencao
        porque ele vive, deus de amor, chegou a brisa, salve o cristo obediente, dialogo com deus, que mais podia eu ter feito, eu seguirei
    """)
    em(Tema.AMOR, """
        amar como jesus amou, amar te mais, aleluia como o pai me amou, deus e amor, deus de amor, eterno e seu amor, ha amor em mim, o amor de deus, o amor e o dom supremo, prova de amor maior nao ha
        simplesmente amar, te amarei, tarde te amei, um coracao para amar, derrama o teu amor aqui, e dom de amor, oferta de amor, doce e sentir, nao sei se descobriste, vou cantar teu amor
        o senhor me chamou, cancao da unidade, transfiguracao, a edificar a igreja, coracao igual ao teu, conheco um coracao, ninguem te ama como eu, foi por voce, olhar somente a ti, quem nos separara
        meu coracao transborda de amor, louco de amor por jesus, deus precisa de ti, procuro abrigo nos coracoes, tu que renovas
    """)
    em(Tema.CONFIANCA, """
        acalma minha tempestade, eu vou crer em ti, segura na mao de deus, nada te perturbe, noites traicoeiras, por que choras, israel eis o que diz o senhor, confissoes, nao da mais pra voltar
        quem nos separara, o deus do impossivel, autoridade e poder, presenca de jesus, terra seca, peregrinos da esperanca, a ti senhor, porque ele vive, deixa deus sonhar em ti, ao teu lado quero andar
        leao da tribo de juda, o senhor e a minha luz, forca e vitoria, eu te levantarei, a ti meu deus, estar em tuas maos, ida, es o deus de israel, minha alegria e estar perto de deus, pode a tristeza durar
    """)
    em(Tema.CURA, "cura senhor, oracao de cura, sim toquei em teu manto, o deus do impossivel, tao perto de mim, eu te levantarei, ovelha perdida, foi por voce, vem com a tua gloria")
    em(Tema.PALAVRA, """
        envia tua palavra, palavra de salvacao, tua palavra senhor, toda a biblia e comunicacao, louvor e gloria a ti senhor, senhor que a tua palavra, buscai primeiro, tu es o caminho, cantiga mariana
        es maria a virgem que sabe ouvir, quero ouvir teu apelo, senhor quem entrara, peregrinos da esperanca
    """)
    em(Tema.ESPIRITO, """
        batiza me senhor, cancao do espirito, conduza me, derrama o teu amor aqui, espirito de deus, espirito enche, eu navegarei, fica aqui senhor, inunda meu ser, meu pentecostes, vem espirito senhor
        vem fogo santo, vem queimar o nosso coracao, vinde espirito criador, quero mergulhar nas profundezas, vem com a tua gloria, conheco um coracao, estas entre nos, vamos celebrar, quando teu pai revelou
    """)
    em(Tema.MARIA, """
        a anunciacao de maria, a escolhida, a treze de maio, alianca de amor, augusta rainha, caminhando com maria, cancao a mae de deus e nossa, cantiga mariana, colo de mae, consagracao a nossa senhora
        es maria a virgem que sabe ouvir, imaculada maria do povo, mae do ceu morena, maria, maria da minha infancia, maria da noite escura, maria de deus nossa senhora da paz, maria de nazare, maria e o anjo
        maria exemplo de amor, maria minha mae, me consagro a ti, nossa senhora, nossa senhora implora, pelas estradas da vida, perfeito e quem te criou, povo de deus foi assim, quando teu pai revelou
        quem e esta que avanca, quero dizer meu sim, rainha da paz, romaria, salve rainha mae de deus, santa mais que tudo santa, sobe a jerusalem, sou consagrado teu, vem maria vem nos ajudar
        virgem do silencio, viva a mae de deus e nossa, foi nas bodas de cana, sem coracao
    """)
    em(Tema.REI, """
        ao que esta sentado no trono, ao unico, diante do rei, jesus e o rei, ouro incenso e mirras, reunimo nos aqui, tu es o rei dos reis, vitoria tu reinaras, vim para adorar, podes reinar
        aquele que habita, leao da tribo de juda, batei palmas povos todos, hosana, hosana hei, hosana hosana ao rei, majestosa eucaristia, forca e vitoria, vamos celebrar com jubilo, gloria a jesus na hostia santa
        autoridade e poder, imaculada maria do povo
    """)
    em(Tema.REINO, "buscai primeiro, eu tenho um tesouro, vejam eu andei pelas vilas, sao muito felizes, amar como jesus amou, quem tem jesus tem tudo, es o sentido, tu es o centro, entao se vera")
    em(Tema.PAZ, "eu tenho paz como um rio, maria de deus nossa senhora da paz, oracao pela paz, paz em deus, quero te dar a paz, rainha da paz, sonho de paz, oracao de sao francisco, nada te perturbe, noite feliz, sem coracao")
    em(Tema.SERVICO, """
        eu e minha casa serviremos ao senhor, jesus manso e humilde de coracao, salve o cristo obediente, simplesmente amar, o senhor necessitou de bracos, quero ouvir teu apelo, a ti meu deus
        amar como jesus amou, tenho minhas maos, o tu que es o senhor da vida, prova de amor maior nao ha, ao teu lado quero andar, oracao de sao francisco, faz me fiel
    """)
    em(Tema.POBRES, "mae do ceu morena, eu tenho um barco, isaias, o amor e o dom supremo, espirito de deus, vejam eu andei pelas vilas, envia tua palavra, o senhor necessitou de bracos, procuro abrigo nos coracoes, sao muito felizes, venho a ti, nasceu em belem a casa do pao, o povo de deus")
    em(Tema.LOUVOR, """
        bendito louvado seja, bendito seja deus pai, bom e louvar, cantai a deus com alegria, cantarei ao meu senhor, em nome do pai, esta e a gente que louva o senhor, eu te louvarei, eu te louvarei senhor
        eu te louvo de coracao, hoje e tempo de louvar a deus, louvado seja o meu senhor, nao ha deus maior, o senhor e bom, obrigado senhor, quao grande es tu, quero louvar te, te louvarei, te louvo em verdade
        tu es digno, vem vem louvar, batei palmas povos todos, nosso deus e soberano, reunidos aqui, quero transformar numa cancao, vamos adorar a deus, toquem as trombetas e o senhor quem chega, o meu senhor tem muitos filhos
        meu deus e bom pra mim, bencao sobre bencao, deus habita, vamos celebrar com jubilo
    """)
    em(Tema.ALEGRIA, """
        a alegria, a maior alegria do mundo, alegrai vos, cantai a deus com alegria, minha alegria e estar perto de deus, sao muito felizes, vamos celebrar com jubilo, nao pode ser triste, eu sou feliz
        pode a tristeza durar, em tua presenca, eu te louvarei, o senhor e bom, vinde alegres cantemos, o senhor me chamou, esta e a gente que louva o senhor
    """)
    em(Tema.ORACAO, "dialogo com deus, oracao de cura, oracao pela familia, oracao pela paz, venho a ti, mais intimo, de ti preciso, estar contigo, em tua presenca, por que choras, o deus do impossivel, ao teu lado quero andar, mestre")
    em(Tema.VIDA, """
        antes da morte e ressurreicao, cristo ressuscitou, porque ele vive, eu sou o pao da vida, quem tem jesus tem tudo, faco novas todas as coisas, presenca de jesus, cantai cristaos afinal, redencao, estar em tuas maos
        segura na mao de deus, vamos celebrar, eis o pao da vida, eu te levantarei, deus de amor, tu que renovas
    """)
    em(Tema.OFERTA, """
        de maos estendidas, em procissao, meu coracao e para ti senhor, minha vida tem sentido, oferta de amor, pao e vinho apresentamos, pao e vinho pai poremos, e dom de amor, os graos que formam a espiga
        tenho minhas maos, o tu que es o senhor da vida, foi nas bodas de cana, a ti meu deus, em teu altar, venho a ti, sobe a jerusalem
    """)
    em(Tema.COLHEITA, "estar em tuas maos, os graos que formam a espiga, que mais podia eu ter feito, minha vida tem sentido, que germine o salvador, envia tua palavra, tua palavra senhor, pao e vinho pai poremos, senhor que a tua palavra")
    em(Tema.IGREJA, "a edificar a igreja, tu es pedro, reunidos aqui, cancao da unidade, aleluia quando estamos unidos, e bom estarmos juntos, daqui do meu lugar, mestre, procuro abrigo nos coracoes, em procissao, vamos celebrar com jubilo, estas entre nos, o povo de deus, terra seca, deus habita")
    em(Tema.FAMILIA, "oracao pela familia, caminhando eu vou, eu e minha casa serviremos ao senhor, foi nas bodas de cana, nao sei se descobriste, maria de nazare, sao jose, vinde alegres cantemos")
    em(Tema.VIGIA, "preparai o caminho, vigia esperando a aurora, entao se vera, vem o senhor com o teu povo, senhor vem salvar, ouve se na terra")
    em(Tema.FE, "eu creio em deus, eu vou crer em ti, tudo e possivel, sim toquei em teu manto, estas entre nos, acalma minha tempestade, sao jose, es maria a virgem que sabe ouvir, o deus do impossivel, autoridade e poder, porque ele vive, faz me fiel")
    em(Tema.CAMINHO, """
        tu es o caminho, um novo caminho, caminhando eu vou, mostra me senhor, a viagem, vem eu mostrarei, tu es a razao da jornada, preparai o caminho, peregrinos da esperanca, a forca da eucaristia
        a ti senhor, eis o tempo de conversao, te louvo em verdade, caminhando com maria, pelas estradas da vida, eu seguirei, vem o senhor com o teu povo
    """)
    em(Tema.ANJOS, "anjos de deus, anjos em ordem de batalha, manda teus anjos, senhor poe teus anjos aqui, maria e o anjo, a anunciacao de maria")
    em(Tema.MONTE, "transfiguracao, mestre")
    em(Tema.TRINDADE, "em nome do pai, bendito seja deus pai, eu creio em deus")
}
