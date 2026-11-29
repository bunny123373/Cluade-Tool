package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class VoiceLocaleOption(val label: String, val shortLabel: String, val languageTag: String) {
    ENGLISH_IN("English (India)", "EN", "en-IN"),
    TELUGU_IN("తెలుగు (Telugu)", "తె", "te-IN"),
    ENGLISH_US("English (US)", "US", "en-US")
}

object VoiceLanguageDetector {
    fun containsTeluguScript(text: String): Boolean {
        return text.any { ch -> ch in '\u0C00'..'\u0C7F' }
    }

    fun resolveLocale(text: String, preferred: VoiceLocaleOption? = null): Locale {
        if (preferred != null) return Locale.forLanguageTag(preferred.languageTag)
        return if (containsTeluguScript(text)) {
            Locale.forLanguageTag("te-IN")
        } else {
            Locale.forLanguageTag("en-IN")
        }
    }
}

/**
 * Lifecycle-safe wrapper around Android's built-in TextToSpeech supporting English and Telugu.
 */
class BaluTtsController(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false

    private val _speakingId = MutableStateFlow<String?>(null)
    val speakingId: StateFlow<String?> = _speakingId.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        tts = TextToSpeech(appContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _speakingId.value = utteranceId
                    }

                    override fun onDone(utteranceId: String?) {
                        if (_speakingId.value == utteranceId) {
                            _speakingId.value = null
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (_speakingId.value == utteranceId) {
                            _speakingId.value = null
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (_speakingId.value == utteranceId) {
                            _speakingId.value = null
                        }
                    }
                })
            } else {
                _statusMessage.value = "Text-to-Speech engine is unavailable on this device."
            }
        }
    }

    fun speak(
        text: String,
        utteranceId: String = UUID.randomUUID().toString(),
        preferredLocale: VoiceLocaleOption? = null,
        speechRate: Float = 1.0f,
        pitch: Float = 1.0f
    ): Boolean {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return false
        val engine = tts
        if (engine == null || !isReady) {
            _statusMessage.value = "Speech engine is initializing—please try again in a second."
            return false
        }

        val locale = VoiceLanguageDetector.resolveLocale(cleaned, preferredLocale)
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Gracefully fall back to default English if Telugu voice data isn't installed locally
            engine.setLanguage(Locale.US)
            if (locale.language == "te") {
                _statusMessage.value = "Telugu TTS voice pack not installed on device; using default system voice."
            }
        } else {
            _statusMessage.value = null
        }

        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.6f, 1.6f))
        _speakingId.value = utteranceId
        val result = engine.speak(cleaned.take(3900), TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        return result == TextToSpeech.SUCCESS
    }

    fun stop() {
        tts?.stop()
        _speakingId.value = null
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
        _speakingId.value = null
    }
}

/**
 * Lifecycle-safe wrapper around Android's on-device SpeechRecognizer for Telugu & English dictation.
 */
class BaluSpeechRecognizerHelper(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(
        locale: VoiceLocaleOption,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onListeningChanged: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isAvailable) {
            onListeningChanged(false)
            onError("On-device speech recognition service is not installed on this device.")
            return
        }

        stopListening()
        val instance = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = instance

        instance.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onListeningChanged(true)
            }

            override fun onBeginningOfSpeech() {
                onListeningChanged(true)
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                onListeningChanged(false)
            }

            override fun onError(error: Int) {
                onListeningChanged(false)
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice dictation."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Speak clearly and try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic and speak."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Offline voice pack unavailable for this language; connect briefly or switch language."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Try again."
                    else -> "Voice input stopped (code $error). Please try again."
                }
                onError(message)
            }

            override fun onResults(results: Bundle?) {
                onListeningChanged(false)
                val best = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (best.isNotEmpty()) {
                    onFinal(best)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (partial.isNotEmpty()) {
                    onPartial(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            onListeningChanged(true)
            instance.startListening(intent)
        } catch (e: Exception) {
            onListeningChanged(false)
            onError(e.message ?: "Unable to start speech recognition.")
        }
    }

    fun stopListening() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    fun destroy() {
        stopListening()
    }
}
