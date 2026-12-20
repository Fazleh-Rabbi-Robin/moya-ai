package com.robin.moya.data.preferences

import android.content.Context
import com.robin.moya.domain.interfaces.AppSettings
import com.robin.moya.domain.models.DEFAULT_GEMINI_MODEL
import com.robin.moya.domain.models.VoiceLanguage

/**
 * Settings in the app's private storage (not readable by other apps, excluded from backups).
 * Moves to DataStore/Room in Phase 6.
 */
class SharedPrefsSettings(context: Context) : AppSettings {

    private val prefs = context.applicationContext
        .getSharedPreferences("moya_settings", Context.MODE_PRIVATE)

    override var apiKey: String
        get() = prefs.getString(KEY_API, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_API, value.trim()).apply()

    override var model: String
        get() = prefs.getString(KEY_MODEL, DEFAULT_GEMINI_MODEL).orEmpty().ifBlank { DEFAULT_GEMINI_MODEL }
        set(value) = prefs.edit().putString(KEY_MODEL, value.trim()).apply()

    override var language: VoiceLanguage
        get() = VoiceLanguage.entries.firstOrNull { it.name == prefs.getString(KEY_LANG, "") }
            ?: VoiceLanguage.Bangla
        set(value) = prefs.edit().putString(KEY_LANG, value.name).apply()

    override var speechRate: Float
        get() = prefs.getFloat(KEY_RATE, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_RATE, value).apply()

    private companion object {
        const val KEY_API = "gemini_api_key"
        const val KEY_MODEL = "gemini_model"
        const val KEY_LANG = "language"
        const val KEY_RATE = "speech_rate"
    }
}
