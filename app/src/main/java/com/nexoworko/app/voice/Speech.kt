package com.nexoworko.app.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.nexoworko.app.ai.AiSpeech
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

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
class Speaker(context: Context, private val ai: AiSpeech, private val scope: CoroutineScope) {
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
            override fun onDone(id: String?) { end(id) }
            override fun onStop(id: String?, interrupted: Boolean) { end(id) }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { end(id) }
        })
        ready = true
    }

    @Volatile private var last = ""
    private var count = 0

    /** While a job runs, it holds the music down itself. A late word about an older sentence changes nothing. */
    private fun end(id: String?) { if (id == last) ended?.complete(Unit) ?: audio.abandonAudioFocusRequest(focus) }

    private var dressed: Triple<Persona, Int, Boolean>? = null

    /** Voices on the phone itself, so they also work without network. */
    private fun suited(p: Persona, norwegian: Boolean = false): List<Voice> {
        val all = runCatching { tts.voices }.getOrNull().orEmpty()
            .filter { it.locale.language in (if (norwegian) NORWEGIAN else ENGLISH) && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }.associateBy { it.name }
        return Voices.suited(p, all.keys).map(all::getValue)
    }

    fun choices(p: Persona): Int = if (ready) suited(p).size else 0

    /** Whether the phone can read Norwegian by itself. */
    val norwegian: Boolean get() = ready && runCatching { tts.isLanguageAvailable(BOKMAL) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)

    private fun dress(p: Persona, turn: Int, norwegian: Boolean) {
        val dress = Triple(p, turn, norwegian)
        if (dressed == dress) return
        val fits = suited(p, norwegian)
        if (fits.isEmpty()) tts.language = if (norwegian) BOKMAL else Locale.US else tts.voice = fits[turn.mod(fits.size)]
        // Without a man on the phone, the usual voice is lowered instead.
        tts.setPitch(if (fits.isEmpty() && !p.female) p.pitch * 0.75f else p.pitch)
        tts.setSpeechRate(p.rate)
        dressed = dress
    }

    private var job: Job? = null
    @Volatile private var ended: CompletableDeferred<Unit>? = null
    private var player: MediaPlayer? = null

    /**
     * Reads [parts] one after the other with an AI voice, and with the phone's own when that is off or too slow.
     * They are kept apart because numbers and remarks return in new pairs, and each is only fetched once.
     */
    fun say(parts: List<String>, persona: Persona, turn: Int, useAi: Boolean, plain: Boolean = false, patienceMs: Long = 4_000) {
        stop()
        val voice = voice(persona, turn)
        val tone = if (plain) "" else AiSpeech.tone(persona)
        if (!useAi || parts.none { ai.within(it, voice, tone) }) { sayOnPhone(parts, persona, turn); return }
        job = scope.launch {
            // Goes on after the wait, so the sentence is there the next time.
            val files = parts.map { scope.async { ai.fetch(it, voice, tone) } }
            withTimeoutOrNull(patienceMs) { files.awaitAll() }
            // Each part on its own: a number that is missing does not take the good voice from the remark after it.
            val got = files.map { if (it.isCompleted) it.await() else null }
            audio.requestAudioFocus(focus)
            try {
                parts.forEachIndexed { i, text -> if (got[i]?.let { play(it) } != true) phone(text, persona, turn) }
            } finally {
                audio.abandonAudioFocusRequest(focus)
            }
        }
    }

    private fun voice(p: Persona, turn: Int) = AiSpeech.voices(p).let { it[turn.mod(it.size)] }

    /** Whether the AI voice of [p] can read [text] now, so that what sounds good can be said first. */
    fun natural(text: String, p: Persona, turn: Int) = ai.within(text, voice(p, turn), AiSpeech.tone(p))

    /** Returns when the phone has read [text]. */
    private suspend fun phone(text: String, persona: Persona, turn: Int) {
        val end = CompletableDeferred<Unit>()
        ended = end
        if (!sayOnPhone(listOf(text), persona, turn)) return
        // A voice that never reports back must not hold up the rest.
        withTimeoutOrNull(5_000L + text.length * 150L) { end.await() }
    }

    /** False when the file could not be played. */
    private suspend fun play(file: File): Boolean {
        val p = MediaPlayer()
        player = p
        return try {
            suspendCancellableCoroutine { c ->
                p.setAudioAttributes(attributes)
                p.setOnCompletionListener { if (c.isActive) c.resume(true) }
                p.setOnErrorListener { _, _, _ -> if (c.isActive) c.resume(false); true }
                val started = runCatching { p.setDataSource(file.path); p.prepare(); p.start() }.isSuccess
                if (!started) { file.delete(); if (c.isActive) c.resume(false) }
            }
        } finally {
            p.release()
            if (player === p) player = null
        }
    }

    private fun sayOnPhone(parts: List<String>, persona: Persona, turn: Int): Boolean {
        if (!ready || parts.isEmpty()) return false
        audio.requestAudioFocus(focus)
        // The numbers are in English, and what comes after them may be Norwegian.
        val runs = mutableListOf<Pair<Boolean, String>>()
        for (p in parts) {
            val no = persona.honest && Honest.norwegian(p) && norwegian
            if (runs.lastOrNull()?.first == no) runs += runs.removeAt(runs.lastIndex).let { no to "${it.second} $p" } else runs += no to p
        }
        last = "nexoworko${++count}"
        runs.forEachIndexed { i, (no, text) ->
            dress(persona, turn, no)
            tts.speak(text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, if (i == runs.lastIndex) last else "part")
        }
        return true
    }

    private companion object {
        val BOKMAL: Locale = Locale.forLanguageTag("nb-NO")
        val ENGLISH = setOf("en")
        val NORWEGIAN = setOf("nb", "no")
    }

    /** Also true while an AI voice is on its way. */
    val speaking get() = job?.isActive == true || ready && tts.isSpeaking

    fun stop() {
        job?.cancel()
        ended = null
        if (ready) tts.stop()
    }

    fun shutdown() { job?.cancel(); runCatching { tts.shutdown() } }
}
