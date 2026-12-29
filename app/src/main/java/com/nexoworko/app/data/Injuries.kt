package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Something that hurts. It counts for every exercise until the user says it has healed. */
@Serializable
@Entity(tableName = "injuries")
data class Injury(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val part: String,
    /** "left", "right" or empty. */
    val side: String = "",
    /** An exercise the user blamed for it, or empty. */
    val exerciseId: String = "",
    val createdAt: Long,
    /** When it was over. Healed injuries only count as history. */
    val healedAt: Long? = null,
) {
    val bodyPart: BodyPart? get() = BodyPart.entries.firstOrNull { it.name == part }
    val title: String get() = "$side ${bodyPart?.label?.lowercase().orEmpty()}".trim().replaceFirstChar(Char::uppercase)
}

/** How much an injury hurt at one moment, from 0 to 10. */
@Serializable
@Entity(tableName = "injury_notes")
data class InjuryNote(@PrimaryKey(autoGenerate = true) val id: Long = 0, val injuryId: Long, val level: Int, val text: String = "", val createdAt: Long)

enum class Risk { OK, CAREFUL, AVOID }

enum class BodyPart(val label: String, val sided: Boolean = true) {
    SHOULDER("Shoulder"), ELBOW("Elbow"), WRIST("Wrist"), NECK("Neck", false), UPPER_BACK("Upper back", false),
    LOWER_BACK("Lower back", false), BACK("Back", false), CHEST("Chest"), ABS("Abs", false), HIP("Hip"), GROIN("Groin"),
    GLUTE("Glute"), KNEE("Knee"), THIGH("Front thigh"), HAMSTRING("Hamstring"), CALF("Calf"), ANKLE("Ankle"),
    BICEPS("Biceps"), TRICEPS("Triceps"), FOREARM("Forearm"), ARM("Arm"), LEG("Leg"),
}

/**
 * Which exercises load a sore body part, and what to do instead. Cautious rules of thumb about joint and muscle load,
 * not medical advice: the screen that shows them says so.
 */
object Injuries {
    private val outOfTen = Regex("\\b(\\d+)\\s*(?:/|of|out of|av)\\s*(?:10|ten|ti)\\b", RegexOption.IGNORE_CASE)

    /** "Left knee hurts 6 out of 10" is 6. */
    fun level(text: String): Int? = outOfTen.find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 0..10 }

    fun withoutLevel(text: String): String = outOfTen.replace(text, " ").trim()

    /** How much the pain changed over the last week, or since the first note when there is less. [notes] are oldest first. */
    fun course(notes: List<InjuryNote>): Int? {
        val last = notes.lastOrNull() ?: return null
        val before = notes.lastOrNull { it.createdAt <= last.createdAt - 7 * 24 * Fasting.HOUR } ?: notes.first()
        return (last.level - before.level).takeIf { before.id != last.id }
    }

    /** Spoken words for each part. "Back" is refined by the word before it. */
    val words: Map<String, BodyPart> = buildMap {
        fun put(part: BodyPart, words: String) = words.split(" ").forEach { put(it, part) }
        put(BodyPart.SHOULDER, "shoulder shoulders rotator cuff delt delts")
        put(BodyPart.ELBOW, "elbow elbows")
        put(BodyPart.WRIST, "wrist wrists hand hands thumb finger fingers")
        put(BodyPart.NECK, "neck")
        put(BodyPart.BACK, "back spine")
        put(BodyPart.CHEST, "chest pec pecs")
        put(BodyPart.ABS, "abs rib ribs stomach core oblique obliques")
        put(BodyPart.HIP, "hip hips")
        put(BodyPart.GROIN, "groin adductor adductors")
        put(BodyPart.GLUTE, "glute glutes butt")
        put(BodyPart.KNEE, "knee knees")
        put(BodyPart.THIGH, "quad quads thigh thighs")
        put(BodyPart.HAMSTRING, "hamstring hamstrings")
        put(BodyPart.CALF, "calf calves achilles")
        put(BodyPart.ANKLE, "ankle ankles foot feet toe toes heel shin shins")
        put(BodyPart.BICEPS, "bicep biceps")
        put(BodyPart.TRICEPS, "tricep triceps")
        put(BodyPart.FOREARM, "forearm forearms")
        put(BodyPart.ARM, "arm arms")
        put(BodyPart.LEG, "leg legs")
    }

    /** "Left shoulder and elbow hurt" gives both parts, each with its side. */
    fun detect(text: String): List<Pair<BodyPart, String>> {
        val w = text.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        val side = w.filter { it == "left" || it == "right" }.distinct().singleOrNull().orEmpty()
        return w.mapIndexedNotNull { i, word ->
            val part = words[word]
            if (part != BodyPart.BACK) part else when (w.getOrNull(i - 1)) {
                "lower", "low" -> BodyPart.LOWER_BACK
                "upper", "middle", "mid" -> BodyPart.UPPER_BACK
                else -> BodyPart.BACK
            }
        }.distinct().map { it to if (it.sided) side else "" }
    }

    /** Exercises are listed by name. The [careful] ones come in the order they should be suggested, gentlest first. */
    private class Load(val muscles: Set<Muscle>, val avoid: Set<String>, val careful: List<String>)

    private fun names(s: String) = s.trimIndent().replace("\n", ";").split(";").map { it.trim() }.filter { it.isNotEmpty() }.map(Catalog::slug)
    private fun load(avoid: String, careful: String, vararg muscles: Muscle) = Load(muscles.toSet(), names(avoid).toSet(), names(careful))

    private const val DIPS = "Chest Dip;Triceps Dip;Bench Dip;Dip Machine"
    private const val OLYMPIC = "Power Clean;Clean and Jerk;Snatch;Thruster;Kettlebell Clean and Press;Kettlebell Snatch"
    private const val PRESSES = "Bench Press;Incline Bench Press;Decline Bench Press;Smith Machine Bench Press;Dumbbell Bench Press;Incline Dumbbell Press;" +
        "Decline Dumbbell Press;Chest Press Machine;Incline Chest Press Machine"
    private const val SHOULDER_PRESSES = "Overhead Press;Push Press;Dumbbell Shoulder Press;Arnold Press;Shoulder Press Machine;Smith Machine Shoulder Press"
    private const val PUSH_UPS = "Push-Up;Diamond Push-Up;Handstand Push-Up;Pike Push-Up"
    private const val PULLS = "Lat Pulldown;Close Grip Lat Pulldown;Seated Cable Row;Machine Row;Chest Supported Row;Dumbbell Row;Barbell Row;T-Bar Row;Inverted Row;Assisted Pull-Up"
    private const val LUNGES = "Dumbbell Lunge;Barbell Lunge;Bulgarian Split Squat;Pistol Squat;Step-Up;Bodyweight Lunge;Bodyweight Reverse Lunge;Side Lunge"
    private const val HINGES = "Deadlift;Sumo Deadlift;Romanian Deadlift;Stiff Leg Deadlift;Dumbbell Romanian Deadlift;Good Morning;Rack Pull"

    private val loads: Map<BodyPart, Load> = mapOf(
        BodyPart.SHOULDER to load(
            """$SHOULDER_PRESSES;$DIPS;$OLYMPIC;Handstand Push-Up;Pike Push-Up;Upright Row;Lateral Raise;Front Raise
            Bench Press;Incline Bench Press;Decline Bench Press;Smith Machine Bench Press;Incline Dumbbell Press;Incline Chest Press Machine
            Dumbbell Fly;Incline Dumbbell Fly;Pec Deck;Cable Crossover;Dumbbell Pullover;Pull-Up;Muscle-Up;Turkish Get-Up;Dead Hang
            Battle Ropes;Swimming;Medicine Ball Slam;Burpee;Hanging Leg Raise;Jumping Jack""",
            """Close Neutral Press;Chest Press Machine;Decline Dumbbell Press;Incline Push-Up;Dumbbell Bench Press;Push-Up;Low Cable Fly
            Landmine Press;Face Pull;Reverse Pec Deck;Rear Delt Fly;Lateral Raise Machine;Cable Lateral Raise;Cable External Rotation
            Close Grip Lat Pulldown;Lat Pulldown;Assisted Pull-Up;Straight Arm Pulldown;Chin-Up;Barbell Shrug;Dumbbell Shrug
            Triceps Extension Machine;Cable Overhead Triceps Extension;Overhead Triceps Extension;Skull Crusher;Close Grip Bench Press;Diamond Push-Up
            Bayesian Curl;Incline Dumbbell Curl;Belt Squat;Front Squat;Squat;Barbell Lunge;Good Morning;Deadlift;Rack Pull;Farmer's Walk
            Side Plank;Plank;Ab Wheel Rollout;Mountain Climber;L-Sit;Wood Chop;Kettlebell Swing;Rowing Machine;Ski Erg;Assault Bike;Wall Push-Up;Knee Push-Up;Shoulder Tap;Superman""",
        ),
        BodyPart.ELBOW to load(
            """$DIPS;Skull Crusher;Overhead Triceps Extension;Cable Overhead Triceps Extension;Close Grip Bench Press;Diamond Push-Up;Handstand Push-Up
            Preacher Curl;Preacher Curl Machine;Barbell Curl;Spider Curl;Zottman Curl;Reverse Curl;Wrist Curl;Reverse Wrist Curl
            Pull-Up;Chin-Up;Muscle-Up;Battle Ropes;Kettlebell Snatch;Snatch""",
            """Rope Pushdown;Triceps Pushdown;Triceps Kickback;Triceps Extension Machine;Rope Hammer Curl;Hammer Curl;Cable Curl;Dumbbell Curl
            EZ Bar Curl;Concentration Curl;Bayesian Curl;Incline Dumbbell Curl;$PRESSES;Close Neutral Press;Push-Up;Incline Push-Up;Pike Push-Up
            $SHOULDER_PRESSES;Landmine Press;Upright Row;$PULLS;Farmer's Walk;Dead Hang;Plate Pinch;Power Clean;Clean and Jerk;Thruster
            Kettlebell Clean and Press;Turkish Get-Up;Burpee;Medicine Ball Slam;Rowing Machine;Ski Erg;Swimming;Assault Bike;Deadlift;Rack Pull;Wall Push-Up;Knee Push-Up;Shoulder Tap""",
        ),
        BodyPart.WRIST to load(
            """$OLYMPIC;$PUSH_UPS;Incline Push-Up;Bench Dip;Front Squat;Barbell Curl;Preacher Curl;Reverse Curl;Zottman Curl;Wrist Curl;Reverse Wrist Curl
            Plate Pinch;Burpee;Mountain Climber;L-Sit;Battle Ropes;Turkish Get-Up;Muscle-Up;Upright Row;Knee Push-Up;Shoulder Tap""",
            """Chest Press Machine;Incline Chest Press Machine;Close Neutral Press;Dumbbell Bench Press;Incline Dumbbell Press;Decline Dumbbell Press
            Smith Machine Bench Press;Bench Press;Incline Bench Press;Decline Bench Press;Shoulder Press Machine;Dumbbell Shoulder Press;Arnold Press
            Overhead Press;Push Press;Smith Machine Shoulder Press;Landmine Press;Chest Dip;Triceps Dip;Dip Machine;Close Grip Bench Press;Skull Crusher
            Hammer Curl;Rope Hammer Curl;Cable Curl;EZ Bar Curl;Dumbbell Curl;Incline Dumbbell Curl;Concentration Curl;Spider Curl;Bayesian Curl
            Farmer's Walk;Dead Hang;$HINGES;Barbell Row;T-Bar Row;Dumbbell Row;Pull-Up;Chin-Up;Barbell Shrug;Dumbbell Shrug
            Ab Wheel Rollout;Kettlebell Swing;Medicine Ball Slam;Goblet Squat;Rowing Machine;Ski Erg;Assault Bike;Wall Push-Up;Bird Dog;Cat Cow;Donkey Kick""",
        ),
        BodyPart.NECK to load(
            """$OLYMPIC;Barbell Shrug;Dumbbell Shrug;Upright Row;Overhead Press;Push Press;Handstand Push-Up;Pike Push-Up;Squat;Good Morning;Barbell Lunge
            Sit-Up;Crunch;Bicycle Crunch;V-Up;Turkish Get-Up;Muscle-Up;Burpee;Battle Ropes;Superman""",
            """Shoulder Press Machine;Smith Machine Shoulder Press;Dumbbell Shoulder Press;Arnold Press;Landmine Press;Lateral Raise Machine;Cable Lateral Raise
            Lateral Raise;Front Raise;Deadlift;Sumo Deadlift;Trap Bar Deadlift;Rack Pull;Barbell Row;T-Bar Row;Pull-Up;Chin-Up;Farmer's Walk
            Front Squat;Smith Machine Squat;Hack Squat;Hip Thrust;Glute Bridge;Hollow Hold;Russian Twist;Cable Crunch;Ab Crunch Machine;Lying Leg Raise
            Swimming;Kettlebell Swing;Medicine Ball Slam;Mountain Climber;Box Jump;Jump Rope;Bench Press;Reverse Crunch;Flutter Kicks;Shoulder Tap;Jumping Jack;Jump Squat;High Knees;Cat Cow""",
        ),
        BodyPart.UPPER_BACK to load(
            """Deadlift;Sumo Deadlift;Rack Pull;Barbell Row;T-Bar Row;Dumbbell Row;Pull-Up;Chin-Up;Muscle-Up;Barbell Shrug;Dumbbell Shrug;Upright Row
            $OLYMPIC;Dumbbell Pullover;Farmer's Walk;Good Morning;Rowing Machine""",
            """Machine Row;Chest Supported Row;Close Grip Lat Pulldown;Lat Pulldown;Seated Cable Row;Assisted Pull-Up;Inverted Row;Straight Arm Pulldown
            Trap Bar Deadlift;Face Pull;Reverse Pec Deck;Rear Delt Fly;Overhead Press;Push Press;Squat;Front Squat;Barbell Lunge;Romanian Deadlift
            Stiff Leg Deadlift;Kettlebell Swing;Turkish Get-Up;Battle Ropes;Swimming;Ski Erg;Medicine Ball Slam;Wood Chop;Ab Wheel Rollout;Dead Hang;Superman""",
        ),
        BodyPart.LOWER_BACK to load(
            """$HINGES;$OLYMPIC;Barbell Row;T-Bar Row;Back Extension;Squat;Front Squat;Smith Machine Squat;Barbell Lunge;Overhead Press;Push Press
            Kettlebell Swing;Medicine Ball Slam;Sit-Up;Russian Twist;V-Up;Side Bend;Wood Chop;Cable Crunch;Hanging Leg Raise;Lying Leg Raise
            Ab Wheel Rollout;Glute Ham Raise;Rowing Machine;Burpee;Box Jump;Superman;Flutter Kicks;Jump Squat""",
            """Trap Bar Deadlift;Leg Press;Hack Squat;Pendulum Squat;Goblet Squat;Dumbbell Lunge;Bulgarian Split Squat;Step-Up;Pistol Squat
            Seated Cable Row;Dumbbell Row;Barbell Shrug;Dumbbell Shrug;Dumbbell Shoulder Press;Arnold Press;Handstand Push-Up;Barbell Curl
            Glute Bridge;Hip Thrust Machine;Hip Thrust;Cable Pull Through;Cable Kickback;Standing Calf Raise;Farmer's Walk;Turkish Get-Up;Sled Push
            Crunch;Ab Crunch Machine;Bicycle Crunch;Hollow Hold;L-Sit;Mountain Climber;Treadmill;Jump Rope;Ski Erg;Assault Bike;Battle Ropes;Reverse Crunch;Bodyweight Lunge;Bodyweight Reverse Lunge;Side Lunge;Single Leg Glute Bridge;Donkey Kick;Sliding Leg Curl;High Knees;Jumping Jack""",
        ),
        BodyPart.HIP to load(
            """Squat;Front Squat;$LUNGES;Box Jump;Deadlift;Sumo Deadlift;Hip Abduction Machine;Hip Adduction Machine;Hanging Leg Raise;Lying Leg Raise
            V-Up;Sit-Up;L-Sit;Mountain Climber;Burpee;Kettlebell Swing;$OLYMPIC;Jump Squat;Flutter Kicks;High Knees""",
            """Belt Squat;Leg Press;Hack Squat;Pendulum Squat;Smith Machine Squat;Goblet Squat;Bodyweight Squat;Wall Sit;Sissy Squat
            Glute Bridge;Hip Thrust Machine;Hip Thrust;Cable Kickback;Cable Pull Through;Trap Bar Deadlift;Rack Pull;Romanian Deadlift
            Dumbbell Romanian Deadlift;Stiff Leg Deadlift;Good Morning;Back Extension;Glute Ham Raise;Turkish Get-Up;Sled Push;Hollow Hold;Bicycle Crunch
            Russian Twist;Stationary Bike;Elliptical;Treadmill;Rowing Machine;Stair Climber;Assault Bike;Jump Rope;Walking;Chair Squat;Single Leg Glute Bridge;Donkey Kick;Sliding Leg Curl;Reverse Crunch;Jumping Jack""",
        ),
        BodyPart.GROIN to load(
            """Hip Adduction Machine;Hip Abduction Machine;Sumo Deadlift;$LUNGES;Squat;Front Squat;Box Jump;Goblet Squat;Kettlebell Swing;Burpee
            Mountain Climber;Hanging Leg Raise;$OLYMPIC;Jump Squat;High Knees;Jumping Jack""",
            """Leg Press;Belt Squat;Hack Squat;Pendulum Squat;Smith Machine Squat;Bodyweight Squat;Wall Sit;Glute Bridge;Hip Thrust;Hip Thrust Machine
            Cable Kickback;Cable Pull Through;Deadlift;Trap Bar Deadlift;Romanian Deadlift;Lying Leg Raise;V-Up;L-Sit;Sit-Up;Turkish Get-Up;Sled Push
            Stationary Bike;Elliptical;Treadmill;Rowing Machine;Stair Climber;Assault Bike;Jump Rope;Swimming;Chair Squat;Single Leg Glute Bridge;Donkey Kick;Flutter Kicks;Reverse Crunch""",
        ),
        BodyPart.KNEE to load(
            """Squat;Front Squat;Hack Squat;Pendulum Squat;Leg Extension;$LUNGES;Sissy Squat;Box Jump;Thruster;Power Clean;Clean and Jerk;Snatch
            Burpee;Nordic Curl;Jump Rope;Treadmill;Stair Climber;Jump Squat;High Knees;Jumping Jack""",
            """Belt Squat;Leg Press;Wall Sit;Bodyweight Squat;Goblet Squat;Smith Machine Squat;Seated Leg Curl;Lying Leg Curl;Standing Leg Curl;Glute Ham Raise
            Trap Bar Deadlift;Deadlift;Sumo Deadlift;Hip Adduction Machine;Kettlebell Swing;Kettlebell Clean and Press;Kettlebell Snatch;Turkish Get-Up
            Sled Push;Mountain Climber;Stationary Bike;Elliptical;Rowing Machine;Assault Bike;Chair Squat;Sliding Leg Curl;Knee Push-Up;Donkey Kick;Bird Dog;Cat Cow""",
        ),
        BodyPart.ANKLE to load(
            """Standing Calf Raise;Seated Calf Raise;Leg Press Calf Raise;Dumbbell Calf Raise;Bodyweight Calf Raise;Tibialis Raise;$LUNGES;Sissy Squat
            Box Jump;$OLYMPIC;Burpee;Mountain Climber;Sled Push;Jump Rope;Treadmill;Walking;Stair Climber;Jump Squat;High Knees;Jumping Jack""",
            """Leg Press;Belt Squat;Hack Squat;Pendulum Squat;Smith Machine Squat;Wall Sit;Bodyweight Squat;Goblet Squat;Squat;Front Squat
            Deadlift;Sumo Deadlift;Trap Bar Deadlift;Farmer's Walk;Kettlebell Swing;Turkish Get-Up;Stationary Bike;Elliptical;Rowing Machine;Assault Bike;Chair Squat""",
        ),
        // A strained muscle: its own exercises rest, and lifts where it helps are kept light.
        BodyPart.CHEST to load(
            "$DIPS;Close Grip Bench Press;Diamond Push-Up;Dumbbell Pullover;Muscle-Up;Burpee",
            "Landmine Press;$SHOULDER_PRESSES;Front Raise;Pike Push-Up;Handstand Push-Up;Clean and Jerk;Thruster;Swimming;Battle Ropes;Superman;Shoulder Tap", Muscle.CHEST,
        ),
        BodyPart.ABS to load(
            "Kettlebell Swing;Medicine Ball Slam;Muscle-Up;Burpee;Turkish Get-Up;$OLYMPIC;High Knees",
            "$HINGES;Squat;Front Squat;Overhead Press;Push Press;Barbell Row;T-Bar Row;Pull-Up;Chin-Up;Push-Up;Farmer's Walk;Rowing Machine;Ski Erg;Sled Push;Superman;Bird Dog;Jumping Jack;Jump Squat", Muscle.CORE,
        ),
        BodyPart.GLUTE to load(
            "$HINGES;$LUNGES;Squat;Front Squat;Back Extension;Kettlebell Swing;Box Jump;$OLYMPIC;Jump Squat;Superman",
            "Leg Press;Belt Squat;Hack Squat;Pendulum Squat;Smith Machine Squat;Goblet Squat;Bodyweight Squat;Trap Bar Deadlift;Glute Ham Raise;Sled Push;Stair Climber;Treadmill;Rowing Machine;Burpee;Chair Squat;Sliding Leg Curl;High Knees;Bird Dog",
            Muscle.GLUTES,
        ),
        BodyPart.THIGH to load(
            "$OLYMPIC;Burpee;Sled Push;Stair Climber;High Knees",
            "Trap Bar Deadlift;Deadlift;Sumo Deadlift;Stationary Bike;Elliptical;Treadmill;Rowing Machine;Assault Bike;Jump Rope;Hanging Leg Raise;Lying Leg Raise;Mountain Climber;Turkish Get-Up;Jumping Jack;Flutter Kicks",
            Muscle.QUADS,
        ),
        BodyPart.HAMSTRING to load(
            "$HINGES;Trap Bar Deadlift;Kettlebell Swing;Cable Pull Through;Box Jump;Treadmill;$OLYMPIC;Jump Squat;High Knees",
            "Belt Squat;Leg Press;Hack Squat;Squat;Front Squat;$LUNGES;Glute Bridge;Hip Thrust Machine;Hip Thrust;Back Extension;Barbell Row;T-Bar Row;Burpee;Sled Push;Stationary Bike;Rowing Machine;Stair Climber;Assault Bike;Jump Rope;Chair Squat;Single Leg Glute Bridge;Jumping Jack;Superman",
            Muscle.HAMSTRINGS,
        ),
        BodyPart.CALF to load(
            "Box Jump;Jump Rope;Treadmill;Stair Climber;Sled Push;Burpee;Jump Squat;High Knees;Jumping Jack",
            "$LUNGES;$OLYMPIC;Walking;Elliptical;Rowing Machine;Assault Bike;Mountain Climber;Farmer's Walk;Bodyweight Squat;Sissy Squat;Chair Squat", Muscle.CALVES,
        ),
        BodyPart.BICEPS to load(
            "Chin-Up;Pull-Up;Muscle-Up;Reverse Curl",
            "$PULLS;Deadlift;Sumo Deadlift;Rack Pull;Face Pull;Upright Row;Power Clean;Clean and Jerk;Snatch;Kettlebell Clean and Press;Rowing Machine;Farmer's Walk", Muscle.BICEPS,
        ),
        BodyPart.TRICEPS to load(
            "Chest Dip;Muscle-Up;Handstand Push-Up;Pike Push-Up",
            "$PRESSES;$SHOULDER_PRESSES;Close Neutral Press;Push-Up;Incline Push-Up;Landmine Press;Clean and Jerk;Thruster;Kettlebell Clean and Press;Burpee;Ski Erg;Knee Push-Up;Wall Push-Up;Shoulder Tap", Muscle.TRICEPS,
        ),
        BodyPart.FOREARM to load(
            "Zottman Curl;Hammer Curl;Rope Hammer Curl;Pull-Up;Muscle-Up;Battle Ropes;$OLYMPIC",
            "Cable Curl;EZ Bar Curl;Dumbbell Curl;Barbell Curl;Incline Dumbbell Curl;Concentration Curl;Spider Curl;Bayesian Curl;Preacher Curl;$PULLS;$HINGES;Chin-Up;Barbell Shrug;Dumbbell Shrug;Kettlebell Swing;Hanging Leg Raise;Rowing Machine;Ski Erg",
            Muscle.FOREARMS,
        ),
    )

    private val combined = mapOf(
        BodyPart.BACK to listOf(BodyPart.LOWER_BACK, BodyPart.UPPER_BACK),
        BodyPart.ARM to listOf(BodyPart.BICEPS, BodyPart.TRICEPS),
        BodyPart.LEG to listOf(BodyPart.THIGH, BodyPart.HAMSTRING),
    )

    /** Own exercises are not in the lists, so they get what most exercises for the same muscle get. */
    private fun typical(muscle: Muscle, load: Load): Risk {
        val levels = Catalog.builtIn.filter { it.muscle == muscle }.map { level(it, load) }
        return if (levels.count { it != Risk.OK } * 2 >= levels.size) Risk.CAREFUL else Risk.OK
    }

    private fun level(e: Exercise, load: Load): Risk = when {
        e.muscle in load.muscles || e.id in load.avoid -> Risk.AVOID
        e.id in load.careful -> Risk.CAREFUL
        e.custom -> typical(e.muscle, load)
        else -> Risk.OK
    }

    private fun loadsOf(part: BodyPart) = (combined[part] ?: listOf(part)).map(loads::getValue)

    fun risk(e: Exercise, part: BodyPart): Risk = loadsOf(part).maxOf { level(e, it) }

    fun risk(e: Exercise, injuries: List<Injury>): Risk =
        injuries.maxOfOrNull { i -> if (i.exerciseId == e.id) Risk.AVOID else i.bodyPart?.let { risk(e, it) } ?: Risk.OK } ?: Risk.OK

    /** What to train when nothing for the same muscle is safe enough. */
    internal val instead = mapOf(
        Muscle.CHEST to listOf(Muscle.TRICEPS, Muscle.BACK), Muscle.SHOULDERS to listOf(Muscle.TRICEPS, Muscle.BACK),
        Muscle.TRICEPS to listOf(Muscle.CHEST, Muscle.SHOULDERS), Muscle.BACK to listOf(Muscle.BICEPS, Muscle.SHOULDERS),
        Muscle.BICEPS to listOf(Muscle.BACK, Muscle.SHOULDERS), Muscle.FOREARMS to listOf(Muscle.BICEPS, Muscle.BACK),
        Muscle.QUADS to listOf(Muscle.GLUTES, Muscle.HAMSTRINGS), Muscle.HAMSTRINGS to listOf(Muscle.GLUTES, Muscle.QUADS),
        Muscle.GLUTES to listOf(Muscle.HAMSTRINGS, Muscle.QUADS), Muscle.CALVES to listOf(Muscle.QUADS, Muscle.HAMSTRINGS),
        Muscle.FULL_BODY to listOf(Muscle.BACK, Muscle.QUADS, Muscle.CHEST),
    )

    /** Too demanding to hand to somebody who is hurt, unless they already do them. */
    internal val hard = names("Nordic Curl;Glute Ham Raise;Sissy Squat;Pistol Squat;Jump Squat;Muscle-Up;Handstand Push-Up;Pike Push-Up;L-Sit;Hollow Hold;Inverted Row;Dead Hang").toSet()

    /** Up to three gentler exercises: same muscle first, then something else that leaves the injury alone. */
    fun alternatives(e: Exercise, all: List<Exercise>, injuries: List<Injury>, used: Set<String>): List<Exercise> {
        val now = risk(e, injuries)
        val order = injuries.mapNotNull { it.bodyPart }.flatMap(::loadsOf).flatMap { it.careful }.withIndex().reversed().associate { it.value to it.index }
        val usable = all.filter { it.id != e.id && (it.id !in hard || it.id in used) }.map { it to risk(it, injuries) }
        val same = usable.filter { (x, r) -> x.muscle == e.muscle && r < now }
            .sortedWith(compareBy({ it.second }, { it.first.id !in used }, { order[it.first.id] ?: 0 }))
            .map { it.first }.take(3)
        if (now != Risk.AVOID || same.size >= 2) return same
        val safe = usable.filter { it.second == Risk.OK }.map { it.first }
        val other = (instead[e.muscle].orEmpty() + Muscle.CORE + Muscle.CARDIO + Muscle.GLUTES).distinct().filter { it != e.muscle }
            .mapNotNull { m -> safe.filter { it.muscle == m }.minByOrNull { it.id !in used } }
        return (same + other).take(3)
    }
}
