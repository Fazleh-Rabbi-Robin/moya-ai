package com.robin.moya.features.voice

import com.robin.moya.domain.interfaces.SpeechToText
import com.robin.moya.domain.interfaces.TextToSpeechEngine
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.VoiceLanguage
import com.robin.moya.domain.models.VoiceState
import com.robin.moya.services.ai.MockResponder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeStt : SpeechToText {
    var listener: SpeechToText.Listener? = null
    var started = 0
    var stopped = 0
    override fun isAvailable() = true
    override fun start(language: VoiceLanguage, listener: SpeechToText.Listener) {
        started++
        this.listener = listener
    }
    override fun stop() { stopped++ }
    override fun cancel() {}
    override fun destroy() {}
}

private class FakeTts : TextToSpeechEngine {
    val spoken = mutableListOf<String>()
    var onDone: (() -> Unit)? = null
    var stopCalls = 0
    override fun speak(
        text: String,
        language: VoiceLanguage,
        speed: Float,
        onDone: () -> Unit,
        onError: (String) -> Unit,
    ) {
        spoken += text
        this.onDone = onDone
    }
    override fun stop() { stopCalls++ }
    override fun isLanguageAvailable(language: VoiceLanguage) = true
    override fun shutdown() {}
}

class VoiceViewModelTest {
    private val stt = FakeStt()
    private val tts = FakeTts()
    private val vm = VoiceViewModel(stt, tts, MockResponder())

    @Test
    fun tapStartsListening() {
        vm.onMicTapped()
        assertEquals(VoiceState.Listening, vm.ui.value.voice)
        assertEquals(1, stt.started)
    }

    @Test
    fun partialTextIsShownWhileListening() {
        vm.onMicTapped()
        stt.listener!!.onPartial("amar what")
        assertEquals("amar what", vm.ui.value.partialText)
    }

    @Test
    fun finalResultAddsMessagesAndSpeaksReply() {
        vm.onMicTapped()
        stt.listener!!.onFinal("hello moya")
        val ui = vm.ui.value
        assertEquals(VoiceState.Speaking, ui.voice)
        assertEquals(2, ui.messages.size)
        assertEquals(Sender.User, ui.messages[0].sender)
        assertEquals("You said: hello moya", tts.spoken.single())
    }

    @Test
    fun banglaInputGetsBanglaReply() {
        assertEquals("তুমি বলেছ: আমার WhatsApp", MockResponder().reply("আমার WhatsApp"))
    }

    @Test
    fun speakingDoneReturnsToIdle() {
        vm.onMicTapped()
        stt.listener!!.onFinal("hi")
        tts.onDone!!.invoke()
        assertEquals(VoiceState.Idle, vm.ui.value.voice)
    }

    @Test
    fun recognitionErrorShowsMessage() {
        vm.onMicTapped()
        stt.listener!!.onError("কিছু শুনতে পাইনি", "error 7")
        val ui = vm.ui.value
        assertEquals(VoiceState.Error, ui.voice)
        assertEquals("কিছু শুনতে পাইনি", ui.message)
        assertEquals("error 7", ui.lastError)
    }

    @Test
    fun stopSpeakingGoesIdleAndIgnoresLateDone() {
        vm.onMicTapped()
        stt.listener!!.onFinal("hi")
        val oldDone = tts.onDone!!
        vm.stopSpeaking()
        assertEquals(VoiceState.Idle, vm.ui.value.voice)
        vm.onMicTapped()
        oldDone.invoke()
        assertEquals(VoiceState.Listening, vm.ui.value.voice)
    }

    @Test
    fun tapWhileListeningStopsRecognizer() {
        vm.onMicTapped()
        vm.onMicTapped()
        assertEquals(1, stt.stopped)
    }

    @Test
    fun blankResultIsAnError() {
        vm.onMicTapped()
        stt.listener!!.onFinal("  ")
        assertEquals(VoiceState.Error, vm.ui.value.voice)
        assertTrue(vm.ui.value.messages.isEmpty())
    }

    @Test
    fun clearRemovesMessages() {
        vm.onMicTapped()
        stt.listener!!.onFinal("hi")
        vm.clearConversation()
        assertTrue(vm.ui.value.messages.isEmpty())
    }
}
