package com.nexoworko.app.calendar

import com.nexoworko.app.data.PlanMaker
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import com.nexoworko.app.ui.GymData
import java.time.LocalDate

/** One entry for the phone's calendar. [minute] is the time of day, or null for the whole day. */
data class Entry(
    val title: String, val text: String, val date: LocalDate, val minute: Int? = null, val minutes: Int = 60,
    /** Repeats every week, up to and including [until] when there is one. */
    val weekly: Boolean = false, val until: LocalDate? = null,
)

/** The app's calendar as plain entries: workouts that are done and what is planned. */
object Agenda {
    private const val DAYS_BACK = 365L

    /** Body measurements are left out, since every app with access to the calendar can read it. */
    fun entries(d: GymData, reminderMinute: Int, today: LocalDate): List<Entry> {
        val done = d.sessions.filter { it.endedAt != null && !it.startedAt.toDate().isBefore(today.minusDays(DAYS_BACK)) }.mapNotNull { s ->
            val sets = d.setsBySession[s.id].orEmpty().filter { !it.warmup }
            if (sets.isEmpty()) return@mapNotNull null
            val start = java.time.Instant.ofEpochMilli(s.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
            val text = sets.groupBy { it.exerciseId }.mapNotNull { (id, list) -> d.exerciseById[id]?.let { e -> "${e.name}: ${Stats.best(list)?.describe(e.kind)}, ${list.size} set${if (list.size == 1) "" else "s"}" } }
            Entry("✓ ${s.name.ifEmpty { "Workout" }}", text.joinToString("\n"), s.startedAt.toDate(), start.hour * 60 + start.minute, ((s.endedAt!! - s.startedAt) / 60_000).toInt().coerceIn(10, 600))
        }
        // A day that is already trained does not need its plan as well.
        val first = if (d.sessions.any { it.startedAt.toDate() == today && d.setsBySession[it.id].orEmpty().isNotEmpty() }) today.plusDays(1) else today
        val end = d.bodyGoal?.let { LocalDate.ofEpochDay(it.endDay) }
        val planned = (0L..6L).mapNotNull { n ->
            val date = first.plusDays(n)
            val day = PlanMaker.on(date, d.week, d.bodyGoal) ?: return@mapNotNull null
            val items = day.list.mapNotNull { i -> d.exerciseById[i.id]?.let { "${it.name} ${i.describe()}" } }
            // About three minutes a set with the rest, or the time that is planned.
            val minutes = day.list.sumOf { if (it.seconds >= 300) it.sets * it.seconds / 60 else it.sets * 3 }.coerceIn(15, 180)
            Entry(day.title, (listOf(day.goal).filter { it.isNotEmpty() } + items).joinToString("\n"), date, if (items.isEmpty()) null else reminderMinute, minutes, weekly = true, until = end)
        }
        val goal = d.bodyGoal ?: return done + planned
        val measure = generateSequence(LocalDate.ofEpochDay(goal.startDay).plusDays(7)) { it.plusDays(7) }.takeWhile { it.toEpochDay() < goal.endDay }.firstOrNull { !it.isBefore(today) }
        return done + planned + listOfNotNull(
            measure?.let { Entry("Weigh and measure", "Write it down under Body goals in nexoworko.", it, weekly = true, until = LocalDate.ofEpochDay(goal.endDay - 1)) },
            LocalDate.ofEpochDay(goal.endDay).takeIf { !it.isBefore(today) }?.let { Entry("Goal day", "Time to see how far you got.", it) },
        )
    }
}
