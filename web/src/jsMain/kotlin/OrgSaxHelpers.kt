package org.xml.sax.helpers

import org.xml.sax.Attributes

open class DefaultHandler {
    open fun startElement(u: String?, l: String?, q: String, a: Attributes) {}
    open fun endElement(u: String?, l: String?, q: String) {}
    open fun characters(c: CharArray, i: Int, n: Int) {}
}
