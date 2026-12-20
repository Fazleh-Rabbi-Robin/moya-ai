package com.robin.moya.services.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.robin.moya.domain.interfaces.SpeechToText
import com.robin.moya.domain.models.VoiceLanguage

/** Wraps Android's SpeechRecognizer. Must be used from the main thread. */
class AndroidSpeechToText(context: Context) : SpeechToText {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    override fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    override fun start(language: VoiceLanguage, listener: SpeechToText.Listener) {
        release()
        if (!isAvailable()) {
            listener.onError(
                "এই phone-এ speech recognition service পাওয়া যায়নি। Google app enable/update করো।",
                "no recognition service",
            )
            return
        }

        val r = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                if (recognizer !== r) return
                release()
                listener.onError(friendlyError(error), "SpeechRecognizer error $error")
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== r) return
                val text = firstResult(results)
                release()
                listener.onFinal(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== r) return
                val text = firstResult(partialResults)
                if (text.isNotBlank()) listener.onPartial(text)
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
        }
        r.startListening(intent)
    }

    override fun stop() {
        recognizer?.stopListening()
    }

    override fun cancel() {
        recognizer?.cancel()
        release()
    }

    override fun destroy() {
        cancel()
    }

    private fun release() {
        val r = recognizer ?: return
        recognizer = null
        handler.post { runCatching { r.destroy() } }
    }

    private fun firstResult(bundle: Bundle?): String =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    private fun friendlyError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কিছু শুনতে পাইনি। আবার বলো।"
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Internet সমস্যা। বাংলা recognition-এ net লাগতে পারে।"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission দাও।"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy। আবার চেষ্টা করো।"
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio সমস্যা।"
        12, 13 -> "এই ভাষা এই phone-এর speech service-এ নেই।"
        else -> "Speech recognition error (code $code)।"
    }
}
