package com.nexoworko.app

import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.Need
import com.nexoworko.app.voice.ParseContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingTest {
    private val parser = CommandParser(Catalog.builtIn)
    private val no = CommandParser(Catalog.builtIn, norwegian = true)
    private val byId = Catalog.builtIn.associateBy { it.id }
    private val curl = ParseContext("dumbbell-curl", 12.0, 8)
    private fun need(d: Command?) = (d as Command.Draft).let { it.missing(byId[it.exerciseId]) }

    @Test fun `weights without a number are asked about, even when there is an earlier set`() {
        for (c in listOf(parser.parse("10 reps with weights", curl), no.parse("10 reps med vekter", curl), parser.parse("10 reps with dumbbells", curl))) {
            assertEquals(Command.Draft("dumbbell-curl", null, 10, loaded = true), c)
            assertEquals(Need.WEIGHT, need(c))
        }
        assertEquals(Need.WEIGHT, need(parser.parse("10 push ups with weights")))
        assertEquals("another exercise is not guessed", Command.Unclear, parser.parse("bench press with dumbbells 20 for 10"))
        assertTrue(parser.parse("10 reps", curl) is Command.Log)
        assertTrue(parser.parse("10 push ups") is Command.Log)
    }

    @Test fun `everything else that is missing is asked about`() {
        assertEquals(Command.Draft(null, null, 10, loaded = true), parser.parse("10 reps with weights"))
        assertEquals(Need.EXERCISE, need(parser.parse("3 sets of 10 reps with 20 kilos")))
        assertEquals(Command.Draft("bench-press", null, 10, sets = 3), parser.parse("bench press 3 sets of 10 reps"))
        assertEquals(Need.REPS, need(parser.parse("bench press 3 sets 80 kilos")))
        assertEquals(Need.TIME, need(parser.parse("plank 3 sets")))
        assertEquals(Need.WEIGHT, need(parser.parse("i did bench press")))
        assertEquals(Need.TIME, need(no.parse("jeg gjorde planke")))
        assertEquals(Command.Draft("squat", null, 10), parser.parse("10 squats"))
        assertEquals(Command.Select("bench-press"), parser.parse("bench press"))
        assertEquals("a second part does not lose the sets", Command.Unclear, parser.parse("bench press 3 sets of 10 reps then 80 kilos"))
    }

    @Test fun `answers fill it in, and other words do not`() {
        val d = Command.Draft("bench-press", null, 10, sets = 3)
        for (said in listOf("80", "80 kilos", "they were 80 kilos", "about eighty", "with 80 kg")) assertEquals(said, 80.0, parser.answer(said, d)?.weightKg)
        assertEquals(20.0, no.answer("de veide 20 kilo", d)?.weightKg)
        assertEquals(0.0, parser.answer("no weight", d)?.weightKg)
        assertEquals(0.0, no.answer("uten vekter", d)?.weightKg)
        for (said in listOf("next", "80 for 8", "8 reps", "what was my best", "900")) assertNull(said, parser.answer(said, d))
        assertEquals(3, parser.answer("80", d)!!.parsed(byId.getValue("bench-press")).size)
        assertEquals(8, parser.answer("8 reps", Command.Draft("bench-press", 80.0, null))?.reps)
        assertNull(parser.answer("8.5", Command.Draft("bench-press", 80.0, null)))
        val plank = Command.Draft("plank", null, null, 2)
        assertEquals(45, parser.answer("45", plank)?.seconds)
        assertEquals(90, parser.answer("1 minute 30 seconds", plank)?.seconds)
        assertEquals(1200, parser.answer("20", Command.Draft("treadmill", null, null))?.seconds)
        assertEquals(5.0, parser.answer("5 km", Command.Draft("treadmill", null, null))?.distanceKm)
        assertEquals("squat", parser.answer("squats", Command.Draft(null, 80.0, 5))?.exerciseId)
    }

    @Test fun `every question has suggestions that answer it`() {
        val data = GymData()
        val open = Catalog.builtIn.map { Command.Draft(it.id, null, null, loaded = true) } + Command.Draft(null, null, 10, loaded = true) + Command.Draft(null, null, null, seconds = 60)
        for (first in open) {
            var d = first
            var asked = 0
            while (true) {
                val need = d.missing(byId[d.exerciseId]) ?: break
                val hints = data.hints(d)
                assertTrue("$d", hints.size >= 3 && data.question(d).isNotEmpty() && ++asked < 5)
                d = hints.first().second
                assertTrue("$first", d.missing(byId[d.exerciseId]) != need)
            }
            assertTrue(d.parsed(byId.getValue(d.exerciseId!!)).all { it.reps > 0 || it.seconds > 0 || it.distanceKm > 0 })
        }
    }

    @Test fun `the AI can ask too`() {
        val ids = byId.keys
        val a = AiClient.parseReply("""{"sets":[{"exercise_id":"squat","weight_kg":null,"reps":10}],"missing":["weight"]}""", ids, "t")
        assertEquals(Command.Draft("squat", null, 10, loaded = true), a?.ask)
        assertTrue(a!!.sets.isEmpty())
        assertNull(AiClient.parseReply("""{"sets":[{"exercise_id":"","reps":10}],"missing":["exercise"]}""", ids, "t")?.ask?.exerciseId)
        assertNotNull(AiClient.parseReply("""{"sets":[{"exercise_id":"squat","weight_kg":80,"reps":10}]}""", ids, "t")?.sets?.single())
        assertNull(AiClient.parseReply("""{"sets":[],"missing":["weight"]}""", ids, "t"))
    }
}
