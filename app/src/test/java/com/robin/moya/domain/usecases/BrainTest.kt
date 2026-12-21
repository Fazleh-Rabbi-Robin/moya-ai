package com.robin.moya.domain.usecases

import com.robin.moya.domain.interfaces.AiProvider
import com.robin.moya.domain.models.AiFailure
import com.robin.moya.domain.models.AiRequest
import com.robin.moya.domain.models.AiResult
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.ProposedAction
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.SettingsPage
import com.robin.moya.domain.models.TaskState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrainParserTest {

    private val previous = TaskState(person = "Robin")

    @Test
    fun parsesSpeechActionsAndTaskState() {
        val raw = """
            {"speech":"এই reply-টা তৈরি করেছি।",
             "actions":[{"type":"draft_reply","to":"Robin","text":"আমি কালকে পাঠাবো।"}],
             "task_state":{"task":"Robin-কে reply","person":"Robin","current_draft":"আমি কালকে পাঠাবো।","previous_draft":null},
             "needs_clarification":false}
        """.trimIndent()
        val reply = BrainParser.parse(raw, TaskState())
        assertEquals("এই reply-টা তৈরি করেছি।", reply.speech)
        assertEquals(listOf<ProposedAction>(ProposedAction.DraftReply("Robin", "আমি কালকে পাঠাবো।")), reply.actions)
        assertEquals("Robin", reply.taskState.person)
        assertEquals("আমি কালকে পাঠাবো।", reply.taskState.currentDraft)
        assertEquals(null, reply.taskState.previousDraft)
    }

    @Test
    fun acceptsJsonInsideCodeFences() {
        val raw = "```json\n{\"speech\":\"ok\",\"actions\":[]}\n```"
        assertEquals("ok", BrainParser.parse(raw, previous).speech)
    }

    @Test
    fun missingTaskStateKeepsPrevious() {
        val reply = BrainParser.parse("{\"speech\":\"ok\"}", previous)
        assertEquals(previous, reply.taskState)
    }

    @Test
    fun plainTextBecomesSpeech() {
        val reply = BrainParser.parse("শুধু একটা উত্তর", previous)
        assertEquals("শুধু একটা উত্তর", reply.speech)
        assertTrue(reply.actions.isEmpty())
        assertEquals(previous, reply.taskState)
    }

    @Test
    fun brokenJsonFallsBackSafely() {
        val reply = BrainParser.parse("{\"speech\": ", previous)
        assertTrue(reply.speech.isNotBlank())
        assertEquals(previous, reply.taskState)
    }

    @Test
    fun dropsActionsOutsideTheAllowList() {
        val raw = """
            {"speech":"x","actions":[
              {"type":"run_shell","cmd":"rm -rf /"},
              {"type":"send_message","to":"Robin","text":"hi"},
              {"type":"open_website","url":"http://insecure.example.com"},
              {"type":"open_website","url":"javascript:alert(1)"},
              {"type":"open_website","url":"https://example.com/page"},
              {"type":"open_settings","page":"developer_options"},
              {"type":"open_settings","page":"Wifi"},
              {"type":"open_app","app":"WhatsApp"}
            ]}
        """.trimIndent()
        val actions = BrainParser.parse(raw, TaskState()).actions
        assertEquals(
            listOf<ProposedAction>(
                ProposedAction.OpenWebsite("https://example.com/page"),
                ProposedAction.OpenSettingsPage(SettingsPage.Wifi),
                ProposedAction.OpenApp("WhatsApp"),
            ),
            actions,
        )
    }

    @Test
    fun draftWithoutRecipientOrTextIsDropped() {
        val raw = """{"speech":"x","actions":[{"type":"draft_reply","to":null,"text":"hi"},{"type":"draft_reply","to":"A","text":""}]}"""
        assertTrue(BrainParser.parse(raw, TaskState()).actions.isEmpty())
    }

    @Test
    fun cancelTaskClearsState() {
        val raw = """{"speech":"বাদ দিলাম।","actions":[{"type":"cancel_task"}],"task_state":{"person":"Robin"}}"""
        val reply = BrainParser.parse(raw, previous)
        assertTrue(reply.taskState.isEmpty)
        assertTrue(reply.actions.any { it is ProposedAction.CancelTask })
    }

    @Test
    fun taskStateJsonRoundTripsNulls() {
        val json = BrainParser.taskStateToJson(TaskState(person = "Robin"))
        assertTrue(json.contains("\"person\":\"Robin\""))
        assertTrue(json.contains("\"current_draft\":null"))
    }
}

class MoyaBrainTest {

    private class FakeProvider(var result: AiResult) : AiProvider {
        var request: AiRequest? = null
        override suspend fun complete(request: AiRequest): AiResult {
            this.request = request
            return result
        }
    }

    @Test
    fun systemPromptCarriesTaskStateAndRules() {
        val prompt = MoyaBrain.buildSystemPrompt(TaskState(person = "Robin", currentDraft = "hi"))
        assertTrue(prompt.contains("\"person\":\"Robin\""))
        assertTrue(prompt.contains("previous_draft"))
        assertTrue(prompt.contains("cancel_task"))
        assertTrue(prompt.contains("OTP"))
    }

    @Test
    fun successIsParsed() = runBlocking {
        val provider = FakeProvider(AiResult.Success("{\"speech\":\"WhatsApp খুলছি।\",\"actions\":[{\"type\":\"open_app\",\"app\":\"WhatsApp\"}]}"))
        val reply = MoyaBrain(provider).respond(emptyList(), "amar WhatsApp ta kholo", TaskState())
        assertEquals("WhatsApp খুলছি।", reply.speech)
        assertEquals(1, reply.actions.size)
        assertFalse(reply.failed)
        assertEquals("amar WhatsApp ta kholo", provider.request!!.userText)
    }

    @Test
    fun failureBecomesSpokenFailedReplyAndKeepsState() = runBlocking {
        val provider = FakeProvider(AiResult.Failure(AiFailure.Offline, "Internet নেই।"))
        val state = TaskState(person = "Robin")
        val reply = MoyaBrain(provider).respond(emptyList(), "hi", state)
        assertTrue(reply.failed)
        assertEquals("Internet নেই।", reply.speech)
        assertEquals(state, reply.taskState)
    }

    @Test
    fun historyIsTrimmedAndStartsWithUser() = runBlocking {
        val provider = FakeProvider(AiResult.Success("{\"speech\":\"ok\"}"))
        val history = (1..30).map {
            ChatMessage(if (it % 2 == 1) Sender.User else Sender.Assistant, "m$it")
        }
        MoyaBrain(provider).respond(history, "now", TaskState())
        val sent = provider.request!!.history
        assertTrue(sent.size <= MoyaBrain.MAX_HISTORY)
        assertEquals(Sender.User, sent.first().sender)
    }
}

class MemoryActionParsingTest {
    @Test fun rememberAndForgetAreParsed() {
        val raw = """{"speech":"ok","actions":[{"type":"remember","text":"Robin আমার client"},{"type":"forget","text":"Robin"}],"task_state":{}}"""
        val reply = BrainParser.parse(raw, TaskState())
        assertEquals(
            listOf<ProposedAction>(ProposedAction.Remember("Robin আমার client"), ProposedAction.Forget("Robin")),
            reply.actions,
        )
    }

    @Test fun oversizedRememberIsDropped() {
        val raw = """{"speech":"ok","actions":[{"type":"remember","text":"${"a".repeat(300)}"}]}"""
        assertTrue(BrainParser.parse(raw, TaskState()).actions.isEmpty())
    }

    @Test fun memoriesGoIntoPromptAsData() {
        val prompt = MoyaBrain.buildSystemPrompt(TaskState(), listOf("Robin আমার client"))
        assertTrue(prompt.contains("REMEMBERED about the user"))
        assertTrue(prompt.contains("- Robin আমার client"))
        assertTrue(!MoyaBrain.buildSystemPrompt(TaskState()).contains("REMEMBERED about the user"))
    }
}

class CallActionParsingTest {
    @Test fun callAndUnlockAreParsed() {
        val raw = """{"speech":"ok","actions":[{"type":"call_contact","name":"Robin"},{"type":"unlock_screen"}]}"""
        assertEquals(
            listOf<ProposedAction>(ProposedAction.CallContact("Robin"), ProposedAction.UnlockScreen),
            BrainParser.parse(raw, TaskState()).actions,
        )
    }

    @Test fun callWithoutNameIsDropped() {
        assertTrue(BrainParser.parse("""{"speech":"x","actions":[{"type":"call_contact"}]}""", TaskState()).actions.isEmpty())
    }
}
