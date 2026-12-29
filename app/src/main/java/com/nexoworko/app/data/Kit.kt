package com.nexoworko.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Equipment the user can have. [pieces] is how many of each weight one normally owns, or 0 when weights do not matter. */
enum class Kit(val label: String, val group: String, val pieces: Int = 0) {
    DUMBBELLS("Dumbbells", "Weights", 2), KETTLEBELLS("Kettlebells", "Weights", 1), BARBELL("Barbell", "Weights"), PLATES("Weight plates", "Weights", 2),
    EZ_BAR("EZ bar", "Weights"), TRAP_BAR("Trap bar", "Weights"), MEDICINE_BALL("Medicine ball", "Weights"),
    BENCH("Flat bench", "Benches and bars"), INCLINE("Incline bench", "Benches and bars"), RACK("Squat rack", "Benches and bars"), PULL_UP_BAR("Pull-up bar", "Benches and bars"),
    DIP_BARS("Dip bars", "Benches and bars"), PREACHER("Preacher bench", "Benches and bars"), ROMAN_CHAIR("Back extension", "Benches and bars"),
    AB_WHEEL("Ab wheel", "Small things"), JUMP_ROPE("Jump rope", "Small things"), BOX("Jump box", "Small things"), ROPES("Battle ropes", "Small things"), SLED("Sled", "Small things"),
    CABLE("Cable machine", "Machines"), LAT("Lat pulldown", "Machines"), SMITH("Smith machine", "Machines"), CHEST_PRESS("Chest press", "Machines"), PEC_DECK("Pec deck", "Machines"),
    SHOULDER_PRESS("Shoulder press", "Machines"), LATERAL("Lateral raise", "Machines"), ROW("Row machine", "Machines"), ASSISTED("Assisted pull-up", "Machines"), DIP_MACHINE("Dip machine", "Machines"),
    CURL_MACHINE("Biceps curl", "Machines"), TRICEPS_MACHINE("Triceps extension", "Machines"), LEG_PRESS("Leg press", "Machines"), HACK("Hack squat", "Machines"), PENDULUM("Pendulum squat", "Machines"),
    BELT("Belt squat", "Machines"), LEG_EXTENSION("Leg extension", "Machines"), LEG_CURL("Leg curl", "Machines"), HIP_THRUST("Hip thrust", "Machines"), HIP_MACHINE("Hip in and out", "Machines"),
    CALF("Calf raise", "Machines"), AB_MACHINE("Ab crunch", "Machines"),
    TREADMILL("Treadmill", "Cardio"), BIKE("Bike", "Cardio"), ROWER("Rower", "Cardio"), ELLIPTICAL("Elliptical", "Cardio"), STAIRS("Stair climber", "Cardio"), AIR_BIKE("Air bike", "Cardio"),
    SKI("Ski erg", "Cardio"), POOL("Pool", "Cardio"),
}

/** [count] pieces of one weight. */
@Serializable
data class Load(val kg: Double, val count: Int)

/** A line in the equipment list. The weights stay when it is unticked, so ticking it again brings them back. */
@Serializable
@Entity(tableName = "kit")
data class OwnedKit(@PrimaryKey val kit: String, val owned: Boolean = true, val loads: String = "[]") {
    val list: List<Load> get() = runCatching { Json.decodeFromString<List<Load>>(loads) }.getOrDefault(emptyList())
    fun with(list: List<Load>) = copy(loads = Json.encodeToString(list.filter { it.kg > 0 && it.count > 0 }.sortedBy { it.kg }))
}

/** What each exercise needs: every item in at least one of the lists. An empty list of lists means nothing. */
object Kits {
    private val special: Map<String, List<List<Kit>>> = """
        Bench Press|BENCH BARBELL RACK
        Close Grip Bench Press|BENCH BARBELL RACK
        Incline Bench Press|INCLINE BARBELL RACK
        Decline Bench Press|INCLINE BARBELL RACK
        Squat|BARBELL RACK
        Front Squat|BARBELL RACK
        Rack Pull|BARBELL RACK
        Hip Thrust|BENCH BARBELL
        Skull Crusher|BENCH BARBELL/BENCH EZ_BAR
        EZ Bar Curl|EZ_BAR
        Preacher Curl|PREACHER BARBELL/PREACHER EZ_BAR/PREACHER DUMBBELLS
        Trap Bar Deadlift|TRAP_BAR
        Wrist Curl|BARBELL/EZ_BAR
        Reverse Wrist Curl|BARBELL/EZ_BAR
        Reverse Curl|BARBELL/EZ_BAR
        Plate Pinch|PLATES
        T-Bar Row|BARBELL PLATES/ROW
        Dumbbell Bench Press|BENCH DUMBBELLS
        Dumbbell Fly|BENCH DUMBBELLS
        Dumbbell Pullover|BENCH DUMBBELLS
        Close Neutral Press|BENCH DUMBBELLS
        Incline Dumbbell Press|INCLINE DUMBBELLS
        Decline Dumbbell Press|INCLINE DUMBBELLS
        Incline Dumbbell Fly|INCLINE DUMBBELLS
        Chest Supported Row|INCLINE DUMBBELLS
        Incline Dumbbell Curl|INCLINE DUMBBELLS
        Spider Curl|INCLINE DUMBBELLS
        Goblet Squat|DUMBBELLS/KETTLEBELLS
        Farmer's Walk|DUMBBELLS/KETTLEBELLS
        Lat Pulldown|LAT/CABLE
        Close Grip Lat Pulldown|LAT/CABLE
        Straight Arm Pulldown|CABLE/LAT
        Triceps Pushdown|CABLE/LAT
        Rope Pushdown|CABLE/LAT
        Chest Press Machine|CHEST_PRESS
        Incline Chest Press Machine|CHEST_PRESS
        Pec Deck|PEC_DECK
        Reverse Pec Deck|PEC_DECK
        Smith Machine Bench Press|SMITH BENCH
        Smith Machine Shoulder Press|SMITH BENCH
        Smith Machine Squat|SMITH
        Machine Row|ROW
        Assisted Pull-Up|ASSISTED
        Shoulder Press Machine|SHOULDER_PRESS
        Lateral Raise Machine|LATERAL
        Preacher Curl Machine|CURL_MACHINE
        Dip Machine|DIP_MACHINE
        Triceps Extension Machine|TRICEPS_MACHINE
        Leg Press|LEG_PRESS
        Leg Press Calf Raise|LEG_PRESS
        Hack Squat|HACK
        Pendulum Squat|PENDULUM
        Belt Squat|BELT
        Leg Extension|LEG_EXTENSION
        Lying Leg Curl|LEG_CURL
        Seated Leg Curl|LEG_CURL
        Standing Leg Curl|LEG_CURL
        Hip Thrust Machine|HIP_THRUST
        Hip Abduction Machine|HIP_MACHINE
        Hip Adduction Machine|HIP_MACHINE
        Standing Calf Raise|CALF
        Seated Calf Raise|CALF
        Ab Crunch Machine|AB_MACHINE
        Sled Push|SLED
        Chest Dip|DIP_BARS
        Triceps Dip|DIP_BARS
        Pull-Up|PULL_UP_BAR
        Chin-Up|PULL_UP_BAR
        Dead Hang|PULL_UP_BAR
        Hanging Leg Raise|PULL_UP_BAR
        Muscle-Up|PULL_UP_BAR
        Inverted Row|BARBELL RACK/SMITH/DIP_BARS
        Back Extension|ROMAN_CHAIR
        Glute Ham Raise|ROMAN_CHAIR
        Ab Wheel Rollout|AB_WHEEL
        Medicine Ball Slam|MEDICINE_BALL
        Box Jump|BOX
        Battle Ropes|ROPES
        Treadmill|TREADMILL
        Stationary Bike|BIKE
        Rowing Machine|ROWER
        Elliptical|ELLIPTICAL
        Stair Climber|STAIRS
        Assault Bike|AIR_BIKE
        Ski Erg|SKI
        Jump Rope|JUMP_ROPE
        Swimming|POOL
    """.trimIndent().lines().filter { it.isNotBlank() }.associate { line ->
        val (name, needs) = line.split("|")
        Catalog.slug(name) to needs.split("/").map { all -> all.split(" ").map(Kit::valueOf) }
    }
    internal val named: Set<String> get() = special.keys

    fun needs(e: Exercise): List<List<Kit>> = special[e.id] ?: when (e.equipment) {
        Equipment.BARBELL -> listOf(listOf(Kit.BARBELL))
        Equipment.DUMBBELL -> listOf(listOf(Kit.DUMBBELLS))
        Equipment.KETTLEBELL -> listOf(listOf(Kit.KETTLEBELLS))
        // Only the user knows what an own machine is, and has it, or it would not be there.
        Equipment.CABLE -> if (e.custom) emptyList() else listOf(listOf(Kit.CABLE))
        else -> emptyList()
    }

    /** Common first choices when something has to be replaced, for somebody who may be new to it. */
    val first: List<String> = "Bodyweight Squat;Push-Up;Glute Bridge;Superman;Goblet Squat;Dumbbell Row;Dumbbell Bench Press;Dumbbell Romanian Deadlift;Dumbbell Shoulder Press;Lateral Raise;Dumbbell Curl;Bench Dip;Bodyweight Reverse Lunge;Bird Dog;Incline Push-Up;Sliding Leg Curl;Bodyweight Calf Raise;Plank;Dead Bug;Side Plank;Crunch"
        .split(";").map(Catalog::slug)

    /** Exercises to do instead of [e] when its equipment is missing: the same muscle first, then a related one. */
    fun instead(e: Exercise, all: List<Exercise>, injuries: List<Injury>, used: Set<String>): List<Exercise> {
        val words = e.name.lowercase().split(" ", "-").toSet() - setOf("machine", "dumbbell", "barbell", "cable", "leg", "seated", "standing", "lying")
        val pool = all.filter { it.id != e.id && (it.kind == Kind.CARDIO) == (e.kind == Kind.CARDIO) && (it.id !in Injuries.hard || it.id in used) && Injuries.risk(it, injuries) != Risk.AVOID }
        fun best(muscle: Muscle) = pool.filter { it.muscle == muscle }.sortedWith(
            compareBy({ Injuries.risk(it, injuries) }, { it.equipment == Equipment.BODYWEIGHT }, { x -> x.name.lowercase().split(" ", "-").none { it in words } }, { x -> first.indexOf(x.id).let { if (it < 0) 99 else it } }, { it.id !in used }),
        )
        return (best(e.muscle) + Injuries.instead[e.muscle].orEmpty().flatMap { best(it).take(3) }).distinct().take(6)
    }
}

/** The user's equipment as the rest of the app sees it. When it is not [on], everything is available, as in a gym. */
class MyKit(val on: Boolean = false, val rows: List<OwnedKit> = emptyList(), private val bar: Double = 20.0) {
    val owned: Map<Kit, List<Load>> = rows.filter { it.owned }.mapNotNull { r -> Kit.entries.firstOrNull { it.name == r.kit }?.let { it to r.list } }.toMap()

    /** The weights the user picked as usual for this kind of equipment, lightest first. */
    fun usual(q: Equipment): List<Double> = rows.firstOrNull { it.kit == usualKey(q) }?.list.orEmpty().map { it.kg }.sorted()

    /** Weights the user owns that fit [e], also when [on] is off. Bars take so many that they are left to [weights]. */
    fun loose(e: Exercise): List<Double> = when (e.equipment) {
        Equipment.DUMBBELL -> if (Kits.needs(e).any { Kit.KETTLEBELLS in it }) listOf(Kit.DUMBBELLS, Kit.KETTLEBELLS) else listOf(Kit.DUMBBELLS)
        Equipment.KETTLEBELL -> listOf(Kit.KETTLEBELLS)
        Equipment.BODYWEIGHT -> listOf(Kit.DUMBBELLS, Kit.KETTLEBELLS, Kit.PLATES)
        else -> emptyList()
    }.flatMap { owned[it].orEmpty() }.map { it.kg }.distinct().sorted()

    private fun owns(k: Kit) = k in owned || k == Kit.BENCH && Kit.INCLINE in owned
    fun has(e: Exercise): Boolean = !on || Kits.needs(e).let { n -> n.isEmpty() || n.any { all -> all.all(::owns) } }
    /** What is missing for the way to do it that is closest. */
    fun missing(e: Exercise): List<Kit> = if (has(e)) emptyList() else Kits.needs(e).map { all -> all.filterNot(::owns) }.minBy { it.size }

    /** Every weight one side of a bar can hold, in grams, with the fewest plates for it. */
    private val sides: Map<Int, List<Double>> by lazy {
        owned[Kit.PLATES].orEmpty().sortedByDescending { it.kg }.fold(mapOf(0 to emptyList())) { made, p ->
            val next = HashMap<Int, List<Double>>()
            made.forEach { (grams, plates) ->
                for (n in 0..(p.count / 2).coerceAtMost(12)) {
                    val sum = grams + (p.kg * 1000).roundToInt() * n
                    if (sum > MOST) break
                    val old = next[sum]
                    if (old == null || old.size > plates.size + n) next[sum] = plates + List(n) { p.kg }
                }
            }
            next
        }
    }
    private val barWeights by lazy { sides.keys.map { bar + it * 2 / 1000.0 }.sorted() }

    /** The plates for one side, heaviest first, or null when it cannot be loaded or the plates are unknown. */
    fun plates(total: Double): List<Double>? = if (!on || owned[Kit.PLATES].isNullOrEmpty()) null
    else ((total - bar) * 500).roundToInt().let { side -> sides.entries.firstOrNull { kotlin.math.abs(it.key - side) <= 25 }?.value }

    /** The weights that can be used in [e], lightest first, or null when anything may be possible. */
    fun weights(e: Exercise): List<Double>? {
        if (!on || !has(e)) return null
        fun loose(k: Kit) = owned[k]?.filter { it.count >= e.loadFactor }?.map { it.kg }?.sorted()?.takeIf { it.isNotEmpty() }
        return when {
            e.equipment == Equipment.BARBELL -> barWeights.takeIf { Kit.BARBELL in owned && Kits.needs(e).any { Kit.BARBELL in it } && !owned[Kit.PLATES].isNullOrEmpty() }
            e.equipment == Equipment.DUMBBELL -> if (Kits.needs(e).any { Kit.KETTLEBELLS in it }) ((loose(Kit.DUMBBELLS).orEmpty() + loose(Kit.KETTLEBELLS).orEmpty()).distinct().sorted()).takeIf { it.isNotEmpty() } else loose(Kit.DUMBBELLS)
            e.equipment == Equipment.KETTLEBELL -> loose(Kit.KETTLEBELLS)
            else -> null
        }
    }

    /** The next weight there is, or null when [kg] is the last one. Only for exercises with known [weights]. */
    fun next(e: Exercise, kg: Double, up: Boolean): Double? = weights(e)?.let { w -> if (up) w.firstOrNull { it > kg + 0.05 } else w.lastOrNull { it < kg - 0.05 } }
    /** [kg], or the closest weight below it that there is. */
    fun fit(e: Exercise, kg: Double): Double = weights(e)?.let { w -> w.lastOrNull { it <= kg + 0.05 } ?: w.first() } ?: kg

    /** From 0 to 1: how well [e] can load the muscle of somebody who weighs [body]. A rough guess. */
    fun quality(e: Exercise, body: Double): Double = when (e.equipment) {
        Equipment.MACHINE, Equipment.CABLE -> 1.0
        Equipment.CARDIO -> 0.0
        Equipment.BODYWEIGHT -> if (Kits.needs(e).isEmpty()) 0.3 else 0.7
        else -> weights(e)?.let { (it.last() * e.loadFactor / (body * (share[e.muscle] ?: 0.6))).coerceIn(0.3, 1.0) } ?: 0.8
    }

    /** How fast [c] can go with this equipment, compared with a full gym. Losing fat does not need a gym; growing needs something heavy. */
    fun speed(c: Change, body: Double, exercises: List<Exercise>): Double {
        if (!on || c.to < c.from) return 1.0
        val muscles = when (c.measure) {
            Measure.ARM -> listOf(Muscle.BICEPS, Muscle.TRICEPS)
            Measure.CHEST -> listOf(Muscle.CHEST, Muscle.BACK)
            Measure.THIGH -> listOf(Muscle.QUADS, Muscle.HAMSTRINGS)
            Measure.HIPS -> listOf(Muscle.GLUTES)
            Measure.WEIGHT -> share.keys.toList()
            else -> return 1.0
        }
        return 0.6 + 0.4 * muscles.map { m -> exercises.filter { it.muscle == m && has(it) }.maxOfOrNull { quality(it, body) } ?: 0.0 }.average()
    }

    fun describe(): String = Kit.entries.filter { it in owned }.joinToString("; ") { k ->
        k.label + owned.getValue(k).takeIf { it.isNotEmpty() }?.joinToString(", ", ": ") { "${it.count} × ${Units.mass(it.kg)}" }.orEmpty()
    }.ifEmpty { "nothing" }

    override fun equals(other: Any?) = other is MyKit && other.on == on && other.rows == rows && other.bar == bar
    override fun hashCode() = rows.hashCode() * 31 + bar.hashCode() + on.hashCode()

    companion object {
        /** Usual weights share the table with the equipment, under a name no [Kit] has. */
        const val USUAL = "USUAL_"
        fun usualKey(q: Equipment) = USUAL + q.name

        private const val MOST = 250_000
        /** What a fairly strong person needs to grow, as a part of the body weight. */
        private val share = mapOf(
            Muscle.CHEST to 0.7, Muscle.BACK to 0.7, Muscle.SHOULDERS to 0.4, Muscle.BICEPS to 0.3, Muscle.TRICEPS to 0.3, Muscle.QUADS to 1.0, Muscle.HAMSTRINGS to 1.0, Muscle.GLUTES to 1.0,
        )
    }
}
