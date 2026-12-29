package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** What the user wants to manage in one exercise. Whether it is reached always follows from the log, so undo works. */
@Serializable
@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey val exerciseId: String,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val seconds: Int = 0,
    val distanceKm: Double = 0.0,
    val createdAt: Long,
) {
    // A little slack, because pounds and miles are stored as rounded kilos and kilometers.
    fun metBy(s: SetEntry): Boolean = !s.warmup && s.weightKg >= weightKg - 0.05 && s.reps >= reps && s.seconds >= seconds && s.distanceKm >= distanceKm - 0.005

    fun reached(sets: List<SetEntry>): Boolean = sets.any(::metBy)

    /** The closest so far, in the one thing that is measured: weight first, then distance, time or reps. */
    private fun closest(sets: List<SetEntry>): Double {
        val work = sets.filter { !it.warmup }
        return when {
            weightKg > 0 -> work.filter { it.reps >= reps && it.seconds >= seconds }.maxOfOrNull { it.weightKg }
            distanceKm > 0 -> work.maxOfOrNull { it.distanceKm }
            seconds > 0 -> work.maxOfOrNull { it.seconds.toDouble() }
            else -> work.maxOfOrNull { it.reps.toDouble() }
        } ?: 0.0
    }

    private val target: Double get() = when { weightKg > 0 -> weightKg; distanceKm > 0 -> distanceKm; seconds > 0 -> seconds.toDouble(); else -> reps.toDouble() }

    fun progress(sets: List<SetEntry>): Float = if (reached(sets)) 1f else (closest(sets) / target).toFloat().coerceIn(0f, 0.99f)

    fun left(sets: List<SetEntry>): String {
        if (reached(sets)) return "reached"
        val rest = target - closest(sets)
        return when {
            weightKg > 0 -> Units.mass(rest)
            distanceKm > 0 -> Units.length(rest)
            seconds > 0 -> formatSeconds(rest.toInt())
            else -> "${rest.toInt()} reps"
        } + " to go"
    }

    fun describe(): String = listOfNotNull(
        Units.mass(weightKg).takeIf { weightKg > 0 }?.let { if (reps > 1) "$it × $reps" else it },
        "$reps reps".takeIf { weightKg <= 0 && reps > 0 },
        Units.length(distanceKm).takeIf { distanceKm > 0 },
        formatSeconds(seconds).takeIf { seconds > 0 },
    ).joinToString(" · ")
}
