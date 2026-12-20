package com.robin.moya.services.ai

import com.robin.moya.domain.models.AiRequest
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.Sender
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiProviderTest {

    private val request = AiRequest(
        systemPrompt = "SYS",
        history = listOf(
            ChatMessage(Sender.User, "u1"),
            ChatMessage(Sender.Assistant, "a1"),
        ),
        userText = "u2",
    )

    @Test
    fun bodyHasSystemHistoryAndNewMessage() {
        val body = JSONObject(GeminiProvider.buildBody(request, thinkingOff = true))
        assertEquals("SYS", body.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        val contents = body.getJSONArray("contents")
        assertEquals(3, contents.length())
        assertEquals("user", contents.getJSONObject(0).getString("role"))
        assertEquals("model", contents.getJSONObject(1).getString("role"))
        assertEquals("u2", contents.getJSONObject(2).getJSONArray("parts").getJSONObject(0).getString("text"))
        val config = body.getJSONObject("generationConfig")
        assertEquals("application/json", config.getString("responseMimeType"))
        assertTrue(config.has("thinkingConfig"))
    }

    @Test
    fun thinkingConfigCanBeLeftOut() {
        val body = JSONObject(GeminiProvider.buildBody(request, thinkingOff = false))
        assertFalse(body.getJSONObject("generationConfig").has("thinkingConfig"))
    }

    @Test
    fun apiKeyIsNeverPartOfTheBody() {
        assertFalse(GeminiProvider.buildBody(request, thinkingOff = true).contains("x-goog-api-key"))
    }

    @Test
    fun extractsTextAndSkipsThoughtParts() {
        val json = """{"candidates":[{"content":{"parts":[{"text":"thinking","thought":true},{"text":"{\"speech\":\"hi\"}"}]}}]}"""
        assertEquals("{\"speech\":\"hi\"}", GeminiProvider.extractText(json))
    }

    @Test
    fun badOrEmptyResponseGivesNull() {
        assertNull(GeminiProvider.extractText("not json"))
        assertNull(GeminiProvider.extractText("""{"candidates":[]}"""))
        assertNull(GeminiProvider.extractText("""{"promptFeedback":{"blockReason":"SAFETY"}}"""))
    }

    @Test
    fun picksBestPreferredModelThatSupportsGenerateContent() {
        val json = """{"models":[
            {"name":"models/gemini-3.5-flash","supportedGenerationMethods":["countTokens"]},
            {"name":"models/gemini-2.5-flash-lite","supportedGenerationMethods":["generateContent"]},
            {"name":"models/gemini-3.1-flash-lite","supportedGenerationMethods":["generateContent","countTokens"]},
            {"name":"models/text-embedding-004","supportedGenerationMethods":["embedContent"]}
        ]}"""
        assertEquals("gemini-3.1-flash-lite", GeminiProvider.pickModel(json))
    }

    @Test
    fun pickModelReturnsNullWhenNothingMatches() {
        assertNull(GeminiProvider.pickModel("""{"models":[{"name":"models/other","supportedGenerationMethods":["generateContent"]}]}"""))
        assertNull(GeminiProvider.pickModel("garbage"))
    }
}
