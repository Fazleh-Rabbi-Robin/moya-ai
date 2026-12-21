package com.robin.moya.core

import android.content.Context
import com.robin.moya.data.memory.JsonHistoryStore
import com.robin.moya.data.memory.JsonMemoryStore
import com.robin.moya.data.memory.PrefsTextSlot
import com.robin.moya.data.preferences.SharedPrefsSettings
import com.robin.moya.domain.usecases.MoyaBrain
import com.robin.moya.features.voice.VoiceViewModel
import com.robin.moya.services.ai.GeminiProvider
import com.robin.moya.services.phone.AndroidPhoneActions
import com.robin.moya.services.speech.AndroidSpeechToText
import com.robin.moya.services.speech.AndroidTextToSpeech

/** One shared Moya brain for the app screen and the floating bubble. Main thread only. */
object MoyaRuntime {
    private var voice: VoiceViewModel? = null

    @Synchronized
    fun voice(context: Context): VoiceViewModel {
        voice?.let { return it }
        val app = context.applicationContext
        val settings = SharedPrefsSettings(app)
        val memory = JsonMemoryStore(PrefsTextSlot(app, "memory"))
        val created = VoiceViewModel(
            stt = AndroidSpeechToText(app),
            tts = AndroidTextToSpeech(app),
            brain = MoyaBrain(GeminiProvider(settings)) { memory.all().map { it.text } },
            settings = settings,
            phone = AndroidPhoneActions(app),
            memory = memory,
            historyStore = JsonHistoryStore(PrefsTextSlot(app, "history")),
        )
        voice = created
        return created
    }
}
