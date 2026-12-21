package com.robin.moya.domain.usecases

data class Contact(val name: String, val number: String)

sealed interface ContactMatch {
    data class Found(val contact: Contact) : ContactMatch
    data class Ambiguous(val names: List<String>) : ContactMatch
    data object NotFound : ContactMatch
}

/** Sounds-like keys so "রবিন", "Robin" and "robin" meet in the middle. */
object Phonetic {
    private val bangla = mapOf(
        'অ' to "a", 'আ' to "a", 'ই' to "i", 'ঈ' to "i", 'উ' to "u", 'ঊ' to "u", 'ঋ' to "ri", 'এ' to "e",
        'ঐ' to "oi", 'ও' to "o", 'ঔ' to "ou", 'ক' to "k", 'খ' to "k", 'গ' to "g", 'ঘ' to "g", 'ঙ' to "n",
        'চ' to "c", 'ছ' to "c", 'জ' to "j", 'ঝ' to "j", 'ঞ' to "n", 'ট' to "t", 'ঠ' to "t", 'ড' to "d",
        'ঢ' to "d", 'ণ' to "n", 'ত' to "t", 'থ' to "t", 'দ' to "d", 'ধ' to "d", 'ন' to "n", 'প' to "p",
        'ফ' to "f", 'ব' to "b", 'ভ' to "b", 'ম' to "m", 'য' to "j", 'র' to "r", 'ল' to "l", 'শ' to "s",
        'ষ' to "s", 'স' to "s", 'হ' to "h", '\u09DC' to "r", '\u09DD' to "r", '\u09DF' to "y", '\u09BC' to "", 'ৎ' to "t", 'ং' to "n",
        'ঃ' to "h", 'ঁ' to "", '্' to "",
        'া' to "a", 'ি' to "i", 'ী' to "i", 'ু' to "u", 'ূ' to "u", 'ৃ' to "ri", 'ে' to "e", 'ৈ' to "oi",
        'ো' to "o", 'ৌ' to "ou",
    )
    private val digraphs = listOf(
        "ph" to "f", "bh" to "b", "kh" to "k", "gh" to "g", "th" to "t", "dh" to "d", "sh" to "s",
        "ch" to "c", "ck" to "k", "ee" to "i", "oo" to "u", "ou" to "o",
    )
    private val singles = mapOf('v' to 'b', 'w' to 'b', 'z' to 'j', 'q' to 'k')

    /** Spelled-the-way-it-sounds key: lowercase Latin letters only. */
    fun key(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw.lowercase()) {
            val m = bangla[ch]
            when {
                m != null -> sb.append(m)
                ch in 'a'..'z' -> sb.append(ch)
            }
        }
        var s = sb.toString()
        for ((from, to) in digraphs) s = s.replace(from, to)
        s = s.map { singles[it] ?: it }.joinToString("")
        return s.replace(Regex("(.)\\1+"), "$1")
    }

    /** Consonants only: survives vowel spelling differences (robin / rubin / রবিন). */
    fun skeleton(raw: String): String = key(raw).filterNot { it in "aeiouyh" }
}

object ContactMatcher {
    private fun tokens(s: String): List<String> =
        s.lowercase().split(Regex("[^\\p{L}\\p{M}]+")).filter { it.isNotEmpty() }

    private fun tokenScore(q: String, c: String): Int? {
        if (q == c) return 0
        if (Phonetic.key(q) == Phonetic.key(c)) return 1
        val qs = Phonetic.skeleton(q)
        val cs = Phonetic.skeleton(c)
        if (qs.length >= 2 && qs == cs) return 2
        if (qs.length >= 4 && cs.length >= 4 && WakeDistance.edit(qs, cs) <= 1) return 3
        return null
    }

    fun match(query: String, contacts: List<Contact>): ContactMatch {
        val qt = tokens(query)
        if (qt.isEmpty()) return ContactMatch.NotFound
        val scored = contacts.mapNotNull { contact ->
            val ct = tokens(contact.name)
            var total = 0.0
            for (q in qt) {
                val best = ct.mapNotNull { tokenScore(q, it) }.minOrNull() ?: return@mapNotNull null
                total += best
            }
            total += 0.1 * (ct.size - qt.size).coerceAtLeast(0)
            contact to total
        }
        if (scored.isEmpty()) return ContactMatch.NotFound
        val best = scored.minOf { it.second }
        val top = scored.filter { it.second == best }
        val names = top.map { it.first.name }.distinct()
        return if (names.size == 1) ContactMatch.Found(top.first().first) else ContactMatch.Ambiguous(names.take(3))
    }
}

internal object WakeDistance {
    fun edit(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }
}
