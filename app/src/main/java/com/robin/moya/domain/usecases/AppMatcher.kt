package com.robin.moya.domain.usecases

data class AppEntry(val label: String, val packageName: String)

/** Finds the installed app the person meant from a spoken or typed name (English or Bangla). */
object AppMatcher {
    private val aliases: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "হোয়াটসঅ্যাপ" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "হোয়াটসঅ্যাপ" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "হোয়াটসআপ" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "facebook" to listOf("com.facebook.katana", "com.facebook.lite"),
        "ফেসবুক" to listOf("com.facebook.katana", "com.facebook.lite"),
        "messenger" to listOf("com.facebook.orca", "com.facebook.mlite"),
        "মেসেঞ্জার" to listOf("com.facebook.orca", "com.facebook.mlite"),
        "youtube" to listOf("com.google.android.youtube"),
        "ইউটিউব" to listOf("com.google.android.youtube"),
        "chrome" to listOf("com.android.chrome"),
        "ক্রোম" to listOf("com.android.chrome"),
        "gmail" to listOf("com.google.android.gm"),
        "জিমেইল" to listOf("com.google.android.gm"),
        "telegram" to listOf("org.telegram.messenger"),
        "টেলিগ্রাম" to listOf("org.telegram.messenger"),
        "instagram" to listOf("com.instagram.android"),
        "ইনস্টাগ্রাম" to listOf("com.instagram.android"),
        "maps" to listOf("com.google.android.apps.maps"),
        "ম্যাপ" to listOf("com.google.android.apps.maps"),
        "playstore" to listOf("com.android.vending"),
        "প্লেস্টোর" to listOf("com.android.vending"),
    )

    fun normalize(s: String): String =
        s.lowercase().filter { it.isLetterOrDigit() || it.code in 0x0980..0x09FF }

    fun match(query: String, installed: List<AppEntry>): AppEntry? {
        val q = normalize(query)
        if (q.isEmpty()) return null
        installed.firstOrNull { normalize(it.label) == q }?.let { return it }
        aliases[q]?.let { pkgs ->
            for (p in pkgs) installed.firstOrNull { it.packageName == p }?.let { return it }
        }
        if (q.length >= 3) {
            installed
                .filter {
                    val l = normalize(it.label)
                    l.length >= 3 && (l.contains(q) || q.contains(l))
                }
                .minByOrNull { normalize(it.label).length }
                ?.let { return it }
        }
        return null
    }
}
