package com.nexoworko.app

import com.nexoworko.app.ai.Coach
import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.PlanItem
import com.nexoworko.app.data.Risk
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Target
import com.nexoworko.app.data.Week
import com.nexoworko.app.data.WeekDay
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.safeHandsFree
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

class CoachTest {
    private val parser = CommandParser(Catalog.builtIn)
    private val norwegian = CommandParser(Catalog.builtIn, norwegian = true)
    private val byId = Catalog.builtIn.associateBy { it.id }
    private fun parse(raw: String, vararg injuries: Injury) = injuries.toList().let { sore ->
        Coach.parse(raw, byId, { Injuries.risk(it, sore) == Risk.AVOID }, { Injuries.alternatives(it, Catalog.builtIn, sore, emptySet()) })
    }

    @Test fun `wishes for a plan or advice go to the coach`() {
        val ctx = ParseContext("bench-press", 80.0, 8)
        listOf(
            "help me set up a workout routine for a beginner. I mainly want to strengthen my core, stomach and back muscles, and also loose some weight. Help me set up a workout routine throughout the week.",
            "my back hurts.. i'm fat..", "I want to lose weight", "make me a workout plan with 3 days a week", "ask the coach",
        ).forEach { assertEquals(it, Command.Coach, parser.parse(it, ctx)) }
        listOf("my back hurts what should i do", "what can I do about my sore knee?", "which exercises are good for my back").forEach { assertEquals(it, Command.Coach, parser.parse(it, ctx)) }
        assertTrue(parser.parse("my back hurts", ctx) is Command.Pain)
        listOf("jeg har vondt i ryggen, hva bør jeg gjøre?", "lag en treningsplan for meg", "jeg vil gå ned i vekt", "jeg er feit og har vondt i ryggen").forEach { assertEquals(it, Command.Coach, norwegian.parse(it, ctx)) }
        listOf("bench press 80 for 8", "same again", "my left shoulder hurts", "next exercise", "I weigh 82 kilos", "my goal is 100 kilos in bench press", "help me").forEach {
            assertFalse(it, parser.parse(it, ctx) == Command.Coach)
        }
        assertEquals(Command.Open(Target.WEEK), parser.parse("my week"))
        assertEquals(Command.Open(Target.WEEK), norwegian.parse("ukeplanen min"))
        assertFalse(Command.Coach.safeHandsFree)
        listOf("help me get it better", "yes please", "hjelp meg å bli bedre").forEach { assertEquals(it, true, Coach.wantsHelp(it)) }
        listOf("just avoid it", "avoid back exercises", "help me avoid it", "no", "bare unngå det").forEach { assertEquals(it, false, Coach.wantsHelp(it)) }
        assertNull(Coach.wantsHelp("bench press 80 for 8"))
        assertNotNull(parser.pain("my back hurts.. i'm fat.."))
        // A question about pain is for the coach, and one's own pain is noted as well.
        listOf(
            "my back hurts, what should I do?", "can I bench with a sore shoulder", "why does my knee hurt when I squat", "is it ok to deadlift with my back pain",
            "my left shoulder has been hurting since last week and I don't know if it is serious, how do I train around it",
        ).forEach { assertEquals(it, Command.Coach, parser.parse(it, ctx)) }
        listOf("my back hurts, what should I do?", "why does my knee hurt", "my left shoulder hurts and it started last week after the bench press, how do I train around it").forEach { assertNotNull(it, parser.pain(it)) }
        listOf("can deadlifts cause back pain?", "how do I avoid knee injuries").forEach { assertEquals(it, Command.Coach, parser.parse(it, ctx)); assertNull(it, parser.pain(it)) }
        assertEquals(Command.Coach, norwegian.parse("jeg har vondt i ryggen, hvordan kan jeg trene", ctx))
        assertNotNull(norwegian.pain("jeg har vondt i ryggen, hva bør jeg gjøre?"))
        listOf("my back hurts", "I hurt my knee", "bench press hurts my shoulder").forEach { assertTrue(it, parser.parse(it, ctx) is Command.Pain) }
    }

    private val answer = """Sure! {"reply":"Start easy.","exercises":["plank","nonsense"],"week":[
        {"day":1,"title":"Core and back","goal":"Hold every plank","exercises":[
            {"id":"plank","sets":3,"reps":0,"seconds":30,"or":"side-plank"},{"id":"deadlift","sets":3,"reps":8,"or":"lat-pulldown"},
            {"id":"nonsense","sets":3,"reps":8},{"id":"walking","sets":3,"seconds":1200},{"id":"lat-pulldown","sets":99,"reps":999}]},
        {"day":2,"title":"Rest","goal":"Walk 20 minutes","exercises":[]},{"day":9,"title":"x"}]}"""

    @Test fun `a week is checked and always has seven days`() {
        val r = parse(answer)!!
        assertEquals(listOf("plank"), r.exercises)
        val week = r.week!!
        assertEquals((1..7).toList(), week.map { it.day })
        assertEquals(
            listOf(PlanItem("plank", 3, 0, 30, "side-plank"), PlanItem("deadlift", 3, 8), PlanItem("walking", 1, 0, 1200), PlanItem("lat-pulldown", 10, 50)),
            week[0].list,
        )
        assertEquals("Walk 20 minutes", week[1].goal)
        assertEquals("Rest day", week[6].title)
        assertNull(parse("no json"))
        assertNull(parse("""{"reply":"","week":[{"day":1,"exercises":[{"id":"nonsense"}]}]}"""))
        assertNull(parse("""{"reply":"Hi","week":null}""")!!.week)
    }

    @Test fun `nothing that loads a sore back gets through`() {
        val sore = Injury(1, "BACK", createdAt = 1)
        val r = parse("""{"reply":"ok","exercises":["deadlift"],"week":[{"day":1,"exercises":[{"id":"deadlift","reps":8},{"id":"good-morning","reps":8},{"id":"plank","seconds":30,"or":"deadlift"}]}]}""", sore)!!
        assertTrue(r.exercises.isEmpty())
        val ids = r.week!!.flatMap { d -> d.list.flatMap { listOf(it.id, it.or) } }.filter { it.isNotEmpty() }
        assertTrue(ids.isNotEmpty())
        ids.forEach { assertFalse(it, Injuries.risk(byId.getValue(it), listOf(sore)) == Risk.AVOID) }
    }

    @Test fun `choices are settled one by one, by voice too`() {
        val week = listOf(WeekDay(1, "Core", "").with(listOf(PlanItem("plank", 3, 0, 30, "side-plank"), PlanItem("crunch", 3, 10, or = "dead-bug"))))
        val (day, item) = Week.choice(week)!!
        val a = byId.getValue(item.id)
        val b = byId.getValue(item.or)
        assertEquals("side-plank", Coach.choose("side plank please", a, b, parser.findExercise("side plank please")))
        assertEquals("side-plank", Coach.choose("the second one", a, b, null))
        assertEquals("plank", Coach.choose("first", a, b, null))
        assertNull(Coach.choose("make Friday shorter", a, b, null))
        assertTrue(Coach.leaves("You choose") && Coach.leaves("pick the rest for me") && Coach.leaves("velg resten for meg"))
        assertFalse(Coach.leaves("make Friday shorter"))
        val next = Week.pick(week, day.day, item, b)
        assertEquals("side-plank", next[0].list[0].id)
        assertEquals(PlanItem("dead-bug", 3, 10), Week.pick(week, 1, item, byId.getValue("dead-bug"))[0].list[0])
        assertEquals("crunch", Week.choice(next)!!.second.id)
        assertNull(Week.choice(Week.settle(next)))
    }

    @Test fun `progress counts this week, and a day trained late counts where it belongs`() {
        val today = LocalDate.of(2026, 12, 30) // Wednesday
        fun at(d: LocalDate) = d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val mon = WeekDay(1, "Core", "").with(listOf(PlanItem("plank", 2, 0, 30), PlanItem("walking", 1, 0, 1200)))
        val wed = WeekDay(3, "Back", "").with(listOf(PlanItem("plank", 2, 0, 30)))
        val week = listOf(mon, wed)
        val sessions = listOf(Session(1, at(today), name = mon.session), Session(2, at(today.minusDays(7)))).associateBy { it.id }
        fun set(id: Long, session: Long, e: String, sec: Int, day: LocalDate) = SetEntry(id, session, e, seconds = sec, createdAt = at(day))
        val sets = listOf(set(1, 1, "plank", 30, today), set(2, 1, "plank", 30, today), set(3, 1, "plank", 30, today), set(4, 1, "walking", 600, today), set(5, 2, "plank", 30, today.minusDays(7)))
        fun progress(d: WeekDay, s: List<SetEntry>) = Week.progress(d, Week.sets(d, week, s, sessions, today))
        assertEquals(2 to 3, progress(mon, sets))
        assertEquals(3 to 3, progress(mon, sets + set(6, 1, "walking", 600, today)))
        assertEquals(0 to 2, progress(wed, sets))
        assertFalse(Week.rested(mon.copy(doneOn = today.minusDays(7).toEpochDay()), today))
        assertTrue(Week.rested(mon.copy(doneOn = today.toEpochDay()), today))
    }

    @Test fun `reminder names the day and the backup keeps the week`() {
        val d = WeekDay(3, "Back", "Row with a straight back").with(listOf(PlanItem("plank", 2, 0, 30)))
        assertEquals("Today: Back" to "Row with a straight back", Alarms.reminderText(LocalDate.of(2026, 12, 30), null, setOf(3), 4, d))
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), week = listOf(d))
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
    }
}
