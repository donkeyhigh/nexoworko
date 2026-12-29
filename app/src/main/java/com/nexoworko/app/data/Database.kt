package com.nexoworko.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long? = null,
    val fasted: Boolean = false,
    val name: String = "",
)

@Serializable
@Entity(tableName = "sets", indices = [Index("sessionId"), Index("exerciseId")])
data class SetEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val seconds: Int = 0,
    val distanceKm: Double = 0.0,
    val warmup: Boolean = false,
    val createdAt: Long,
)

@Serializable
@Entity(tableName = "custom_exercises")
data class CustomExercise(
    @PrimaryKey val id: String,
    val name: String,
    val muscle: String,
    val equipment: String,
)

@Serializable
@Entity(tableName = "custom_plans")
data class CustomPlan(
    @PrimaryKey val id: String,
    val name: String,
    val exerciseIds: String,
)

/** Something the user said that nothing could interpret at the time. Kept so no set is ever lost. */
@Serializable
@Entity(tableName = "voice_notes")
data class VoiceNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String?,
    val text: String,
    val createdAt: Long,
)

@Dao
interface GymDao {
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC") fun sessions(): Flow<List<Session>>
    @Query("SELECT * FROM sets ORDER BY createdAt, id") fun sets(): Flow<List<SetEntry>>
    @Query("SELECT * FROM custom_exercises") fun customExercises(): Flow<List<CustomExercise>>
    @Query("SELECT * FROM custom_plans ORDER BY name") fun customPlans(): Flow<List<CustomPlan>>
    @Query("SELECT * FROM voice_notes ORDER BY createdAt") fun voiceNotes(): Flow<List<VoiceNote>>

    @Query("SELECT * FROM sessions") suspend fun allSessions(): List<Session>
    @Query("SELECT * FROM sets ORDER BY createdAt, id") suspend fun allSets(): List<SetEntry>
    @Query("SELECT * FROM custom_exercises") suspend fun allCustomExercises(): List<CustomExercise>
    @Query("SELECT * FROM custom_plans") suspend fun allCustomPlans(): List<CustomPlan>
    @Query("SELECT * FROM voice_notes ORDER BY createdAt") suspend fun allVoiceNotes(): List<VoiceNote>
    @Query("SELECT * FROM sessions WHERE endedAt IS NULL ORDER BY startedAt DESC") suspend fun openSessions(): List<Session>
    @Query("SELECT MAX(startedAt) FROM sessions") suspend fun lastSessionStart(): Long?

    @Insert suspend fun insert(session: Session): Long
    @Update suspend fun update(session: Session)
    @Insert suspend fun insert(set: SetEntry): Long
    @Update suspend fun update(set: SetEntry)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(exercise: CustomExercise)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(plan: CustomPlan)
    @Insert suspend fun insert(note: VoiceNote): Long

    @Query("DELETE FROM sets WHERE id IN (:ids)") suspend fun deleteSets(ids: List<Long>)
    @Query("DELETE FROM sets WHERE sessionId = :id") suspend fun deleteSetsOf(id: Long)
    @Query("DELETE FROM voice_notes WHERE sessionId = :id") suspend fun deleteNotesOf(id: Long)
    @Query("DELETE FROM sessions WHERE id = :id") suspend fun deleteSessionRow(id: Long)
    @Query("DELETE FROM voice_notes WHERE id = :id") suspend fun deleteNote(id: Long)
    @Query("DELETE FROM custom_plans WHERE id = :id") suspend fun deletePlan(id: String)

    @Query("DELETE FROM sessions") suspend fun clearSessions()
    @Query("DELETE FROM sets") suspend fun clearSets()
    @Query("DELETE FROM custom_exercises") suspend fun clearExercises()
    @Query("DELETE FROM custom_plans") suspend fun clearPlans()
    @Query("DELETE FROM voice_notes") suspend fun clearNotes()

    @Transaction
    suspend fun deleteSession(id: Long) {
        deleteSetsOf(id)
        deleteNotesOf(id)
        deleteSessionRow(id)
    }

    /** Swaps a stored note for the sets it turned out to mean, or does neither. */
    @Transaction
    suspend fun resolveNote(noteId: Long, sets: List<SetEntry>) {
        sets.forEach { insert(it) }
        deleteNote(noteId)
    }

    /** Replaces everything with the backup, or changes nothing if any row fails. */
    @Transaction
    suspend fun restore(b: Backup) {
        clearSets(); clearNotes(); clearSessions(); clearExercises(); clearPlans()
        b.sessions.forEach { insert(it) }
        b.sets.forEach { insert(it) }
        b.exercises.forEach { put(it) }
        b.plans.forEach { put(it) }
        b.notes.forEach { insert(it) }
    }
}

@Serializable
data class Backup(
    val app: String = "nexoworko",
    val version: Int = 1,
    val createdAt: Long,
    val sessions: List<Session>,
    val sets: List<SetEntry>,
    val exercises: List<CustomExercise> = emptyList(),
    val plans: List<CustomPlan> = emptyList(),
    val notes: List<VoiceNote> = emptyList(),
)

@Database(
    entities = [Session::class, SetEntry::class, CustomExercise::class, CustomPlan::class, VoiceNote::class],
    version = 1,
)
abstract class GymDatabase : RoomDatabase() {
    abstract fun dao(): GymDao
}
