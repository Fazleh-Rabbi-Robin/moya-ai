package com.robin.moya.domain.models

const val DEFAULT_GEMINI_MODEL = "gemini-3.1-flash-lite"

/** What Moya is currently working on. Lets "oke", "eta", "agerta" and "arektu short koro" make sense. */
data class TaskState(
    val task: String? = null,
    val person: String? = null,
    val currentDraft: String? = null,
    val previousDraft: String? = null,
) {
    val isEmpty: Boolean
        get() = task == null && person == null && currentDraft == null && previousDraft == null
}

enum class SettingsPage(val key: String, val label: String) {
    Wifi("wifi", "Wi-Fi"),
    Bluetooth("bluetooth", "Bluetooth"),
    Sound("sound", "Sound"),
    Display("display", "Display"),
    Battery("battery", "Battery"),
    Apps("apps", "Apps"),
    Notifications("notifications", "Notifications"),
    Location("location", "Location");

    companion object {
        fun fromKey(key: String): SettingsPage? = entries.firstOrNull { it.key == key.trim().lowercase() }
    }
}

/**
 * Actions the AI may propose. This is the complete allow-list: anything else is dropped.
 * Proposals are only run when the person taps the run button (Phase 4).
 */
sealed interface ProposedAction {
    val label: String
    val detail: String?
        get() = null
    val runLabel: String
        get() = "খোলো"

    /** Safe "open" actions run right away; copying and anything else waits for a tap. */
    val autoRun: Boolean
        get() = false

    data class OpenApp(val appName: String) : ProposedAction {
        override val autoRun: Boolean get() = true
        override val label: String get() = "$appName খুলবো"
    }

    data class OpenWebsite(val url: String) : ProposedAction {
        override val autoRun: Boolean get() = true
        override val label: String get() = "Website খুলবো"
        override val detail: String? get() = url
    }

    data class OpenSettingsPage(val page: SettingsPage) : ProposedAction {
        override val autoRun: Boolean get() = true
        override val label: String get() = "${page.label} settings খুলবো"
    }

    data class DraftReply(val recipient: String, val text: String) : ProposedAction {
        override val label: String get() = "$recipient-কে reply draft"
        override val runLabel: String get() = "Copy"
        override val detail: String? get() = text
    }

    data class CopyText(val text: String) : ProposedAction {
        override val label: String get() = "Text copy করবো"
        override val runLabel: String get() = "Copy"
        override val detail: String? get() = text
    }

    /** Saved to Moya's memory right away; the person can see and delete it in Settings. */
    data class Remember(val text: String) : ProposedAction {
        override val label: String get() = "মনে রাখবো: $text"
        override val autoRun: Boolean get() = true
    }

    data class Forget(val query: String) : ProposedAction {
        override val label: String get() = "ভুলে যাবো: $query"
        override val autoRun: Boolean get() = true
    }

    /** Calls a saved contact by name. Runs right away: the person asked for it out loud. */
    data class CallContact(val name: String) : ProposedAction {
        override val label: String get() = "$name-কে call করবো"
        override val autoRun: Boolean get() = true
    }

    /** Wakes the screen and shows the phone's own unlock prompt. The person still unlocks it themselves. */
    data object UnlockScreen : ProposedAction {
        override val label: String get() = "Unlock screen আনবো"
        override val autoRun: Boolean get() = true
    }

    data object CancelTask : ProposedAction {
        override val label: String get() = "Task বাতিল"
    }
}

data class BrainReply(
    val speech: String,
    val actions: List<ProposedAction>,
    val taskState: TaskState,
    val needsClarification: Boolean = false,
    val failed: Boolean = false,
)

data class AiRequest(
    val systemPrompt: String,
    val history: List<ChatMessage>,
    val userText: String,
)

enum class AiFailure { NoKey, BadKey, RateLimited, Offline, Server, Other }

sealed interface AiResult {
    data class Success(val text: String) : AiResult
    data class Failure(val kind: AiFailure, val message: String) : AiResult
}
