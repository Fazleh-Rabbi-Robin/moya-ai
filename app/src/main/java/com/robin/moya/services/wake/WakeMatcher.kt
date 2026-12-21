package com.robin.moya.services.wake

/** Decides whether speech-to-text output contains the wake name (Raya / Moya and similar-sounding words). */
object WakeMatcher {
    val DEFAULT_WORDS = listOf("raya", "riya", "ria", "rhea", "roya", "raia", "reya", "moya", "moia")

    private val splitter = Regex("[^a-z\\u0980-\\u09FF]+")

    fun parseWords(csv: String): List<String> =
        csv.split(',', '،', '\n').map { normalize(it) }.filter { it.length >= 3 }.distinct()

    fun normalize(s: String): String = s.lowercase().filter { it in 'a'..'z' || it.code in 0x0980..0x09FF }

    fun matches(transcript: String, words: List<String>): Boolean {
        val set = words.map { normalize(it) }.filter { it.length >= 3 }.toSet()
        if (set.isEmpty()) return false
        val tokens = transcript.lowercase().split(splitter).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return false
        fun hit(t: String): Boolean =
            t in set || (t.length >= 4 && set.any { it.length >= 4 && editDistance(t, it) <= 1 })
        return tokens.any(::hit) || tokens.zipWithNext().any { (a, b) -> hit(a + b) }
    }

    internal fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(
                    prev[j] + 1,
                    cur[j - 1] + 1,
                    prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1,
                )
            }
            prev = cur
        }
        return prev[b.length]
    }
}
