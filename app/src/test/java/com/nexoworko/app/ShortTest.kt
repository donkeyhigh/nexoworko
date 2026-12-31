package com.nexoworko.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import com.nexoworko.app.data.Removed
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.WeightUnit
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.short
import com.nexoworko.app.ui.GymData
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** The short lines about earlier sets: "Last time" on a card, and what a widget takes back. */
class ShortTest {
    private var id = 0L
    private fun set(kg: Double, reps: Int = 0, seconds: Int = 0, km: Double = 0.0, warmup: Boolean = false, session: Long = 1, e: String = "bench-press") =
        SetEntry(++id, session, e, kg, reps, seconds, km, warmup, createdAt = session * 1000 + id)

    @After fun kilos() { Units.weight = WeightUnit.KG }

    @Test fun `sets with one weight share it, and warm-ups are left out`() {
        assertEquals("80 kg · 8, 8, 7", listOf(set(40.0, 10, warmup = true), set(80.0, 8), set(80.0, 8), set(80.0, 7)).short(Kind.WEIGHT))
        assertEquals("80 kg · 8 / 85 kg · 5, 4", listOf(set(80.0, 8), set(85.0, 5), set(85.0, 4)).short(Kind.WEIGHT))
        assertEquals("", listOf(set(40.0, 10, warmup = true)).short(Kind.WEIGHT))
    }

    @Test fun `every kind says what it counts`() {
        assertEquals("12, 10 reps", listOf(set(0.0, 12), set(0.0, 10)).short(Kind.BODYWEIGHT))
        assertEquals("+10 kg · 8, 6", listOf(set(10.0, 8), set(10.0, 6)).short(Kind.BODYWEIGHT))
        assertEquals("0:45, 0:40", listOf(set(0.0, seconds = 45), set(0.0, seconds = 40)).short(Kind.TIMED))
        assertEquals("28:00 · 5 km", listOf(set(0.0, seconds = 1680, km = 5.0)).short(Kind.CARDIO))
    }

    @Test fun `the weight is in the unit of the user`() {
        Units.weight = WeightUnit.LB
        assertEquals("100 lb · 5", listOf(set(45.359237, 5)).short(Kind.WEIGHT))
    }

    @Test fun `last time is the session before the one shown`() {
        val sets = listOf(set(70.0, 8, session = 1), set(75.0, 8, session = 2), set(30.0, 8, warmup = true, session = 3), set(80.0, 8, session = 4))
        val e = com.nexoworko.app.data.Catalog.builtIn.first { it.id == "bench-press" }
        val d = GymData(exercises = listOf(e), sessions = (4L downTo 1L).map { Session(it, it * 1000) }, sets = sets)
        assertEquals("75 kg · 8", d.lastTime(e, 4))
        assertEquals("70 kg · 8", d.lastTime(e, 2))
        assertEquals("", d.lastTime(e, 1))
    }

    @Test fun `a removed set comes back where it was`() {
        val s = Session(3, startedAt = 100, endedAt = 900)
        val gone = Removed(5_000, listOf(set(80.0, 8, session = 3).copy(id = 7, createdAt = 900)), listOf(s))
        // The workout got shorter when its last set went, or went away with it.
        assertEquals(s, gone.session(s, s.copy(endedAt = 600)))
        assertEquals(s, gone.session(s, null))
        // One that was running does not start running again.
        assertEquals(900L, gone.session(s.copy(endedAt = null), null).endedAt)
        assertEquals(null, gone.session(s.copy(endedAt = null), s.copy(endedAt = null)).endedAt)
        // Finished with another name meanwhile: that stays.
        assertEquals("Legs", gone.session(s, s.copy(name = "Legs")).name)
    }

    @Test fun `sets removed right after each other come back together`() {
        val s = Session(3, startedAt = 100, endedAt = 900)
        fun gone(at: Long, id: Long, end: Long) = Removed(at, listOf(set(80.0, 8, session = 3).copy(id = id)), listOf(s.copy(endedAt = end)))
        val both = gone(1_000, 1, 900).and(gone(3_000, 2, 600))
        assertEquals(listOf(1L, 2L), both.sets.map { it.id })
        assertEquals(900L, both.sessions.single().endedAt)
        assertEquals(listOf(2L), gone(1_000, 1, 900).and(gone(9_000, 2, 600)).sets.map { it.id })
        assertEquals(both, Json.decodeFromString<Removed>(Json.encodeToString(both)))
        assertTrue(both.fresh(60_000)); assertFalse(both.fresh(3_600_000))
    }

    @Test fun `what is taken back is named`() {
        val all = com.nexoworko.app.data.Catalog.builtIn.associateBy { it.id }
        val a = set(80.0, 8)
        val b = set(100.0, 5, e = "squat")
        assertEquals("${all.getValue("bench-press").name} 80 kg × 8", WorkoutLog.told(listOf(a), all::get))
        assertEquals("2 sets of ${all.getValue("bench-press").name}", WorkoutLog.told(listOf(a, a), all::get))
        assertEquals("2 sets: ${all.getValue("bench-press").name}, ${all.getValue("squat").name}", WorkoutLog.told(listOf(a, b), all::get))
    }
}
