package com.nexoworko.app.data

import androidx.room.ColumnInfo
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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nexoworko.app.strava.StravaPost
import com.nexoworko.app.widget.Setup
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
    /** The two exercises being alternated, separated by a comma. Empty when there is no superset. */
    @ColumnInfo(defaultValue = "") val superset: String = "",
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
    /** The [SetType]s of the set. 0 is a standard set. */
    @ColumnInfo(defaultValue = "0") val marks: Int = 0,
)

@Serializable
@Entity(tableName = "favourites")
data class Favourite(@PrimaryKey val exerciseId: String, val createdAt: Long)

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

@Serializable
@Entity(tableName = "body_weights")
data class BodyWeight(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kg: Double, val createdAt: Long)

/** "Left shoulder hurts", shown the next time the exercise comes up. */
@Serializable
@Entity(tableName = "pain_notes")
data class PainNote(@PrimaryKey(autoGenerate = true) val id: Long = 0, val exerciseId: String, val text: String, val createdAt: Long)

/** A rest that differs from the common one in Settings. */
@Serializable
@Entity(tableName = "exercise_rests")
data class ExerciseRest(@PrimaryKey val exerciseId: String, val seconds: Int)

@Dao
interface GymDao {
    @Query("SELECT * FROM measurements ORDER BY createdAt, id") fun measurements(): Flow<List<Measurement>>
    @Query("SELECT * FROM measurements ORDER BY createdAt, id") suspend fun allMeasurements(): List<Measurement>
    @Insert suspend fun insert(m: Measurement): Long
    @Query("DELETE FROM measurements WHERE kind = :kind AND createdAt >= :from") suspend fun deleteMeasurementsFrom(kind: String, from: Long)
    @Query("DELETE FROM measurements") suspend fun clearMeasurements()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(m: Measurement): Long
    @Query("DELETE FROM measurements WHERE id = :id") suspend fun deleteMeasurement(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(w: BodyWeight): Long
    @Query("DELETE FROM body_weights WHERE id = :id") suspend fun deleteBodyWeight(id: Long)
    @Query("SELECT * FROM body_goal") fun bodyGoal(): Flow<List<BodyGoal>>
    @Query("SELECT * FROM body_goal") suspend fun allBodyGoals(): List<BodyGoal>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(goal: BodyGoal)
    @Query("DELETE FROM body_goal") suspend fun clearBodyGoal()

    @Query("SELECT * FROM todos ORDER BY place") fun todos(): Flow<List<Todo>>
    @Query("SELECT * FROM todos ORDER BY place") suspend fun allTodos(): List<Todo>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(todo: Todo)
    @Query("DELETE FROM todos WHERE exerciseId = :id") suspend fun deleteTodo(id: String)
    @Query("DELETE FROM todos") suspend fun clearTodos()

    @Transaction
    suspend fun replaceTodos(list: List<Todo>) {
        clearTodos()
        list.forEach { put(it) }
    }

    @Query("SELECT * FROM fasts ORDER BY startedAt DESC") fun fasts(): Flow<List<Fast>>
    @Query("SELECT * FROM fasts ORDER BY startedAt DESC") suspend fun allFasts(): List<Fast>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(fast: Fast): Long
    @Query("DELETE FROM fasts WHERE id = :id") suspend fun deleteFast(id: Long)
    @Query("DELETE FROM fasts") suspend fun clearFasts()

    @Query("SELECT * FROM kit") fun kit(): Flow<List<OwnedKit>>
    @Query("SELECT * FROM kit") suspend fun allKit(): List<OwnedKit>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(kit: OwnedKit)
    @Query("DELETE FROM kit") suspend fun clearKit()

    @Query("SELECT * FROM strava_posts") fun stravaPosts(): Flow<List<StravaPost>>
    @Query("SELECT * FROM strava_posts ORDER BY sessionId") suspend fun allStravaPosts(): List<StravaPost>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(post: StravaPost)
    @Query("DELETE FROM strava_posts WHERE sessionId = :id") suspend fun deleteStravaPost(id: Long)
    @Query("DELETE FROM strava_posts") suspend fun clearStravaPosts()

    @Query("SELECT * FROM favourites ORDER BY createdAt, exerciseId") fun favourites(): Flow<List<Favourite>>
    @Query("SELECT * FROM favourites ORDER BY createdAt, exerciseId") suspend fun allFavourites(): List<Favourite>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun put(favourite: Favourite)
    @Query("DELETE FROM favourites WHERE exerciseId = :id") suspend fun deleteFavourite(id: String)
    @Query("DELETE FROM favourites") suspend fun clearFavourites()

    @Query("SELECT * FROM week_days ORDER BY day") fun week(): Flow<List<WeekDay>>
    @Query("SELECT * FROM week_days ORDER BY day") suspend fun allWeek(): List<WeekDay>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(day: WeekDay)
    @Query("DELETE FROM week_days") suspend fun clearWeek()

    @Transaction
    suspend fun replaceWeek(week: List<WeekDay>) {
        clearWeek()
        week.forEach { put(it) }
    }

    @Query("SELECT * FROM goals ORDER BY createdAt DESC") fun goals(): Flow<List<Goal>>
    @Query("SELECT * FROM goals") suspend fun allGoals(): List<Goal>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(goal: Goal)
    @Query("DELETE FROM goals WHERE exerciseId = :id") suspend fun deleteGoal(id: String)
    @Query("DELETE FROM goals") suspend fun clearGoals()

    @Query("SELECT * FROM custom_commands ORDER BY createdAt DESC, id DESC") fun commands(): Flow<List<CustomCommand>>
    @Query("SELECT * FROM custom_commands") suspend fun allCommands(): List<CustomCommand>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(command: CustomCommand): Long
    @Query("DELETE FROM custom_commands WHERE id = :id") suspend fun deleteCommand(id: Long)
    @Query("DELETE FROM custom_commands") suspend fun clearCommands()

    @Query("SELECT * FROM injuries ORDER BY createdAt DESC") fun injuries(): Flow<List<Injury>>
    @Query("SELECT * FROM injuries ORDER BY createdAt DESC") suspend fun allInjuries(): List<Injury>
    @Insert suspend fun insert(injury: Injury): Long
    @Update suspend fun update(injury: Injury)
    @Query("SELECT * FROM injury_notes ORDER BY createdAt, id") fun injuryNotes(): Flow<List<InjuryNote>>
    @Query("SELECT * FROM injury_notes ORDER BY createdAt, id") suspend fun allInjuryNotes(): List<InjuryNote>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(note: InjuryNote): Long
    @Query("DELETE FROM injury_notes WHERE id = :id") suspend fun deleteInjuryNote(id: Long)
    @Query("DELETE FROM injury_notes WHERE injuryId = :id") suspend fun deleteNotesOfInjury(id: Long)
    @Query("DELETE FROM injury_notes") suspend fun clearInjuryNotes()
    @Query("DELETE FROM injuries WHERE id = :id") suspend fun deleteInjury(id: Long)
    @Query("DELETE FROM injuries") suspend fun clearInjuries()

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC") fun sessions(): Flow<List<Session>>
    @Query("SELECT * FROM sets ORDER BY createdAt, id") fun sets(): Flow<List<SetEntry>>
    @Query("SELECT * FROM custom_exercises") fun customExercises(): Flow<List<CustomExercise>>
    @Query("SELECT * FROM custom_plans ORDER BY name") fun customPlans(): Flow<List<CustomPlan>>
    @Query("SELECT * FROM voice_notes ORDER BY createdAt") fun voiceNotes(): Flow<List<VoiceNote>>

    @Query("SELECT * FROM body_weights ORDER BY createdAt") fun bodyWeights(): Flow<List<BodyWeight>>
    @Query("SELECT * FROM pain_notes ORDER BY createdAt") fun painNotes(): Flow<List<PainNote>>
    @Query("SELECT * FROM exercise_rests") fun rests(): Flow<List<ExerciseRest>>

    @Query("SELECT * FROM body_weights ORDER BY createdAt") suspend fun allBodyWeights(): List<BodyWeight>
    @Query("SELECT * FROM pain_notes ORDER BY createdAt") suspend fun allPainNotes(): List<PainNote>
    @Query("SELECT * FROM exercise_rests") suspend fun allRests(): List<ExerciseRest>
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
    @Insert suspend fun insert(weight: BodyWeight): Long
    @Insert suspend fun insert(note: PainNote): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(rest: ExerciseRest)
    @Query("UPDATE sessions SET superset = :pair WHERE endedAt IS NULL") suspend fun setSuperset(pair: String)
    @Query("DELETE FROM exercise_rests WHERE exerciseId = :id") suspend fun deleteRest(id: String)
    @Query("DELETE FROM pain_notes WHERE id = :id") suspend fun deletePain(id: Long)
    @Query("DELETE FROM body_weights WHERE createdAt >= :from") suspend fun deleteBodyWeightsFrom(from: Long)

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
    @Query("DELETE FROM body_weights") suspend fun clearBodyWeights()
    @Query("DELETE FROM pain_notes") suspend fun clearPain()
    @Query("DELETE FROM exercise_rests") suspend fun clearRests()

    @Transaction
    suspend fun deleteSession(id: Long) {
        deleteSetsOf(id)
        deleteNotesOf(id)
        deleteSessionRow(id)
    }

    @Query("UPDATE sets SET exerciseId = :to WHERE exerciseId = :from") suspend fun moveSets(from: String, to: String)
    @Query("DELETE FROM sets WHERE exerciseId = :id") suspend fun deleteSetsOfExercise(id: String)
    @Query("DELETE FROM pain_notes WHERE exerciseId = :id") suspend fun deletePainOf(id: String)
    @Query("DELETE FROM custom_exercises WHERE id = :id") suspend fun deleteExerciseRow(id: String)

    /** Removes an own exercise everywhere. Its sets, plans and days go to [to], or are removed too when that is null. */
    @Transaction
    suspend fun deleteExercise(id: String, to: Exercise?) {
        if (to != null) moveSets(id, to.id) else deleteSetsOfExercise(id)
        allCustomPlans().forEach { p ->
            val ids = p.exerciseIds.split(",")
            if (id in ids) put(p.copy(exerciseIds = ids.mapNotNull { if (it == id) to?.id else it }.distinct().joinToString(",")))
        }
        allWeek().forEach { d ->
            if (d.list.any { it.id == id || it.or == id }) put(d.with(d.list.mapNotNull { i -> if (i.id == id) to?.let(i::swapped) else if (i.or == id) i.copy(or = "") else i }.distinctBy { it.id }))
        }
        if (to != null) allFavourites().firstOrNull { it.exerciseId == id }?.let { put(it.copy(exerciseId = to.id)) }
        deleteFavourite(id); deleteTodo(id); deleteGoal(id); deleteRest(id); deletePainOf(id)
        deleteExerciseRow(id)
    }

    /** Moves a workout in time together with its sets. */
    @Transaction
    suspend fun putBack(removed: Removed) {
        val sessions = allSessions().associateBy { it.id }
        val sets = allSets().map { it.id }.toSet()
        removed.sessions.forEach { s -> removed.session(s, sessions[s.id]).let { if (s.id in sessions) update(it) else insert(it) } }
        removed.sets.filter { it.id !in sets }.forEach { insert(it) }
    }

    @Transaction
    suspend fun move(session: Session, sets: List<SetEntry>) {
        update(session)
        sets.forEach { update(it) }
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
        clearBodyWeights(); clearPain(); clearRests(); clearInjuries(); clearCommands(); clearGoals(); clearWeek(); clearMeasurements(); clearBodyGoal(); clearKit(); clearTodos(); clearFasts(); clearInjuryNotes(); clearFavourites(); clearStravaPosts()
        b.sessions.forEach { insert(it) }
        b.sets.forEach { insert(it) }
        b.exercises.forEach { put(it) }
        b.plans.forEach { put(it) }
        b.notes.forEach { insert(it) }
        b.bodyWeights.forEach { insert(it) }
        b.pain.forEach { insert(it) }
        b.injuries.forEach { insert(it) }
        b.rests.forEach { put(it) }
        b.commands.forEach { put(it) }
        b.goals.forEach { put(it) }
        b.week.forEach { put(it) }
        b.measurements.forEach { insert(it) }
        b.bodyGoal.forEach { put(it) }
        b.kit.forEach { put(it) }
        b.todos.forEach { put(it) }
        b.fasts.forEach { put(it) }
        b.injuryNotes.forEach { put(it) }
        b.favourites.forEach { put(it) }
        b.strava.forEach { put(it) }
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
    val bodyWeights: List<BodyWeight> = emptyList(),
    val pain: List<PainNote> = emptyList(),
    val rests: List<ExerciseRest> = emptyList(),
    val widgets: List<Setup> = emptyList(),
    val injuries: List<Injury> = emptyList(),
    val commands: List<CustomCommand> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val week: List<WeekDay> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val bodyGoal: List<BodyGoal> = emptyList(),
    val kit: List<OwnedKit> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val fasts: List<Fast> = emptyList(),
    val injuryNotes: List<InjuryNote> = emptyList(),
    val favourites: List<Favourite> = emptyList(),
    /** Which workouts are on Strava already, so another phone does not send them again. Without Strava's own numbers. */
    val strava: List<StravaPost> = emptyList(),
)

@Database(
    entities = [Session::class, SetEntry::class, CustomExercise::class, CustomPlan::class, VoiceNote::class, BodyWeight::class, PainNote::class, ExerciseRest::class, Injury::class, CustomCommand::class, Goal::class, WeekDay::class, Measurement::class, BodyGoal::class, OwnedKit::class, Todo::class, Fast::class, InjuryNote::class, Favourite::class, StravaPost::class],
    version = 13,
)
abstract class GymDatabase : RoomDatabase() {
    abstract fun dao(): GymDao

    companion object {
        /** Adds supersets, body weight, pain notes and rest per exercise. Nothing old is touched. */
        val FROM_1_TO_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN superset TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE IF NOT EXISTS body_weights (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, kg REAL NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS pain_notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, exerciseId TEXT NOT NULL, text TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS exercise_rests (exerciseId TEXT NOT NULL, seconds INTEGER NOT NULL, PRIMARY KEY(exerciseId))")
            }
        }

        /** Adds injuries, which count for every exercise. */
        val FROM_2_TO_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS injuries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, part TEXT NOT NULL, side TEXT NOT NULL, exerciseId TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            }
        }

        /** Adds favourite exercises. */
        val FROM_12_TO_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(STRAVA)
        }
        const val STRAVA = "CREATE TABLE IF NOT EXISTS strava_posts (sessionId INTEGER NOT NULL, state TEXT NOT NULL, uploadId INTEGER, activityId INTEGER, problem TEXT NOT NULL, print TEXT NOT NULL, tries INTEGER NOT NULL, at INTEGER NOT NULL, PRIMARY KEY(sessionId))"

        val FROM_11_TO_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(FAVOURITES)
        }
        const val FAVOURITES = "CREATE TABLE IF NOT EXISTS favourites (exerciseId TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(exerciseId))"

        /** Adds how a set was done: to failure, as a drop set or with myo reps. Every old set is a standard one. */
        val FROM_10_TO_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) = SETS_TO_11.forEach(db::execSQL)
        }
        val SETS_TO_11 = listOf("ALTER TABLE sets ADD COLUMN marks INTEGER NOT NULL DEFAULT 0")

        /** Adds pain over time, and injuries that have healed. */
        val FROM_9_TO_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE injuries ADD COLUMN healedAt INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS injury_notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, injuryId INTEGER NOT NULL, level INTEGER NOT NULL, text TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            }
        }

        /** Adds fasting periods. */
        val FROM_8_TO_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS fasts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, startedAt INTEGER NOT NULL, endedAt INTEGER)")
            }
        }

        /** Adds the list of exercises to tick off. */
        val FROM_7_TO_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS todos (exerciseId TEXT NOT NULL, sets INTEGER NOT NULL, weightKg REAL NOT NULL, reps INTEGER NOT NULL, seconds INTEGER NOT NULL, distanceKm REAL NOT NULL, since INTEGER NOT NULL, place INTEGER NOT NULL, PRIMARY KEY(exerciseId))")
            }
        }

        /** Adds the user's own equipment. */
        val FROM_6_TO_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS kit (kit TEXT NOT NULL, owned INTEGER NOT NULL, loads TEXT NOT NULL, PRIMARY KEY(kit))")
            }
        }

        /** Adds the week plan, body measurements and the goal for them. */
        val FROM_5_TO_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS week_days (day INTEGER NOT NULL, title TEXT NOT NULL, goal TEXT NOT NULL, items TEXT NOT NULL, doneOn INTEGER NOT NULL, PRIMARY KEY(day))")
                db.execSQL("CREATE TABLE IF NOT EXISTS measurements (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, kind TEXT NOT NULL, value REAL NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS body_goal (changes TEXT NOT NULL, effort TEXT NOT NULL, startDay INTEGER NOT NULL, endDay INTEGER NOT NULL, id INTEGER NOT NULL, PRIMARY KEY(id))")
            }
        }

        /** Adds one goal per exercise. */
        val FROM_4_TO_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS goals (exerciseId TEXT NOT NULL, weightKg REAL NOT NULL, reps INTEGER NOT NULL, seconds INTEGER NOT NULL, distanceKm REAL NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(exerciseId))")
            }
        }

        /** Adds the user's own voice commands. */
        val FROM_3_TO_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS custom_commands (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, phrases TEXT NOT NULL, sentence TEXT NOT NULL, action TEXT NOT NULL, arg TEXT NOT NULL, enabled INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
            }
        }
    }
}
