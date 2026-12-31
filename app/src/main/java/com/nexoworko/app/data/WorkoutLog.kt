package com.nexoworko.app.data

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId

/** Sets that were removed at [at], with their workouts as they were before, so all of it can be put back. */
@Serializable
data class Removed(val at: Long, val sets: List<SetEntry>, val sessions: List<Session>) {
    /** What is removed right after something else can be put back together with it. */
    fun and(more: Removed): Removed = if (more.at - at > TOGETHER_MS) more else Removed(more.at, sets + more.sets, (sessions + more.sessions).distinctBy { it.id })
    fun fresh(now: Long) = now - at < WorkoutLog.UNDO_MS

    /** The workout [now] is, or the one from before when it went away with its last set, with room for the sets again. */
    fun session(before: Session, now: Session?): Session {
        if (now == null) return before.copy(endedAt = before.endedAt ?: sets.filter { it.sessionId == before.id }.maxOf { it.createdAt })
        val end = now.endedAt ?: return now
        return now.copy(startedAt = minOf(now.startedAt, before.startedAt), endedAt = maxOf(end, before.endedAt ?: end))
    }

    companion object { const val TOGETHER_MS = 6_000L }
}

/** Sums and changes for workouts that are over. */
object WorkoutLog {
    class Totals(val workouts: Int, val days: Int, val sets: Int, val volume: Double, val time: Long)

    /** A workout stays open this long after the last thing done in it. Then its list is archived, and the next set starts a new one. */
    const val GAP = 3 * Fasting.HOUR

    /** When the last thing in it was done. An end long after the last set was written by the user, so it counts. */
    fun lastIn(s: Session, sets: List<SetEntry>): Long {
        val set = sets.maxOfOrNull { it.createdAt } ?: return s.endedAt ?: s.startedAt
        return s.endedAt?.takeIf { it - set > 46 * Fasting.MINUTE } ?: set
    }

    /** The workout that something done at [at] belongs to, or null when it starts a new one. */
    fun sessionFor(at: Long, sessions: List<Session>, setsOf: (Long) -> List<SetEntry>): Session? = sessions.mapNotNull { s ->
        val sets = setsOf(s.id)
        val from = minOf(s.startedAt, sets.minOfOrNull { it.createdAt } ?: s.startedAt)
        val until = lastIn(s, sets)
        (s to if (at < from) from - at else (at - until).coerceAtLeast(0)).takeIf { it.second <= GAP }
    }.minWithOrNull(compareBy({ it.second }, { -it.first.startedAt }))?.first

    /** The workout whose list is open: the running one, or the one that something done [now] would be added to. */
    fun current(now: Long, sessions: List<Session>, setsOf: (Long) -> List<SetEntry>): Session? {
        val open = sessions.filter { it.startedAt <= now && closesAt(it, setsOf(it.id)) > now }
        return open.firstOrNull { it.endedAt == null } ?: open.filter { setsOf(it.id).isNotEmpty() }.maxByOrNull { lastIn(it, setsOf(it.id)) }
    }

    /** When the list of [s] is archived, if nothing more is done. */
    fun closesAt(s: Session, sets: List<SetEntry>): Long = lastIn(s, sets) + GAP

    /** How long a widget offers to take back what was logged last. */
    const val UNDO_MS = 10 * Fasting.MINUTE

    /** "Bench Press 80 kg × 8", "3 sets of Squat" or "4 sets: Squat, Plank", for what is about to be taken back. */
    fun told(sets: List<SetEntry>, exercise: (String) -> Exercise?): String {
        val names = sets.map { it.exerciseId }.distinct().map { exercise(it)?.name ?: "unknown exercise" }
        return when {
            sets.isEmpty() -> ""
            sets.size == 1 -> "${names[0]} ${sets[0].describe(exercise(sets[0].exerciseId)?.kind ?: Kind.WEIGHT)}"
            names.size == 1 -> "${sets.size} sets of ${names[0]}"
            else -> "${sets.size} sets: ${names.joinToString(", ")}"
        }
    }

    /** Sets that are alike and follow each other, as one line. */
    fun lines(sets: List<SetEntry>): List<List<SetEntry>> {
        val out = mutableListOf<MutableList<SetEntry>>()
        for (s in sets) {
            val l = out.lastOrNull()?.last()
            if (l != null && l.exerciseId == s.exerciseId && l.weightKg == s.weightKg && l.reps == s.reps && l.seconds == s.seconds && l.distanceKm == s.distanceKm && l.warmup == s.warmup && l.marks == s.marks) out.last() += s
            else out += mutableListOf(s)
        }
        return out
    }

    /** Why a workout cannot have been from [start] to [end], or null. */
    fun problem(start: Long, end: Long?, now: Long): String? = when {
        start > now -> "The start is in the future"
        end == null -> null
        end <= start -> "It ends before it starts"
        end > now + Fasting.MINUTE -> "The end is in the future"
        end - start > 12 * Fasting.HOUR -> "That is more than 12 hours"
        else -> null
    }

    /** The sets of a workout that now goes from [start] to [end]. They keep their order and distance as far as they fit. */
    fun moved(sets: List<SetEntry>, from: Long, start: Long, end: Long): List<SetEntry> =
        sets.map { it.copy(createdAt = (it.createdAt + start - from).coerceIn(start, maxOf(start, end))) }

    /** Workouts that began on one of the days from [from] and before [until]. One without sets is no workout. */
    fun totals(from: LocalDate, until: LocalDate, sessions: List<Session>, setsOf: (Long) -> List<SetEntry>, factor: (String) -> Int, zone: ZoneId = ZoneId.systemDefault()): Totals {
        val list = sessions.filter { s -> s.startedAt.toDate(zone).let { it >= from && it < until } && setsOf(s.id).isNotEmpty() }
        val sets = list.flatMap { setsOf(it.id) }.filter { !it.warmup }
        return Totals(
            list.size, list.map { it.startedAt.toDate(zone) }.distinct().size, sets.size, sets.sumOf { it.weightKg * it.reps * factor(it.exerciseId) },
            list.sumOf { ((it.endedAt ?: setsOf(it.id).last().createdAt) - it.startedAt).coerceAtLeast(0) },
        )
    }
}

/** One reading of the scale or the tape. */
data class Reading(val id: Long, val value: Double, val at: Long)

object Readings {
    /** The reading the same day as [at], which a new one replaces. */
    fun sameDay(all: List<Reading>, at: Long, except: Long = 0, zone: ZoneId = ZoneId.systemDefault()): Reading? =
        all.firstOrNull { it.id != except && it.at.toDate(zone) == at.toDate(zone) }

    /** When a reading from [day] was made: now for today, and noon for earlier days. */
    fun time(day: LocalDate, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        if (day == now.toDate(zone)) now else day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    /** The change over the last [days] days, from the reading closest to the start of them. Null without anything to compare. */
    fun change(all: List<Reading>, days: Long, now: Long): Double? {
        val last = all.lastOrNull() ?: return null
        val first = all.firstOrNull { it.at >= now - days * 24 * Fasting.HOUR } ?: return null
        return (last.value - first.value).takeIf { first.id != last.id }
    }
}
