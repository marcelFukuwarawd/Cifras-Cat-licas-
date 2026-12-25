package java.nio.charset

private external class TextDecoder(nome: String, opcoes: dynamic) { fun decode(dados: ByteArray): String }

class Charset private constructor(private val nome: String) {
    // "latin1" no navegador é outro nome do windows-1252; aqui cada byte vira o caractere de mesmo número.
    fun ler(dados: ByteArray): String =
        if (nome == "latin1") buildString(dados.size) { dados.forEach { append((it.toInt() and 0xFF).toChar()) } }
        else TextDecoder(nome, js("({ ignoreBOM: true })")).decode(dados)

    companion object { fun forName(nome: String) = Charset(nome) }
}
