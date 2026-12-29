package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.round
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * What can be measured with a scale and a tape. [down] and [up] are what a steady, medium effort changes in a week, in
 * centimeters: rough averages, since people differ a lot. Weight goes by body weight instead.
 */
enum class Measure(val label: String, val down: Double, val up: Double, val range: ClosedFloatingPointRange<Double>) {
    HEIGHT("Height", 0.0, 0.0, 120.0..230.0),
    WEIGHT("Weight", 0.0, 0.0, 30.0..300.0),
    WAIST("Waist", 0.5, 0.25, 45.0..200.0),
    HIPS("Hips", 0.4, 0.2, 50.0..200.0),
    CHEST("Chest", 0.4, 0.2, 50.0..200.0),
    ARM("Upper arm", 0.1, 0.08, 15.0..70.0),
    THIGH("Thigh", 0.2, 0.15, 25.0..110.0);

    /** Stored as kilos and centimeters, shown in the units from Settings. */
    fun shown(v: Double): Double = if (this == WEIGHT) Units.shown(v) else if (Units.distance == DistanceUnit.METRIC) v else round(v / INCH * 10) / 10
    fun stored(v: Double): Double = if (this == WEIGHT) Units.kg(v) else if (Units.distance == DistanceUnit.METRIC) v else v * INCH
    val unit: String get() = if (this == WEIGHT) Units.weight.label else if (Units.distance == DistanceUnit.METRIC) "cm" else "in"
    fun describe(v: Double): String = "${(round(shown(v) * 10) / 10).trim()} $unit"

    companion object {
        private const val INCH = 2.54
        val goals = entries - HEIGHT
    }
}

/** One reading of the tape. Weight has its own table. */
@Serializable
@Entity(tableName = "measurements")
data class Measurement(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val value: Double, val createdAt: Long)

/** The body the user is working towards. There is only one at a time. */
@Serializable
@Entity(tableName = "body_goal")
data class BodyGoal(
    /** Name of a [Measure] to where it was and where it should be. */
    val changes: String,
    /** Name of an [Effort]. */
    val effort: String,
    val startDay: Long,
    val endDay: Long,
    @PrimaryKey val id: Int = 1,
) {
    val list: List<Change> get() = runCatching { Json.decodeFromString<List<Change>>(changes) }.getOrDefault(emptyList())
    val level: Effort get() = Effort.entries.firstOrNull { it.name == effort } ?: Effort.MEDIUM

    companion object {
        fun of(list: List<Change>, effort: Effort, start: LocalDate, end: LocalDate) = BodyGoal(Json.encodeToString(list), effort.name, start.toEpochDay(), end.toEpochDay())
    }
}

@Serializable
data class Change(val measure: Measure, val from: Double, val to: Double) {
    /** How far along, from 0 to 1. */
    fun progress(now: Double): Float = ((now - from) / (to - from)).toFloat().coerceIn(0f, 1f)
    fun reached(now: Double): Boolean = if (to < from) now <= to + 0.05 else now >= to - 0.05
}

/** [factor] is the speed compared with a medium effort. */
enum class Effort(val label: String, val factor: Double, val workouts: Int, val minutes: Int) {
    LOW("Low", 0.5, 2, 20), MEDIUM("Medium", 1.0, 3, 30), HIGH("High", 1.5, 4, 40), INTENSE("Intense", 2.0, 5, 50),
}

/** Rough estimates of how long a change takes, and what is too fast to be healthy. */
object BodyPlan {
    /** Change in a week with a medium effort. Losing weight never goes faster than 1% of it, or one kilo, in a week. */
    fun rate(c: Change): Double = when {
        c.measure == Measure.WEIGHT && c.to < c.from -> (c.from * 0.005).coerceAtMost(0.5)
        c.measure == Measure.WEIGHT -> c.from * 0.002
        c.to < c.from -> c.measure.down
        else -> c.measure.up
    }

    /** The slowest change decides. [speed] is what the equipment allows, where 1 is a full gym. */
    fun weeks(changes: List<Change>, factor: Double, speed: (Change) -> Double = { 1.0 }): Double = changes.maxOfOrNull { abs(it.to - it.from) / rate(it) / factor / speed(it) } ?: 0.0

    fun end(changes: List<Change>, effort: Effort, today: LocalDate, speed: (Change) -> Double = { 1.0 }): LocalDate = today.plusDays(ceil(weeks(changes, effort.factor, speed) * 7).toLong().coerceAtLeast(1))

    /** The least effort that gets there by [end], or null when nothing healthy does. */
    fun effortFor(changes: List<Change>, today: LocalDate, end: LocalDate, speed: (Change) -> Double = { 1.0 }): Effort? {
        val days = end.toEpochDay() - today.toEpochDay()
        return Effort.entries.firstOrNull { end(changes, it, today, speed).toEpochDay() - today.toEpochDay() <= days }
    }

    /** Why these numbers cannot be a goal, or null. */
    fun problem(changes: List<Change>, height: Double?): String? {
        changes.forEach { c -> if (c.from !in c.measure.range || c.to !in c.measure.range) return "Check the numbers for ${c.measure.label.lowercase()}" }
        if (height != null && height !in Measure.HEIGHT.range) return "Check your height"
        val loss = changes.firstOrNull { it.measure == Measure.WEIGHT && it.to < it.from }
        val waist = changes.firstOrNull { it.measure == Measure.WAIST && it.to < it.from }
        if (loss == null && waist == null) return null
        if (height == null) return "Add your height, so the app can check that the goal is healthy"
        val lightest = lightest(height)
        return when {
            loss != null && loss.to < lightest -> "That is below a healthy weight for your height. Choose ${Measure.WEIGHT.describe(ceil(lightest * 2) / 2)} or more"
            waist != null && waist.to < height * 0.4 -> "That waist is too small for your height. Choose ${Measure.WAIST.describe(ceil(height * 0.4))} or more"
            else -> null
        }
    }

    /** A body mass index of 18.5, where underweight starts for adults. */
    private fun lightest(height: Double) = 18.5 * height * height / 10_000

    fun about(weeks: Double): String = when {
        weeks < 1.5 -> "about a week"
        weeks < 13 -> "about ${round(weeks).toInt()} weeks"
        weeks < 104 -> "about ${round(weeks / 4.345).toInt()} months"
        else -> "about ${(round(weeks / 52.14 * 2) / 2).trim()} years"
    }

    /** "0.5 kg a week" for a change over [weeks]. */
    fun amount(c: Change, weeks: Double, days: Double): String {
        val v = abs(c.measure.shown(c.to) - c.measure.shown(c.from)) / (weeks * 7) * days
        val digits = if (v < 0.095) 100 else 10
        return "${(round(v * digits) / digits).trim()} ${c.measure.unit}"
    }
}
