package java.nio

class ByteOrder private constructor() { companion object { val LITTLE_ENDIAN = ByteOrder() } }

/** Leitura de números em ordem little-endian, a única que o núcleo usa. */
class ByteBuffer private constructor(private val dados: ByteArray) {
    fun order(@Suppress("UNUSED_PARAMETER") o: ByteOrder) = this
    fun array() = dados
    fun capacity() = dados.size
    fun get(i: Int): Byte { if (i !in dados.indices) throw IndexOutOfBoundsException("$i"); return dados[i] }
    private fun b(i: Int) = get(i).toInt() and 0xFF
    fun getShort(i: Int) = (b(i) or (b(i + 1) shl 8)).toShort()
    fun getInt(i: Int) = b(i) or (b(i + 1) shl 8) or (b(i + 2) shl 16) or (b(i + 3) shl 24)
    companion object { fun wrap(dados: ByteArray) = ByteBuffer(dados) }
}
