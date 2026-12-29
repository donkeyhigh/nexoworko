package com.nexoworko.app

import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Reading
import com.nexoworko.app.data.Readings
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.toDate
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutLogTest {
    private val day = LocalDate.of(2026, 3, 10)
    private fun at(d: Long, h: Int, m: Int = 0) = day.plusDays(d).atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val now = at(3, 18)

    @Test fun `a workout has to be over, and in the right order`() {
        assertNull(WorkoutLog.problem(at(0, 17), at(0, 18), now))
        assertNull("still going on", WorkoutLog.problem(at(3, 17), null, now))
        assertNotNull(WorkoutLog.problem(at(0, 18), at(0, 17), now))
        assertNotNull(WorkoutLog.problem(at(3, 19), at(3, 20), now))
        assertNotNull(WorkoutLog.problem(at(3, 17), at(3, 19), now))
        assertNotNull(WorkoutLog.problem(at(0, 5), at(0, 18), now))
    }

    @Test fun `sets follow a workout to its new time`() {
        val sets = listOf(SetEntry(1, 1, "squat", 100.0, 5, createdAt = at(0, 17, 10)), SetEntry(2, 1, "squat", 100.0, 5, createdAt = at(0, 17, 50)))
        val moved = WorkoutLog.moved(sets, at(0, 17), at(-1, 8), at(-1, 8, 30))
        assertEquals(listOf(at(-1, 8, 10), at(-1, 8, 30)), moved.map { it.createdAt })
        assertEquals(sets.map { it.id }, moved.map { it.id })
    }

    @Test fun `totals leave out warm-ups and empty workouts`() {
        val sessions = listOf(Session(1, at(0, 17), at(0, 18)), Session(2, at(0, 20), at(0, 20, 30)), Session(3, at(1, 17), at(1, 18)), Session(4, at(7, 17), at(7, 18)))
        val sets = listOf(
            SetEntry(1, 1, "curl", 10.0, 10, createdAt = at(0, 17, 5)), SetEntry(2, 1, "curl", 5.0, 10, warmup = true, createdAt = at(0, 17, 1)),
            SetEntry(3, 2, "squat", 100.0, 5, createdAt = at(0, 20, 5)), SetEntry(4, 4, "squat", 100.0, 5, createdAt = at(7, 17, 5)),
        ).groupBy { it.sessionId }
        val t = WorkoutLog.totals(day, day.plusDays(7), sessions, { sets[it].orEmpty() }, { if (it == "curl") 2 else 1 })
        assertEquals(2, t.workouts); assertEquals(1, t.days); assertEquals(2, t.sets)
        assertEquals(700.0, t.volume, 0.01)
        assertEquals(90 * Fasting.MINUTE, t.time)
    }

    @Test fun `there is one reading a day`() {
        val all = listOf(Reading(1, 80.0, at(0, 8)), Reading(2, 79.0, at(2, 8)))
        assertEquals(1L, Readings.sameDay(all, at(0, 21))?.id)
        assertNull("not itself", Readings.sameDay(all, at(0, 21), except = 1))
        assertNull(Readings.sameDay(all, at(1, 8)))
        assertEquals(day, Readings.time(day, now).toDate())
        assertEquals(now, Readings.time(day.plusDays(3), now))
    }

    @Test fun `the change goes from the first reading in the period`() {
        val all = listOf(Reading(1, 82.0, at(-60, 8)), Reading(2, 80.0, at(-5, 8)), Reading(3, 79.0, at(2, 8)))
        assertEquals(-1.0, Readings.change(all, 30, now)!!, 0.001)
        assertEquals(-3.0, Readings.change(all, 365, now)!!, 0.001)
        assertNull("only one in the last week", Readings.change(all, 7, now))
        assertNull(Readings.change(emptyList(), 7, now))
    }
}
