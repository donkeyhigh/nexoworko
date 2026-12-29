package com.nexoworko.app.data

import java.time.LocalDate
import java.time.ZoneId

/** Sums and changes for workouts that are over. */
object WorkoutLog {
    class Totals(val workouts: Int, val days: Int, val sets: Int, val volume: Double, val time: Long)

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
