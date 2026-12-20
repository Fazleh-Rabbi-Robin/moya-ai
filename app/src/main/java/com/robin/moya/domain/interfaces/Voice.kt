package com.robin.moya.domain.interfaces

import com.robin.moya.domain.models.VoiceLanguage

/** Speech to text. All callbacks arrive on the main thread. */
interface SpeechToText {
    interface Listener {
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onError(message: String, debug: String)
    }

    fun isAvailable(): Boolean
    fun start(language: VoiceLanguage, listener: Listener)

    /** Stop listening and deliver whatever was heard so far. */
    fun stop()
    fun cancel()
    fun destroy()
}

/** Text to speech. Callbacks arrive on the main thread. */
interface TextToSpeechEngine {
    fun speak(
        text: String,
        language: VoiceLanguage,
        speed: Float,
        onDone: () -> Unit,
        onError: (String) -> Unit,
    )

    fun stop()
    fun isLanguageAvailable(language: VoiceLanguage): Boolean
    fun shutdown()
}

/** Turns what the user said into Moya's reply. Replaced by a real AI provider in Phase 3. */
interface ConversationResponder {
    fun reply(userText: String): String
}
