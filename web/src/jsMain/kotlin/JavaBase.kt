// O pouco do Java que o núcleo usa sem importar.
package br.cifras.nucleo

import java.nio.charset.Charset
import kotlin.math.pow

internal object Math {
    fun floorMod(a: Int, b: Int) = a.mod(b)
    fun abs(x: Double) = kotlin.math.abs(x)
    fun abs(x: Int) = kotlin.math.abs(x)
    fun abs(x: Float) = kotlin.math.abs(x)
    fun pow(x: Double, y: Double) = x.pow(y)
    fun floor(x: Double) = kotlin.math.floor(x)
    fun round(x: Double): Long = kotlin.math.floor(x + 0.5).toLong()
}

internal object Charsets {
    val UTF_8 = Charset.forName("utf-8")
    val UTF_16LE = Charset.forName("utf-16le")
    val ISO_8859_1 = Charset.forName("latin1")
}

internal object System {
    fun arraycopy(de: ByteArray, i: Int, para: ByteArray, j: Int, n: Int) { de.copyInto(para, j, i, i + n) }
}

internal fun String(dados: ByteArray, codigo: Charset) = codigo.ler(dados)
internal fun String(dados: ByteArray, inicio: Int, tamanho: Int, codigo: Charset) = codigo.ler(dados.copyOfRange(inicio, inicio + tamanho))
internal fun StringBuilder.append(c: CharArray, inicio: Int, n: Int): StringBuilder = append(c.concatToString(inicio, inicio + n))
