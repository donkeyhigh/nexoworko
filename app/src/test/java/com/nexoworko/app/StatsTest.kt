package com.nexoworko.app

import com.nexoworko.app.data.BuiltInPlans
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.PrType
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SessionSummary
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.signed
import com.nexoworko.app.data.trim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {
    private var id = 1L
    private val monday = LocalDate.of(2026, 12, 28)
    private fun at(day: LocalDate) = day.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun set(kg: Double, reps: Int, session: Long = 1, day: LocalDate = monday, warmup: Boolean = false, ex: String = "bench-press") =
        SetEntry(id++, session, ex, kg, reps, warmup = warmup, createdAt = at(day))

    @Test fun `finishing late does not make the workout longer`() {
        val minute = 60_000L
        assertEquals(100 * minute, Stats.endOf(80 * minute, 100 * minute))
        assertEquals(80 * minute, Stats.endOf(80 * minute, 200 * minute))
        assertEquals(200 * minute, Stats.endOf(null, 200 * minute))
    }

    @Test fun `catalog is consistent`() {
        assertEquals(Catalog.builtIn.size, Catalog.builtIn.map { it.id }.toSet().size)
        assertTrue(Catalog.builtIn.size > 140)
        val ids = Catalog.builtIn.map { it.id }.toSet()
        BuiltInPlans.all.forEach { p -> p.exerciseIds.forEach { assertTrue("$it in ${p.name}", it in ids) } }
    }

    @Test fun `first set is a baseline`() =
        assertTrue(Stats.records(set(80.0, 8), emptyList(), Kind.WEIGHT).isEmpty())

    @Test fun `weight and strength records`() {
        val old = listOf(set(80.0, 8))
        assertTrue(PrType.WEIGHT in Stats.records(set(82.5, 3), old, Kind.WEIGHT))
        assertEquals(setOf(PrType.ONE_RM), Stats.records(set(80.0, 9), old, Kind.WEIGHT))
        assertTrue(Stats.records(set(80.0, 8), old, Kind.WEIGHT).isEmpty())
        assertTrue(Stats.records(set(60.0, 8), old, Kind.WEIGHT).isEmpty())
        assertTrue(Stats.records(set(100.0, 8, warmup = true), old, Kind.WEIGHT).isEmpty())
    }

    @Test fun `high rep and bodyweight records`() {
        assertEquals(setOf(PrType.REPS_AT_WEIGHT), Stats.records(set(60.0, 20), listOf(set(60.0, 15), set(80.0, 8)), Kind.WEIGHT))
        assertEquals(setOf(PrType.MOST_REPS), Stats.records(set(0.0, 11), listOf(set(0.0, 10)), Kind.BODYWEIGHT))
    }

    @Test fun `delta against the previous session`() {
        val bench = Catalog.builtIn.first { it.id == "bench-press" }
        val sessions = mapOf(1L to Session(1, at(monday.minusDays(7))), 2L to Session(2, at(monday)))
        val h = Stats.history(bench, listOf(set(80.0, 8, 1), set(82.5, 6, 2), set(40.0, 10, 2, warmup = true)), sessions)
        val d = Stats.delta(h[0], h[1])
        assertEquals(2.5, d.weight, 0.0)
        assertEquals(-2, d.reps)
        assertEquals(82.5 * 6 - 640, d.volume, 0.001)
    }

    @Test fun `weekly averages skip warm-ups and count both dumbbells`() {
        val sets = listOf(
            set(80.0, 8), set(90.0, 6), set(40.0, 10, warmup = true),
            set(70.0, 10, session = 2, day = monday.minusDays(1)),
        )
        val w = Stats.weekly(sets, { 2 }, monday.plusDays(1), 2, ZoneOffset.UTC)
        assertEquals(listOf(1, 2), w.map { it.sets })
        assertEquals(85.0, w[1].averageWeight, 0.0)
        assertEquals(7.0, w[1].averageReps, 0.0)
        assertEquals((640 + 540) * 2.0, w[1].volume, 0.0)
    }

    @Test fun `plates per side`() {
        assertEquals(listOf(25.0, 5.0) to 0.0, Stats.plates(80.0, 20.0))
        assertEquals(listOf(25.0, 5.0, 1.25) to 0.0, Stats.plates(82.5, 20.0))
        assertEquals(1.0, Stats.plates(81.0, 20.0).second, 0.001)
        assertTrue(Stats.plates(15.0, 20.0).first.isEmpty())
    }

    @Test fun `suggests more weight only after two full sets`() {
        val bench = Catalog.builtIn.first { it.id == "bench-press" }
        val s = mapOf(1L to Session(1, at(monday)))
        fun last(vararg reps: Int) = Stats.history(bench, reps.map { set(80.0, it) }, s).first()
        assertEquals(82.5, Stats.suggestWeight(last(10, 10), bench)!!, 0.0)
        assertNull(Stats.suggestWeight(last(10, 9), bench))
        assertNull(Stats.suggestWeight(last(12), bench))
    }

    @Test fun `a standstill suggests a lighter day`() {
        val bench = Catalog.builtIn.first { it.id == "bench-press" }
        fun past(vararg kg: Double) = kg.mapIndexed { i, w -> // newest first
            val s = SetEntry(i.toLong(), i.toLong(), "bench-press", w, 5, createdAt = 0)
            SessionSummary(i.toLong(), (100L - i * 3) * 86_400_000, false, listOf(s), s, w * 5)
        }
        assertEquals(90.0, Stats.lighterWeight(past(100.0, 100.0, 100.0, 100.0), bench)!!, 0.0)
        assertNull("still going forward", Stats.lighterWeight(past(102.5, 100.0, 100.0, 100.0), bench))
        assertNull("too little to go on", Stats.lighterWeight(past(100.0, 100.0, 100.0), bench))
        assertNull("was lighter last time", Stats.lighterWeight(past(90.0, 100.0, 100.0, 100.0), bench))
    }

    @Test fun `number formatting`() {
        assertEquals("82.5", 82.5.trim())
        assertEquals("80", 80.0.trim())
        assertEquals("100", 100.0.trim())
        assertEquals("+2.5", 2.5.signed())
        assertEquals("−5", (-5.0).signed())
        assertEquals("±0", 0.0.signed())
    }
}