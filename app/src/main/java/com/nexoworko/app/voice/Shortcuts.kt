package com.nexoworko.app.voice

import com.nexoworko.app.data.CommandAction
import com.nexoworko.app.data.CustomCommand
import com.nexoworko.app.data.Target
import java.text.Normalizer

/**
 * Finds the user's own commands in what was said. The whole phrase must match, so "bp" never fires in the middle of
 * another sentence. Only numbers may follow it: "bp 80 8" with "bp" meaning "bench press" becomes "bench press 80 8".
 */
object Shortcuts {
    /** [text] is the full sentence, or null when the command is an action. */
    data class Match(val command: CustomCommand, val text: String?)

    private val HOLE = Regex("\\{([a-z]+)\\}")
    private val UNIT_OF = mapOf("kg" to "weight", "lb" to "weight", "rep" to "reps", "set" to "sets", "sec" to "seconds", "min" to "seconds")
    private val GLUE = setOf("x", "for", "at", "with", "and", "of", "a", "point")

    private fun fold(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .replace("æ", "ae").replace("ø", "o").replace("ß", "ss")

    /** The words that count when phrases are compared. */
    fun words(text: String): List<String> = CommandParser.normalize(fold(text))

    private fun number(w: String) = w.toDoubleOrNull() != null
    private fun tail(w: String) = number(w) || w in UNIT_OF || w in GLUE

    fun find(text: String, commands: List<CustomCommand>, norwegian: Boolean = false): Match? {
        val said = words(text)
        if (said.isEmpty()) return null
        return commands.asSequence().filter { it.enabled }
            .flatMap { c -> c.phraseList.map { c to words(it).joinToString("") } }
            .filter { it.second.isNotEmpty() }
            .sortedByDescending { it.second.length }
            .firstNotNullOfOrNull { (c, phrase) ->
                // Compared without spaces, because "bp" is often heard as "b p".
                val end = (1..said.size).firstOrNull { said.take(it).joinToString("") == phrase } ?: return@firstNotNullOfOrNull null
                val rest = said.drop(end).let { r -> if (norwegian && r.isNotEmpty()) CommandParser.normalize(Norwegian.toEnglish(r.joinToString(" "))) else r }
                when {
                    c.kind != null -> if (rest.isEmpty()) Match(c, null) else null
                    rest.isEmpty() -> Match(c, fill(c.sentence, rest))
                    rest.none(::number) || !rest.all(::tail) -> null
                    HOLE.containsMatchIn(c.sentence) -> fill(c.sentence, rest)?.let { Match(c, it) }
                    // A sentence with its own numbers is complete, so more of them would only confuse it.
                    c.sentence.any(Char::isDigit) -> null
                    else -> Match(c, c.sentence.trim() + " " + rest.joinToString(" "))
                }
            }
    }

    /** Puts spoken numbers into {weight} and {reps}. Null when there are more numbers than places. */
    private fun fill(sentence: String, rest: List<String>): String? {
        val holes = HOLE.findAll(sentence).map { it.groupValues[1] }.toList()
        if (holes.isEmpty()) return sentence.trim()
        val given = rest.mapIndexedNotNull { i, w -> if (number(w)) w to rest.getOrNull(i + 1)?.takeIf { it in UNIT_OF } else null }.toMutableList()
        if (given.size > holes.size) return null
        val values = arrayOfNulls<Pair<String, String?>>(holes.size)
        // "8 reps 80 kilos" goes to the right places; bare numbers take what is left, in order.
        holes.forEachIndexed { i, h -> given.firstOrNull { UNIT_OF[it.second] == h }?.let { values[i] = it; given.remove(it) } }
        if (given.any { it.second != null }) return null
        holes.indices.filter { values[it] == null }.zip(given.toList()).forEach { (i, v) -> values[i] = v }

        var n = 0
        // A unit written after the place gives way to the one that was said, and disappears with an empty place.
        return Regex(HOLE.pattern + "(\\s*(kg|kgs|kilos?|kilograms?|lbs?|pounds?|reps?|sets?|seconds?|minutes?)\\b)?").replace(sentence) { m ->
            val v = values[n++]
            when {
                v == null -> ""
                v.second != null -> "${v.first} ${v.second}"
                else -> v.first + m.groupValues[2]
            }
        }.replace(Regex("\\s+"), " ").trim()
    }

    /** The action as a command the app already knows. Null when it needs an exercise and none is chosen. */
    fun action(c: CustomCommand, exerciseId: String?): Command? = when (c.kind) {
        CommandAction.REST -> Command.Rest(c.arg.toIntOrNull()?.coerceIn(5, 3600) ?: 90)
        CommandAction.SKIP_REST -> Command.SkipRest
        CommandAction.SAME -> Command.Same
        CommandAction.UNDO -> Command.Undo
        CommandAction.EXERCISE -> Command.Select(c.arg)
        CommandAction.NEXT -> Command.Next
        CommandAction.PLAN -> Command.UsePlan(c.arg)
        CommandAction.LAST -> (c.arg.ifEmpty { exerciseId })?.let(Command::AskLast)
        CommandAction.BEST -> (c.arg.ifEmpty { exerciseId })?.let(Command::AskBest)
        CommandAction.FASTED -> Command.Fasted(true)
        CommandAction.NOT_FASTED -> Command.Fasted(false)
        CommandAction.START_FAST -> Command.Fast(true)
        CommandAction.STOP_FAST -> Command.Fast(false)
        CommandAction.END_SUPERSET -> Command.EndSuperset
        CommandAction.BUTTONS -> Command.Buttons
        CommandAction.OPEN -> Target.entries.firstOrNull { it.name == c.arg }?.let(Command::Open)
        CommandAction.FINISH -> Command.Finish
        null -> Command.Unclear
    }

    /** "bp 80 8" was not understood: only "bp" is worth teaching. */
    fun teachable(heard: String): String = heard.trim().split(Regex("\\s+"))
        .dropLastWhile { w -> words(w).let { it.isEmpty() || it.all(::tail) } }.joinToString(" ").take(MAX_PHRASE)

    /** Why these phrases cannot be saved, or null. */
    fun problem(phrases: List<String>, id: Long, all: List<CustomCommand>): String? {
        val mine = phrases.map { it to words(it) }
        mine.firstOrNull { (_, w) -> w.none { !tail(it) } }?.let { return "\"${it.first}\" needs at least one word" }
        val keys = mine.associate { (p, w) -> w.joinToString("") to p }
        for (c in all) if (c.id != id) c.phraseList.firstOrNull { words(it).joinToString("") in keys }?.let { return "\"$it\" is already one of your commands" }
        return null
    }

    const val MAX_PHRASE = 60

    /** Ready to change and save. */
    val examples = listOf(
        CustomCommand(phrases = "bp", sentence = "bench press {weight} {reps} reps"),
        CustomCommand(phrases = "water break", action = CommandAction.REST.name, arg = "120"),
        CustomCommand(phrases = "that's it for today", action = CommandAction.FINISH.name),
    )
}
