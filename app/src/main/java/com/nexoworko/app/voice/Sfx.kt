package com.nexoworko.app.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Sounds are synthesised here, so the app ships no audio files and needs no licences. */
class Sfx(context: Context, /** When off it only vibrates. */ private val audible: () -> Boolean) {
    @Suppress("DEPRECATION")
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    /** Android stops vibration from an app that is not on the screen, unless it is a notice. */
    private val TOUCH = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
    private val main = Handler(Looper.getMainLooper())

    private val fanfare by lazy {
        // Rising arpeggio into a held chord, with a noise crash on the landing.
        val mix = FloatArray((RATE * 2.6).toInt())
        listOf(392.0, 523.25, 659.25, 783.99).forEachIndexed { i, f -> brass(mix, f, i * 0.13, 0.16, 0.30) }
        listOf(523.25, 659.25, 783.99, 1046.5).forEach { brass(mix, it, 0.55, 1.7, 0.20) }
        brass(mix, 130.81, 0.55, 1.7, 0.30)
        crash(mix, 0.55)
        toPcm(mix)
    }
    private val ding by lazy {
        val mix = FloatArray((RATE * 0.45).toInt())
        brass(mix, 880.0, 0.0, 0.12, 0.35)
        brass(mix, 1318.5, 0.1, 0.3, 0.35)
        toPcm(mix)
    }

    fun bigRecord() {
        play(fanfare)
        buzz(longArrayOf(0, 90, 60, 90, 60, 90, 60, 700))
    }

    fun smallRecord() {
        play(ding)
        buzz(longArrayOf(0, 60, 50, 120))
    }

    /** Only felt. Sounds are for achievements. */
    fun restOver() {
        buzz(longArrayOf(0, 400, 150, 400))
    }

    fun tick() = buzz(longArrayOf(0, 35))

    private fun buzz(pattern: LongArray) { runCatching { vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1), TOUCH) } }

    private fun play(pcm: ShortArray) {
        if (!audible()) return
        // Missing sound must never stop a set from being saved.
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            main.postDelayed({ runCatching { track.release() } }, pcm.size * 1000L / RATE + 300)
        }
    }

    private fun brass(out: FloatArray, freq: Double, at: Double, length: Double, gain: Double) {
        val start = (at * RATE).toInt()
        val n = (length * RATE).toInt()
        for (i in 0 until n) {
            if (start + i >= out.size) return
            val t = i.toDouble() / RATE
            val envelope = min(1.0, t / 0.015) * min(1.0, (length - t) / 0.08) * (0.65 + 0.35 * exp(-t * 5))
            var v = 0.0
            for (h in 1..6) v += sin(2 * PI * freq * h * t * (1 + 0.0008 * sin(2 * PI * 5.5 * t))) / h
            out[start + i] += (v * envelope * gain * 0.6).toFloat()
        }
    }

    private fun crash(out: FloatArray, at: Double) {
        val random = Random(7)
        val start = (at * RATE).toInt()
        for (i in start until out.size) {
            out[i] += ((random.nextDouble() * 2 - 1) * 0.35 * exp(-(i - start).toDouble() / RATE * 3.2)).toFloat()
        }
    }

    private fun toPcm(mix: FloatArray): ShortArray {
        val peak = mix.maxOf { kotlin.math.abs(it) }.coerceAtLeast(0.01f)
        return ShortArray(mix.size) { (mix[it] / peak * 0.9f * Short.MAX_VALUE).toInt().toShort() }
    }

    private companion object { const val RATE = 44_100 }
}
