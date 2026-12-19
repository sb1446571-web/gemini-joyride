package com.gemini.joyride.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.gemini.joyride.core.SafeLog
import java.util.Locale

/** Voice input/output. The microphone is released on stop() or session end. */
class VoiceController(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var pendingSpeak: Pair<String, String>? = null
    private var listening = false

    var onPartial: ((String) -> Unit)? = null
    var onFinal: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    fun startListening(language: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError?.invoke("Speech recognition is not available on this device")
            return
        }
        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        this.recognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { listening = false }
            override fun onError(error: Int) {
                listening = false
                onError?.invoke("Speech error $error")
            }
            override fun onResults(results: Bundle?) {
                listening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onFinal?.invoke(text)
            }
            override fun onPartialResults(partial: Bundle?) {
                val text = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                onPartial?.invoke(text)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag(language))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        listening = true
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        runCatching { recognizer?.destroy() }
        recognizer = null
        listening = false
    }

    fun speak(text: String, language: String) {
        stopSpeaking() // barge-in: user can interrupt an ongoing response
        val engine = tts
        if (engine != null) {
            engine.language = Locale.forLanguageTag(languageTag(language))
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceTag())
            return
        }
        // TextToSpeech init is asynchronous; hold the first text until it is ready.
        pendingSpeak = text to language
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                SafeLog.d("Voice", "TTS ready")
                pendingSpeak?.let { (pendingText, pendingLanguage) ->
                    val ready = tts ?: return@let
                    ready.language = Locale.forLanguageTag(languageTag(pendingLanguage))
                    ready.speak(pendingText, TextToSpeech.QUEUE_FLUSH, null, utteranceTag())
                }
            } else {
                SafeLog.w("Voice", "TTS init failed: $status")
            }
            pendingSpeak = null
        }
    }

    fun stopSpeaking() {
        pendingSpeak = null
        runCatching { tts?.stop() }
    }

    private fun utteranceTag() = "joyride_${System.currentTimeMillis()}"

    val isListening: Boolean get() = listening

    fun release() {
        stopListening()
        stopSpeaking()
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun languageTag(language: String) = if (language == "bn") "bn-IN" else "en-US"
}
