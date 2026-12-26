package java.net

private external fun encodeURIComponent(t: String): String

object URLEncoder { fun encode(t: String, codigo: String): String = encodeURIComponent(t).replace("%20", "+") }
