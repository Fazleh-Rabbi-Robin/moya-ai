package com.robin.moya.domain.usecases

import com.robin.moya.domain.models.BrainReply
import com.robin.moya.domain.models.ProposedAction
import com.robin.moya.domain.models.SettingsPage
import com.robin.moya.domain.models.TaskState
import org.json.JSONArray
import org.json.JSONObject

/**
 * Turns the model's JSON into a validated BrainReply.
 * Anything not on the allow-list is dropped. The model's output is never executed as code.
 */
object BrainParser {

    const val FALLBACK_SPEECH = "বুঝতে পারিনি, আবার বলবে?"
    private const val MAX_ACTIONS = 5
    private const val MAX_TEXT = 1500
    private val HTTPS_URL = Regex("^https://[^\\s]{4,300}$")

    fun parse(raw: String, previous: TaskState): BrainReply {
        val json = extractJson(raw)
            ?: return BrainReply(
                speech = raw.trim().ifEmpty { FALLBACK_SPEECH },
                actions = emptyList(),
                taskState = previous,
            )
        return try {
            val obj = JSONObject(json)
            val actions = parseActions(obj.optJSONArray("actions"))
            val cancelled = actions.any { it is ProposedAction.CancelTask }
            val state = when {
                cancelled -> TaskState()
                obj.has("task_state") && !obj.isNull("task_state") ->
                    parseTaskState(obj.optJSONObject("task_state"), previous)
                else -> previous
            }
            BrainReply(
                speech = obj.str("speech") ?: FALLBACK_SPEECH,
                actions = actions,
                taskState = state,
                needsClarification = obj.optBoolean("needs_clarification", false),
            )
        } catch (e: Exception) {
            BrainReply(speech = FALLBACK_SPEECH, actions = emptyList(), taskState = previous)
        }
    }

    fun taskStateToJson(state: TaskState): String = JSONObject().apply {
        put("task", state.task ?: JSONObject.NULL)
        put("person", state.person ?: JSONObject.NULL)
        put("current_draft", state.currentDraft ?: JSONObject.NULL)
        put("previous_draft", state.previousDraft ?: JSONObject.NULL)
    }.toString()

    private fun extractJson(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start in 0 until end) raw.substring(start, end + 1) else null
    }

    private fun parseTaskState(obj: JSONObject?, previous: TaskState): TaskState {
        if (obj == null) return previous
        return TaskState(
            task = obj.str("task"),
            person = obj.str("person"),
            currentDraft = obj.str("current_draft"),
            previousDraft = obj.str("previous_draft"),
        )
    }

    private fun parseActions(array: JSONArray?): List<ProposedAction> {
        if (array == null) return emptyList()
        val result = mutableListOf<ProposedAction>()
        for (i in 0 until array.length()) {
            if (result.size >= MAX_ACTIONS) break
            val obj = array.optJSONObject(i) ?: continue
            val action = when (obj.optString("type").trim().lowercase()) {
                "open_app" -> obj.str("app")?.takeIf { it.length <= 60 }?.let { ProposedAction.OpenApp(it) }
                "open_website" -> obj.str("url")?.takeIf { HTTPS_URL.matches(it) }
                    ?.let { ProposedAction.OpenWebsite(it) }
                "open_settings" -> obj.str("page")?.let { SettingsPage.fromKey(it) }
                    ?.let { ProposedAction.OpenSettingsPage(it) }
                "draft_reply" -> {
                    val to = obj.str("to")
                    val text = obj.str("text")
                    if (to != null && text != null && text.length <= MAX_TEXT) {
                        ProposedAction.DraftReply(to, text)
                    } else {
                        null
                    }
                }
                "copy_text" -> obj.str("text")?.takeIf { it.length <= MAX_TEXT }
                    ?.let { ProposedAction.CopyText(it) }
                "remember" -> obj.str("text")?.takeIf { it.length <= MemoryRules.MAX_LENGTH }
                    ?.let { ProposedAction.Remember(it) }
                "forget" -> obj.str("text")?.takeIf { it.length in 2..60 }
                    ?.let { ProposedAction.Forget(it) }
                "call_contact" -> obj.str("name")?.takeIf { it.length <= 60 }?.let { ProposedAction.CallContact(it) }
                "unlock_screen" -> ProposedAction.UnlockScreen
                "cancel_task" -> ProposedAction.CancelTask
                else -> null
            }
            if (action != null) result += action
        }
        return result
    }

    /** Null-safe string: JSON null, missing and blank all become null. */
    private fun JSONObject.str(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).trim().ifEmpty { null }
}
