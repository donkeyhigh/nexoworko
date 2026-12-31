package com.nexoworko.app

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

    @Test fun `what is taken back is named`() {
        val all = com.nexoworko.app.data.Catalog.builtIn.associateBy { it.id }
        val a = set(80.0, 8)
        val b = set(100.0, 5, e = "squat")
        assertEquals("${all.getValue("bench-press").name} 80 kg × 8", WorkoutLog.told(listOf(a), all::get))
        assertEquals("2 sets of ${all.getValue("bench-press").name}", WorkoutLog.told(listOf(a, a), all::get))
        assertEquals("2 sets: ${all.getValue("bench-press").name}, ${all.getValue("squat").name}", WorkoutLog.told(listOf(a, b), all::get))
    }
}
