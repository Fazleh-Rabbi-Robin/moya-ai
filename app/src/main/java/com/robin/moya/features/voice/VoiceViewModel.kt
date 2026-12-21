package com.robin.moya.features.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.robin.moya.domain.interfaces.AppSettings
import com.robin.moya.domain.interfaces.ConversationBrain
import com.robin.moya.domain.interfaces.HistoryStore
import com.robin.moya.domain.interfaces.MemoryResult
import com.robin.moya.domain.interfaces.MemoryStore
import com.robin.moya.domain.interfaces.NoHistory
import com.robin.moya.domain.interfaces.NoMemory
import com.robin.moya.domain.interfaces.NoPhoneActions
import com.robin.moya.domain.interfaces.PhoneActions
import com.robin.moya.domain.interfaces.SpeechToText
import com.robin.moya.domain.interfaces.TextToSpeechEngine
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.MemoryEntry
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
    val memories: List<MemoryEntry> = emptyList(),
    val memoryNote: String? = null,
)

class VoiceViewModel(
    private val stt: SpeechToText,
    private val tts: TextToSpeechEngine,
    private val brain: ConversationBrain,
    private val settings: AppSettings,
    private val phone: PhoneActions = NoPhoneActions,
    private val memory: MemoryStore = NoMemory,
    private val historyStore: HistoryStore = NoHistory,
) : ViewModel() {

    private val _ui = MutableStateFlow(
        VoiceUiState(
            language = settings.language,
            speechRate = settings.speechRate,
            model = settings.model,
            hasApiKey = settings.apiKey.isNotBlank(),
            apiKeyHint = hintFor(settings.apiKey),
            messages = historyStore.load().takeLast(MAX_MESSAGES),
            memories = memory.all(),
        ),
    )
    val ui: StateFlow<VoiceUiState> = _ui.asStateFlow()

    /** Bumped on every new utterance or stop, so late callbacks from old speech are ignored. */
    private var speakId = 0
    private var processingJob: Job? = null

    /** True while Moya keeps listening for follow-ups on its own (after "Raya" or after asking a question). */
    private var handsFree = false
    private var followUpTurns = 0
    private var inFollowUpWindow = false

    /** The wake word was heard: start listening without a tap and keep the conversation going. */
    fun onWakeTriggered() {
        val v = _ui.value.voice
        if (v == VoiceState.Idle || v == VoiceState.Error) {
            handsFree = true
            followUpTurns = 0
            startListening()
        }
    }

    fun onMicTapped() {
        handsFree = false
        when (_ui.value.voice) {
            VoiceState.Listening -> stt.stop()
            VoiceState.Speaking -> stopSpeaking()
            VoiceState.Processing -> cancelProcessing()
            else -> startListening()
        }
    }

    fun stopSpeaking() {
        handsFree = false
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
        historyStore.save(emptyList())
    }

    fun addMemory(text: String) {
        val note = when (memory.add(text)) {
            is MemoryResult.Saved -> "Save হয়েছে ✓"
            MemoryResult.Duplicate -> "এটা আগে থেকেই আছে।"
            MemoryResult.Full -> "Memory ভরে গেছে।"
            MemoryResult.Rejected -> "এটা save করা যাবে না (খালি, বেশি বড়, বা password/PIN/বড় নম্বর আছে)।"
        }
        _ui.update { it.copy(memories = memory.all(), memoryNote = note) }
    }

    fun updateMemory(id: Long, text: String) {
        val note = when (memory.update(id, text)) {
            is MemoryResult.Saved -> "Update হয়েছে ✓"
            MemoryResult.Duplicate -> "এই কথা আগে থেকেই আছে।"
            else -> "এটা save করা যাবে না।"
        }
        _ui.update { it.copy(memories = memory.all(), memoryNote = note) }
    }

    fun deleteMemory(id: Long) {
        memory.delete(id)
        _ui.update { it.copy(memories = memory.all(), memoryNote = "মুছে গেছে।") }
    }

    fun clearMemories() {
        memory.clear()
        _ui.update { it.copy(memories = emptyList(), memoryNote = "সব memory মুছে গেছে।") }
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

    private fun startListening(followUp: Boolean = false) {
        inFollowUpWindow = followUp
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
                    if (inFollowUpWindow && text.isBlank()) {
                        endHandsFree()
                        return
                    }
                    inFollowUpWindow = false
                    handleUserText(text)
                }

                override fun onError(message: String, debug: String) {
                    if (inFollowUpWindow) {
                        // Nobody spoke after Moya's answer: quietly go back to sleep.
                        endHandsFree()
                        return
                    }
                    handsFree = false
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

    private fun endHandsFree() {
        handsFree = false
        inFollowUpWindow = false
        _ui.update { it.copy(voice = VoiceState.Idle, partialText = "", message = null) }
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
        historyStore.save(_ui.value.messages)
        processingJob = viewModelScope.launch {
            val reply = brain.respond(history, text, taskBefore)
            val cancelled = reply.actions.any { it is ProposedAction.CancelTask }
            var proposals = reply.actions.filterNot { it is ProposedAction.CancelTask }
            var speech = reply.speech
            var runNote: String? = null
            var askedBack = reply.needsClarification
            // Memory actions run first: the person asked for them out loud and can undo them in Settings.
            val memoryActions = proposals.filter { it is ProposedAction.Remember || it is ProposedAction.Forget }
            if (!cancelled && !reply.failed) {
                for (m in memoryActions) {
                    when (m) {
                        is ProposedAction.Remember -> when (memory.add(m.text)) {
                            is MemoryResult.Saved -> runNote = "মনে রাখলাম ✓"
                            MemoryResult.Duplicate -> runNote = "এটা আগে থেকেই মনে আছে।"
                            MemoryResult.Full -> {
                                speech = "Memory ভরে গেছে। Settings থেকে কিছু মুছে দাও।"
                                runNote = speech
                            }
                            MemoryResult.Rejected -> {
                                speech = "এটা আমি মনে রাখতে পারব না। Password, PIN বা গোপন তথ্য রাখি না।"
                                runNote = speech
                            }
                        }
                        is ProposedAction.Forget -> {
                            val n = memory.forgetMatching(m.query)
                            runNote = if (n > 0) "ভুলে গেলাম ✓" else "এমন কিছু মনে ছিল না।"
                        }
                        else -> Unit
                    }
                }
            }
            proposals = proposals.filterNot { it is ProposedAction.Remember || it is ProposedAction.Forget }
            // Open actions run straight away (only the first one, so apps never fight each other).
            val auto = if (cancelled || reply.failed) null else proposals.firstOrNull { it.autoRun }
            if (auto != null) {
                val result = phone.run(auto)
                if (result.ok) {
                    proposals = proposals.filterNot { it === auto }
                } else {
                    speech = result.message
                    runNote = result.message
                    if (result.message.trimEnd().endsWith("?")) askedBack = true
                }
            }
            if (askedBack && !reply.failed) {
                handsFree = true
                followUpTurns = followUpTurns.coerceAtMost(MAX_FOLLOW_UPS - 1)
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
                    memories = memory.all(),
                )
            }
            historyStore.save(_ui.value.messages)
            val keepListening = handsFree && !reply.failed && followUpTurns < MAX_FOLLOW_UPS
            if (keepListening) followUpTurns++ else handsFree = false
            speak(speech, thenListen = keepListening)
        }
    }

    private fun cancelProcessing() {
        processingJob?.cancel()
        processingJob = null
        _ui.update { it.copy(voice = VoiceState.Idle, message = "বাতিল করলাম।") }
    }

    private fun speak(text: String, thenListen: Boolean = false) {
        val id = ++speakId
        _ui.update { it.copy(voice = VoiceState.Speaking) }
        tts.speak(
            text = text,
            language = VoiceLanguage.detect(text),
            speed = _ui.value.speechRate,
            onDone = {
                if (id == speakId) {
                    if (thenListen) startListening(followUp = true) else _ui.update { it.copy(voice = VoiceState.Idle) }
                }
            },
            onError = { msg ->
                if (id == speakId) {
                    handsFree = false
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
        const val MAX_FOLLOW_UPS = 6

        fun hintFor(key: String): String =
            if (key.isBlank()) "" else "••••" + key.trim().takeLast(4)
    }
}
