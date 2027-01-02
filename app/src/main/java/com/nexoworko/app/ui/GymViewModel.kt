package com.nexoworko.app.ui

import com.nexoworko.app.data.WeightUnit
import com.nexoworko.app.data.Units
import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexoworko.app.App
import com.nexoworko.app.ai.AiResult
import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.BodyPart
import com.nexoworko.app.data.BodyWeight
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.InjuryNote
import com.nexoworko.app.data.Risk
import com.nexoworko.app.data.BuiltInPlans
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.CustomCommand
import com.nexoworko.app.data.CustomExercise
import com.nexoworko.app.data.CustomPlan
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.ExerciseRest
import com.nexoworko.app.data.Favourite
import com.nexoworko.app.data.Goal
import com.nexoworko.app.data.GymDao
import com.nexoworko.app.data.BodyGoal
import com.nexoworko.app.data.HowTos
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.Measurement
import com.nexoworko.app.calendar.Agenda
import com.nexoworko.app.calendar.PhoneCalendar
import com.nexoworko.app.data.PlanItem
import com.nexoworko.app.data.PlanMaker
import com.nexoworko.app.data.Change
import com.nexoworko.app.data.Kit
import com.nexoworko.app.data.Kits
import com.nexoworko.app.data.Todo
import com.nexoworko.app.data.Load
import com.nexoworko.app.data.MyKit
import com.nexoworko.app.data.Fast
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.OwnedKit
import com.nexoworko.app.data.Reading
import com.nexoworko.app.data.Readings
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.Week
import com.nexoworko.app.data.WeekDay
import com.nexoworko.app.ai.Coach
import com.nexoworko.app.ai.Manual
import com.nexoworko.app.ai.CoachFacts
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.PainNote
import com.nexoworko.app.data.Plan
import com.nexoworko.app.data.PrType
import com.nexoworko.app.data.Quote
import com.nexoworko.app.data.Quotes
import com.nexoworko.app.data.Removed
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SessionSummary
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.full
import com.nexoworko.app.data.Settings
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.Target
import com.nexoworko.app.data.VoiceNote
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.short
import com.nexoworko.app.data.formatSeconds
import com.nexoworko.app.data.toDate
import com.nexoworko.app.data.trim
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.notify.Notice
import com.nexoworko.app.update.Release
import com.nexoworko.app.update.UpdateState
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.Need
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.ParsedSet
import com.nexoworko.app.ai.AiSpeech
import com.nexoworko.app.voice.Examples
import com.nexoworko.app.voice.Facts
import com.nexoworko.app.voice.CoachLines
import com.nexoworko.app.voice.Honest
import com.nexoworko.app.voice.Moment
import com.nexoworko.app.voice.PepTalk
import com.nexoworko.app.voice.Persona
import com.nexoworko.app.voice.Topic
import com.nexoworko.app.voice.SaidTime
import com.nexoworko.app.voice.Shortcuts
import com.nexoworko.app.voice.Speaker
import com.nexoworko.app.voice.VoiceInput
import com.nexoworko.app.voice.endsHandsFree
import com.nexoworko.app.voice.safeHandsFree
import com.nexoworko.app.widget.Setups
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId

/** Everything in the database, indexed for the screens. */
@Immutable
data class GymData(
    val loaded: Boolean = false,
    val exercises: List<Exercise> = Catalog.builtIn,
    val sessions: List<Session> = emptyList(),
    val sets: List<SetEntry> = emptyList(),
    val plans: List<Plan> = BuiltInPlans.all,
    val notes: List<VoiceNote> = emptyList(),
    val bodyWeights: List<BodyWeight> = emptyList(),
    val pain: List<PainNote> = emptyList(),
    val rests: Map<String, Int> = emptyMap(),
    /** What hurts now. */
    val injuries: List<Injury> = emptyList(),
    /** Over and done with, the latest first. */
    val healed: List<Injury> = emptyList(),
    /** By injury, oldest first. */
    val injuryNotes: Map<Long, List<InjuryNote>> = emptyMap(),
    val commands: List<CustomCommand> = emptyList(),
    val goals: Map<String, Goal> = emptyMap(),
    /** The seven days of the week plan, or nothing. */
    val week: List<WeekDay> = emptyList(),
    /** Oldest first. */
    val measurements: List<Measurement> = emptyList(),
    val bodyGoal: BodyGoal? = null,
    val kit: MyKit = MyKit(),
    /** What the user wants to do in this workout, in the order it was added. */
    val todos: List<Todo> = emptyList(),
    /** Newest first. */
    val fasts: List<Fast> = emptyList(),
    /** The exercises with a star, the first one starred first. */
    val favourites: Set<String> = emptySet(),
) {
    /** The one going on. */
    val fast: Fast? get() = fasts.firstOrNull { it.endedAt == null }
    fun todo(id: String?): Todo? = todos.firstOrNull { it.exerciseId == id }
    fun isDone(t: Todo): Boolean = t.done(setsByExercise[t.exerciseId].orEmpty())

    /** Starts from the plan, then from last time. */
    fun newTodo(e: Exercise): Todo {
        val last = history(e).firstOrNull()?.sets?.filter { !it.warmup }.orEmpty()
        val plan = target(e.id)?.second
        val counted = e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT
        return Todo(
            e.id,
            sets = if (e.kind == Kind.CARDIO) 1 else (plan?.sets ?: last.size.takeIf { it > 0 } ?: 3).coerceIn(1, 20),
            weightKg = if (e.kind == Kind.CARDIO) 0.0 else last.firstOrNull()?.weightKg ?: if (e.kind == Kind.WEIGHT) firstWeight(e) else 0.0,
            reps = if (!counted) 0 else plan?.reps?.takeIf { it > 0 } ?: last.firstOrNull()?.reps?.takeIf { it > 0 } ?: 8,
            seconds = if (counted) 0 else plan?.seconds?.takeIf { it > 0 } ?: last.firstOrNull()?.seconds?.takeIf { it > 0 } ?: if (e.kind == Kind.CARDIO) 1200 else 30,
            distanceKm = if (e.kind == Kind.CARDIO) last.firstOrNull()?.distanceKm ?: 0.0 else 0.0,
            since = System.currentTimeMillis(),
        )
    }

    /** Weights to suggest for [e]: the one used last, the usual ones, everything owned, and common ones when that is not much. */
    fun weightHints(e: Exercise): List<Double> {
        val used = setsByExercise[e.id].orEmpty().asReversed().filter { !it.warmup && it.weightKg > 0 }.map { it.weightKg }
        val last = used.firstOrNull()
        fun near(list: List<Double>, n: Int) = (if (last == null) list else list.sortedBy { Math.abs(it - last) }).take(n)
        val out = mutableListOf<Double>()
        fun add(list: List<Double>, most: Int = Int.MAX_VALUE) = list.forEach { w -> if (w > 0 && out.size < most && out.none { Math.abs(it - w) < 0.05 }) out += w }
        add(listOfNotNull(last) + kit.usual(e.equipment))
        val first = out.size
        add(kit.loose(e))
        add(used.distinct().take(3) + near(kit.weights(e).orEmpty().filter { it >= 5 }, HINTS) + near(Loads.common(e.equipment), Int.MAX_VALUE), HINTS)
        return out.take(first) + out.drop(first).sorted()
    }

    /** Likely answers to what is missing in [d], as buttons. */
    fun hints(d: Command.Draft): List<Pair<String, Command.Draft>> {
        val e = exerciseById[d.exerciseId]
        val past = e?.let { setsByExercise[it.id] }.orEmpty().asReversed().filter { !it.warmup }
        return when (d.missing(e)) {
            Need.EXERCISE -> {
                val long = d.seconds != null || d.distanceKm != null
                // "Barbells" leaves only what is done with one.
                val gear = Equipment.entries.firstOrNull { it in setOf(Equipment.BARBELL, Equipment.DUMBBELL, Equipment.KETTLEBELL) && it.name.lowercase() in d.said.split(" ") }
                if (gear != null) (sets.asReversed().map { it.exerciseId }.distinct().mapNotNull(exerciseById::get) + exercises).filter { it.equipment == gear }.distinctBy { it.id }.take(6).map { it.name to d.copy(exerciseId = it.id) }
                else (todos.filterNot(::isDone).map { it.exerciseId } + sets.asReversed().map { it.exerciseId } + Kits.first + listOf("walking", "treadmill", "stationary-bike", "rowing-machine")).asSequence().distinct().mapNotNull(exerciseById::get)
                    .filter { if (long) it.kind == Kind.TIMED || it.kind == Kind.CARDIO else if (d.weightKg != null || d.loaded) it.kind == Kind.WEIGHT else it.kind == Kind.WEIGHT || it.kind == Kind.BODYWEIGHT }
                    .filter(kit::has).take(6).map { it.name to d.copy(exerciseId = it.id) }.toList()
            }
            Need.WEIGHT -> weightHints(e!!).map { Units.mass(it) to d.copy(weightKg = it) }
            Need.REPS -> (past.map { it.reps }.filter { it > 0 }.distinct().take(2) + listOf(8, 10, 12, 5, 15, 20)).distinct().take(6).map { "$it" to d.copy(reps = it) }
            Need.TIME -> (past.map { it.seconds }.filter { it > 0 }.distinct().take(2) + if (e!!.kind == Kind.CARDIO) listOf(600, 1200, 1800, 2700, 3600) else listOf(30, 45, 60, 20, 90))
                .distinct().take(6).map { formatSeconds(it) to d.copy(seconds = it) }
            null -> emptyList()
        }
    }

    fun question(d: Command.Draft): String {
        val e = exerciseById[d.exerciseId]
        return when (d.missing(e)) {
            Need.EXERCISE -> "Which exercise was it?"
            Need.WEIGHT -> if (e!!.loadFactor == 2) "Weight in each hand?" else if (d.loaded) "How heavy were the weights?" else "What weight?"
            Need.TIME -> if (e!!.kind == Kind.CARDIO) "How long, or how far?" else "How long did you hold it?"
            else -> "How many reps?"
        }
    }

    /** What is known so far. */
    fun known(d: Command.Draft): String = listOfNotNull(
        exerciseById[d.exerciseId]?.name,
        if (d.reps != null) (if (d.sets > 1) "${d.sets} × ${d.reps}" else "${d.reps} reps") else "${d.sets} sets".takeIf { d.sets > 1 },
        d.weightKg?.takeIf { it > 0 }?.let(Units::mass), d.seconds?.let(::formatSeconds), d.distanceKm?.let(Units::length), SetType.describe(d.marks).ifEmpty { null },
    ).joinToString(" · ")

    /** Where a new exercise starts: the lightest usual weight, or a careful guess. */
    fun firstWeight(e: Exercise): Double = kit.fit(e, kit.usual(e.equipment).firstOrNull() ?: if (Units.weight == WeightUnit.LB) Units.kg(45.0) else 20.0)

    /** The latest reading, in kilos or centimeters. */
    fun measured(m: Measure): Double? = if (m == Measure.WEIGHT) bodyWeights.lastOrNull()?.kg else measurements.lastOrNull { it.kind == m.name }?.value

    /** Oldest first. */
    fun readings(m: Measure): List<Reading> = if (m == Measure.WEIGHT) bodyWeights.map { Reading(it.id, it.kg, it.createdAt) } else measurements.filter { it.kind == m.name }.map { Reading(it.id, it.value, it.createdAt) }

    fun daySets(day: WeekDay, today: LocalDate = LocalDate.now()) = Week.sets(day, week, sets, sessionById, today)
    fun today(): WeekDay? = PlanMaker.on(LocalDate.now(), week, bodyGoal)

    /** What the plan asks for in this exercise: from the day being trained, otherwise from today. */
    fun target(id: String): Pair<WeekDay, PlanItem>? {
        val day = week.firstOrNull { it.session == active?.name } ?: today() ?: return null
        return day.list.firstOrNull { it.id == id }?.let { day to it }
    }

    val exerciseById = exercises.associateBy { it.id }
    val sessionById = sessions.associateBy { it.id }
    val setsBySession = sets.groupBy { it.sessionId }
    val setsByExercise = sets.groupBy { it.exerciseId }
    val active: Session? = sessions.firstOrNull { it.endedAt == null }

    /** The exercises being alternated right now. */
    val superset: List<String> = active?.superset.orEmpty().split(",").filter { it in exerciseById }.takeIf { it.size == 2 }.orEmpty()

    fun partner(id: String?): Exercise? = superset.firstOrNull { it != id && id in superset }?.let(exerciseById::get)
    fun painOf(id: String?): PainNote? = pain.lastOrNull { it.exerciseId == id }
    fun risk(e: Exercise): Risk = Injuries.risk(e, injuries)
    fun alternatives(e: Exercise): List<Exercise> = Injuries.alternatives(e, usable, injuries, setsByExercise.keys)

    /** What there is equipment for. */
    val usable = exercises.filter(kit::has)
    /** Hurts, or cannot be done with the equipment there is. */
    fun unfit(e: Exercise): Boolean = risk(e) == Risk.AVOID || !kit.has(e)
    fun replacements(e: Exercise): List<Exercise> = if (kit.has(e)) alternatives(e) else Kits.instead(e, usable, injuries, setsByExercise.keys)
    fun speed(c: Change): Double = kit.speed(c, measured(Measure.WEIGHT) ?: 75.0, exercises)
    private fun light(e: Exercise) = kit.on && e.kind == Kind.BODYWEIGHT && kit.quality(e, 75.0) < 0.5
    fun planWeek(goal: BodyGoal) = PlanMaker.week(goal, exerciseById, ::unfit, ::replacements, ::light)

    /** A built-in plan with everything swapped that there is no equipment for. Own plans are left alone. */
    fun fitted(plan: Plan): Plan {
        if (!kit.on || BuiltInPlans.all.none { it.id == plan.id && it.exerciseIds == plan.exerciseIds }) return plan
        val used = plan.exerciseIds.filter { exerciseById[it]?.let(kit::has) == true }.toMutableSet()
        return plan.copy(exerciseIds = plan.exerciseIds.mapNotNull { id ->
            val e = exerciseById[id]
            if (e == null || kit.has(e)) id else replacements(e).firstOrNull { it.id !in used }?.id?.also(used::add)
        })
    }

    /** One line about what to watch out for, or null. */
    fun warning(e: Exercise): String? {
        val risk = risk(e)
        val worst = injuries.firstOrNull { Injuries.risk(e, listOf(it)) == risk }
        return when {
            risk != Risk.OK && worst != null -> "${worst.title}: " + if (risk == Risk.AVOID) "swap this one" else "go light"
            else -> painOf(e.id)?.let { "${it.text} · ${it.createdAt.toDate().pretty()}" }
        }
    }

    /** What is done most lately, for a quick start: by the number of workouts it was in. */
    fun often(count: Int, now: Long = System.currentTimeMillis()): List<Exercise> =
        sets.filter { it.createdAt >= now - 90L * 86_400_000 }.ifEmpty { sets }.groupBy { it.exerciseId }.entries
            .sortedWith(compareByDescending<Map.Entry<String, List<SetEntry>>> { e -> e.value.distinctBy { it.sessionId }.size }.thenByDescending { it.value.last().createdAt })
            .mapNotNull { exerciseById[it.key] }.take(count)

    /** The name, with a star in front of a favourite. */
    fun starred(e: Exercise): String = if (e.id in favourites) "★ ${e.name}" else e.name

    /** For a quick start: the favourites, those done most first, and then what else is done most. */
    fun shortcuts(count: Int): List<Exercise> {
        val often = often(Int.MAX_VALUE)
        val starred = favourites.mapNotNull(exerciseById::get)
        return (often.filter { it.id in favourites } + starred + often).distinct().take(count)
    }

    fun factor(id: String) = exerciseById[id]?.loadFactor ?: 1
    fun history(e: Exercise): List<SessionSummary> = Stats.history(e, setsByExercise[e.id].orEmpty(), sessionById)
    /** What was done of [e] in the session before [sessionId], or empty the first time. */
    fun lastTime(e: Exercise, sessionId: Long): String {
        val now = sessionById[sessionId]?.startedAt ?: return ""
        return history(e).firstOrNull { it.sessionId != sessionId && it.date < now && it.sets.any { s -> !s.warmup } }?.sets?.short(e.kind).orEmpty()
    }
    fun volume(sets: List<SetEntry>) = sets.filter { !it.warmup }.sumOf { it.weightKg * it.reps * factor(it.exerciseId) }

    /** Follows last time's sets one by one until today differs from them, then repeats today's latest. */
    fun sameAsLast(e: Exercise): SetEntry? {
        val history = history(e)
        val today = history.firstOrNull { it.sessionId == active?.id }?.sets.orEmpty()
        val before = history.firstOrNull { it.sessionId != active?.id }?.sets.orEmpty()
        val following = today.indices.all { i ->
            before.getOrNull(i)?.let { b -> b.weightKg == today[i].weightKg && b.reps == today[i].reps && b.seconds == today[i].seconds } == true
        }
        return if (following) before.getOrNull(today.size) ?: today.lastOrNull() else today.lastOrNull()
    }
}

internal fun toExercise(c: CustomExercise): Exercise? {
    val muscle = Muscle.entries.firstOrNull { it.name == c.muscle } ?: return null
    val equipment = Equipment.entries.firstOrNull { it.name == c.equipment } ?: return null
    return Catalog.custom(c.id, c.name, muscle, equipment)
}

private data class ParserKey(val exercises: List<Exercise>, val pounds: Boolean, val learned: List<Pair<String, String>>)

/** Own commands that stand for an exercise and nothing more work anywhere in a sentence. */
private fun learned(d: GymData): List<Pair<String, String>> = d.commands.filter { it.enabled && it.kind == null }
    .flatMap { c -> d.exercises.firstOrNull { it.name.equals(c.sentence.trim(), ignoreCase = true) }?.let { e -> c.phraseList.map { it to e.id } }.orEmpty() }

private fun toPlan(p: CustomPlan) = Plan(p.id, p.name, p.exerciseIds.split(",").filter { it.isNotEmpty() }, custom = true)

/** How many weights to suggest at least. */
private const val HINTS = 8

private data class Extras(val notes: List<VoiceNote>, val weights: List<BodyWeight>, val pain: List<PainNote>, val rests: List<ExerciseRest>, val injuries: List<Injury>, val commands: List<CustomCommand> = emptyList(), val goals: List<Goal> = emptyList(), val week: List<WeekDay> = emptyList(), val measurements: List<Measurement> = emptyList(), val bodyGoal: List<BodyGoal> = emptyList(), val kit: MyKit = MyKit(), val todos: List<Todo> = emptyList(), val fasts: List<Fast> = emptyList(), val injuryNotes: List<InjuryNote> = emptyList(), val favourites: List<Favourite> = emptyList())

private fun gymData(sessions: List<Session>, sets: List<SetEntry>, custom: List<CustomExercise>, plans: List<CustomPlan>, x: Extras) = GymData(
    true, Catalog.builtIn + custom.mapNotNull(::toExercise), sessions, sets, BuiltInPlans.all + plans.map(::toPlan),
    x.notes, x.weights, x.pain, x.rests.associate { it.exerciseId to it.seconds }, x.injuries.filter { it.bodyPart != null && it.healedAt == null },
    x.injuries.filter { it.bodyPart != null && it.healedAt != null }.sortedByDescending { it.healedAt }, x.injuryNotes.groupBy { it.injuryId }, x.commands, x.goals.associateBy { it.exerciseId }, x.week, x.measurements, x.bodyGoal.firstOrNull(), x.kit, x.todos, x.fasts, x.favourites.map { it.exerciseId }.toSet(),
)

/** The same view of the database for the widgets, read once. */
suspend fun GymDao.snapshot() =
    gymData(
        allSessions().sortedByDescending { it.startedAt }, allSets(), allCustomExercises(), allCustomPlans(),
        Extras(allVoiceNotes(), allBodyWeights(), allPainNotes(), allRests(), allInjuries(), allCommands(), allGoals(), allWeek(), allMeasurements(), allBodyGoals(), fasts = allFasts(), favourites = allFavourites()),
    )

enum class VoicePhase { IDLE, LISTENING, THINKING }

/** [who] answers [said] with [reply]. */
data class Pep(val said: String, val reply: String, val who: String)

data class Celebration(val exercise: String, val types: List<PrType>, val value: String, val line: String, val quote: Quote, val headline: String = "NEW RECORD")

/** Something the app just did, shown for a moment. [undo] is true when it can be taken back. */
data class Told(val text: String, val undo: Boolean, val id: Long = System.nanoTime(), /** The way back is to put sets back, not to remove more. */ val removed: Boolean = false)

data class WorkoutUi(
    val exerciseId: String? = null,
    val weight: Double = 20.0,
    val reps: Int = 8,
    val seconds: Int = 60,
    val distance: Double = 0.0,
    val warmup: Boolean = false,
    /** The set types checked for the next sets, by exercise. They stay on until the user takes them off or the workout ends. */
    val marks: Map<String, Int> = emptyMap(),
    /** Said out loud but still half a set. */
    val draft: Command.Draft? = null,
    val plan: Plan? = null,
    val restEndsAt: Long? = null,
    val restTotal: Int = 0,
    /** Logging with buttons instead of voice. Kept here so it survives a visit to the exercise list. */
    val buttons: Boolean = false,
    val phase: VoicePhase = VoicePhase.IDLE,
    /** The microphone opened by itself and keeps listening until a set is logged. */
    val handsFree: Boolean = false,
    val heard: String = "",
    /** What the chosen voice adds in its own style, also when the sound is off. */
    val line: String = "",
    val message: String = "",
    val problem: Boolean = false,
    val celebration: Celebration? = null,
    /** An injury was just reported, so its overview should open. */
    val showInjuries: Boolean = false,
    /** What was just said to hurt, while the app asks whether to help with it or only avoid it. */
    val sore: String? = null,
    /** A screen the user asked for with one of their own commands. */
    val open: Target? = null,
    /** An exercise the user asked how to do. */
    val how: String? = null,
    /** An own command that ends or removes something waits here for a yes. */
    val confirm: Command? = null,
    /** Words nobody understood, offered as a new command. */
    val teach: String? = null,
    /** The last thing heard or written, and the sets it logged, so it can be corrected. */
    val said: String = "",
    val saidSets: List<Long> = emptyList(),
    /** What was said and answered lately, oldest first, so a follow-up can be understood. */
    val talk: List<Pair<String, String>> = emptyList(),
    /** Free talk that is on screen, with its answer. */
    val pep: Pep? = null,
    /** Undo steps, newest last. */
    val batches: List<List<Long>> = emptyList(),
    val told: Told? = null,
)

data class CoachTurn(val mine: Boolean, val text: String, val exercises: List<String> = emptyList(), val problem: Boolean = false, /** The sets it has logged. */ val logged: List<Long> = emptyList(), /** From the manual of the app, and not from the AI. */ val app: Boolean = false)

/** The talk with the coach. It lives as long as the app does. */
data class CoachUi(
    val turns: List<CoachTurn> = emptyList(),
    val busy: Boolean = false,
    /** A proposed week, with the choices still open. Empty when there is none. */
    val draft: List<WeekDay> = emptyList(),
    /** How many choices the proposal came with. */
    val asked: Int = 0,
    /** What to send again after a failure. */
    val retry: String? = null,
)

class GymViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val dao = app.dao
    private val voice = VoiceInput(app)
    private val speaker = Speaker(app, app.speech, viewModelScope)
    private val sfx = app.sfx
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private var thinking: Job? = null
    private val restored = CompletableDeferred<kotlin.Unit>()
    private var handsFree: Job? = null
    private var handsFreeUntil = 0L
    /** Every write goes through here, so two quick taps cannot open two sessions. */
    private val writes = Mutex()
    private val noteRetry = Mutex()

    val settings: StateFlow<Settings> = app.prefs.settings
    val updater = app.updater
    val ui = MutableStateFlow(WorkoutUi())

    val data: StateFlow<GymData> = combine(
        dao.sessions(), dao.sets(), dao.customExercises(), dao.customPlans(),
        combine(combine(dao.voiceNotes(), dao.bodyWeights(), dao.painNotes(), dao.rests(), dao.injuries()) { n, w, p, r, i -> Extras(n, w, p, r, i) }, dao.commands(), dao.goals(), dao.week(), combine(dao.measurements(), dao.bodyGoal(), dao.kit(), settings.map { it.onlyMine to it.barWeight }.distinctUntilChanged(), dao.todos()) { m, b, k, (on, bar), t -> Triple(m, b, MyKit(on, k, bar)) to t }) { x, c, g, w, (mbk, t) ->
            val (m, b, k) = mbk
            Extras(x.notes, x.weights, x.pain, x.rests, x.injuries, c, g, w, m, b, k, t)
        }.combine(dao.fasts()) { x, f -> x.copy(fasts = f) }.combine(dao.injuryNotes()) { x, n -> x.copy(injuryNotes = n) }.combine(dao.favourites()) { x, l -> x.copy(favourites = l) },
        ::gymData,
    ).flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, GymData())

    private val parser: StateFlow<CommandParser> = combine(data, settings) { d, s -> ParserKey(d.exercises, s.weightUnit == WeightUnit.LB, learned(d)) }
        .let { flow ->
            var cached: Pair<ParserKey, CommandParser>? = null
            flow.map { key ->
                cached?.takeIf { it.first == key }?.second ?: CommandParser(key.exercises, key.pounds, key.learned).also { cached = key to it }
            }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, CommandParser(Catalog.builtIn))

    init {
        viewModelScope.launch {
            closeForgottenSessions()
            val d = data.first { it.loaded }
            // Pick the plan up again after Android has closed the app mid-workout.
            d.active?.let { s -> ui.update { it.copy(plan = d.week.firstOrNull { w -> w.session == s.name }?.plan() ?: d.plans.firstOrNull { p -> p.name == s.name }?.let(d::fitted)) } }
            d.active?.let { s -> d.setsBySession[s.id]?.lastOrNull()?.let { select(it.exerciseId) } }
            app.prefs.rest?.let { (end, total) -> ui.update { it.copy(restEndsAt = end, restTotal = total) } }
            restored.complete(kotlin.Unit)
            retryNotes()
        }
    }

    init {
        // A set logged from a widget, the lock screen or the app shows up on the widgets right away, and so does a rest. Quick changes are drawn once.
        viewModelScope.launch {
            combine(data.filter { it.loaded }, ui.map { it.restEndsAt }.distinctUntilChanged()) { d, rest -> listOf(d.sessions, d.sets, d.favourites, d.fasts, rest) }.distinctUntilChanged().drop(1).collectLatest { delay(400); app.refreshWidgets() }
        }
    }

    init {
        viewModelScope.launch {
            combine(data, ui.map { it.exerciseId to it.restEndsAt }.distinctUntilChanged(), settings) { d, (id, rest), s ->
                if (!d.loaded) null else Pair(s.weightUnit, if (s.lockScreen && s.notifications) Notice.of(d, id, rest) else null)
            }.filterNotNull().distinctUntilChanged().collect { (_, notice) ->
                if (notice == null) Alarms.hideWorkout(app) else Alarms.showWorkout(app, notice)
            }
        }
    }

    val strava get() = app.strava

    init {
        // A workout is sent when its list closes, and every new set moves that.
        viewModelScope.launch {
            combine(data, settings) { d, s -> if (d.loaded && s.stravaAuto) d.sessions to d.sets else null }.filterNotNull().distinctUntilChanged().collectLatest { delay(1000); app.strava.plan() }
        }
    }

    private val calendar = PhoneCalendar(app)
    /** Why the phone's calendar is not up to date, or empty. */
    val calendarProblem = MutableStateFlow("")

    init {
        viewModelScope.launch {
            combine(data, settings) { d, s -> if (d.loaded && s.calendarSync) Agenda.entries(d, s.reminderMinute, LocalDate.now()) else null }
                .flowOn(Dispatchers.Default).filterNotNull().distinctUntilChanged().collectLatest { entries ->
                    // Several changes in a row are written once.
                    delay(700)
                    writeCalendar { write(entries) }
                }
        }
    }

    private suspend fun writeCalendar(work: PhoneCalendar.() -> kotlin.Unit) {
        val problem = withContext(Dispatchers.IO) {
            if (!calendar.allowed) "The app has no access to the calendar"
            else runCatching { calendar.work() }.exceptionOrNull()?.let { "The calendar on this phone said no" }
        }
        calendarProblem.value = problem.orEmpty()
    }

    fun setCalendarSync(on: Boolean) {
        changeSettings { it.copy(calendarSync = on) }
        calendarProblem.value = ""
        if (!on && calendar.allowed) viewModelScope.launch { writeCalendar { remove() } }
    }

    /** The app is on screen again. A workout nobody finished yesterday should not go on today. */
    fun returned(): Job = viewModelScope.launch {
        restored.await()
        closeForgottenSessions()
        if (dao.openSessions().isEmpty() && ui.value.exerciseId != null) {
            // A rest after a set from a widget goes on.
            val resting = (ui.value.restEndsAt ?: 0) > System.currentTimeMillis()
            if (!resting) stopRest()
            // What was logged together a moment ago can still be undone together.
            val recent = dao.allSets().filter { it.createdAt > System.currentTimeMillis() - WorkoutLog.GAP }.map { it.id }.toSet()
            ui.update { u ->
                val fresh = WorkoutUi(batches = u.batches.filter { it.all(recent::contains) })
                if (resting) fresh.copy(exerciseId = u.exerciseId, restEndsAt = u.restEndsAt, restTotal = u.restTotal) else fresh
            }
        }
    }

    /** Waits until a running workout has been picked up again. */
    suspend fun awaitRestored() = restored.await()

    /** Ends sessions nobody finished, at the time of their last set. */
    private suspend fun closeForgottenSessions() {
        val sets = dao.allSets().groupBy { it.sessionId }
        for (s in dao.openSessions()) {
            val last = sets[s.id]?.lastOrNull()?.createdAt ?: s.startedAt
            if (System.currentTimeMillis() - last < FORGOTTEN_MS) continue
            if (sets[s.id].isNullOrEmpty() && dao.allVoiceNotes().none { it.sessionId == s.id }) dao.deleteSession(s.id)
            else dao.update(s.copy(endedAt = last))
            tidyTodos()
        }
    }

    // ---- Session -------------------------------------------------------------------------------------------------

    private suspend fun ensureSession(fasted: Boolean = false, name: String = ui.value.plan?.name.orEmpty()): Session = closeForgottenSessions().let { writes.withLock {
        val now = System.currentTimeMillis()
        val sets = dao.allSets().groupBy { it.sessionId }
        dao.openSessions().firstOrNull() ?: WorkoutLog.sessionFor(now, dao.allSessions().filter { !sets[it.id].isNullOrEmpty() }) { sets[it].orEmpty() }
            // Three hours without a set end a workout, and nothing else does. A different plan keeps its own, or its day could not be ticked off.
            ?.takeIf { it.name.isEmpty() || name.isEmpty() || it.name == name }
            ?.let { s -> s.copy(endedAt = null, name = s.name.ifEmpty { name }, fasted = s.fasted || fasted).also { dao.update(it) } }
            ?: Session(startedAt = System.currentTimeMillis(), fasted = fasted || dao.allFasts().any { it.endedAt == null }, name = name)
            .let { it.copy(id = dao.insert(it)) }
    } }

    /** The workout for something done at [at], without starting one that runs. Makes a new one when none is near. */
    private suspend fun sessionAt(at: Long): Session {
        closeForgottenSessions()
        return writes.withLock {
            val sets = dao.allSets().groupBy { it.sessionId }
            WorkoutLog.sessionFor(at, dao.allSessions()) { sets[it].orEmpty() }?.let { s ->
                s.copy(startedAt = minOf(s.startedAt, at), endedAt = s.endedAt?.let { maxOf(it, at) }).also { if (it != s) dao.update(it) }
            } ?: Session(startedAt = at, endedAt = at, fasted = fastedAt(at)).let { it.copy(id = dao.insert(it)) }
        }
    }

    /** Where in time a set goes. Only a day was said: after what is already there, or in the afternoon. */
    private suspend fun moment(at: SaidTime.At?): Long {
        val time = at?.time ?: return System.currentTimeMillis()
        val sets = dao.allSets()
        val last = if (!at.vague) null else sets.lastOrNull { it.createdAt.toDate() == time.toDate() }?.createdAt?.plus(1)
        val from = last ?: time
        // Several things said for the same moment stay in the order they were said.
        return (sets.filter { it.createdAt in from..from + 60_000 }.maxOfOrNull { it.createdAt + 1 } ?: from).coerceAtMost(System.currentTimeMillis())
    }

    /** Deletes sets, and the workout with them when nothing is left. The times of the workout follow what is left. */
    private suspend fun takeOut(ids: Collection<Long>) = writes.withLock {
        val all = dao.allSets()
        dao.deleteSets(ids.toList())
        ui.update { u -> u.copy(batches = u.batches.map { it - ids.toSet() }.filter { it.isNotEmpty() }) }
        all.filter { it.id in ids }.groupBy { it.sessionId }.forEach { (id, gone) ->
            val s = dao.allSessions().firstOrNull { it.id == id }?.takeIf { it.endedAt != null } ?: return@forEach
            val left = all.filter { it.sessionId == id && it.id !in ids }
            if (left.isEmpty()) { if (dao.allVoiceNotes().none { it.sessionId == id }) dao.deleteSession(id); return@forEach }
            val start = if (gone.minOf { it.createdAt } <= s.startedAt) left.minOf { it.createdAt } else s.startedAt
            val end = if (Math.abs(gone.maxOf { it.createdAt } - s.endedAt!!) < 1000) left.maxOf { it.createdAt } else s.endedAt
            dao.update(s.copy(startedAt = start, endedAt = maxOf(start, end)))
        }
    }

    // ---- The log of what is done -----------------------------------------------------------------------------------------

    /** On the start screen everything said is something already done. It is logged without starting a workout. */
    private var atLog = false
    fun setAtLog(on: Boolean) { atLog = on }
    /** When the last thing was done, if that was said, so "same again" goes to the same time. */
    private var lastAt: SaidTime.At? = null
        get() = field.takeIf { System.currentTimeMillis() - lastAtSet < 5 * 60_000 }
        set(value) { field = value; lastAtSet = System.currentTimeMillis() }
    private var lastAtSet = 0L

    fun tell(text: String, undo: Boolean = false) = ui.update { it.copy(told = Told(text, undo)) }
    /** The remark of the voice has been on screen long enough. */
    fun lineRead(line: String) = ui.update { if (it.line == line) it.copy(line = "") else it }
    fun toldEnough(t: Told) = ui.update { if (it.told?.id == t.id) it.copy(told = null) else it }

    /** Logs what is filled in as done, now or at [at]. */
    fun logDone(t: Todo, at: Long?) {
        viewModelScope.launch { log(List(t.sets) { ParsedSet(t.exerciseId, t.weightKg, t.reps, t.seconds, t.distanceKm) }, ticked = true, at = at?.let { SaidTime.At(it) }, done = true) }
    }

    /** The set logged last, once more, whatever exercise it was. */
    fun logAgain(at: SaidTime.At? = lastAt) {
        viewModelScope.launch {
            val s = dao.allSets().lastOrNull { it.id in ui.value.batches.lastOrNull().orEmpty() } ?: dao.allSets().lastOrNull() ?: return@launch feedback("Nothing to repeat yet", problem = true, speak = true)
            log(listOf(ParsedSet(s.exerciseId, s.weightKg, s.reps, s.seconds, s.distanceKm, s.warmup, s.marks)), ticked = true, at = at, done = true)
        }
    }

    /** One more set of an exercise in the list, done just now. */
    fun addSet(s: SetEntry) {
        viewModelScope.launch { log(listOf(ParsedSet(s.exerciseId, s.weightKg, s.reps, s.seconds, s.distanceKm, s.warmup, s.marks)), ticked = true, done = true) }
    }

    /** The same for a list that may be an older one: then it goes to the end of that session. */
    fun addSetTo(s: SetEntry) {
        val d = data.value
        if (WorkoutLog.current(System.currentTimeMillis(), d.sessions) { d.setsBySession[it].orEmpty() }?.id == s.sessionId) return addSet(s)
        viewModelScope.launch {
            val last = dao.allSets().lastOrNull { it.sessionId == s.sessionId } ?: return@launch
            val id = dao.insert(s.copy(id = 0, createdAt = last.createdAt + 1))
            app.prefs.logged = System.currentTimeMillis() to listOf(id)
            backupSoon()
        }
    }

    /** How the start screen was left: every exercise open, or only the names. */
    var expanded: Boolean
        get() = app.prefs.expanded
        set(value) { app.prefs.expanded = value }

    /** All sets of a workout once more, ending now or starting at [at]. */
    fun copyWorkout(id: Long, at: Long?, onDone: (Long) -> kotlin.Unit) {
        viewModelScope.launch {
            val old = dao.allSessions().firstOrNull { it.id == id } ?: return@launch
            val sets = dao.allSets().filter { it.sessionId == id }.ifEmpty { return@launch }
            val now = System.currentTimeMillis()
            val length = WorkoutLog.lastIn(old, sets) - sets.first().createdAt
            val start = at ?: (now - length)
            // Something else may have been done while the copy would have gone on.
            val session = sessionAt(if (at == null) now else start)
            val from = if (at == null) maxOf(start, dao.allSets().filter { it.sessionId == session.id }.maxOfOrNull { it.createdAt + 1 } ?: start) else start
            val ids = sets.map { s -> dao.insert(s.copy(id = 0, sessionId = session.id, createdAt = (from + s.createdAt - sets.first().createdAt).coerceAtMost(now))) }
            val mine = dao.allSets().filter { it.sessionId == session.id }
            dao.update(session.copy(
                name = session.name.ifEmpty { old.name }, startedAt = minOf(session.startedAt, mine.first().createdAt), endedAt = session.endedAt?.let { maxOf(it, mine.last().createdAt) },
                fasted = session.fasted || fastedAt(mine.first().createdAt),
            ))
            ui.update { it.copy(batches = (it.batches + listOf(ids)).takeLast(30)) }
            tell("Logged ${if (ids.size == 1) "1 set" else "${ids.size} sets"} again", undo = true)
            data.first { d -> ids.all { i -> d.sets.any { it.id == i } } }
            backupSoon()
            onDone(session.id)
        }
    }

    /** Changes sets that are shown as one line. */
    fun changeSets(sets: List<SetEntry>, change: (SetEntry) -> SetEntry) { viewModelScope.launch { sets.forEach { dao.update(change(it)) }; backupSoon() } }

    /** Says how sets were done, or takes it back. Read afresh, as two boxes can be tapped quickly. */
    fun markSets(sets: List<SetEntry>, type: SetType, on: Boolean) {
        val ids = sets.map { it.id }.toSet()
        viewModelScope.launch {
            writes.withLock { dao.allSets().filter { it.id in ids }.forEach { dao.update(it.copy(marks = SetType.with(it.marks, type, on))) } }
            backupSoon()
        }
    }

    /** The same for the sets that come next in this workout. */
    fun markNext(type: SetType, on: Boolean) = ui.update { u -> u.exerciseId?.let { u.copy(marks = u.marks + (it to SetType.with(u.marks[it] ?: 0, type, on))) } ?: u }

    /** Makes one line of equal sets longer or shorter. */
    fun setCount(sets: List<SetEntry>, count: Int) {
        val last = sets.lastOrNull() ?: return
        viewModelScope.launch {
            // At the same moment as the last one, or it could end up after the next line.
            if (count > sets.size) repeat(count - sets.size) { dao.insert(last.copy(id = 0)) } else if (count < sets.size) takeOut(sets.takeLast(sets.size - count).map { it.id })
            backupSoon()
        }
    }

    private var backingUp: Job? = null
    /** Several changes in a row are saved once. */
    private fun backupSoon() {
        backingUp?.cancel()
        backingUp = viewModelScope.launch { delay(4000); autoBackup() }
    }

    fun startWorkout(fasted: Boolean, chosen: Plan? = null) {
        val plan = chosen?.let(data.value::fitted)
        ui.update { it.copy(plan = plan, line = "", message = "", problem = false, batches = emptyList(), warmup = false, marks = emptyMap()) }
        viewModelScope.launch { ensureSession(fasted, plan?.name.orEmpty()) }
        (if (plan != null) plan.exerciseIds.firstOrNull() else data.value.let { d -> d.todos.firstOrNull { !d.isDone(it) }?.exerciseId })?.let(::select)
    }

    // ---- Fasting -------------------------------------------------------------------------------------------------------

    fun startFast(at: Long) { viewModelScope.launch { app.fasts.start(at) } }
    fun stopFast(at: Long) { viewModelScope.launch { app.fasts.stop(at) } }
    fun saveFast(fast: Fast) { viewModelScope.launch { app.fasts.save(fast) } }
    fun deleteFast(fast: Fast) { viewModelScope.launch { app.fasts.delete(fast) } }

    fun setFasted(session: Session, on: Boolean) = viewModelScope.launch { dao.update(session.copy(fasted = on)) }

    fun finishWorkout(aloud: Boolean = false) {
        val line = if (data.value.active?.let { data.value.setsBySession[it.id] }.isNullOrEmpty()) "" else line(if (legless() >= NO_LEGS) Moment.LEGS else Moment.DONE, Facts(days = legless()))
        if (aloud || line.isNotEmpty()) say("Workout saved.", line.ifEmpty { "Great job." })
        endHandsFree()
        voice.cancel()
        stopRest()
        thinking?.cancel()
        ui.update { WorkoutUi(celebration = it.celebration, told = if (line.isEmpty()) null else Told("Workout saved. $line", undo = false)) }
        viewModelScope.launch {
            val over = mutableListOf<Long>()
            writes.withLock {
                for (s in dao.openSessions()) {
                    over += s.id
                    val last = dao.allSets().lastOrNull { it.sessionId == s.id }
                    val empty = last == null && dao.allVoiceNotes().none { it.sessionId == s.id }
                    if (empty) dao.deleteSession(s.id) else dao.update(s.copy(endedAt = Stats.endOf(last?.createdAt, System.currentTimeMillis())))
                }
                tidyTodos()
            }
            retryNotes()
            app.strava.finished(over)
            autoBackup()
        }
    }

    /** Days since the legs were trained, for somebody who does train them and has nothing that hurts. 0 when they got their share today. */
    private fun legless(): Int {
        val d = data.value
        if (d.injuries.isNotEmpty()) return 0
        val last = d.sets.lastOrNull { !it.warmup && d.exerciseById[it.exerciseId]?.muscle?.group in setOf("Legs", "Full body") } ?: return 0
        return ((System.currentTimeMillis() - last.createdAt) / (24 * Fasting.HOUR)).toInt()
    }

    fun deleteSession(id: Long) = viewModelScope.launch {
        if (data.value.active?.id == id) { stopRest(); ui.value = WorkoutUi() }
        dao.deleteSession(id)
    }

    // ---- The training log -----------------------------------------------------------------------------------------------

    private fun fastedAt(at: Long, firstSet: Long? = null) = data.value.fasts.any { Fasting.during(it, at, firstSet) }

    /** Adds a workout that is over. Its exercises come afterwards. */
    fun addWorkout(start: Long, end: Long, name: String, onAdded: (Long) -> kotlin.Unit) = viewModelScope.launch {
        val id = dao.insert(Session(startedAt = start, endedAt = end, name = name, fasted = fastedAt(start)))
        data.first { id in it.sessionById }
        onAdded(id)
    }

    /** [end] is null while it is still going on. The sets move along, or they would count in the wrong week. */
    fun changeWorkout(s: Session, start: Long, end: Long?, name: String) = viewModelScope.launch {
        val sets = dao.allSets().filter { it.sessionId == s.id }
        val first = sets.minOfOrNull { it.createdAt }
        val fasted = fastedAt(start, first?.let { it + start - s.startedAt }).let { if (it != fastedAt(s.startedAt, first)) it else s.fasted }
        dao.move(
            s.copy(startedAt = start, endedAt = end, name = name, fasted = fasted),
            if (start == s.startedAt && end == s.endedAt) emptyList() else if (end == null) sets.map { it.copy(createdAt = it.createdAt.coerceAtLeast(start)) } else WorkoutLog.moved(sets, s.startedAt, start, end),
        )
    }

    /** Adds sets to a workout that may be over. They count as done right after the ones before them. */
    fun addSets(sessionId: Long, t: Todo) = viewModelScope.launch {
        val s = data.value.sessionById[sessionId] ?: return@launch
        var at = if (s.endedAt == null) System.currentTimeMillis() else (dao.allSets().lastOrNull { it.sessionId == sessionId }?.createdAt ?: s.startedAt)
        repeat(t.sets) { dao.insert(SetEntry(0, sessionId, t.exerciseId, t.weightKg, t.reps, t.seconds, t.distanceKm, createdAt = ++at)) }
    }

    /** Gives sets that were logged for the wrong exercise to [to]. */
    fun moveSets(sets: List<SetEntry>, to: String) = viewModelScope.launch { sets.forEach { dao.update(it.copy(exerciseId = to)) } }

    fun savePlan(name: String, exerciseIds: List<String>) = viewModelScope.launch {
        dao.put(CustomPlan("plan-${System.currentTimeMillis()}", name.trim().ifEmpty { "My plan" }, exerciseIds.joinToString(",")))
    }

    /** Saves a new plan and hands over its id once the screens know it. */
    fun newPlan(name: String, exerciseIds: List<String>, onAdded: (String) -> kotlin.Unit) = viewModelScope.launch {
        val id = "plan-${System.currentTimeMillis()}"
        dao.put(CustomPlan(id, name.take(30), exerciseIds.joinToString(",")))
        data.first { d -> d.plans.any { it.id == id } }
        onAdded(id)
    }

    fun changePlan(p: Plan) { viewModelScope.launch { dao.put(CustomPlan(p.id, p.name, p.exerciseIds.joinToString(","))) } }
    fun changeWeek(week: List<WeekDay>) { viewModelScope.launch { storeWeek(week) } }

    fun deletePlan(id: String) = viewModelScope.launch { dao.deletePlan(id) }

    // ---- Superset, rest per exercise, pain and body weight ------------------------------------------------------------

    fun setButtons(on: Boolean) = ui.update { it.copy(buttons = on) }

    fun startSuperset(first: String, second: String) {
        if (first == second) return
        viewModelScope.launch {
            ensureSession()
            dao.setSuperset("$first,$second")
            data.first { it.superset == listOf(first, second) }
            if (ui.value.exerciseId !in listOf(first, second)) select(first)
            val names = data.value.exerciseById
            feedback("Superset: ${names[first]?.name} + ${names[second]?.name}", speak = true, spoken = "Superset: ${names[first]?.name}, ${names[second]?.name}")
        }
    }

    fun endSuperset() { viewModelScope.launch { dao.setSuperset("") } }

    fun restFor(id: String?): Int = data.value.rests[id] ?: settings.value.restSeconds

    /** Null goes back to the common rest in Settings. */
    fun setRest(id: String, seconds: Int?) {
        viewModelScope.launch { if (seconds == null) dao.deleteRest(id) else dao.put(ExerciseRest(id, seconds.coerceIn(10, 900))) }
    }

    fun addPain(exerciseId: String, text: String) {
        val clean = text.trim().take(120)
        if (clean.isNotEmpty()) viewModelScope.launch { dao.insert(PainNote(0, exerciseId, clean, System.currentTimeMillis())) }
    }

    fun howShown() = ui.update { it.copy(how = null) }
    fun injuriesShown() = ui.update { it.copy(showInjuries = false) }
    fun deleteInjury(id: Long) { viewModelScope.launch { dao.deleteInjury(id); dao.deleteNotesOfInjury(id) } }
    fun changeInjury(i: Injury) { viewModelScope.launch { dao.update(i) } }
    fun heal(i: Injury, healed: Boolean) = changeInjury(i.copy(healedAt = if (healed) System.currentTimeMillis() else null))
    fun saveInjuryNote(n: InjuryNote) {
        viewModelScope.launch {
            dao.put(n)
            // The pain cannot be older than the injury.
            data.value.injuries.firstOrNull { it.id == n.injuryId && it.createdAt > n.createdAt }?.let { dao.update(it.copy(createdAt = n.createdAt)) }
        }
    }
    fun deleteInjuryNote(id: Long) { viewModelScope.launch { dao.deleteInjuryNote(id) } }
    fun addInjury(part: BodyPart, side: String) {
        viewModelScope.launch {
            saveInjury(part, side, "")
            ui.update { it.copy(sore = "$side ${part.label.lowercase()}".trim()) }
        }
    }

    /** Listens for the answer once the question has been read aloud. The buttons work all the time. */
    private fun hearSore() {
        if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        viewModelScope.launch {
            // Speech needs a moment to start.
            delay(600)
            while (speaker.speaking) delay(200)
            if (ui.value.sore != null && app.visible && ui.value.phase == VoicePhase.IDLE) listenSore()
        }
    }
    fun listenSore() = listenOnce({ said ->
        if (ui.value.sore != null) Coach.wantsHelp(said)?.let(::answerSore) ?: feedback("Say \"help\" or \"avoid\"", problem = true)
    }) { }

    /** [help] asks the coach, false plans around it, and null only closes the question. The injury is noted either way. */
    fun answerSore(help: Boolean?) {
        val where = ui.value.sore ?: return
        stopListening()
        speaker.stop()
        ui.update { it.copy(sore = null) }
        if (help == true) {
            ui.update { it.copy(open = Target.COACH) }
            askCoach("My $where hurts. What can I do to get better?", aloud = true)
        } else if (help == false) viewModelScope.launch {
            val d = data.value
            val week = PlanMaker.around(d.week, d.exerciseById, d::unfit, d::replacements)
            val changed = week.zip(d.week).sumOf { (new, old) -> old.list.count { o -> new.list.none { it.id == o.id } } }
            if (changed > 0) storeWeek(week)
            val current = ui.value.exerciseId?.let(d.exerciseById::get)?.takeIf { d.active != null && d.risk(it) == Risk.AVOID }
            val other = current?.let { d.alternatives(it).firstOrNull() }
            feedback(
                when {
                    current == null -> "Avoiding what loads your $where"
                    other == null -> "Skip ${current.name}"
                    else -> "Swap ${current.name} for ${other.name}"
                } + if (changed > 0) ". Changed $changed in your week plan" else "", speak = true, problem = true,
            )
            ui.update { it.copy(showInjuries = true) }
        }
    }

    /** One entry per place; reporting it again renews it. */
    private suspend fun saveInjury(part: BodyPart, side: String, exerciseId: String, level: Int? = null) {
        val now = System.currentTimeMillis()
        // Already known: it keeps its start and history.
        val old = dao.allInjuries().firstOrNull { it.part == part.name && it.side == side && it.healedAt == null }
        val id = old?.id ?: dao.insert(Injury(0, part.name, side, exerciseId, now))
        if (level != null) dao.put(InjuryNote(0, id, level, createdAt = now))
        data.first { d -> d.injuries.any { it.id == id } }
    }

    private suspend fun reportPain(c: Command.Pain) {
        val found = Injuries.detect(c.text)
        found.forEach { (part, side) -> saveInjury(part, side, c.exerciseId.orEmpty(), c.level) }
        val where = found.joinToString(" and ") { (part, side) -> "$side ${part.label.lowercase()}".trim() }
        endHandsFree()
        ui.update { it.copy(sore = where) }
        feedback("${where.replaceFirstChar(Char::uppercase)} noted", speak = true, problem = true, spoken = "Noted. Do you want help to get your $where better, or just avoid exercises that load it?")
        hearSore()
    }

    private suspend fun painGone(text: String) {
        val found = Injuries.detect(text)
        fun matches(part: BodyPart?, side: String) = found.any { (p, s) -> p == part && (s.isEmpty() || side.isEmpty() || s == side) }
        val healed = data.value.injuries.filter { matches(it.bodyPart, it.side) }
        val notes = data.value.pain.filter { n -> Injuries.detect(n.text).any { (p, s) -> matches(p, s) } }
        healed.forEach { dao.update(it.copy(healedAt = System.currentTimeMillis())) }
        notes.forEach { dao.deletePain(it.id) }
        feedback(if (healed.isEmpty() && notes.isEmpty()) "Nothing was noted there" else "Good! Take it easy the first time back", speak = true)
    }

    /** Puts [new] in the place of [old] for the rest of this workout. */
    fun swap(old: String, new: String) {
        val u = ui.value
        val plan = u.plan?.takeIf { old in it.exerciseIds }
        if (plan != null) ui.update { it.copy(plan = plan.copy(exerciseIds = plan.exerciseIds.map { id -> if (id == old) new else id }.distinct())) }
        if (u.exerciseId == old || plan == null) select(new)
        val d = data.value
        d.todo(old)?.takeUnless(d::isDone)?.let { t ->
            val e = d.exerciseById[new] ?: return@let
            viewModelScope.launch {
                todoWrites.withLock {
                    dao.deleteTodo(old)
                    if (d.todo(new) == null) dao.put(d.newTodo(e).copy(sets = t.sets, place = t.place))
                }
            }
        }
        val names = data.value.exerciseById
        feedback("${names[old]?.name} is now ${names[new]?.name}")
    }

    // ---- The list for this workout -----------------------------------------------------------------------------------

    private val todoWrites = Mutex()

    private suspend fun tidyTodos() = todoWrites.withLock { dao.replaceTodos(Todo.afterWorkout(dao.allTodos(), dao.allSets(), System.currentTimeMillis())) }

    /** Puts [t] on the list, or changes it. With [done] it is logged at once, for what was done before it was written down. */
    fun addTodo(t: Todo, done: Boolean = false) {
        viewModelScope.launch {
            todoWrites.withLock {
                val old = dao.allTodos().firstOrNull { it.exerciseId == t.exerciseId }
                // Doing a finished one again starts a new count at the end of the list.
                dao.put(if (old == null || old.done(dao.allSets())) t.copy(place = t.since) else t)
            }
            if (done) return@launch finish(t.exerciseId)
            data.first { it.todo(t.exerciseId) != null }
            val d = data.value
            // The first one is ready to log; later ones wait their turn.
            if (d.active != null && d.todo(ui.value.exerciseId)?.let(d::isDone) != false && d.superset.isEmpty()) select(t.exerciseId)
        }
    }

    fun removeTodo(id: String) { viewModelScope.launch { dao.deleteTodo(id) } }

    fun checkTodo(t: Todo) { viewModelScope.launch { finish(t.exerciseId) } }

    private suspend fun finish(id: String) {
        todoWrites.withLock {
            // Read from the database, so a quick second tap finds nothing left to log.
            val t = dao.allTodos().firstOrNull { it.exerciseId == id } ?: return
            val missing = t.sets - t.count(dao.allSets())
            if (missing <= 0) return
            log(List(missing) { ParsedSet(id, t.weightKg, t.reps, t.seconds, t.distanceKm) }, ticked = true)
        }
        if (data.value.superset.isNotEmpty()) return
        val sets = dao.allSets()
        val next = dao.allTodos().firstOrNull { !it.done(sets) } ?: return
        val said = ui.value.message
        select(next.exerciseId)
        feedback("$said · next: ${data.value.exerciseById[next.exerciseId]?.name}")
    }

    fun uncheckTodo(t: Todo) {
        viewModelScope.launch {
            val ids = t.logged(dao.allSets()).map { it.id }
            dao.deleteSets(ids)
            ui.update { u -> u.copy(batches = u.batches.map { it - ids.toSet() }.filter { it.isNotEmpty() }) }
            feedback(if (ids.size == 1) "Removed the set" else "Removed ${ids.size} sets")
        }
    }

    fun setFavourite(exerciseId: String, on: Boolean) {
        viewModelScope.launch { if (on) dao.put(Favourite(exerciseId, System.currentTimeMillis())) else dao.deleteFavourite(exerciseId); backupSoon() }
    }

    fun setGoal(g: Goal) { viewModelScope.launch { dao.put(g) } }
    fun deleteGoal(exerciseId: String) { viewModelScope.launch { dao.deleteGoal(exerciseId) } }

    fun deletePain(id: Long) { viewModelScope.launch { dao.deletePain(id) } }

    /** One weight a day; a new one replaces it. */
    fun setBodyWeight(kg: Double) = measure(Measure.WEIGHT, kg)

    fun measure(m: Measure, value: Double) { viewModelScope.launch { store(m, value) } }

    /** Writes down or corrects a reading. There is one a day, so another from the same day goes. */
    fun saveReading(m: Measure, r: Reading) {
        viewModelScope.launch {
            if (r.id == 0L && r.at.toDate() == LocalDate.now()) return@launch store(m, r.value)
            Readings.sameDay(data.value.readings(m), r.at, r.id)?.let { remove(m, it.id) }
            if (m == Measure.WEIGHT) dao.put(BodyWeight(r.id, r.value, r.at)) else dao.put(Measurement(r.id, m.name, r.value, r.at))
        }
    }

    fun deleteReading(m: Measure, id: Long) { viewModelScope.launch { remove(m, id) } }
    private suspend fun remove(m: Measure, id: Long) = if (m == Measure.WEIGHT) dao.deleteBodyWeight(id) else dao.deleteMeasurement(id)

    private suspend fun store(m: Measure, value: Double) {
        val change = data.value.bodyGoal?.list?.firstOrNull { it.measure == m }
        val first = change != null && change.reached(value) && !change.reached(data.value.measured(m) ?: change.from)
        val today = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (m == Measure.WEIGHT) {
            dao.deleteBodyWeightsFrom(today)
            dao.insert(BodyWeight(0, value, System.currentTimeMillis()))
        } else {
            dao.deleteMeasurementsFrom(m.name, today)
            dao.insert(Measurement(0, m.name, value, System.currentTimeMillis()))
        }
        if (first && settings.value.celebrate) {
            ui.update { it.copy(celebration = Celebration(m.label, emptyList(), m.describe(value), "You said it. You did it.", Quotes.forRecords.random(), "GOAL REACHED")) }
            sfx.bigRecord()
        }
    }

    /** Saves the goal together with the readings it starts from. */
    fun saveBodyGoal(goal: BodyGoal, now: Map<Measure, Double>) {
        viewModelScope.launch {
            // The old goal goes first, or a new reading could celebrate it.
            dao.clearBodyGoal()
            data.first { it.bodyGoal == null }
            now.forEach { (m, v) -> if (v != data.value.measured(m) && v in m.range) store(m, v) }
            dao.put(goal)
            data.first { it.bodyGoal == goal }
            if (data.value.week.isEmpty()) planFromGoal()
        }
    }

    /** Fills the week with what the goal asks for, around what hurts. */
    fun planFromGoal() {
        val d = data.value
        val goal = d.bodyGoal ?: return
        val week = d.planWeek(goal)
        viewModelScope.launch { storeWeek(week) }
    }

    // ---- Equipment -----------------------------------------------------------------------------------------------------

    private val kitWrites = Mutex()
    /** Adds [kg] to the usual weights for [q], or takes it off. */
    fun toggleUsual(q: Equipment, kg: Double) = viewModelScope.launch {
        kitWrites.withLock {
            val row = dao.allKit().firstOrNull { it.kit == MyKit.usualKey(q) } ?: OwnedKit(MyKit.usualKey(q))
            val rest = row.list.filter { Math.abs(it.kg - kg) > 0.01 }
            dao.put(row.with(if (rest.size < row.list.size) rest else rest + Load(kg, 1)))
        }
    }

    private fun changeKit(k: Kit, change: (OwnedKit) -> OwnedKit) = viewModelScope.launch {
        // One at a time, or two quick taps could both start from the same list.
        kitWrites.withLock {
            val rows = dao.allKit()
            dao.put(change(rows.firstOrNull { it.kit == k.name } ?: OwnedKit(k.name)))
            if (rows.all { it.kit.startsWith(MyKit.USUAL) }) changeSettings { it.copy(onlyMine = true) }
        }
    }
    fun setKit(k: Kit, on: Boolean) { changeKit(k) { it.copy(owned = on) } }
    /** [count] 0 takes the weight off the list. */
    fun setLoad(k: Kit, kg: Double, count: Int) { changeKit(k) { r -> r.with(r.list.filter { Math.abs(it.kg - kg) > 0.01 } + Load(kg, count.coerceIn(0, 40))) } }

    /** Swaps what the week plan has no equipment for. */
    fun fitWeek() {
        val d = data.value
        viewModelScope.launch { storeWeek(PlanMaker.around(d.week, d.exerciseById, d::unfit, d::replacements)) }
    }

    private suspend fun storeWeek(week: List<WeekDay>) {
        dao.replaceWeek(week)
        changeSettings { it.copy(trainingDays = week.filter { d -> d.list.isNotEmpty() }.map { d -> d.day }.toSet()) }
    }
    fun deleteBodyGoal() { viewModelScope.launch { dao.clearBodyGoal() } }

    // ---- Exercise and inputs ---------------------------------------------------------------------------------------

    fun select(exerciseId: String) {
        val d = data.value
        val e = d.exerciseById[exerciseId] ?: return
        val history = d.history(e)
        val today = d.active?.let { s -> history.firstOrNull { it.sessionId == s.id } }?.sets?.lastOrNull()
        // Start from the first working set last time, because that is what comes next.
        if (d.superset.isNotEmpty() && exerciseId !in d.superset) endSuperset()
        // Pain noted earlier in this same workout is no news.
        val warning = if (d.risk(e) == Risk.OK) d.painOf(exerciseId)?.takeIf { it.createdAt < (d.active?.startedAt ?: 0) }?.let { "Careful: ${it.text}" }
        else d.warning(e) + d.alternatives(e).firstOrNull()?.takeIf { d.risk(e) == Risk.AVOID }?.let { ". Try ${it.name}" }.orEmpty()
        val last = today ?: history.firstOrNull()?.sets?.let { l -> l.firstOrNull { !it.warmup } ?: l.first() }
        val target = if (today == null) d.target(exerciseId)?.second else null
        val listed = d.todo(exerciseId)?.takeUnless(d::isDone)
        ui.update {
            it.copy(
                exerciseId = exerciseId,
                weight = listed?.weightKg ?: last?.weightKg ?: if (e.kind == Kind.WEIGHT) d.firstWeight(e) else 0.0,
                reps = listed?.reps?.takeIf { r -> r > 0 } ?: target?.reps?.takeIf { r -> r > 0 } ?: last?.reps?.takeIf { r -> r > 0 } ?: 8,
                seconds = listed?.seconds?.takeIf { s -> s > 0 } ?: target?.seconds?.takeIf { s -> s > 0 } ?: last?.seconds?.takeIf { s -> s > 0 } ?: if (e.kind == Kind.CARDIO) 1200 else 60,
                distance = listed?.distanceKm ?: last?.distanceKm ?: 0.0,
                draft = null, warmup = false, line = "", message = warning.orEmpty(), heard = "", problem = warning != null, teach = null,
            )
        }
    }

    fun setWeight(v: Double) = ui.update { it.copy(weight = v.coerceIn(0.0, CommandParser.MAX_KG)) }
    fun setReps(v: Int) = ui.update { it.copy(reps = v.coerceIn(1, CommandParser.MAX_REPS.toInt())) }
    fun setSeconds(v: Int) = ui.update { it.copy(seconds = v.coerceIn(5, 86_400)) }
    fun setDistance(v: Double) = ui.update { it.copy(distance = v.coerceIn(0.0, 500.0)) }
    fun toggleWarmup() = ui.update { it.copy(warmup = !it.warmup) }

    fun addExercise(name: String, muscle: Muscle, equipment: Equipment, onAdded: (String) -> kotlin.Unit) {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) return
        data.value.exercises.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { onAdded(it.id); return }
        val id = "custom-${Catalog.slug(clean)}-${System.currentTimeMillis().toString(36)}"
        viewModelScope.launch {
            dao.put(CustomExercise(id, clean, muscle.name, equipment.name))
            data.first { id in it.exerciseById }
            onAdded(id)
        }
    }

    /** Why an own exercise cannot be changed to this, or null. */
    fun exerciseProblem(id: String, name: String, muscle: Muscle, equipment: Equipment): String? {
        val d = data.value
        if (d.exercises.any { it.id != id && it.name.equals(name.trim(), ignoreCase = true) }) return "There is already one with that name"
        val kind = toExercise(CustomExercise(id, name, muscle.name, equipment.name))?.kind
        return if (d.setsByExercise[id].orEmpty().isNotEmpty() && kind != d.exerciseById[id]?.kind) "It has sets that are counted in another way" else null
    }

    fun changeExercise(id: String, name: String, muscle: Muscle, equipment: Equipment) {
        val clean = name.trim().take(60)
        if (clean.isNotEmpty() && exerciseProblem(id, clean, muscle, equipment) == null) viewModelScope.launch { dao.put(CustomExercise(id, clean, muscle.name, equipment.name)) }
    }

    /** Its sets go to [to], or are deleted too. */
    fun deleteExercise(id: String, to: Exercise?) {
        ui.update { if (it.exerciseId == id) it.copy(exerciseId = to?.id) else it }
        viewModelScope.launch { dao.deleteExercise(id, to) }
    }

    fun nextExercise() {
        val u = ui.value
        val ids = u.plan?.exerciseIds.orEmpty()
        // After a superset, go on from the later of the two.
        val at = (data.value.superset + u.exerciseId).maxOf { ids.indexOf(it) }
        val next = ids.getOrNull(at + 1)
        when {
            u.plan == null -> {
                val d = data.value
                val now = d.todos.indexOfFirst { it.exerciseId == u.exerciseId }
                val listed = (d.todos.drop(now + 1) + d.todos.take(now.coerceAtLeast(0))).firstOrNull { !d.isDone(it) }
                if (listed == null) feedback("Say or pick the next exercise")
                else { select(listed.exerciseId); feedback("Next: ${d.exerciseById[listed.exerciseId]?.name}", speak = true) }
            }
            next == null || u.exerciseId !in ids && ids.isEmpty() -> feedback("That was the last one. Finish when ready", speak = true)
            else -> { select(next); feedback("Next: ${data.value.exerciseById[next]?.name}", speak = true) }
        }
    }

    // ---- Logging -------------------------------------------------------------------------------------------------

    fun logFromButtons() {
        val u = ui.value
        val e = data.value.exerciseById[u.exerciseId] ?: return
        val set = when (e.kind) {
            Kind.CARDIO -> ParsedSet(e.id, seconds = u.seconds, distanceKm = u.distance, warmup = u.warmup)
            Kind.TIMED -> ParsedSet(e.id, u.weight, seconds = u.seconds, warmup = u.warmup)
            else -> ParsedSet(e.id, u.weight, u.reps, warmup = u.warmup)
        }
        viewModelScope.launch { log(listOf(set)) }
    }

    /** Repeats the latest set of this exercise: from this session, otherwise the matching set from last time. */
    fun logSame() {
        val d = data.value
        val e = d.exerciseById[ui.value.exerciseId] ?: return feedback("Pick an exercise first", problem = true)
        val template = d.sameAsLast(e) ?: return feedback("No earlier ${e.name} to repeat", problem = true, speak = true)
        viewModelScope.launch {
            log(listOf(ParsedSet(e.id, template.weightKg, template.reps, template.seconds, template.distanceKm, template.warmup)))
        }
    }

    /** [ticked] sets were done some time ago, so no rest follows them. */
    private suspend fun log(said: List<ParsedSet>, ticked: Boolean = false, at: SaidTime.At? = null, done: Boolean = false) {
        endHandsFree()
        // Done before now, or told outside a workout: written down where it belongs, with no rest after it.
        closeForgottenSessions()
        val quiet = done || at != null || atLog && dao.openSessions().isEmpty()
        val time = moment(at)
        val session = if (quiet) sessionAt(time) else ensureSession()
        // The boxes on the workout screen count for what is done now, together with what was said.
        val parsed = if (quiet || ticked) said else said.map { it.copy(marks = it.marks or (ui.value.marks[it.exerciseId] ?: 0)) }
        lastAt = at
        val d = data.value
        val ids = mutableListOf<Long>()
        val records = mutableListOf<Triple<Exercise, SetEntry, Set<PrType>>>()
        var goalSet: Pair<Exercise, SetEntry>? = null
        // Read the history straight from the database; the screen state may lag behind a quick second tap.
        val known = dao.allSets().toMutableList()
        var next = if (at == null) System.currentTimeMillis() else time
        for (p in parsed) {
            val e = d.exerciseById[p.exerciseId] ?: continue
            val entry = SetEntry(0, session.id, p.exerciseId, p.weightKg, p.reps, p.seconds, p.distanceKm, p.warmup, next++, p.marks)
            val saved = entry.copy(id = dao.insert(entry))
            Stats.records(saved, known.filter { it.exerciseId == e.id }, e.kind).takeIf { it.isNotEmpty() }?.let { records += Triple(e, saved, it) }
            d.goals[e.id]?.let { g -> if (g.metBy(saved) && !g.reached(known.filter { it.exerciseId == e.id })) goalSet = e to saved }
            known += saved
            ids += saved.id
        }
        if (ids.isNotEmpty()) app.prefs.logged = System.currentTimeMillis() to ids
        val last = parsed.lastOrNull() ?: return
        val e = d.exerciseById[last.exerciseId] ?: return
        val summary = if (parsed.map { it.exerciseId }.distinct().size > 1) "Logged ${parsed.size} sets"
        else (if (parsed.size > 1) "${parsed.size} sets · " else "") + SetEntry(
            0, 0, last.exerciseId, last.weightKg, last.reps, last.seconds, last.distanceKm, createdAt = 0, marks = parsed.map { it.marks }.distinct().singleOrNull() ?: 0,
        ).full(e.kind) + if (at == null || System.currentTimeMillis() - time < 60_000) "" else " · ${time.toDate().pretty()} ${time.atClock(app)}"
        ui.update {
            it.copy(
                // During a workout the screen says so itself, next to its own undo button.
                told = if (!quiet) null else Told((if (parsed.map { p -> p.exerciseId }.distinct().size == 1) "${e.name} · " else "") + summary, undo = true),
                exerciseId = e.id,
                weight = last.weightKg,
                reps = last.reps.takeIf { r -> r > 0 } ?: it.reps,
                seconds = last.seconds.takeIf { s -> s > 0 } ?: it.seconds,
                distance = last.distanceKm,
                draft = null, warmup = false, batches = (it.batches + listOf(ids.toList())).takeLast(30),
            )
        }
        sfx.tick()
        // Only the first set after a break says how long it was, and only for what is done now.
        val away = if (at != null) 0 else known.filter { it.id !in ids }.maxOfOrNull { it.createdAt }?.let { ((System.currentTimeMillis() - it) / (24 * Fasting.HOUR)).toInt() } ?: 0
        val facts = Facts(if (e.kind == Kind.TIMED || e.kind == Kind.CARDIO) 0.0 else last.weightKg, last.reps, away)
        val sessions = d.sessionById + (session.id to session)
        val now = LocalDate.now()
        val finished = d.week.firstOrNull { w ->
            fun full(sets: List<SetEntry>) = Week.progress(w, Week.sets(w, d.week, sets, sessions, now)).let { (done, all) -> all > 0 && done == all }
            full(known) && !full(known.filter { it.id !in ids })
        }
        val planned = if (finished == null) "" else " · ${finished.name}'s plan is done!"
        val big = records.lastOrNull { r -> r.third.any { it.big } }
        val reached = goalSet
        if (reached != null) {
            val (goalExercise, set) = reached
            if (settings.value.celebrate) {
                ui.update {
                    it.copy(celebration = Celebration(goalExercise.name, big?.takeIf { b -> b.second.id == set.id }?.third.orEmpty().filter { t -> t.big }, set.describe(goalExercise.kind), "You said it. You did it.", Quotes.forRecords.random(), "GOAL REACHED"))
                }
                sfx.bigRecord()
                viewModelScope.launch { delay(1700); say("Goal reached! ${goalExercise.name}.", line(Moment.RECORD, Facts.of(set, goalExercise)).ifEmpty { "You said it, you did it." }) }
            }
            feedback("✓ $summary · Goal reached!$planned", speak = !settings.value.celebrate)
        } else if (big != null && settings.value.celebrate) {
            val line = line(Moment.RECORD, Facts.of(big.second, big.first)).ifEmpty { HYPE.random() }
            ui.update {
                it.copy(celebration = Celebration(big.first.name, big.third.filter { t -> t.big }, big.second.describe(big.first.kind), line, Quotes.forRecords.random()))
            }
            sfx.bigRecord()
            feedback("✓ $summary$planned")
            // Let the fanfare land before talking over it.
            viewModelScope.launch { delay(1700); say("New personal record!", line) }
        } else if (finished != null && settings.value.celebrate) {
            ui.update { it.copy(celebration = Celebration(finished.title, emptyList(), "Everything done", "That is ${finished.name} in the bag.", Quotes.forRecords.random(), "DAILY GOAL REACHED")) }
            sfx.bigRecord()
            feedback("✓ $summary$planned")
            viewModelScope.launch { delay(1700); say("That was everything on the plan.", line(Moment.RECORD).ifEmpty { "Well done!" }) }
        } else if (records.isNotEmpty()) {
            sfx.smallRecord()
            feedback("✓ $summary · Rep record!$planned", speak = true, spoken = "${spoken(last, e, parsed.size)}. Rep record!", line = line(Moment.RECORD, facts))
        } else {
            feedback("✓ $summary$planned", speak = true, spoken = spoken(last, e, parsed.size), line = line(if (facts.days >= AWAY && d.injuries.isEmpty()) Moment.BACK else Moment.SET, facts))
        }
        if (quiet) {
            backupSoon()
            // One rest for all that was said, and none after what was done at another time.
            if (settings.value.restAnywhere && at == null && restFollows(last, e.kind)) startRest(restFor(e.id))
            return
        }
        if (ticked) return
        val pair = d.superset
        val partner = d.partner(e.id)
        if (partner != null && !last.warmup) {
            val done = ui.value.message
            val line = ui.value.line
            select(partner.id)
            val pain = ui.value.message
            feedback("$done · now ${partner.name}" + if (pain.isEmpty()) "" else ". $pain", problem = pain.isNotEmpty(), shown = line)
            // Straight on to the second exercise; rest when both are done.
            if (e.id == pair.first()) { stopRest(); startHandsFree(afterSignal = true) } else startRest(pair.maxOf(::restFor))
        } else if (restFollows(last, e.kind)) startRest(restFor(e.id))
    }

    private fun restFollows(s: ParsedSet, kind: Kind) = kind != Kind.CARDIO && !s.warmup

    private fun spoken(s: ParsedSet, e: Exercise, count: Int): String = when (e.kind) {
        Kind.CARDIO, Kind.TIMED -> "${e.name}, logged"
        else -> (if (count > 1) "$count sets, " else "") + (if (s.weightKg > 0) "${Units.shown(s.weightKg).trim()} ${Units.weight.spoken}, " else "") + (if (s.reps == 1) "1 rep" else "${s.reps} reps") + SetType.of(s.marks).joinToString("") { ", ${it.label.lowercase()}" }
    }

    fun undo() {
        val u = ui.value
        if (u.told?.removed == true && app.prefs.removed != null) { viewModelScope.launch { putBack() }; return }
        viewModelScope.launch {
            val ids = u.batches.lastOrNull() ?: latest().lastOrNull()?.let { listOf(it.id) }
            if (ids == null) return@launch feedback("Nothing to undo")
            val back = dao.allSets().lastOrNull { it.id in ids }?.exerciseId
            takeOut(ids)
            ui.update { it.copy(celebration = null, told = null) }
            // In a superset the undone set belongs to the other exercise.
            if (back != null && back in data.value.superset) select(back)
            stopRest()
            feedback(if (ids.size == 1) "Removed the last set" else "Removed ${ids.size} sets", speak = true)
        }
    }

    /** Takes back exactly [ids], for a button that says what they are. Returns what is gone, or null when it already was. */
    suspend fun takeBack(ids: Collection<Long>): String? {
        val sets = dao.allSets().filter { it.id in ids }.ifEmpty { return null }
        takeOut(sets.map { it.id })
        ui.update { it.copy(celebration = null, told = null) }
        stopRest()
        backupSoon()
        return WorkoutLog.told(sets) { data.value.exerciseById[it] }
    }

    fun deleteSet(id: Long) = viewModelScope.launch { removeSet(id) }

    /** Removes one set and keeps it for a while, in case it was the wrong one. */
    suspend fun removeSet(id: Long) {
        val all = dao.allSets()
        val set = all.firstOrNull { it.id == id } ?: return
        val gone = Removed(System.currentTimeMillis(), listOf(set), dao.allSessions().filter { it.id == set.sessionId })
        val removed = app.prefs.removed?.and(gone) ?: gone
        app.prefs.removed = removed
        takeOut(listOf(id))
        // Nothing to rest from when the set that started it was a mistake.
        if (all.maxByOrNull { it.createdAt }?.id == id) stopRest()
        ui.update { it.copy(celebration = null, told = Told("Removed ${WorkoutLog.told(removed.sets) { e -> data.value.exerciseById[e] }}", undo = true, removed = true)) }
        backupSoon()
    }

    /** Puts back what [removeSet] took. Returns what it was, or null when there is nothing to put back. */
    suspend fun putBack(): String? {
        val removed = app.prefs.removed ?: return null
        app.prefs.removed = null
        writes.withLock { dao.putBack(removed) }
        ui.update { it.copy(told = null) }
        backupSoon()
        return WorkoutLog.told(removed.sets) { data.value.exerciseById[it] }
    }

    fun updateSet(set: SetEntry) = viewModelScope.launch { dao.update(set) }

    fun dismissCelebration() = ui.update { it.copy(celebration = null) }

    // ---- Rest ----------------------------------------------------------------------------------------------------

    fun startRest(seconds: Int) {
        if (seconds <= 0) return
        endHandsFree()
        val end = System.currentTimeMillis() + seconds * 1000L
        app.prefs.rest = end to seconds
        ui.update { it.copy(restEndsAt = end, restTotal = seconds) }
        Alarms.startRest(app, end)
    }

    fun extendRest() {
        val end = ui.value.restEndsAt ?: return
        startRest((((end - System.currentTimeMillis()) / 1000).toInt()).coerceAtLeast(0) + 30)
    }

    fun stopRest() {
        app.prefs.rest = null
        ui.update { it.copy(restEndsAt = null) }
        Alarms.cancelRest(app)
    }

    /** The countdown reached zero on screen. The alarm makes the noise. */
    fun restElapsed() {
        val line = line(Moment.NEXT)
        ui.update { it.copy(restEndsAt = null, line = line) }
        if (line.isNotEmpty()) say(line)
        startHandsFree(afterSignal = true)
    }

    /** The rest ended while the app was not on screen. */
    fun restOver() {
        val end = ui.value.restEndsAt ?: return
        if (end <= System.currentTimeMillis() + 1000) ui.update { it.copy(restEndsAt = null) }
    }

    fun skipRest() {
        stopRest()
        startHandsFree(afterSignal = false)
    }

    // ---- Hands-free ------------------------------------------------------------------------------------------------

    /**
     * Listens from the end of the rest until the set is logged. Android stops listening after a few silent seconds,
     * so it is started again and again, for at most [HANDS_FREE_MS].
     */
    private fun startHandsFree(afterSignal: Boolean) {
        val s = settings.value
        val allowed = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        // The start screen and the widgets only listen when asked to.
        if (atLog || data.value.active == null) return
        if (!s.handsFree || !allowed || !app.visible || ui.value.phase != VoicePhase.IDLE) return
        handsFreeUntil = System.currentTimeMillis() + HANDS_FREE_MS
        ui.update { it.copy(handsFree = true, message = "Do your set, then say it", problem = false, heard = "") }
        // The rest signal must not be the first thing the microphone hears.
        listenAgain(if (afterSignal) 1200 else 300)
    }

    private fun listenAgain(wait: Long) {
        handsFree?.cancel()
        handsFree = viewModelScope.launch {
            delay(wait)
            while (speaker.speaking) delay(200)
            if (System.currentTimeMillis() >= handsFreeUntil) {
                endHandsFree()
                feedback("Tap the mic or press volume up")
                return@launch
            }
            if (!ui.value.handsFree) return@launch
            ui.update { it.copy(phase = VoicePhase.LISTENING, heard = "") }
            voice.start(VoiceInput.US_ENGLISH, listener)
        }
    }

    /** Safe to call at any time. Leaves a recording the user started alone. */
    fun endHandsFree() {
        if (!ui.value.handsFree) return
        handsFree?.cancel()
        val listening = ui.value.phase == VoicePhase.LISTENING
        if (listening) voice.cancel()
        ui.update { it.copy(handsFree = false, phase = if (listening) VoicePhase.IDLE else it.phase) }
    }

    private fun handleHandsFree(alternatives: List<String>) {
        val ctx = parseContext()
        ui.update { it.copy(phase = VoicePhase.THINKING, heard = alternatives.first()) }
        val own = ownCommand(alternatives, ctx)
        thinking = viewModelScope.launch {
            // A phrase the user chose may end the workout, because that asks first. Nothing goes to the AI from here.
            val command = own?.first?.takeIf { it != Command.Unclear } ?: answered(alternatives) ?: followed(alternatives) ?: withContext(Dispatchers.Default) {
                alternatives.map { parser.value.parse(it, ctx) }.let { all ->
                    all.firstOrNull { it is Command.Log } ?: all.firstOrNull { it.safeHandsFree }
                }
            }
            if (command != null) {
                if (command.endsHandsFree || own != null && command == Command.Finish) endHandsFree()
                if (own != null) runOwn(own) else run(command, alternatives.first())
                ui.update { u -> u.copy(said = alternatives.first(), saidSets = if (command is Command.Log) u.batches.lastOrNull().orEmpty() else emptyList(), talk = (u.talk + (alternatives.first() to u.message)).takeLast(TALK)) }
            }
            if (ui.value.phase == VoicePhase.THINKING) ui.update { it.copy(phase = VoicePhase.IDLE, heard = "") }
            if (ui.value.handsFree) listenAgain(400)
        }
    }

    // ---- Voice ---------------------------------------------------------------------------------------------------

    fun micPressed() {
        when (ui.value.phase) {
            VoicePhase.LISTENING -> {
                // A tap makes it a normal recording: use what was said and do not start again.
                handsFree?.cancel()
                ui.update { it.copy(handsFree = false) }
                voice.finish()
            }
            VoicePhase.THINKING -> {
                endHandsFree()
                thinking?.cancel()
                ui.update { it.copy(phase = VoicePhase.IDLE) }
            }
            VoicePhase.IDLE -> listen()
        }
    }

    private val listener = object : VoiceInput.Listener {
        override fun onPartial(text: String) { ui.update { it.copy(heard = text) } }
        override fun onHeard(alternatives: List<String>) { talking = true; handle(alternatives) }
        override fun onProblem(message: String, retrying: Boolean, silence: Boolean) {
            if (ui.value.handsFree && !retrying) {
                if (silence) return listenAgain(250)
                endHandsFree()
            }
            ui.update { it.copy(phase = if (retrying) VoicePhase.LISTENING else VoicePhase.IDLE, line = "", message = message, problem = !retrying) }
        }
    }

    private fun listen() {
        endHandsFree()
        speaker.stop()
        dismissCelebration()
        ui.update { it.copy(phase = VoicePhase.LISTENING, heard = "", line = "", message = "", problem = false, teach = null) }
        voice.start(VoiceInput.US_ENGLISH, listener)
    }

    fun stopListening() {
        endHandsFree()
        if (ui.value.phase != VoicePhase.LISTENING) return
        voice.cancel()
        ui.update { it.copy(phase = VoicePhase.IDLE) }
    }

    private fun parseContext(): ParseContext {
        val u = ui.value
        val latest = data.value.active?.let { s -> data.value.setsBySession[s.id]?.lastOrNull { it.exerciseId == u.exerciseId } }
        return when {
            u.draft != null -> ParseContext(u.draft.exerciseId, u.draft.weightKg, u.draft.reps)
            u.exerciseId == null -> ParseContext()
            // Nobody chose the weight on screen, so it has to be asked for.
            latest == null && data.value.let { d -> d.exerciseById[u.exerciseId]?.let { e -> e.kind == Kind.WEIGHT && d.setsByExercise[e.id].isNullOrEmpty() && d.todo(e.id) == null && u.weight == d.firstWeight(e) } == true } -> ParseContext(u.exerciseId)
            // Without a set today, "8 reps" uses the weight on screen.
            else -> ParseContext(u.exerciseId, latest?.weightKg ?: u.weight, latest?.reps ?: u.reps)
        }
    }

    /** Entry point for recognised speech and for typed text. */
    fun handle(alternatives: List<String>) {
        val text = alternatives.firstOrNull() ?: return
        if (ui.value.handsFree) return handleHandsFree(alternatives)
        if (ui.value.sore != null) {
            Coach.wantsHelp(text)?.let { return answerSore(it) }
            answerSore(null)
        }
        if (ui.value.draft != null && CANCEL.matches(text.trim())) return dropDraft()
        ui.update { it.copy(phase = VoicePhase.THINKING, heard = text, problem = false, said = text, saidSets = emptyList()) }
        val ctx = parseContext()
        val own = ownCommand(alternatives, ctx)
        val before = ui.value.batches.lastOrNull()
        fun remember() = ui.update { u -> u.copy(saidSets = u.batches.lastOrNull()?.takeIf { it != before }.orEmpty(), talk = (u.talk + (text to u.message)).takeLast(TALK)) }
        thinking = viewModelScope.launch {
            if (own != null) {
                runOwn(own)
                remember()
                if (ui.value.phase == VoicePhase.THINKING) ui.update { it.copy(phase = VoicePhase.IDLE) }
                return@launch
            }
            val command = answered(alternatives) ?: followed(alternatives) ?: withContext(Dispatchers.Default) {
                // Only trust a lower-ranked alternative when it is a complete set or a command.
                val all = alternatives.map { parser.value.parse(it, ctx) }
                all.first().takeIf { it !is Command.Unclear && it !is Command.Select } ?: all.firstOrNull { it is Command.Log } ?: all.first()
            }
            run(command, text)
            remember()
            if (ui.value.phase == VoicePhase.THINKING) ui.update { it.copy(phase = VoicePhase.IDLE) }
        }
    }

    /** Written instead of said. With [instead] the sets from what was heard wrong are taken away first. */
    fun write(text: String, instead: Boolean) {
        val clean = text.trim().take(500)
        if (clean.isEmpty()) return
        stopListening()
        thinking?.cancel()
        talking = false
        viewModelScope.launch {
            val wrong = ui.value.saidSets
            if (instead && wrong.isNotEmpty()) {
                takeOut(wrong)
                ui.update { it.copy(celebration = null, told = null) }
                data.first { d -> d.sets.none { it.id in wrong } }
            }
            handle(listOf(clean))
        }
    }

    // ---- The user's own commands ---------------------------------------------------------------------------------------

    /** What an own command comes down to, with the full sentence for the AI if the app cannot read it itself. */
    private fun ownCommand(alternatives: List<String>, ctx: ParseContext, commands: List<CustomCommand> = data.value.commands): Pair<Command, String>? {
        val match = alternatives.firstNotNullOfOrNull { Shortcuts.find(it, commands) } ?: return null
        val text = match.text ?: return (Shortcuts.action(match.command, ctx.exerciseId) ?: Command.Missing) to alternatives.first()
        return parser.value.parseWritten(text, ctx) to text
    }

    private suspend fun runOwn(own: Pair<Command, String>) {
        val (command, text) = own
        if (command == Command.Finish || command == Command.Undo) ui.update { it.copy(confirm = command) }
        else if (command == Command.Unclear) askAi(text, heard = ui.value.heard.ifEmpty { text })
        else run(command, text)
    }

    fun answerConfirm(yes: Boolean) {
        val command = ui.value.confirm ?: return
        ui.update { it.copy(confirm = null) }
        if (yes) viewModelScope.launch { run(command, "") }
    }

    fun opened() = ui.update { it.copy(open = null) }
    /** Forgets the pages and questions that were about to be shown. */
    fun dropPages() = ui.update { it.copy(open = null, how = null, showInjuries = false, confirm = null) }

    /** What [said] would do with [command] alone. Null when it does not match. */
    fun tryOut(said: String, command: CustomCommand): Pair<Command, String>? = ownCommand(listOf(said), parseContext(), listOf(command.copy(enabled = true)))

    val hasAi: Boolean get() = app.ai.configured

    /** The command to change when [words] did not work: the one that took them, or a new one. */
    fun commandFor(words: String): CustomCommand =
        Shortcuts.find(words, data.value.commands)?.command ?: CustomCommand(phrases = words)

    /** What the app does with these words when no own command takes them. */
    fun builtIn(phrase: String): Command = parser.value.parse(phrase, parseContext())

    /** Saves it, then reads the words that were kept for later once more. */
    fun saveCommand(c: CustomCommand) {
        viewModelScope.launch {
            val id = dao.put(if (c.createdAt == 0L) c.copy(createdAt = System.currentTimeMillis()) else c)
            val d = data.first { x -> x.commands.any { it.id == id } }
            var logged = 0
            for (n in dao.allVoiceNotes()) {
                val sets = (ownCommand(listOf(n.text), ParseContext(n.exerciseId), d.commands)?.first as? Command.Log)?.sets ?: continue
                dao.resolveNote(n.id, entries(n, sets))
                logged += sets.size
            }
            feedback(if (logged == 0) "Got it. Say it again" else "Got it. $logged saved ${if (logged == 1) "set" else "sets"} logged")
        }
    }

    fun enableCommand(c: CustomCommand, on: Boolean) { viewModelScope.launch { dao.put(c.copy(enabled = on)) } }
    fun deleteCommand(id: Long) { viewModelScope.launch { dao.deleteCommand(id) } }

    /** Listens once for the editor and hands over what Android heard, right or wrong. */
    fun listenOnce(onHeard: (String) -> kotlin.Unit, onProblem: (String) -> kotlin.Unit) {
        if (ui.value.phase == VoicePhase.LISTENING) return voice.finish()
        endHandsFree()
        speaker.stop()
        ui.update { it.copy(phase = VoicePhase.LISTENING, heard = "") }
        voice.start(VoiceInput.US_ENGLISH, object : VoiceInput.Listener {
            override fun onPartial(text: String) { ui.update { it.copy(heard = text) } }
            override fun onHeard(alternatives: List<String>) {
                ui.update { it.copy(phase = VoicePhase.IDLE, heard = "") }
                onHeard(alternatives.first())
            }
            override fun onProblem(message: String, retrying: Boolean, silence: Boolean) {
                if (!retrying) ui.update { it.copy(phase = VoicePhase.IDLE, heard = "") }
                onProblem(message)
            }
        })
    }

    /** Logs [c], or asks for what is still missing. */
    private suspend fun complete(c: Command.Draft) {
        if (!atLog && c.at == null) ensureSession()
        val d = data.value
        val e = d.exerciseById[c.exerciseId]
        if (e != null && c.said.isNotEmpty()) {
            learn(c.said, e)
            return complete(c.copy(said = ""))
        }
        if (e != null && c.missing(e) == null) {
            log(c.parsed(e), at = c.at)
            taught?.takeIf { it.fresh }?.let { t -> taught = t.copy(fresh = false); ui.update { it.copy(told = it.told?.copy(text = "${it.told.text} · \"${t.words}\" remembered")) } }
            return
        }
        if (e != null && ui.value.exerciseId != e.id) select(e.id)
        ui.update { it.copy(draft = c, weight = c.weightKg ?: it.weight, reps = c.reps ?: it.reps, seconds = c.seconds ?: it.seconds) }
        val question = d.question(c)
        feedback(question, speak = true)
        // Hands-free listens on by itself, and somebody who writes wants no microphone.
        if (talking && !ui.value.handsFree) hearAnswer()
    }

    /** Words the user has just explained. */
    private data class Taught(val words: String, val exerciseId: String, val fresh: Boolean)
    private var taught: Taught? = null

    /** Next time [words] mean [e]. Kept as an own command, so it can be seen, changed and deleted there. */
    private suspend fun learn(words: String, e: Exercise) {
        val old = dao.allCommands().firstOrNull { it.kind == null && words in it.phraseList }
        dao.put((old ?: CustomCommand(phrases = words, createdAt = System.currentTimeMillis())).copy(sentence = e.name, enabled = true))
        taught = Taught(words, e.id, fresh = true)
    }

    private var talking = false
    private fun hearAnswer() {
        viewModelScope.launch {
            delay(600)
            while (speaker.speaking) delay(200)
            if (ui.value.draft != null && app.visible && ui.value.phase == VoicePhase.IDLE) listen()
        }
    }

    /** A suggestion was tapped. */
    fun fill(c: Command.Draft) {
        stopListening()
        speaker.stop()
        talking = false
        viewModelScope.launch { complete(c) }
    }

    fun dropDraft() {
        stopListening()
        speaker.stop()
        ui.update { it.copy(draft = null, line = "", message = "", problem = false) }
    }

    private fun answered(alternatives: List<String>): Command? = ui.value.draft?.let { d -> alternatives.firstNotNullOfOrNull { parser.value.answer(it, d) } }

    /** The sets a follow-up is about: the ones logged last. */
    private suspend fun latest(): List<SetEntry> {
        val active = dao.openSessions().firstOrNull()?.id
        val sets = dao.allSets()
        val ids = ui.value.batches.lastOrNull()
        return sets.filter { ids != null && it.id in ids }.ifEmpty {
            listOfNotNull(sets.lastOrNull { if (active != null) it.sessionId == active else atLog && it.createdAt > System.currentTimeMillis() - WorkoutLog.GAP })
        }
    }

    /** What [undo] would take back. */
    suspend fun undoable(): List<SetEntry> = latest()

    private suspend fun followed(alternatives: List<String>): Command? {
        val draft = ui.value.draft
        if (draft != null) {
            val from = ParsedSet(draft.exerciseId ?: return null, draft.weightKg ?: 0.0, draft.reps ?: 0, draft.seconds ?: 0, draft.distanceKm ?: 0.0, draft.warmup, draft.marks)
            val to = alternatives.firstNotNullOfOrNull { parser.value.followUp(it, from.copy(reps = from.reps.coerceAtLeast(1), seconds = from.seconds.coerceAtLeast(1))) }?.takeIf { !it.again }?.to ?: return null
            return draft.copy(
                exerciseId = to.exerciseId, weightKg = to.weightKg.takeIf { it > 0 || draft.weightKg != null }, reps = to.reps.takeIf { it > 1 || draft.reps != null },
                seconds = to.seconds.takeIf { it > 1 || draft.seconds != null }, distanceKm = to.distanceKm.takeIf { it > 0 }, marks = to.marks,
            )
        }
        val s = latest().lastOrNull() ?: return null
        val last = ParsedSet(s.exerciseId, s.weightKg, s.reps, s.seconds, s.distanceKm, s.warmup, s.marks)
        return alternatives.firstNotNullOfOrNull { parser.value.followUp(it, last) }
    }

    private suspend fun correct(c: Command.Edit) {
        val (from, to) = c
        if (c.again) return log(listOf(to), at = lastAt)
        val sets = latest()
        fun same(s: SetEntry) = s.exerciseId == from.exerciseId && s.weightKg == from.weightKg && s.reps == from.reps && s.seconds == from.seconds && s.distanceKm == from.distanceKm
        val hit = if (from.exerciseId != to.exerciseId) sets.filter { it.exerciseId == from.exerciseId } else sets.filter(::same).let { if (c.one) it.takeLast(1) else it }
        if (hit.isEmpty()) return feedback("There is no set to correct", problem = true, speak = true)
        hit.forEach { s ->
            dao.update(s.copy(
                exerciseId = to.exerciseId, weightKg = if (to.weightKg != from.weightKg) to.weightKg else s.weightKg, reps = if (to.reps != from.reps) to.reps else s.reps,
                seconds = if (to.seconds != from.seconds) to.seconds else s.seconds, distanceKm = if (to.distanceKm != from.distanceKm) to.distanceKm else s.distanceKm,
                marks = if (to.marks != from.marks) to.marks else s.marks,
            ))
        }
        val e = data.value.exerciseById[to.exerciseId] ?: return
        // The words were explained wrong a moment ago.
        taught?.takeIf { it.exerciseId == from.exerciseId && from.exerciseId != to.exerciseId }?.let { learn(it.words, e); taught = taught?.copy(fresh = false) }
        if (from.exerciseId != to.exerciseId) { data.first { d -> hit.all { h -> d.sets.any { it.id == h.id && it.exerciseId == to.exerciseId } } }; select(e.id) }
        ui.update { it.copy(weight = to.weightKg, reps = to.reps.takeIf { r -> r > 0 } ?: it.reps, seconds = to.seconds.takeIf { s -> s > 0 } ?: it.seconds, distance = to.distanceKm, celebration = null) }
        val now = SetEntry(0, 0, e.id, to.weightKg, to.reps, to.seconds, to.distanceKm, createdAt = 0, marks = to.marks).full(e.kind)
        val sum = (if (hit.size > 1) "${hit.size} sets · " else "") + (if (from.exerciseId != to.exerciseId) "${e.name} · " else "") + now
        feedback("✓ Corrected: $sum", speak = true, spoken = "Corrected. " + if (to.reps > 0) spoken(to, e, hit.size) else Units.aloud(now))
    }

    private fun entries(n: VoiceNote, sets: List<ParsedSet>) = sets.mapIndexed { i, p ->
        SetEntry(0, n.sessionId, p.exerciseId, p.weightKg, p.reps, p.seconds, p.distanceKm, p.warmup, n.createdAt + i, p.marks)
    }

    private suspend fun run(c: Command, text: String) {
        if (c !is Command.Talk && c != Command.Unclear) closePep()
        val d = data.value
        // An own command can point at an exercise that has been removed since.
        val wanted = when (c) { is Command.Select -> c.exerciseId; is Command.AskLast -> c.exerciseId; is Command.AskBest -> c.exerciseId; is Command.AskGoal -> c.exerciseId; is Command.HowTo -> c.exerciseId; is Command.Favourite -> c.exerciseId; is Command.SetGoal -> c.target.exerciseId; else -> null }
        if (wanted != null && wanted !in d.exerciseById) return feedback("That exercise is gone. Change the command", problem = true, speak = true)
        when (c) {
            Command.Missing -> feedback("Pick an exercise first", problem = true, speak = true)
            Command.SkipRest -> if (ui.value.restEndsAt != null) skipRest() else feedback("No rest to skip")
            Command.Buttons -> { endHandsFree(); setButtons(true) }
            is Command.UsePlan -> {
                val plan = d.plans.firstOrNull { it.id == c.planId } ?: return feedback("That plan is gone. Change the command", problem = true, speak = true)
                val session = ensureSession()
                dao.update(session.copy(name = plan.name))
                ui.update { it.copy(plan = plan) }
                plan.exerciseIds.firstOrNull()?.let(::select)
                feedback("${plan.name}: ${d.exerciseById[plan.exerciseIds.firstOrNull()]?.name.orEmpty()}", speak = true)
            }
            is Command.Open -> { endHandsFree(); ui.update { it.copy(open = c.target) } }
            is Command.Log -> log(c.sets, at = c.at)
            is Command.Edit -> correct(c)
            is Command.Select -> if (atLog) complete(Command.Draft(c.exerciseId, null, null)) else {
                ensureSession()
                select(c.exerciseId)
                val e = d.exerciseById.getValue(c.exerciseId)
                val last = d.history(e).firstOrNull { it.sessionId != d.active?.id }?.best
                val pain = ui.value.message
                feedback(if (pain.isEmpty()) e.name else pain, speak = true, problem = pain.isNotEmpty(), spoken = e.name + (if (pain.isEmpty()) "" else ". $pain") + (last?.let { ". Last time: ${Units.aloud(it.describe(e.kind))}" } ?: ""))
            }
            is Command.Draft -> {
                complete(c)
            }
            is Command.HowTo -> {
                endHandsFree()
                ui.update { it.copy(how = c.exerciseId) }
                val how = HowTos.all[c.exerciseId]
                feedback(d.exerciseById.getValue(c.exerciseId).name, speak = true, spoken = how?.steps?.joinToString(" ") ?: "I have no explanation for your own exercises")
            }
            is Command.AskLast -> answerLast(d, d.exerciseById.getValue(c.exerciseId))
            is Command.AskBest -> answerBest(d, d.exerciseById.getValue(c.exerciseId))
            is Command.SetGoal -> c.target.let { t ->
                val e = d.exerciseById.getValue(t.exerciseId)
                val g = Goal(t.exerciseId, t.weightKg, t.reps, t.seconds, t.distanceKm, System.currentTimeMillis())
                val sets = d.setsByExercise[t.exerciseId].orEmpty()
                if (g.reached(sets)) return feedback("You have already done ${g.describe()} in ${e.name}. Aim higher!", speak = true, spoken = "You have already done that. Aim higher!")
                dao.put(g)
                feedback("${e.name} goal: ${g.describe()} · ${g.left(sets)}", speak = true, spoken = Units.aloud("Goal set. ${g.left(sets)}"))
            }
            is Command.AskGoal -> d.exerciseById.getValue(c.exerciseId).let { e ->
                val g = d.goals[c.exerciseId] ?: return feedback("No goal for ${e.name}. Say \"my goal is …\"", speak = true, spoken = "No goal for ${e.name} yet")
                val text = "${e.name} goal: ${g.describe()} · ${g.left(d.setsByExercise[e.id].orEmpty())}"
                feedback(text, speak = true, spoken = Units.aloud(text))
            }
            is Command.Favourite -> {
                setFavourite(c.exerciseId, c.on)
                val name = d.exerciseById.getValue(c.exerciseId).name
                feedback(if (c.on) "★ $name is a favorite" else "$name is no longer a favorite", speak = true, spoken = if (c.on) "$name is a favorite" else "$name is no longer a favorite")
            }
            is Command.DropGoal -> { val had = c.exerciseId in d.goals; dao.deleteGoal(c.exerciseId); feedback(if (had) "Goal removed" else "There was no goal", speak = true) }
            is Command.Fasted -> {
                val s = if (atLog) d.active ?: latest().lastOrNull()?.let { d.sessionById[it.sessionId] } ?: return feedback("Log something first", problem = true, speak = true) else ensureSession(c.on)
                dao.update(s.copy(fasted = c.on))
                feedback(if (c.on) "Fasted session" else "Not fasted", speak = true)
            }
            is Command.Fast -> {
                val now = System.currentTimeMillis()
                val length = d.fast?.let { Fasting.describe(it.length(now)) }
                val problem = when (c.on) { true -> app.fasts.start(now); false -> app.fasts.stop(now); null -> null }
                val text = when {
                    problem != null -> if (length != null) "$problem: $length so far" else problem
                    c.on == true -> "Fasting starts now, goal ${settings.value.fastGoal} h"
                    c.on == false -> "Fast ended after $length"
                    else -> d.fast?.let { f -> "You have fasted for $length, ${Fasting.left(f, settings.value.fastGoal, now) ?: "goal reached"}" } ?: "You are not fasting"
                }
                feedback(text, speak = true, spoken = text.replace(Regex("(\\d+) h\\b"), "$1 hours").replace(Regex("(\\d+) min\\b"), "$1 minutes"))
            }
            is Command.FastGoal ->
                if (c.hours !in Fasting.GOALS) feedback("Pick a goal from ${Fasting.GOALS.first} to ${Fasting.GOALS.last} hours", problem = true, speak = true)
                else {
                    changeSettings { it.copy(fastGoal = c.hours) }
                    feedback("Fasting goal: ${c.hours} hours", speak = true)
                }
            is Command.Rest -> { startRest(c.seconds.coerceIn(5, 3600)); feedback("Resting ${c.seconds} seconds") }
            is Command.RestAlways -> ui.value.exerciseId.let { id ->
                if (id == null) feedback("Pick an exercise first", problem = true, speak = true)
                else { setRest(id, c.seconds); feedback("Rest after ${d.exerciseById[id]?.name}: ${formatSeconds(c.seconds)}", speak = true, spoken = "Got it") }
            }
            is Command.Superset -> startSuperset(c.first, c.second)
            Command.EndSuperset -> { endSuperset(); feedback("Superset ended", speak = true) }
            is Command.Pain -> reportPain(c)
            is Command.PainGone -> painGone(c.text)
            is Command.BodyWeight -> { setBodyWeight(c.kg); "Body weight ${Units.mass(c.kg)}".let { feedback(it, speak = true, spoken = Units.aloud(it)) } }
            Command.Coach -> { ui.update { it.copy(open = Target.COACH) }; askCoach(text, aloud = true) }
            is Command.Talk -> if (c.topic == Topic.SERIOUS) pep(text, PepTalk.CARE, plain = true) else askAi(text, topic = c.topic)
            Command.Same -> if (atLog) logAgain() else logSame()
            Command.Undo -> undo()
            Command.Next -> nextExercise()
            Command.Finish -> if (atLog && d.active == null) feedback("Everything is saved already", speak = true) else finishWorkout(aloud = true)
            Command.Unclear -> askAi(text)
        }
    }

    private fun answerLast(d: GymData, e: Exercise) {
        val last = d.history(e).firstOrNull { it.sessionId != d.active?.id }
        if (last == null) return feedback("No earlier ${e.name} yet", speak = true)
        val sets = last.sets.filter { !it.warmup }.ifEmpty { last.sets }.joinToString(", ") { it.describe(e.kind) }
        feedback("${e.name} last time: $sets", speak = true, spoken = "${e.name}. Last time: ${Units.aloud(sets)}")
    }

    private fun answerBest(d: GymData, e: Exercise) {
        val best = Stats.best(d.setsByExercise[e.id].orEmpty()) ?: return feedback("No ${e.name} logged yet", speak = true)
        val text = "${e.name} best: ${best.describe(e.kind)}"
        feedback(text, speak = true, spoken = Units.aloud(text))
    }

    private fun recentLog(d: GymData): String = d.sessions.take(12).joinToString("\n") { s ->
        val lines = d.setsBySession[s.id].orEmpty().filter { !it.warmup }.groupBy { it.exerciseId }.map { (id, sets) ->
            val kind = d.exerciseById[id]?.kind ?: Kind.WEIGHT
            "$id: " + sets.joinToString(", ") { it.full(kind) }
        }
        "${s.startedAt.toDate()}${if (s.fasted) " fasted" else ""} | ${lines.joinToString("; ")}"
    }

    /** [heard] is what was really said, when [text] is what an own command made of it. */
    /** The last things said and answered, and what was logged last, for the AI. */
    private suspend fun recentTalk(d: GymData): String = (
        ui.value.talk.flatMap { (said, answer) -> listOf("User: $said", "You: $answer") } +
            listOfNotNull(
                latest().takeIf { it.isNotEmpty() }?.joinToString(", ", "Logged last: ") { "${it.exerciseId} ${it.full(d.exerciseById[it.exerciseId]?.kind ?: Kind.WEIGHT)}" },
                d.injuries.takeIf { it.isNotEmpty() }?.joinToString(", ", "Sore now: ") { "${it.side} ${it.bodyPart?.label.orEmpty()}".trim() },
                ui.value.draft?.let { "You are waiting for an answer to: ${d.question(it)} So far: ${d.known(it)}" },
            )
        ).joinToString("\n")

    private fun pep(said: String, reply: String, plain: Boolean = false) {
        feedback(reply)
        val care = careful(said) || careful(reply)
        ui.update { it.copy(pep = Pep(said, reply, if (plain || care || !settings.value.persona.chatty) "nexoworko" else settings.value.persona.label)) }
        say(reply, plain = plain || care, patienceMs = 8_000, care = care)
    }
    /** With somebody who does not sugar-coat it, words about health and the body are for the plain voice. */
    private fun careful(text: String) = settings.value.persona.honest && Honest.careful(text)

    /** Stops talking and listening. */
    fun hush() { stopListening(); speaker.stop() }
    fun closePep() = ui.update { it.copy(pep = null) }

    /** With a [topic], the words are free talk, and there is an answer also without the AI. */
    private suspend fun askAi(text: String, heard: String = text, topic: Topic? = null) {
        val d = data.value
        val r = app.ai.interpret(text, d.exercises, ui.value.exerciseId, recentLog(d), recentTalk(d), chat = topic != null, persona = settings.value.persona.takeUnless { it.honest && Honest.careful(text) })
        val answer = (r as? AiResult.Ok)?.answer
        val chat = answer?.reply?.takeIf { answer.sets.isEmpty() && (answer.talk || topic != null) }
        if (chat != null) return pep(heard, chat)
        // Whatever else the AI makes of free talk, nothing is logged from it unless a number was said.
        if (topic != null && (answer == null || !answer.coach && text.none(Char::isDigit))) return pep(heard, if (careful(heard)) PepTalk.line(Persona.MAN, topic, ui.value.message) else PepTalk.line(settings.value.persona, topic, ui.value.message))
        closePep()
        when (r) {
            is AiResult.Ok -> {
                if (r.answer.coach) { ui.update { it.copy(open = Target.COACH) }; askCoach(heard, aloud = true) }
                else if (r.answer.ask != null) complete(r.answer.ask.let { a -> parser.value.unnamed(text).let { a.copy(said = if (a.exerciseId == null) it?.said.orEmpty() else "", at = SaidTime.split(text)?.at) } })
                else if (r.answer.sets.isNotEmpty()) {
                    if (r.answer.replace) {
                        val wrong = latest().map { it.id }
                        takeOut(wrong)
                    }
                    log(r.answer.sets, at = SaidTime.split(text)?.at)
                } else feedback(r.answer.reply.orEmpty(), speak = true)
                viewModelScope.launch { retryNotes() }
            }
            AiResult.NotUnderstood -> if (!askName(text)) feedback("Didn't get that. Try \"bench press ${Units.example}\"", problem = true, speak = true, spoken = if (settings.value.persona.chatty) "Didn't get that" else "Didn't get that. Say it again", teach = heard, line = line(Moment.LOST))
            is AiResult.Unavailable -> if (askName(text)) Unit else if (heard.any { it.isDigit() }) {
                // It sounded like a set, so keep the words.
                val session = if (atLog) sessionAt(System.currentTimeMillis()) else ensureSession()
                dao.insert(VoiceNote(0, session.id, ui.value.exerciseId, heard, System.currentTimeMillis()))
                feedback("Saved your words for later (${r.reason})", problem = true, speak = true, spoken = "I saved that for later", teach = heard)
            } else {
                feedback("Didn't get that. ${r.reason}", problem = true, speak = true, spoken = "Didn't get that", teach = heard)
            }
        }
    }

    /** The numbers were clear, but not the exercise: asks for it, and remembers the answer. */
    private suspend fun askName(text: String): Boolean {
        complete(parser.value.unnamed(text) ?: return false)
        return true
    }

    /** Sends stored words through the AI again and puts the sets into the session where they were spoken. */
    suspend fun retryNotes() {
        if (!app.ai.configured || !noteRetry.tryLock()) return
        try {
            for (n in dao.allVoiceNotes()) {
                when (val r = app.ai.interpret(ownCommand(listOf(n.text), ParseContext(n.exerciseId))?.second ?: n.text, data.value.exercises, n.exerciseId, "")) {
                    is AiResult.Ok -> if (r.answer.sets.isNotEmpty()) {
                        dao.resolveNote(n.id, entries(n, r.answer.sets))
                    }
                    AiResult.NotUnderstood -> Unit
                    is AiResult.Unavailable -> return
                }
            }
        } finally {
            noteRetry.unlock()
        }
    }

    fun deleteNote(id: Long) = viewModelScope.launch { dao.deleteNote(id) }

    private fun feedback(text: String, speak: Boolean = false, problem: Boolean = false, spoken: String = text, teach: String? = null, line: String = "", /** Only written, because it was said a moment ago. */ shown: String = line) {
        ui.update { it.copy(message = text, line = shown, problem = problem, teach = teach?.let(Shortcuts::teachable)?.ifEmpty { null }) }
        if (speak) say(if (spoken.isEmpty() || spoken.last() in ".!?") spoken else "$spoken.", line, plain = problem, care = problem && line.isEmpty())
    }

    /** [plain] keeps the character out of it, as for pain. */
    private fun say(vararg parts: String, plain: Boolean = false, patienceMs: Long = 4_000, /** Too serious for a voice that jokes. */ care: Boolean = false, by: Persona? = null) {
        val s = settings.value
        if (!s.speak || ui.value.phase == VoicePhase.LISTENING) return
        val who = by ?: if (s.persona.honest && (care || parts.any { careful(it) && it != lastLine })) Persona.MAN else s.persona
        speaker.say(parts.filter(String::isNotBlank), who, turnOf(who), s.aiVoice, plain, patienceMs)
    }

    private fun turnOf(p: Persona) = settings.value.let { if (p == it.persona && !p.recorded) it.voiceTurn else 0 }

    private var lastLine = ""
    /** What the chosen voice has to say about [m]. Empty for the plain ones. */
    private fun line(m: Moment, facts: Facts = Facts()) = settings.value.let { s ->
        s.persona.line(m, lastLine, facts = facts) { !s.speak || speaker.natural(it, s.persona, s.voiceTurn, s.aiVoice) }
    }.also { lastLine = it }

    /** Changes the voice and lets it be heard, unless the sound is off. */
    fun setPersona(p: Persona, turn: Int = 0, /** The user has just said yes to the one for adults. */ agreed: Boolean = false) {
        if (p == Persona.RUDE && !agreed && settings.value.persona != Persona.RUDE) return
        if (agreed) app.prefs.agree()
        changeSettings { it.copy(persona = p, voiceTurn = turn) }
        lastLine = p.sample()
        say(lastLine, patienceMs = 12_000)
    }
    /** Somebody restored the app on another phone with the voice for adults: it asks again there. */
    val asksAgain = app.prefs.asksAgain
    fun askedAgain(yes: Boolean) { app.prefs.asksAgain.value = false; if (yes) setPersona(Persona.RUDE, agreed = true) }
    fun hearCoach() = say(fromCoach(CoachLines.HELLO), by = Persona.COACH)

    private var lastRemark = ""
    private fun fromCoach(l: CoachLines) = l.pick(lastRemark).also { lastRemark = it }
    /** What stands in the way of the AI voices, if anything. */
    val voiceProblem: StateFlow<String?> = app.speech.problem

    fun setAiVoice(on: Boolean) {
        app.speech.reset()
        changeSettings { it.copy(aiVoice = on, voiceTurn = 0) }
        say(settings.value.persona.sample().also { lastLine = it }, patienceMs = 12_000)
    }
    /** How many voices suit [p], on the phone or from Google. Those that come with the app are what they are. */
    fun voiceChoices(p: Persona, ai: Boolean): Int = if (p.recorded) 1 else if (ai) AiSpeech.voices(p).size else speaker.choices(p)

    /** The voice alone. Turning it on also brings the sounds back. */
    fun setSpeak(on: Boolean) { if (!on) speaker.stop(); changeSettings { it.copy(speak = on, sounds = it.sounds || on) } }
    /** The voice and every sound. */
    fun setSound(on: Boolean) { if (!on) speaker.stop(); changeSettings { it.copy(speak = on, sounds = on) } }

    // ---- Coach and week plan ---------------------------------------------------------------------------------------

    val coach = MutableStateFlow(CoachUi())
    private var coaching: Job? = null

    private fun coachSays(text: String, exercises: List<String> = emptyList(), problem: Boolean = false) =
        coach.update { it.copy(turns = (it.turns + CoachTurn(false, text, exercises, problem)).takeLast(40)) }

    private fun fromManual(text: String, aloud: Boolean) {
        coach.update { it.copy(turns = (it.turns + CoachTurn(false, text, app = true)).takeLast(40)) }
        if (aloud) say(text, if (Random.nextBoolean()) fromCoach(CoachLines.MANUAL) else "", patienceMs = 15_000, by = Persona.COACH)
    }

    /** Sends [said] to the coach, unless it answers the choice on screen. */
    fun askCoach(said: String, aloud: Boolean = false) {
        val text = said.trim().take(1500)
        if (text.isEmpty() || coach.value.busy) return
        coach.update { it.copy(turns = (it.turns + CoachTurn(true, text)).takeLast(40), retry = null) }
        val d = data.value
        Week.choice(coach.value.draft)?.let { (day, item) ->
            if (Coach.leaves(text)) return settleChoices()
            val a = d.exerciseById[item.id]
            val b = d.exerciseById[item.or]
            if (a != null && b != null) Coach.choose(text, a, b, parser.value.findExercise(text))?.let { return choose(day.day, item, it) }
        }
        // The questions the page suggests about the app need no AI, and get the same good answer every time.
        if (listOf(false, true).any { text in Examples.starters(it).app }) Manual.answer(text)?.let { return fromManual(it, aloud) }
        coach.update { it.copy(busy = true) }
        coaching = viewModelScope.launch {
            try {
                ask(text, aloud)
            } finally {
                coach.update { it.copy(busy = false) }
            }
        }
    }

    /** What is said or written on the coach's page. A complete set that is done is logged on the spot, everything else goes to the coach. */
    fun tellCoach(said: String, aloud: Boolean = false) {
        val text = said.trim().take(1500)
        if (text.isEmpty() || coach.value.busy) return
        viewModelScope.launch {
            val done = if (Week.choice(coach.value.draft) == null) done(text) else null
            if (done == null) {
                if (hasAi) return@launch askCoach(text, aloud)
                coach.update { it.copy(turns = (it.turns + CoachTurn(true, text)).takeLast(40), retry = null) }
                Manual.answer(text)?.let { return@launch fromManual(it, aloud) }
                return@launch coachSays("I need an AI key to answer that. A set you have done I can log without one, like \"bench press ${Units.example}\".", problem = true)
            }
            val before = ui.value.batches.lastOrNull()
            // As on the start screen: logging does not start a workout.
            val was = atLog
            atLog = true
            try { log(done.sets, at = done.at) } finally { atLog = was }
            val ids = ui.value.batches.lastOrNull()?.takeIf { it != before } ?: return@launch
            val sets = data.first { d -> ids.all { i -> d.sets.any { it.id == i } } }.sets.filter { it.id in ids }
            coach.update { it.copy(turns = (it.turns + CoachTurn(true, text) + CoachTurn(false, "✓ Logged: ${WorkoutLog.told(sets) { e -> data.value.exerciseById[e] }}", logged = ids)).takeLast(40), retry = null) }
        }
    }

    /** The complete sets in [text], if it tells about something done. */
    private suspend fun done(text: String): Command.Log? {
        if (!Coach.reports(text)) return null
        val own = ownCommand(listOf(text), ParseContext())
        return withContext(Dispatchers.Default) { own?.first ?: parser.value.parse(text, ParseContext()) } as? Command.Log
    }

    /** Takes back what was logged from the talk. */
    fun undoFromCoach(ids: List<Long>) { viewModelScope.launch { takeOut(ids); ui.update { it.copy(told = null, celebration = null) }; backupSoon() } }

    /** Asks again with [text] in the place of the last question, which was heard or written wrong. */
    fun correctCoach(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            coaching?.cancelAndJoin()
            val at = coach.value.turns.indexOfLast { it.mine }.coerceAtLeast(0)
            // A set that was heard wrong is logged again the right way.
            coach.value.turns.drop(at).flatMap { it.logged }.let { if (it.isNotEmpty()) takeOut(it) }
            coach.update { c -> c.copy(turns = c.turns.take(at)) }
            tellCoach(text)
        }
    }

    private suspend fun ask(text: String, aloud: Boolean) {
        val first = data.value.week.isEmpty() && coach.value.let { c -> c.draft.isEmpty() && c.turns.none { !it.mine && !it.problem && !it.app && it.logged.isEmpty() } }
        // Said with other things, it should still count when exercises are picked.
        val sore = parser.value.pain(text)?.let { Injuries.detect(it.text) }.orEmpty().filter { (p, s) -> data.value.injuries.none { it.part == p.name && it.side == s } }
        sore.forEach { (part, side) -> saveInjury(part, side, "") }
        if (sore.isNotEmpty()) coachSays("Noted under Injuries: ${sore.joinToString(", ") { (p, s) -> "$s ${p.label.lowercase()}".trim() }}. Exercises that load it are left out.")
        val d = data.value
        val before = coach.value
        val facts = CoachFacts(
            injuries = d.injuries.joinToString(", ") { i -> i.title + d.injuryNotes[i.id]?.lastOrNull()?.let { " (pain ${it.level} of 10)" }.orEmpty() },
            avoid = d.exercises.filter { d.risk(it) == Risk.AVOID }.map { it.id },
            week = before.draft.ifEmpty { d.week }.joinToString("\n") { w -> "${w.day} | ${w.title} | ${w.goal} | " + w.list.joinToString(", ") { "${it.id} ${it.describe()}" } },
            talk = before.turns.dropLast(1).filter { !it.problem }.takeLast(14).joinToString("\n") { (if (it.mine) "User: " else "You: ") + it.text },
            recent = recentLog(d),
            kit = d.kit.describe().takeIf { d.kit.on },
            lacking = d.exercises.filterNot(d.kit::has).map { it.id }.toSet(),
            first = first,
        )
        // Something to hear while the answer is on its way, but no jokes about pain.
        val light = sore.isEmpty() && parser.value.pain(text) == null && !Honest.careful(text)
        if (aloud && light && (hasGeminiKey() || hasBackupKey())) say(fromCoach(CoachLines.THINK), by = Persona.COACH)
        val (answer, reason) = app.ai.coach(text, d.exercises, facts, d::unfit, d::replacements)
        val reply = answer?.let { Coach.held(it, first) }
        withTimeoutOrNull(4_000) { while (speaker.speaking) delay(100) }
        if (reply == null) {
            Manual.answer(text)?.let { return fromManual(it, aloud) }
            coachSays("I could not answer. $reason.", problem = true)
            coach.update { it.copy(retry = text) }
            if (aloud) say(if (light) fromCoach(CoachLines.SORRY) else CoachLines.PLAIN, by = Persona.COACH)
            return
        }
        coachSays(reply.text, reply.exercises)
        if (reply.week != null) coach.update { it.copy(draft = reply.week, asked = Week.choices(reply.week)) }
        if (aloud) say(reply.text.split(Regex("(?<=[.!?])\\s+")).take(3).joinToString(" "), if (light && reply.exercises.isEmpty() && Random.nextInt(3) == 0) fromCoach(CoachLines.AFTER) else "", patienceMs = 15_000, by = Persona.COACH)
    }

    fun retryCoach() {
        val text = coach.value.retry ?: return
        coach.update { it.copy(turns = it.turns.dropLastWhile { t -> t.text != text || !t.mine }.dropLast(1)) }
        askCoach(text)
    }

    fun choose(day: Int, item: PlanItem, picked: String) {
        val e = data.value.exerciseById[picked] ?: return
        coach.update { it.copy(draft = Week.pick(it.draft, day, item, e)) }
    }
    fun settleChoices() = coach.update { it.copy(draft = Week.settle(it.draft)) }
    fun dropWeekDraft() = coach.update { it.copy(draft = emptyList(), asked = 0) }
    fun clearCoach() { coaching?.cancel(); coach.value = CoachUi() }

    /** Makes the proposal the week plan. Reminders and the calendar follow its training days. */
    fun useDraft() {
        val week = Week.settle(coach.value.draft)
        if (week.isEmpty()) return
        viewModelScope.launch {
            storeWeek(week)
            dropWeekDraft()
            coachSays("Your week is saved. You find it on the Train page.")
        }
    }

    fun saveDay(day: WeekDay) {
        viewModelScope.launch {
            dao.put(day)
            val now = dao.allWeek()
            changeSettings { it.copy(trainingDays = now.filter { d -> d.list.isNotEmpty() }.map { d -> d.day }.toSet()) }
        }
    }
    fun tickDay(day: WeekDay, on: Boolean) { viewModelScope.launch { dao.put(day.copy(doneOn = if (on) LocalDate.now().toEpochDay() else 0)) } }
    fun deleteWeek() { viewModelScope.launch { dao.clearWeek() } }

    // ---- App updates -----------------------------------------------------------------------------------------------

    fun checkForUpdate() { viewModelScope.launch { updater.check() } }
    fun autoCheckForUpdate() {
        val starting = !updateChecked
        updateChecked = true
        viewModelScope.launch { updater.autoCheck(starting) }
    }
    private var updateChecked = false

    fun downloadUpdate(release: Release) {
        viewModelScope.launch {
            updater.download(release)
            (updater.state.value as? UpdateState.Ready)?.let(::installUpdate)
        }
    }

    /** The first time, Android wants the user to allow installs from this app. The button stays for when they come back. */
    fun installUpdate(ready: UpdateState.Ready) {
        if (updater.canInstall()) updater.install(ready) else updater.openInstallPermission()
    }

    // ---- Settings and backup -------------------------------------------------------------------------------------

    fun changeSettings(change: (Settings) -> Settings) {
        val old = settings.value
        app.prefs.update(change)
        Alarms.scheduleDaily(app)
        Alarms.hideUnwanted(app)
        // The mute button, the units and the fasting goal are on the widgets too.
        if (old != settings.value) app.refreshWidgets()
        if (old.fastGoal != settings.value.fastGoal) viewModelScope.launch { Alarms.scheduleFast(app, changed = true) }
    }

    /** Gyms with pounds have a 45 lb bar, which is not quite 20 kg. */
    fun setWeightUnit(unit: WeightUnit) = changeSettings {
        val bar = when {
            unit == it.weightUnit -> it.barWeight
            unit == WeightUnit.LB && it.barWeight == 20.0 -> 45 * WeightUnit.LB.kg
            unit == WeightUnit.KG && Math.abs(it.barWeight - 45 * WeightUnit.LB.kg) < 0.05 -> 20.0
            else -> it.barWeight
        }
        it.copy(weightUnit = unit, barWeight = bar)
    }

    fun hasGeminiKey() = app.secrets.gemini != null
    fun hasBackupKey() = app.secrets.backupKey(settings.value.backupProvider) != null
    /** Saves the key and tests it, with patience for a key Google has only just made. */
    fun setGeminiKey(v: String, onResult: (List<String>) -> kotlin.Unit) = viewModelScope.launch {
        app.secrets.gemini = v
        app.ai.forgetModels()
        app.speech.reset()
        onResult(listOf("Key saved. Testing…", "A brand new key can take a minute to start working"))
        app.ai.waitForNewGeminiKey()
        onResult(app.ai.test())
        retryNotes()
    }
    fun setBackupKey(v: String) { app.secrets.setBackupKey(settings.value.backupProvider, v); app.ai.forgetModels() }
    fun testAi(onResult: (List<String>) -> kotlin.Unit) = viewModelScope.launch {
        onResult(app.ai.test())
        retryNotes()
    }

    private suspend fun snapshot() = Backup(
        createdAt = System.currentTimeMillis(), sessions = dao.allSessions(), sets = dao.allSets(),
        exercises = dao.allCustomExercises(), plans = dao.allCustomPlans(), notes = dao.allVoiceNotes(),
        bodyWeights = dao.allBodyWeights(), pain = dao.allPainNotes(), rests = dao.allRests(), widgets = Setups(app).all(), injuries = dao.allInjuries(),
        commands = dao.allCommands(), goals = dao.allGoals(), week = dao.allWeek(),
        measurements = dao.allMeasurements(), bodyGoal = dao.allBodyGoals(), kit = dao.allKit(), todos = dao.allTodos(), fasts = dao.allFasts(), injuryNotes = dao.allInjuryNotes(), favourites = dao.allFavourites(), strava = dao.allStravaPosts().map { it.copy(uploadId = null, activityId = null) },
    )

    private suspend fun writeTo(uri: Uri) = withContext(Dispatchers.IO) {
        val text = json.encodeToString(snapshot())
        app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }

    fun export(uri: Uri, onDone: (String) -> kotlin.Unit) = viewModelScope.launch {
        onDone(runCatching { writeTo(uri) }.fold({ "Backup saved" }, { "Backup failed: ${it.message}" }))
    }

    /** Picks the file that is refreshed after every workout. */
    fun enableAutoBackup(uri: Uri, onDone: (String) -> kotlin.Unit) = viewModelScope.launch {
        val result = runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            writeTo(uri)
        }
        if (result.isSuccess) changeSettings { it.copy(backupUri = uri.toString()) }
        onDone(result.fold({ "Auto backup is on" }, { "Auto backup failed: ${it.message}" }))
    }

    private suspend fun autoBackup() {
        val uri = settings.value.backupUri ?: return
        runCatching { writeTo(Uri.parse(uri)) }.onFailure { feedback("Auto backup failed. Check it in Settings", problem = true) }
    }

    fun import(uri: Uri, onDone: (String) -> kotlin.Unit) = viewModelScope.launch {
        val result = runCatching {
            val text = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
            val backup = json.decodeFromString<Backup>(text)
            require(backup.app == "nexoworko" && backup.version == 1) { "this is not a nexoworko backup" }
            val sessionIds = backup.sessions.map { it.id }.toSet()
            require(backup.sets.all { it.sessionId in sessionIds }) { "the file is damaged" }
            stopRest()
            writes.withLock { dao.restore(backup) }
            app.prefs.removed = null
            Alarms.scheduleFast(app, changed = true)
            // Widgets on the home screen may use setups the backup does not know, so those stay.
            Setups(app).let { s -> backup.widgets.forEach(s::save) }
            ui.value = WorkoutUi()
            backup.sessions.size
        }
        onDone(result.fold({ "Restored $it workouts" }, { "Nothing changed: ${it.message}" }))
    }

    override fun onCleared() {
        voice.cancel()
        speaker.shutdown()
    }

    private companion object {
        val CANCEL = Regex("(cancel|never ?mind|forget it|skip( it)?|undo)[.!]?", RegexOption.IGNORE_CASE)
        const val TALK = 8
        /** Days without training that are worth a word, and days without legs. */
        const val AWAY = 6
        const val NO_LEGS = 10
        const val HANDS_FREE_MS = 3 * 60 * 1000L
        const val FORGOTTEN_MS = WorkoutLog.GAP
        val HYPE = listOf(
            "You're the man!", "Absolute unit!", "Somebody stop this guy!", "The bar fears you!", "Built different!",
            "Legend status!", "That weight never stood a chance!", "Beast mode confirmed!", "Call the fire department, you're on fire!",
        )
    }
}
