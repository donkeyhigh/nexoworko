package com.nexoworko.app.ui

import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.Reading
import com.nexoworko.app.data.Record
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Training, fasting and weight from [from] and before [until], both days. */
class MonthPart(val from: LocalDate, val until: LocalDate, val training: WorkoutLog.Totals, val fastedWorkouts: Int, val records: List<Record>, val muscles: List<Pair<Muscle, Int>>, val fasting: Fasting.Totals, val score: Pair<Int, Int>, val longest: Long) {
    val empty get() = training.workouts == 0 && fasting.days == 0
}

/** What a measurement was before the month, or first in it, and at the end. [start] is null with only one reading. */
class Change(val measure: Measure, val start: Reading?, val end: Reading) { val by get() = start?.let { end.value - it.value } }

/** One month and the one it is compared with. A month that is not over is compared with as many days of the other. */
class MonthReport(val now: MonthPart, val before: MonthPart, val running: Boolean, val goal: Int, val changes: List<Change>) {
    val month: LocalDate get() = now.from
    val weight get() = changes.firstOrNull { it.measure == Measure.WEIGHT }
    val empty get() = now.empty && changes.isEmpty()

    /** Title and text of the notification on the first of the next month. */
    fun notice(): Pair<String, String> {
        val name = month.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH))
        val t = now.training
        val text = listOfNotNull(
            if (t.volume > 0) "${Units.total(t.volume)} lifted" + (if (before.training.volume > 0) ", ${change(t.volume - before.training.volume, Units::total)} vs the month before." else ".") else null,
            now.records.size.takeIf { it > 0 }?.let { if (it == 1) "1 record." else "$it records." },
            now.fasting.takeIf { it.days > 0 }?.let { "Fasted ${Fasting.hoursText(it.time)} over ${it.days} day${if (it.days == 1) "" else "s"}." },
            weight?.by?.takeIf { abs(it) >= 0.05 }?.let { "Weight ${change(it, Measure.WEIGHT::describe)}." },
        ).joinToString(" ")
        return "Your $name: ${t.workouts} workout${if (t.workouts == 1) "" else "s"}" to text.ifEmpty { "Tap to see the month." }
    }

    /** The month as a picture. Body weight only comes along when the user asks for it. */
    fun card(d: GymData, withWeight: Boolean): ShareCard {
        val t = now.training
        val rows = listOfNotNull(
            now.fasting.takeIf { it.days > 0 }?.let { ShareCard.Row("Fasting", Fasting.hoursText(it.time), "${it.days} day${if (it.days == 1) "" else "s"} · ${now.score.first} of ${now.score.second} reached $goal h", null) },
            weight?.takeIf { withWeight }?.let { w -> ShareCard.Row("Weight", w.by?.let { change(it, Measure.WEIGHT::describe) } ?: Measure.WEIGHT.describe(w.end.value), "now ${Measure.WEIGHT.describe(w.end.value)}", null) },
            now.muscles.takeIf { it.isNotEmpty() }?.let { m -> ShareCard.Row("Most trained", m.first().first.label, m.drop(1).take(2).joinToString(", ") { it.first.label.lowercase() }.let { if (it.isEmpty()) "" else "then $it" }, null) },
        )
        val records = now.records.asReversed().distinctBy { it.set.exerciseId }.mapNotNull { r -> d.exerciseById[r.set.exerciseId]?.let { ShareCard.Row(it.name, r.set.describe(it.kind), "was ${r.before.describe(it.kind)}", "NEW RECORD") } }
        val room = ShareCard.MAX_ROWS - rows.size
        return ShareCard(
            month.format(monthName), if (running) "The month so far" else "Monthly report",
            listOfNotNull("${t.workouts}" to if (t.workouts == 1) "workout" else "workouts", Units.total(t.volume).split(' ').let { (n, unit) -> n to "$unit lifted" }.takeIf { t.volume > 0 }, "${now.records.size}" to if (now.records.size == 1) "record" else "records"),
            rows + records.take(room), (records.size - room).coerceAtLeast(0), Backdrops.pictures[Math.floorMod(month.monthValue, Backdrops.pictures.size)],
        )
    }

    companion object {
        /** "+1.2 kg" or "−1.2 kg". */
        fun change(by: Double, told: (Double) -> String) = (if (by < 0) "−" else "+") + told(abs(by))

        /** [month] is the first day of it. [year] compares with the same month last year. */
        fun of(d: GymData, month: LocalDate, goal: Int, now: Long, year: Boolean = false): MonthReport {
            val today = now.toDate()
            val running = month.plusMonths(1) > today
            val until = if (running) today.plusDays(1) else month.plusMonths(1)
            val other = if (year) month.minusYears(1) else month.minusMonths(1)
            val end = other.plusMonths(1)
            val records = Stats.allRecords(d.sets) { d.exerciseById[it]?.kind }
            fun part(from: LocalDate, to: LocalDate): MonthPart {
                val range = Fasting.bounds(from, to)
                val sessions = d.sessions.filter { it.startedAt in range && d.setsBySession[it.id].orEmpty().isNotEmpty() }
                val fasts = d.fasts.filter { (it.endedAt ?: now) in range }
                return MonthPart(
                    from, to, WorkoutLog.totals(from, to, d.sessions, { d.setsBySession[it].orEmpty() }, d::factor), sessions.count { it.fasted },
                    records.filter { it.set.createdAt in range },
                    d.sets.filter { !it.warmup && it.createdAt in range }.mapNotNull { d.exerciseById[it.exerciseId]?.muscle }.groupingBy { it }.eachCount().toList().sortedByDescending { it.second },
                    Fasting.totals(from, to, d.fasts, now), Fasting.score(range, d.fasts, goal, now), fasts.maxOfOrNull { it.length(now) } ?: 0,
                )
            }
            val range = Fasting.bounds(month, until)
            val changes = (Measure.entries - Measure.HEIGHT).mapNotNull { m -> change(d.readings(m), range)?.let { Change(m, it.first, it.second) } }
            return MonthReport(part(month, until), part(other, if (running) minOf(end, other.plusDays(until.toEpochDay() - month.toEpochDay())) else end), running, goal, changes)
        }

        /** From the last reading in the month before, or else the first in this one, to the last. [all] is oldest first. */
        fun change(all: List<Reading>, range: LongRange): Pair<Reading?, Reading>? {
            val end = all.lastOrNull { it.at in range } ?: return null
            val start = all.lastOrNull { it.at < range.first && it.at >= range.first - 31 * 24 * Fasting.HOUR } ?: all.first { it.at in range }
            return start.takeIf { it.id != end.id } to end
        }
    }
}
