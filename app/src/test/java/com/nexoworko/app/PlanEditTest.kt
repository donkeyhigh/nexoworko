package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.InjuryNote
import com.nexoworko.app.data.PlanItem
import com.nexoworko.app.data.Week
import com.nexoworko.app.data.moved
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanEditTest {
    private val squat = PlanItem("squat", 3, 8)
    private val curl = PlanItem("dumbbell-curl", 2, 12)

    @Test fun `a week can be built by hand`() {
        val week = Week.add(Week.add(Week.empty, 2, squat), 2, curl)
        assertEquals(7, week.size)
        assertEquals(listOf(squat, curl), week[1].list)
        assertEquals("a rest day becomes a training day", "Training", week[1].title)
        assertEquals("the same exercise is not there twice", listOf(curl, squat.copy(sets = 5)), Week.add(week, 2, squat.copy(sets = 5))[1].list)
        assertEquals(listOf(curl), Week.remove(week, 2, squat)[1].list)
        val named = week.map { if (it.day == 2) it.copy(title = "Legs", goal = "Heavy", doneOn = 5) else it }
        val moved = Week.swap(named, 2, 5)
        assertEquals((1..7).toList(), moved.map { it.day })
        assertEquals("Legs", moved[4].title); assertEquals(listOf(squat, curl), moved[4].list); assertEquals(0, moved[4].doneOn)
        assertEquals(Week.REST, moved[1].title); assertTrue(moved[1].list.isEmpty())
    }

    @Test fun `things change places`() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").moved(1, 0))
        assertEquals(listOf("a", "b"), listOf("a", "b").moved(1, 2))
    }

    @Test fun `pain over time says which way it goes`() {
        val day = 24 * Fasting.HOUR
        val notes = listOf(7 to 0L, 5 to 3L, 6 to 9L, 3 to 12L).mapIndexed { i, (l, d) -> InjuryNote(i + 1L, 1, l, createdAt = d * day) }
        assertNull(Injuries.course(emptyList())); assertNull(Injuries.course(notes.take(1)))
        assertEquals("against a week before", -2, Injuries.course(notes))
        assertEquals("against the first", -2, Injuries.course(notes.take(2)))
        assertEquals(6, Injuries.level("my left knee hurts 6 out of 10")); assertEquals(4, Injuries.level("pain 4/10")); assertNull(Injuries.level("bench 10 of 12")); assertNull(Injuries.level("my knee hurts"))
    }

    @Test fun `a number out of ten belongs to the pain, other numbers do not`() {
        val en = CommandParser(Catalog.builtIn)
        val said = en.parse("my right elbow hurts 6 out of 10") as Command.Pain
        assertEquals(6, said.level); assertEquals("Right elbow hurts", said.text)
        assertEquals(4, (en.parse("left knee pain 4/10") as Command.Pain).level)
        assertNull((en.parse("my left knee hurts") as Command.Pain).level)
        assertEquals(7, (CommandParser(Catalog.builtIn, norwegian = true).parse("vondt i venstre kne 7 av 10") as Command.Pain).level)
    }

    @Test fun `healed injuries and pain survive a backup`() {
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), injuries = listOf(Injury(1, "KNEE", "left", createdAt = 1, healedAt = 5)), injuryNotes = listOf(InjuryNote(1, 1, 4, "stiff", 2)))
        val back = Json.decodeFromString<Backup>(Json.encodeToString(b))
        assertEquals(b.injuries, back.injuries); assertEquals(b.injuryNotes, back.injuryNotes)
        assertNull(Json.decodeFromString<Injury>("""{"part":"KNEE","createdAt":1}""").healedAt)
        assertTrue(GymData().healed.isEmpty())
    }
}
