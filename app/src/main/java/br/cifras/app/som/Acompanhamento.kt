package br.cifras.app.som

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import br.cifras.nucleo.Banda
import br.cifras.nucleo.Compasso
import br.cifras.nucleo.Passo
import br.cifras.nucleo.Timbre
import br.cifras.nucleo.Violao
import br.cifras.nucleo.Acordes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** Toca a sequência de acordes da música, calculada no aparelho. O que muda durante a música é lido a cada pedaço de som. */
class Acompanhamento(contexto: Context, private val passos: List<Passo>, private val compasso: Compasso) {
    @Volatile var tom = 0
    @Volatile var timbre = Timbre.ORGAO
    @Volatile var andamento = compasso.andamento
    @Volatile private var pedido = -1

    private val audio = contexto.getSystemService(AudioManager::class.java)
    private val sons = ConcurrentHashMap<String, ShortArray>()
    private fun violao(acorde: String): ShortArray? = sons[acorde] ?: Violao.formas(acorde).firstOrNull()?.let { Violao.som(it, TAXA) }?.also { sons[acorde] = it }

    /** Começa do primeiro acorde desta linha em diante. */
    fun irPara(linha: Int) { pedido = linha }

    /** Volta quando a música termina, ou ao ser cancelado. [aoMudarDeLinha] vem fora da linha principal. */
    suspend fun tocar(aoMudarDeLinha: (Int) -> Unit, aoPerderOSom: () -> Unit) = withContext(Dispatchers.Default) {
        val uso = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val foco = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(uso)
            .setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) aoPerderOSom() }.build()
        val minimo = AudioTrack.getMinBufferSize(TAXA, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val faixa = try {
            AudioTrack.Builder().setAudioAttributes(uso)
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(TAXA).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(maxOf(minimo * 2, TAXA / 2)).build() // cerca de 1/4 de segundo
        } catch (e: RuntimeException) { throw IOException(e) }
        try {
            audio.requestAudioFocus(foco)
            coroutineScope {
                val banda = Banda(passos, compasso, TAXA, ::violao)
                val pedaco = ShortArray(TAXA / 20)
                var linha = -1
                var preparado: Int? = null
                while (isActive && !banda.acabou) {
                    banda.tom = tom; banda.timbre = timbre; banda.andamento = andamento
                    pedido.takeIf { it >= 0 }?.let { pedido = -1; banda.irPara(it) }
                    // Os acordes seguintes do violão ficam prontos antes da hora, para não atrasar a troca
                    if (timbre == Timbre.VIOLAO && preparado != tom) {
                        val t = tom; val daqui = banda.atual; preparado = t
                        launch { (passos.drop(daqui) + passos.take(daqui)).map { it.acorde }.distinct().forEach { if (isActive && tom == t) violao(Acordes.transpor(it, t, false)) } }
                    }
                    banda.preencher(pedaco)
                    passos.getOrNull(banda.atual)?.linha?.let { if (it != linha) { linha = it; aoMudarDeLinha(it) } }
                    if (faixa.playState != AudioTrack.PLAYSTATE_PLAYING) faixa.play()
                    if (faixa.write(pedaco, 0, pedaco.size) < 0) throw IOException("sem saída de som")
                }
            }
        } finally {
            faixa.runCatching { pause(); flush() }; faixa.release()
            audio.abandonAudioFocusRequest(foco)
        }
    }

    private companion object { const val TAXA = 44100 }
}
