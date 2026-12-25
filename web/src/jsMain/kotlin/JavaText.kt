package java.text

object Normalizer {
    enum class Form { NFC, NFD }
    fun normalize(t: String, f: Form): String = t.asDynamic().normalize(f.name).unsafeCast<String>()
}
