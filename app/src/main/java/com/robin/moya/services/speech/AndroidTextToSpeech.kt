package com.robin.moya.services.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.robin.moya.domain.interfaces.TextToSpeechEngine
import com.robin.moya.domain.models.VoiceLanguage
import java.util.UUID

/** Wraps Android's TextToSpeech. Callbacks are always delivered on the main thread. */
class AndroidTextToSpeech(context: Context) : TextToSpeechEngine {

    private val handler = Handler(Looper.getMainLooper())
    private var initDone = false
    private var ready = false
    private var pending: ((Boolean) -> Unit)? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        handler.post {
            initDone = true
            ready = status == TextToSpeech.SUCCESS
            pending?.invoke(ready)
            pending = null
        }
    }

    override fun speak(
        text: String,
        language: VoiceLanguage,
        speed: Float,
        onDone: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val run: (Boolean) -> Unit = { ok ->
            if (!ok) {
                onError("Text-to-speech engine চালু হয়নি।")
            } else {
                doSpeak(text, language, speed, onDone, onError)
            }
        }
        if (initDone) run(ready) else pending = run
    }

    private fun doSpeak(
        text: String,
        language: VoiceLanguage,
        speed: Float,
        onFinished: () -> Unit,
        onFailed: (String) -> Unit,
    ) {
        val result = tts.setLanguage(language.locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            onFailed(
                "${language.label} voice এই phone-এ নেই। Settings → Voice settings থেকে " +
                    "Google engine আর ভাষার data install করো।",
            )
            return
        }
        tts.setSpeechRate(speed)

        val id = UUID.randomUUID().toString()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                if (utteranceId == id) handler.post { onFinished() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == id) handler.post { onFailed("Voice বাজাতে সমস্যা হয়েছে।") }
            }
        })

        val status = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        if (status == TextToSpeech.ERROR) {
            onFailed("Voice বাজাতে সমস্যা হয়েছে।")
        }
    }

    override fun stop() {
        pending = null
        if (ready) tts.stop()
    }

    override fun isLanguageAvailable(language: VoiceLanguage): Boolean {
        if (!ready) return false
        return tts.isLanguageAvailable(language.locale) >= TextToSpeech.LANG_AVAILABLE
    }

    override fun shutdown() {
        pending = null
        tts.stop()
        tts.shutdown()
    }
}
