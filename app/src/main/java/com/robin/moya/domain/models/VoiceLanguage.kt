package com.robin.moya.domain.models

import java.util.Locale

/** Languages Moya can listen in and speak in. Banglish is spoken Bangla, so it uses the Bangla recognizer. */
enum class VoiceLanguage(val tag: String, val label: String, val locale: Locale) {
    Bangla("bn-BD", "বাংলা", Locale("bn", "BD")),
    English("en-US", "English", Locale.US);

    companion object {
        fun containsBangla(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }

        fun detect(text: String): VoiceLanguage = if (containsBangla(text)) Bangla else English
    }
}
