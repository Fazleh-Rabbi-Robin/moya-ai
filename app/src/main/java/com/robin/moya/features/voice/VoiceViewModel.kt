package com.robin.moya.features.voice

import androidx.lifecycle.ViewModel
import com.robin.moya.domain.interfaces.ConversationResponder
import com.robin.moya.domain.interfaces.SpeechToText
import com.robin.moya.domain.interfaces.TextToSpeechEngine
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.VoiceLanguage
import com.robin.moya.domain.models.VoiceState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EngineStatus(
    val recognition: Boolean,
    val banglaVoice: Boolean,
    val englishVoice: Boolean,
)

data class VoiceUiState(
    val voice: VoiceState = VoiceState.Idle,
    val partialText: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val language: VoiceLanguage = VoiceLanguage.Bangla,
    val speechRate: Float = 1.0f,
    val message: String? = null,
    val lastError: String = "",
    val engineStatus: EngineStatus? = null,
)

class VoiceViewModel(
    private val stt: SpeechToText,
    private val tts: TextToSpeechEngine,
    private val responder: ConversationResponder,
) : ViewModel() {

    private val _ui = MutableStateFlow(VoiceUiState())
    val ui: StateFlow<VoiceUiState> = _ui.asStateFlow()

    /** Bumped on every new utterance or stop, so late callbacks from old speech are ignored. */
    private var speakId = 0

    fun onMicTapped() {
        when (_ui.value.voice) {
            VoiceState.Listening -> stt.stop()
            VoiceState.Speaking -> stopSpeaking()
            VoiceState.Processing -> Unit
            else -> startListening()
        }
    }

    fun stopSpeaking() {
        speakId++
        tts.stop()
        _ui.update { it.copy(voice = VoiceState.Idle) }
    }

    fun setLanguage(language: VoiceLanguage) {
        _ui.update { it.copy(language = language) }
    }

    fun setSpeechRate(rate: Float) {
        _ui.update { it.copy(speechRate = rate) }
    }

    fun clearConversation() {
        _ui.update { it.copy(messages = emptyList(), partialText = "", message = null) }
    }

    fun testVoice() {
        val sample = when (_ui.value.language) {
            VoiceLanguage.Bangla -> "আমি মোয়া। আমি তোমার কথা শুনতে পাচ্ছি।"
            VoiceLanguage.English -> "Hi, I am Moya. I can hear you."
        }
        speak(sample)
    }

    fun refreshStatus() {
        _ui.update {
            it.copy(
                engineStatus = EngineStatus(
                    recognition = stt.isAvailable(),
                    banglaVoice = tts.isLanguageAvailable(VoiceLanguage.Bangla),
                    englishVoice = tts.isLanguageAvailable(VoiceLanguage.English),
                ),
            )
        }
    }

    private fun startListening() {
        speakId++
        tts.stop()
        _ui.update { it.copy(voice = VoiceState.Listening, partialText = "", message = null) }
        stt.start(
            _ui.value.language,
            object : SpeechToText.Listener {
                override fun onPartial(text: String) {
                    _ui.update { it.copy(partialText = text) }
                }

                override fun onFinal(text: String) {
                    handleUserText(text)
                }

                override fun onError(message: String, debug: String) {
                    _ui.update {
                        it.copy(
                            voice = VoiceState.Error,
                            partialText = "",
                            message = message,
                            lastError = debug,
                        )
                    }
                }
            },
        )
    }

    private fun handleUserText(text: String) {
        if (text.isBlank()) {
            _ui.update {
                it.copy(
                    voice = VoiceState.Error,
                    partialText = "",
                    message = "কিছু শুনতে পাইনি। আবার বলো।",
                    lastError = "empty result",
                )
            }
            return
        }
        _ui.update {
            it.copy(
                voice = VoiceState.Processing,
                partialText = "",
                messages = (it.messages + ChatMessage(Sender.User, text)).takeLast(MAX_MESSAGES),
            )
        }
        val reply = responder.reply(text)
        _ui.update {
            it.copy(messages = (it.messages + ChatMessage(Sender.Assistant, reply)).takeLast(MAX_MESSAGES))
        }
        speak(reply)
    }

    private fun speak(text: String) {
        val id = ++speakId
        _ui.update { it.copy(voice = VoiceState.Speaking, message = null) }
        tts.speak(
            text = text,
            language = VoiceLanguage.detect(text),
            speed = _ui.value.speechRate,
            onDone = {
                if (id == speakId) _ui.update { it.copy(voice = VoiceState.Idle) }
            },
            onError = { msg ->
                if (id == speakId) {
                    _ui.update { it.copy(voice = VoiceState.Idle, message = msg, lastError = "tts: $msg") }
                }
            },
        )
    }

    override fun onCleared() {
        stt.destroy()
        tts.shutdown()
    }

    private companion object {
        const val MAX_MESSAGES = 50
    }
}
