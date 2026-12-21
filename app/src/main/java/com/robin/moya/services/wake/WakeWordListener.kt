package com.robin.moya.services.wake

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.util.concurrent.Executors

/**
 * Always-listening name detector. Runs fully on the phone (offline): no audio leaves the device.
 * Call start/stop from the main thread. While it runs it owns the microphone, so stop it before Moya listens.
 */
class WakeWordListener(
    context: Context,
    private val words: () -> List<String>,
    private val onWake: () -> Unit,
    private val onStatus: (String) -> Unit,
) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()

    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var service: SpeechService? = null
    private var active = false
    private var loading = false

    fun start() {
        if (active) return
        active = true
        if (model != null) {
            begin()
        } else if (!loading) {
            loading = true
            onStatus("লোড হচ্ছে…")
            loader.execute {
                try {
                    val dir = ModelInstaller.ensure(app)
                    val m = Model(dir.absolutePath)
                    main.post {
                        loading = false
                        if (!active) {
                            m.close()
                        } else {
                            model = m
                            begin()
                        }
                    }
                } catch (e: Throwable) {
                    main.post {
                        loading = false
                        active = false
                        onStatus("সমস্যা: ${e.message ?: e.javaClass.simpleName}")
                    }
                }
            }
        }
    }

    private fun begin() {
        try {
            val r = Recognizer(model, SAMPLE_RATE)
            val s = SpeechService(r, SAMPLE_RATE)
            recognizer = r
            service = s
            if (!s.startListening(listener)) throw IllegalStateException("mic চালু করা যায়নি")
            onStatus("শুনছে ✓")
        } catch (e: Throwable) {
            cleanup()
            active = false
            onStatus("সমস্যা: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private val listener = object : RecognitionListener {
        override fun onPartialResult(hypothesis: String?) = check(hypothesis, "partial")
        override fun onResult(hypothesis: String?) = check(hypothesis, "text")
        override fun onFinalResult(hypothesis: String?) = check(hypothesis, "text")
        override fun onError(exception: Exception?) {
            cleanup()
            active = false
            onStatus("সমস্যা: ${exception?.message ?: "mic error"}")
        }
        override fun onTimeout() {}
    }

    private fun check(json: String?, key: String) {
        if (!active || json == null) return
        val text = try {
            JSONObject(json).optString(key)
        } catch (e: Exception) {
            ""
        }
        if (text.isNotBlank() && WakeMatcher.matches(text, words())) {
            stop()
            onWake()
        }
    }

    fun stop() {
        active = false
        cleanup()
    }

    fun release() {
        stop()
        model?.close()
        model = null
    }

    private fun cleanup() {
        try {
            service?.cancel()
            service?.shutdown()
            recognizer?.close()
        } catch (e: Throwable) {
            // already released
        }
        service = null
        recognizer = null
    }

    private companion object {
        const val SAMPLE_RATE = 16000.0f
    }
}
