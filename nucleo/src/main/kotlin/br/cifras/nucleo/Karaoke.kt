package br.cifras.nucleo

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

enum class Timbre(val rotulo: String) { VIOLINO("Violino"), VIOLAO("Violão"), ORGAO("Órgão") }

/** [tempos] por compasso, [silabas] que costumam caber em cada tempo e [andamento] inicial, em tempos por minuto. No 6/8 o tempo é a semínima pontuada. */
enum class Compasso(val rotulo: String, val tempos: Int, internal val silabas: Double, val andamento: Int, internal val duracoes: List<Int>) {
    QUATRO("4/4", 4, 2.0, 76, listOf(1, 2, 4, 8)),
    TRES("3/4", 3, 4 / 3.0, 96, listOf(1, 3, 6)),
    DOIS("2/4", 2, 2.0, 76, listOf(1, 2, 4)),
    SEIS("6/8", 2, 3.0, 56, listOf(1, 2, 4)),
}

/** Um acorde do acompanhamento: em que [linha] da cifra ele está e quantos [tempos] dura. */
data class Passo(val linha: Int, val acorde: String, val tempos: Int)

private val VOGAIS = Regex("[aeiouy]+")

internal fun silabas(texto: String): Int = palavrasDe(texto).sumOf { VOGAIS.findAll(it.semAcentos()).count() }

/** Compasso escrito no arquivo, como em "Compasso: 3/4" ou "Ritmo: valsa". */
fun Cifra.compassoEscrito(): Compasso? = linhas.filter { it.tipo == TipoLinha.NOTA }.firstNotNullOfOrNull { l ->
    Compasso.entries.firstOrNull { it.rotulo in l.texto } ?: Compasso.TRES.takeIf { "valsa" in l.texto.lowercase() }
}

/**
 * A sequência de acordes com a duração de cada um. A cifra não traz o ritmo: a duração vem das sílabas
 * cantadas em cada acorde, arredondada para o acorde trocar nos tempos do compasso. Cada linha da cifra
 * começa no primeiro tempo e ocupa compassos inteiros.
 */
fun Cifra.passos(compasso: Compasso): List<Passo> {
    val saida = mutableListOf<Passo>()
    var ultimo: String? = null
    acordesPorLinha().forEach { (i, trechos) ->
        if (ultimo == null && trechos.none { it.first != null }) return@forEach // letra antes do primeiro acorde
        val bruto = mutableListOf<Pair<String, Int>>()
        // As sílabas antes do primeiro acorde da linha são o embalo para ele, e não mais um acorde.
        val validos = if (trechos.size > 1 && trechos[0].first == null) trechos.drop(1) else trechos
        for ((a, s) in validos) {
            val acorde = a ?: ultimo!!
            val alvo = if (s < 0) compasso.tempos.toDouble() else s / compasso.silabas
            bruto += acorde to compasso.duracoes.minBy { Math.abs(it - alvo) }
            ultimo = acorde
        }
        // Quem dura um compasso começa no primeiro tempo dele: o acorde anterior espera.
        val d = IntArray(bruto.size)
        var tempo = 0
        for (k in bruto.indices) {
            val passo = minOf(bruto[k].second, compasso.tempos)
            val falta = (passo - tempo % passo) % passo
            if (k > 0) { d[k - 1] += falta; tempo += falta }
            d[k] = bruto[k].second
            tempo += d[k]
        }
        d[d.lastIndex] += (compasso.tempos - tempo % compasso.tempos) % compasso.tempos
        bruto.forEachIndexed { k, (a, _) -> saida += Passo(i, a, d[k]) }
    }
    return saida
}

/** Em cada linha, os acordes e as sílabas cantadas em cada um (-1: linha sem letra). Acorde null é a continuação do anterior. */
private fun Cifra.acordesPorLinha(): List<Pair<Int, List<Pair<String?, Int>>>> {
    fun trechos(l: Linha): List<Pair<String?, Int>> {
        val acordes = l.acordes.filter { Violao.notas(it.texto) != null }.sortedBy { it.coluna }
        if (l.tipo == TipoLinha.ACORDES) return acordes.map { it.texto to -1 }
        val cortes = acordes.map { minOf(it.coluna, l.texto.length) } + l.texto.length
        val antes = silabas(l.texto.substring(0, cortes[0]))
        return (if (antes > 0 || acordes.isEmpty()) listOf(null to antes) else emptyList()) +
            acordes.indices.map { acordes[it].texto to silabas(l.texto.substring(cortes[it], cortes[it + 1])) }
    }
    // Estrofe só com a letra: usa os acordes de uma estrofe anterior, verso por verso.
    val estrofes = mutableListOf<MutableList<Int>>(mutableListOf())
    linhas.forEachIndexed { i, l ->
        when (l.tipo) {
            TipoLinha.LETRA, TipoLinha.ACORDES -> estrofes.last() += i
            TipoLinha.VAZIA, TipoLinha.SECAO -> estrofes += mutableListOf<Int>()
            else -> {}
        }
    }
    val numerada = Regex("^\\s*\\d.*")
    fun temNumero(e: List<Int>) = numerada.matches(linhas[e.first()].texto)
    val cifradas = mutableListOf<List<Int>>()
    val saida = mutableListOf<Pair<Int, List<Pair<String?, Int>>>>()
    for (e in estrofes) {
        val letra = e.filter { linhas[it].tipo == TipoLinha.LETRA }
        if (e.isEmpty()) continue
        val modelo = if (letra.isEmpty() || e.any { i -> linhas[i].acordes.isNotEmpty() }) null else cifradas.minWithOrNull(
            compareBy({ Math.abs(it.size - letra.size) }, { temNumero(it) != temNumero(letra) }),
        )
        if (letra.isNotEmpty() && letra.any { linhas[it].acordes.isNotEmpty() }) cifradas += letra
        e.forEachIndexed { k, i ->
            val proprios = trechos(linhas[i])
            val emprestados = modelo?.let { trechos(linhas[it[k % it.size]]) }?.filter { it.first != null }.orEmpty()
            if (emprestados.isNotEmpty()) {
                val total = silabas(linhas[i].texto).toDouble() / maxOf(1, emprestados.sumOf { it.second })
                saida += i to emprestados.map { (a, s) -> a to (s * total + 0.5).toInt() }
            } else if (proprios.any { it.first != null || it.second > 0 }) saida += i to proprios
        }
    }
    return saida
}

/**
 * Toca os [passos] no compasso, em pedaços de som pedidos por [preencher]. Os três timbres são calculados
 * na hora. [tom], [timbre] e [andamento] podem mudar no meio da música.
 */
class Banda(private val passos: List<Passo>, private val compasso: Compasso, private val taxa: Int, private val violao: (String) -> ShortArray?) {
    var tom = 0
    var timbre = Timbre.ORGAO
    var andamento = compasso.andamento
    /** Passo que está soando. */
    var atual = 0
        private set
    /** Verdadeiro depois do último acorde, com o som já apagado. */
    val acabou: Boolean get() = atual >= passos.size && sobra <= 0

    private var tempo = 0 // dentro do passo
    private var noCompasso = 0
    private var falta = 0.0 // amostras até o próximo tempo
    private var sobra = (taxa * 1.8).toInt()
    private var tocando: Triple<String, Int, Timbre>? = null
    private val vozes = mutableListOf<Voz>()
    private val sala = Sala(taxa)
    private val ondas = mutableMapOf<Pair<Int, Timbre>, FloatArray>()

    /** Recomeça do primeiro acorde da [linha], ou do seguinte. */
    fun irPara(linha: Int) {
        atual = passos.indexOfFirst { it.linha >= linha }.takeIf { it >= 0 } ?: passos.size
        tempo = 0; noCompasso = 0; falta = 0.0; tocando = null
        if (atual < passos.size) sobra = (taxa * 1.8).toInt()
    }

    fun preencher(saida: ShortArray) {
        var i = 0
        while (i < saida.size) {
            if (atual < passos.size && falta < 1) baterTempo()
            else if (atual < passos.size && tocando?.let { it.second != tom || it.third != timbre } == true) soar(true)
            val n = if (atual < passos.size) minOf(saida.size - i, maxOf(1, falta.toInt())) else saida.size - i
            val mistura = FloatArray(n)
            vozes.forEach { it.somar(mistura) }
            vozes.removeAll { it.morta }
            val eco = when (timbre) { Timbre.ORGAO -> 0.42f; Timbre.VIOLINO -> 0.26f; Timbre.VIOLAO -> 0.1f }
            for (k in 0 until n) { val x = mistura[k]; saida[i + k] = (tanh(1.8f * (x + eco * sala.passar(x))) * 30000).toInt().toShort() }
            i += n
            falta -= n
            if (atual >= passos.size) sobra -= n
        }
    }

    private fun baterTempo() {
        if (tocando != null && ++tempo >= passos[atual].tempos) { tempo = 0; atual++ }
        if (atual >= passos.size) { vozes.forEach { it.soltar() }; return }
        soar(false)
        noCompasso = (noCompasso + 1) % compasso.tempos
        falta += taxa * 60.0 / andamento
    }

    /** O que começa a soar neste tempo. [troca]: só mudou o tom ou o timbre, no meio do tempo. */
    private fun soar(troca: Boolean) {
        val p = passos[atual]
        val acorde = Acordes.transpor(p.acorde, tom, false)
        val novo = Triple(p.acorde, tom, timbre)
        val mudou = novo != tocando
        val forte = noCompasso == 0 && !troca
        val meio = compasso.tempos == 4 && noCompasso == 2 && !troca
        tocando = novo
        if (timbre == Timbre.VIOLAO) {
            val som = violao(acorde)
            vozes.forEach { it.soltar() }
            if (som != null) vozes += Batida(som, if (forte || mudou) 0.62f else if (meio) 0.5f else 0.36f, taxa)
            return
        }
        val (baixo, notas) = Violao.notas(acorde) ?: return
        // O baixo marca o compasso; as outras notas ficam sustentadas e voltam a cada compasso.
        if (mudou || forte || meio) {
            vozes.filter { it.papel == BAIXO || it.papel == OUTRO }.forEach { it.soltar() }
            vozes += sustentada(if (timbre == Timbre.ORGAO) 40 + Math.floorMod(baixo - 4, 12) else 55 + Math.floorMod(baixo - 7, 12), BAIXO, if (timbre == Timbre.ORGAO) 0.2f else 0.13f)
        }
        if (mudou || forte) {
            vozes.filter { it.papel != BAIXO }.forEach { it.soltar() }
            val piso = if (timbre == Timbre.ORGAO) 57 else 64
            for (n in notas) vozes += sustentada(piso + Math.floorMod(n - piso, 12), ACORDE, 0.36f / (notas.size + 0.5f))
        } else if (!troca) vozes.filter { it.papel == ACORDE }.forEach { it.acentuar() }
    }

    private fun sustentada(midi: Int, papel: Int, volume: Float): Voz {
        val f = 440 * 2.0.pow((midi - 69) / 12.0)
        val onda = ondas.getOrPut(midi to timbre) { if (timbre == Timbre.ORGAO) ondaDeOrgao(f, taxa) else ondaDeViolino(f, taxa) }
        return Sustentada(onda, f, papel, volume, timbre, taxa)
    }
}

private const val OUTRO = 0
private const val BAIXO = 1
private const val ACORDE = 2
private const val PONTOS = 2048

private abstract class Voz(val papel: Int) {
    abstract val morta: Boolean
    abstract fun somar(saida: FloatArray)
    abstract fun soltar()
    open fun acentuar() {}
}

/** O violão já calculado por [Violao.som], abafado quando vem o acorde seguinte. */
private class Batida(private val som: ShortArray, private val volume: Float, taxa: Int) : Voz(OUTRO) {
    private var pos = 0
    private var solta = false
    private var env = 1f
    private val queda = exp(-1.0 / (taxa * 0.025)).toFloat()
    override val morta: Boolean get() = pos >= som.size || env < 0.001f
    override fun soltar() { solta = true }
    override fun somar(saida: FloatArray) {
        for (k in saida.indices) {
            if (pos >= som.size) return
            if (solta) env *= queda
            saida[k] += som[pos++] / 32768f * volume * env
        }
    }
}

/** Nota longa do violino ou do órgão: três instrumentos quase iguais, um pouco desafinados entre si. */
private class Sustentada(private val onda: FloatArray, f: Double, papel: Int, private val volume: Float, private val timbre: Timbre, private val taxa: Int) : Voz(papel) {
    private val violino = timbre == Timbre.VIOLINO
    private val passo = FloatArray(3) { (f * PONTOS / taxa * 2.0.pow((it - 1) * (if (violino) 7.0 else 2.2) / 1200)).toFloat() }
    private val fase = FloatArray(3) { it * PONTOS * 0.31f }
    private val balanco = FloatArray(3) { (4.9 + it * 0.45).toFloat() * (2 * PI).toFloat() / taxa }
    private val angulo = FloatArray(3) { it * 2.1f }
    private val subida = 1f - exp(-1.0 / (taxa * if (violino) 0.07 else 0.018)).toFloat()
    private val descida = exp(-1.0 / (taxa * if (violino) 0.09 else 0.05)).toFloat()
    private var env = 0f
    private var acento = 1f
    private var solta = false
    private var idade = 0
    override val morta: Boolean get() = solta && env < 0.0005f
    override fun soltar() { solta = true }
    /** Nova arcada: o som cede um pouco e volta. */
    override fun acentuar() { acento = if (violino) 0.55f else 0.82f }
    override fun somar(saida: FloatArray) {
        var i = 0
        while (i < saida.size) {
            // O vibrato entra aos poucos e muda devagar: basta recalcular a cada 32 amostras
            val fim = minOf(saida.size, i + 32)
            val entrada = if (violino) minOf(1f, idade / (taxa * 0.5f)) else 0f
            val p0 = passo[0] * vibrar(0, fim - i, entrada); val p1 = passo[1] * vibrar(1, fim - i, entrada); val p2 = passo[2] * vibrar(2, fim - i, entrada)
            idade += fim - i
            for (k in i until fim) {
                if (solta) env *= descida else env += (1 - env) * subida
                acento += (1 - acento) * subida * 0.6f
                saida[k] += (ler(0, p0) + ler(1, p1) + ler(2, p2)) * 0.5f * volume * env * acento
            }
            i = fim
        }
    }
    private fun vibrar(v: Int, n: Int, entrada: Float): Float {
        if (!violino) return 1f
        angulo[v] += balanco[v] * n
        if (angulo[v] > 2 * PI) angulo[v] -= (2 * PI).toFloat()
        return 1 + 0.0075f * entrada * sin(angulo[v])
    }
    private fun ler(v: Int, passo: Float): Float {
        val x = fase[v]; val i = x.toInt(); val r = x - i
        fase[v] = (x + passo).let { if (it >= PONTOS) it - PONTOS else it }
        return onda[i] + (onda[i + 1] - onda[i]) * r
    }
}

/** Um ciclo da onda com a força de cada harmônico, sem passar do que a [taxa] comporta. */
private fun onda(f: Double, taxa: Int, forca: (Int, Double) -> Double): FloatArray {
    val limite = minOf(9000.0, taxa * 0.42)
    val soma = DoubleArray(PONTOS + 1)
    var h = 1
    while (h * f < limite && h <= 60) {
        val a = forca(h, h * f)
        if (a > 0) for (i in 0..PONTOS) soma[i] += a * sin(2 * PI * h * i / PONTOS + h * h * 0.7) // fases espalhadas: som cheio sem picos
        h++
    }
    val pico = soma.maxOf { Math.abs(it) }
    return FloatArray(PONTOS + 1) { (soma[it] / pico).toFloat() }
}

/** Tubos de 8', 4', 2⅔', 2' e 1' somados, como no registro principal de um órgão de igreja. */
private fun ondaDeOrgao(f: Double, taxa: Int) = onda(f, taxa) { h, _ ->
    when (h) { 1 -> 1.0; 2 -> 0.75; 3 -> 0.34; 4 -> 0.5; 5 -> 0.08; 6 -> 0.2; 8 -> 0.24; 10 -> 0.05; 12 -> 0.08; 16 -> 0.07; else -> 0.0 }
}

/** Corda friccionada (todos os harmônicos, cada vez mais fracos) reforçada onde a caixa do violino ressoa. */
private fun ondaDeViolino(f: Double, taxa: Int) = onda(f, taxa) { h, hz ->
    fun morro(centro: Double, largura: Double, altura: Double) = altura * exp(-((hz - centro) / largura).pow(2))
    (0.35 + morro(290.0, 70.0, 0.7) + morro(480.0, 110.0, 1.0) + morro(1050.0, 260.0, 0.6) + morro(2600.0, 800.0, 1.1)) / h.toDouble().pow(0.95) / (1 + (hz / 5200).pow(4))
}

/** O eco da igreja (reverberação de Schroeder). */
private class Sala(taxa: Int) {
    private val ecos = doubleArrayOf(0.0411, 0.0437, 0.0297, 0.0371).map { FloatArray((it * taxa).toInt()) }
    private val ganhos = ecos.map { 10.0.pow(-3.0 * it.size / taxa / 1.9).toFloat() }
    private val difusores = doubleArrayOf(0.0051, 0.0017).map { FloatArray((it * taxa).toInt()) }
    private val pe = IntArray(4); private val pd = IntArray(2); private val grave = FloatArray(4)
    fun passar(x: Float): Float {
        var soma = 0f
        for (i in 0..3) {
            val b = ecos[i]; val y = b[pe[i]]
            grave[i] = y * 0.7f + grave[i] * 0.3f
            b[pe[i]] = x + grave[i] * ganhos[i]
            if (++pe[i] == b.size) pe[i] = 0
            soma += y
        }
        soma *= 0.25f
        for (i in 0..1) {
            val b = difusores[i]; val y = b[pd[i]]
            val v = soma + 0.7f * y
            b[pd[i]] = v; soma = y - 0.7f * v
            if (++pd[i] == b.size) pd[i] = 0
        }
        return soma
    }
}
