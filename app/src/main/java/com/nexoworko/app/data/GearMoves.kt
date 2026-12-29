package com.nexoworko.app.data

import com.nexoworko.app.data.Gear.Barbell
import com.nexoworko.app.data.Gear.Cable
import com.nexoworko.app.data.Gear.Dumbbell
import com.nexoworko.app.data.Gear.Kettlebell
import com.nexoworko.app.data.Gear.Lever
import com.nexoworko.app.data.Moves.plus
import com.nexoworko.app.data.Moves.way
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The movements of the exercises that need equipment. Built from the same figures as the ones at home. */
internal object GearMoves {
    private fun at(x: Number, y: Number) = Limb.At(x.toFloat(), y.toFloat())
    private fun dir(a: Number) = Limb.Dir(a.toFloat())
    private fun bent(upper: Number, lower: Number, a: Number = 1, b: Number = 1) = Limb.Bent(upper.toFloat(), lower.toFloat(), a.toFloat(), b.toFloat())
    private fun pt(x: Number, y: Number) = Point(x.toFloat(), y.toFloat())
    private fun beam(x1: Number, y1: Number, x2: Number, y2: Number, width: Number = 3) = Prop.Beam(pt(x1, y1), pt(x2, y2), width.toFloat())
    private fun cable(x: Number, y: Number, spot: Spot = Spot.HAND) = Cable(pt(x, y), spot)
    private fun lever(x: Number, y: Number, spot: Spot = Spot.HAND, both: Boolean = false) = Lever(pt(x, y), spot, both)

    private fun two(a: Pose, sayA: String, b: Pose, sayB: String, gear: List<Gear> = emptyList(), props: List<Prop> = emptyList(), front: Boolean = false, floor: Boolean = true, down: Int = 1300, up: Int = 900, hold: Int = 450) =
        Move(listOf(Frame(a, sayA, up), Frame(b, sayB, down, hold)), props, front, gear, floor)

    // Seen from the front, both sides do the same.
    private fun mirror(l: Limb, x: Float): Limb = when (l) {
        is Limb.At -> Limb.At(2 * x - l.x, l.y)
        is Limb.Dir -> Limb.Dir(180 - l.angle, l.reach)
        is Limb.Bent -> Limb.Bent(180 - l.upper, 180 - l.lower, l.upperLength, l.lowerLength)
        else -> l
    }
    private fun front(y: Number, arm: Limb, leg: Limb = at(88, 3), depth: Number = 1, lift: Number = 0, rope: Number = 0) =
        Pose(pt(80, y), 90f, arm, leg, mirror(arm, 80f), mirror(leg, 80f), toe = -20f, toe2 = 200f, depth = depth.toFloat(), lift = lift.toFloat(), rope = rope.toFloat())
    private val seatedLegs = bent(-20, -90, 0.35, 1)
    private fun sitFront(arm: Limb, leg: Limb = seatedLegs) = front(30, arm, leg)
    private val seatFront = listOf(beam(80, 30, 80, 66, 15), beam(70, 24, 90, 24, 5), beam(80, 0, 80, 22, 4))

    /** A pad along the back, as long as the back. */
    private fun pad(hip: Point, torso: Number, length: Number = 34): Prop =
        (hip + way(torso.toFloat() + 90, 6f)).let { Prop.Beam(it + way(torso.toFloat(), -2f), it + way(torso.toFloat(), length.toFloat()), 4f) }

    private val stand = Pose(pt(80, 50.5), 90f, at(82, 51.5), at(80, 3))
    private fun standing(arm: Limb, torso: Number = 90, x: Number = 80) = Pose(pt(x, 50.5), torso.toFloat(), arm, at(80, 3))

    // ---- Lying on a bench ------------------------------------------------------------------------------------------
    private fun lie(arm: Limb) = Pose(pt(80, 24), 180f, arm, at(100, 3))
    private val flat = listOf(beam(40, 17, 88, 17, 4), beam(46, 0, 46, 15), beam(82, 0, 82, 15))
    private fun incline(arm: Limb) = Pose(pt(80, 22), 145f, arm, at(103, 3))
    private val inclined = listOf(pad(pt(80, 22), 145), beam(74, 16, 92, 16, 4), beam(80, 0, 80, 14), beam(58, 0, 58, 26))
    private fun decline(arm: Limb) = Pose(pt(80, 32), 195f, arm, at(106, 16), toe = 10f)
    private val declined = listOf(pad(pt(80, 32), 195), beam(84, 26, 96, 21, 4), beam(84, 0, 84, 22), beam(54, 0, 54, 14))
    /** Lying, seen from above. */
    private fun above(arm: Limb) = front(46, arm, bent(-78, -90, 1, 0.1))
    private val benchAbove = listOf(beam(80, 42, 80, 92, 17))

    // ---- Sitting ---------------------------------------------------------------------------------------------------
    private val seatHip = pt(60, 24)
    private fun sit(arm: Limb, torso: Number = 95) = Pose(seatHip, torso.toFloat(), arm, at(84, 3))
    private val seat = listOf(beam(55, 17, 74, 17, 4), beam(62, 0, 62, 15))
    private val chair = seat + pad(seatHip, 95)

    private val chest = mapOf(
        "Bench Press" to two(lie(at(50, 53)), "Push up until your arms are straight", lie(at(56, 30)), "Lower to the middle of your chest", listOf(Barbell()), flat),
        "Incline Bench Press" to two(incline(at(56, 68)), "Push straight up", incline(at(63, 46)), "Lower to your upper chest", listOf(Barbell()), inclined),
        "Decline Bench Press" to two(decline(at(51, 53)), "Push up", decline(at(61, 33)), "Lower to your lower chest", listOf(Barbell()), declined),
        "Dumbbell Bench Press" to two(lie(at(50, 53)), "Push up and slightly together", lie(at(54, 29)), "Lower beside your chest", listOf(Dumbbell()), flat),
        "Incline Dumbbell Press" to two(incline(at(56, 68)), "Push up until they almost meet", incline(at(62, 45)), "Lower beside your upper chest", listOf(Dumbbell()), inclined),
        "Decline Dumbbell Press" to two(decline(at(51, 53)), "Push up and slightly together", decline(at(59, 32)), "Lower beside your lower chest", listOf(Dumbbell()), declined),
        "Dumbbell Fly" to two(above(bent(6, 6, 0.3, -0.55)), "Bring them together, hug a tree", above(bent(-4, 6)), "Open wide until you feel a stretch", listOf(Dumbbell()), benchAbove, front = true, floor = false),
        "Incline Dumbbell Fly" to two(above(bent(24, 20, 0.35, -0.55)), "Together over your upper chest", above(bent(8, 20)), "Open wide, elbows slightly bent", listOf(Dumbbell()), benchAbove, front = true, floor = false),
        "Chest Press Machine" to two(sit(at(68, 47)), "Return slowly", sit(at(86, 50)), "Push until your arms are straight", listOf(lever(104, 6)), chair, down = 900, up = 1300),
        "Incline Chest Press Machine" to two(sit(at(68, 53)), "Return slowly", sit(at(80, 71)), "Push up and forward", listOf(lever(104, 14)), chair, down = 900, up = 1300),
        "Pec Deck" to two(sitFront(bent(0, 90)), "Open slowly to a light stretch", sitFront(bent(0, 90, 0.05, 1)), "Bring your arms together, squeeze", listOf(Gear.Pad(Spot.ELBOW)), seatFront, front = true, down = 1000, up = 1300),
        "Cable Crossover" to two(front(50.5, bent(0, 22)), "Return slowly to a stretch", front(50.5, bent(-65, -140, 0.9, 0.8)), "Hands down and together", listOf(Cable(pt(138, 104), far = pt(22, 104))), front = true, down = 1000, up = 1300),
        "Low Cable Fly" to two(front(50.5, bent(-55, -30)), "Lower slowly along the same arc", front(50.5, bent(-20, -35, 0.5, -0.85)), "Hands up and together", listOf(Cable(pt(138, 5), far = pt(22, 5))), front = true, down = 1000, up = 1300),
        "Smith Machine Bench Press" to two(lie(at(54, 53)), "Push straight up", lie(at(54, 30)), "Lower to the middle of your chest", listOf(Barbell()), flat + beam(54, 0, 54, 78, 1.5)),
        "Chest Dip" to two(
            Pose(pt(71, 48.5), 72f, at(80, 48), bent(-80, -165)), "Push up, keep the lean", Pose(pt(69, 36), 52f, at(80, 48), bent(-70, -170)), "Lean forward and sink", props = listOf(beam(68, 46, 100, 46, 2.5), beam(99, 0, 99, 46)),
        ),
        "Dumbbell Pullover" to two(lie(dir(88)), "Pull it back over your chest", lie(dir(162)), "Lower behind your head", listOf(Dumbbell(true)), flat, down = 1600),
        "Close Neutral Press" to two(lie(at(50, 53)), "Push up, keep squeezing them", lie(at(57, 31)), "Lower with the dumbbells together", listOf(Dumbbell(true)), flat),
    )

    // ---- Bent over and pulling ---------------------------------------------------------------------------------------
    private val lifted = Pose(pt(78, 50.5), 90f, at(82, 51.5), at(78, 3))
    private val floorPull = Pose(pt(57, 29), 23f, at(83, 11.5), at(78, 3))
    private fun hinge(arm: Limb, torso: Number = 22) = Pose(pt(58, 44), torso.toFloat(), arm, at(74, 3))
    private fun hang(y: Number, arm: Limb = at(100, 104)) = front(y, arm, bent(-86, -90, 1, 0.55))
    private val highBar = listOf(beam(46, 104, 114, 104, 2.5))
    private fun prone(arm: Limb) = Pose(pt(50, 31), 40f, arm, at(34, 4), toe = -30f)
    private val proneBench = (pt(50, 31) + way(-50f, 6f)).let { listOf(Prop.Beam(it + way(40f, -3f), it + way(40f, 36f), 4f), beam(66, 0, 66, 32)) }

    private val back = mapOf(
        "Deadlift" to two(floorPull, "Flat back, bar close to your legs", lifted, "Push the floor away, stand tall", listOf(Barbell()), down = 1200, up = 1300),
        "Rack Pull" to two(Pose(pt(61, 41), 45f, at(83, 33), at(78, 3)), "Start at your knees, flat back", lifted, "Drive your hips forward", listOf(Barbell()), listOf(beam(84, 0, 84, 21, 4)), down = 1000),
        "Barbell Row" to two(hinge(at(86, 26)), "Lower slowly to straight arms", hinge(at(74, 44)), "Pull to your lower ribs", listOf(Barbell()), down = 900, up = 1300),
        "T-Bar Row" to two(hinge(at(86, 26)), "Lower slowly to a stretch", hinge(at(76, 44)), "Pull to your chest", listOf(lever(16, 3), Barbell()), down = 900, up = 1300),
        "Dumbbell Row" to two(
            Pose(pt(58, 41), 10f, at(88, 18), at(62, 3), at(94, 19), at(38, 20), toe2 = 200f), "Lower until your arm is straight",
            Pose(pt(58, 41), 10f, at(74, 42), at(62, 3), at(94, 19), at(38, 20), toe2 = 200f), "Pull towards your hip", listOf(Dumbbell(true)), listOf(beam(32, 14, 102, 14, 4), beam(40, 0, 40, 12), beam(94, 0, 94, 12)), down = 900, up = 1300,
        ),
        "Chest Supported Row" to two(prone(at(74, 21)), "Lower slowly", prone(at(61, 41)), "Elbows back towards your hips", listOf(Dumbbell()), proneBench, down = 900, up = 1300),
        "Seated Cable Row" to two(
            Pose(pt(50, 16), 82f, at(82, 38), at(94, 15), toe = 80f), "Let your arms stretch out", Pose(pt(50, 16), 94f, at(59, 30), at(94, 15), toe = 80f), "Pull to your stomach, chest up",
            listOf(cable(122, 32)), listOf(beam(36, 9, 66, 9, 4), beam(50, 0, 50, 7), beam(100, 6, 100, 28, 3)), down = 900, up = 1300,
        ),
        "Machine Row" to two(sit(at(86, 50), 90), "Return slowly to straight arms", sit(at(66, 41), 90), "Pull your elbows back", listOf(lever(106, 6)), seat + beam(70, 36, 70, 54, 4) + beam(70, 16, 70, 36, 2), down = 900, up = 1300),
        "Lat Pulldown" to two(sit(at(67, 82), 92), "Let it up slowly", sit(at(70, 57), 102), "Pull to your upper chest", listOf(cable(70, 108)), seat + beam(68, 33, 82, 33, 5), down = 900, up = 1300),
        "Close Grip Lat Pulldown" to two(sit(at(66, 82), 92), "Return to a full stretch", sit(at(66, 49), 102), "Elbows close, pull to your chest", listOf(cable(70, 108)), seat + beam(68, 33, 82, 33, 5), down = 900, up = 1300),
        "Straight Arm Pulldown" to two(standing(dir(28), 75, 72), "Return slowly to eye height", standing(dir(-78), 75, 72), "Push down to your thighs", listOf(cable(130, 104)), down = 900, up = 1300),
        "Pull-Up" to two(hang(47), "Lower to straight arms", hang(66), "Pull your chest towards the bar", props = highBar, front = true, down = 1100, up = 1400),
        "Chin-Up" to two(
            Pose(pt(80, 46), 90f, at(80, 105), bent(-85, -140)), "Lower to straight arms", Pose(pt(72, 65), 94f, at(80, 105), bent(-75, -150)), "Pull your chin over the bar", props = listOf(Prop.Round(pt(80, 105), 2.5f)), down = 1100, up = 1400,
        ),
        "Assisted Pull-Up" to two(
            Pose(pt(80, 46), 90f, at(80, 105), bent(-90, 180)), "Lower to straight arms", Pose(pt(74, 65), 92f, at(80, 105), bent(-84, 180)), "Pull up, the pad helps you", listOf(lever(112, 14, Spot.KNEE)), listOf(Prop.Round(pt(80, 105), 2.5f), beam(112, 0, 112, 105, 3)), down = 1100, up = 1400,
        ),
        "Inverted Row" to two(rowing(13.5f), "Lower slowly, body straight", rowing(28f), "Pull your chest to the bar", props = listOf(Prop.Round(pt(75, 50), 2.5f), beam(75, 0, 75, 50, 2)), down = 1000, up = 1300),
        "Back Extension" to two(
            Pose(pt(70, 50), 35f, Limb.Head, dir(215), toe = -60f), "Up until your body is straight", Pose(pt(70, 50), -48f, Limb.Head, dir(215), toe = -60f), "Lower with a flat back", props = listOf(beam(56, 34, 68, 43, 6), beam(62, 0, 62, 36), beam(24, 14, 34, 8, 4), beam(26, 0, 26, 12)), down = 1500, up = 1200,
        ),
        "Good Morning" to two(Pose(pt(78, 50.5), 90f, Limb.Rack, at(78, 3)), "Drive your hips forward", Pose(pt(62, 47), 20f, Limb.Rack, at(78, 3)), "Hips back, flat back", listOf(Barbell(Spot.SHOULDER)), down = 1500),
        "Barbell Shrug" to two(front(50.5, at(93, 52)), "Lower slowly", front(50.5, at(93, 57), lift = 5), "Shoulders up to your ears", listOf(Barbell()), front = true, down = 700, hold = 900),
        "Dumbbell Shrug" to two(front(50.5, at(96, 53)), "Lower slowly", front(50.5, at(96, 58), lift = 5), "Shoulders straight up", listOf(Dumbbell()), front = true, down = 700, hold = 900),
        "Trap Bar Deadlift" to two(Pose(pt(58, 26), 30f, at(81, 11.8), at(78, 3)), "Hips down, chest up", lifted.copy(hand = at(79, 51), hand2 = at(79, 51)), "Push the floor away", listOf(Barbell()), down = 1200, up = 1300),
    )

    /** Under a bar, straight from the heels to the shoulders. */
    private fun rowing(angle: Float): Pose = Pose(pt(140, 4) + way(180 - angle, 47.8f), 180 - angle, at(75, 50), at(140, 4), toe = 80f)

    private val rackBar = bent(10, 178, 1, 0.62)
    private val seatBehind = chair
    private val shoulders = mapOf(
        "Overhead Press" to two(standing(at(88, 83)), "Lower to your collarbone", standing(at(82, 110)), "Press straight up", listOf(Barbell()), down = 1000, up = 1200),
        "Push Press" to Move(listOf(
            Frame(standing(at(88, 83)), "Bar on your shoulders", 1100), Frame(Pose(pt(75, 43), 88f, at(84, 75), at(80, 3)), "Dip a little in your knees", 500, 100), Frame(standing(at(82, 110)), "Drive up and press", 500, 500),
        ), gear = listOf(Barbell())),
        "Dumbbell Shoulder Press" to two(sitFront(at(101, 66)), "Lower to your ears", sitFront(at(90, 89)), "Press up", listOf(Dumbbell()), seatFront, front = true, down = 1000, up = 1200),
        "Arnold Press" to Move(listOf(
            Frame(sitFront(bent(-75, 95, 0.6, 1)), "Palms towards you", 1100), Frame(sitFront(at(101, 67)), "Open your elbows, turn your palms", 700, 50), Frame(sitFront(at(90, 89)), "Press up", 700), Frame(sitFront(at(101, 67)), "Same way down", 800, 50),
        ), seatFront, true, listOf(Dumbbell())),
        "Shoulder Press Machine" to two(sit(at(68, 58)), "Lower slowly to your ears", sit(at(64, 82)), "Press up, back on the pad", listOf(lever(28, 66)), seatBehind, down = 1000, up = 1200),
        "Smith Machine Shoulder Press" to two(sit(at(67, 60)), "Lower to your chin", sit(at(67, 81)), "Press up", listOf(Barbell()), seatBehind + beam(67, 0, 67, 104, 1.5), down = 1000, up = 1200),
        "Lateral Raise" to two(front(50.5, bent(-86, -78)), "Lower slowly", front(50.5, bent(0, -6)), "Lift to shoulder height", listOf(Dumbbell()), front = true, down = 1000, up = 1300),
        "Cable Lateral Raise" to two(
            front(50.5, bent(-95, -115)).copy(hand2 = bent(235, -60)), "Lower slowly against the pull", front(50.5, bent(0, -6)).copy(hand2 = bent(235, -60)), "Lift to shoulder height", listOf(cable(28, 5)), front = true, down = 1000, up = 1300,
        ),
        "Lateral Raise Machine" to two(sitFront(bent(-80, 0, 1, 0.3)), "Lower slowly", sitFront(bent(0, 0, 1, 0.3)), "Lift your elbows out", listOf(Gear.Pad(Spot.ELBOW)), seatFront, front = true, down = 1000, up = 1300),
        "Front Raise" to two(standing(dir(-82)), "Lower slowly", standing(dir(2)), "Lift to shoulder height", listOf(Dumbbell()), down = 1000, up = 1300),
        "Rear Delt Fly" to two(front(48, bent(-88, -92), depth = 0.45), "Lean forward, flat back", front(48, bent(4, -8), depth = 0.45), "Lift out to the sides", listOf(Dumbbell()), front = true, down = 1000, up = 1300),
        "Reverse Pec Deck" to two(sitFront(bent(0, 0, 0.1, 0.15)), "Return slowly", sitFront(bent(0, 0)), "Pull your arms back in an arc", listOf(Gear.Disc(3f, one = false)), seatFront, front = true, down = 1000, up = 1300),
        "Face Pull" to two(standing(bent(0, 4), 92), "Return slowly", standing(bent(10, 40, 0.15, 0.6), 94), "Pull to your face, elbows high", listOf(cable(132, 88)), down = 900, up = 1300),
        "Upright Row" to two(front(50.5, bent(-80, -98)), "Lower slowly", front(50.5, bent(8, -140)), "Elbows up to shoulder height", listOf(Barbell()), front = true, down = 1000, up = 1300),
        "Landmine Press" to two(standing(at(90, 80)).copy(hand2 = at(82, 51.5)), "Lower to your shoulder", standing(at(104, 97), 86).copy(hand2 = at(82, 51.5)), "Press up and forward", listOf(lever(146, 3), Gear.Disc(7f)), down = 1000, up = 1200),
        "Cable External Rotation" to two(
            front(50.5, bent(-88, 0, 1, -0.75)).copy(hand2 = bent(262, -88)), "Return slowly", front(50.5, bent(-88, 0, 1, 0.95)).copy(hand2 = bent(262, -88)), "Turn your forearm out, elbow still", listOf(cable(24, 65.5)), front = true, down = 1200, up = 1400,
        ),
    )

    private val curlDown = bent(-92, -80)
    private val curlUp = bent(-84, 58)
    private fun curl(vararg gear: Gear, up: String = "Curl up, elbows still", props: List<Prop> = emptyList()) =
        two(standing(curlDown), "Lower slowly to straight arms", standing(curlUp), up, gear.toList(), props, down = 900, up = 1400)
    private fun preach(fore: Number) = Pose(pt(55, 26), 75f, bent(-45, fore), at(80, 3))
    private val preacher = listOf(beam(64, 47, 78, 33, 5), beam(74, 0, 74, 34), beam(46, 19, 66, 19, 4), beam(55, 0, 55, 17))

    private val biceps = mapOf(
        "Barbell Curl" to curl(Barbell()),
        "EZ Bar Curl" to curl(Gear.Disc(7.5f), up = "Curl up to your chest"),
        "Dumbbell Curl" to Move(listOf(
            Frame(standing(curlDown), "Lower slowly", 1300), Frame(standing(curlDown).copy(hand = curlUp), "Curl up, turn your palm", 900), Frame(standing(curlDown), "Lower slowly", 1300), Frame(standing(curlDown).copy(hand2 = curlUp), "Then the other arm", 900),
        ), gear = listOf(Dumbbell())),
        "Hammer Curl" to curl(Dumbbell(), up = "Curl up, palms facing each other"),
        "Incline Dumbbell Curl" to two(
            Pose(pt(74, 24), 122f, bent(-92, -85), at(98, 3)), "Lower to a full stretch", Pose(pt(74, 24), 122f, bent(-90, 60), at(98, 3)), "Curl up, upper arms still", listOf(Dumbbell()),
            listOf(pad(pt(74, 24), 122), beam(68, 18, 88, 18, 4), beam(76, 0, 76, 16), beam(56, 0, 56, 36)), down = 900, up = 1400,
        ),
        "Concentration Curl" to two(
            Pose(pt(54, 24), 48f, bent(-92, -85), at(84, 3), at(82, 27)), "Lower to a straight arm", Pose(pt(54, 24), 48f, bent(-92, 80), at(84, 3), at(82, 27)), "Curl towards your shoulder", listOf(Dumbbell(true)), listOf(beam(36, 17, 66, 17, 4), beam(40, 0, 40, 15), beam(62, 0, 62, 15)), down = 900, up = 1400,
        ),
        "Preacher Curl" to two(preach(-38), "Lower to almost straight arms", preach(88), "Curl up, arms on the pad", listOf(Barbell()), preacher, down = 900, up = 1500),
        "Preacher Curl Machine" to two(preach(-38), "Lower slowly", preach(88), "Curl up and squeeze", listOf(lever(73.4, 44.4)), preacher, down = 900, up = 1500),
        "Cable Curl" to curl(cable(116, 4)),
        "Rope Hammer Curl" to curl(cable(116, 4), up = "Curl up, palms facing each other"),
        "Bayesian Curl" to two(standing(bent(-112, -106), 86, 78), "Let your arm stretch back", standing(bent(-100, 40), 86, 78), "Curl forward, elbow still", listOf(cable(24, 5)), down = 900, up = 1500),
        "Spider Curl" to two(prone(bent(-90, -88)), "Lower slowly", prone(bent(-88, 62)), "Curl up, upper arms still", listOf(Dumbbell()), proneBench, down = 900, up = 1400),
        "Zottman Curl" to Move(listOf(
            Frame(standing(curlDown), "Palms up", 1500), Frame(standing(curlUp), "Curl up", 900, 150), Frame(standing(curlUp), "Turn your palms down", 300, 500),
        ), gear = listOf(Dumbbell())),
    )

    private val dipBars = listOf(beam(64, 46, 98, 46, 2.5), beam(97, 0, 97, 46))
    private val triceps = mapOf(
        "Triceps Pushdown" to two(standing(bent(-94, 28), 85, 76), "Let it up slowly", standing(bent(-92, -80), 85, 76), "Push down to straight arms", listOf(cable(98, 106)), down = 900, up = 1200),
        "Rope Pushdown" to two(standing(bent(-94, 28), 85, 76), "Let it up slowly", standing(bent(-94, -92), 85, 76), "Push down and spread the rope", listOf(cable(98, 106)), down = 900, up = 1200),
        "Overhead Triceps Extension" to two(standing(bent(84, 88)), "Straighten your arms", standing(bent(88, 222)), "Lower behind your head", listOf(Dumbbell(true))),
        "Cable Overhead Triceps Extension" to two(standing(bent(48, 195), 76, 74), "Bend slowly to a stretch", standing(bent(42, 38), 76, 74), "Stretch your arms forward and up", listOf(cable(24, 70)), down = 900, up = 1300),
        "Skull Crusher" to two(lie(bent(97, 95)), "Straighten your arms", lie(bent(97, 196)), "Bend only your elbows", listOf(Gear.Disc(7.5f)), flat),
        "Close Grip Bench Press" to two(lie(at(50, 53)), "Push up", lie(at(62, 31)), "Lower with your elbows close", listOf(Barbell()), flat),
        "Triceps Dip" to two(Pose(pt(78, 47.5), 88f, at(80, 48), bent(-85, -165)), "Push up to straight arms", Pose(pt(79, 33), 84f, at(80, 48), bent(-80, -170)), "Body upright, elbows back", props = dipBars),
        "Dip Machine" to two(sit(at(68, 40)), "Return slowly", sit(at(65, 26)), "Push down to straight arms", listOf(lever(108, 34)), seatBehind, down = 900, up = 1200),
        "Triceps Extension Machine" to two(sit(bent(-15, 118)), "Return slowly", sit(bent(-15, -12)), "Push until your arms are straight", listOf(lever(71.9, 50)), seatBehind + beam(66, 45, 78, 42, 4) + beam(74, 12, 74, 42, 2), down = 900, up = 1300),
        "Triceps Kickback" to two(hinge(bent(192, -88)), "Bend slowly", hinge(bent(192, 190)), "Straighten your arm back", listOf(Dumbbell()), down = 900, up = 1200, hold = 700),
    )

    private fun wrists(angle: Number) = Pose(pt(50, 24), 62f, at(84, 32), at(76, 3), wrist = angle.toFloat())
    private val stool = listOf(beam(38, 17, 62, 17, 4), beam(50, 0, 50, 15))
    private val forearms = mapOf(
        "Wrist Curl" to two(wrists(-70), "Let the bar roll down", wrists(45), "Curl it up with your wrists", listOf(Gear.Disc(6f)), stool, down = 800, up = 1000),
        "Reverse Wrist Curl" to two(wrists(-75), "Palms down, lower the bar", wrists(35), "Lift the back of your hands", listOf(Gear.Disc(6f)), stool, down = 800, up = 1000),
        "Reverse Curl" to curl(Barbell(), up = "Curl up, palms down"),
        "Farmer's Walk" to steps("Stand tall, short steady steps", 10f, 5f, 320, gear = listOf(Dumbbell())) { stand.hand },
        "Dead Hang" to two(hang(46.5), "Hang with straight arms", hang(47.3), "Shoulders lightly down, breathe", props = highBar, front = true, down = 900, hold = 2200),
        "Plate Pinch" to two(front(50.5, at(97, 53)), "Pinch between thumb and fingers", front(50.5, at(97, 54.5), lift = 1.5), "Stand tall and hold", listOf(Gear.Disc(8f, 6f, false)), front = true, down = 900, hold = 2200),
    )

    private val racked = Pose(pt(78, 50.5), 88f, Limb.Rack, at(80, 3))
    private val rackedDeep = Pose(pt(62, 25), 51f, Limb.Rack, at(80, 3))
    private val press = pt(50, 18)
    private fun legPress(foot: Limb, toe: Number = 135) = Pose(press, 135f, at(46, 17), foot, toe = toe.toFloat())
    private val legPressSeat = listOf(pad(press, 135), beam(48, 10, 62, 12, 4), beam(50, 0, 50, 8), beam(36, 0, 36, 22), beam(64, 8, 112, 56, 2))
    private fun sled(hipX: Number, hipY: Number) = Pose(pt(hipX, hipY), 125f, Limb.Rack, at(100, 12), toe = -10f)
    private val sledRail = listOf(beam(92, 5, 116, 3, 5), beam(96, 4, 38, 87, 2))
    private fun legSeat(shin: Number, toe: Number) = Pose(pt(50, 28), 100f, at(52, 29), bent(0, shin), toe = toe.toFloat())
    private val legChair = listOf(pad(pt(50, 28), 100), beam(44, 21, 70, 21, 4), beam(56, 0, 56, 19))
    private val split = Pose(pt(78, 27), 88f, at(81, 28), at(98, 3), foot2 = at(52, 10), toe2 = -62f)
    private val behind = Pose(pt(52, 50.5), 90f, at(56, 51), at(52, 3))

    private val quads = mapOf(
        "Squat" to two(racked, "Push up through the whole foot", rackedDeep, "Sit down between your hips", listOf(Barbell(Spot.SHOULDER))),
        "Front Squat" to two(standing(rackBar), "Push up, elbows high", Pose(pt(66, 24), 68f, rackBar, at(80, 3)), "Sit straight down, chest up", listOf(Barbell())),
        "Leg Press" to two(legPress(at(82, 50)), "Push without locking your knees", legPress(at(67, 35)), "Lower until your knees are at 90", listOf(Gear.Plate(135f)), legPressSeat),
        "Hack Squat" to two(sled(73.5, 50), "Push up through the whole foot", sled(87, 30.5), "Lower, heels stay down", listOf(Gear.BackPad), sledRail),
        "Pendulum Squat" to two(sled(73.5, 50), "Push up through the whole foot", sled(83, 29), "Sink slowly", listOf(Gear.BackPad, lever(14, 58, Spot.SHOULDER)), listOf(beam(92, 5, 116, 3, 5), beam(14, 0, 14, 58, 3))),
        "Belt Squat" to two(Pose(pt(78, 50.5), 90f, at(100, 62), at(80, 3)), "Push up through the whole foot", Pose(pt(64, 26), 70f, at(100, 62), at(80, 3)), "Sit down, chest up", listOf(cable(74, 3, Spot.HIP)), listOf(beam(102, 0, 102, 64, 3))),
        "Smith Machine Squat" to two(Pose(pt(79, 50), 90f, Limb.Rack, at(88, 3)), "Push up", Pose(pt(69, 25), 70f, Limb.Rack, at(88, 3)), "Sit straight down", listOf(Barbell(Spot.SHOULDER)), listOf(beam(79, 0, 79, 100, 1.5))),
        "Leg Extension" to two(legSeat(-95, -5), "Lower slowly", legSeat(-4, 80), "Straighten your legs, squeeze", listOf(lever(74, 28, Spot.FOOT)), legChair, down = 900, up = 1400, hold = 700),
        "Goblet Squat" to two(standing(at(90, 71)), "Push up through the whole foot", Pose(pt(65, 24), 63f, at(89, 43), at(80, 3)), "Sit between your knees, chest up", listOf(Dumbbell(true))),
        "Bulgarian Split Squat" to two(
            Pose(pt(76, 46), 86f, at(80, 47), at(92, 3), foot2 = at(44, 23), toe2 = 200f), "Push up through the front heel", Pose(pt(72, 27), 82f, at(78, 28), at(92, 3), foot2 = at(44, 23), toe2 = 200f), "Lower straight down", listOf(Dumbbell()), listOf(beam(30, 17, 52, 17, 5), beam(41, 0, 41, 15)),
        ),
        "Dumbbell Lunge" to two(behind, "Push back to standing", split, "Step forward and sink", listOf(Dumbbell())),
        "Barbell Lunge" to two(behind.copy(hand = Limb.Rack, hand2 = Limb.Rack), "Push back to standing", split.copy(hand = Limb.Rack, hand2 = Limb.Rack), "Step forward and sink", listOf(Barbell(Spot.SHOULDER))),
        "Step-Up" to two(
            Pose(pt(70, 49), 82f, at(77, 50), at(92, 23), foot2 = at(68, 3)), "Lower slowly with the same leg", Pose(pt(92, 70), 90f, at(94, 71), at(92, 23), foot2 = at(89, 23)), "Push through the heel, step up", listOf(Dumbbell()), listOf(Prop.Box(82f, 116f, 20f)), down = 1100, up = 1300,
        ),
        "Box Jump" to Move(listOf(
            Frame(Pose(pt(50, 50.5), 90f, at(52, 51.5), at(50, 3)), "Stand a short step away", 900), Frame(Pose(pt(37, 28), 50f, at(32, 44), at(50, 3)), "Swing your arms back", 700, 100),
            Frame(Pose(pt(76, 68), 78f, dir(35), at(84, 32), toe = -30f), "Jump", 380, 0), Frame(Pose(pt(94, 48), 58f, at(134, 68), at(108, 25)), "Land softly, knees bent", 350, 500),
            Frame(Pose(pt(108, 72.5), 90f, at(110, 73.5), at(108, 25)), "Stand tall, then step down", 700, 500),
        ), listOf(Prop.Box(94f, 130f, 22f))),
    )

    private val rdlTop = Pose(pt(76, 50.5), 90f, at(80, 51.5), at(76, 3))
    private val rdlLow = Pose(pt(60, 47), 15f, at(82, 26.5), at(76, 3))
    private fun proneCurl(shin: Number, toe: Number) = Pose(pt(60, 27), 0f, at(95, 14), bent(182, shin), toe = toe.toFloat())
    /** Straight from the knees at [x], [y] to the shoulders. */
    private fun kneel(x: Number, y: Number, angle: Number, hand: Limb, toe: Number = 180) = Pose(pt(x, y) + way(angle.toFloat(), 24f), angle.toFloat(), hand, at(x.toFloat() - 23.5f, y), toe = toe.toFloat())

    private val hamstrings = mapOf(
        "Romanian Deadlift" to two(rdlTop, "Drive your hips forward", rdlLow, "Hips back, bar close to your legs", listOf(Barbell()), down = 1500),
        "Stiff Leg Deadlift" to two(rdlTop, "Rise by pushing your hips forward", Pose(pt(65, 49), 4f, at(86, 23), at(76, 3)), "Almost straight legs, flat back", listOf(Barbell()), down = 1500),
        "Dumbbell Romanian Deadlift" to two(rdlTop, "Drive your hips forward", rdlLow, "Hips back, along your legs", listOf(Dumbbell()), down = 1500),
        "Lying Leg Curl" to two(proneCurl(180, 250), "Lower slowly", proneCurl(72, 150), "Curl your heels to your hips", listOf(lever(36, 26, Spot.FOOT)), listOf(beam(40, 20, 98, 20, 4), beam(50, 0, 50, 18), beam(88, 0, 88, 18)), down = 900, up = 1400),
        "Seated Leg Curl" to two(legSeat(-8, 78), "Return slowly", legSeat(-112, -20), "Pull your heels down and back", listOf(lever(74, 28, Spot.FOOT)), legChair + beam(60, 36, 72, 36, 4), down = 900, up = 1400),
        "Standing Leg Curl" to two(
            Pose(pt(78, 50.5), 80f, at(104, 64), bent(-92, -96), foot2 = at(80, 3), toe = -20f, toe2 = 0f), "Lower slowly", Pose(pt(78, 50.5), 80f, at(104, 64), bent(-92, 172), foot2 = at(80, 3), toe = 250f, toe2 = 0f), "Curl your heel to your hip",
            listOf(lever(79, 26.5, Spot.FOOT)), listOf(beam(106, 0, 106, 70), beam(84, 30, 84, 48, 4)), down = 900, up = 1400,
        ),
        "Nordic Curl" to two(kneel(60, 5, 88, bent(-60, 80)), "Push back up", kneel(60, 5, 28, bent(-80, -10)), "Lean forward slowly, body straight", props = listOf(beam(30, 9, 42, 9, 5)), down = 2200, up = 1300),
        "Glute Ham Raise" to two(kneel(60, 44, 88, bent(-60, 80), 250), "Pull yourself up", kneel(60, 44, 4, bent(-110, 40), 250), "Lower with a straight body", props = listOf(beam(62, 34, 72, 34, 9), beam(66, 0, 66, 32), beam(32, 50, 40, 50, 5), beam(28, 34, 28, 54, 3), beam(28, 0, 28, 34), beam(28, 20, 66, 20, 2)), down = 2000, up = 1500),
    )

    private val pulley = beam(108, 0, 108, 74, 3)
    private val thrustTop = Pose(pt(78, 26), 180f, at(70, 33), at(101, 3), head = 165f)
    private val thrustLow = Pose(pt(73.5, 10), 148f, at(69, 18), at(101, 3), head = 140f)
    private val thrustBench = listOf(beam(28, 16, 50, 16, 5), beam(39, 0, 39, 14))

    private val glutes = mapOf(
        "Hip Thrust" to two(thrustLow, "Lower slowly", thrustTop, "Drive through your heels, squeeze", listOf(Barbell(Spot.HIP, 6f)), thrustBench, down = 900, up = 1300, hold = 900),
        "Hip Thrust Machine" to two(thrustLow, "Lower slowly", thrustTop, "Push your hips up, squeeze", listOf(lever(124, 12, Spot.HIP)), thrustBench, down = 900, up = 1300, hold = 900),
        "Sumo Deadlift" to two(front(27, at(88, 12), at(106, 3), 0.48), "Wide stance, hands inside", front(45, at(88, 46), at(106, 3)), "Push the floor apart, stand tall", listOf(Barbell()), front = true, down = 1200, up = 1300),
        "Cable Kickback" to two(
            Pose(pt(78, 50.5), 72f, at(105, 64), dir(-82), foot2 = at(80, 3)), "Return slowly", Pose(pt(78, 50.5), 66f, at(105, 64), dir(-132), foot2 = at(80, 3), toe = -40f, toe2 = 0f), "Push your leg straight back", listOf(cable(107, 5, Spot.FOOT)), listOf(pulley), down = 900, up = 1300, hold = 600,
        ),
        "Cable Pull Through" to two(Pose(pt(62, 46.5), 20f, at(70, 36), at(78, 3)), "Hips back, flat back", Pose(pt(78, 50.5), 90f, at(84, 52), at(78, 3)), "Drive your hips forward", listOf(cable(18, 8)), down = 1000, up = 1400, hold = 600),
        "Hip Abduction Machine" to two(sitFront(bent(-88, -80), bent(-30, -90, 0.12, 1)), "Return slowly", sitFront(bent(-88, -80), bent(-8, -86, 0.85, 1)), "Push your knees apart", listOf(Gear.Pad(Spot.KNEE)), seatFront, front = true, down = 1000, up = 1400, hold = 600),
        "Hip Adduction Machine" to two(sitFront(bent(-88, -80), bent(-8, -86, 0.85, 1)), "Open slowly", sitFront(bent(-88, -80), bent(-30, -90, 0.12, 1)), "Squeeze your knees together", listOf(Gear.Pad(Spot.KNEE)), seatFront, front = true, down = 1000, up = 1400, hold = 600),
    )

    private fun calf(up: Boolean, arm: Limb, x: Float = if (up) 82.9f else 80f, y: Float = if (up) 15.6f else 8f) =
        Pose(pt(x, y + 47.5), 90f, if (arm is Limb.At) at(x + 2, y + 48.5) else arm, at(x, y), toe = if (up) -50f else 12f)
    private val step = listOf(Prop.Box(84f, 106f, 7f))
    private val calves = mapOf(
        "Standing Calf Raise" to two(calf(false, Limb.Rack), "Lower your heels to a stretch", calf(true, Limb.Rack), "Rise as high as you can", listOf(lever(30, 92, Spot.SHOULDER)), step + beam(30, 0, 30, 92), down = 900, up = 1200, hold = 800),
        "Seated Calf Raise" to two(
            Pose(pt(50, 27), 88f, at(74, 37), at(74, 8), toe = 12f), "Lower your heels to a stretch", Pose(pt(50, 27), 88f, at(75, 41), at(77, 15.6), toe = -50f), "Rise high and hold", listOf(lever(112, 24, Spot.KNEE)), listOf(Prop.Box(80f, 98f, 7f), beam(38, 20, 60, 20, 4), beam(50, 0, 50, 18)), down = 900, up = 1200, hold = 800,
        ),
        "Leg Press Calf Raise" to two(legPress(at(82, 50), 158), "Let your toes come towards you", legPress(at(82, 50), 85), "Push away with your toes", listOf(Gear.Plate(135f, Spot.TOE)), legPressSeat, down = 900, up = 1200, hold = 800),
        "Dumbbell Calf Raise" to two(calf(false, stand.hand), "Lower your heels to a stretch", calf(true, stand.hand), "Rise high and hold", listOf(Dumbbell()), step, down = 900, up = 1200, hold = 800),
    )

    private val raised = front(50.5, at(65, 97)).copy(torso = 94f, hand2 = at(65, 97))
    private val core = mapOf(
        "Cable Crunch" to two(
            Pose(pt(58, 26.8), 74f, Limb.Head, at(36, 3), toe = 180f), "Return slowly", Pose(pt(56, 26.6), 42f, Limb.Head, at(36, 3), curl = -58f, toe = 180f), "Elbows towards your thighs", listOf(cable(96, 104)), down = 1100, up = 1300,
        ),
        "Ab Crunch Machine" to two(sit(at(68, 60), 95), "Return slowly", sit(at(84, 45), 72).copy(curl = -35f), "Breathe out and curl forward", listOf(lever(36, 36, Spot.SHOULDER)), chair, down = 1100, up = 1300),
        "Hanging Leg Raise" to two(
            Pose(pt(80, 55.5), 90f, at(80, 115), dir(-90), toe = -60f), "Lower without swinging", Pose(pt(84, 56), 98f, at(80, 115), dir(4), toe = 60f), "Lift your legs, curl your hips up", props = listOf(Prop.Round(pt(80, 115), 2.5f)), down = 1200, up = 1500,
        ),
        "Ab Wheel Rollout" to two(
            Pose(pt(50, 27.5), 11f, at(84, 6), at(25, 5), toe = 180f), "Pull back with your stomach", Pose(pt(64, 18), 0f, at(121, 6), at(23, 5), toe = 180f), "Roll out, back flat", listOf(Gear.Disc(5f)), down = 1700, up = 1300,
        ),
        "Pallof Press" to two(standing(at(90, 68)), "Hands at your chest", standing(dir(-10)), "Press out, do not let it turn you", listOf(Gear.Disc(2.6f)), down = 1000, up = 1000, hold = 1400),
        "Wood Chop" to two(raised, "Return slowly", front(49, at(97, 60)).copy(torso = 84f, hand2 = at(97, 60)), "Pull down across your body", listOf(cable(26, 106)), front = true, down = 900, up = 1300),
        "Side Bend" to two(front(50.5, dir(-90)).copy(hand2 = Limb.Head), "Pull yourself up", front(49.3, dir(-90)).copy(torso = 68f, hand2 = Limb.Head), "Bend slowly to the side", listOf(Dumbbell(true)), front = true, down = 1300, up = 1200),
    )

    private val swingLow = hinge(dir(-135), 25)
    private val pulled = Pose(pt(80, 54), 88f, at(86, 66), at(78, 9), toe = -50f)
    private val caught = Pose(pt(72, 40), 78f, rackBar, at(80, 3))
    private val overhead = standing(at(82, 110))
    private val fullBody = mapOf(
        "Power Clean" to Move(listOf(
            Frame(floorPull, "Flat back, bar close", 1200), Frame(pulled, "Pull fast and stretch your hips", 700, 0), Frame(caught, "Drop under, elbows high", 350, 350), Frame(standing(rackBar), "Stand up", 700, 500),
        ), gear = listOf(Barbell())),
        "Clean and Jerk" to Move(listOf(
            Frame(floorPull, "Flat back, bar close", 1300), Frame(pulled, "Pull fast and stretch your hips", 700, 0), Frame(caught, "Catch it on your shoulders", 350, 300), Frame(standing(rackBar), "Stand up", 700, 400),
            Frame(Pose(pt(75, 45), 88f, rackBar, at(80, 3)), "Dip a little", 450, 50), Frame(overhead, "Drive it over your head", 450, 700),
        ), gear = listOf(Barbell())),
        "Snatch" to Move(listOf(
            Frame(floorPull, "Wide grip, flat back", 1300), Frame(pulled, "Pull fast and stretch your hips", 700, 0), Frame(Pose(pt(66, 30), 68f, at(80, 87), at(80, 3)), "Drop under, arms straight", 450, 400), Frame(overhead, "Stand up", 800, 600),
        ), gear = listOf(Barbell())),
        "Thruster" to two(Pose(pt(66, 24), 68f, rackBar, at(80, 3)), "Squat down, chest up", overhead, "Drive up and press overhead", listOf(Barbell()), down = 1000, up = 1300),
        "Kettlebell Swing" to two(swingLow, "Hips back, flat back", standing(dir(-2), 92, 78), "Snap your hips forward", listOf(Kettlebell()), down = 600, up = 750, hold = 100),
        "Kettlebell Clean and Press" to Move(listOf(
            Frame(swingLow.copy(hand2 = dir(200)), "Swing it back", 800, 100), Frame(standing(bent(-60, 72)).copy(hand2 = dir(-100)), "Up to rest on your forearm", 650, 400), Frame(standing(dir(88)).copy(hand2 = dir(-100)), "Press overhead", 900, 400),
            Frame(standing(bent(-60, 72)).copy(hand2 = dir(-100)), "Lower to your shoulder", 900, 250),
        ), gear = listOf(Kettlebell(true))),
        "Kettlebell Snatch" to Move(listOf(
            Frame(swingLow.copy(hand2 = dir(200)), "Swing it back", 900, 100), Frame(standing(bent(20, 60)).copy(hand2 = dir(-100)), "Elbow high, close to your body", 500, 0), Frame(standing(dir(88)).copy(hand2 = dir(-100)), "Punch up and lock out", 350, 700),
            Frame(standing(bent(0, 30)).copy(hand2 = dir(-100)), "Lower with control", 600, 0),
        ), gear = listOf(Kettlebell(true))),
        "Turkish Get-Up" to Move(listOf(
            Frame(Pose(pt(70, 5), 180f, dir(90), at(93, 3), dir(-6), dir(0), toe2 = 60f), "Weight over your shoulder", 1200, 500), Frame(Pose(pt(70, 5), 128f, dir(90), at(93, 3), at(44, 4), dir(0), toe2 = 60f), "Roll up to your elbow, then hand", 1100, 500),
            Frame(Pose(pt(74, 27), 90f, dir(90), at(94, 3), dir(-95), at(52, 10), toe2 = 250f), "Sweep your leg back to kneeling", 1100, 500), Frame(Pose(pt(92, 50.5), 90f, dir(90), at(94, 3), dir(-95), at(90, 3)), "Stand up, eyes on the weight", 1100, 700),
            Frame(Pose(pt(74, 27), 90f, dir(90), at(94, 3), dir(-95), at(52, 10), toe2 = 250f), "Same way back", 1100, 200), Frame(Pose(pt(70, 5), 128f, dir(90), at(93, 3), at(44, 4), dir(0), toe2 = 60f), "Hand, then elbow", 1100, 200),
        ), gear = listOf(Kettlebell(true))),
        "Muscle-Up" to Move(listOf(
            Frame(Pose(pt(78, 28.8), 90f, at(80, 88), bent(-50, -165)), "Hang and start a small swing", 1100, 200), Frame(Pose(pt(70, 48), 98f, at(80, 88), bent(-50, -160)), "Pull fast towards your stomach", 600, 0),
            Frame(Pose(pt(66, 70), 48f, at(80, 88), bent(-70, -165)), "Lean over the bar", 450, 100), Frame(Pose(pt(74, 88), 84f, at(80, 88), bent(-85, -120)), "Push up to straight arms", 800, 600), Frame(Pose(pt(66, 70), 48f, at(80, 88), bent(-70, -165)), "Lower with control", 800, 0),
        ), listOf(Prop.Round(pt(80, 88), 2.5f))),
        "Medicine Ball Slam" to two(standing(dir(92)), "Lift the ball and stretch out", Pose(pt(60, 33), 22f, at(96, 16), at(78, 3)), "Slam it down in front of you", listOf(Gear.Disc(7f, 3f)), down = 380, up = 1100, hold = 400),
        "Sled Push" to steps("Short, strong steps, back straight", 19f, 6f, 420, hip = pt(68, 38), torso = 32f, center = 62f, gear = emptyList(), props = listOf(Prop.Box(108f, 138f, 8f), beam(112, 6, 112, 62, 2.5), beam(130, 6, 130, 30, 8))) { at(111, 50) },
        "Battle Ropes" to two(ropes(25, -40), "Fast waves from your shoulders", ropes(-40, 25), "Stomach tight, keep breathing", listOf(Cable(pt(150, 3), far = pt(150, 3))), down = 260, up = 260, hold = 0),
    )
    private fun ropes(near: Int, far: Int) = Pose(pt(66, 37), 68f, bent(-62, near), at(80, 3), bent(-62, far))

    // ---- Movements that go round and round -----------------------------------------------------------------------------

    private const val ROUND = 8
    private fun round(say: String, time: Int, props: List<Prop>, gear: List<Gear>, pose: (near: Float, far: Float) -> Pose) =
        Move((0 until ROUND).map { i -> val a = (2 * PI * i / ROUND).toFloat(); Frame(pose(a, a + PI.toFloat()), say, time / ROUND, 0) }, props, gear = gear)

    /** Walking and running on the spot. [arm] gives the arm for the place in the step; 0 is that foot in front. */
    private fun steps(
        say: String, stride: Float, lift: Float, half: Int, hip: Point? = null, torso: Float = 90f, center: Float = 80f, gear: List<Gear> = emptyList(), props: List<Prop> = emptyList(), arm: (Float) -> Limb,
    ): Move {
        val body = hip ?: pt(center, 3 + sqrt(47.3f * 47.3f - stride * stride) - 0.3f)
        // The foot goes back along the floor and forward through the air.
        fun foot(a: Float) = at(center + cos(a) * stride, 3 + (-sin(a)).coerceAtLeast(0f) * lift + (if (cos(a) < -0.5f) 3 else 0))
        fun toe(a: Float) = if (cos(a) < -0.5f) -45f else if (sin(a) < -0.1f) -20f else 0f
        return round(say, half * 2, props, gear) { near, far -> Pose(body, torso, arm(near), foot(near), arm(far), foot(far), toe = toe(near), toe2 = toe(far)) }
    }

    private fun pedal(x: Float, y: Float, rx: Float, ry: Float, a: Float) = at(x + cos(a) * rx, y - sin(a) * ry)
    private val bike = listOf(beam(52, 50, 68, 50, 4), beam(60, 50, 72, 8, 3), beam(72, 20, 106, 8, 3), beam(106, 8, 104, 64, 3), beam(56, 2, 122, 2, 3))
    private val catch = Pose(pt(68, 17), 68f, at(106, 36), at(102, 12), toe = 60f)
    private val legsDone = Pose(pt(56, 17), 74f, at(92, 38), at(102, 12), toe = 60f)

    private val cardio = mapOf(
        "Treadmill" to steps("Run tall, short light steps", 17f, 16f, 330, torso = 84f, props = listOf(beam(46, 0.5, 118, 0.5, 3), beam(116, 0, 122, 62, 3), beam(112, 62, 124, 66, 4))) { a -> bent(-90 - cos(a) * 38, -cos(a) * 38) },
        "Walking" to steps("Walk tall, swing your arms", 13f, 6f, 520) { a -> bent(-90 - cos(a) * 24, -80 - cos(a) * 20) },
        "Stationary Bike" to round("Even rhythm, relaxed shoulders", 1100, bike + Prop.Round(pt(110, 14), 11f), listOf(lever(84, 21, Spot.FOOT, true))) { a, b -> Pose(pt(63, 55), 54f, at(104, 66), pedal(84f, 21f, 8f, 8f, a), foot2 = pedal(84f, 21f, 8f, 8f, b), toe = -10f) },
        "Assault Bike" to round("Push and pull while you pedal", 1000, bike.take(3) + beam(56, 2, 122, 2, 3) + Prop.Round(pt(114, 22), 19f), listOf(lever(84, 21, Spot.FOOT, true), lever(100, 14, Spot.HAND, true))) { a, b ->
            Pose(pt(63, 55), 72f, at(90 - cos(a) * 7, 68), pedal(84f, 21f, 8f, 8f, a), at(90 - cos(b) * 7, 68), pedal(84f, 21f, 8f, 8f, b), toe = -10f)
        },
        "Elliptical" to round("Arms and legs together", 1300, listOf(beam(50, 2, 126, 2, 3), Prop.Round(pt(118, 15), 12f), beam(106, 2, 106, 84, 3)), listOf(Gear.Plate(0f, both = true), lever(108, 26, Spot.HAND, true))) { a, b ->
            Pose(pt(78, 58), 88f, at(96 - cos(a) * 8, 72), pedal(80f, 17f, 14f, 5f, a), at(96 - cos(b) * 8, 72), pedal(80f, 17f, 14f, 5f, b))
        },
        "Rowing Machine" to Move(listOf(
            Frame(catch, "Arms forward, then body, then legs", 800, 100), Frame(legsDone, "Push with your legs first", 550, 0), Frame(Pose(pt(56, 17), 108f, at(62, 34), at(102, 12), toe = 60f), "Lean back, pull to your ribs", 450, 250), Frame(legsDone, "Arms and body forward", 700, 0),
        ), listOf(beam(36, 7, 116, 7, 3), beam(38, 0, 38, 6), Prop.Round(pt(124, 18), 13f)), gear = listOf(cable(120, 32), Gear.Plate(75f))),
        "Stair Climber" to two(climb(true), "Step with the whole foot", climb(false), "Stand tall, touch the rails lightly", listOf(Gear.Plate(0f, both = true)), listOf(beam(112, 0, 106, 78, 3)), down = 550, up = 550, hold = 100),
        "Ski Erg" to two(standing(at(91, 107)), "Rise and let your arms swing up", Pose(pt(67, 44), 38f, at(74, 41), at(80, 3)), "Pull down with stomach and arms", listOf(cable(108, 110)), listOf(beam(110, 0, 110, 112, 3)), down = 700, up = 950, hold = 100),
        "Jump Rope" to Move(listOf(
            Frame(front(50, bent(-72, -22), at(84, 3), rope = 112), "Small jumps on your toes", 300, 0), Frame(front(56, bent(-72, -28), at(84, 9), rope = 2), "Turn the rope with your wrists", 300, 0),
        ), front = true, gear = listOf(Gear.Rope)),
        "Swimming" to Move((0 until 4).map { i ->
            val kick = if (i % 2 == 0) 7 else -7
            Frame(Pose(pt(70, 36), 2f, dir(-90 * i), dir(180 + kick), dir(180 - 90 * i), dir(180 - kick), toe = 185f), if (i < 2) "Stretch out long, look down" else "Breathe when you turn your head", 480, 0)
        }, listOf(beam(4, 41, 150, 41, 1.2)), floor = false),
    )
    private fun climb(near: Boolean) = Pose(pt(78, 52), 84f, at(103, 62), if (near) at(90, 24) else at(80, 7), foot2 = if (near) at(80, 7) else at(90, 24))

    val source: Map<String, Move> = chest + back + shoulders + biceps + triceps + forearms + quads + hamstrings + glutes + calves + core + fullBody + cardio
}
