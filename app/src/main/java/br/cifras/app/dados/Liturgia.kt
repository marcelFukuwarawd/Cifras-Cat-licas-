package br.cifras.app.dados

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.YearMonth

/** Calendário que vem no aplicativo, um arquivo por ano. Só datas, nomes e cores: as leituras são lidas online. */
class CalendarioLiturgico(private val contexto: Context) {
    private val anos = HashMap<Int, Map<LocalDate, DiaLiturgico>>()
    val inicio: YearMonth = YearMonth.of(2026, 1)
    val fim: YearMonth = YearMonth.of(2035, 12)

    @Synchronized private fun ano(a: Int): Map<LocalDate, DiaLiturgico> = anos.getOrPut(a) {
        if (a !in inicio.year..fim.year) emptyMap()
        else contexto.assets.open("liturgia/$a.txt").bufferedReader().useLines { ls -> ls.filter { it.isNotEmpty() }.map { lerDia(a, it) }.associateBy { it.data } }
    }

    fun dia(data: LocalDate): DiaLiturgico? = ano(data.year)[data]
    fun mes(m: YearMonth): List<DiaLiturgico> = (1..m.lengthOfMonth()).mapNotNull { dia(m.atDay(it)) }
}

@Serializable
data class Leitura(val referencia: String = "", val titulo: String = "", val texto: String = "", val refrao: String = "", val tipo: String = "")

@Serializable
data class Leituras(
    val primeiraLeitura: List<Leitura> = emptyList(), val salmo: List<Leitura> = emptyList(), val segundaLeitura: List<Leitura> = emptyList(),
    val evangelho: List<Leitura> = emptyList(), val extras: List<Leitura> = emptyList(),
)

@Serializable
private data class RespostaLiturgia(val data: String = "", val leituras: Leituras = Leituras())

/** Leituras da Missa, do serviço comunitário Liturgia Diária. Lidas na hora e guardadas só em memória. */
class LeiturasOnline(private val servidor: String = "https://liturgia.up.railway.app") {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val lidas = object : LinkedHashMap<LocalDate, Leituras>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<LocalDate, Leituras>) = size > 10
    }

    /** As leituras do dia, ou null se ainda não foram publicadas. */
    suspend fun ler(d: LocalDate): Leituras? = withContext(Dispatchers.IO) {
        synchronized(lidas) { lidas[d] }?.let { return@withContext it }
        val c = URL("$servidor/v2/?dia=${d.dayOfMonth}&mes=${d.monthValue}&ano=${d.year}").openConnection() as HttpURLConnection
        c.connectTimeout = 20_000
        c.readTimeout = 30_000
        try {
            if (c.responseCode == 404) return@withContext null
            if (c.responseCode !in 200..299) throw IOException("erro ${c.responseCode}")
            val r = json.decodeFromString<RespostaLiturgia>(c.inputStream.readBytes().toString(Charsets.UTF_8))
            // Outra data seria a leitura errada: melhor não mostrar.
            if (r.data != "%02d/%02d/%d".format(java.util.Locale.ROOT, d.dayOfMonth, d.monthValue, d.year)) throw IOException("data trocada")
            r.leituras.also { synchronized(lidas) { lidas[d] = it } }
        } finally { c.disconnect() }
    }
}
