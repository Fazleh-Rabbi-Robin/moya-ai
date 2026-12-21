package com.robin.moya.features.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.robin.moya.domain.interfaces.AppSettings
import com.robin.moya.domain.interfaces.ConversationBrain
import com.robin.moya.domain.interfaces.NoPhoneActions
import com.robin.moya.domain.interfaces.PhoneActions
import com.robin.moya.domain.interfaces.SpeechToText
import com.robin.moya.domain.interfaces.TextToSpeechEngine
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.ProposedAction
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.TaskState
import com.robin.moya.domain.models.VoiceLanguage
import com.robin.moya.domain.models.VoiceState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val taskState: TaskState = TaskState(),
    val pendingActions: List<ProposedAction> = emptyList(),
    val hasApiKey: Boolean = false,
    val apiKeyHint: String = "",
    val model: String = "",
    val aiTesting: Boolean = false,
    val aiTestResult: String? = null,
)

class VoiceViewModel(
    private val stt: SpeechToText,
    private val tts: TextToSpeechEngine,
    private val brain: ConversationBrain,
    private val settings: AppSettings,
    private val phone: PhoneActions = NoPhoneActions,
) : ViewModel() {

    private val _ui = MutableStateFlow(
        VoiceUiState(
            language = settings.language,
            speechRate = settings.speechRate,
            model = settings.model,
            hasApiKey = settings.apiKey.isNotBlank(),
            apiKeyHint = hintFor(settings.apiKey),
        ),
    )
    val ui: StateFlow<VoiceUiState> = _ui.asStateFlow()

    /** Bumped on every new utterance or stop, so late callbacks from old speech are ignored. */
    private var speakId = 0
    private var processingJob: Job? = null

    fun onMicTapped() {
        when (_ui.value.voice) {
            VoiceState.Listening -> stt.stop()
            VoiceState.Speaking -> stopSpeaking()
            VoiceState.Processing -> cancelProcessing()
            else -> startListening()
        }
    }

    fun stopSpeaking() {
        speakId++
        tts.stop()
        _ui.update { it.copy(voice = VoiceState.Idle) }
    }

    fun setLanguage(language: VoiceLanguage) {
        settings.language = language
        _ui.update { it.copy(language = language) }
    }

    fun setSpeechRate(rate: Float) {
        settings.speechRate = rate
        _ui.update { it.copy(speechRate = rate) }
    }

    fun saveApiKey(key: String) {
        settings.apiKey = key.trim()
        _ui.update {
            it.copy(
                hasApiKey = settings.apiKey.isNotBlank(),
                apiKeyHint = hintFor(settings.apiKey),
                aiTestResult = null,
            )
        }
    }

    fun saveModel(model: String) {
        settings.model = model.trim()
        _ui.update { it.copy(model = settings.model, aiTestResult = null) }
    }

    fun testAi() {
        if (_ui.value.aiTesting) return
        _ui.update { it.copy(aiTesting = true, aiTestResult = null) }
        viewModelScope.launch {
            val reply = brain.respond(emptyList(), "ছোট করে একটা হ্যালো বলো", TaskState())
            val mark = if (reply.failed) "✗ " else "✓ "
            _ui.update { it.copy(aiTesting = false, aiTestResult = mark + reply.speech) }
        }
    }

    fun clearConversation() {
        _ui.update {
            it.copy(
                messages = emptyList(),
                partialText = "",
                message = null,
                taskState = TaskState(),
                pendingActions = emptyList(),
            )
        }
    }

    fun dismissAction(index: Int) {
        _ui.update { state ->
            state.copy(pendingActions = state.pendingActions.filterIndexed { i, _ -> i != index })
        }
    }

    /** The person tapped the run button: execute that one proposal. */
    fun runAction(index: Int) {
        val action = _ui.value.pendingActions.getOrNull(index) ?: return
        val result = phone.run(action)
        _ui.update { state ->
            state.copy(
                pendingActions = if (result.ok) {
                    state.pendingActions.filterIndexed { i, _ -> i != index }
                } else {
                    state.pendingActions
                },
                message = result.message,
            )
        }
        if (!result.ok) speak(result.message)
    }

    fun dismissAllActions() {
        _ui.update { it.copy(pendingActions = emptyList()) }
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
        val history = _ui.value.messages
        val taskBefore = _ui.value.taskState
        _ui.update {
            it.copy(
                voice = VoiceState.Processing,
                partialText = "",
                message = null,
                messages = (it.messages + ChatMessage(Sender.User, text)).takeLast(MAX_MESSAGES),
            )
        }
        processingJob = viewModelScope.launch {
            val reply = brain.respond(history, text, taskBefore)
            val cancelled = reply.actions.any { it is ProposedAction.CancelTask }
            var proposals = reply.actions.filterNot { it is ProposedAction.CancelTask }
            var speech = reply.speech
            var runNote: String? = null
            // Open actions run straight away (only the first one, so apps never fight each other).
            val auto = if (cancelled || reply.failed) null else proposals.firstOrNull { it.autoRun }
            if (auto != null) {
                val result = phone.run(auto)
                if (result.ok) {
                    proposals = proposals.filterNot { it === auto }
                } else {
                    speech = result.message
                    runNote = result.message
                }
            }
            _ui.update {
                it.copy(
                    messages = (it.messages + ChatMessage(Sender.Assistant, speech)).takeLast(MAX_MESSAGES),
                    taskState = reply.taskState,
                    pendingActions = when {
                        cancelled -> emptyList()
                        proposals.isNotEmpty() -> proposals
                        else -> it.pendingActions
                    },
                    message = if (reply.failed) reply.speech else runNote,
                    lastError = if (reply.failed) "ai: ${reply.speech}" else it.lastError,
                )
            }
            speak(speech)
        }
    }

    private fun cancelProcessing() {
        processingJob?.cancel()
        processingJob = null
        _ui.update { it.copy(voice = VoiceState.Idle, message = "বাতিল করলাম।") }
    }

    private fun speak(text: String) {
        val id = ++speakId
        _ui.update { it.copy(voice = VoiceState.Speaking) }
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

        fun hintFor(key: String): String =
            if (key.isBlank()) "" else "••••" + key.trim().takeLast(4)
    }
}
