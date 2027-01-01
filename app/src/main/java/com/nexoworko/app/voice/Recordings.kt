package com.nexoworko.app.voice

import android.content.res.AssetFileDescriptor
import android.content.res.AssetManager
import com.nexoworko.app.ai.Manual
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.trim
import java.io.IOException
import java.security.MessageDigest

/**
 * All voices with a character, and the coach, come with the app as sound files, so they need no network, key or quota. They were made from written descriptions, and are
 * nobody's real voice. What the app says with them is put together from [units]: whole remarks, and small pieces such as "80 kilos" and "8 reps".
 * tools/voices records what is missing after a change here.
 */
class Recordings(private val assets: AssetManager) {
    private val files: Map<Persona, Set<String>> by lazy {
        Persona.entries.filter { it.recorded }.associateWith { p -> runCatching { assets.list(folder(p)) }.getOrNull().orEmpty().mapTo(HashSet()) { it.removeSuffix(END) } }
    }

    /** The files that together say [text], or null when a piece of it is missing. */
    fun find(p: Persona, text: String): List<String>? {
        val have = files[p]?.takeIf { it.isNotEmpty() } ?: return null
        return split(text) { key(it) in have }?.map { "${folder(p)}/${key(it)}$END" }
    }

    /** Null when the file cannot be read. */
    fun open(path: String): AssetFileDescriptor? = try { assets.openFd(path) } catch (_: IOException) { null }

    companion object {
        const val END = ".ogg"
        fun folder(p: Persona) = "voice/${p.name.lowercase()}"

        private fun plain(text: String) = text.trim().trimEnd('.', ',', ':').lowercase()

        /** The name of the file with [text]. A full stop or a comma at the end makes no difference. */
        fun key(text: String): String = MessageDigest.getInstance("SHA-256").digest(plain(text).toByteArray()).joinToString("") { "%02x".format(it) }.take(12)

        private val BORDER = Regex("(?<=[.,:!?])\\s+")

        /** [text] in as few pieces as possible that all are [known], or null. */
        fun split(text: String, known: (String) -> Boolean): List<String>? {
            val words = text.trim().split(BORDER)
            val out = mutableListOf<String>()
            var i = 0
            while (i < words.size) {
                val end = (words.size downTo i + 1).firstOrNull { known(words.subList(i, it).joinToString(" ")) } ?: return null
                out += words.subList(i, end).joinToString(" ")
                i = end
            }
            return out
        }

        private fun range(from: Int, to: Int, step: Int = 1) = (from..to step step).toList()
        private val REPS = range(1, 50) + range(55, 100, 5)
        private val KILOS = ((range(1, 200) + range(205, 300, 5)).map { it.toDouble() } + range(0, 100).map { it + 0.5 } + range(102, 197, 5).map { it + 0.5 }).sorted()
        private val POUNDS = (range(1, 50) + range(55, 600, 5)).map { it.toDouble() }

        /** What the app itself says around the numbers. */
        private val PHRASES = listOf(
            "Workout saved.", "New personal record!", "Rep record!", "That was everything on the plan.", "Removed the last set.", "Corrected.", "Logged.", "Next:", "Last time:", "Superset:", "Superset ended.",
            "Nothing to repeat yet.", "That was the last one. Finish when ready.", "Got it.", "Pick an exercise first.", "Everything is saved already.", "Goal set.", "Goal removed.", "There was no goal.",
            "You have already done that. Aim higher!", "I saved that for later.", "Didn't get that.", "Fasted session.", "Not fasted.", "There is no set to correct.", "Log something first.",
        )

        /** The pieces of a remark with a number in it, such as "{days} days. Look who's back." */
        private fun pieces(line: String): List<String> {
            if ('{' !in line) return listOf(line)
            val out = mutableListOf<String>()
            val plain = mutableListOf<String>()
            fun flush() { if (plain.isNotEmpty()) out += plain.joinToString(" "); plain.clear() }
            for (s in line.split(BORDER)) {
                if ('{' !in s) { plain += s; continue }
                flush()
                if ("{reps}" in s) for (n in 2..30) out += s.replace("{reps}", "$n")
                if ("{days}" in s) for (n in 2..90) out += s.replace("{days}", "$n")
            }
            flush()
            return out
        }

        /** Everything that [p] has a recording of, each once. */
        fun units(p: Persona): List<String> {
            if (!p.recorded) return emptyList()
            val all = if (p == Persona.COACH) CoachLines.entries.flatMap { it.lines } + Manual.topics.map { it.text }
            else (if (p.honest) Moment.entries.flatMap { m -> Honest.lines(p, m)!!.let { it.hard + it.kind } }.flatMap(::pieces) + Topic.entries.flatMap { Honest.talk(p, it).orEmpty() }
                else Moment.entries.flatMap(p::lines) + Topic.entries.flatMap { PepTalk.lines(p, it) }) + PHRASES +
                KILOS.map { "${it.trim()} kilos," } + POUNDS.map { "${it.trim()} pounds," } + "1 rep." + (REPS - 1).map { "$it reps." } + REPS.map { "times $it." } + (2..12).map { "$it sets," } +
                SetType.entries.map { "${it.label.lowercase()}." } + Catalog.builtIn.map { "${it.name}." }
            return all.distinctBy(::key)
        }
    }
}
