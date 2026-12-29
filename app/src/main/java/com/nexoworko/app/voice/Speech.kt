package com.nexoworko.app.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

/** Wraps Android speech recognition. Call from the main thread only. */
class VoiceInput(private val context: Context) {

    interface Listener {
        fun onPartial(text: String)
        /** Alternatives, most likely first. */
        fun onHeard(alternatives: List<String>)
        /**
         * [retrying] is true when listening has already started again without network.
         * [silence] is true when nothing usable was said, as opposed to a real failure.
         */
        fun onProblem(message: String, retrying: Boolean, silence: Boolean = false)
    }

    private var recognizer: SpeechRecognizer? = null

    fun start(languageTag: String, listener: Listener, offline: Boolean = false) {
        cancel()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            listener.onProblem("Speech recognition is missing. Install or enable the Google app.", false)
            return
        }
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            private fun texts(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
            // A late callback from a recognizer that was replaced must not touch the new one.
            private val live get() = recognizer === r

            override fun onPartialResults(partial: Bundle?) { if (live) texts(partial).firstOrNull()?.let(listener::onPartial) }

            override fun onResults(results: Bundle?) {
                if (!live) return
                cancel()
                val heard = texts(results)
                if (heard.isEmpty()) listener.onProblem("I didn't catch that", false, silence = true) else listener.onHeard(heard)
            }

            override fun onError(error: Int) {
                if (!live) return
                cancel()
                val network = error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_SERVER
                if (network && !offline) {
                    listener.onProblem("No network. Say it again", true)
                    start(languageTag, listener, offline = true)
                    return
                }
                listener.onProblem(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "I need microphone access"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone is busy. Try again"
                        else -> if (offline) "Offline speech isn't downloaded. Use the buttons" else "Voice failed. Use the buttons"
                    },
                    false,
                    silence = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                )
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, offline)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName),
        )
    }

    /** Ends the recording early and keeps what was said. */
    fun finish() { recognizer?.stopListening() }

    fun cancel() {
        recognizer?.let { r ->
            recognizer = null
            runCatching { r.cancel() }
            runCatching { r.destroy() }
        }
    }
}

/** Reads short confirmations aloud in English and lowers any music while talking. */
class Speaker(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status -> onInit(status) }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.language = Locale.US
        tts.setAudioAttributes(attributes)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { audio.abandonAudioFocusRequest(focus) }
            override fun onStop(id: String?, interrupted: Boolean) { audio.abandonAudioFocusRequest(focus) }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { audio.abandonAudioFocusRequest(focus) }
        })
        ready = true
    }

    private var dressed: Pair<Persona, Int>? = null

    /** Voices on the phone itself, so they also work without network. */
    private fun suited(p: Persona): List<Voice> {
        val all = runCatching { tts.voices }.getOrNull().orEmpty()
            .filter { it.locale.language == "en" && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }.associateBy { it.name }
        return Voices.suited(p, all.keys).map(all::getValue)
    }

    fun choices(p: Persona): Int = if (ready) suited(p).size else 0

    private fun dress(p: Persona, turn: Int) {
        if (dressed == p to turn) return
        val fits = suited(p)
        if (fits.isEmpty()) tts.language = Locale.US else tts.voice = fits[turn.mod(fits.size)]
        // Without a man on the phone, the usual voice is lowered instead.
        tts.setPitch(if (fits.isEmpty() && !p.female) p.pitch * 0.75f else p.pitch)
        tts.setSpeechRate(p.rate)
        dressed = p to turn
    }

    fun say(text: String, persona: Persona, turn: Int) {
        if (!ready) return
        dress(persona, turn)
        audio.requestAudioFocus(focus)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nexoworko")
    }

    val speaking get() = ready && tts.isSpeaking

    fun stop() { if (ready) tts.stop() }

    fun shutdown() { runCatching { tts.shutdown() } }
}
