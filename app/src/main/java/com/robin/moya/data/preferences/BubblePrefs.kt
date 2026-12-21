package com.robin.moya.data.preferences

import android.content.Context
import com.robin.moya.services.wake.WakeMatcher

/** Whether the person wants the floating bubble on. Plain private preferences. */
class BubblePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("moya_bubble", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    var wakeEnabled: Boolean
        get() = prefs.getBoolean("wake", false)
        set(value) = prefs.edit().putBoolean("wake", value).apply()

    /** Comma-separated names Moya wakes to. */
    var wakeWords: String
        get() = prefs.getString("wake_words", null) ?: WakeMatcher.DEFAULT_WORDS.joinToString(", ")
        set(value) = prefs.edit().putString("wake_words", value).apply()
}
