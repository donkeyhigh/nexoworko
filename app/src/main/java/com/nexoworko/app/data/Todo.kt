package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** An exercise on the user's list for this workout. Whether it is done always follows from the log, so undo works. */
@Serializable
@Entity(tableName = "todos")
data class Todo(
    @PrimaryKey val exerciseId: String,
    val sets: Int = 1,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val seconds: Int = 0,
    val distanceKm: Double = 0.0,
    /** Only sets logged after this count. */
    val since: Long,
    /** Keeps the order of the list when [since] moves. */
    val place: Long = since,
) {
    fun logged(all: List<SetEntry>): List<SetEntry> = all.filter { it.exerciseId == exerciseId && !it.warmup && it.createdAt >= since }
    fun count(all: List<SetEntry>): Int = logged(all).size.coerceAtMost(sets)
    fun done(all: List<SetEntry>): Boolean = count(all) >= sets

    fun describe(kind: Kind): String {
        val weight = Units.mass(weightKg).takeIf { weightKg > 0 }
        return when (kind) {
            Kind.CARDIO -> SetEntry(0, 0, exerciseId, seconds = seconds, distanceKm = distanceKm, createdAt = 0).describe(kind)
            Kind.TIMED -> listOfNotNull("$sets × ${formatSeconds(seconds)}", weight).joinToString(" · ")
            Kind.BODYWEIGHT -> listOfNotNull("$sets × $reps", weight?.let { "+$it" }).joinToString(" · ")
            Kind.WEIGHT -> listOfNotNull("$sets × $reps", weight).joinToString(" · ")
        }
    }

    companion object {
        /** After a workout the done ones go away, and the rest start afresh next time. */
        fun afterWorkout(list: List<Todo>, all: List<SetEntry>, now: Long): List<Todo> = list.filterNot { it.done(all) }.map { it.copy(since = now) }
    }
}
