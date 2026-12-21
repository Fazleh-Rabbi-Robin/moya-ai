package com.robin.moya.features.bubble

import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.VoiceState
import com.robin.moya.features.voice.VoiceUiState

/** What the small caption under the floating bubble should say, or null to hide it. */
fun bubbleCaption(ui: VoiceUiState): String? {
    val lastReply = ui.messages.lastOrNull { it.sender == Sender.Assistant }?.text
    return when {
        ui.voice == VoiceState.Listening -> ui.partialText.ifBlank { "শুনছি…" }
        ui.voice == VoiceState.Processing || ui.voice == VoiceState.ActionPending -> "ভাবছি…"
        ui.voice == VoiceState.Speaking -> lastReply
        ui.message != null -> ui.message
        ui.pendingActions.isNotEmpty() -> lastReply
        else -> null
    }
}

/** Orb animation mode: 0 idle, 1 listening, 2 speaking, 3 busy. */
fun bubbleMode(voice: VoiceState): Int = when (voice) {
    VoiceState.Listening -> 1
    VoiceState.Speaking -> 2
    VoiceState.Processing, VoiceState.ActionPending -> 3
    else -> 0
}
