package org.xml.sax

class Attributes internal constructor(private val valores: Map<String, String>) {
    /** Como no Java, o tipo não avisa, mas vem nulo quando o atributo não existe. */
    fun getValue(nome: String): String = valores[nome].unsafeCast<String>()
}
