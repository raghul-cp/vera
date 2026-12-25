package com.vera.open.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class VeraVoiceHelper(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var onSpeakingStartCb: (() -> Unit)? = null
    private var onSpeakingPulseCb: ((Float) -> Unit)? = null
    private var onSpeakingDoneCb: (() -> Unit)? = null

    init {
        runCatching {
            tts = TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            onSpeakingStartCb?.invoke()
                        }

                        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                            // Natural syllable-cadence energy pulse synced to real TTS speech output
                            val len = (end - start).coerceAtLeast(1)
                            val intensity = (0.35f + (len.coerceAtMost(10) / 14f)).coerceIn(0.35f, 1.0f)
                            onSpeakingPulseCb?.invoke(intensity)
                        }

                        override fun onDone(utteranceId: String?) {
                            onSpeakingDoneCb?.invoke()
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            onSpeakingDoneCb?.invoke()
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            onSpeakingDoneCb?.invoke()
                        }
                    })
                }
            }
        }
    }

    fun startListening(
        languageTag: String,
        onRmsLevel: (Float) -> Unit = {},
        onPartial: (String) -> Unit = {},
        onResult: (String) -> Unit,
        onError: (Int) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError(-1)
            return
        }
        stopListening()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) {
                    // Android RMS typically spans -2 dB (silence) to ~10 dB (loud speech)
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRmsLevel(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    onRmsLevel(0f)
                }

                override fun onError(error: Int) {
                    onRmsLevel(0f)
                    onError(error)
                }

                override fun onResults(results: Bundle?) {
                    onRmsLevel(0f)
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) onResult(text) else onError(SpeechRecognizer.ERROR_NO_MATCH)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) onPartial(text)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
            }
            startListening(intent)
        }
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        onSpeakingDoneCb?.invoke()
    }

    fun speakFluent(
        text: String,
        languageTag: String,
        pitch: Float = 0.88f,
        rate: Float = 1.03f,
        onStart: () -> Unit = {},
        onPulse: (Float) -> Unit = {},
        onDone: () -> Unit = {}
    ) {
        onSpeakingStartCb = onStart
        onSpeakingPulseCb = onPulse
        onSpeakingDoneCb = onDone

        if (!ttsReady) {
            onStart()
            onDone()
            return
        }
        runCatching {
            val targetLocale = Locale.forLanguageTag(languageTag)
            val useLocale = if (containsTamilScript(text)) Locale.forLanguageTag("ta-IN") else targetLocale
            tts?.language = useLocale
            tts?.setPitch(pitch.coerceIn(0.6f, 1.3f))
            tts?.setSpeechRate(rate.coerceIn(0.75f, 1.35f))
            // Prefer highest-quality neural/network voice if installed on device
            val bestVoice = tts?.voices
                ?.filter { it.locale.language.equals(useLocale.language, ignoreCase = true) }
                ?.maxByOrNull { it.quality }
            if (bestVoice != null) tts?.voice = bestVoice

            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "vera_jarvis_${System.currentTimeMillis()}")
        }.onFailure {
            onDone()
        }
    }

    private fun containsTamilScript(text: String): Boolean =
        text.any { it in '\u0B80'..'\u0BFF' }

    fun release() {
        stopListening()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
