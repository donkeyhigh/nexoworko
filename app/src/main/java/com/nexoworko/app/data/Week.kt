package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** From here on a planned effort is counted in minutes, not in sets. */
private const val LONG = 300

/** One exercise in a day of the week plan. [or] is another exercise the user can still choose instead. */
@Serializable
data class PlanItem(val id: String, val sets: Int = 3, val reps: Int = 0, val seconds: Int = 0, val or: String = "") {
    fun describe(): String {
        val amount = if (seconds >= LONG) "${seconds / 60} min" else if (seconds > 0) "$seconds s" else "$reps"
        return if (sets == 1 && seconds > 0) amount else "$sets × $amount"
    }

    /** The same work with [other], in seconds or reps depending on how that is measured. */
    fun swapped(other: Exercise): PlanItem = when {
        other.kind == Kind.TIMED && seconds == 0 -> copy(id = other.id, or = "", reps = 0, seconds = 30)
        other.kind != Kind.TIMED && other.kind != Kind.CARDIO && reps == 0 -> copy(id = other.id, or = "", reps = 10, seconds = 0)
        else -> copy(id = other.id, or = "")
    }

    /** Sets done, at most as many as planned. A long effort is measured in time, since it may be split up. */
    fun done(logged: List<SetEntry>): Int {
        val mine = logged.filter { it.exerciseId == id && !it.warmup }
        if (seconds < LONG) return mine.size.coerceAtMost(sets)
        // Distance without a time still says it was done.
        val full = mine.count { it.seconds == 0 && it.distanceKm > 0 }
        return (full + (mine.sumOf { it.seconds } / (seconds * 0.9)).toInt()).coerceAtMost(sets)
    }
}

/** One day of the week plan that repeats every week. A day without exercises is for rest and is ticked off by hand. */
@Serializable
@Entity(tableName = "week_days")
data class WeekDay(
    /** ISO weekday, Monday = 1. */
    @PrimaryKey val day: Int,
    val title: String,
    val goal: String,
    val items: String = "[]",
    /** The date, as days since 1970, when a rest day was last ticked off. */
    val doneOn: Long = 0,
) {
    val list: List<PlanItem> get() = runCatching { Json.decodeFromString<List<PlanItem>>(items) }.getOrDefault(emptyList())
    val name: String get() = DayOfWeek.of(day).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    /** What a workout started from this day is called, so it counts here even on another date. */
    val session: String get() = "$name · $title"

    fun with(list: List<PlanItem>) = copy(items = Json.encodeToString(list))
    fun plan() = Plan("week-$day", session, list.map { it.id })
}

/** The list with the one at [from] put at [to]. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = if (from !in indices || to !in indices) this else toMutableList().apply { add(to, removeAt(from)) }

object Week {
    const val REST = "Rest day"
    val empty: List<WeekDay> get() = (1..7).map { WeekDay(it, REST, "") }

    /** Puts [item] last on [day], in the place of the same exercise if it is there. A rest day becomes a training day. */
    fun add(week: List<WeekDay>, day: Int, item: PlanItem): List<WeekDay> = week.map { d ->
        if (d.day != day) d else d.with(d.list.filter { it.id != item.id } + item).let { if (d.list.isEmpty() && d.title == REST) it.copy(title = "Training") else it }
    }

    fun remove(week: List<WeekDay>, day: Int, item: PlanItem): List<WeekDay> = week.map { if (it.day == day) it.with(it.list - item) else it }

    /** The two days trade everything but their place in the week. */
    fun swap(week: List<WeekDay>, a: Int, b: Int): List<WeekDay> {
        val x = week.firstOrNull { it.day == a } ?: return week
        val y = week.firstOrNull { it.day == b } ?: return week
        return week.map { when (it.day) { a -> y.copy(day = a, doneOn = 0); b -> x.copy(day = b, doneOn = 0); else -> it } }
    }

    /** The sets of this week that belong to [day]: from a workout started from it, otherwise from its date. */
    fun sets(day: WeekDay, week: List<WeekDay>, sets: List<SetEntry>, sessions: Map<Long, Session>, today: LocalDate): List<SetEntry> {
        val start = today.weekStart()
        val names = week.associate { it.session to it.day }
        return sets.filter { s ->
            val date = s.createdAt.toDate()
            !date.isBefore(start) && !date.isAfter(start.plusDays(6)) && (names[sessions[s.sessionId]?.name] ?: date.dayOfWeek.value) == day.day
        }
    }

    /** Sets done and sets planned. */
    fun progress(day: WeekDay, sets: List<SetEntry>): Pair<Int, Int> = day.list.let { l -> l.sumOf { it.done(sets) } to l.sumOf { it.sets } }

    fun rested(day: WeekDay, today: LocalDate): Boolean = day.doneOn >= today.weekStart().toEpochDay()

    /** The next exercise the user can choose between two for. */
    fun choice(week: List<WeekDay>): Pair<WeekDay, PlanItem>? = week.firstNotNullOfOrNull { d -> d.list.firstOrNull { it.or.isNotEmpty() }?.let { d to it } }
    fun choices(week: List<WeekDay>): Int = week.sumOf { d -> d.list.count { it.or.isNotEmpty() } }

    /** Settles the choice for [item] on [day] with [picked]. */
    fun pick(week: List<WeekDay>, day: Int, item: PlanItem, picked: Exercise): List<WeekDay> =
        week.map { d -> if (d.day != day) d else d.with(d.list.map { if (it == item) it.swapped(picked) else it }) }

    fun settle(week: List<WeekDay>): List<WeekDay> = week.map { d -> d.with(d.list.map { it.copy(or = "") }) }
}
