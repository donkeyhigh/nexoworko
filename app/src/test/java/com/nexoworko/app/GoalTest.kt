package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Goal
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.ui.ShareCard
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.ParsedSet
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalTest {
    private val parser = CommandParser(Catalog.builtIn)
    private val norwegian = CommandParser(Catalog.builtIn, norwegian = true)
    private val onBench = ParseContext("bench-press", 80.0, 8)
    private fun set(id: Long, session: Long, exercise: String, kg: Double, reps: Int, warmup: Boolean = false) = SetEntry(id, session, exercise, kg, reps, warmup = warmup, createdAt = id)

    @Test fun `a goal can be said in many ways and never logs a set`() {
        val bench100 = Command.SetGoal(ParsedSet("bench-press", 100.0, 1))
        listOf(
            "my goal is 100 kilos in bench press", "goal bench press 100 kilos", "my goal for bench press is 100 kg", "goal is 100 kilos",
            "goal for bench press 100", "set a goal of 100 kilos for bench press", "I want to reach a goal of 100 kilos on bench press",
        ).forEach { assertEquals(it, bench100, parser.parse(it, onBench)) }
        assertEquals(Command.SetGoal(ParsedSet("squat", 120.0, 5)), parser.parse("goal squat 120 kilos for 5 reps", onBench))
        assertEquals(Command.SetGoal(ParsedSet("pull-up", 0.0, 15)), parser.parse("my goal is 15 pull ups", onBench))
        assertEquals(Command.SetGoal(ParsedSet("plank", seconds = 180)), parser.parse("goal plank 3 minutes", onBench))
        assertEquals(bench100, norwegian.parse("målet mitt er 100 kilo i benkpress"))
        for (t in listOf("goal bench press 100 kilos then squat 80 for 5", "goal 5 km in 25 minutes", "goal bench press 8 reps")) assertFalse(t, parser.parse(t, onBench) is Command.Log)
    }

    @Test fun `asking and removing`() {
        assertEquals(Command.AskGoal("bench-press"), parser.parse("how far to my goal", onBench))
        assertEquals(Command.AskGoal("squat"), parser.parse("what is my squat goal", onBench))
        assertEquals(Command.DropGoal("bench-press"), parser.parse("remove my goal", onBench))
        assertEquals(Command.DropGoal("bench-press"), norwegian.parse("fjern målet", onBench))
        assertEquals(Command.Unclear, parser.parse("my goal"))
    }

    @Test fun `progress follows the log`() {
        val g = Goal("bench-press", 100.0, 5, createdAt = 0)
        val sets = listOf(set(1, 1, "bench-press", 90.0, 5), set(2, 1, "bench-press", 100.0, 3), set(3, 1, "bench-press", 100.0, 5, warmup = true))
        assertFalse(g.reached(sets))
        assertEquals(0.9f, g.progress(sets), 0.001f)
        assertEquals("10 kg to go", g.left(sets))
        assertEquals("100 kg × 5", g.describe())
        assertTrue(g.reached(sets + set(4, 2, "bench-press", 102.5, 5)))
        assertEquals("3 reps to go", Goal("pull-up", reps = 15, createdAt = 0).left(listOf(set(5, 1, "pull-up", 0.0, 12))))
        assertEquals("100 kg to go", g.left(emptyList()))
    }

    @Test fun `the shared card holds the lifts and nothing private`() {
        val d = GymData(
            true, sessions = listOf(Session(2, startedAt = 10, endedAt = 10 + 65 * 60_000, fasted = true, name = "Push"), Session(1, startedAt = 1, endedAt = 2)),
            sets = listOf(set(1, 1, "bench-press", 80.0, 8), set(2, 1, "squat", 100.0, 5), set(11, 2, "bench-press", 40.0, 10, warmup = true), set(12, 2, "bench-press", 85.0, 6), set(13, 2, "bench-press", 82.5, 6), set(14, 2, "squat", 100.0, 5)),
            goals = mapOf("squat" to Goal("squat", 100.0, 5, createdAt = 0)), injuries = listOf(Injury(1, "KNEE", "left", createdAt = 1)),
        )
        val c = ShareCard.of(d, 2)!!
        assertEquals("Push · fasted", c.title)
        assertEquals(listOf("1:05" to "hours", "3" to "sets", "1505 kg" to "lifted"), c.stats)
        assertEquals(listOf(ShareCard.Row("Bench Press", "85 kg × 6", "2 sets", "NEW RECORD"), ShareCard.Row("Squat", "100 kg × 5", "1 set", null)), c.rows)
        assertFalse(c.toString().contains("knee", ignoreCase = true))
        assertNull(ShareCard.of(d.copy(sets = emptyList()), 2))
        assertEquals("GOAL REACHED", ShareCard.of(d.copy(goals = mapOf("bench-press" to Goal("bench-press", 85.0, 1, createdAt = 0))), 2)!!.rows[0].badge)
    }

    @Test fun `a long workout keeps what was special`() {
        val ids = Catalog.builtIn.filter { it.muscle.group != "Cardio" }.take(12).map { it.id }
        val old = set(1, 1, ids.last(), 50.0, 5)
        val d = GymData(true, sessions = listOf(Session(2, startedAt = 10, endedAt = 20), Session(1, startedAt = 1, endedAt = 2)), sets = listOf(old) + ids.mapIndexed { i, e -> set(100L + i, 2, e, 60.0, 5) })
        val c = ShareCard.of(d, 2)!!
        assertEquals(8 to 4, c.rows.size to c.more)
        assertEquals("NEW RECORD", c.rows.last().badge)
    }

    @Test fun `goals are in the backup`() {
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), goals = listOf(Goal("squat", 100.0, 5, createdAt = 3)))
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
    }
}
