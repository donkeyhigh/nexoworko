package com.nexoworko.app.strava

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** What happened to a workout on its way to Strava. Workouts that were never sent have none. */
@Serializable
@Entity(tableName = "strava_posts")
data class StravaPost(
    @PrimaryKey val sessionId: Long,
    /** One of the constants below. Stored as text, so they must never change. */
    val state: String,
    /** Strava has the file, and is making a workout of it. */
    val uploadId: Long? = null,
    /** The workout on Strava. Kept while it is sent again, to recognise the old one. */
    val activityId: Long? = null,
    val problem: String = "",
    /** What was sent, to see whether the workout has changed since. */
    val print: String = "",
    val tries: Int = 0,
    val at: Long,
) {
    companion object {
        const val WAITING = "WAITING"
        const val SENT = "SENT"
        const val FAILED = "FAILED"
    }
}
