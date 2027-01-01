package com.nexoworko.app

import com.nexoworko.app.voice.Facts
import com.nexoworko.app.voice.Honest
import com.nexoworko.app.voice.Moment
import com.nexoworko.app.voice.Persona
import com.nexoworko.app.voice.Recordings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RecordingsTest {
    private val recorded = Persona.entries.filter { it.recorded }
    private fun known(p: Persona): (String) -> Boolean = Recordings.units(p).mapTo(HashSet(), Recordings::key).let { k -> { Recordings.key(it) in k } }

    /** tools/voices/record.py reads this list. */
    @Test fun `the list of what to record`() {
        val out = File("build/voices").apply { mkdirs() }
        for (p in recorded) File(out, "${p.name.lowercase()}.tsv").writeText(Recordings.units(p).joinToString("\n") { "${Recordings.key(it)}\t$it" })
        assertEquals(listOf(Persona.DUDE, Persona.DUDETTE, Persona.GIRLFRIEND, Persona.COACH, Persona.RUDE), recorded)
    }

    @Test fun `what is said after a set is put together from pieces`() {
        for (p in listOf(Persona.RUDE)) {
            val k = known(p)
            assertEquals(listOf("3 sets,", "82.5 kilos,", "8 reps."), Recordings.split("3 sets, 82.5 kilos, 8 reps.", k))
            for (s in listOf("100 kilos, 1 rep.", "225 pounds, 5 reps, to failure.", "12 reps, myo rep. Rep record!", "Plank, logged.", "Next: Bench Press.", "Corrected. 60 kilos, 12 reps.", "Bench Press. Last time: 80 kilos, times 8.", "Superset: Squat, Plank.", "Workout saved.")) assertNotNull(s, Recordings.split(s, k))
            assertNull(Recordings.split("Zercher Carry, logged.", k)); assertNull(Recordings.split("999 kilos, 8 reps.", k))
        }
    }

    @Test fun `every remark can be said, with every usual number`() {
        for (p in listOf(Persona.RUDE)) {
            val k = known(p)
            for (f in listOf(Facts(80.0, 8, 9), Facts(102.5, 2, 90), Facts(7.5, 30, 2))) for (m in Moment.entries) for (l in Honest.lines(p, m)!!.let { it.hard + it.kind }) f.fill(l)!!.let { assertNotNull(it, Recordings.split(it, k)) }
        }
    }

    @Test fun `every recording is there, and no others`() {
        for (p in recorded) {
            val have = File("src/main/assets/${Recordings.folder(p)}").list().orEmpty().map { it.removeSuffix(Recordings.END) }.toSet()
            val want = Recordings.units(p).associateBy(Recordings::key)
            assertTrue("$p misses ${(want.keys - have).take(20).map(want::get)}", have.containsAll(want.keys))
            assertEquals("$p has too many", emptySet<String>(), have - want.keys)
        }
    }
}
