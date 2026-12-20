package com.robin.moya.services.ai

import com.robin.moya.domain.interfaces.AiProvider
import com.robin.moya.domain.interfaces.AppSettings
import com.robin.moya.domain.models.AiFailure
import com.robin.moya.domain.models.AiRequest
import com.robin.moya.domain.models.AiResult
import com.robin.moya.domain.models.DEFAULT_GEMINI_MODEL
import com.robin.moya.domain.models.Sender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Google Gemini over plain HTTPS. The API key comes from settings (typed by the user),
 * is sent only in a header to generativelanguage.googleapis.com, and is never logged.
 */
class GeminiProvider(private val settings: AppSettings) : AiProvider {

    private class HttpResult(val code: Int, val body: String)

    override suspend fun complete(request: AiRequest): AiResult = withContext(Dispatchers.IO) {
        val key = settings.apiKey.trim()
        if (key.isEmpty()) {
            return@withContext AiResult.Failure(
                AiFailure.NoKey,
                "AI চালু করতে Settings-এ Gemini API key দাও।",
            )
        }
        val model = settings.model.trim().ifEmpty { DEFAULT_GEMINI_MODEL }
        if (!MODEL_REGEX.matches(model)) {
            return@withContext AiResult.Failure(AiFailure.Other, "Model-এর নাম ঠিক নেই।")
        }
        try {
            var usedModel = model
            var response = post(key, usedModel, buildBody(request, thinkingOff = true, model = usedModel))
            if (response.code == 404) {
                // Model name not available for this key: pick one that is, remember it, retry.
                val alternative = findAvailableModel(key)
                if (alternative != null && alternative != usedModel) {
                    usedModel = alternative
                    settings.model = alternative
                    response = post(key, usedModel, buildBody(request, thinkingOff = true, model = usedModel))
                }
            }
            if (response.code in 500..599) {
                // Model overloaded or broken: try the other known models once each (not saved).
                for (candidate in PREFERRED_MODELS) {
                    if (candidate == usedModel) continue
                    val retry = post(key, candidate, buildBody(request, thinkingOff = true, model = candidate))
                    if (retry.code in 200..299) {
                        response = retry
                        break
                    }
                }
            }
            if (response.code == 400) {
                // Some models reject the thinking setting. Retry once without it.
                response = post(key, usedModel, buildBody(request, thinkingOff = false))
            }
            toResult(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            AiResult.Failure(AiFailure.Offline, "Internet নেই। Net চালু করে আবার বলো।")
        } catch (e: SocketTimeoutException) {
            AiResult.Failure(AiFailure.Offline, "AI উত্তর দিতে দেরি করছে। আবার চেষ্টা করো।")
        } catch (e: IOException) {
            AiResult.Failure(AiFailure.Offline, "Internet সমস্যা। আবার চেষ্টা করো।")
        } catch (e: Exception) {
            AiResult.Failure(AiFailure.Other, "AI-তে অজানা সমস্যা হয়েছে।")
        }
    }

    private fun post(key: String, model: String, body: String): HttpResult {
        val conn = URL("$BASE_URL/$model:generateContent").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 40_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("x-goog-api-key", key)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return HttpResult(code, text)
        } finally {
            conn.disconnect()
        }
    }

    private fun findAvailableModel(key: String): String? {
        val conn = URL("$BASE_URL?pageSize=200").openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("x-goog-api-key", key)
            if (conn.responseCode !in 200..299) {
                null
            } else {
                pickModel(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun toResult(r: HttpResult): AiResult = when {
        r.code in 200..299 -> {
            val text = extractText(r.body)
            if (text != null) {
                AiResult.Success(text)
            } else {
                AiResult.Failure(AiFailure.Other, "AI থেকে খালি উত্তর এসেছে। আবার বলো।")
            }
        }
        r.code == 429 -> AiResult.Failure(
            AiFailure.RateLimited,
            "Free limit শেষ। কিছুক্ষণ পরে আবার চেষ্টা করো।",
        )
        r.code == 401 || r.code == 403 || (r.code == 400 && r.body.contains("API key", ignoreCase = true)) ->
            AiResult.Failure(AiFailure.BadKey, "API key ঠিক নেই। Settings-এ আবার দাও।")
        r.code in 500..599 -> AiResult.Failure(AiFailure.Server, "AI server-এ সমস্যা (code ${r.code})। একটু পরে চেষ্টা করো।")
        r.code == 404 -> AiResult.Failure(AiFailure.Other, "এই key-তে কোনো Gemini model পাওয়া যায়নি। Settings-এ Model বদলাও।")
        else -> AiResult.Failure(AiFailure.Other, "AI error (code ${r.code})।")
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private val MODEL_REGEX = Regex("^[A-Za-z0-9._-]{3,80}$")

        internal fun buildBody(request: AiRequest, thinkingOff: Boolean, model: String = ""): String {
            val contents = JSONArray()
            request.history.forEach { m ->
                contents.put(turn(if (m.sender == Sender.User) "user" else "model", m.text))
            }
            contents.put(turn("user", request.userText))

            val config = JSONObject()
                .put("responseMimeType", "application/json")
                .put("temperature", 0.3)
                .put("maxOutputTokens", 600)
            if (thinkingOff) {
                config.put(
                    "thinkingConfig",
                    if (model.contains("gemini-3")) {
                        JSONObject().put("thinkingLevel", "minimal")
                    } else {
                        JSONObject().put("thinkingBudget", 0)
                    },
                )
            }

            return JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", request.systemPrompt))),
                )
                .put("contents", contents)
                .put("generationConfig", config)
                .toString()
        }

        private fun turn(role: String, text: String): JSONObject =
            JSONObject()
                .put("role", role)
                .put("parts", JSONArray().put(JSONObject().put("text", text)))

        private val PREFERRED_MODELS = listOf(
            "gemini-3.5-flash",
            "gemini-3.1-flash-lite",
            "gemini-3-flash-preview",
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
        )

        /** From a models.list response, choose the best preferred model that supports generateContent. */
        internal fun pickModel(listJson: String): String? = try {
            val arr = JSONObject(listJson).getJSONArray("models")
            val usable = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val methods = m.optJSONArray("supportedGenerationMethods")
                var ok = false
                if (methods != null) {
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") ok = true
                    }
                }
                if (ok) usable += m.optString("name").removePrefix("models/")
            }
            PREFERRED_MODELS.firstOrNull { it in usable }
        } catch (e: Exception) {
            null
        }

        internal fun extractText(body: String): String? = try {
            val parts = JSONObject(body)
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
            val text = buildString {
                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    if (!part.optBoolean("thought", false)) append(part.optString("text", ""))
                }
            }
            text.ifBlank { null }
        } catch (e: Exception) {
            null
        }
    }
}
