package br.cifras.app.dados

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.ProxyFileDescriptorCallback
import android.os.storage.StorageManager
import android.provider.OpenableColumns
import java.io.FileNotFoundException

/** Entrega o folheto a outro aplicativo (WhatsApp, e-mail) direto da memória: nenhuma letra é gravada no aparelho. */
class Folheto : ContentProvider() {
    private class Pronto(val nome: String, val bytes: ByteArray)

    override fun onCreate() = true
    override fun getType(uri: Uri) = "application/pdf"

    override fun query(uri: Uri, campos: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor {
        val f = achar(uri)
        val nomes = (campos ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).filter { it == OpenableColumns.DISPLAY_NAME || it == OpenableColumns.SIZE }
        return MatrixCursor(nomes.toTypedArray()).apply { addRow(nomes.map { if (it == OpenableColumns.SIZE) f.bytes.size else f.nome }) }
    }

    override fun openFile(uri: Uri, modo: String): ParcelFileDescriptor {
        if (modo != "r") throw SecurityException("Só leitura")
        val bytes = achar(uri).bytes
        val fila = HandlerThread("folheto").apply { start() }
        return context!!.getSystemService(StorageManager::class.java).openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, object : ProxyFileDescriptorCallback() {
            override fun onGetSize() = bytes.size.toLong()
            override fun onRead(onde: Long, tamanho: Int, dados: ByteArray): Int {
                val n = minOf(tamanho.toLong(), bytes.size - onde).toInt().coerceAtLeast(0)
                bytes.copyInto(dados, 0, onde.toInt(), onde.toInt() + n)
                return n
            }
            override fun onRelease() { fila.quitSafely() }
        }, Handler(fila.looper))
    }

    private fun achar(uri: Uri) = atual?.takeIf { it.first == uri.pathSegments.firstOrNull() }?.second ?: throw FileNotFoundException("O folheto não está mais aberto")

    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0

    companion object {
        /** Só o último folheto, e só enquanto o aplicativo estiver na memória. */
        @Volatile private var atual: Pair<String, Pronto>? = null

        fun oferecer(contexto: Context, nome: String, bytes: ByteArray): Uri {
            val codigo = java.util.UUID.randomUUID().toString()
            atual = codigo to Pronto(nome, bytes)
            return Uri.Builder().scheme("content").authority("${contexto.packageName}.folheto").appendPath(codigo).appendPath(nome).build()
        }
    }
}
