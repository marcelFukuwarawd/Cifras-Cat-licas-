package br.cifras.app.voz

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reconhecimento de voz contínuo e no próprio aparelho (Vosk). O vocabulário é limitado às
 * palavras da música aberta, o que ajuda muito com voz cantada e violão junto.
 */
class Ouvinte private constructor(private val servico: SpeechService, private val reconhecedor: Recognizer) {
    fun parar() {
        servico.stop()
        servico.shutdown()
        reconhecedor.close()
    }

    companion object {
        private const val TAXA = 16_000f
        private val trava = Mutex()
        private var modelo: Model? = null

        private suspend fun modelo(contexto: Context): Model = trava.withLock {
            modelo ?: suspendCancellableCoroutine { c ->
                StorageService.unpack(contexto, "modelo-pt", "modelo", { c.resume(it) }, { c.resumeWithException(it) })
            }.also { modelo = it }
        }

        /** [aoOuvir] recebe a hipótese do trecho atual e se ela é definitiva. Chame com permissão de microfone. */
        suspend fun iniciar(contexto: Context, frases: List<String>, aoOuvir: (String, Boolean) -> Unit, aoFalhar: (Exception) -> Unit): Ouvinte {
            val m = modelo(contexto.applicationContext)
            val vocabulario = JSONArray(frases + "[unk]").toString()
            val rec = withContext(Dispatchers.Default) { Recognizer(m, TAXA, vocabulario) }
            val servico = try { SpeechService(rec, TAXA) } catch (e: IOException) { rec.close(); throw e }
            servico.startListening(object : RecognitionListener {
                private fun campo(j: String?, nome: String) = j?.let { runCatching { JSONObject(it).optString(nome) }.getOrNull() }.orEmpty()
                override fun onPartialResult(h: String?) = aoOuvir(campo(h, "partial"), false)
                override fun onResult(h: String?) = aoOuvir(campo(h, "text"), true)
                override fun onFinalResult(h: String?) {}
                override fun onError(e: Exception) = aoFalhar(e)
                override fun onTimeout() {}
            })
            return Ouvinte(servico, rec)
        }
    }
}
