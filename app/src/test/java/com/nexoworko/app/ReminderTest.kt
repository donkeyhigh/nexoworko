package com.nexoworko.app

import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Stats
import com.nexoworko.app.notify.Alarms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReminderTest {
    private val tuesday = LocalDate.of(2026, 12, 29)
    private fun title(last: LocalDate?, days: Set<Int>, away: Int = 4) = Alarms.reminderText(tuesday, last, days, away)?.first

    @Test fun `reminds on training days unless already trained`() {
        assertEquals("Training day", title(tuesday.minusDays(2), setOf(2)))
        assertEquals("Training day", title(null, setOf(2)))
        assertNull(title(tuesday, setOf(2)))
        assertNull(title(tuesday.minusDays(2), setOf(1, 3)))
    }

    @Test fun `the report comes on sunday evening`() {
        val sunday = LocalDate.of(2027, 1, 3).atTime(18, 0)
        assertEquals(sunday, Alarms.nextReport(tuesday.atTime(9, 0)))
        assertEquals(sunday, Alarms.nextReport(sunday.minusMinutes(1)))
        assertEquals(sunday.plusWeeks(1), Alarms.nextReport(sunday))
    }

    @Test fun `the report sums up the week`() {
        val exercises = Catalog.builtIn.associateBy { it.id }
        var id = 0L
        fun set(day: LocalDate, exercise: String, kg: Double) =
            SetEntry(++id, day.toEpochDay(), exercise, kg, 10, createdAt = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        assertNull(Stats.weekReport(emptyList(), exercises, tuesday))
        val old = listOf(set(tuesday.minusDays(7), "bench-press", 80.0), set(tuesday.minusDays(7), "squat", 100.0))
        assertEquals("No workouts this week", Stats.weekReport(old, exercises, tuesday)!!.first)
        val (title, text) = Stats.weekReport(old + set(tuesday, "bench-press", 85.0), exercises, tuesday)!!
        assertEquals("Your week: 1 workout", title)
        assertEquals("850 kg lifted, −950 kg vs last week. New records: Bench Press. Not trained this week: quads.", text)
    }

    @Test fun `nudges after a break only when that is on`() {
        assertEquals("The gym misses you", title(tuesday.minusDays(4), setOf(1)))
        assertNull(title(tuesday.minusDays(3), setOf(1)))
        assertNull(title(tuesday.minusDays(30), setOf(1), away = 0))
        assertNull(title(null, setOf(1)))
    }
}
