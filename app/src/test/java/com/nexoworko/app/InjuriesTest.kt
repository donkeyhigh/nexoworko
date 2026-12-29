package com.nexoworko.app

import com.nexoworko.app.data.BodyPart
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.Risk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InjuriesTest {
    private val byId = Catalog.builtIn.associateBy { it.id }
    private fun injury(part: BodyPart) = listOf(Injury(1, part.name, createdAt = 1))
    private fun swaps(id: String, part: BodyPart) = Injuries.alternatives(byId.getValue(id), Catalog.builtIn, injury(part), emptySet()).map { it.id }

    @Test fun `finds the body part and the side`() {
        assertEquals(listOf(BodyPart.SHOULDER to "left"), Injuries.detect("Left shoulder hurts"))
        assertEquals(listOf(BodyPart.LOWER_BACK to ""), Injuries.detect("Pain in lower back"))
        assertEquals(listOf(BodyPart.UPPER_BACK to ""), Injuries.detect("upper back is sore"))
        assertEquals(listOf(BodyPart.KNEE to "right", BodyPart.ANKLE to "right"), Injuries.detect("my right knee and ankle hurt"))
        assertEquals(emptyList<Any>(), Injuries.detect("eighty kilos"))
        assertEquals("Left shoulder", Injury(1, "SHOULDER", "left", createdAt = 1).title)
    }

    @Test fun `every exercise named in the lists exists`() {
        val load = Injuries::class.java.getDeclaredField("loads").apply { isAccessible = true }.get(Injuries) as Map<*, *>
        for ((part, l) in load) {
            fun ids(name: String) = (l!!.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(l) as Collection<*>).map { it.toString() }
            assertEquals("$part", emptyList<String>(), (ids("avoid") + ids("careful")).filter { it !in byId })
            assertEquals("$part listed twice", emptyList<String>(), ids("avoid").intersect(ids("careful").toSet()).toList())
        }
    }

    @Test fun `every exercise to avoid has a gentler alternative`() {
        for (part in BodyPart.entries) for (e in Catalog.builtIn.filter { Injuries.risk(it, part) == Risk.AVOID }) {
            val found = Injuries.alternatives(e, Catalog.builtIn, injury(part), emptySet())
            assertTrue("$part ${e.name}", found.isNotEmpty())
            assertTrue("$part ${e.name}", found.all { Injuries.risk(it, part) < Risk.AVOID && it.id != e.id })
        }
    }

    @Test fun `sensible swaps`() {
        assertEquals(Risk.AVOID, Injuries.risk(byId.getValue("overhead-press"), BodyPart.SHOULDER))
        assertEquals(Risk.OK, Injuries.risk(byId.getValue("leg-extension"), BodyPart.SHOULDER))
        assertEquals("close-neutral-press", swaps("bench-press", BodyPart.SHOULDER).first())
        assertTrue(swaps("romanian-deadlift", BodyPart.LOWER_BACK).first().endsWith("leg-curl"))
        assertEquals("belt-squat", swaps("squat", BodyPart.KNEE).first())
        assertEquals(Risk.OK, Injuries.risk(byId.getValue("bench-press"), BodyPart.KNEE))
    }

    @Test fun `two injuries, blamed exercises and own exercises`() {
        val both = injury(BodyPart.SHOULDER) + injury(BodyPart.KNEE)
        assertEquals(Risk.AVOID, Injuries.risk(byId.getValue("bench-press"), both))
        assertEquals(Risk.AVOID, Injuries.risk(byId.getValue("squat"), both))
        assertTrue(Injuries.alternatives(byId.getValue("thruster"), Catalog.builtIn, both, emptySet()).all { Injuries.risk(it, both) < Risk.AVOID })
        assertEquals(Risk.AVOID, Injuries.risk(byId.getValue("leg-press"), listOf(Injury(1, "NECK", exerciseId = "leg-press", createdAt = 1))))
        val own = Catalog.custom("custom-x", "Odd press", Muscle.SHOULDERS, Equipment.MACHINE)
        assertEquals(Risk.CAREFUL, Injuries.risk(own, BodyPart.SHOULDER))
        assertEquals(Risk.OK, Injuries.risk(own, BodyPart.KNEE))
    }
}
