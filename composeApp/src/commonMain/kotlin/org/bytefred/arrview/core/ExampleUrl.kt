package org.bytefred.arrview.core

/**
 * The example named in the page URL (spec 2026-12-08 "Example links"): [name] is a bundled set's
 * `name` ([ExampleSet.name]) or a family's id ([ArrangementFamily.id]); [params] are its parameters
 * as typed (maybe no number): `number` (1-based member of a set of several) or a family's `n`.
 * `?example=<name>&number=<k>`, `?example=<family id>&n=<n>`.
 */
data class ExampleUrl(val name: String, val params: Map<String, String> = emptyMap())

/** The parameter that names the example. */
const val EXAMPLE_PARAM = "example"

/** The member of a set of several, 1-based. */
const val NUMBER_PARAM = "number"

/** The families' parameter, the n of the Examples dialog. */
const val FAMILY_N_PARAM = "n"

/** The parameters of an example link; the page URL's others are not touched. */
private val OWN_PARAMS = setOf(EXAMPLE_PARAM, NUMBER_PARAM, FAMILY_N_PARAM)

/** The decoded `key=value` pairs of the query [search] (`?` optional), in order. */
private fun queryPairs(search: String): List<Pair<String, String>> =
    search.removePrefix("?").split('&').filter { it.isNotEmpty() }.map {
        decodeUrlComponent(it.substringBefore('=')) to decodeUrlComponent(it.substringAfter('=', ""))
    }

/** The example of the query [search] (`?a=b&...`, `?` optional), or null if it names none. */
fun parseExampleUrl(search: String): ExampleUrl? {
    val pairs = queryPairs(search)
    val name = pairs.firstOrNull { it.first == EXAMPLE_PARAM }?.second?.takeIf { it.isNotEmpty() } ?: return null
    val params = LinkedHashMap<String, String>()
    for ((k, v) in pairs) if (k in OWN_PARAMS && k != EXAMPLE_PARAM && k !in params) params[k] = v
    return ExampleUrl(name, params)
}

/**
 * The query [search] with the example link set to [url], or removed if [url] is null; the other
 * parameters stay as they are, in front. "" if nothing is left, else it starts with `?`.
 */
fun exampleSearch(search: String, url: ExampleUrl?): String {
    val others = search.removePrefix("?").split('&').filter {
        it.isNotEmpty() && decodeUrlComponent(it.substringBefore('=')) !in OWN_PARAMS
    }
    val own = if (url == null) emptyList() else listOf(EXAMPLE_PARAM to url.name) + url.params.toList()
    val all = others + own.map { (k, v) -> "${encodeUrlComponent(k)}=${encodeUrlComponent(v)}" }
    return if (all.isEmpty()) "" else all.joinToString("&", prefix = "?")
}

/** Characters a query value keeps as they are (RFC 3986 unreserved). */
private fun unreserved(c: Char) = c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c in "-._~"

/** [s] percent-encoded (UTF-8) for a query value. */
internal fun encodeUrlComponent(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = (b.toInt() and 0xff).toChar()
        if (unreserved(c)) append(c) else append('%').append(HEX[c.code shr 4]).append(HEX[c.code and 15])
    }
}

/** [s] percent-decoded (UTF-8), `+` as a space (as URLSearchParams); a broken escape stays as it is. */
internal fun decodeUrlComponent(s: String): String {
    val bytes = ArrayList<Byte>()
    var k = 0
    while (k < s.length) {
        val c = s[k]
        val hex = if (c == '%' && k + 2 <= s.lastIndex && HEX.contains(s[k + 1], true) && HEX.contains(s[k + 2], true)) {
            s.substring(k + 1, k + 3).toInt(16)
        } else null
        when {
            hex != null -> { bytes += hex.toByte(); k += 3 }
            c == '+' -> { bytes += ' '.code.toByte(); k++ }
            else -> { bytes.addAll(c.toString().encodeToByteArray().toList()); k++ }
        }
    }
    return bytes.toByteArray().decodeToString()
}

private const val HEX = "0123456789ABCDEF"
