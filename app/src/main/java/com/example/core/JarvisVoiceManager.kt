package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisVoiceManager"

class JarvisVoiceManager(private val context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isTtsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _activeVoiceName = MutableStateFlow("Default System Male")
    val activeVoiceName: StateFlow<String> = _activeVoiceName.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<String>>(emptyList())
    val availableVoices: StateFlow<List<String>> = _availableVoices.asStateFlow()

    private val _ttsError = MutableStateFlow<String?>(null)
    val ttsError: StateFlow<String?> = _ttsError.asStateFlow()

    private var currentSpeed = 1.0f
    private var currentPitch = 0.90f
    private var currentLanguageTag = "en-IN"
    private var preferredVoiceName = ""

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TTS", e)
            _ttsError.value = "Text-to-speech unavailable on this device."
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            _ttsError.value = null
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                }
            })
            refreshVoicesAndApply()
        } else {
            isTtsReady = false
            _ttsError.value = "Could not initialize speech engine. Check device TTS settings."
        }
    }

    fun updateVoiceSettings(
        speed: Float,
        pitch: Float,
        languageTag: String,
        preferredVoice: String
    ) {
        currentSpeed = speed.coerceIn(0.6f, 1.6f)
        currentPitch = pitch.coerceIn(0.6f, 1.4f)
        currentLanguageTag = languageTag
        preferredVoiceName = preferredVoice
        if (isTtsReady) {
            refreshVoicesAndApply()
        }
    }

    private fun refreshVoicesAndApply() {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(currentLanguageTag)
        engine.language = locale
        engine.setSpeechRate(currentSpeed)
        engine.setPitch(currentPitch)

        val voices = try {
            engine.voices.orEmpty()
                .filter { v ->
                    v.locale.language == "en" || v.locale.language == "hi"
                }
                .sortedWith(
                    compareByDescending<Voice> { scoreMaleNaturalVoice(it, locale) }
                        .thenBy { it.name }
                )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to list TTS voices", e)
            emptyList()
        }

        _availableVoices.value = voices.map { it.name }

        val chosen = voices.firstOrNull { it.name == preferredVoiceName }
            ?: voices.firstOrNull()

        if (chosen != null) {
            try {
                engine.voice = chosen
                _activeVoiceName.value = formatVoiceDisplay(chosen)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to assign voice ${chosen.name}", e)
            }
        } else {
            _activeVoiceName.value = "System Voice (${locale.displayLanguage})"
        }
    }

    private fun scoreMaleNaturalVoice(voice: Voice, preferredLocale: Locale): Int {
        var score = 0
        val name = voice.name.lowercase()
        val features = voice.features?.map { it.lowercase() }.orEmpty()
        if (voice.locale.language == preferredLocale.language) score += 20
        if (voice.locale.country.equals(preferredLocale.country, ignoreCase = true)) score += 10
        if ("male" in name && "female" !in name) score += 35
        if (features.any { "male" in it && "female" !in it }) score += 35
        // Common Google TTS male voice tokens
        if (listOf("-iom", "-iob", "-tpd", "-rjs", "-gba", "-gbd", "-hid", "-hie", "-sfg").any { it in name }) {
            score += 20
        }
        if ("network" in name || !voice.isNetworkConnectionRequired) score += 5
        score += (voice.quality / 100)
        return score
    }

    private fun formatVoiceDisplay(voice: Voice): String {
        val tag = voice.locale.toLanguageTag()
        val clean = voice.name.replace("-local", "").replace("-network", " • HD")
        return "$clean ($tag)"
    }

    fun speak(text: String) {
        if (!isTtsReady) return
        val sanitized = text
            .replace(Regex("[*#`_]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1500)
        if (sanitized.isEmpty()) return

        stopSpeaking()
        tts?.setSpeechRate(currentSpeed)
        tts?.setPitch(currentPitch)
        val params = Bundle()
        tts?.speak(sanitized, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun startListening(
        languageTag: String = currentLanguageTag,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service is unavailable on this device.")
            return
        }
        stopListening()
        _partialTranscript.value = ""

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    _rmsLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _rmsLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _rmsLevel.value = 0f
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network error during voice recognition."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Please try speaking again."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy. Retry in a moment."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        else -> "Voice recognition failed (code $error)."
                    }
                    onError(message)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _rmsLevel.value = 0f
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!text.isNullOrEmpty()) {
                        _partialTranscript.value = text
                        onFinalResult(text)
                    } else {
                        onError("No speech recognized.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!text.isNullOrEmpty()) {
                        _partialTranscript.value = text
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            _rmsLevel.value = 0f
            Log.e(TAG, "Failed to start speech recognition", e)
            onError(e.localizedMessage ?: "Could not start microphone listening.")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        _isListening.value = false
        _rmsLevel.value = 0f
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
