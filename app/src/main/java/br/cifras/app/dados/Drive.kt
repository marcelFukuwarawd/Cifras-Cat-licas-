package br.cifras.app.dados

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Serializable
data class ArquivoRemoto(val id: String, val nome: String, val tipo: String, val tamanho: Long = 0, val enviado: Long, val modificado: Long)

@Serializable
private data class Resposta(val arquivos: List<ArquivoRemoto>? = null, val dados: String? = null, val erro: String? = null)

/** Mensagem pronta para mostrar ao usuário. */
class ErroDrive(mensagem: String) : IOException(mensagem)

/** Conversa com o script que o dono da pasta instalou na própria conta (assets/google-drive.gs). */
class Drive(private val link: String) {
    suspend fun listar(): List<ArquivoRemoto> =
        pedir("acao=lista").arquivos ?: throw ErroDrive("O Google Drive respondeu sem a lista de músicas.")

    suspend fun baixar(id: String): ByteArray =
        Base64.decode(pedir("acao=arquivo&id=" + URLEncoder.encode(id, "UTF-8")).dados ?: throw ErroDrive("Arquivo vazio."), Base64.DEFAULT)

    private suspend fun pedir(consulta: String): Resposta = withContext(Dispatchers.IO) {
        val c = URL("$link?$consulta").openConnection() as HttpURLConnection
        c.connectTimeout = 20_000
        c.readTimeout = 120_000
        val corpo = try {
            if (c.responseCode !in 200..299) throw ErroDrive("O Google Drive respondeu com erro ${c.responseCode}. Confira o link da conexão.")
            c.inputStream.bufferedReader().readText()
        } finally { c.disconnect() }
        val r = try { json.decodeFromString<Resposta>(corpo) } catch (e: SerializationException) {
            // Página de login ou de erro do Google em vez de JSON
            throw ErroDrive("O link não deu acesso. Na implantação, escolha “Quem pode acessar: Qualquer pessoa”.")
        }
        r.erro?.let { throw ErroDrive(it) }
        r
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val LINK = Regex("https://script\\.google\\.com/(?:a/)?(?:macros/)?[^\\s?]*/exec")

        /** Extrai o link válido do texto colado, ou null. */
        fun linkValido(texto: String): String? = LINK.find(texto.trim())?.value
    }
}
