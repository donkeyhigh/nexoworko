package com.nexoworko.app.voice

import com.nexoworko.app.ai.Coach
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Target

data class ParsedSet(
    val exerciseId: String,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val seconds: Int = 0,
    val distanceKm: Double = 0.0,
    val warmup: Boolean = false,
    /** The [SetType]s. 0 is a standard set. */
    val marks: Int = 0,
)

sealed interface Command {
    /** [at] is when it was done, if that was said. */
    data class Log(val sets: List<ParsedSet>, val at: SaidTime.At? = null) : Command
    /** The user named an exercise and nothing else. */
    data class Select(val exerciseId: String) : Command
    /** Only a part of a set was given; keep it and ask for the rest. [loaded] means weights were used, without saying how heavy. */
    data class Draft(
        val exerciseId: String?, val weightKg: Double?, val reps: Int?, val sets: Int = 1,
        val seconds: Int? = null, val distanceKm: Double? = null, val loaded: Boolean = false, val warmup: Boolean = false,
        /** What the exercise was called, when that could be several or none. The answer is remembered for next time. */
        val said: String = "",
        val at: SaidTime.At? = null,
        val marks: Int = 0,
    ) : Command {
        /** What to ask for next. [e] is the exercise of [exerciseId]. */
        fun missing(e: Exercise?): Need? = when {
            e == null -> Need.EXERCISE
            (e.kind == Kind.CARDIO || e.kind == Kind.TIMED) && seconds == null && distanceKm == null -> Need.TIME
            weightKg == null && (e.kind == Kind.WEIGHT || loaded && e.kind != Kind.CARDIO) -> Need.WEIGHT
            (e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT) && reps == null -> Need.REPS
            else -> null
        }

        /** The finished sets, once nothing is missing. */
        fun parsed(e: Exercise): List<ParsedSet> {
            val counted = e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT
            return List(sets) { ParsedSet(e.id, if (e.kind == Kind.CARDIO) 0.0 else weightKg ?: 0.0, if (counted) reps ?: 0 else 0, if (counted) 0 else seconds ?: 0, if (counted) 0.0 else distanceKm ?: 0.0, warmup, marks) }
        }
    }
    /** A follow-up on the set [from]: it should have been [to], or, with [again], [to] was done next. [one] is only about the very last set. */
    data class Edit(val from: ParsedSet, val to: ParsedSet, val again: Boolean, val one: Boolean = false) : Command
    data class AskLast(val exerciseId: String) : Command
    /** How the exercise is done. */
    data class HowTo(val exerciseId: String) : Command
    data class AskBest(val exerciseId: String) : Command
    data class Fasted(val on: Boolean) : Command
    /** Starts or stops a fast now; null asks how long it has lasted. */
    data class Fast(val on: Boolean?) : Command
    data class FastGoal(val hours: Int) : Command
    data class Rest(val seconds: Int) : Command
    /** The rest to use after this exercise from now on. */
    data class RestAlways(val seconds: Int) : Command
    data class Superset(val first: String, val second: String) : Command
    data object EndSuperset : Command
    /** Something hurts. [exerciseId] is the exercise that was blamed, if any, and [level] how much from 0 to 10. */
    data class Pain(val text: String, val exerciseId: String? = null, val level: Int? = null) : Command
    data class PainGone(val text: String) : Command
    data class BodyWeight(val kg: Double) : Command
    /** [target] holds the numbers to reach; reps are 1 when only a weight was said. */
    data class SetGoal(val target: ParsedSet) : Command
    data class AskGoal(val exerciseId: String) : Command
    data class DropGoal(val exerciseId: String) : Command
    data class Favourite(val exerciseId: String, val on: Boolean) : Command
    /** A wish for a plan or advice. The words go to the AI coach. */
    data object Coach : Command
    /** Somebody who just talks: temptations, motivation, how it is going. */
    data class Talk(val topic: Topic) : Command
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

/** A part of a set that was not said. */
enum class Need(val label: String) { EXERCISE("exercise"), WEIGHT("weight"), REPS("reps"), TIME("time") }

/**
 * What may be acted on when the microphone opened by itself. Unclear speech is probably somebody else, and
 * "I'm done" after a set must not end the workout.
 */
val Command.safeHandsFree: Boolean
    get() = this !is Command.Unclear && this !is Command.Coach && this !is Command.Talk && this !is Command.Finish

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
class CommandParser(
    exercises: List<Exercise>, private val norwegian: Boolean = false, private val pounds: Boolean = false,
    /** The user's own words for an exercise, with its id. They only count when no exercise is named. */
    learned: List<Pair<String, String>> = emptyList(),
) {

    private val byId = exercises.associateBy { it.id }
    private val phrases: List<Pair<List<String>, Exercise>> = exercises
        .flatMap { e -> (listOf(e.name) + e.aliases).map { stemAll(normalize(it)) to e } }
        .filter { it.first.isNotEmpty() }
        .distinctBy { it.first }
        .sortedByDescending { it.first.size }
    private val sizes = phrases.map { it.first.size }.distinct()
    private val bySize = phrases.groupBy { it.first.size }
    /** Long names by their words in any order: "shoulder dumbbell press" is no other exercise. */
    private val loose = bySize.filterKeys { it >= 3 }.mapValues { (_, l) -> l.asReversed().associate { it.first.sorted() to it.second } }
    private val own = learned.mapNotNull { (words, id) -> byId[id]?.let { e -> stemAll(normalize(words)).takeIf { it.isNotEmpty() }?.let { it to e } } }.sortedByDescending { it.first.size }

    fun parse(text: String, ctx: ParseContext = ParseContext()): Command = talked(text) ?: past(text, ctx) ?: coached(text) ?: parse(read(text), ctx).let { c -> if (c == Command.Unclear) PepTalk.topic(text)?.let(Command::Talk) ?: c else c }

    /** Before anything else, as "a couple of push ups instead of ice cream" is no set. With numbers in it, it may be one. */
    private fun talked(text: String): Command? = PepTalk.topic(text)?.takeIf { it == Topic.SERIOUS || text.none(Char::isDigit) }?.let(Command::Talk)

    /** Sets that were done earlier, with the time taken out of the sentence. */
    private fun past(text: String, ctx: ParseContext): Command? {
        val (rest, at) = SaidTime.split(text) ?: return null
        return when (val c = parse(read(rest), ctx)) {
            is Command.Log -> c.copy(at = at)
            is Command.Draft -> c.copy(at = at)
            is Command.Select -> Command.Draft(c.exerciseId, null, null, at = at)
            else -> null
        }
    }

    /** Reads a set with a name nobody knows, so the user can be asked which exercise it was. */
    fun unnamed(text: String): Command.Draft? {
        val split = SaidTime.split(text)
        val words = read(split?.text ?: text)
        if (words.isEmpty() || splitClauses(words).size > 1 || control(words, ParseContext()) != null) return null
        return (clause(words, ParseContext(), lenient = true) as? Command.Draft)?.takeIf { it.exerciseId == null && it.said.isNotEmpty() }?.copy(at = split?.at)
    }

    private fun coached(text: String): Command? =
        if (Coach.opensCoach(text)) Command.Open(Target.COACH) else if (Coach.opensWeek(text)) Command.Open(Target.WEEK) else if (Coach.opensBody(text)) Command.Open(Target.BODY) else if (Coach.opensKit(text)) Command.Open(Target.KIT) else if (Coach.wanted(text)) Command.Coach else howTo(text)

    private fun howTo(text: String): Command? {
        val said = text.lowercase()
        if (!HOW.containsMatchIn(said) || NOT_HOW.containsMatchIn(said) || said.any(Char::isDigit)) return null
        return matchExercise(stemAll(read(text)))?.let { Command.HowTo(it.first.id) }
    }

    /** Something that hurts, said in a few words. */
    fun pain(text: String): Command.Pain? = Coach.statements(text).firstNotNullOfOrNull { control(read(it), ParseContext()) as? Command.Pain }

    /** For a sentence the user has written: in the voice language, or in English as everywhere else in the app. */
    fun parseWritten(text: String, ctx: ParseContext = ParseContext()): Command =
        talked(text) ?: coached(text) ?: parse(normalize(text), ctx).takeIf { it != Command.Unclear } ?: parse(text, ctx)

    private fun parse(words: List<String>, ctx: ParseContext): Command {
        if (words.isEmpty()) return Command.Unclear
        favourite(words, ctx)?.let { return it }
        control(words, ctx)?.let { return it }

        val sets = mutableListOf<ParsedSet>()
        var current = ctx
        var last: Command = Command.Unclear
        val clauses = splitClauses(words).flatMap { byExercise(dropped(it)) ?: return Command.Unclear }
        for (part in clauses) {
            val r = clause(part, current)
            when (r) {
                is Command.Log -> {
                    sets += r.sets
                    current = r.sets.last().let { ParseContext(it.exerciseId, it.weightKg, it.reps) }
                }
                is Command.Select -> current = ParseContext(r.exerciseId)
                // More than one set would be forgotten on the way to the next clause.
                is Command.Draft -> if (r.sets > 1 && part !== clauses.last()) return Command.Unclear else current = ParseContext(r.exerciseId, r.weightKg, r.reps)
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

    /** "Favorite leg press", "add squat to my favorites", "remove it from favorites". Anything else said along with it is not for this. */
    private fun favourite(w: List<String>, ctx: ParseContext): Command.Favourite? {
        if (w.none { it in FAVOURITE || it == "unfavorite" || it == "unfavourite" }) return null
        val match = matchExercise(stemAll(w))
        if (w.filterIndexed { i, _ -> match == null || i !in match.second }.any { it !in FAVOURITE && it !in NO_FAVOURITE && it !in FAVOURITE_WORDS }) return null
        return Command.Favourite(match?.first?.id ?: ctx.exerciseId ?: return null, w.none { it in NO_FAVOURITE })
    }

    /** Reads [text] as the answer to what is missing in [d], or null when it is something else. */
    fun answer(text: String, d: Command.Draft): Command.Draft? {
        val e = d.exerciseId?.let(byId::get)
        val missing = d.missing(e) ?: return null
        val said = read(text)
        val marks = marksIn(said)
        if (marks != 0) return said.filter { it !in MARKS }.takeIf { it.isNotEmpty() }?.let { answer(it.joinToString(" "), d) }?.let { it.copy(marks = it.marks or marks) }
        val words = said
        if (missing == Need.EXERCISE) {
            val (found, at) = matchExercise(stemAll(words)) ?: return null
            return d.copy(exerciseId = found.id).takeIf { words.filterIndexed { i, _ -> i !in at }.all { it in FILLER || it in ANSWER } }
        }
        if (missing == Need.WEIGHT && words.joinToString(" ") in NO_WEIGHT) return d.copy(weightKg = 0.0)
        val core = words.filter { it !in FILLER && it !in PREPOSITIONS && it !in ANSWER }
        val found = mutableListOf<Pair<Double, Unit>>()
        var i = 0
        while (i < core.size) {
            val n = core[i++].toDoubleOrNull() ?: return null
            val unit = UNITS[core.getOrNull(i)]
            if (unit != null) i++
            found += n * (unit?.second ?: 1.0) to (unit?.first ?: Unit.NONE)
        }
        val (value, unit) = found.firstOrNull() ?: return null
        val single = found.size == 1
        return when (missing) {
            Need.WEIGHT -> (if (unit == Unit.NONE) bare(value) else value).takeIf { single && (unit == Unit.NONE || unit == Unit.KG) && plausible(it, null) }?.let { d.copy(weightKg = it) }
            Need.REPS -> value.takeIf { single && (unit == Unit.NONE || unit == Unit.REPS) && plausible(null, it) }?.let { d.copy(reps = it.toInt()) }
            else -> {
                if (found.any { it.second != Unit.SEC && it.second != Unit.KM } && !(single && unit == Unit.NONE)) return null
                val sec = if (unit == Unit.NONE) value * (if (e?.kind == Kind.CARDIO) 60 else 1) else found.filter { it.second == Unit.SEC }.sumOf { it.first }
                val km = found.firstOrNull { it.second == Unit.KM }?.first ?: 0.0
                d.copy(seconds = sec.toInt().takeIf { it > 0 }, distanceKm = km.takeIf { it > 0 }).takeIf { sec <= 24 * 3600 && km <= 500 && (sec >= 1 || km > 0) }
            }
        }
    }

    /** "No, I meant 12" or "same with 5 kilos more", seen from the [last] set. Null when it is something else. */
    fun followUp(text: String, last: ParsedSet): Command.Edit? {
        val e = byId[last.exerciseId] ?: return null
        val counted = e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT
        val said = read(text)
        typed(said, last)?.let { return it }
        val s = said.joinToString(" ")
        // "5 kg more" needs no "same" in front of it.
        MORE.matchEntire(s)?.let { m ->
            val (amount, word, way, late) = m.destructured
            // "One more" is another set.
            if (s == "1 more") return null
            val sign = if ((way + late).trim() in setOf("less", "lighter", "fewer")) -1 else 1
            val n = amount.toDouble() * sign
            val unit = UNITS[word.ifEmpty { null }]
            val heavy = (way + late).trim() in setOf("heavier", "lighter")
            val to = when {
                unit?.first == Unit.KG || unit == null && (heavy || counted && last.weightKg > 0) -> last.copy(weightKg = last.weightKg + if (unit == null) bare(n) else n * unit.second)
                unit?.first == Unit.REPS || unit == null && counted -> if (counted) last.copy(reps = last.reps + n.toInt()) else return null
                unit?.first == Unit.SEC || unit == null && last.seconds > 0 -> last.copy(seconds = last.seconds + (n * (unit?.second ?: 1.0)).toInt())
                unit?.first == Unit.KM -> last.copy(distanceKm = last.distanceKm + n * unit.second)
                else -> return null
            }
            return Command.Edit(last, to, true).takeIf { sane(to, e) }
        }
        val again = AGAIN.find(s)
        val rest = when {
            again != null -> s.substring(again.range.last + 1)
            else -> FIX.find(s)?.let { s.substring(it.range.last + 1) } ?: return null
        }.trim()
        // "Not 10 but 12", "12 not 10": the wrong number tells which one is meant.
        val old = NOT.find(rest)?.groupValues?.get(1)?.toDouble()
        val words = rest.replace(NOT, " ").split(" ").filter { it.isNotEmpty() && it != "but" }
        val match = matchExercise(stemAll(words))
        val other = match?.first ?: e
        if ((other.kind == Kind.WEIGHT || other.kind == Kind.BODYWEIGHT) != counted) return null
        val numbers = words.filterIndexed { i, _ -> match == null || i !in match.second }.filter { it !in FILLER && it !in ANSWER }
        val base = last.copy(exerciseId = other.id)
        val count = numbers.count { it.toDoubleOrNull() != null }
        val to = when {
            count == 0 -> base.takeIf { match != null && numbers.isEmpty() }
            count > 1 -> (clause(listOf("it") + numbers, ParseContext(other.id)) as? Command.Log)?.sets?.singleOrNull()?.copy(warmup = last.warmup, marks = last.marks)
            else -> {
                val left = numbers.filter { it !in PREPOSITIONS }
                val n = left.firstOrNull()?.toDoubleOrNull()
                val unit = UNITS[left.getOrNull(1)]
                if (n == null || left.size > (if (unit == null) 1 else 2)) null
                else when (unit?.first ?: which(n, old, last, counted)) {
                    Unit.KG -> base.copy(weightKg = if (unit == null) bare(n) else n * unit.second)
                    Unit.REPS -> base.copy(reps = n.toInt()).takeIf { counted && n % 1.0 == 0.0 }
                    Unit.SEC -> base.copy(seconds = (n * (unit?.second ?: if (e.kind == Kind.CARDIO) 60.0 else 1.0)).toInt()).takeIf { !counted }
                    Unit.KM -> base.copy(distanceKm = n * (unit?.second ?: 1.0)).takeIf { !counted }
                    else -> null
                }
            }
        } ?: return null
        return Command.Edit(last, to, again != null).takeIf { to != last && sane(to, other) }
    }

    /** "That was to failure", "not a drop set" or "same again with myo reps": only how it was done, and no numbers. */
    private fun typed(words: List<String>, last: ParsedSet): Command.Edit? {
        val marks = marksIn(words).takeIf { it != 0 } ?: return null
        val rest = words.filter { it !in MARKS }
        if (rest.isNotEmpty() && SAME_TYPED.matches(rest.joinToString(" "))) return Command.Edit(last, last.copy(marks = marks), true)
        if (rest.any { it !in FILLER && it !in ANSWER && it !in TYPE_WORDS }) return null
        val off = rest.any { it == "not" || it == "no" }
        return Command.Edit(last, last.copy(marks = if (off) last.marks and marks.inv() else last.marks or marks), false, one = "last" in rest || words.any { it in LAST_MARKS })
    }

    /** What a number without a unit is about: the one it replaces, or the closest one. */
    private fun which(n: Double, old: Double?, last: ParsedSet, counted: Boolean): Unit? {
        val weight = if (pounds) last.weightKg / LB else last.weightKg
        val values = listOf(
            Unit.REPS to last.reps.toDouble().takeIf { counted }, Unit.KG to weight, Unit.KM to last.distanceKm.takeIf { !counted },
            Unit.SEC to (last.seconds / if (byId[last.exerciseId]?.kind == Kind.CARDIO) 60.0 else 1.0).takeIf { !counted },
        ).mapNotNull { (u, v) -> v?.takeIf { it > 0 }?.let { u to it } }
        if (old != null) return values.firstOrNull { Math.abs(it.second - old) < 0.6 }?.first
        return values.minByOrNull { Math.abs(Math.log(n.coerceAtLeast(0.1) / it.second)) }?.first
    }

    private fun sane(s: ParsedSet, e: Exercise): Boolean = s.weightKg in 0.0..MAX_KG && s.seconds in 0..86_400 && s.distanceKm in 0.0..500.0 &&
        if (e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT) s.reps in 1..MAX_REPS.toInt() else s.seconds > 0 || s.distanceKm > 0

    /** Finds an exercise by name for the search box, best match first. */
    fun findExercise(text: String): Exercise? = matchExercise(stemAll(read(text)))?.first

    private fun read(text: String) = normalize(if (norwegian) Norwegian.toEnglish(text) else text)

    private fun control(w: List<String>, ctx: ParseContext): Command? {
        val s = w.joinToString(" ")
        if (s.contains(Regex("\\b(fast|fasting) (goal|target)\\b|\\b(goal|target) (is |to |for |of )*(fast|fasting)\\b"))) {
            val numbers = w.mapNotNull { it.toDoubleOrNull() }
            return if (numbers.isEmpty()) Command.Fast(null) else numbers.singleOrNull()?.takeIf { it % 1.0 == 0.0 }?.let { Command.FastGoal(it.toInt()) } ?: Command.Unclear
        }
        if (w.any { it in GOAL }) return goal(w, ctx)
        if ("superset" in w) {
            if (w.any { it in setOf("stop", "end", "no", "finish", "cancel", "done") }) return Command.EndSuperset
            val first = matchExercise(stemAll(w)) ?: return Command.Unclear
            val second = matchExercise(stemAll(w).filterIndexed { i, _ -> i !in first.second })
            val pair = if (second == null) listOfNotNull(ctx.exerciseId, first.first.id)
            else listOf(first, second).let { if (second.second.first < first.second.first) it.reversed() else it }.map { it.first.id }
            return if (pair.size == 2 && pair[0] != pair[1]) Command.Superset(pair[0], pair[1]) else Command.Unclear
        }
        // "6 out of 10" says how much it hurts. Any other number means a set.
        val level = Injuries.level(s)
        val sore = if (level == null) w else Injuries.withoutLevel(s).split(" ").filter { it.isNotEmpty() }
        if (sore.size <= 10 && sore.any { it in PAIN || it in PAIN_OVER } && sore.any { it in Injuries.words } && sore.none { it.toDoubleOrNull() != null }) {
            return if (sore.any { it in PAIN_GONE || it in PAIN_OVER }) Command.PainGone(sore.joinToString(" "))
            else Command.Pain(sore.dropWhile { it in setOf("my", "the", "i", "have", "got", "a") }.joinToString(" ").replaceFirstChar(Char::uppercase), matchExercise(stemAll(sore))?.first?.id, level)
        }
        Regex("(?:(?:my )?bodyweight|my weight|i weigh(?: in at)?)(?: is| today| now| at)* (\\d+(?:\\.\\d+)?)(?: (kg|lb))?(?: today| now)?").matchEntire(s)?.let {
            val kg = it.groupValues[1].toDouble() * if (it.groupValues[2] == "lb" || (it.groupValues[2].isEmpty() && pounds)) LB else 1.0
            return if (kg in 30.0..300.0) Command.BodyWeight(Math.round(kg * 100) / 100.0) else Command.Unclear
        }
        Regex("always rest(?: for)? (\\d+)(?: (sec|min))?").matchEntire(s)?.let {
            return Command.RestAlways(it.groupValues[1].toInt().let { n -> if (it.groupValues[2] == "min") n * 60 else n }.coerceIn(10, 900))
        }
        if (s.matches(Regex("help( me)?|what can i (say|do)|what do you understand|show commands"))) return Command.Open(Target.GUIDE)
        if (s.matches(Regex("(show |open |see )?(me )?(my |the )?(monthly|month) (report|summary|review)|(show|open|see) (me )?my month|how (was|is|did) my month( go| going)?"))) return Command.Open(Target.REPORT)
        if (s.matches(Regex("(show |open )?my commands"))) return Command.Open(Target.COMMANDS)
        if (w.any { it.startsWith("fast") || it == "fast" }) {
            val said = w.filter { it !in setOf("i", "my", "a", "the", "now", "just", "have", "been", "am", "im", "to", "please") }.joinToString(" ")
            if (said.matches(Regex("(start|started|starting|begin|began|begun|beginning) (fast|fasting)"))) return Command.Fast(true)
            if (said.matches(Regex("(stop|stopped|end|ended|break|broke|finish|finished) (fast|fasting)"))) return Command.Fast(false)
            if (said.matches(Regex("(how long|what time|hours)( is| has| did)? (fast|fasted|fasting)( so far| lasted)?"))) return Command.Fast(null)
            if (said.matches(Regex("(how long|how much|when)( longer| more| time| left| until| till| is| can| of| in| do| should| stop| end| break)* (fast|fasting)( done| over| left| end| ends| finished)*"))) return Command.Fast(null)
        }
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
            is Command.Draft -> c.weightKg?.takeIf { it > 0 }?.let { Command.SetGoal(ParsedSet(c.exerciseId ?: exercise, it, 1)) }
            else -> null
        } ?: Command.Unclear
    }

    private fun splitClauses(words: List<String>): List<List<String>> {
        val out = mutableListOf(mutableListOf<String>())
        for (w in words) if (w == "then") out += mutableListOf<String>() else out.last() += w
        return out.map { c -> c.dropWhile { it == "and" }.dropLastWhile { it == "and" } }.filter { it.isNotEmpty() }
    }

    /** "80 for 8, drop set 60 for 10" are two sets, and only the second one is a drop set. */
    private fun dropped(w: List<String>): List<List<String>> {
        val at = w.indices.firstOrNull { i ->
            if (w[i] != DROP) return@firstOrNull false
            val n = if (w.getOrNull(i + 1) in PREPOSITIONS) i + 2 else i + 1
            if (w.getOrNull(n)?.toDoubleOrNull() == null || w.getOrNull(n + 1) == "set") return@firstOrNull false
            val before = w.take(i)
            "rep" in before || before.indices.count { before[it].toDoubleOrNull() != null && before.getOrNull(it + 1) != "set" } >= 2
        } ?: return listOf(w)
        return listOf(w.take(at)) + dropped(w.drop(at + 1)).let { l -> listOf(listOf(DROP) + l.first()) + l.drop(1) }
    }

    /** "Leg press 140 kg 3 reps bench press 80 kg 8 reps": every exercise with what follows it. Null when it is unclear what belongs to which. */
    private fun byExercise(parts: List<List<String>>): List<List<String>>? = parts.flatMap { words ->
        val stems = stemAll(words)
        val starts = mutableListOf<Int>()
        var i = 0
        while (i < stems.size) {
            val size = sizes.firstOrNull { n -> i + n <= stems.size && stems.subList(i, i + n).let { s -> phrases(n).contains(s) || loose[n]?.containsKey(s.sorted()) == true } }
            if (size == null) i++ else { starts += i; i += size }
        }
        if (starts.size < 2) return@flatMap listOf(words)
        if (words.take(starts.first()).any { it.toDoubleOrNull() != null }) return null
        val cuts = listOf(0) + starts.drop(1) + words.size
        val out = cuts.zipWithNext { a, b -> words.subList(a, b).dropLastWhile { it == "and" } }
        // "2 sets of squats" after another exercise: the number belongs to what comes.
        if (out.dropLast(1).any { it.last() in PREPOSITIONS || it.last().toDoubleOrNull() != null }) return null
        out.takeIf { l -> l.all { clause(it, ParseContext()) is Command.Log } } ?: return null
    }

    private val named = bySize.mapValues { (_, l) -> l.map { it.first }.toSet() }
    private fun phrases(size: Int) = named[size].orEmpty()

    private fun matchExercise(stems: List<String>): Pair<Exercise, IntRange>? {
        for (size in sizes) {
            if (size > stems.size) continue
            for ((phrase, exercise) in bySize.getValue(size)) for (i in 0..stems.size - size) {
                if (stems.subList(i, i + size) == phrase) return exercise to (i until i + size)
            }
            val any = loose[size] ?: continue
            for (i in 0..stems.size - size) any[stems.subList(i, i + size).sorted()]?.let { return it to (i until i + size) }
        }
        return null
    }

    /** One of the user's own words. "With barbell" tells what was used, and not what was done. */
    private fun matchOwn(stems: List<String>): Pair<Exercise, IntRange>? = own.firstNotNullOfOrNull { (phrase, e) ->
        (0..stems.size - phrase.size).firstOrNull { i -> stems.subList(i, i + phrase.size) == phrase && stems.getOrNull(i - 1) !in WITH }?.let { e to (it until it + phrase.size) }
    }

    /** "3 sets of squat 60 5": the "of" belongs to the squats, and the numbers from [at] are weight and reps. The smaller one first is still reps. */
    private fun weightFollows(words: List<String>, at: Int): Boolean {
        if (words.getOrNull(words.indexOf("of")) == null || words.indexOf("of") >= at) return false
        val left = words.drop(at).filter { it !in REP_PREPS }
        return left.size - (if (left.lastOrNull() == "rep") 1 else 0) == 2 && (left[0].toDoubleOrNull() ?: return false) > (left[1].toDoubleOrNull() ?: return false)
    }

    private enum class Unit { NONE, KG, REPS, SETS, SEC, KM }
    private data class Qty(val value: Double, val unit: Unit, val prep: String?, val nextPrep: String?)

    /** One exercise, or more of the one before. The set types are taken out first, so they never get in the way of the numbers. */
    private fun clause(words: List<String>, ctx: ParseContext, lenient: Boolean = false): Command {
        val marks = marksIn(words.filter { it !in LAST_MARKS })
        val onLast = marksIn(words.filter { it in LAST_MARKS })
        if (marks or onLast == 0) return plain(words, ctx, lenient)
        return when (val c = plain(words.filter { it !in MARKS }, ctx, lenient)) {
            is Command.Log -> c.copy(sets = c.sets.mapIndexed { i, s -> s.copy(marks = if (i == c.sets.lastIndex) marks or onLast else marks) })
            is Command.Draft -> c.copy(marks = if (c.sets == 1) marks or onLast else marks)
            // Done, and not only chosen.
            is Command.Select -> Command.Draft(c.exerciseId, null, null, marks = marks or onLast)
            else -> c
        }
    }

    private fun plain(words: List<String>, ctx: ParseContext, lenient: Boolean): Command {
        val match = matchExercise(stemAll(words)) ?: matchOwn(stemAll(words))
        val rest = if (match == null) words else words.filterIndexed { i, _ -> i !in match.second && !(i == match.second.first - 1 && weightFollows(words, match.second.last + 1)) }
        // "12 sets of barbells" names something, but not which exercise. The one before is only a guess.
        val gearOnly = if (match != null) emptyList() else words.filterIndexed { i, w -> w in GEAR && words.getOrNull(i - 1) !in WITH }
        val exerciseId = match?.first?.id ?: ctx.exerciseId.takeIf { gearOnly.isEmpty() && !lenient }
        val exercise = exerciseId?.let(byId::get)
        // A second exercise in the same clause, or words nobody recognises, means this is not a plain set.
        if (match != null && matchExercise(stemAll(rest)) != null) return Command.Unclear

        val warmup = rest.any { it == "warmup" }
        val quantities = mutableListOf<Qty>()
        val unknown = mutableListOf<String>()
        // "With weights", but not how heavy.
        val loaded = rest.indices.any { rest[it] == "weights" || rest[it] == "weight" && rest.getOrNull(it - 1) == "with" && rest.getOrNull(it + 1)?.toDoubleOrNull() == null || gear(rest[it], exercise) }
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
                else if (w !in FILLER && w != "weights" && !gear(w, exercise)) unknown += w
            }
            i++
        }
        if (lenient && match == null) {
            val name = rest.filter { it.toDoubleOrNull() == null && it !in UNITS && it !in FILLER && it !in PREPOSITIONS && it != "weights" }
            if (name.size !in 1..4 || name.any { it in NO_NAME }) return Command.Unclear
            return (nameless(quantities, warmup, loaded) as? Command.Draft)?.copy(said = name.joinToString(" ") { stem(it) }) ?: Command.Unclear
        }
        if (unknown.isNotEmpty()) return Command.Unclear
        if (exercise == null) return nameless(quantities, warmup, loaded).let { if (it is Command.Draft) it.copy(said = gearOnly.joinToString(" ") { w -> stem(w) }) else it }
        if (quantities.isEmpty()) return when {
            match == null -> Command.Unclear
            // Done, and not only chosen.
            loaded || rest.any { it == "did" } -> Command.Draft(exercise.id, null, null, loaded = loaded, warmup = warmup)
            else -> Command.Select(exercise.id)
        }
        // "10 squats" counts squats, where "80 squats" would hardly do.
        if (match != null && match.second.first > 0 && quantities.size == 1 && quantities[0].let { it.unit == Unit.NONE && it.prep == null && it.value <= 30 } && words[match.second.first - 1].toDoubleOrNull() != null)
            quantities[0] = quantities[0].copy(unit = Unit.REPS)
        if (loaded && quantities.size == 1 && quantities[0].let { it.unit == Unit.NONE && it.prep == null }) quantities[0] = quantities[0].copy(unit = Unit.REPS)

        return if (exercise.kind == Kind.CARDIO || exercise.kind == Kind.TIMED) timed(exercise, quantities, warmup, loaded)
        else weighted(exercise, quantities, warmup, loaded, if (match == null || exercise.id == ctx.exerciseId) ctx else ParseContext())
    }

    /** "With dumbbells" after an exercise that is done with them, or without any weight. Otherwise it may be another exercise. */
    private fun gear(w: String, e: Exercise?): Boolean = when (w) {
        "dumbbell", "dumbbells" -> e == null || e.kind == Kind.BODYWEIGHT || e.equipment == Equipment.DUMBBELL
        "kettlebell", "kettlebells" -> e == null || e.kind == Kind.BODYWEIGHT || e.equipment == Equipment.KETTLEBELL
        "barbell", "barbells" -> e == null || e.equipment == Equipment.BARBELL
        else -> false
    }

    /** Numbers without an exercise. Every one must say what it is, or it could be anything. */
    private fun nameless(q: List<Qty>, warmup: Boolean, loaded: Boolean): Command {
        fun one(u: Unit) = q.filter { it.unit == u }.sumOf { it.value }.takeIf { it > 0 }
        if (q.isEmpty() || q.any { it.unit == Unit.NONE } || q.filter { it.unit != Unit.SEC }.groupBy { it.unit }.any { it.value.size > 1 }) return Command.Unclear
        val kg = one(Unit.KG)
        val sec = one(Unit.SEC)
        val km = one(Unit.KM)
        val many = one(Unit.SETS)?.takeIf { it > SETS_OR_REPS && sec == null && km == null && one(Unit.REPS) == null }
        val reps = one(Unit.REPS) ?: many
        val sets = (one(Unit.SETS).takeIf { many == null } ?: 1.0).toInt()
        val fits = plausible(kg, reps) && sets in 1..MAX_SETS && (sec ?: 0.0) <= 24 * 3600 && (km ?: 0.0) <= 500 && (reps == null || sec == null && km == null)
        return if (fits && (reps != null || kg != null || sec != null || km != null)) Command.Draft(null, kg, reps?.toInt(), sets, sec?.toInt(), km, loaded, warmup) else Command.Unclear
    }

    private fun timed(e: Exercise, q: List<Qty>, warmup: Boolean, loaded: Boolean): Command {
        val seconds = q.filter { it.unit == Unit.SEC }.sumOf { it.value }.toInt()
        val km = q.firstOrNull { it.unit == Unit.KM }?.value ?: 0.0
        val kg = q.firstOrNull { it.unit == Unit.KG }?.value ?: 0.0
        val sets = (q.firstOrNull { it.unit == Unit.SETS }?.value ?: 1.0).toInt()
        if (q.any { it.unit == Unit.REPS || it.unit == Unit.NONE }) return Command.Unclear
        if (seconds > 24 * 3600 || km > 500 || kg > MAX_KG || sets !in 1..MAX_SETS) return Command.Unclear
        val draft = Command.Draft(e.id, kg.takeIf { it > 0 }, null, sets, seconds.takeIf { it > 0 }, km.takeIf { it > 0 }, loaded, warmup)
        if (draft.missing(e) != null) return draft
        return Command.Log(List(sets) { ParsedSet(e.id, kg, seconds = seconds, distanceKm = km, warmup = warmup) })
    }

    private class Group(var weight: Double? = null, var inherited: Boolean = false, var reps: Double? = null, var sets: Double? = null)

    private fun weighted(e: Exercise, q: List<Qty>, warmup: Boolean, loaded: Boolean, ctx: ParseContext): Command {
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
            // Nobody means twelve sets by "12 sets of squats".
            if (g.reps == null && (g.sets ?: 0.0) > SETS_OR_REPS) { g.reps = g.sets; g.sets = null }
            val weight = g.weight ?: if (loaded) null else if (bodyweight) 0.0 else ctx.weightKg
            val reps = g.reps ?: ctx.reps?.takeIf { groups.size == 1 && ctx.weightKg == null }?.toDouble()
            if (weight == null || reps == null) {
                val sets = (g.sets ?: 1.0).toInt()
                return if (groups.size == 1 && sets in 1..MAX_SETS && plausible(weight, reps)) Command.Draft(e.id, weight.takeUnless { bodyweight && it == 0.0 }, reps?.toInt(), sets, loaded = loaded, warmup = warmup) else Command.Unclear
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
        /** More sets than this without reps are taken as the reps of one set. */
        private const val SETS_OR_REPS = 6
        private val WITH = setOf("with", "using")
        private val GEAR = setOf("barbell", "barbells", "dumbbell", "dumbbells", "kettlebell", "kettlebells")
        /** Words that make it a question or a wish, and not the name of an exercise. */
        private val NO_NAME = setOf(
            "what", "whats", "how", "when", "why", "who", "where", "should", "could", "can", "would", "want", "have", "has", "need", "help", "more", "less", "same", "not", "no", "you", "me", "we", "if",
            "plan", "week", "month", "goal", "fast", "fasting", "rest", "then", "than", "last", "next", "hva", "hvor", "kan", "vil", "skal", "bor", "har", "hvordan", "ikke",
        )

        private const val DROP = "dropset"
        /** The words [normalize] makes of the set types. With "last" in front they are only about the last set. */
        private val MARKS = mapOf("tofailure" to SetType.FAILURE, DROP to SetType.DROP, "myorep" to SetType.MYO).let { m -> m + m.mapKeys { "last" + it.key } }.mapValues { it.value.bit }
        private val LAST_MARKS = MARKS.keys.filter { it.startsWith("last") }.toSet()
        private fun marksIn(words: List<String>) = words.fold(0) { sum, w -> sum or (MARKS[w] ?: 0) }
        private val TYPE_WORDS = setOf("not", "no", "sorry", "meant", "make", "be", "should", "one", "1", "last", "rep", "those", "these", "this", "them", "went", "as")
        private val SAME_TYPED = Regex("(same|again|repeat|same again|same thing|same weight|another|another 1|1 more|another set|same set|do it again|repeat that|and again)( (with|but|and|for|as))*")

        private val WEIGHT_PREPS = setOf("at", "with", "plus", "using")
        private val REP_PREPS = setOf("for", "x", "of")
        private val PREPOSITIONS = WEIGHT_PREPS + REP_PREPS
        private val GOAL = setOf("goal", "goals", "target")
        private val FAVOURITE = setOf("favorite", "favorites", "favourite", "favourites")
        private val NO_FAVOURITE = setOf("unfavorite", "unfavourite", "remove", "delete", "undo", "fjern", "not", "no")
        private val FAVOURITE_WORDS = setOf("add", "put", "make", "mark", "set", "save", "is", "as", "a", "to", "in", "on", "of", "from", "fra", "til", "the", "my", "this", "that", "it", "exercise", "please", "longer", "anymore", "list", "and")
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

        private val MORE = Regex("(?:(?:the )?same(?: again| weight| thing| set)? )?(?:but |and |with |then )*(\\d+(?:\\.\\d+)?)(?: (kg|lb|rep|sec|min|km))? (more|less|fewer|heavier|lighter)(?: rep)?()")
        private val AGAIN = Regex("^(?:the )?same(?: again| weight| thing| set| exercise)? (?:but |and )*(?=(?:with|at|for|but|x|\\d))(?:with )?")
        private val FIX = Regex("^(?:(?:no|sorry|wait|oops|not that) )*(?:(?:i (?:meant|mean|said)|(?:make|change) (?:it|that)(?: to)?|(?:it|that|they) (?:was|were|should be|should have been)|should be|correction)\\b(?: to)?|(?<=no |sorry |wait |oops )(?=\\d|not \\d)|(?=not \\d))")
        private val NOT = Regex("\\bnot (\\d+(?:\\.\\d+)?)(?: (?:kg|lb|rep|sec|min|km))?\\b")
        private val ANSWER = setOf("they", "were", "weighed", "weigh", "about", "around", "both", "maybe", "it", "for")
        private val NO_WEIGHT = setOf("no weight", "no weights", "none", "nothing", "bodyweight", "just bodyweight", "only bodyweight", "without weight", "without weights")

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
                .replace(Regex("\\b(?:all the way )?(?:(?:taken|went|going|go) )?(?:to|til|till|until|for|at|with) (?:complete |total |absolute |muscle |muscular |technical )*(?:failure|exhaustion|fail)\\b|\\bfailure\\b"), "tofailure")
                .replace(Regex("\\bdrop[ -]?(?:down[ -]?)?sets\\b"), "dropset plural").replace(Regex("\\bdrop[ -]?(?:down[ -]?)?set\\b"), "dropset")
                // Speech recognition does not know the word.
                .replace(Regex("\\b(?:myo|mio|miyo|maya|mayo|my o)[ -]?reps?(?: match)?( sets?)?\\b|\\b(?:myo|mio|miyo|mayo|my o)[ -]?(sets?)\\b")) { if (it.groupValues[1].isEmpty() && it.groupValues[2].isEmpty()) "myorep" else "myorep plural" }
                .replace(Regex("(?:\\band )?\\b(?:the )?last (?:one |set |1 )?(?:was |is )?(?:a )?(tofailure|dropset|myorep)\\b"), "last$1")
                .replace(Regex("(\\d+)[.,]000\\b(?=\\s*(m|met))"), "$1000")
                .replace(Regex("(\\d),(\\d)"), "$1.$2")
                .replace(Regex("(\\d):(\\d\\d)\\b"), "$1 min $2 sec")
                .replace(Regex("(\\d)\\s*[x×*]\\s*(?=\\d)"), "$1 x ")
                .replace(Regex("(\\d)([a-z])"), "$1 $2")
                .replace(Regex("\\btimes (?=\\d|one|two|three|four|five|six|seven|eight|nine|ten|twelve|fifteen)"), "x ")
                .replace(Regex("(\\d)\\s*/\\s*10\\b"), "$1 of 10")
                .replace(Regex("[^a-z0-9.×]+"), " ")
                .replace(Regex("(?<!\\d)\\.|\\.(?!\\d)"), " ")
            val tokens = spaced.split(" ").filter { it.isNotEmpty() }.map { SYNONYMS[it] ?: it }
            return counted(joinNumbers(tokens))
        }

        /** "3 drop sets" counts sets and "12 myo reps" counts reps, where "8 drop set" is only 8 of something. */
        private fun counted(t: List<String>): List<String> {
            if (t.none { it in MARKS }) return t
            val out = mutableListOf<String>()
            t.forEachIndexed { i, w ->
                val number = t.getOrNull(i - 1)?.toDoubleOrNull() != null
                val plural = t.getOrNull(i + 1) == "plural"
                if (number && w in MARKS) when {
                    plural || w == DROP && t[i - 1] == "1" && t.getOrNull(i - 2) !in PREPOSITIONS -> out += "set"
                    w == "myorep" -> out += "rep"
                }
                if (w != "plural" || t.getOrNull(i - 1) !in MARKS) out += w
            }
            return out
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
