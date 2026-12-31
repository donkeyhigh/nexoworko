package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/** A period without food. It is still running while [endedAt] is null, and at most one is. */
@Serializable
@Entity(tableName = "fasts")
data class Fast(@PrimaryKey(autoGenerate = true) val id: Long = 0, val startedAt: Long, val endedAt: Long? = null) {
    fun covers(at: Long) = at >= startedAt && at < (endedAt ?: Long.MAX_VALUE)
    fun length(now: Long) = ((endedAt ?: now) - startedAt).coerceAtLeast(0)
}

object Fasting {
    /** A workout is fasted when it was opened during a fast, or when the fast began before the first set. */
    fun during(f: Fast, start: Long, firstSet: Long?) = f.covers(start) || firstSet != null && f.startedAt >= start && f.covers(firstSet)

    /** The workouts that change between fasted and not when [old] becomes [new]. [firstSet] is by workout. */
    fun marked(old: Fast?, new: Fast?, sessions: List<Session>, firstSet: Map<Long, Long>): List<Session> = sessions.mapNotNull { s ->
        val now = new != null && during(new, s.startedAt, firstSet[s.id])
        s.copy(fasted = now).takeIf { (old != null && during(old, s.startedAt, firstSet[s.id])) != now }
    }

    const val MINUTE = 60_000L
    const val HOUR = 60 * MINUTE

    /** The goals to pick from, in hours. */
    val GOALS = 8..24

    fun goalAt(f: Fast, goal: Int) = f.startedAt + goal * HOUR
    fun reached(f: Fast, goal: Int, now: Long) = f.length(now) >= goal * HOUR

    /** "5 h 10 min left", or null when the goal is reached. */
    fun left(f: Fast, goal: Int, now: Long): String? = (goalAt(f, goal) - now).takeIf { it > 0 }?.let { "${describe(it + MINUTE - 1)} left" }

    /** How many of the fasts that ended in [range] reached the goal, and how many there were. One still on its way is left out. */
    fun score(range: LongRange, all: List<Fast>, goal: Int, now: Long): Pair<Int, Int> =
        all.filter { (it.endedAt ?: now) in range && (it.endedAt != null || reached(it, goal, now)) }.let { l -> l.count { reached(it, goal, now) } to l.size }

    /** Days in a row with a fast that reached the goal. Today does not break it before the day is over. */
    fun streak(all: List<Fast>, goal: Int, now: Long): Int {
        val days = all.filter { reached(it, goal, now) }.map { (it.endedAt ?: now).toDate() }.toSet()
        val today = now.toDate()
        return generateSequence(if (today in days) today else today.minusDays(1)) { it.minusDays(1) }.takeWhile { it in days }.count()
    }

    /** "16 h 30 min". */
    fun describe(ms: Long): String {
        val minutes = ms / MINUTE
        return listOfNotNull("${minutes / 60} h".takeIf { minutes >= 60 }, "${minutes % 60} min".takeIf { minutes % 60 > 0 || minutes < 60 }).joinToString(" ")
    }

    // Short clocks count the minutes the phone's own clock has passed since the start. A widget can only follow that clock,
    // and this way it shows the same as the app at every moment.
    private fun minutes(f: Fast, now: Long) = (Math.floorDiv(f.endedAt ?: now, MINUTE) - Math.floorDiv(f.startedAt, MINUTE)).coerceAtLeast(0)
    /** Whole days so far. */
    fun days(f: Fast, now: Long): Long = minutes(f, now) / 1440
    /** "05:37" on the first day, then "01:02:15" with the days in front. */
    fun short(f: Fast, now: Long): String = dayPart(f, now) + minutes(f, now).let { "%02d:%02d".format(Locale.US, it / 60 % 24, it % 60) }
    /** What stands in front of the hours: nothing on the first day, then "01:". */
    fun dayPart(f: Fast, now: Long): String = days(f, now).let { if (it == 0L) "" else "%02d:".format(Locale.US, it) }
    /** "1 day 2 hours 15 minutes", to be read out loud. */
    fun words(f: Fast, now: Long): String = minutes(f, now).let { m ->
        listOf(m / 1440 to "day", m / 60 % 24 to "hour", m % 60 to "minute").filter { it.first > 0 }.ifEmpty { listOf(0L to "minute") }.joinToString(" ") { (n, unit) -> "$n $unit${if (n == 1L) "" else "s"}" }
    }
    /** The time zone in which it was midnight when [f] began, so an ordinary clock shows how long it has lasted. */
    fun zone(f: Fast): String {
        val past = Math.floorMod(-Math.floorDiv(f.startedAt, MINUTE), 1440L).let { if (it > 720) it - 1440 else it }
        return "GMT%s%02d:%02d".format(Locale.US, if (past < 0) "-" else "+", Math.abs(past) / 60, Math.abs(past) % 60)
    }
    /** When the next whole day of [f] is over and [dayPart] changes. */
    fun nextDay(f: Fast, now: Long): Long = (Math.floorDiv(f.startedAt, MINUTE) + (days(f, now) + 1) * 1440) * MINUTE

    /** "16:30:05", for a running clock. */
    fun clock(ms: Long): String = (ms / 1000).let { "%d:%02d:%02d".format(Locale.US, it / 3600, it / 60 % 60, it % 60) }

    /** Why [f] cannot be saved, or null. Fasts may touch each other but not overlap. */
    fun problem(f: Fast, all: List<Fast>, now: Long): String? {
        val end = f.endedAt ?: Long.MAX_VALUE
        return when {
            f.startedAt > now -> "The start is in the future"
            f.endedAt != null && f.endedAt > now -> "The end is in the future"
            end <= f.startedAt -> "It ends before it starts"
            // A clock picks whole minutes, so less than one does not count.
            all.any { it.id != f.id && f.startedAt < (it.endedAt ?: Long.MAX_VALUE) - MINUTE && it.startedAt < end - MINUTE } -> "It overlaps another fast"
            else -> null
        }
    }

    /** Whole hours of each fast that ended on [day], for the calendar. The running one counts today. */
    fun hours(day: LocalDate, all: List<Fast>, now: Long): List<Int> = bounds(day, day.plusDays(1)).let { range ->
        all.filter { (it.endedAt ?: now) in range }.sortedBy { it.startedAt }.map { Math.round(it.length(now) / HOUR.toDouble()).toInt() }.filter { it > 0 }
    }

    fun bounds(from: LocalDate, until: LocalDate, zone: ZoneId = ZoneId.systemDefault()): LongRange =
        from.atStartOfDay(zone).toInstant().toEpochMilli() until until.atStartOfDay(zone).toInstant().toEpochMilli()

    /** The fasts that touch [range], newest first. */
    fun within(range: LongRange, all: List<Fast>, now: Long): List<Fast> =
        all.filter { it.startedAt <= range.last && (it.endedAt ?: now) > range.first }.sortedByDescending { it.startedAt }

    /** How much of [range] was fasted. A fast through the night counts for both days. */
    fun total(range: LongRange, all: List<Fast>, now: Long): Long =
        all.sumOf { (minOf(it.endedAt ?: now, range.last + 1) - maxOf(it.startedAt, range.first)).coerceAtLeast(0) }

    class Totals(val days: Int, val time: Long) { val perDay get() = if (days == 0) 0 else time / days }

    /** Sums the fasts that ended from [from] and before [until], each with its whole length, as the calendar shows them. */
    fun totals(from: LocalDate, until: LocalDate, all: List<Fast>, now: Long): Totals {
        val list = bounds(from, until).let { range -> all.filter { (it.endedAt ?: now) in range } }
        return Totals(list.map { (it.endedAt ?: now).toDate() }.distinct().size, list.sumOf { it.length(now) })
    }
    fun hoursText(ms: Long) = "${Math.round(ms / HOUR.toDouble())} h"

    /** The fasted parts of [range], from 0 to 1. */
    fun parts(range: LongRange, all: List<Fast>, now: Long): List<Pair<Float, Float>> {
        val length = (range.last + 1 - range.first).toFloat()
        return within(range, all, now).map { ((it.startedAt - range.first) / length).coerceAtLeast(0f) to (((it.endedAt ?: now) - range.first) / length).coerceAtMost(1f) }
    }
}

/** Changes to the fasts, from the app, the widgets and the voice. Workouts begun during a fast are marked as fasted. */
class FastLog(private val dao: GymDao, private val changed: suspend () -> Unit = {}) {
    private val lock = Mutex()

    private suspend fun change(what: suspend () -> String?): String? = lock.withLock { what() }.also { if (it == null) changed() }

    /** Each returns why it did not work, or null. */
    suspend fun start(at: Long): String? = change {
        if (dao.allFasts().any { it.endedAt == null }) "You are already fasting" else store(Fast(startedAt = at))
    }

    suspend fun stop(at: Long): String? = change {
        val f = dao.allFasts().firstOrNull { it.endedAt == null } ?: return@change "You are not fasting"
        // Started by mistake and stopped again.
        if (at - f.startedAt in 0 until Fasting.MINUTE) remove(f) else store(f.copy(endedAt = at))
    }

    suspend fun save(f: Fast): String? = change { store(f) }
    suspend fun delete(f: Fast): String? = change { remove(f) }

    private suspend fun store(f: Fast): String? {
        val all = dao.allFasts()
        Fasting.problem(f, all, System.currentTimeMillis())?.let { return it }
        dao.put(f)
        mark(all.firstOrNull { it.id == f.id && f.id != 0L }, f)
        return null
    }

    private suspend fun remove(f: Fast): String? {
        dao.deleteFast(f.id)
        mark(f, null)
        return null
    }

    /** Only workouts that the change moves in or out, so what the user set by hand stays. */
    private suspend fun mark(old: Fast?, new: Fast?) {
        val first = dao.allSets().groupBy { it.sessionId }.mapValues { (_, l) -> l.minOf { it.createdAt } }
        Fasting.marked(old, new, dao.allSessions(), first).forEach { dao.update(it) }
    }
}
