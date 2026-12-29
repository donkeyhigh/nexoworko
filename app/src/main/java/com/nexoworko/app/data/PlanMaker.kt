package com.nexoworko.app.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Turns a body goal into a week with something to do every day, without any AI. */
object PlanMaker {
    private class Day(val title: String, vararg names: String) { val ids = names.map(Catalog::slug) }

    private val fullA = Day("Full body A", "Leg Press", "Dumbbell Bench Press", "Seated Cable Row", "Lateral Raise", "Plank")
    private val fullB = Day("Full body B", "Goblet Squat", "Lat Pulldown", "Dumbbell Shoulder Press", "Lying Leg Curl", "Dead Bug")
    private val fullC = Day("Full body C", "Hip Thrust", "Chest Press Machine", "Machine Row", "Leg Extension", "Side Plank")
    private val upperA = Day("Upper body A", "Dumbbell Bench Press", "Seated Cable Row", "Lateral Raise", "Dumbbell Curl", "Triceps Pushdown")
    private val lowerA = Day("Legs and core A", "Leg Press", "Lying Leg Curl", "Standing Calf Raise", "Plank", "Dead Bug")
    private val upperB = Day("Upper body B", "Dumbbell Shoulder Press", "Lat Pulldown", "Chest Press Machine", "Hammer Curl", "Rope Pushdown")
    private val lowerB = Day("Legs and core B", "Goblet Squat", "Hip Thrust", "Leg Extension", "Side Plank", "Crunch")
    private val core = Day("Core and back", "Plank", "Dead Bug", "Machine Row", "Back Extension", "Pallof Press")

    private fun days(workouts: Int): Map<Int, Day> = when (workouts) {
        2 -> mapOf(1 to fullA, 4 to fullB)
        3 -> mapOf(1 to fullA, 3 to fullB, 5 to fullC)
        4 -> mapOf(1 to upperA, 2 to lowerA, 4 to upperB, 5 to lowerB)
        else -> mapOf(1 to upperA, 2 to lowerA, 3 to core, 5 to upperB, 6 to lowerB)
    }
    internal val all = listOf(fullA, fullB, fullC, upperA, lowerA, upperB, lowerB, core).flatMap { it.ids }

    /** [light] tells which exercises are so easy to load that they need more reps. */
    fun week(goal: BodyGoal, exercises: Map<String, Exercise>, unsafe: (Exercise) -> Boolean, instead: (Exercise) -> List<Exercise>, light: (Exercise) -> Boolean = { false }): List<WeekDay> {
        val level = goal.level
        // Growing takes fewer and heavier reps than getting leaner.
        val reps = if (goal.list.any { it.to > it.from }) 8 else 12
        val walk = "${level.minutes} minute brisk walk"
        return (1..7).map { n ->
            val day = days(level.workouts)[n] ?: return@map WeekDay(n, "Rest and walk", walk.replaceFirstChar(Char::uppercase))
            val used = mutableSetOf<String>()
            val items = day.ids.mapNotNull(exercises::get).mapNotNull { e ->
                val safe = if (!unsafe(e)) e else instead(e).firstOrNull { !unsafe(it) && it.id !in used && it.kind != Kind.CARDIO } ?: return@mapNotNull null
                if (!used.add(safe.id)) null
                else if (safe.kind == Kind.TIMED) PlanItem(safe.id, 3, seconds = 30) else PlanItem(safe.id, 3, if (light(safe)) 15 else reps)
            }
            WeekDay(n, day.title, "All sets with good form, then a $walk").with(items)
        }
    }

    /** The same week with everything that is unsafe swapped, or left out when nothing can replace it. */
    fun around(week: List<WeekDay>, exercises: Map<String, Exercise>, unsafe: (Exercise) -> Boolean, instead: (Exercise) -> List<Exercise>): List<WeekDay> = week.map { day ->
        val old = day.list
        if (old.none { i -> exercises[i.id]?.let(unsafe) == true }) return@map day
        val used = old.map { it.id }.toMutableSet()
        day.with(old.mapNotNull { i ->
            val e = exercises[i.id]
            if (e == null || !unsafe(e)) i
            else instead(e).firstOrNull { !unsafe(it) && it.id !in used && (it.kind == Kind.CARDIO) == (e.kind == Kind.CARDIO) }?.let { used += it.id; i.swapped(it) }
        })
    }

    /** What belongs to a date from today on: the day in the week plan, until the goal is due. */
    fun on(date: LocalDate, week: List<WeekDay>, goal: BodyGoal?): WeekDay? =
        week.firstOrNull { it.day == date.dayOfWeek.value }?.takeIf { goal == null || date.toEpochDay() <= goal.endDay }

    /** Once a week it is time to measure. Gives the number of the week, or null on other days. */
    fun measuring(date: LocalDate, goal: BodyGoal?): Int? {
        if (goal == null || date.toEpochDay() > goal.endDay) return null
        val days = ChronoUnit.DAYS.between(LocalDate.ofEpochDay(goal.startDay), date)
        return if (days > 0 && days % 7 == 0L) (days / 7).toInt() else null
    }

    /** Where each measure should be on [date] when the change is even. */
    fun aim(date: LocalDate, goal: BodyGoal): List<Pair<Measure, Double>> {
        val part = ((date.toEpochDay() - goal.startDay).toDouble() / (goal.endDay - goal.startDay).coerceAtLeast(1)).coerceIn(0.0, 1.0)
        return goal.list.map { it.measure to it.from + (it.to - it.from) * part }
    }
}
