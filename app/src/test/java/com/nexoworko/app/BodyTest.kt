package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.BodyGoal
import com.nexoworko.app.data.BodyPlan
import com.nexoworko.app.data.Change
import com.nexoworko.app.data.DistanceUnit
import com.nexoworko.app.data.Effort
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.Measurement
import com.nexoworko.app.data.Target
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.calendar.Agenda
import com.nexoworko.app.calendar.Entry
import com.nexoworko.app.calendar.PhoneCalendar
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.PlanItem
import com.nexoworko.app.data.PlanMaker
import com.nexoworko.app.data.Risk
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.WeekDay
import com.nexoworko.app.ui.GymData
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyTest {
    private val today = LocalDate.of(2026, 12, 29)
    private val weight = Change(Measure.WEIGHT, 90.0, 84.0)
    private val waist = Change(Measure.WAIST, 100.0, 92.0)

    @After fun metric() { Units.distance = DistanceUnit.METRIC }

    @Test fun `more effort is faster, and the slowest change decides`() {
        assertEquals(6 / 0.45, BodyPlan.weeks(listOf(weight), 1.0), 0.001)
        assertEquals(16.0, BodyPlan.weeks(listOf(weight, waist), 1.0), 0.001)
        assertEquals(today.plusWeeks(32), BodyPlan.end(listOf(weight, waist), Effort.LOW, today))
        assertEquals(today.plusWeeks(8), BodyPlan.end(listOf(weight, waist), Effort.INTENSE, today))
    }

    @Test fun `nobody is told to lose more than one percent or one kilo a week`() {
        for (kg in listOf(50.0, 80.0, 120.0, 200.0)) {
            val week = BodyPlan.rate(Change(Measure.WEIGHT, kg, kg - 5)) * Effort.INTENSE.factor
            assertTrue("$kg: $week", week <= 1.0001 && week <= kg * 0.010001)
        }
    }

    @Test fun `a date gives the least effort, or says it is too fast`() {
        val both = listOf(weight, waist)
        assertEquals(Effort.LOW, BodyPlan.effortFor(both, today, today.plusWeeks(40)))
        assertEquals(Effort.MEDIUM, BodyPlan.effortFor(both, today, today.plusWeeks(16)))
        assertEquals(Effort.HIGH, BodyPlan.effortFor(both, today, today.plusWeeks(11)))
        assertEquals(Effort.INTENSE, BodyPlan.effortFor(both, today, today.plusWeeks(8)))
        assertNull(BodyPlan.effortFor(both, today, today.plusWeeks(7)))
        assertEquals("0.5 kg", BodyPlan.amount(weight, 12.0, 7.0))
        assertEquals("0.07 kg", BodyPlan.amount(weight, 12.0, 1.0))
    }

    @Test fun `unhealthy goals are turned down`() {
        assertNull(BodyPlan.problem(listOf(weight, waist), 180.0))
        assertNotNull(BodyPlan.problem(listOf(weight), null))
        assertTrue(BodyPlan.problem(listOf(Change(Measure.WEIGHT, 65.0, 55.0)), 180.0)!!.contains("60 kg"))
        assertNotNull(BodyPlan.problem(listOf(Change(Measure.WAIST, 80.0, 60.0)), 180.0))
        assertNotNull(BodyPlan.problem(listOf(Change(Measure.ARM, 35.0, 350.0)), null))
        assertNull(BodyPlan.problem(listOf(Change(Measure.ARM, 35.0, 38.0), Change(Measure.WEIGHT, 70.0, 74.0)), null))
    }

    @Test fun `progress and units`() {
        assertEquals(0.5f, weight.progress(87.0), 0.001f)
        assertFalse(weight.reached(84.5))
        assertTrue(weight.reached(83.0))
        assertTrue(Change(Measure.ARM, 35.0, 38.0).reached(38.0))
        assertEquals("92 cm", Measure.WAIST.describe(92.0))
        Units.distance = DistanceUnit.IMPERIAL
        assertEquals("36.2 in", Measure.WAIST.describe(92.0))
        assertEquals(92.0, Measure.WAIST.stored(92.0 / 2.54), 0.0001)
    }

    @Test fun `the goal becomes a week around what hurts`() {
        val byId = Catalog.builtIn.associateBy { it.id }
        PlanMaker.all.forEach { assertTrue(it, it in byId) }
        for (sore in listOf(emptyList(), listOf(Injury(1, "KNEE", createdAt = 1)), listOf(Injury(1, "BACK", createdAt = 1)))) for (e in Effort.entries) {
            val g = BodyGoal.of(listOf(weight), e, today, today.plusWeeks(9))
            val week = PlanMaker.week(g, byId, { Injuries.risk(it, sore) == Risk.AVOID }, { Injuries.alternatives(it, Catalog.builtIn, sore, emptySet()) })
            assertEquals((1..7).toList(), week.map { it.day })
            assertEquals(e.workouts, week.count { it.list.isNotEmpty() })
            assertTrue(week.all { it.goal.contains("${e.minutes} minute") })
            week.filter { it.list.isNotEmpty() }.forEach { d -> assertTrue("$sore ${d.title}", d.list.size >= 3) }
            week.flatMap { it.list }.forEach { assertFalse(it.id, Injuries.risk(byId.getValue(it.id), sore) == Risk.AVOID) }
        }
    }

    @Test fun `a new injury is planned around`() {
        val byId = Catalog.builtIn.associateBy { it.id }
        val week = listOf(WeekDay(1, "Legs", "Move").with(listOf(PlanItem("squat", 3, 10), PlanItem("lat-pulldown", 3, 10))), WeekDay(2, "Arms", "Move").with(listOf(PlanItem("dumbbell-curl", 3, 10))))
        val sore = listOf(Injury(1, "KNEE", createdAt = 1))
        val new = PlanMaker.around(week, byId, { Injuries.risk(it, sore) == Risk.AVOID }, { Injuries.alternatives(it, Catalog.builtIn, sore, emptySet()) })
        assertFalse(new[0].list.any { Injuries.risk(byId.getValue(it.id), sore) == Risk.AVOID })
        assertTrue(new[0].list.any { it.id == "lat-pulldown" })
        assertEquals(week[1], new[1])
    }

    @Test fun `the plan stops at the goal and aims evenly on the way`() {
        val g = BodyGoal.of(listOf(weight), Effort.HIGH, today, today.plusWeeks(6))
        val week = (1..7).map { WeekDay(it, "Day $it", "Move") }
        assertEquals("Day 2", PlanMaker.on(today.plusWeeks(6), week, g)?.title)
        assertNull(PlanMaker.on(today.plusWeeks(6).plusDays(1), week, g))
        assertNotNull(PlanMaker.on(today.plusYears(1), week, null))
        assertEquals(listOf(null, 1, null, 2), listOf(0L, 7L, 8L, 14L).map { PlanMaker.measuring(today.plusDays(it), g) })
        assertEquals(87.0, PlanMaker.aim(today.plusWeeks(3), g).single().second, 0.001)
    }

    @Test fun `an opened workout without sets keeps the plan for today`() {
        val now = today.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val week = (1..7).map { WeekDay(it, "Day $it", "Move").with(listOf(PlanItem("plank", 3, seconds = 30))) }
        fun planned(sets: List<SetEntry>) = Agenda.entries(GymData(true, sessions = listOf(Session(1, now)), sets = sets, week = week), 17 * 60, today).any { it.weekly && it.date == today }
        assertTrue(planned(emptyList()))
        assertFalse(planned(listOf(SetEntry(1, 1, "plank", seconds = 30, createdAt = now))))
    }

    @Test fun `the phone calendar gets workouts and plan but no body measurements`() {
        fun at(d: LocalDate, h: Int) = d.atTime(h, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val week = (1..7).map { WeekDay(it, "Day $it", "Move").with(if (it % 2 == 1) listOf(PlanItem("plank", 3, seconds = 30)) else emptyList()) }
        val d = GymData(
            true, sessions = listOf(Session(1, at(today, 10), at(today, 11), name = "Push"), Session(2, at(today.minusDays(500), 10), at(today.minusDays(500), 11))),
            sets = listOf(SetEntry(1, 1, "bench-press", 80.0, 8, createdAt = at(today, 10)), SetEntry(2, 2, "bench-press", 80.0, 8, createdAt = 5)),
            week = week, bodyGoal = BodyGoal.of(listOf(weight), Effort.HIGH, today, today.plusWeeks(6)),
        )
        val e = Agenda.entries(d, 17 * 60, today)
        assertEquals(Entry("✓ Push", "Bench Press: 80 kg × 8, 1 set", today, 600, 60), e.first())
        // Trained today already, so the plan starts tomorrow.
        assertEquals((1L..7L).map { today.plusDays(it) }, e.filter { it.title.startsWith("Day") }.map { it.date })
        assertEquals(1020, e.first { it.title == "Day 3" }.minute)
        assertNull(e.first { it.title == "Day 4" }.minute)
        assertEquals(1, e.count { it.title == "Weigh and measure" })
        assertEquals(today.plusWeeks(6), e.single { it.title == "Goal day" }.date)
        assertFalse(e.toString().contains("84") || e.toString().contains("90 kg"))
        assertEquals("FREQ=WEEKLY;UNTIL=20270209T215959Z", PhoneCalendar.rule(e.first { it.title == "Day 3" }, ZoneId.of("UTC+2")))
        assertEquals("FREQ=WEEKLY;UNTIL=20270209", PhoneCalendar.rule(e.first { it.title == "Day 4" }))
    }

    @Test fun `opens by voice and stays in the backup`() {
        val parser = CommandParser(Catalog.builtIn)
        assertEquals(Command.Open(Target.BODY), parser.parse("my body goals"))
        assertEquals(Command.Open(Target.BODY), CommandParser(Catalog.builtIn, norwegian = true).parse("kroppsmål"))
        val g = BodyGoal.of(listOf(weight), Effort.HIGH, today, today.plusWeeks(9))
        assertEquals(listOf(weight), g.list)
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), bodyGoal = listOf(g), measurements = listOf(Measurement(1, "WAIST", 100.0, 2)))
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
    }
}
