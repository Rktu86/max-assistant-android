package com.max.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.max.assistant.domain.model.MaxLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * Module 1: MAX Voice Engine.
 *
 * Wraps Android SpeechRecognizer and TextToSpeech with:
 * - Normalized audio amplitude flow [0f..1f] for waveform UI and Live2D lip sync.
 * - Hindi, English, and Hinglish locale support.
 * - Voice interruption and immediate cancellation.
 */
class MaxVoiceEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private var lastError: String? = null
    private var lipSyncJobRunning = false

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                        startSimulatedLipSyncAmplitude()
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        lipSyncJobRunning = false
                        _audioLevel.value = 0f
                        onSpeechFinishedCallback?.invoke()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        lipSyncJobRunning = false
                        _audioLevel.value = 0f
                    }
                })
            }
        }
    }

    private var onSpeechFinishedCallback: (() -> Unit)? = null

    fun setOnSpeechFinishedListener(listener: (() -> Unit)?) {
        onSpeechFinishedCallback = listener
    }

    fun isRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        language: MaxLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            stopSpeaking()
            if (!isRecognitionAvailable()) {
                onError("Speech recognition service is not available on this device.")
                return@post
            }

            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            }

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialTranscript.value = ""
                    lastError = null
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    // Normalize RMS dB roughly from [-2, 10] -> [0, 1]
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _audioLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _audioLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _audioLevel.value = 0f
                    val msg = speechErrorMessage(error)
                    lastError = msg
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _audioLevel.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    if (best.isNotEmpty()) {
                        _partialTranscript.value = best
                        onResult(best)
                    } else {
                        onError("Could not hear anything clearly. Please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                _isListening.value = false
                onError("Unable to start microphone: ${e.message}")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _audioLevel.value = 0f
        }
    }

    fun speak(
        text: String,
        language: MaxLanguage,
        rate: Float = 1.0f,
        pitch: Float = 1.05f
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        mainHandler.post {
            val engine = tts ?: return@post
            if (!ttsReady) return@post

            val locale = Locale.forLanguageTag(language.localeTag)
            val result = engine.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale("en", "IN"))
            }
            engine.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
            engine.setPitch(pitch.coerceIn(0.6f, 1.6f))
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            lipSyncJobRunning = false
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            _isSpeaking.value = false
            _audioLevel.value = 0f
        }
    }

    /**
     * Generates smooth speech-cadence lip-sync amplitude while Android TTS speaks
     * (Android TTS does not expose raw PCM buffers without synthesizeToFile).
     */
    private fun startSimulatedLipSyncAmplitude() {
        if (lipSyncJobRunning) return
        lipSyncJobRunning = true
        val start = System.currentTimeMillis()
        val tick = object : Runnable {
            override fun run() {
                if (!lipSyncJobRunning || !_isSpeaking.value) {
                    _audioLevel.value = 0f
                    return
                }
                val t = (System.currentTimeMillis() - start) / 1000.0
                val wave = abs(Math.sin(t * 11.5)) * 0.65 + abs(Math.sin(t * 4.3)) * 0.35
                _audioLevel.value = wave.toFloat().coerceIn(0.1f, 1.0f)
                mainHandler.postDelayed(this, 45L)
            }
        }
        mainHandler.post(tick)
    }

    fun release() {
        mainHandler.post {
            lipSyncJobRunning = false
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
                tts?.stop()
                tts?.shutdown()
                tts = null
            } catch (_: Exception) {
            }
        }
    }

    private fun speechErrorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
        SpeechRecognizer.ERROR_CLIENT -> "Speech client cancelled."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech network timeout."
        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic or say 'Bolo Max'."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy."
        SpeechRecognizer.ERROR_SERVER -> "Speech server error."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
        else -> "Speech recognition error ($code)."
    }
}
