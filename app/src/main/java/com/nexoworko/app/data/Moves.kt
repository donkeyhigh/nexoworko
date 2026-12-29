package com.nexoworko.app.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class Point(val x: Float, val y: Float)

/** Where a hand or an ankle is. */
sealed interface Limb {
    data class At(val x: Float, val y: Float) : Limb
    /** Straight out in this direction, in degrees: 0 is right and 90 is up. */
    data class Dir(val angle: Float, /** Part of the full length; less bends the joint. */ val reach: Float = 1f) : Limb
    /** Direction of the upper and the lower half. The lengths go below 1, or below 0, when a part points at the viewer. */
    data class Bent(val upper: Float, val lower: Float, val upperLength: Float = 1f, val lowerLength: Float = 1f) : Limb
    /** Hands beside the head. */
    data object Head : Limb
    /** Hands at the shoulders, elbows down, as with a bar on the back. */
    data object Rack : Limb
}

/**
 * A body seen from the side, facing right, or from the front. Elbows and knees are worked out from where the hands
 * and feet are, so arms and legs keep their length and a planted foot stays where it is. The floor is at 0.
 */
data class Pose(
    val hip: Point,
    /** Direction from hip to shoulder: 90 is upright, 180 is on the back with the head to the left, 0 is face down. */
    val torso: Float,
    val hand: Limb,
    val foot: Limb,
    val hand2: Limb = hand,
    val foot2: Limb = foot,
    /** How much the upper half of the back turns from the lower half. */
    val curl: Float = 0f,
    val head: Float? = null,
    /** Direction from ankle to toes. */
    val toe: Float = 0f,
    val toe2: Float = toe,
    /** How far the shoulders are shrugged. */
    val lift: Float = 0f,
    /** Visible part of the back when it leans towards the viewer. */
    val depth: Float = 1f,
    /** Direction of the hands, for exercises that move the wrists. */
    val wrist: Float? = null,
    /** Height of the middle of a jump rope. */
    val rope: Float = 0f,
)

/** One stop on the way: get there in [move] milliseconds, then stay for [hold]. */
class Frame(val pose: Pose, val say: String, val move: Int = 900, val hold: Int = 350)

sealed interface Prop {
    data class Wall(val x: Float) : Prop
    data class Box(val left: Float, val right: Float, val height: Float) : Prop
    data class Beam(val a: Point, val b: Point, val width: Float) : Prop
    data class Round(val at: Point, val radius: Float) : Prop
}

enum class Spot { HAND, ELBOW, SHOULDER, HIP, KNEE, FOOT, TOE }

/** Equipment that follows the body. */
sealed interface Gear {
    data class Barbell(val spot: Spot = Spot.HAND, val above: Float = 0f) : Gear
    data class Dumbbell(val one: Boolean = false) : Gear
    data class Kettlebell(val one: Boolean = false) : Gear
    /** A ball, a wheel or a loose plate. */
    data class Disc(val radius: Float, val below: Float = 0f, val one: Boolean = true) : Gear
    /** From a pulley to the body. With [far] the other side has its own pulley. */
    data class Cable(val from: Point, val spot: Spot = Spot.HAND, val far: Point? = null) : Gear
    /** An arm of a machine that turns around [pivot]. */
    data class Lever(val pivot: Point, val spot: Spot = Spot.HAND, val both: Boolean = false) : Gear
    data class Pad(val spot: Spot) : Gear
    /** What the feet push on, turned to [angle]. */
    data class Plate(val angle: Float, val spot: Spot = Spot.FOOT, val both: Boolean = false) : Gear
    data object BackPad : Gear
    data object Rope : Gear
}

class Move(
    val frames: List<Frame>, val props: List<Prop> = emptyList(), val front: Boolean = false, val gear: List<Gear> = emptyList(),
    /** False when seen from above or in water. */
    val floor: Boolean = true,
)

/** A line through [points], or a disc around the only point when [radius] is set. */
class Shape(val points: List<Point>, val width: Float, val radius: Float = 0f, val moves: Boolean = false)

enum class Part { ARM, LEG, TORSO }

/** Joints in order, from the body outwards. */
class Bone(val part: Part, val near: Boolean, val joints: List<Point>, /** Over 1 when the target is out of reach. */ val stretch: Float)
class Figure(val bones: List<Bone>, val head: Point)

object Moves {
    const val THIGH = 24f
    const val SHIN = 24f
    const val TORSO = 30f
    const val ARM = 15f
    const val FOOT = 8f
    const val HEAD = 6f
    private const val LEG = THIGH + SHIN - 0.1f

    internal fun way(angle: Float, length: Float) = (angle * PI / 180).let { Point((cos(it) * length).toFloat(), (sin(it) * length).toFloat()) }
    internal operator fun Point.plus(o: Point) = Point(x + o.x, y + o.y)

    private fun limb(part: Part, near: Boolean, from: Point, target: Point, bone: Float, side: Float): Bone {
        val dx = target.x - from.x
        val dy = target.y - from.y
        val far = hypot(dx, dy).coerceAtLeast(0.01f)
        val d = far.coerceAtMost(2 * bone)
        val ux = dx / far
        val uy = dy / far
        val out = sqrt((bone * bone - d * d / 4).coerceAtLeast(0f)) * side
        val joint = Point(from.x + ux * d / 2 - uy * out, from.y + uy * d / 2 + ux * out)
        return Bone(part, near, listOf(from, joint, Point(from.x + ux * d, from.y + uy * d)), far / (2 * bone))
    }

    fun solve(p: Pose, front: Boolean): Figure {
        val middle = p.hip + way(p.torso, TORSO / 2 * p.depth)
        val shoulder = middle + way(p.torso + p.curl, TORSO / 2 * p.depth)
        val head = shoulder + way(p.head ?: (p.torso + p.curl), HEAD + 5f)
        // Seen from the front the limbs start on each side of the body and bend outwards.
        fun side(at: Point, width: Float) = if (front) at + way(p.torso + 90 * (if (width < 0) 1 else -1), kotlin.math.abs(width)) else at
        fun arm(l: Limb, near: Boolean): Bone {
            val from = side(shoulder, if (near) 7f else -7f) + way(p.torso + p.curl, p.lift)
            fun hand(b: Bone) = p.wrist?.let { Bone(b.part, near, b.joints + (b.joints.last() + way(it, 6f)), b.stretch) } ?: b
            if (l is Limb.Bent) return hand(bent(Part.ARM, near, from, l, ARM))
            val to = when (l) { is Limb.Bent -> from; Limb.Rack -> from + way(p.torso + p.curl - 80, 4f); is Limb.At -> Point(l.x, l.y); is Limb.Dir -> from + way(l.angle, (2 * ARM - 0.1f) * l.reach); Limb.Head -> head + way((p.head ?: (p.torso + p.curl)) - 60, 5f) }
            // From the front, elbows point out and down, whether the hands are over or under the shoulders.
            val out = if (front) (if (near == (to.y <= from.y)) 1f else -1f) else -1f
            return hand(limb(Part.ARM, near, from, to, ARM, out))
        }
        fun leg(l: Limb, toe: Float, near: Boolean): Bone {
            val from = side(p.hip, if (near) 4.5f else -4.5f)
            val to = when (l) { is Limb.At -> Point(l.x, l.y); is Limb.Dir -> from + way(l.angle, LEG * l.reach); else -> head }
            val b = if (l is Limb.Bent) bent(Part.LEG, near, from, l, THIGH) else limb(Part.LEG, near, from, to, THIGH, if (front && !near) -1f else 1f)
            return Bone(b.part, near, b.joints + (b.joints.last() + way(toe, if (front) FOOT * 0.6f else FOOT)), b.stretch)
        }
        val spine = Bone(Part.TORSO, true, listOf(p.hip, middle, shoulder), 1f)
        return Figure(listOf(arm(p.hand2, false), leg(p.foot2, p.toe2, false), spine, leg(p.foot, p.toe, true), arm(p.hand, true)), head)
    }

    private fun bent(part: Part, near: Boolean, from: Point, l: Limb.Bent, bone: Float): Bone {
        val joint = from + way(l.upper, bone * l.upperLength)
        return Bone(part, near, listOf(from, joint, joint + way(l.lower, bone * l.lowerLength)), 1f)
    }

    private fun Figure.spot(s: Spot, near: Boolean): Point {
        val arm = bones.first { it.part == Part.ARM && it.near == near }.joints
        val leg = bones.first { it.part == Part.LEG && it.near == near }.joints
        return when (s) {
            Spot.HAND -> arm.last(); Spot.ELBOW -> arm[1]; Spot.SHOULDER -> arm[0]
            Spot.HIP -> leg[0]; Spot.KNEE -> leg[1]; Spot.FOOT -> leg[2]; Spot.TOE -> leg[3]
        }
    }

    /** Everything around the body, as simple shapes: what stands still first, then what moves with the body. */
    fun shapes(m: Move, pose: Pose, f: Figure): List<Shape> = m.props.map { p ->
        when (p) {
            is Prop.Wall -> Shape(listOf(Point(p.x, 0f), Point(p.x, 92f)), 2.5f)
            is Prop.Box -> Shape(listOf(Point(p.left, p.height / 2), Point(p.right, p.height / 2)), p.height)
            is Prop.Beam -> Shape(listOf(p.a, p.b), p.width)
            is Prop.Round -> Shape(listOf(p.at), 0f, p.radius)
        }
    } + m.gear.flatMap { g -> shape(g, m.front, pose, f) }

    private fun shape(g: Gear, front: Boolean, pose: Pose, f: Figure): List<Shape> {
        fun line(a: Point, b: Point, width: Float) = Shape(listOf(a, b), width, moves = true)
        fun disc(at: Point, r: Float) = Shape(listOf(at), 0f, r, moves = true)
        fun sides(one: Boolean) = if (one) listOf(true) else listOf(false, true)
        return when (g) {
            is Gear.Barbell -> {
                val a = f.spot(g.spot, false) + Point(0f, g.above)
                val b = f.spot(g.spot, true) + Point(0f, g.above)
                if (!front) listOf(disc(b, PLATE))
                else listOf(line(Point(a.x - 24, a.y), Point(b.x + 24, b.y), 1.8f), line(Point(a.x - 19, a.y - PLATE), Point(a.x - 19, a.y + PLATE), 4f), line(Point(b.x + 19, b.y - PLATE), Point(b.x + 19, b.y + PLATE), 4f))
            }
            is Gear.Dumbbell -> sides(g.one).flatMap { near ->
                val h = f.spot(Spot.HAND, near)
                listOf(line(h + Point(-5.5f, 0f), h + Point(5.5f, 0f), 2f), line(h + Point(-6f, -3.8f), h + Point(-6f, 3.8f), 3.8f), line(h + Point(6f, -3.8f), h + Point(6f, 3.8f), 3.8f))
            }
            is Gear.Kettlebell -> sides(g.one).flatMap { near ->
                val h = f.spot(Spot.HAND, near)
                val elbow = f.spot(Spot.ELBOW, near)
                val far = hypot(h.x - elbow.x, h.y - elbow.y).coerceAtLeast(1f)
                val ball = h + Point((h.x - elbow.x) / far * 7, (h.y - elbow.y) / far * 7)
                listOf(line(h, ball, 3f), disc(ball, 5f))
            }
            is Gear.Disc -> sides(g.one).map { disc(f.spot(Spot.HAND, it) + Point(0f, -g.below), g.radius) }
            is Gear.Cable -> listOf(line(g.from, f.spot(g.spot, true), 1.2f), disc(g.from, 2.5f)) +
                (g.far?.let { listOf(line(it, f.spot(g.spot, false), 1.2f), disc(it, 2.5f)) } ?: emptyList())
            is Gear.Lever -> sides(!g.both).flatMap { near -> f.spot(g.spot, near).let { listOf(line(g.pivot, it, 2.4f), disc(it, 3.6f)) } }
            is Gear.Pad -> listOf(disc(f.spot(g.spot, false), 4f), disc(f.spot(g.spot, true), 4f))
            is Gear.Plate -> sides(!g.both).map { near ->
                val at = f.spot(g.spot, near) + way(g.angle - 90, 3.5f)
                line(at + way(g.angle, -6f), at + way(g.angle, 13f), 3f)
            }
            Gear.BackPad -> (f.spot(Spot.HIP, true) + way(pose.torso + 90, 6f)).let { listOf(line(it + way(pose.torso, -4f), it + way(pose.torso, 34f), 4f)) }
            Gear.Rope -> {
                val a = f.spot(Spot.HAND, false)
                val b = f.spot(Spot.HAND, true)
                // The rope is a wide loop that reaches its highest or lowest point in the middle.
                listOf(Shape((0..12).map { i ->
                    val turn = PI * i / 12
                    Point(mix(a.x, b.x, i / 12f) - (cos(turn) * sin(turn) * 22).toFloat(), mix(a.y, b.y, i / 12f) + (pose.rope - a.y) * sin(turn).toFloat())
                }, 1.4f, moves = true))
            }
        }
    }

    private const val PLATE = 10.5f

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
    /** The short way around. */
    private fun turn(a: Float, b: Float, t: Float) = a + (((b - a) % 360 + 540) % 360 - 180) * t
    private fun mix(a: Limb, b: Limb, t: Float, at: (Limb, Boolean) -> Point): Limb {
        if (a == b) return a
        if (a is Limb.Dir && b is Limb.Dir) return Limb.Dir(turn(a.angle, b.angle, t), mix(a.reach, b.reach, t))
        if (a is Limb.Bent && b is Limb.Bent) return Limb.Bent(turn(a.upper, b.upper, t), turn(a.lower, b.lower, t), mix(a.upperLength, b.upperLength, t), mix(a.lowerLength, b.lowerLength, t))
        val from = at(a, true)
        val to = at(b, false)
        return Limb.At(mix(from.x, to.x, t), mix(from.y, to.y, t))
    }

    fun between(a: Pose, b: Pose, t: Float, front: Boolean): Pose {
        if (t <= 0f) return a
        if (t >= 1f) return b
        val from = solve(a, front)
        val to = solve(b, front)
        fun end(part: Part, near: Boolean) = { _: Limb, first: Boolean -> (if (first) from else to).bones.first { it.part == part && it.near == near }.joints[2] }
        return Pose(
            Point(mix(a.hip.x, b.hip.x, t), mix(a.hip.y, b.hip.y, t)), mix(a.torso, b.torso, t),
            mix(a.hand, b.hand, t, end(Part.ARM, true)), mix(a.foot, b.foot, t, end(Part.LEG, true)),
            mix(a.hand2, b.hand2, t, end(Part.ARM, false)), mix(a.foot2, b.foot2, t, end(Part.LEG, false)),
            mix(a.curl, b.curl, t), if (a.head == null && b.head == null) null else mix(a.head ?: (a.torso + a.curl), b.head ?: (b.torso + b.curl), t),
            turn(a.toe, b.toe, t), turn(a.toe2, b.toe2, t),
            mix(a.lift, b.lift, t), mix(a.depth, b.depth, t), a.wrist?.let { mix(it, b.wrist ?: it, t) }, mix(a.rope, b.rope, t),
        )
    }

    // ---- The exercises -------------------------------------------------------------------------------------------

    private fun at(x: Number, y: Number) = Limb.At(x.toFloat(), y.toFloat())
    private fun dir(a: Number, reach: Float = 1f) = Limb.Dir(a.toFloat(), reach)
    /** Arms along the body on the floor. */
    private val down = dir(-2)
    private fun pt(x: Number, y: Number) = Point(x.toFloat(), y.toFloat())

    /** Straight from ankle to shoulder at [angle]. */
    private fun line(ax: Number, ay: Number, angle: Number, hand: Limb, toe: Number = -62, hand2: Limb = hand): Pose =
        Pose(pt(ax, ay) + way(angle.toFloat(), LEG), angle.toFloat(), hand, at(ax, ay), hand2, toe = toe.toFloat())

    /** Straight from knee to shoulder, with the knees on the floor. */
    private fun kneeling(kx: Number, angle: Number, hand: Limb): Pose {
        val knee = pt(kx, 3)
        val ankle = knee + way(168f, SHIN)
        return Pose(knee + way(angle.toFloat(), THIGH), angle.toFloat(), hand, at(ankle.x, ankle.y), toe = -50f)
    }

    private val stand = Pose(pt(80, 50.5), 90f, at(82, 51.5), at(80, 3))
    private val squat = Pose(pt(66, 25), 55f, at(111, 50), at(80, 3))
    private val high = line(20, 10, 17, at(96, 3))
    private val low = line(20, 10, 3, at(96, 3))
    private val allFours = Pose(pt(60, 27), 10f, at(90, 3), at(36, 3), toe = 180f)
    /** On the back, knees bent, feet flat. */
    private val back = Pose(pt(80, 5), 180f, down, at(103, 3))
    private val flat = Pose(pt(80, 5), 180f, down, dir(0), toe = 60f)
    private val bridge = Pose(pt(77.4, 17.2), 204f, down, at(103, 3), head = 180f)
    private val tabletop = Pose(pt(80, 5), 180f, dir(90), at(104, 28), toe = 20f)

    private fun two(a: Pose, sayA: String, b: Pose, sayB: String, vararg props: Prop, down: Int = 1300, up: Int = 900, hold: Int = 450) =
        Move(listOf(Frame(a, sayA, up), Frame(b, sayB, down, hold)), props.toList())

    /** Everything that needs no equipment beyond a wall or a chair, by the name in the catalog. */
    private val source: Map<String, Move> = mapOf(
        "Push-Up" to two(high, "Push the floor away", low, "Lower your chest"),
        "Knee Push-Up" to two(kneeling(40, 33, at(90, 3)), "Push the floor away", kneeling(40, 11, at(90, 3)), "Lower your chest"),
        "Diamond Push-Up" to two(line(20, 10, 17, at(91, 3)), "Push up, elbows close", line(20, 10, 3, at(91, 3)), "Lower your chest to your hands"),
        "Incline Push-Up" to two(line(20, 10, 33, at(90, 25)), "Push away", line(20, 10, 18.5, at(90, 25)), "Lower your chest to the edge", Prop.Box(85f, 116f, 22f)),
        "Wall Push-Up" to two(line(50, 3, 77, at(95, 76), 0), "Push away", line(50, 3, 65, at(95, 76), 0), "Lean in towards the wall", Prop.Wall(98f)),
        "Pike Push-Up" to two(
            Pose(pt(57, 48), -38f, at(86, 3), at(30, 10), toe = -62f), "Push up, hips high",
            Pose(pt(61, 46), -52f, at(86, 3), at(30, 10), toe = -62f), "Lower your head between your hands",
        ),
        "Handstand Push-Up" to two(
            Pose(pt(80, 62), -90f, at(80, 3), dir(88), toe = 60f), "Push up", Pose(pt(80, 52), -90f, at(80, 3), dir(88), toe = 60f), "Lower your head slowly", Prop.Wall(88f),
        ),
        "Bench Dip" to two(
            Pose(pt(52, 25), 90f, at(47, 27), at(94, 3), toe = 40f), "Push up", Pose(pt(54, 11), 92f, at(47, 27), at(94, 3), toe = 40f), "Bend your elbows and sink", Prop.Box(16f, 48f, 24f),
        ),
        "Superman" to two(
            Pose(pt(66, 5), 0f, dir(0), dir(180), toe = 180f), "Lie flat, breathe in", Pose(pt(66, 5), 5f, dir(18), dir(169), curl = 16f, toe = 170f), "Lift arms, chest and legs", hold = 1200,
        ),
        "Bird Dog" to Move(listOf(
            Frame(allFours, "Flat back, tight stomach"), Frame(allFours.copy(hand = dir(8), foot2 = dir(178)), "Reach arm and opposite leg", 1100, 1000),
            Frame(allFours, "Back with control"), Frame(allFours.copy(hand2 = dir(8), foot = dir(178)), "Other side", 1100, 1000),
        )),
        "Cat Cow" to two(
            allFours.copy(torso = 36f, curl = -55f, head = -50f), "Breathe out, round your back", allFours.copy(torso = -16f, curl = 52f, head = 40f), "Breathe in, let it sink", down = 1800, up = 1800, hold = 600,
        ),
        "Bodyweight Squat" to two(stand, "Stand tall", squat, "Hips back and down"),
        "Chair Squat" to two(stand, "Stand up, push with your heels", Pose(pt(58, 27), 68f, at(97, 52), at(80, 3)), "Sit back until you touch the chair", Prop.Box(38f, 64f, 24f)),
        "Jump Squat" to Move(listOf(
            Frame(squat, "Land softly in a squat", 450, 500),
            Frame(Pose(pt(80, 68), 88f, at(74, 69), at(79, 21), toe = -60f), "Jump straight up", 380, 60),
        )),
        "Pistol Squat" to two(
            Pose(pt(80, 50.5), 90f, at(108, 72), at(80, 3), foot2 = at(104, 12), toe2 = 40f), "Stand up on one leg",
            Pose(pt(67, 20), 52f, at(114, 46), at(80, 3), foot2 = at(113, 13), toe2 = 60f), "Sit down slowly, other leg straight", down = 1700, up = 1200,
        ),
        "Wall Sit" to two(
            Pose(pt(59, 44), 90f, at(68, 47), at(82, 3)), "Back against the wall", Pose(pt(59, 27), 90f, at(70, 31), at(82, 3)), "Slide down and hold", Prop.Wall(53f), hold = 2500,
        ),
        "Sissy Squat" to two(
            Pose(pt(70, 50.5), 90f, at(97, 72), at(70, 3)), "Stand tall", Pose(pt(76, 43), 121f, at(88, 62), at(71.6, 9.5), toe = -52f), "Knees forward, body in one line", down = 1700,
        ),
        "Bodyweight Lunge" to two(
            Pose(pt(52, 50.5), 90f, at(56, 51), at(52, 3)), "Push back to standing", Pose(pt(78, 27), 88f, at(81, 28), at(98, 3), foot2 = at(52, 10), toe2 = -62f), "Step forward and sink", down = 1200,
        ),
        "Bodyweight Reverse Lunge" to two(
            Pose(pt(98, 50.5), 90f, at(102, 51), at(98, 3)), "Back to standing", Pose(pt(78, 27), 88f, at(81, 28), at(98, 3), foot2 = at(52, 10), toe2 = -62f), "Step back and sink", down = 1200,
        ),
        "Side Lunge" to Move(listOf(
            Frame(Pose(pt(70, 50), 90f, at(72, 62), at(77, 3), hand2 = at(68, 62), foot2 = at(63, 3), toe = -20f, toe2 = 200f), "Push back to standing"),
            Frame(Pose(pt(107, 27), 84f, at(112, 42), at(122, 3), hand2 = at(108, 42), foot2 = at(63, 3), toe = -20f, toe2 = 200f), "Step out, sit over that foot", 1200, 450),
        ), front = true),
        "Sliding Leg Curl" to two(
            bridge, "Pull your heels in", Pose(pt(78.6, 13), 195.5f, down, at(125, 4), head = 180f, toe = 70f), "Slide your feet out, hips up", down = 1700,
        ),
        "Glute Bridge" to two(back, "Lower with control", bridge, "Push your hips up, squeeze", hold = 900, down = 900),
        "Single Leg Glute Bridge" to two(back.copy(foot2 = dir(26), toe2 = 60f), "Lower with control", bridge.copy(foot2 = dir(24), toe2 = 60f), "Push up with one leg", hold = 900, down = 900),
        "Donkey Kick" to two(allFours.copy(foot2 = dir(225, 0.7085f)), "Knee back under your hip", allFours.copy(foot2 = dir(135, 0.7085f), toe2 = 90f), "Push your heel to the ceiling", hold = 600, down = 900),
        "Bodyweight Calf Raise" to two(
            stand, "Lower slowly", stand.copy(hip = pt(82.9, 56.6), hand = at(85, 57.6), hand2 = at(85, 57.6), foot = at(82.9, 9.1), foot2 = at(82.9, 9.1), toe = -50f, toe2 = -50f), "Up on your toes", hold = 800, down = 900,
        ),
        "Tibialis Raise" to two(
            Pose(pt(60, 49), 90f, at(62, 50), at(72, 3)), "Lower slowly", Pose(pt(60, 49), 90f, at(62, 50), at(72, 3), toe = 42f), "Pull your toes up", Prop.Wall(54f), hold = 600, down = 700,
        ),
        "Plank" to two(kneeling(46, 16.2, at(112, 3)), "Elbows under your shoulders", line(20, 10, 5.9, at(112, 3)), "Lift your knees and hold", hold = 2600, down = 900),
        "Side Plank" to two(
            Pose(pt(67.7, 8), 19.5f, at(110, 3), at(20, 4), hand2 = at(74, 15), toe = 40f), "Elbow under your shoulder", Pose(pt(67.2, 12), 9.6f, at(111, 3), at(20, 4), hand2 = dir(88), toe = 40f), "Lift your hips and hold", hold = 2600,
        ),
        "Shoulder Tap" to Move(listOf(
            Frame(high, "Feet wide, hips still", 500, 200), Frame(high.copy(hand = at(93, 27)), "Tap the opposite shoulder", 500, 300),
            Frame(high, "Hand down", 500, 200), Frame(high.copy(hand2 = at(93, 27)), "Other side", 500, 300),
        )),
        "Mountain Climber" to Move(listOf(
            Frame(high.copy(foot2 = at(58, 10)), "Knee to your chest", 350, 90), Frame(high.copy(foot = at(58, 10)), "Switch legs, hips low", 350, 90),
        )),
        "Hollow Hold" to two(
            Pose(pt(80, 5), 180f, dir(180), dir(0), toe = 20f), "Lie flat, lower back down", Pose(pt(80, 5), 176f, dir(158), dir(16), curl = -20f, toe = 16f), "Lift shoulders and legs, hold", hold = 2400,
        ),
        "L-Sit" to two(
            Pose(pt(60, 5), 90f, at(61, 16), dir(0), toe = 70f), "Hands beside your hips", Pose(pt(60, 16), 90f, at(61, 16.5), dir(2), toe = 40f), "Push down, lift hips and legs", Prop.Box(50f, 70f, 13f), hold = 2000,
        ),
        "Crunch" to two(back.copy(hand = Limb.Head, hand2 = Limb.Head), "Lower slowly", back.copy(hand = Limb.Head, hand2 = Limb.Head, curl = -42f), "Curl your shoulders up", down = 900, hold = 500),
        "Sit-Up" to two(back.copy(hand = Limb.Head, hand2 = Limb.Head), "Roll down slowly", back.copy(hand = Limb.Head, hand2 = Limb.Head, torso = 88f, curl = -14f), "Sit all the way up", down = 1200, up = 1500),
        "Reverse Crunch" to two(
            tabletop.copy(hand = down, hand2 = down), "Lower with control",
            Pose(pt(78.6, 14), 198f, down, at(85, 48), head = 180f, toe = 40f), "Curl your hips off the floor", down = 900, up = 1300,
        ),
        "Lying Leg Raise" to two(flat.copy(foot = dir(5), foot2 = dir(5)), "Lower almost to the floor", flat.copy(foot = dir(86), foot2 = dir(86), toe = 120f, toe2 = 120f), "Lift straight legs", down = 1100, up = 1700),
        "Flutter Kicks" to Move(listOf(
            Frame(flat.copy(foot = dir(8), foot2 = dir(27), curl = -22f, toe = 15f, hand = dir(-12), hand2 = dir(-12)), "Small, quick kicks", 280, 30), Frame(flat.copy(foot = dir(27), foot2 = dir(8), curl = -22f, toe = 15f, hand = dir(-12), hand2 = dir(-12)), "Lower back stays down", 280, 30),
        )),
        "Russian Twist" to Move(listOf(
            Frame(Pose(pt(76, 5), 124f, at(86, 32), at(108, 12), toe = 30f), "Lean back, chest up", 600, 100),
            Frame(Pose(pt(76, 5), 124f, at(74, 6), at(108, 12), toe = 30f), "Turn and touch beside your hip", 600, 250),
            Frame(Pose(pt(76, 5), 124f, at(86, 32), at(108, 12), toe = 30f), "Through the middle", 600, 100),
            Frame(Pose(pt(76, 5), 124f, at(77, 8), at(108, 12), toe = 30f), "Then the other side", 600, 250),
        )),
        "Bicycle Crunch" to Move(listOf(
            Frame(back.copy(hand = Limb.Head, hand2 = Limb.Head, curl = -42f, foot = at(98, 22), foot2 = dir(12), toe = 20f), "Elbow towards opposite knee", 800, 250),
            Frame(back.copy(hand = Limb.Head, hand2 = Limb.Head, curl = -42f, foot = dir(12), foot2 = at(98, 22), toe = 20f), "Slowly switch sides", 800, 250),
        )),
        "V-Up" to two(
            Pose(pt(80, 5), 180f, dir(180), dir(3), toe = 20f), "Lower with control", Pose(pt(80, 5), 122f, dir(28), dir(56), toe = 60f), "Hands to your feet", down = 1000, up = 1300,
        ),
        "Dead Bug" to Move(listOf(
            Frame(tabletop, "Lower back pressed down"), Frame(tabletop.copy(foot = dir(9), hand2 = dir(168)), "Lower opposite arm and leg", 1300, 300),
            Frame(tabletop, "Back to the start"), Frame(tabletop.copy(foot2 = dir(9), hand = dir(168)), "Other side", 1300, 300),
        )),
        "High Knees" to Move(listOf(
            Frame(Pose(pt(80, 52), 88f, at(72, 60), at(102, 29), hand2 = at(102, 74), foot2 = at(80, 5), toe = -20f, toe2 = -10f), "Knee up to your hip", 300, 60),
            Frame(Pose(pt(80, 52), 88f, at(102, 74), at(80, 5), hand2 = at(72, 60), foot2 = at(102, 29), toe = -10f, toe2 = -20f), "Switch quickly, stay on your toes", 300, 60),
        )),
        "Jumping Jack" to Move(listOf(
            Frame(Pose(pt(80, 51), 90f, dir(-80), at(84, 3), hand2 = dir(260), foot2 = at(76, 3), toe = -20f, toe2 = 200f), "Feet together", 380, 80),
            Frame(Pose(pt(80, 46), 90f, dir(62), at(102, 3), hand2 = dir(118), foot2 = at(58, 3), toe = -20f, toe2 = 200f), "Jump out, arms up", 380, 80),
        ), front = true),
        "Burpee" to Move(listOf(
            Frame(stand, "Stand tall", 500, 200),
            Frame(Pose(pt(66, 23), 20f, at(97, 3), at(76, 9.5), toe = -52f), "Hands on the floor", 700, 100),
            Frame(line(22, 10, 17, at(98, 3)), "Jump back to a plank", 450, 250),
            Frame(Pose(pt(66, 23), 20f, at(97, 3), at(76, 9.5), toe = -52f), "Jump your feet in", 450, 100),
            Frame(Pose(pt(80, 66), 90f, dir(82), at(79, 19), toe = -60f), "Jump up, arms high", 550, 60),
        )),
    )

    /** Exercises to do at home, without equipment. */
    val home: Set<String> = source.keys.map(Catalog::slug).toSet()
    val all: Map<String, Move> = (source + GearMoves.source).mapKeys { Catalog.slug(it.key) }
}
