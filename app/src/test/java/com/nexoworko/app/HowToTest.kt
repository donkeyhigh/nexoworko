package com.nexoworko.app

import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.HowTos
import com.nexoworko.app.data.Moves
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HowToTest {
    private val ids = Catalog.builtIn.map { it.id }.toSet()

    @Test fun `every exercise is explained`() {
        assertEquals(ids, HowTos.all.keys)
        HowTos.all.forEach { (id, h) ->
            assertEquals(id, 3, h.steps.size)
            assertTrue(id, (h.steps + h.avoid).all { it.length in 5..190 && it.endsWith(".") })
        }
        assertEquals(ids, Moves.all.keys)
        assertEquals(44, Moves.home.size)
        Moves.home.forEach { assertTrue(it, HowTos.all.getValue(it).easier.isNotEmpty()) }
    }

    @Test fun `the figures keep their limbs whole and stay above the floor`() {
        for ((id, m) in Moves.all) m.frames.forEachIndexed { i, f ->
            assertTrue("$id: ${f.say}", f.say.length <= 38)
            val next = m.frames[(i + 1) % m.frames.size].pose
            for (t in listOf(0f, 0.25f, 0.5f, 0.75f)) {
                val s = Moves.solve(Moves.between(f.pose, next, t, m.front), m.front)
                val where = "$id ${i + 1} at $t"
                s.bones.forEach { b ->
                    assertTrue("$where ${b.part} ${b.joints}", b.joints.all { (!m.floor || it.y > -1f) && it.y.isFinite() && it.x.isFinite() })
                    if (t == 0f) assertTrue("$where ${b.part} reaches ${b.stretch}", b.stretch <= 1.015f)
                    // Parts that point at the viewer look shorter.
                    if (b.part != com.nexoworko.app.data.Part.TORSO && !m.front && id != "face-pull" && f.pose.hand !is com.nexoworko.app.data.Limb.Bent && next.hand !is com.nexoworko.app.data.Limb.Bent) b.joints.take(3).zipWithNext { p, q -> assertEquals(where, if (b.part == com.nexoworko.app.data.Part.LEG) 24f else 15f, hypot(p.x - q.x, p.y - q.y), 0.05f) }
                }
                assertTrue(where, s.head.y > Moves.HEAD - 1.5f)
            }
        }
    }

    @Test fun `asking how opens the exercise`() {
        val parser = CommandParser(Catalog.builtIn)
        val no = CommandParser(Catalog.builtIn, norwegian = true)
        mapOf("how do I do a push-up" to "push-up", "show me how to do a plank" to "plank", "how should I squat?" to "squat", "show me jumping jacks" to "jumping-jack")
            .forEach { (said, id) -> assertEquals(said, Command.HowTo(id), parser.parse(said)) }
        assertEquals(Command.HowTo("push-up"), no.parse("hvordan gjør jeg armhevinger"))
        assertEquals(Command.HowTo("jumping-jack"), no.parse("vis meg sprellemann"))
        listOf("how far to my goal", "show me my best squat", "bench press 80 for 8", "what did I deadlift last time", "how much did I squat last time").forEach { assertFalse(it, parser.parse(it) is Command.HowTo) }
    }
}
