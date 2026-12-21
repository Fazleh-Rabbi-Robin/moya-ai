package com.robin.moya.features.voice

import com.robin.moya.domain.interfaces.ActionResult
import com.robin.moya.data.memory.JsonHistoryStore
import com.robin.moya.data.memory.JsonMemoryStore
import com.robin.moya.domain.interfaces.AppSettings
import com.robin.moya.domain.interfaces.TextSlot
import com.robin.moya.domain.interfaces.PhoneActions
import com.robin.moya.domain.interfaces.ConversationBrain
import com.robin.moya.domain.interfaces.SpeechToText
import com.robin.moya.domain.interfaces.TextToSpeechEngine
import com.robin.moya.domain.models.BrainReply
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.ProposedAction
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.TaskState
import com.robin.moya.domain.models.VoiceLanguage
import com.robin.moya.domain.models.VoiceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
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
    override fun stop() {}
    override fun isLanguageAvailable(language: VoiceLanguage) = true
    override fun shutdown() {}
}

private class FakeSettings : AppSettings {
    override var apiKey = ""
    override var model = "test-model"
    override var language = VoiceLanguage.Bangla
    override var speechRate = 1.0f
}

private class FakePhone : PhoneActions {
    val ran = mutableListOf<ProposedAction>()
    var ok = true
    var failMessage = "হয়নি"
    override fun run(action: ProposedAction): ActionResult {
        ran += action
        return ActionResult(ok, if (ok) "হয়েছে" else failMessage)
    }
}

private class FakeBrain : ConversationBrain {
    var next = BrainReply("ঠিক আছে।", emptyList(), TaskState())
    var lastHistory: List<ChatMessage> = emptyList()
    var lastText = ""
    var lastTask = TaskState()
    override suspend fun respond(history: List<ChatMessage>, userText: String, taskState: TaskState): BrainReply {
        lastHistory = history
        lastText = userText
        lastTask = taskState
        return next
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceViewModelTest {
    private val stt = FakeStt()
    private val tts = FakeTts()
    private val brain = FakeBrain()
    private val settings = FakeSettings()
    private val phone = FakePhone()
    private lateinit var vm: VoiceViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = VoiceViewModel(stt, tts, brain, settings, phone)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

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
    fun finalResultGoesThroughBrainAndIsSpoken() {
        brain.next = BrainReply("WhatsApp খুলছি।", listOf(ProposedAction.OpenApp("WhatsApp")), TaskState(task = "x"))
        vm.onMicTapped()
        stt.listener!!.onFinal("amar WhatsApp ta kholo")
        val ui = vm.ui.value
        assertEquals(VoiceState.Speaking, ui.voice)
        assertEquals(2, ui.messages.size)
        assertEquals(Sender.User, ui.messages[0].sender)
        assertEquals("WhatsApp খুলছি।", tts.spoken.single())
        assertEquals(listOf<ProposedAction>(ProposedAction.OpenApp("WhatsApp")), phone.ran)
        assertTrue(ui.pendingActions.isEmpty())
        assertEquals("x", ui.taskState.task)
    }

    @Test
    fun taskStateAndHistoryCarryIntoNextTurn() {
        brain.next = BrainReply("ok", emptyList(), TaskState(person = "Robin"))
        vm.onMicTapped()
        stt.listener!!.onFinal("Robin er chat kholo")
        tts.onDone!!.invoke()

        brain.next = BrainReply("reply", emptyList(), TaskState(person = "Robin", currentDraft = "hi"))
        vm.onMicTapped()
        stt.listener!!.onFinal("oke bolo hi")

        assertEquals("Robin", brain.lastTask.person)
        assertEquals(2, brain.lastHistory.size)
        assertEquals("oke bolo hi", brain.lastText)
        assertEquals("hi", vm.ui.value.taskState.currentDraft)
    }

    @Test
    fun cancelTaskClearsPendingActions() {
        brain.next = BrainReply("ok", listOf(ProposedAction.DraftReply("Robin", "hi")), TaskState(person = "Robin"))
        vm.onMicTapped()
        stt.listener!!.onFinal("draft")
        tts.onDone!!.invoke()
        assertEquals(1, vm.ui.value.pendingActions.size)

        brain.next = BrainReply("বাদ দিলাম।", listOf(ProposedAction.CancelTask), TaskState())
        vm.onMicTapped()
        stt.listener!!.onFinal("na eta bad dao")
        assertTrue(vm.ui.value.pendingActions.isEmpty())
        assertTrue(vm.ui.value.taskState.isEmpty)
    }

    @Test
    fun failedBrainShowsMessage() {
        brain.next = BrainReply("Internet নেই।", emptyList(), TaskState(), failed = true)
        vm.onMicTapped()
        stt.listener!!.onFinal("hello")
        assertEquals("Internet নেই।", vm.ui.value.message)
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
    fun clearRemovesEverything() {
        brain.next = BrainReply("ok", listOf(ProposedAction.CopyText("x")), TaskState(person = "A"))
        vm.onMicTapped()
        stt.listener!!.onFinal("hi")
        vm.clearConversation()
        assertTrue(vm.ui.value.messages.isEmpty())
        assertTrue(vm.ui.value.pendingActions.isEmpty())
        assertTrue(vm.ui.value.taskState.isEmpty)
    }

    @Test
    fun settingsAreSavedAndKeyIsMasked() {
        vm.setLanguage(VoiceLanguage.English)
        vm.setSpeechRate(1.25f)
        vm.saveApiKey("  abcd1234WXYZ ")
        assertEquals(VoiceLanguage.English, settings.language)
        assertEquals(1.25f, settings.speechRate)
        assertEquals("abcd1234WXYZ", settings.apiKey)
        assertEquals("••••WXYZ", vm.ui.value.apiKeyHint)
        assertTrue(vm.ui.value.hasApiKey)
    }

    @Test
    fun runActionExecutesOnlyTheTappedProposalAndRemovesIt() {
        brain.next = BrainReply(
            "ok",
            listOf(ProposedAction.CopyText("a"), ProposedAction.DraftReply("Robin", "b")),
            TaskState(),
        )
        vm.onMicTapped()
        stt.listener!!.onFinal("kholo")
        tts.onDone!!.invoke()
        assertTrue(phone.ran.isEmpty())

        vm.runAction(1)

        assertEquals(listOf<ProposedAction>(ProposedAction.DraftReply("Robin", "b")), phone.ran)
        assertEquals(listOf<ProposedAction>(ProposedAction.CopyText("a")), vm.ui.value.pendingActions)
    }

    @Test
    fun failedActionStaysPendingAndIsSpoken() {
        brain.next = BrainReply("ok", listOf(ProposedAction.CopyText("x")), TaskState())
        vm.onMicTapped()
        stt.listener!!.onFinal("kholo")
        tts.onDone!!.invoke()
        phone.ok = false

        vm.runAction(0)

        assertEquals(1, vm.ui.value.pendingActions.size)
        assertEquals("হয়নি", tts.spoken.last())
    }

    @Test
    fun nothingRunsWithoutATap() {
        brain.next = BrainReply("ok", listOf(ProposedAction.CopyText("x")), TaskState())
        vm.onMicTapped()
        stt.listener!!.onFinal("kholo")
        assertTrue(phone.ran.isEmpty())
    }

    @Test
    fun onlyTheFirstOpenActionRunsAutomatically() {
        brain.next = BrainReply(
            "ok",
            listOf(ProposedAction.OpenApp("A"), ProposedAction.OpenApp("B")),
            TaskState(),
        )
        vm.onMicTapped()
        stt.listener!!.onFinal("kholo")
        assertEquals(listOf<ProposedAction>(ProposedAction.OpenApp("A")), phone.ran)
        assertEquals(listOf<ProposedAction>(ProposedAction.OpenApp("B")), vm.ui.value.pendingActions)
    }

    @Test
    fun failedAutoOpenIsSpokenInsteadOfTheReply() {
        phone.ok = false
        brain.next = BrainReply("A খুলছি।", listOf(ProposedAction.OpenApp("A")), TaskState())
        vm.onMicTapped()
        stt.listener!!.onFinal("kholo")
        assertEquals("হয়নি", tts.spoken.single())
    }

    private class MemSlot : TextSlot {
        var v = ""
        override fun read() = v
        override fun write(value: String) { v = value }
    }

    private fun memoryVm(store: JsonMemoryStore, history: JsonHistoryStore = JsonHistoryStore(MemSlot())) =
        VoiceViewModel(stt, tts, brain, settings, phone, store, history)

    @Test
    fun rememberActionSavesAndIsNotLeftPending() {
        val store = JsonMemoryStore(MemSlot())
        val v = memoryVm(store)
        brain.next = BrainReply("মনে রাখলাম।", listOf(ProposedAction.Remember("Robin আমার client")), TaskState())
        v.onMicTapped()
        stt.listener!!.onFinal("mone rakho Robin amar client")
        assertEquals(listOf("Robin আমার client"), store.all().map { it.text })
        assertEquals(store.all(), v.ui.value.memories)
        assertTrue(v.ui.value.pendingActions.isEmpty())
        assertTrue(phone.ran.isEmpty())
    }

    @Test
    fun secretIsRefusedAloudAndNotStored() {
        val store = JsonMemoryStore(MemSlot())
        val v = memoryVm(store)
        brain.next = BrainReply("মনে রাখলাম।", listOf(ProposedAction.Remember("my pin is 1234")), TaskState())
        v.onMicTapped()
        stt.listener!!.onFinal("mone rakho")
        assertTrue(store.all().isEmpty())
        assertTrue(tts.spoken.last().contains("মনে রাখতে পারব না"))
    }

    @Test
    fun forgetActionRemovesMatchingMemory() {
        val store = JsonMemoryStore(MemSlot())
        store.add("Robin আমার client")
        val v = memoryVm(store)
        brain.next = BrainReply("ভুলে গেলাম।", listOf(ProposedAction.Forget("Robin")), TaskState())
        v.onMicTapped()
        stt.listener!!.onFinal("bhule jao")
        assertTrue(store.all().isEmpty())
        assertTrue(v.ui.value.memories.isEmpty())
    }

    @Test
    fun conversationSurvivesRestartAndClearWipesIt() {
        val slot = MemSlot()
        val v = memoryVm(JsonMemoryStore(MemSlot()), JsonHistoryStore(slot))
        brain.next = BrainReply("hello", emptyList(), TaskState())
        v.onMicTapped()
        stt.listener!!.onFinal("hi")
        val v2 = memoryVm(JsonMemoryStore(MemSlot()), JsonHistoryStore(slot))
        assertEquals(listOf("hi", "hello"), v2.ui.value.messages.map { it.text })
        v2.clearConversation()
        assertTrue(memoryVm(JsonMemoryStore(MemSlot()), JsonHistoryStore(slot)).ui.value.messages.isEmpty())
    }

    @Test
    fun manualMemoryAddEditDelete() {
        val store = JsonMemoryStore(MemSlot())
        val v = memoryVm(store)
        v.addMemory("likes short replies")
        val id = v.ui.value.memories.single().id
        v.updateMemory(id, "likes very short replies")
        assertEquals("likes very short replies", v.ui.value.memories.single().text)
        v.addMemory("password 1234")
        assertEquals(1, v.ui.value.memories.size)
        v.deleteMemory(id)
        assertTrue(v.ui.value.memories.isEmpty())
    }

    @Test
    fun wakeStartsListeningAndKeepsListeningForFollowUp() {
        brain.next = BrainReply("WhatsApp খুলছি।", listOf(ProposedAction.OpenApp("WhatsApp")), TaskState())
        vm.onWakeTriggered()
        assertEquals(VoiceState.Listening, vm.ui.value.voice)
        stt.listener!!.onFinal("whatsapp kholo")
        tts.onDone!!.invoke()
        // Moya listens again by itself, no tap and no second "Raya".
        assertEquals(VoiceState.Listening, vm.ui.value.voice)
        assertEquals(2, stt.started)
    }

    @Test
    fun silenceAfterFollowUpGoesBackToIdleQuietly() {
        brain.next = BrainReply("ok", emptyList(), TaskState())
        vm.onWakeTriggered()
        stt.listener!!.onFinal("hi")
        tts.onDone!!.invoke()
        stt.listener!!.onError("কিছু শুনতে পাইনি", "no match")
        assertEquals(VoiceState.Idle, vm.ui.value.voice)
        assertEquals(null, vm.ui.value.message)
    }

    @Test
    fun tappingTheMicIsNotHandsFree() {
        brain.next = BrainReply("ok", emptyList(), TaskState())
        vm.onMicTapped()
        stt.listener!!.onFinal("hi")
        tts.onDone!!.invoke()
        assertEquals(VoiceState.Idle, vm.ui.value.voice)
        assertEquals(1, stt.started)
    }

    @Test
    fun clarificationQuestionListensForTheAnswer() {
        brain.next = BrainReply("কোন Robin?", emptyList(), TaskState(), needsClarification = true)
        vm.onMicTapped()
        stt.listener!!.onFinal("Robin ke call koro")
        tts.onDone!!.invoke()
        assertEquals(VoiceState.Listening, vm.ui.value.voice)
    }

    @Test
    fun failedCallQuestionListensForTheAnswer() {
        phone.ok = false
        phone.failMessage = "কোনটা: Robin Ahmed না Robin Khan?"
        brain.next = BrainReply("ok", listOf(ProposedAction.CallContact("Robin")), TaskState())
        vm.onMicTapped()
        stt.listener!!.onFinal("Robin ke call koro")
        assertEquals("কোনটা: Robin Ahmed না Robin Khan?", tts.spoken.last())
        tts.onDone!!.invoke()
        assertEquals(VoiceState.Listening, vm.ui.value.voice)
    }

    @Test
    fun callAndUnlockRunWithoutATap() {
        brain.next = BrainReply("ok", listOf(ProposedAction.CallContact("Mom")), TaskState())
        vm.onMicTapped()
        stt.listener!!.onFinal("Mom ke call koro")
        assertEquals(listOf<ProposedAction>(ProposedAction.CallContact("Mom")), phone.ran)
        assertTrue(vm.ui.value.pendingActions.isEmpty())
    }
}
