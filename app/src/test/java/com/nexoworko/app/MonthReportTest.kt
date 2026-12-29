package com.nexoworko.app

import com.nexoworko.app.data.BodyWeight
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Fast
import com.nexoworko.app.data.Reading
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.ui.MonthReport
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.data.Target
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthReportTest {
    private fun at(month: Int, day: Int, hour: Int = 12) = LocalDate.of(2026, month, day).atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val march = LocalDate.of(2026, 3, 1)
    private val sessions = listOf(at(2, 3) to 80.0, at(2, 25) to 80.0, at(3, 4) to 85.0, at(3, 9) to 90.0).mapIndexed { i, (t, kg) ->
        Session(i + 1L, t, t + 3_600_000, fasted = i == 3) to SetEntry(i + 1L, i + 1L, "bench-press", kg, 10, createdAt = t)
    }
    private val data = GymData(
        sessions = sessions.map { it.first }, sets = sessions.map { it.second }, exercises = Catalog.builtIn, loaded = true,
        bodyWeights = listOf(BodyWeight(1, 90.0, at(2, 20)), BodyWeight(2, 89.0, at(3, 2)), BodyWeight(3, 88.5, at(3, 9))),
        fasts = listOf(Fast(1, at(2, 10, 20), at(2, 11, 12)), Fast(2, at(3, 3, 20), at(3, 4, 12)), Fast(3, at(3, 8, 20), at(3, 9, 8))),
    )

    @Test fun `a month that is not over is compared with as many days`() {
        val r = MonthReport.of(data, march, 16, at(3, 10))
        assertTrue(r.running)
        assertEquals(2, r.now.training.workouts); assertEquals("only 1 to 10 February", 1, r.before.training.workouts)
        assertEquals(1750.0, r.now.training.volume, 0.01)
        assertEquals(2, r.now.records.size); assertEquals(1, r.now.fastedWorkouts)
        assertEquals(1 to 2, r.now.score); assertEquals(0, r.before.fasting.days)
        assertEquals(-1.5, r.weight!!.by!!, 0.001)
        assertEquals(LocalDate.of(2026, 2, 11), r.before.until)
    }

    @Test fun `a month that is over is compared in full`() {
        val r = MonthReport.of(data, march, 16, at(4, 1))
        assertFalse(r.running); assertEquals(2, r.before.training.workouts); assertEquals(1, r.before.fasting.days)
        assertEquals("Your March: 2 workouts" to "1750 kg lifted, +150 kg vs the month before. 2 records. Fasted 28 h over 2 days. Weight −1.5 kg.", r.notice())
        // Compared with a longer month, the last days of this one count too.
        assertEquals(LocalDate.of(2026, 3, 1), MonthReport.of(data, march, 16, at(3, 31)).before.until)
        assertTrue(MonthReport.of(data, LocalDate.of(2025, 6, 1), 16, at(4, 1)).empty)
    }

    @Test fun `the picture leaves the weight out until asked`() {
        val r = MonthReport.of(data, march, 16, at(4, 1))
        assertFalse(r.card(data, false).rows.any { it.name == "Weight" })
        assertEquals("−1.5 kg", r.card(data, true).rows.first { it.name == "Weight" }.best)
        assertEquals(listOf("2" to "workouts", "1750" to "kg lifted", "2" to "records"), r.card(data, false).stats)
    }

    @Test fun `one reading is no change`() {
        val one = listOf(Reading(1, 90.0, 500))
        assertNull(MonthReport.change(one, 0L..1000L)!!.first)
        assertNull(MonthReport.change(one, 600L..1000L))
    }

    @Test fun `the report comes on the first, or a little late`() {
        val first = LocalDateTime.of(2027, 1, 1, 10, 0)
        assertEquals(first, Alarms.nextMonth(LocalDateTime.of(2026, 12, 29, 18, 0), ""))
        assertEquals(first, Alarms.nextMonth(first.minusHours(2), "2026-12"))
        assertEquals("the phone was off", first.plusHours(30).plusMinutes(1), Alarms.nextMonth(first.plusHours(30), "2026-12"))
        assertEquals(first.plusMonths(1), Alarms.nextMonth(first.plusMinutes(1), "2027-01"))
        assertEquals(first.plusMonths(1), Alarms.nextMonth(first.plusDays(5), ""))
    }

    @Test fun `voice opens it`() {
        val en = CommandParser(Catalog.builtIn); val no = CommandParser(Catalog.builtIn, norwegian = true)
        listOf("monthly report", "show me my monthly report", "how was my month", "show my month").forEach { assertEquals(it, Command.Open(Target.REPORT), en.parse(it)) }
        listOf("månedsrapport", "vis månedsrapporten").forEach { assertEquals(it, Command.Open(Target.REPORT), no.parse(it)) }
    }
}
