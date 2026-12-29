package com.nexoworko.app.voice

import com.nexoworko.app.ai.Coach
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Target

data class ParsedSet(
    val exerciseId: String,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val seconds: Int = 0,
    val distanceKm: Double = 0.0,
    val warmup: Boolean = false,
)

sealed interface Command {
    data class Log(val sets: List<ParsedSet>) : Command
    /** The user named an exercise and nothing else. */
    data class Select(val exerciseId: String) : Command
    /** Only half a set was given; keep it and ask for the rest. */
    data class Draft(val exerciseId: String, val weightKg: Double?, val reps: Int?) : Command
    data class AskLast(val exerciseId: String) : Command
    /** How the exercise is done. */
    data class HowTo(val exerciseId: String) : Command
    data class AskBest(val exerciseId: String) : Command
    data class Fasted(val on: Boolean) : Command
    data class Rest(val seconds: Int) : Command
    /** The rest to use after this exercise from now on. */
    data class RestAlways(val seconds: Int) : Command
    data class Superset(val first: String, val second: String) : Command
    data object EndSuperset : Command
    /** Something hurts. [exerciseId] is the exercise that was blamed, if any. */
    data class Pain(val text: String, val exerciseId: String? = null) : Command
    data class PainGone(val text: String) : Command
    data class BodyWeight(val kg: Double) : Command
    /** [target] holds the numbers to reach; reps are 1 when only a weight was said. */
    data class SetGoal(val target: ParsedSet) : Command
    data class AskGoal(val exerciseId: String) : Command
    data class DropGoal(val exerciseId: String) : Command
    /** A wish for a plan or advice. The words go to the AI coach. */
    data object Coach : Command
    data object Same : Command
    data object Undo : Command
    data object Next : Command
    data object Finish : Command
    data object SkipRest : Command
    /** An own command that needs an exercise while none is chosen. */
    data object Missing : Command
    data object Buttons : Command
    data class UsePlan(val planId: String) : Command
    data class Open(val target: Target) : Command
    /** Not understood with confidence. The text goes on to the AI. */
    data object Unclear : Command
}

/**
 * What may be acted on when the microphone opened by itself. Unclear speech is probably somebody else, and
 * "I'm done" after a set must not end the workout.
 */
val Command.safeHandsFree: Boolean
    get() = this !is Command.Unclear && this !is Command.Coach && this !is Command.Finish

/** Hands-free listening is over once the set is in or a new rest has started. */
val Command.endsHandsFree: Boolean
    get() = this is Command.Log || this is Command.Same || this is Command.Rest

/** What "80 for 8" refers to when no exercise is named. */
data class ParseContext(
    val exerciseId: String? = null,
    val weightKg: Double? = null,
    val reps: Int? = null,
)

/**
 * Turns everyday gym phrases into commands without any network.
 * It prefers [Command.Unclear] to a guess: a wrong entry in the log is worse than a second try.
 */
class CommandParser(exercises: List<Exercise>, private val norwegian: Boolean = false, private val pounds: Boolean = false) {

    private val byId = exercises.associateBy { it.id }
    private val phrases: List<Pair<List<String>, Exercise>> = exercises
        .flatMap { e -> (listOf(e.name) + e.aliases).map { stemAll(normalize(it)) to e } }
        .filter { it.first.isNotEmpty() }
        .distinctBy { it.first }
        .sortedByDescending { it.first.size }

    fun parse(text: String, ctx: ParseContext = ParseContext()): Command = coached(text) ?: parse(read(text), ctx)

    private fun coached(text: String): Command? =
        if (Coach.opensWeek(text)) Command.Open(Target.WEEK) else if (Coach.opensBody(text)) Command.Open(Target.BODY) else if (Coach.opensKit(text)) Command.Open(Target.KIT) else if (Coach.wanted(text)) Command.Coach else howTo(text)

    private fun howTo(text: String): Command? {
        val said = text.lowercase()
        if (!HOW.containsMatchIn(said) || NOT_HOW.containsMatchIn(said) || said.any(Char::isDigit)) return null
        return matchExercise(stemAll(read(text)))?.let { Command.HowTo(it.first.id) }
    }

    /** Something that hurts, said in a few words. */
    fun pain(text: String): Command.Pain? = Coach.statements(text).firstNotNullOfOrNull { control(read(it), ParseContext()) as? Command.Pain }

    /** For a sentence the user has written: in the voice language, or in English as everywhere else in the app. */
    fun parseWritten(text: String, ctx: ParseContext = ParseContext()): Command =
        coached(text) ?: parse(normalize(text), ctx).takeIf { it != Command.Unclear } ?: parse(text, ctx)

    private fun parse(words: List<String>, ctx: ParseContext): Command {
        if (words.isEmpty()) return Command.Unclear
        control(words, ctx)?.let { return it }

        val sets = mutableListOf<ParsedSet>()
        var current = ctx
        var last: Command = Command.Unclear
        for (part in splitClauses(words)) {
            val r = clause(part, current)
            when (r) {
                is Command.Log -> {
                    sets += r.sets
                    current = r.sets.last().let { ParseContext(it.exerciseId, it.weightKg, it.reps) }
                }
                is Command.Select -> current = ParseContext(r.exerciseId)
                is Command.Draft -> current = ParseContext(r.exerciseId, r.weightKg, r.reps)
                else -> return Command.Unclear
            }
            last = r
        }
        return when {
            sets.isEmpty() -> last
            last is Command.Log -> Command.Log(sets)
            else -> Command.Unclear
        }
    }

    /** Finds an exercise by name for the search box, best match first. */
    fun findExercise(text: String): Exercise? = matchExercise(stemAll(read(text)))?.first

    private fun read(text: String) = normalize(if (norwegian) Norwegian.toEnglish(text) else text)

    private fun control(w: List<String>, ctx: ParseContext): Command? {
        val s = w.joinToString(" ")
        if (w.any { it in GOAL }) return goal(w, ctx)
        if ("superset" in w) {
            if (w.any { it in setOf("stop", "end", "no", "finish", "cancel", "done") }) return Command.EndSuperset
            val first = matchExercise(stemAll(w)) ?: return Command.Unclear
            val second = matchExercise(stemAll(w).filterIndexed { i, _ -> i !in first.second })
            val pair = if (second == null) listOfNotNull(ctx.exerciseId, first.first.id)
            else listOf(first, second).let { if (second.second.first < first.second.first) it.reversed() else it }.map { it.first.id }
            return if (pair.size == 2 && pair[0] != pair[1]) Command.Superset(pair[0], pair[1]) else Command.Unclear
        }
        if (w.size <= 10 && w.any { it in PAIN || it in PAIN_OVER } && w.any { it in Injuries.words } && w.none { it.toDoubleOrNull() != null }) {
            return if (w.any { it in PAIN_GONE || it in PAIN_OVER }) Command.PainGone(s)
            else Command.Pain(w.dropWhile { it in setOf("my", "the", "i", "have", "got", "a") }.joinToString(" ").replaceFirstChar(Char::uppercase), matchExercise(stemAll(w))?.first?.id)
        }
        Regex("(?:(?:my )?bodyweight|my weight|i weigh(?: in at)?)(?: is| today| now| at)* (\\d+(?:\\.\\d+)?)(?: (kg|lb))?(?: today| now)?").matchEntire(s)?.let {
            val kg = it.groupValues[1].toDouble() * if (it.groupValues[2] == "lb" || (it.groupValues[2].isEmpty() && pounds)) LB else 1.0
            return if (kg in 30.0..300.0) Command.BodyWeight(Math.round(kg * 100) / 100.0) else Command.Unclear
        }
        Regex("always rest(?: for)? (\\d+)(?: (sec|min))?").matchEntire(s)?.let {
            return Command.RestAlways(it.groupValues[1].toInt().let { n -> if (it.groupValues[2] == "min") n * 60 else n }.coerceIn(10, 900))
        }
        if (s.matches(Regex("help( me)?|what can i (say|do)|what do you understand|show commands"))) return Command.Open(Target.GUIDE)
        if (s.matches(Regex("(show |open )?my commands"))) return Command.Open(Target.COMMANDS)
        val question = w.first() in setOf("what", "whats", "how", "when", "show", "tell")
        if (question) {
            val exercise = matchExercise(stemAll(w))?.first?.id ?: ctx.exerciseId ?: return Command.Unclear
            return when {
                w.any { it in setOf("last", "previous", "time") } -> Command.AskLast(exercise)
                w.any { it in setOf("best", "record", "pr", "pb", "max", "heaviest", "personal") } -> Command.AskBest(exercise)
                else -> Command.Unclear
            }
        }
        return when {
            s.matches(Regex("(please )?(undo|delete|remove|scratch|cancel)( (that|it|last|the last one|last one|last set|the last set|that set))?")) -> Command.Undo
            s.matches(Regex("(same|again|repeat|same again|same as last|same as last time|same as before|same thing|same weight|one more|another one|another set|same set|do it again|repeat that|and again)( please)?")) -> Command.Same
            s.matches(Regex("(next|next exercise|skip|move on)")) -> Command.Next
            s.matches(Regex("(finish|finished|end|stop|complete)( the| my)? (workout|session|training)|(i am|im) done|workout (done|finished|complete)")) -> Command.Finish
            s.matches(Regex("(not|no longer|un) ?fasted( today)?|(i am|im) not (fasted|fasting)( today)?|i (have )?(ate|eaten)( today)?")) -> Command.Fasted(false)
            s.matches(Regex("(i am |im )?(fasted|fasting)( today| session| training| workout)?")) -> Command.Fasted(true)
            else -> Regex("(?:start )?rest(?: for| timer)?(?: for)? (\\d+)(?: (sec|min))?").matchEntire(s)?.let {
                val n = it.groupValues[1].toInt()
                Command.Rest(if (it.groupValues[2] == "min") n * 60 else n)
            }
        }
    }

    /** "My goal is 100 kilos in bench press". Numbers set it, a question or nothing more reads it. */
    private fun goal(w: List<String>, ctx: ParseContext): Command {
        val exercise = matchExercise(stemAll(w))?.first?.id ?: ctx.exerciseId ?: return Command.Unclear
        if (w.none { it.toDoubleOrNull() != null }) {
            return if (w.any { it in setOf("remove", "delete", "undo", "cancel", "drop", "clear", "forget", "no") }) Command.DropGoal(exercise) else Command.AskGoal(exercise)
        }
        // "Goal for squat" is not "for 5 reps".
        val rest = w.filterIndexed { i, x -> x !in GOAL && x !in setOf("is", "new", "reach", "want", "make", "er") && !(x == "for" && w.getOrNull(i - 1) in GOAL) }
        // Without the last weight and reps, so nothing is filled in that was not said.
        return when (val c = clause(rest, ParseContext(ctx.exerciseId))) {
            is Command.Log -> c.sets.distinct().singleOrNull()?.takeIf {
                // "5 km in 25 minutes" means at most, which a goal here cannot say.
                !it.warmup && !(it.distanceKm > 0 && it.seconds > 0)
            }?.let(Command::SetGoal)
            is Command.Draft -> c.weightKg?.takeIf { it > 0 }?.let { Command.SetGoal(ParsedSet(c.exerciseId, it, 1)) }
            else -> null
        } ?: Command.Unclear
    }

    private fun splitClauses(words: List<String>): List<List<String>> {
        val out = mutableListOf(mutableListOf<String>())
        for (w in words) if (w == "then") out += mutableListOf<String>() else out.last() += w
        return out.map { c -> c.dropWhile { it == "and" }.dropLastWhile { it == "and" } }.filter { it.isNotEmpty() }
    }

    private fun matchExercise(stems: List<String>): Pair<Exercise, IntRange>? {
        for ((phrase, exercise) in phrases) {
            if (phrase.size > stems.size) continue
            for (i in 0..stems.size - phrase.size) {
                if (stems.subList(i, i + phrase.size) == phrase) return exercise to (i until i + phrase.size)
            }
        }
        return null
    }

    private enum class Unit { NONE, KG, REPS, SETS, SEC, KM }
    private data class Qty(val value: Double, val unit: Unit, val prep: String?, val nextPrep: String?)

    private fun clause(words: List<String>, ctx: ParseContext): Command {
        val match = matchExercise(stemAll(words))
        val rest = if (match == null) words else words.filterIndexed { i, _ -> i !in match.second }
        val exerciseId = match?.first?.id ?: ctx.exerciseId
        val exercise = exerciseId?.let(byId::get) ?: return Command.Unclear
        // A second exercise in the same clause, or words nobody recognises, means this is not a plain set.
        if (match != null && matchExercise(stemAll(rest)) != null) return Command.Unclear

        val warmup = rest.any { it == "warmup" }
        val quantities = mutableListOf<Qty>()
        val unknown = mutableListOf<String>()
        var prep: String? = null
        var i = 0
        while (i < rest.size) {
            val w = rest[i]
            val n = w.toDoubleOrNull()
            if (n != null) {
                var value: Double = n
                var unit = Unit.NONE
                val u = rest.getOrNull(i + 1)
                UNITS[u]?.let { (target, scale) -> unit = target; value = n * scale; i++ }
                quantities += Qty(value, unit, prep, rest.getOrNull(i + 1))
                prep = null
            } else {
                if (w in PREPOSITIONS) prep = w
                else if (w !in FILLER) unknown += w
            }
            i++
        }
        if (unknown.isNotEmpty()) return Command.Unclear
        if (quantities.isEmpty()) return if (match != null) Command.Select(exercise.id) else Command.Unclear

        return if (exercise.kind == Kind.CARDIO || exercise.kind == Kind.TIMED) timed(exercise, quantities, warmup)
        else weighted(exercise, quantities, warmup, if (match == null || exercise.id == ctx.exerciseId) ctx else ParseContext())
    }

    private fun timed(e: Exercise, q: List<Qty>, warmup: Boolean): Command {
        val seconds = q.filter { it.unit == Unit.SEC }.sumOf { it.value }.toInt()
        val km = q.firstOrNull { it.unit == Unit.KM }?.value ?: 0.0
        val kg = q.firstOrNull { it.unit == Unit.KG }?.value ?: 0.0
        val sets = (q.firstOrNull { it.unit == Unit.SETS }?.value ?: 1.0).toInt()
        if (q.any { it.unit == Unit.REPS || it.unit == Unit.NONE } || (seconds == 0 && km == 0.0)) return Command.Unclear
        if (seconds > 24 * 3600 || km > 500 || kg > MAX_KG || sets !in 1..MAX_SETS) return Command.Unclear
        return Command.Log(List(sets) { ParsedSet(e.id, kg, seconds = seconds, distanceKm = km, warmup = warmup) })
    }

    private class Group(var weight: Double? = null, var inherited: Boolean = false, var reps: Double? = null, var sets: Double? = null)

    private fun weighted(e: Exercise, q: List<Qty>, warmup: Boolean, ctx: ParseContext): Command {
        val groups = mutableListOf(Group())
        val explicitWeight = q.any { it.unit == Unit.KG || (it.unit == Unit.NONE && it.prep in WEIGHT_PREPS) }

        fun weight(v: Double) {
            var g = groups.last()
            if (g.weight != null && !g.inherited) {
                if (g.reps == null) throw Ambiguous()
                g = Group().also { groups += it }
            }
            g.weight = v
            g.inherited = false
        }

        fun reps(v: Double) {
            var g = groups.last()
            if (g.reps != null) {
                g = Group(weight = g.weight, inherited = true).also { groups += it }
            }
            g.reps = v
        }

        fun sets(v: Double) {
            var g = groups.last()
            if (g.sets != null) g = Group().also { groups += it }
            g.sets = v
        }

        try {
            q.forEachIndexed { index, it ->
                val previous = q.getOrNull(index - 1)
                when (it.unit) {
                    Unit.KG -> weight(it.value)
                    Unit.REPS -> reps(it.value)
                    Unit.SETS -> sets(it.value)
                    Unit.SEC, Unit.KM -> throw Ambiguous()
                    Unit.NONE -> when {
                        it.prep in WEIGHT_PREPS -> weight(bare(it.value))
                        // "80 kg x 8 x 3"
                        it.prep == "x" && groups.last().reps != null && previous?.prep in REP_PREPS -> sets(it.value)
                        it.prep in REP_PREPS -> reps(it.value)
                        // "3 x 8 at 80" or "3 x 10" as opposed to "80 x 8"
                        it.nextPrep == "x" && it.value <= MAX_SETS && (explicitWeight || it.value <= 6) -> sets(it.value)
                        it.nextPrep in REP_PREPS -> weight(bare(it.value))
                        groups.last().weight == null && ctx.weightKg != null && q.size == 1 && it.value <= 30 -> reps(it.value)
                        groups.last().weight == null && e.kind == Kind.BODYWEIGHT && q.size == 1 -> reps(it.value)
                        groups.last().weight == null -> weight(bare(it.value))
                        else -> reps(it.value)
                    }
                }
            }
        } catch (_: Ambiguous) {
            return Command.Unclear
        }

        val bodyweight = e.kind == Kind.BODYWEIGHT
        val out = mutableListOf<ParsedSet>()
        for (g in groups) {
            val weight = g.weight ?: if (bodyweight) 0.0 else ctx.weightKg
            val reps = g.reps ?: ctx.reps?.takeIf { groups.size == 1 && ctx.weightKg == null }?.toDouble()
            if (weight == null || reps == null) {
                val onlyOne = groups.size == 1 && g.sets == null
                return if (onlyOne && plausible(weight, reps)) Command.Draft(e.id, weight, reps?.toInt()) else Command.Unclear
            }
            val sets = (g.sets ?: 1.0).toInt()
            if (!plausible(weight, reps) || sets !in 1..MAX_SETS) return Command.Unclear
            repeat(sets) { out += ParsedSet(e.id, weight, reps.toInt(), warmup = warmup) }
        }
        return Command.Log(out)
    }

    /** A weight said without a unit. */
    private fun bare(v: Double) = if (pounds) v * LB else v

    private fun plausible(weight: Double?, reps: Double?) =
        (weight == null || weight in 0.0..MAX_KG) && (reps == null || (reps in 1.0..MAX_REPS && reps % 1.0 == 0.0))

    private class Ambiguous : Exception()

    companion object {
        const val MAX_KG = 700.0
        private const val LB = 0.45359237
        const val MAX_REPS = 300.0
        const val MAX_SETS = 12

        private val WEIGHT_PREPS = setOf("at", "with", "plus", "using")
        private val REP_PREPS = setOf("for", "x", "of")
        private val PREPOSITIONS = WEIGHT_PREPS + REP_PREPS
        private val GOAL = setOf("goal", "goals", "target")
        private val HOW = Regex("\\b(how (do|should|can|would) (i|you)|how to|how is|how are|show me|teach me|explain|hvordan|vis meg|forklar|lær meg)\\b")
        private val NOT_HOW = Regex("\\b(best|last|record|goal|progress|history|heavy|much|many|far|time|rekord\\w*|sist|forrige|mål\\w*|mye|mange|tung\\w*)\\b")
        private val PAIN = setOf("hurt", "hurts", "hurting", "pain", "painful", "sore", "ache", "aches", "aching", "injured", "injury", "strained", "strain", "sprained", "tweaked", "pulled", "tore", "torn")
        private val PAIN_OVER = setOf("better", "healed", "recovered")
        private val PAIN_GONE = setOf("no", "not", "doesnt", "dont", "gone", "stopped")
        private val FILLER = setOf(
            "and", "a", "the", "i", "did", "do", "just", "got", "done", "log", "add", "my", "each", "per", "hand", "side", "arm",
            "on", "in", "to", "now", "set", "ok", "okay", "um", "uh", "warmup", "was", "it", "please", "today", "exercise", "start",
            "weight", "bodyweight", "body", "working", "work", "all", "right", "so", "that", "is", "another",
        )

        private val UNITS: Map<String?, Pair<Unit, Double>> = mapOf(
            "kg" to (Unit.KG to 1.0),
            "lb" to (Unit.KG to LB),
            "rep" to (Unit.REPS to 1.0),
            "set" to (Unit.SETS to 1.0),
            "sec" to (Unit.SEC to 1.0),
            "min" to (Unit.SEC to 60.0),
            "hour" to (Unit.SEC to 3600.0),
            "km" to (Unit.KM to 1.0),
            "meter" to (Unit.KM to 0.001),
            "mile" to (Unit.KM to 1.609344),
            "mi" to (Unit.KM to 1.609344),
            "feet" to (Unit.KM to 0.0003048),
            "foot" to (Unit.KM to 0.0003048),
            "ft" to (Unit.KM to 0.0003048),
            "yard" to (Unit.KM to 0.0009144),
            "yards" to (Unit.KM to 0.0009144),
        )

        private val SYNONYMS = mapOf(
            "kgs" to "kg", "kilo" to "kg", "kilos" to "kg", "kilogram" to "kg", "kilograms" to "kg", "keys" to "kg", "kegs" to "kg",
            "lbs" to "lb", "pound" to "lb", "pounds" to "lb",
            "reps" to "rep", "wraps" to "rep", "raps" to "rep", "wrap" to "rep", "rap" to "rep", "repetitions" to "rep", "repetition" to "rep",
            "times" to "rep", "sets" to "set",
            "seconds" to "sec", "second" to "sec", "secs" to "sec", "minutes" to "min", "minute" to "min", "mins" to "min", "hours" to "hour",
            "kilometers" to "km", "kilometer" to "km", "kilometres" to "km", "kilometre" to "km", "kms" to "km", "k" to "km",
            "meters" to "meter", "metres" to "meter", "metre" to "meter", "miles" to "mile",
            "by" to "x", "×" to "x", "than" to "then", "db" to "dumbbell", "dumbell" to "dumbbell", "bb" to "barbell",
        )

        private val SMALL = listOf(
            "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen",
            "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
        ).withIndex().associate { it.value to it.index }
        private val TENS = listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
            .withIndex().associate { it.value to (it.index + 2) * 10 }

        fun normalize(text: String): List<String> {
            val spaced = text.lowercase()
                .replace("’", "'").replace("'", "")
                .replace(Regex("\\bwarm(ing)?[ -]?up\\b"), "warmup")
                .replace(Regex("\\bbody weight\\b"), "bodyweight")
                .replace(Regex("\\bsuper[ -]?sets?\\b"), "superset")
                .replace(Regex("(\\d+)[.,]000\\b(?=\\s*(m|met))"), "$1000")
                .replace(Regex("(\\d),(\\d)"), "$1.$2")
                .replace(Regex("(\\d):(\\d\\d)\\b"), "$1 min $2 sec")
                .replace(Regex("(\\d)\\s*[x×*]\\s*(?=\\d)"), "$1 x ")
                .replace(Regex("(\\d)([a-z])"), "$1 $2")
                .replace(Regex("\\btimes (?=\\d|one|two|three|four|five|six|seven|eight|nine|ten|twelve|fifteen)"), "x ")
                .replace(Regex("[^a-z0-9.×]+"), " ")
                .replace(Regex("(?<!\\d)\\.|\\.(?!\\d)"), " ")
            val tokens = spaced.split(" ").filter { it.isNotEmpty() }.map { SYNONYMS[it] ?: it }
            return joinNumbers(tokens)
        }

        /** "eighty two point five" -> "82.5", "a hundred and ten" -> "110", "20 and a half" -> "20.5" */
        private fun joinNumbers(t: List<String>): List<String> {
            val out = mutableListOf<String>()
            var i = 0
            while (i < t.size) {
                val start = i
                var total = 0
                var found = false
                if ((t[i] == "a" && t.getOrNull(i + 1) == "hundred") || t[i] == "hundred") {
                    total = 100; found = true
                    i += if (t[i] == "a") 2 else 1
                } else if (SMALL[t[i]] in 1..9 && t.getOrNull(i + 1) == "hundred") {
                    total = SMALL.getValue(t[i]) * 100; found = true
                    i += 2
                }
                if (found && t.getOrNull(i) == "and" && (t.getOrNull(i + 1) in SMALL || t.getOrNull(i + 1) in TENS)) i++
                val tens = TENS[t.getOrNull(i)]
                if (tens != null) {
                    total += tens; found = true; i++
                    val ones = SMALL[t.getOrNull(i)]
                    if (ones in 1..9) { total += ones!!; i++ }
                } else {
                    SMALL[t.getOrNull(i)]?.let { total += it; found = true; i++ }
                }
                var value: String? = if (found) total.toString() else t[start].takeIf { it.toDoubleOrNull() != null }?.also { i = start + 1 }
                if (value == null) {
                    out += t[start]
                    i = start + 1
                    continue
                }
                if (t.getOrNull(i) == "point") {
                    val digit = t.getOrNull(i + 1)?.let { d -> SMALL[d]?.takeIf { it <= 9 }?.toString() ?: d.takeIf { it.all(Char::isDigit) } }
                    if (digit != null) { value = "$value.$digit"; i += 2 }
                } else if (t.getOrNull(i) == "and" && t.getOrNull(i + 1) == "a" && t.getOrNull(i + 2) == "half") {
                    value = "$value.5"; i += 3
                }
                out += value
            }
            return out
        }

        /** Light plural stripping so "curls", "flies" and "presses" match their catalog names. */
        private fun stem(w: String): String = when {
            w == "flies" || w == "flyes" || w == "flys" -> "fly"
            w == "ups" -> "up"
            w == "triceps" || w == "biceps" -> w.dropLast(1)
            w.endsWith("sses") || w.endsWith("ches") -> w.dropLast(2)
            w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
            else -> w
        }

        private fun stemAll(words: List<String>) = words.map(::stem)
    }
}
