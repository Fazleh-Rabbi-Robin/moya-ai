package com.robin.moya.domain.usecases

object MemoryRules {
    const val MAX_LENGTH = 200
    const val MAX_ENTRIES = 100

    private val blockedWords = listOf(
        "password", "passcode", "otp", "pin code", "pin:", "my pin", "cvv", "card number",
        "api key", "apikey", "secret", "পাসওয়ার্ড", "পিন", "ওটিপি", "পাসকোড", "কার্ড নম্বর",
    )

    /** Cleaned text, or null if it must never be stored (secrets, long numbers, empty, too long). */
    fun clean(raw: String): String? {
        val text = raw.trim().replace(Regex("\\s+"), " ")
        if (text.isEmpty() || text.length > MAX_LENGTH) return null
        val lower = text.lowercase()
        if (blockedWords.any { lower.contains(it) }) return null
        var run = 0
        for (ch in text) {
            run = if (ch.isDigit()) run + 1 else 0
            if (run >= 8) return null
        }
        return text
    }

    fun same(a: String, b: String) = a.trim().lowercase() == b.trim().lowercase()
}
