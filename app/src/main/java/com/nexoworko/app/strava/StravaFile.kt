package com.nexoworko.app.strava

import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.full
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.Instant
import java.time.ZoneId

/** A workout the way Strava wants it. Only the time, the name and the sets: never body weight, injuries, fasting or notes. */
class StravaFile(val name: String, val description: String, val sport: String, val externalId: String, val json: String) {
    companion object {
        /** Warm-ups count nowhere else in the app, and Strava cannot tell them apart. */
        fun working(sets: List<SetEntry>) = sets.filter { !it.warmup }

        /** Null when there is nothing to send. */
        fun of(s: Session, all: List<SetEntry>, exercise: (String) -> Exercise?, zone: ZoneId = ZoneId.systemDefault()): StravaFile? {
            val sets = working(all)
            if (sets.isEmpty()) return null
            val last = maxOf(s.endedAt ?: 0, all.maxOf { it.createdAt })
            // A run that is logged when it is over has no time of its own, so the start is moved back.
            val seconds = maxOf((last - s.startedAt) / 1000, sets.sumOf { it.seconds.toLong() }, 60)
            val start = Instant.ofEpochMilli(last - seconds * 1000)
            val json = buildJsonObject {
                put("version", "1.0")
                put("start_time", Instant.ofEpochSecond(start.epochSecond).toString())
                put("utc_offset", zone.rules.getOffset(start).totalSeconds)
                put("elapsed_time", seconds)
                putJsonObject("creator") { put("name", "nexoworko") }
                putJsonArray("sets") {
                    sets.forEach { x ->
                        val e = exercise(x.exerciseId)
                        addJsonObject {
                            put("exercise_type", StravaExercises.type(e))
                            if (x.reps > 0) put("repetitions", x.reps)
                            // The weight of one dumbbell, as it is logged and as it is written on it.
                            if (x.weightKg > 0) put("weight", Math.round(x.weightKg * 100) / 100.0)
                            if (x.seconds > 0) put("duration", x.seconds)
                            if (x.distanceKm > 0) put("distance", Math.round(x.distanceKm * 1000).toDouble())
                        }
                    }
                }
            }
            val sport = if (sets.all { exercise(it.exerciseId)?.kind == Kind.CARDIO }) "Workout" else "WeightTraining"
            return StravaFile(s.name, description(sets, exercise), sport, "nexoworko-${s.id}-${s.startedAt}", json.toString())
        }

        /** What gets lost on the way: exercises Strava has no name for, and sets done in a special way. */
        private fun description(sets: List<SetEntry>, exercise: (String) -> Exercise?): String =
            sets.groupBy { it.exerciseId }.mapNotNull { (id, list) ->
                val e = exercise(id)
                if (StravaExercises.exact(e) && list.all { SetType.of(it.marks).isEmpty() }) null
                else "${e?.name ?: "Exercise"}: ${list.joinToString(", ") { it.full(e?.kind ?: Kind.WEIGHT) }}"
            }.plus("Logged with nexoworko").joinToString("\n")

        /** The same for as long as nothing that is sent has changed. */
        fun print(s: Session, all: List<SetEntry>): String =
            (listOf(s.name, s.startedAt, s.endedAt) + working(all).flatMap { listOf(it.exerciseId, it.weightKg, it.reps, it.seconds, it.distanceKm, it.marks) }).joinToString("|").hashCode().toString(16)
    }
}

/** Strava's names for the exercises, from developers.strava.com/docs/uploads. */
object StravaExercises {
    /** The id in the catalog and Strava's name. A ~ means it is only the closest one. */
    private const val NAMES = """
        bench-press BARBELL_BENCH_PRESS|incline-bench-press INCLINE_BARBELL_BENCH_PRESS|decline-bench-press ~BARBELL_BENCH_PRESS
        dumbbell-bench-press DUMBBELL_BENCH_PRESS|incline-dumbbell-press INCLINE_DUMBBELL_BENCH_PRESS|decline-dumbbell-press DECLINE_DUMBBELL_BENCH_PRESS
        dumbbell-fly DUMBBELL_FLYE|incline-dumbbell-fly INCLINE_DUMBBELL_FLYE|chest-press-machine MACHINE_CHEST_PRESS|incline-chest-press-machine MACHINE_INCLINE_CHEST_PRESS
        pec-deck PEC_DECK_BUTTERFLY|cable-crossover CABLE_CROSSOVER|low-cable-fly LOW_CABLE_FLY_CROSSOVERS|smith-machine-bench-press ~BENCH_PRESS_GENERIC
        push-up PUSH_UP_GENERIC|incline-push-up INCLINE_PUSH_UP|knee-push-up ~MODIFIED_PUSH_UP|wall-push-up WALL_PUSH_UP|chest-dip CHEST_DIP
        dumbbell-pullover DUMBBELL_PULLOVER|close-neutral-press DUMBBELL_SQUEEZE_PRESS
        deadlift BARBELL_DEADLIFT|rack-pull RACK_PULL|barbell-row BENT_OVER_BARBELL_ROW|t-bar-row T_BAR_ROW|dumbbell-row DUMBBELL_ROW|chest-supported-row CHEST_SUPPORTED_ROW
        seated-cable-row SEATED_CABLE_ROW|machine-row MACHINE_SEATED_ROW|lat-pulldown LAT_PULLDOWN|close-grip-lat-pulldown CABLE_LAT_PULLDOWN_CLOSE_GRIP
        straight-arm-pulldown STRAIGHT_ARM_PULLDOWN|pull-up PULL_UP_GENERIC|chin-up ~PULL_UP_GENERIC|assisted-pull-up MACHINE_ASSISTED_PULL_UP|inverted-row INVERTED_ROW
        back-extension BACK_EXTENSION|superman SUPERMAN|bird-dog BIRD_DOG|cat-cow CAT_COW|good-morning BARBELL_GOOD_MORNING|barbell-shrug BARBELL_SHRUG
        dumbbell-shrug DUMBBELL_SHRUG|trap-bar-deadlift TRAP_BAR_DEADLIFT
        overhead-press OVERHEAD_BARBELL_PRESS|push-press BARBELL_PUSH_PRESS|dumbbell-shoulder-press OVERHEAD_DUMBBELL_PRESS|arnold-press ARNOLD_PRESS
        shoulder-press-machine MACHINE_SEATED_SHOULDER_PRESS|smith-machine-shoulder-press SMITH_MACHINE_OVERHEAD_PRESS|lateral-raise LATERAL_RAISE_GENERIC
        cable-lateral-raise CABLE_LATERAL_RAISE|lateral-raise-machine ~LATERAL_RAISE_GENERIC|front-raise FRONT_RAISE|rear-delt-fly DUMBBELL_REAR_DELT_FLY
        reverse-pec-deck MACHINE_REAR_DELT_REVERSE_FLY|face-pull FACE_PULL|upright-row BARBELL_UPRIGHT_ROW|handstand-push-up HANDSTAND_PUSH_UP|pike-push-up PIKE_PUSH_UP
        landmine-press ~SHOULDER_PRESS_GENERIC|cable-external-rotation ~FORTY_FIVE_DEGREE_CABLE_EXTERNAL_ROTATION
        barbell-curl BARBELL_BICEPS_CURL|ez-bar-curl STANDING_EZ_BAR_BICEPS_CURL|dumbbell-curl STANDING_DUMBBELL_BICEPS_CURL|hammer-curl DUMBBELL_HAMMER_CURL
        incline-dumbbell-curl INCLINE_DUMBBELL_BICEPS_CURL|concentration-curl CONCENTRATION_CURL|preacher-curl EZ_BAR_PREACHER_CURL|preacher-curl-machine PREACHER_CURL_MACHINE
        cable-curl CABLE_BICEPS_CURL|rope-hammer-curl CABLE_HAMMER_CURL|bayesian-curl BAYESIAN_CURL|spider-curl SPIDER_CURL|zottman-curl DUMBBELL_ZOTTMAN_CURL
        triceps-pushdown CABLE_TRICEPS_PUSHDOWN|rope-pushdown TRICEPS_PRESSDOWN|overhead-triceps-extension OVERHEAD_DUMBBELL_TRICEPS_EXTENSION
        cable-overhead-triceps-extension CABLE_OVERHEAD_TRICEPS_EXTENSION|skull-crusher SKULL_CRUSHER|close-grip-bench-press CLOSE_GRIP_BARBELL_BENCH_PRESS
        triceps-dip TRICEP_DIP|bench-dip BENCH_DIP|dip-machine SEATED_DIP_MACHINE|triceps-extension-machine MACHINE_TRICEP_EXTENSION|triceps-kickback DUMBBELL_KICKBACK
        diamond-push-up DIAMOND_PUSH_UP
        wrist-curl BARBELL_WRIST_CURL|reverse-wrist-curl BARBELL_REVERSE_WRIST_CURL|reverse-curl BARBELL_REVERSE_CURL|farmer-s-walk FARMERS_WALK|dead-hang DEAD_HANG
        plate-pinch ~CARRY_GENERIC
        squat BARBELL_BACK_SQUAT|front-squat BARBELL_FRONT_SQUAT|leg-press MACHINE_LEG_PRESS|hack-squat MACHINE_HACK_SQUAT|pendulum-squat PENDULUM_SQUAT|belt-squat BELT_SQUAT
        smith-machine-squat SMITH_MACHINE_SQUAT|leg-extension MACHINE_LEG_EXTENSION|goblet-squat DUMBBELL_GOBLET_SQUATS|bulgarian-split-squat DUMBBELL_BULGARIAN_SPLIT_SQUATS
        dumbbell-lunge DUMBBELL_WALKING_LUNGES|barbell-lunge BARBELL_LUNGE|step-up STEP_UP|sissy-squat SISSY_SQUAT|bodyweight-squat AIR_SQUAT|chair-squat ~AIR_SQUAT
        jump-squat BODY_WEIGHT_JUMP_SQUAT|bodyweight-lunge LUNGE_GENERIC|bodyweight-reverse-lunge REVERSE_LUNGE|side-lunge SIDE_LUNGE|pistol-squat PISTOL_SQUAT
        wall-sit WALL_SIT|box-jump BOX_JUMP
        romanian-deadlift BARBELL_ROMANIAN_DEADLIFT|stiff-leg-deadlift BARBELL_STRAIGHT_LEG_DEADLIFT|dumbbell-romanian-deadlift DUMBBELL_ROMANIAN_DEADLIFTS
        lying-leg-curl LEG_CURL_GENERIC|seated-leg-curl MACHINE_LEG_CURL_SEATED|standing-leg-curl STANDING_LEG_CURL|nordic-curl NORDIC_CURL|sliding-leg-curl SLIDING_LEG_CURL
        glute-ham-raise GLUTE_HAM_RAISE
        hip-thrust BARBELL_HIP_THRUST|hip-thrust-machine MACHINE_HIP_THRUST|glute-bridge GLUTE_BRIDGE|single-leg-glute-bridge SINGLE_LEG_GLUTE_BRIDGE|donkey-kick DONKEY_KICKS
        sumo-deadlift SUMO_DEADLIFT|cable-kickback CABLE_KICKBACK|cable-pull-through ~CABLE_RDL|hip-abduction-machine MACHINE_HIP_ABDUCTION|hip-adduction-machine MACHINE_HIP_ADDUCTION
        standing-calf-raise STANDING_CALF_RAISE|seated-calf-raise SEATED_CALF_RAISE|leg-press-calf-raise MACHINE_CALF_PRESS|dumbbell-calf-raise ~CALF_RAISE_GENERIC
        bodyweight-calf-raise CALF_RAISE_GENERIC|tibialis-raise TIBIALIS_RAISE
        plank PLANK_GENERIC|side-plank SIDE_PLANK|hollow-hold ~HOLLOW_ROCK|l-sit ~CORE_GENERIC|crunch CRUNCH|cable-crunch CABLE_CRUNCH|ab-crunch-machine AB_CRUNCH_MACHINE
        sit-up SIT_UP_GENERIC|hanging-leg-raise HANGING_LEG_RAISE|lying-leg-raise LYING_STRAIGHT_LEG_RAISE|reverse-crunch REVERSE_CRUNCH|flutter-kicks FLUTTER_KICKS
        shoulder-tap PLANK_SHOULDER_TAP|russian-twist RUSSIAN_TWIST|bicycle-crunch BICYCLE_CRUNCH|mountain-climber MOUNTAIN_CLIMBER|ab-wheel-rollout AB_WHEEL_ROLLOUT
        pallof-press PALLOF_PRESS|wood-chop CABLE_WOODCHOP|v-up V_UP|dead-bug DEADBUG|side-bend DUMBBELL_SIDE_BEND
        power-clean BARBELL_POWER_CLEAN|clean-and-jerk CLEAN_AND_JERK|snatch BARBELL_SNATCH|thruster ~THRUSTERS|kettlebell-swing KETTLEBELL_SWING
        kettlebell-clean-and-press ~SINGLE_ARM_CLEAN_AND_PRESS|kettlebell-snatch SINGLE_ARM_KETTLEBELL_SNATCH|turkish-get-up TURKISH_GET_UP|burpee BURPEE|high-knees HIGH_KNEES
        jumping-jack JUMPING_JACKS|muscle-up MUSCLE_UP|medicine-ball-slam MEDICINE_BALL_SLAM|sled-push SLED_PUSH|battle-ropes BATTLE_ROPES
        treadmill RUNNING|walking ~CARDIO_GENERIC|stationary-bike ~CARDIO_GENERIC|rowing-machine ROWING_MACHINE|elliptical ~CARDIO_GENERIC|stair-climber STAIRMASTER
        assault-bike ASSAULT_BIKE|ski-erg SKI_ERG|jump-rope JUMP_ROPE|swimming SWIMMING
    """
    private val names: Map<String, String> by lazy { NAMES.split('|', '\n').map { it.trim() }.filter { it.isNotEmpty() }.associate { it.substringBefore(' ') to it.substringAfter(' ') } }

    /** Whether Strava shows it under a name that says the same. */
    fun exact(e: Exercise?) = e != null && names[e.id]?.startsWith('~') == false

    fun type(e: Exercise?): String = e?.let { names[it.id]?.removePrefix("~") } ?: when (e?.muscle) {
        Muscle.CHEST -> "BENCH_PRESS_GENERIC"
        Muscle.BACK -> "ROW_GENERIC"
        Muscle.SHOULDERS -> "SHOULDER_PRESS_GENERIC"
        Muscle.BICEPS, Muscle.FOREARMS -> "CURL_GENERIC"
        Muscle.TRICEPS -> "TRICEPS_EXTENSION_GENERIC"
        Muscle.QUADS -> "SQUAT_GENERIC"
        Muscle.HAMSTRINGS -> "LEG_CURL_GENERIC"
        Muscle.GLUTES -> "HIP_RAISE_GENERIC"
        Muscle.CALVES -> "CALF_RAISE_GENERIC"
        Muscle.CORE -> "CORE_GENERIC"
        Muscle.CARDIO -> "CARDIO_GENERIC"
        Muscle.FULL_BODY, null -> "TOTAL_BODY_GENERIC"
    }
}
