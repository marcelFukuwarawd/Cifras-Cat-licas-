package br.cifras.app.dados

import br.cifras.nucleo.quaseIgual
import br.cifras.nucleo.semAcentos

private val PREFIXO = Regex("^(copia de|v2) +|^(letra|em do|do|re|mi|fa|sol|la|si|[a-g]) +- +")
private val FORA_DO_NOME = Regex("\\(.*|\\b\\d+\\b")
private val TOM_NO_FIM = Regex(" - +[a-g]$")
private val SIMBOLOS = Regex("[^a-z0-9]+")

/** Só as palavras do título: sem acentos, números, tom ou "Cópia de". */
fun nomeSimples(titulo: String): String =
    titulo.semAcentos().lowercase().trim().replace('_', ' ').replace(PREFIXO, "").replace(FORA_DO_NOME, " ").trim().replace(TOM_NO_FIM, "").replace(SIMBOLOS, " ").trim()

/**
 * Classificação escondida no nome do arquivo, em caracteres invisíveis: entre dois U+2060, um caractere para cada
 * [Classe], na ordem dela (U+200C: tem; U+200B: não tem). Classes novas só podem entrar no fim da lista.
 */
private val MARCA = Regex("\\u2060([\\u200B\\u200C]+)\\u2060")

fun classesDoNome(nome: String): Set<Classe>? =
    MARCA.find(nome)?.let { m -> Classe.entries.filter { m.groupValues[1].getOrNull(it.ordinal) == '\u200C' }.toSet() }

/** O nome sem a classificação escondida. */
fun semClasses(nome: String): String = nome.replace(MARCA, "")

/** Escreve a classificação para pôr no nome do arquivo. */
fun esconder(classes: Set<Classe>): String = Classe.entries.joinToString("", "\u2060", "\u2060") { if (it in classes) "\u200C" else "\u200B" }

/** Classificação que já vem pronta: pelo título, mesmo com um erro de digitação. Vale até o usuário mudar a da música. */
fun classesSugeridas(titulo: String): Set<Classe> {
    val nome = nomeSimples(titulo)
    return SUGESTOES[nome] ?: SUGESTOES.entries.firstOrNull { quaseIgual(it.key, nome) }?.value.orEmpty()
}

/** As classificações de cada música: as do usuário ou, se ele não mexeu, as que já vêm prontas. */
fun classesDe(musicas: List<Musica>, pessoais: Map<String, Set<Classe>>): Map<String, Set<Classe>> =
    musicas.associate { it.id to (pessoais[it.id] ?: it.sugeridas) }

private val SUGESTOES: Map<String, Set<Classe>> = buildMap<String, MutableSet<Classe>> {
    fun em(classe: Classe, titulos: String) = titulos.trim().lines().forEach { getOrPut(it.trim()) { mutableSetOf() } += classe }
    em(Classe.ENTRADA, """
        a escolhida
        alegrai vos
        bendita e louvada seja
        cristaos vinde todos
        derrama o teu amor aqui
        eis o tempo de converacao
        eis o tempo de conversao
        em nome do pai
        eu creio em deus
        hosana
        hosana hei
        hosana hosana ao rei
        manda teus anjos
        nasceu nos hoje um menino
        ouro incenso e mirras
        perdao senhor
        peregrinos da esperanca
        preparai o caminho
        que germine o salvador
        que santidade de vida
        senhor quem entrara
        senhor vem salvar
        tu es o rei dos reis
        vem vem louvar
        vigia esperando a aurora
        vinde alegres cantemos
    """)
    em(Classe.PERDAO, """
        confissoes
        conheco um coracao
        em teu altar
        kyrie eleison
        lava me
        perdao senhor
        perdoa me
        senhor que vieste salvar
    """)
    em(Classe.GLORIA, """
        eu creio em deus
        eu navegarei
        gloria a deus nas alturas
        gloria a deus nos altos ceus
        vinde cristaos
    """)
    em(Classe.ACLAMACAO, """
        aleluia alguem do povo exclama
        cantai cristaos afinal
        como o sol nasce da aurora
        como sao belos os pes do mensageiro
        envia tua palavra
        espirito de deus
        louvor e gloria a ti senhor
        palavra de salvacao
        salve o cristo obediente
    """)
    em(Classe.OFERTORIO, """
        a ti meu deus
        bendito seja deus pai
        e dom de amor
        em procissao
        estar em tuas maos
        este pranto em minhas maos
        meu coracao e para ti senhor
        nasceu em belem a casa do pao
        oferta de amor
        os graos que formam a espiga
        pao e vinho apresentamos
        quero transformar numa cancao
        se bendito senhor
        teu sou
        um coracao para amar
        uma cancao para amar
    """)
    em(Classe.SANTO, """
        santo
    """)
    em(Classe.CORDEIRO, """
        cordeiro de deus
    """)
    em(Classe.COMUNHAO, """
        a forca da comunhao
        a forca da eucaristia
        alma de cristo
        antes da morte e ressurreicao
        cantar a beleza da vida
        conheco um coracao
        daqui do meu lugar
        deus nos espera em belem
        dialogo com deus
        e dom de amor
        eis o pao da vida
        entre nos
        estas entre nos
        eu e minha casa serviremos ao senhor
        fica senhor comigo
        forca e vitoria
        isaias
        majestosa eucaristia
        maria de deus nossa senhora da paz
        oracao de sao francisco
        oracao pela paz
        pao da vida
        povo de deus foi assim
        prova de amor maior nao ha
        sacramento da comunhao
        se bendito senhor
        tomai comei
        vejam eu andei pelas vilas
        vem eu mostrarei
        vem o senhor com o teu povo
        venho senhor
        verbum panis
        vou cantar teu amor
    """)
    em(Classe.ADORACAO, """
        alma de cristo
        alma missionaria
        ao unico
        aos pes da tua cruz
        apresentacao da santa cruz
        coracao igual ao teu
        cura senhor
        diante do rei
        eis o lenho da cruz
        em tua presenca
        estar contigo
        eu te louvarei senhor
        fica senhor comigo
        forca e vitoria
        gloria a jesus na hostia santa
        jesus manso e humilde de coracao
        ninguem te ama como eu
        noites traicoeiras
        podes reinar
        quao grande es tu
        quero mergulhar nas profundezas
        so por ti jesus
        tao sublime sacramento
        te louvarei
        te louvo em verdade
        tudo e do pai
        vim para adorar
    """)
    em(Classe.NOSSA_SENHORA, """
        a escolhida
        a treze de maio
        agusta rainha
        alianca de amor
        augusta rainha
        caminhando com maria
        colo de mae
        como o sol nasce da aurora
        consagracao a nossa senhora
        da cepa brotou a rama
        imaculada maria do povo
        mae do ceu morena
        maria de deus nossa senhora da paz
        maria de nazare
        maria e o anjo
        maria minha mae
        nossa senhora
        pelas estradas da vida
        perfeito e quem te criou
        povo de deus foi assim
        rainha da paz
        romaria
        salve rainha mae de deus
        santa mais que tudo santa
        sobe a jerusalem
        tenho minhas maos
        vou evangelizar
    """)
    em(Classe.FINAL, """
        a escolhida
        a viagem
        bate o sino
        colo de mae
        como o sol nasce da aurora
        ida
        imaculada maria do povo
        maria de nazare
        noite feliz
        o povo de deus
        pelas estradas da vida
        segura na mao de deus
        senhor vem salvar
        simplesmente amar
        sobe a jerusalem
        vitoria tu reinaras
        vou evangelizar
    """)
}
