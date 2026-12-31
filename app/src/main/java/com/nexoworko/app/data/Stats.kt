package com.nexoworko.app.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

fun Long.toDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
fun LocalDate.weekStart(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** 80.0 -> "80", 82.5 -> "82.5" */
fun Double.trim(): String = String.format(Locale.US, "%.2f", this).trimEnd('0').trimEnd('.')
fun Double.signed(): String = if (abs(this) < 0.005) "±0" else (if (this > 0) "+" else "−") + abs(this).trim()

fun formatSeconds(s: Int): String = "%d:%02d".format(Locale.US, s / 60, s % 60)

fun SetEntry.describe(kind: Kind): String = when (kind) {
    Kind.CARDIO -> listOfNotNull(
        formatSeconds(seconds).takeIf { seconds > 0 },
        Units.length(distanceKm).takeIf { distanceKm > 0 },
    ).joinToString(" · ").ifEmpty { "—" }
    Kind.TIMED -> formatSeconds(seconds) + if (weightKg > 0) " · ${Units.mass(weightKg)}" else ""
    Kind.BODYWEIGHT -> (if (weightKg > 0) "+${Units.mass(weightKg)} × " else "") + "$reps" + if (weightKg > 0) "" else " reps"
    Kind.WEIGHT -> "${Units.mass(weightKg)} × $reps"
}

/** The working sets of a session in short: "80 kg · 8, 8, 7". A new weight starts anew after a slash. */
fun List<SetEntry>.short(kind: Kind): String {
    val sets = filter { !it.warmup }
    if (kind == Kind.CARDIO) return sets.joinToString(" / ") { it.describe(kind) }
    val groups = mutableListOf<MutableList<SetEntry>>()
    for (s in sets) if (groups.lastOrNull()?.last()?.weightKg == s.weightKg) groups.last() += s else groups += mutableListOf(s)
    return groups.joinToString(" / ") { g ->
        val kg = g.first().weightKg
        val done = g.joinToString(", ") { if (kind == Kind.TIMED) formatSeconds(it.seconds) else "${it.reps}" }
        when {
            kg > 0 -> "${if (kind == Kind.BODYWEIGHT) "+" else ""}${Units.mass(kg)} · $done"
            kind == Kind.TIMED -> done
            else -> "$done reps"
        }
    }
}

enum class PrType(val headline: String, val big: Boolean) {
    WEIGHT("HEAVIEST EVER", true),
    ONE_RM("STRONGEST EVER", true),
    MOST_REPS("MOST REPS EVER", true),
    LONGEST("LONGEST EVER", true),
    FARTHEST("FARTHEST EVER", true),
    REPS_AT_WEIGHT("Rep record", false),
}

data class WeekStat(
    val week: LocalDate,
    val sessions: Int,
    val sets: Int,
    val volume: Double,
    val averageWeight: Double,
    val bestWeight: Double,
    val averageReps: Double,
)

data class SessionSummary(
    val sessionId: Long,
    val date: Long,
    val fasted: Boolean,
    val sets: List<SetEntry>,
    val best: SetEntry?,
    val volume: Double,
)

/** A set that beat [before], the best until then. */
data class Record(val set: SetEntry, val before: SetEntry)

data class Delta(val weight: Double, val reps: Int, val volume: Double, val seconds: Int, val distanceKm: Double)

object Stats {

    /** When a workout ended. Pressing finish long after the last set should not make the workout longer. */
    fun endOf(lastSet: Long?, now: Long): Long = if (lastSet != null && now - lastSet > 45 * 60_000L) lastSet else now

    /** Epley estimate. Unreliable above about 12 reps, so those sets do not count. */
    fun oneRepMax(s: SetEntry): Double = when {
        s.weightKg <= 0 || s.reps !in 1..12 -> 0.0
        s.reps == 1 -> s.weightKg
        else -> s.weightKg * (1 + s.reps / 30.0)
    }

    fun volume(sets: List<SetEntry>, factor: Int): Double = sets.filter { !it.warmup }.sumOf { it.weightKg * it.reps * factor }

    fun best(sets: List<SetEntry>): SetEntry? = sets.filter { !it.warmup }
        .maxWithOrNull(compareBy({ it.weightKg }, { it.reps }, { it.distanceKm }, { it.seconds }))

    /**
     * Records broken by [new] compared with [history] of the same exercise.
     * The very first set of an exercise is a baseline, not a record.
     */
    fun records(new: SetEntry, history: List<SetEntry>, kind: Kind): Set<PrType> {
        if (new.warmup) return emptySet()
        val old = history.filter { !it.warmup && it.id != new.id }
        if (old.isEmpty()) return emptySet()
        val result = linkedSetOf<PrType>()
        when (kind) {
            Kind.TIMED, Kind.CARDIO -> {
                if (new.seconds > 0 && new.seconds > old.maxOf { it.seconds }) result += PrType.LONGEST
                if (new.distanceKm > 0 && new.distanceKm > old.maxOf { it.distanceKm }) result += PrType.FARTHEST
            }
            Kind.WEIGHT, Kind.BODYWEIGHT -> {
                if (new.reps < 1) return emptySet()
                if (new.weightKg > old.maxOf { it.weightKg }) result += PrType.WEIGHT
                if (oneRepMax(new) > old.maxOf(::oneRepMax) + 0.01) result += PrType.ONE_RM
                if (new.weightKg == 0.0 && new.reps > old.maxOf { it.reps }) result += PrType.MOST_REPS
                val comparable = old.filter { it.weightKg >= new.weightKg }
                if (result.isEmpty() && comparable.isNotEmpty() && new.reps > comparable.maxOf { it.reps }) {
                    result += PrType.REPS_AT_WEIGHT
                }
            }
        }
        return result
    }

    /** One entry per session that contains the exercise, newest first. */
    fun history(exercise: Exercise, sets: List<SetEntry>, sessions: Map<Long, Session>): List<SessionSummary> =
        sets.filter { it.exerciseId == exercise.id }.groupBy { it.sessionId }.mapNotNull { (id, list) ->
            val session = sessions[id] ?: return@mapNotNull null
            SessionSummary(id, session.startedAt, session.fasted, list, best(list), volume(list, exercise.loadFactor))
        }.sortedByDescending { it.date }

    fun delta(now: SessionSummary, before: SessionSummary): Delta {
        val a = now.best
        val b = before.best
        return Delta(
            weight = (a?.weightKg ?: 0.0) - (b?.weightKg ?: 0.0),
            reps = (a?.reps ?: 0) - (b?.reps ?: 0),
            volume = now.volume - before.volume,
            seconds = (a?.seconds ?: 0) - (b?.seconds ?: 0),
            distanceKm = (a?.distanceKm ?: 0.0) - (b?.distanceKm ?: 0.0),
        )
    }

    /** Totals for the [count] weeks ending with the week of [today], oldest first. Warm-ups are left out. */
    fun weekly(
        sets: List<SetEntry>,
        factorOf: (String) -> Int,
        today: LocalDate,
        count: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<WeekStat> {
        val byWeek = sets.filter { !it.warmup }.groupBy { it.createdAt.toDate(zone).weekStart() }
        return (count - 1 downTo 0).map { back ->
            val week = today.weekStart().minusWeeks(back.toLong())
            stat(week, byWeek[week].orEmpty(), factorOf)
        }
    }

    private fun stat(from: LocalDate, list: List<SetEntry>, factorOf: (String) -> Int): WeekStat {
        val loaded = list.filter { it.weightKg > 0 && it.reps > 0 }
        return WeekStat(
            week = from,
            sessions = list.distinctBy { it.sessionId }.size,
            sets = list.size,
            volume = list.sumOf { it.weightKg * it.reps * factorOf(it.exerciseId) },
            averageWeight = if (loaded.isEmpty()) 0.0 else loaded.sumOf { it.weightKg } / loaded.size,
            bestWeight = loaded.maxOfOrNull { it.weightKg } ?: 0.0,
            averageReps = if (loaded.isEmpty()) 0.0 else loaded.sumOf { it.reps }.toDouble() / loaded.size,
        )
    }

    /** The same for the [count] months ending with this one. The day in it is the first of the month. */
    fun monthly(sets: List<SetEntry>, factorOf: (String) -> Int, today: LocalDate, count: Int, zone: ZoneId = ZoneId.systemDefault()): List<WeekStat> {
        val byMonth = sets.filter { !it.warmup }.groupBy { it.createdAt.toDate(zone).withDayOfMonth(1) }
        return (count - 1 downTo 0).map { back -> today.withDayOfMonth(1).minusMonths(back.toLong()).let { stat(it, byMonth[it].orEmpty(), factorOf) } }
    }

    /** How many months there are from the first set until today, both counted. [sets] must be oldest first. */
    fun months(sets: List<SetEntry>, today: LocalDate): Int {
        val first = sets.firstOrNull()?.createdAt?.toDate() ?: return 1
        return ((today.year - first.year) * 12 + today.monthValue - first.monthValue + 1).coerceAtLeast(1)
    }

    /**
     * Every record there has been, oldest first: heavier, or without weight more reps, longer or farther than all before it.
     * Several in a row in one workout count as one, against the best from before it. [sets] must be oldest first.
     */
    fun allRecords(sets: List<SetEntry>, kindOf: (String) -> Kind?): List<Record> {
        val best = mutableMapOf<String, SetEntry>()
        val found = linkedMapOf<Pair<String, Long>, Record>()
        for (s in sets) {
            val kind = kindOf(s.exerciseId) ?: continue
            if (s.warmup) continue
            val old = best[s.exerciseId]
            if (old != null && !beats(s, old, kind)) continue
            best[s.exerciseId] = s
            if (old == null) continue
            val key = s.exerciseId to s.sessionId
            val earlier = found.remove(key)
            // The first workout sets the mark.
            if (earlier != null || old.sessionId != s.sessionId) found[key] = Record(s, earlier?.before ?: old)
        }
        return found.values.toList()
    }

    private fun beats(new: SetEntry, old: SetEntry, kind: Kind): Boolean = when (kind) {
        Kind.TIMED -> new.seconds > old.seconds
        Kind.CARDIO -> if (old.distanceKm > 0) new.distanceKm > old.distanceKm else new.distanceKm > 0 || new.seconds > old.seconds
        else -> new.reps > 0 && (new.weightKg > old.weightKg || new.weightKg == 0.0 && old.weightKg == 0.0 && new.reps > old.reps)
    }

    /** Weeks in a row with training. This week only counts once it has a workout, but does not break the streak. */
    fun weekStreak(days: List<LocalDate>, today: LocalDate): Int {
        val weeks = days.map { it.weekStart() }.toSet()
        val now = today.weekStart()
        return generateSequence(if (now in weeks) now else now.minusWeeks(1)) { it.minusWeeks(1) }.takeWhile { it in weeks }.count()
    }

    /** The newest set that was heavier than everything before it in the same exercise. [sets] must be oldest first. */
    fun latestRecord(sets: List<SetEntry>): SetEntry? {
        val best = mutableMapOf<String, Double>()
        var latest: SetEntry? = null
        for (s in sets) {
            if (s.warmup || s.weightKg <= 0 || s.reps < 1) continue
            val old = best[s.exerciseId]
            if (old != null && s.weightKg > old) latest = s
            if (old == null || s.weightKg > old) best[s.exerciseId] = s.weightKg
        }
        return latest
    }

    /** Exercises where the heaviest weight of this session beat everything before it. [sets] must be oldest first. */
    fun sessionRecords(sets: List<SetEntry>, sessionId: Long): Set<String> =
        sets.filter { !it.warmup && it.weightKg > 0 && it.reps > 0 }.groupBy { it.exerciseId }.filterValues { list ->
            val now = list.filter { it.sessionId == sessionId }
            val before = now.firstOrNull()?.let { first -> list.filter { it.sessionId != sessionId && it.createdAt < first.createdAt } }.orEmpty()
            before.isNotEmpty() && now.maxOf { it.weightKg } > before.maxOf { it.weightKg }
        }.keys

    /** Every set heavier than all earlier ones of its exercise, from [from] on. One per exercise, the heaviest. */
    fun recordsSince(sets: List<SetEntry>, from: LocalDate): List<SetEntry> {
        val best = mutableMapOf<String, Double>()
        val found = linkedMapOf<String, SetEntry>()
        for (s in sets) {
            if (s.warmup || s.weightKg <= 0 || s.reps < 1) continue
            val old = best[s.exerciseId]
            if (old != null && s.weightKg > old && !s.createdAt.toDate().isBefore(from)) found[s.exerciseId] = s
            if (old == null || s.weightKg > old) best[s.exerciseId] = s.weightKg
        }
        return found.values.toList()
    }

    /** Muscles trained in the four weeks before this one, but not this week. */
    fun forgotten(sets: List<SetEntry>, muscleOf: (String) -> Muscle?, today: LocalDate): List<Muscle> {
        val week = today.weekStart()
        fun muscles(from: LocalDate, until: LocalDate) = sets.filter { !it.warmup && it.createdAt.toDate().let { d -> d >= from && d < until } }
            .mapNotNull { muscleOf(it.exerciseId) }.toSet()
        return (muscles(week.minusWeeks(4), week) - muscles(week, week.plusWeeks(1)) - setOf(Muscle.CARDIO, Muscle.FULL_BODY)).sorted()
    }

    /** Title and text of the Sunday report. Null when nothing was ever logged. */
    fun weekReport(sets: List<SetEntry>, exercises: Map<String, Exercise>, today: LocalDate): Pair<String, String>? {
        if (sets.isEmpty()) return null
        val (before, now) = weekly(sets, { exercises[it]?.loadFactor ?: 1 }, today, 2)
        if (now.sessions == 0) return "No workouts this week" to "A short one today still counts."
        val change = (now.volume - before.volume).roundToInt()
        val records = recordsSince(sets, today.weekStart()).mapNotNull { exercises[it.exerciseId]?.name }
        val forgotten = forgotten(sets, { exercises[it]?.muscle }, today)
        val text = listOfNotNull(
            "${Units.roundMass(now.volume)} lifted" + if (before.volume > 0) ", ${Units.massChange(change.toDouble())} vs last week." else ".",
            records.takeIf { it.isNotEmpty() }?.let { "New records: ${it.joinToString(", ")}." },
            forgotten.takeIf { it.isNotEmpty() }?.let { "Not trained this week: ${it.joinToString(", ") { m -> m.label.lowercase() }}." },
        ).joinToString(" ")
        return "Your week: ${now.sessions} workout${if (now.sessions == 1) "" else "s"}" to text
    }

    /**
     * About ten percent less when the last three sessions brought nothing new, which is the usual way past a standstill.
     * [history] is newest first and without today. Null while it still goes forward, or when it already was lighter last time.
     */
    fun lighterWeight(history: List<SessionSummary>, exercise: Exercise): Double? {
        if (exercise.kind != Kind.WEIGHT || history.size < 4) return null
        fun strength(s: SessionSummary) = s.sets.filter { !it.warmup }.maxOfOrNull(::oneRepMax) ?: 0.0
        fun top(s: SessionSummary) = s.sets.filter { !it.warmup }.maxOfOrNull { it.weightKg } ?: 0.0
        val recent = history.take(3)
        val before = history.drop(3).filter { history.first().date - it.date < 90L * 86_400_000 }
        val best = before.maxOfOrNull(::strength) ?: return null
        val weight = top(recent.maxBy(::strength))
        if (best <= 0 || recent.maxOf(::strength) > best + 0.01 || top(history.first()) < weight * 0.93) return null
        val step = if (Units.weight == WeightUnit.KG) 2.5 else 5.0
        return Units.kg(Math.floor(Units.shown(weight) * 0.9 / step) * step).takeIf { it > 0 }
    }

    /** Suggests a heavier weight once every working set of the last session reached ten reps. */
    fun suggestWeight(last: SessionSummary?, exercise: Exercise): Double? {
        if (exercise.kind != Kind.WEIGHT) return null
        val work = last?.sets?.filter { !it.warmup } ?: return null
        val top = work.maxOfOrNull { it.weightKg } ?: return null
        val topSets = work.filter { it.weightKg == top }
        if (top <= 0 || topSets.size < 2 || topSets.any { it.reps < 10 }) return null
        val legs = exercise.muscle.group == "Legs" && exercise.equipment != Equipment.DUMBBELL
        return if (legs) Units.stepMass(top, true, 5.0, 10.0) else if (exercise.equipment == Equipment.DUMBBELL) Units.stepMass(top, true, 2.0, 5.0) else Units.stepMass(top, true, 2.5, 5.0)
    }

    val KILO_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    val POUND_PLATES = listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)

    /** Plates for one side of the bar, heaviest first, and the weight that cannot be loaded (both sides). */
    fun plates(total: Double, bar: Double, sizes: List<Double> = KILO_PLATES): Pair<List<Double>, Double> {
        var side = (total - bar) / 2
        if (side < 0) return emptyList<Double>() to 0.0
        val plates = mutableListOf<Double>()
        for (p in sizes) {
            val n = floor(side / p + 1e-9).roundToInt()
            repeat(n) { plates += p }
            side -= n * p
        }
        return plates to side.coerceAtLeast(0.0) * 2
    }
}
