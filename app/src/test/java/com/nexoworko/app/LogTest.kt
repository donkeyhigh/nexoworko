package com.nexoworko.app

import com.nexoworko.app.data.capital
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.MonthStats
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.ParsedSet
import com.nexoworko.app.voice.SaidTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writing down what is already done. */
class LogTest {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 12, 29) // Tuesday
    private fun at(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private val now = at(today, 20)
    private val parser = CommandParser(Catalog.builtIn)
    private val no = CommandParser(Catalog.builtIn, norwegian = true)

    private fun split(text: String, at: Long = now): Pair<String, LocalDateTime>? =
        SaidTime.split(text, at, zone)?.let { it.text.replace(Regex("\\s+"), " ") to java.time.Instant.ofEpochMilli(it.at.time).atZone(zone).toLocalDateTime() }
    private fun moment(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m)

    @Test fun `times in English`() {
        val y = today.minusDays(1)
        mapOf(
            "yesterday at 6 pm I did bench 80 for 8" to moment(y, 18), "bench 80 for 8 yesterday at 18:30" to moment(y, 18, 30), "bench 80 for 8 yesterday" to moment(y, 17),
            "yesterday at 80 for 8" to moment(y, 17), "yesterday morning bench 80 for 8" to moment(y, 8), "last night bench 80 for 8" to moment(y, 19),
            "bench 80 for 8 this morning" to moment(today, 8), "bench 80 for 8 at 7 am" to moment(today, 7), "bench 80 for 8 two hours ago" to moment(today, 18),
            "half an hour ago I did 12 squats" to moment(today, 19, 30), "on monday bench 80 for 8" to moment(y, 17), "last tuesday bench 80 for 8" to moment(today.minusDays(7), 17),
            "3 days ago at 6 bench 80 for 8" to moment(today.minusDays(3), 18), "bench 80 for 8 at 11 pm" to moment(y, 23), "day before yesterday bench 80 for 8" to moment(today.minusDays(2), 17),
            "bench 80 for 8 at 6 o'clock" to moment(today, 18),
        ).forEach { (said, time) -> assertEquals(said, time, split(said)?.second) }
        assertEquals("bench 80 for 8", split("bench 80 for 8 yesterday at 6 pm")!!.first)
    }

    @Test fun `times in Norwegian`() {
        val y = today.minusDays(1)
        mapOf(
            "i går klokka 18 benkpress 80 kilo 8 reps" to moment(y, 18), "benkpress 80 kilo 8 reps i går kveld" to moment(y, 19), "i forgårs tok jeg benkpress 80 kilo 8 reps" to moment(today.minusDays(2), 17),
            "for to timer siden benkpress 80 kilo 8 reps" to moment(today, 18), "for en halvtime siden benkpress 80 kilo 8 reps" to moment(today, 19, 30), "på mandag benkpress 80 kilo 8 reps" to moment(y, 17),
            "benkpress 80 kilo 8 reps i dag tidlig" to moment(today, 8), "for 3 dager siden kl 18:30 benkpress 80 kilo 8 reps" to moment(today.minusDays(3), 18, 30), "i morges benkpress 80 kilo 8 reps" to moment(today, 8),
        ).forEach { (said, time) -> assertEquals(said, time, split(said)?.second) }
        assertEquals("benkpress 80 kilo 8 reps", split("benkpress 80 kilo 8 reps i går kl. 18")!!.first)
        val c = no.parse("i går klokka 18 tok jeg benkpress 80 kilo 8 reps")
        assertEquals(listOf(ParsedSet("bench-press", 80.0, 8)), (c as Command.Log).sets)
        assertNotNull(c.at)
    }

    @Test fun `weights and questions are no times`() {
        for (s in listOf("bench press at 80 for 8", "8 reps at 80", "bench 80 for 8", "same as yesterday", "what did I do yesterday", "samme som i går", "hva gjorde jeg i går", "how many days since monday", "fast since yesterday at 8 pm"))
            assertNull(s, split(s))
        // Never in the future.
        assertEquals(moment(today, 20), split("bench 80 for 8 tonight at 11 pm today")?.second)
        assertEquals(Command.Log(listOf(ParsedSet("bench-press", 80.0, 8))), parser.parse("bench press at 80 for 8"))
    }

    @Test fun `sentences from the wish list`() {
        assertEquals(listOf(ParsedSet("dumbbell-shoulder-press", 15.0, 8)), (parser.parse("Shoulder dumbell press 15kg, 8 reps") as Command.Log).sets)
        assertEquals(listOf(ParsedSet("dumbbell-shoulder-press", 15.0, 8)), (parser.parse("shoulder dumbbell press 15 kg 8 reps") as Command.Log).sets)
        val d = parser.parse("just did 12 sets of barbells, 15kg each") as Command.Draft
        assertNull(d.exerciseId); assertEquals(12, d.reps); assertEquals(1, d.sets); assertEquals(15.0, d.weightKg); assertEquals("barbell", d.said)
        // The exercise before is no answer to which one it was.
        assertNull((parser.parse("12 sets of barbells, 15 kg each", ParseContext("squat", 80.0, 5)) as Command.Draft).exerciseId)
        assertEquals(listOf(ParsedSet("squat", 60.0, 12)), (parser.parse("12 sets of squats 60 kg") as Command.Log).sets)
        assertEquals(Command.Draft("bench-press", 80.0, null, 3), parser.parse("3 sets of bench at 80"))
        assertEquals("yesterday", "bench-press", (parser.parse("yesterday I did bench press") as Command.Draft).exerciseId)
    }

    @Test fun `asks about an unknown name and knows it next time`() {
        val d = parser.unnamed("zercher thing 60 kg 8 reps")!!
        assertNull(d.exerciseId); assertEquals(60.0, d.weightKg); assertEquals(8, d.reps); assertTrue(d.said.isNotEmpty())
        for (s in listOf("what should I do next with 3 sets", "I want more 10", "")) assertNull(s, parser.unnamed(s))
        val taught = CommandParser(Catalog.builtIn, learned = listOf("barbell" to "barbell-curl", d.said to "squat"))
        assertEquals(listOf(ParsedSet("barbell-curl", 15.0, 12)), (taught.parse("12 sets of barbells, 15 kg each") as Command.Log).sets)
        assertEquals(listOf(ParsedSet("squat", 60.0, 8)), (taught.parse("zercher thing 60 kg 8 reps") as Command.Log).sets)
        assertEquals("a named exercise wins", listOf(ParsedSet("barbell-row", 60.0, 8)), (taught.parse("barbell row 60 kg 8 reps") as Command.Log).sets)
        assertEquals("used with, not done", "squat", (taught.parse("squats with barbell 60 kg 8 reps") as Command.Log).sets.single().exerciseId)
    }

    private fun set(id: Long, session: Long, at: Long, e: String = "squat", kg: Double = 100.0, reps: Int = 5) = SetEntry(id, session, e, kg, reps, createdAt = at)

    @Test fun `three hours make a new workout`() {
        val sessions = listOf(Session(1, at(today, 8), at(today, 9)), Session(2, at(today, 16), at(today, 17)))
        val sets = mapOf(1L to listOf(set(1, 1, at(today, 8)), set(2, 1, at(today, 9))), 2L to listOf(set(3, 2, at(today, 16)), set(4, 2, at(today, 17))))
        fun into(h: Int, m: Int = 0) = WorkoutLog.sessionFor(at(today, h, m), sessions) { sets[it].orEmpty() }?.id
        assertEquals(1L, into(8, 30)); assertEquals(1L, into(12)); assertNull(into(12, 1)); assertNull(into(12, 59)); assertEquals(2L, into(13)); assertEquals(2L, into(20)); assertNull(into(20, 1)); assertEquals(1L, into(5))
        assertNull(into(4, 59))
        // Written by hand with a later end, which then counts.
        val long = listOf(Session(1, at(today, 8), at(today, 11)))
        assertEquals(1L, WorkoutLog.sessionFor(at(today, 14), long) { listOf(set(1, 1, at(today, 8))) }?.id)
    }

    @Test fun `equal sets share a line`() {
        val l = WorkoutLog.lines(listOf(set(1, 1, 1), set(2, 1, 2), set(3, 1, 3, reps = 4), set(4, 1, 4)))
        assertEquals(listOf(listOf(1L, 2L), listOf(3L), listOf(4L)), l.map { x -> x.map { it.id } })
    }

    @Test fun `the month tells highs, and lows only with enough to go by`() {
        val month = YearMonth.of(2026, 12)
        val byId = Catalog.builtIn.associateBy { it.id }
        var id = 0L
        fun day(d: LocalDate, e: String, kg: Double) = set(++id, d.toEpochDay(), at(d, 18), e, kg)
        val old = (1L..4L).flatMap { listOf(day(LocalDate.of(2026, 11, (it * 5).toInt()), "squat", 100.0), day(LocalDate.of(2026, 11, (it * 5).toInt()), "bench-press", 80.0)) }
        val new = (1..3).map { day(LocalDate.of(2026, 12, it * 7), "squat", 80.0 + it) } + day(LocalDate.of(2026, 12, 22), "deadlift", 100.0) + day(LocalDate.of(2026, 12, 26), "deadlift", 120.0)
        val s = MonthStats.of(month, old + new, byId, today)!!
        assertEquals(9, s.total); assertEquals(5, s.workouts)
        assertEquals("squat" to 3, s.often.first())
        assertEquals(listOf("deadlift"), s.records.map { it.set.exerciseId }.distinct())
        assertEquals(listOf(Triple("bench-press", 0, 4)), s.rare)
        assertEquals(listOf("squat"), s.weaker.map { it.first })
        assertEquals(5 / (29 / 7.0), s.weekly, 0.01)
        val early = MonthStats.of(month, old + new.take(1), byId, LocalDate.of(2026, 12, 8))!!
        assertTrue(early.rare.isEmpty() && early.weaker.isEmpty())
        assertNull(MonthStats.of(month, emptyList(), byId, today))
    }

    @Test fun `quick choices are what is done in most workouts`() {
        val d = GymData(true, exercises = Catalog.builtIn, sets = listOf(set(1, 1, 1), set(2, 1, 2), set(3, 1, 3), set(4, 1, 4, "bench-press"), set(5, 2, 5, "bench-press")))
        assertEquals(listOf("bench-press", "squat"), d.often(5).map { it.id })
        val hints = d.hints(Command.Draft(null, 15.0, 12, said = "barbell"))
        assertEquals("squat was done last of those with a barbell", "bench-press", hints.first().second.exerciseId)
        assertTrue(hints.all { h -> d.exerciseById.getValue(h.second.exerciseId!!).equipment == com.nexoworko.app.data.Equipment.BARBELL })
    }

    @Test fun `sets of an exercise take the numbers after it as weight and reps`() {
        val five = List(3) { ParsedSet("squat", 60.0, 5) }
        for (t in listOf("3 sets of squat 60 5", "3 sets of squat 60 x 5", "3 sets of squat 60 for 5", "3 sets of squats 60 5 reps", "squat 3 sets of 5 at 60 kilos", "3 sets of 5 squats at 60 kilos", "3 sets of squat 5 reps 60 kilos"))
            assertEquals(t, five, (parser.parse(t) as? Command.Log)?.sets)
        assertEquals("the smaller one first is the reps", five, (parser.parse("3 sets of squat 5 at 60") as? Command.Log)?.sets)
    }

    @Test fun `small texts begin with a capital, and units do not`() {
        assertEquals("Say what you did", "say what you did".capital()); assertEquals("Årets", "årets".capital())
        for (t in listOf("kg barbell", "80 kg", "", "nexoworko is dark")) assertEquals(t, t.capital())
    }
}
