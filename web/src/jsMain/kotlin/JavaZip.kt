package java.util.zip

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer

/** Posto pela página: descompacta um trecho "deflate" (biblioteca fflate). */
private external val globalThis: dynamic

class ZipEntry internal constructor(val name: String, internal val metodo: Int, internal val inicio: Int, internal val tamanho: Int)

/** Lê pelo índice do fim do arquivo, que tem sempre os tamanhos certos. */
class ZipInputStream(entrada: ByteArrayInputStream) {
    private val dados = entrada.dados
    private val b = ByteBuffer.wrap(dados)
    private val entradas = ArrayDeque<ZipEntry>()
    private var atual: ZipEntry? = null

    init {
        var fim = dados.size - 22
        while (fim >= 0 && b.getInt(fim) != 0x06054b50) fim--
        require(fim >= 0) { "Arquivo incompleto" }
        var p = b.getInt(fim + 16)
        repeat(curto(fim + 10)) {
            val n = curto(p + 28)
            val local = b.getInt(p + 42)
            entradas += ZipEntry(dados.decodeToString(p + 46, p + 46 + n), curto(p + 10), local + 30 + curto(local + 26) + curto(local + 28), b.getInt(p + 20))
            p += 46 + n + curto(p + 30) + curto(p + 32)
        }
    }

    private fun curto(i: Int) = b.getShort(i).toInt() and 0xFFFF
    val nextEntry: ZipEntry? get() = entradas.removeFirstOrNull().also { atual = it }
    fun readBytes(): ByteArray = atual!!.let { e ->
        val trecho = dados.copyOfRange(e.inicio, e.inicio + e.tamanho)
        if (e.metodo == 0) trecho else globalThis.descompactar(trecho).unsafeCast<ByteArray>()
    }
    fun <T> use(bloco: (ZipInputStream) -> T): T = bloco(this)
}
