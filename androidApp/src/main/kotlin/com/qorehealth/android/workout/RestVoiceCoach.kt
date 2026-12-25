package com.qorehealth.android.workout

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Optional offline Android TextToSpeech rest coach.
 * Silently no-ops when disabled or when no TTS engine is installed.
 */
class RestVoiceCoach(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready = false

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    ready = true
                }
            }
        }
    }

    fun speak(message: String, enabled: Boolean) {
        if (!enabled || !ready) return
        runCatching {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "qore_rest_${System.nanoTime()}")
        }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        ready = false
    }
}
