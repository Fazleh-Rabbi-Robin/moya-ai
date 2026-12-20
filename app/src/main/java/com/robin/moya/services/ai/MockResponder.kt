package com.robin.moya.services.ai

import com.robin.moya.domain.interfaces.ConversationResponder
import com.robin.moya.domain.models.VoiceLanguage

/** Development stand-in: repeats what it heard so we can test the voice loop. No network, no cost. */
class MockResponder : ConversationResponder {
    override fun reply(userText: String): String =
        if (VoiceLanguage.containsBangla(userText)) {
            "তুমি বলেছ: $userText"
        } else {
            "You said: $userText"
        }
}
