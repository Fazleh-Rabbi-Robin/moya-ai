package com.robin.moya.data.preferences

import android.content.Context

/** Whether the person wants the floating bubble on. Plain private preferences. */
class BubblePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("moya_bubble", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()
}
