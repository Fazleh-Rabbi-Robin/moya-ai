package com.robin.moya.domain.interfaces

import com.robin.moya.domain.models.AiRequest
import com.robin.moya.domain.models.AiResult
import com.robin.moya.domain.models.BrainReply
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.TaskState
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

/** Any AI model behind a plain "prompt in, text out" door. Swap providers by swapping this. */
interface AiProvider {
    suspend fun complete(request: AiRequest): AiResult
}

/** Understands what the user said in context and decides what Moya says and proposes. */
interface ConversationBrain {
    suspend fun respond(
        history: List<ChatMessage>,
        userText: String,
        taskState: TaskState,
    ): BrainReply
}

/** User settings that must survive app restarts. */
interface AppSettings {
    var apiKey: String
    var model: String
    var language: VoiceLanguage
    var speechRate: Float
}
