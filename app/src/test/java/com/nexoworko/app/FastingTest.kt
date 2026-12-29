package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Fast
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Session
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FastingTest {
    private val day = LocalDate.of(2026, 3, 10)
    private fun at(d: Int, h: Int, m: Int = 0) = day.plusDays(d.toLong()).atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val now = at(1, 18)
    private val night = Fast(1, at(0, 20), at(1, 12, 20))
    private fun range(d: Int, days: Long = 1) = Fasting.bounds(day.plusDays(d.toLong()), day.plusDays(d + days))

    @Test fun `a fast through the night is split over the days but plotted whole where it ended`() {
        assertEquals(4 * Fasting.HOUR, Fasting.total(range(0), listOf(night), now))
        assertEquals(12 * Fasting.HOUR + 20 * Fasting.MINUTE, Fasting.total(range(1), listOf(night), now))
        assertEquals(night.length(now), Fasting.total(range(0, 7), listOf(night), now))
        assertEquals(emptyList<Int>(), Fasting.hours(day, listOf(night), now))
        assertEquals(listOf(16), Fasting.hours(day.plusDays(1), listOf(night), now))
        val (a, b) = Fasting.parts(range(0), listOf(night), now).single()
        assertEquals(20 / 24f, a, 0.001f); assertEquals(1f, b, 0.001f)
        assertEquals(1, Fasting.within(range(0), listOf(night), now).size)
        assertTrue(Fasting.within(range(2), listOf(night), now).isEmpty())
    }

    @Test fun `the running fast counts until now, on today`() {
        val running = Fast(2, at(1, 14, 40))
        assertEquals(listOf(16, 3), Fasting.hours(day.plusDays(1), listOf(running, night), now))
        assertEquals(3 * Fasting.HOUR + 20 * Fasting.MINUTE, running.length(now))
        assertTrue(running.covers(now)); assertFalse(night.covers(now))
    }

    @Test fun `the start can move while it runs, but not into another fast`() {
        val running = Fast(2, at(1, 16))
        val all = listOf(running, night)
        assertNull(Fasting.problem(running.copy(startedAt = at(1, 13)), all, now))
        assertNull("they may touch", Fasting.problem(running.copy(startedAt = at(1, 12, 20)), all, now))
        assertNotNull(Fasting.problem(running.copy(startedAt = at(1, 11)), all, now))
        assertNotNull(Fasting.problem(running.copy(startedAt = at(1, 19)), all, now))
        assertNotNull(Fasting.problem(night.copy(endedAt = null), all, now))
        assertNotNull(Fasting.problem(Fast(startedAt = at(1, 10), endedAt = at(1, 9)), emptyList(), now))
        assertNotNull(Fasting.problem(Fast(startedAt = at(1, 10), endedAt = at(1, 19)), emptyList(), now))
        assertNull("before both", Fasting.problem(Fast(startedAt = at(-1, 20), endedAt = at(0, 12)), all, now))
    }

    @Test fun `totals follow the days in the calendar`() {
        val all = listOf(Fast(3, at(1, 14)), night, Fast(4, at(-5, 20), at(-4, 10)))
        val t = Fasting.totals(day.minusDays(7), day.plusDays(2), all, now)
        assertEquals("two fasts ended the same day", 2, t.days)
        assertEquals(all.sumOf { it.length(now) }, t.time)
        assertEquals("17 h", Fasting.hoursText(t.perDay))
        assertEquals(0, Fasting.totals(day.plusDays(3), day.plusDays(4), all, now).perDay)
    }

    @Test fun `the goal counts down and is reached on the minute`() {
        val run = Fast(2, at(1, 2))
        assertEquals(at(1, 18), Fasting.goalAt(run, 16))
        assertEquals("1 min left", Fasting.left(run, 16, at(1, 17, 59) + 1))
        assertEquals("2 h left", Fasting.left(run, 18, now))
        assertNull(Fasting.left(run, 16, now)); assertTrue(Fasting.reached(run, 16, now)); assertFalse(Fasting.reached(run, 16, now - 1))
    }

    @Test fun `score and streak follow the goal`() {
        val list = listOf(Fast(1, at(-3, 20), at(-2, 12)), Fast(2, at(-2, 20), at(-1, 12)), Fast(3, at(-1, 20), at(0, 8)), night, Fast(5, at(1, 14)))
        assertEquals("the running one is left out", 3 to 4, Fasting.score(range(-3, 7), list, 16, now))
        assertEquals(4 to 4, Fasting.score(range(-3, 7), list, 12, now))
        assertEquals(1, Fasting.streak(list, 16, now)); assertEquals(4, Fasting.streak(list, 12, now))
        assertEquals("not broken before the day is over", 1, Fasting.streak(listOf(night), 16, at(2, 9)))
        assertEquals(0, Fasting.streak(listOf(night), 16, at(3, 9)))
    }

    @Test fun `voice sets the goal and asks what is left`() {
        val en = CommandParser(Catalog.builtIn); val no = CommandParser(Catalog.builtIn, norwegian = true)
        listOf("fasting goal 18 hours", "set my fasting goal to 18 hours", "my goal is to fast for 18 hours", "fast goal eighteen").forEach { assertEquals(it, Command.FastGoal(18), en.parse(it)) }
        listOf("fastemål 18 timer", "sett fastemålet til 18 timer").forEach { assertEquals(it, Command.FastGoal(18), no.parse(it)) }
        listOf("how long left of my fast", "when is my fast done", "what is my fasting goal", "how long until I can stop fasting").forEach { assertEquals(it, Command.Fast(null), en.parse(it)) }
        assertEquals(Command.Fast(null), no.parse("når er fasten ferdig"))
        assertTrue(en.parse("goal 100 kilos bench press") is Command.SetGoal)
    }

    @Test fun `durations are easy to read`() {
        assertEquals("16 h 20 min", Fasting.describe(night.length(now)))
        assertEquals("16 h", Fasting.describe(16 * Fasting.HOUR))
        assertEquals("0 min", Fasting.describe(0))
        assertEquals("26:05:09", Fasting.clock(26 * Fasting.HOUR + 5 * Fasting.MINUTE + 9_000))
    }

    @Test fun `voice starts, stops and asks`() {
        val en = CommandParser(Catalog.builtIn)
        val no = CommandParser(Catalog.builtIn, norwegian = true)
        for (s in listOf("start fasting", "start my fast", "I started fasting now")) assertEquals(s, Command.Fast(true), en.parse(s))
        for (s in listOf("stop fasting", "end my fast", "break the fast", "I stopped fasting")) assertEquals(s, Command.Fast(false), en.parse(s))
        for (s in listOf("how long have I fasted", "how long have I been fasting")) assertEquals(s, Command.Fast(null), en.parse(s))
        assertEquals(Command.Fast(true), no.parse("start fasten")); assertEquals(Command.Fast(false), no.parse("stopp fasten")); assertEquals(Command.Fast(null), no.parse("hvor lenge har jeg fastet"))
        assertEquals("marks the workout as before", Command.Fasted(true), en.parse("I'm fasting"))
        assertEquals(Command.Fasted(false), no.parse("ikke fastende"))
    }

    @Test fun `a fast started back in time turns the workouts after it to fasted`() {
        val s = Session(7, at(1, 10), at(1, 11))
        val first = mapOf(7L to at(1, 10, 20))
        fun marked(old: Fast?, new: Fast?, s: Session) = Fasting.marked(old, new, listOf(s), first).map { it.fasted }
        assertEquals("before the workout", listOf(true), marked(null, Fast(1, at(1, 8)), s))
        assertEquals("after it was opened, but before the first set", listOf(true), marked(null, Fast(1, at(1, 10, 10)), s))
        assertEquals("after the first set", emptyList<Boolean>(), marked(null, Fast(1, at(1, 10, 30)), s))
        assertEquals("moved to before it", listOf(true), marked(Fast(1, at(1, 12)), Fast(1, at(1, 9)), s))
        assertEquals("moved to after it", listOf(false), marked(Fast(1, at(1, 9)), Fast(1, at(1, 12)), s.copy(fasted = true)))
        assertEquals("removed", listOf(false), marked(Fast(1, at(1, 9)), null, s.copy(fasted = true)))
        assertEquals("a no by hand stays when the fast still covers it", emptyList<Boolean>(), marked(Fast(1, at(1, 9)), Fast(1, at(1, 8)), s))
        assertEquals("ending it later changes nothing", emptyList<Boolean>(), marked(Fast(1, at(1, 9)), Fast(1, at(1, 9), at(1, 10, 5)), s.copy(fasted = true)))
    }

    @Test fun `fasts survive a backup and old backups have none`() {
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), fasts = listOf(night, Fast(2, now)))
        assertEquals(b.fasts, Json.decodeFromString<Backup>(Json.encodeToString(b)).fasts)
        assertTrue(Json.decodeFromString<Backup>("""{"createdAt":1,"sessions":[],"sets":[]}""").fasts.isEmpty())
    }
}
