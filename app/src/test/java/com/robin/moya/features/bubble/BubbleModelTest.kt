package com.robin.moya.features.bubble

import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.ProposedAction
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.VoiceState
import com.robin.moya.features.voice.VoiceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BubbleModelTest {
    private val reply = ChatMessage(Sender.Assistant, "WhatsApp খুলছি।")

    @Test fun listeningShowsPartialOrPlaceholder() {
        assertEquals("শুনছি…", bubbleCaption(VoiceUiState(voice = VoiceState.Listening)))
        assertEquals("amar", bubbleCaption(VoiceUiState(voice = VoiceState.Listening, partialText = "amar")))
    }

    @Test fun processingShowsThinking() =
        assertEquals("ভাবছি…", bubbleCaption(VoiceUiState(voice = VoiceState.Processing)))

    @Test fun speakingShowsLastReply() =
        assertEquals("WhatsApp খুলছি।", bubbleCaption(VoiceUiState(voice = VoiceState.Speaking, messages = listOf(reply))))

    @Test fun idleWithNothingHidesCaption() = assertNull(bubbleCaption(VoiceUiState()))

    @Test fun idleWithPendingActionKeepsReplyVisible() {
        val ui = VoiceUiState(messages = listOf(reply), pendingActions = listOf(ProposedAction.CopyText("x")))
        assertEquals("WhatsApp খুলছি।", bubbleCaption(ui))
    }

    @Test fun errorMessageIsShown() = assertEquals("Internet নেই", bubbleCaption(VoiceUiState(message = "Internet নেই")))

    @Test fun modes() {
        assertEquals(0, bubbleMode(VoiceState.Idle))
        assertEquals(1, bubbleMode(VoiceState.Listening))
        assertEquals(2, bubbleMode(VoiceState.Speaking))
        assertEquals(3, bubbleMode(VoiceState.Processing))
    }
}
