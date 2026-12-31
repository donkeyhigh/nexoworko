package com.nexoworko.app

import com.nexoworko.app.ai.Coach
import com.nexoworko.app.ai.CoachFacts
import com.nexoworko.app.ai.CoachReply
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Target
import com.nexoworko.app.data.WeekDay
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.Examples
import com.nexoworko.app.voice.ParsedSet
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the app suggests to say, and what the talk with the coach logs. */
class ExamplesTest {
    private val english = CommandParser(Catalog.builtIn)
    private val norwegian = CommandParser(Catalog.builtIn, norwegian = true)
    private val last = ParsedSet("bench-press", 80.0, 8)

    /** The same two steps as on the coach's page. */
    private fun logged(text: String, p: CommandParser) = if (Coach.reports(text)) p.parse(text) as? Command.Log else null

    @Test fun `every example for logging works`() {
        for (no in listOf(false, true)) for (kg in listOf(false, true)) for (text in Examples.log(no, kg)) {
            val p = if (no) norwegian else english
            val c = p.followUp(text, last) ?: p.parse(text)
            assertTrue("$text gives $c", c != Command.Unclear && c != Command.Coach && c !is Command.Draft && c !is Command.Talk)
        }
    }

    @Test fun `no example for the coach is logged`() {
        for (no in listOf(false, true)) for (kg in listOf(false, true)) for (text in Examples.coach(no, kg) + Examples.starters(no, kg).let { it.silly + it.goals + it.start + it.app }) assertNull(text, logged(text, if (no) norwegian else english))
    }

    @Test fun `sets told to the coach are logged`() {
        val bench = listOf(ParsedSet("bench-press", 80.0, 8))
        for (t in listOf("bench press 80 kilos 8 reps", "I did bench press 80 kilos 8 reps", "bench press 80 for 8", "Just did bench press 80 kilos for 8 reps.")) assertEquals(t, bench, logged(t, english)?.sets)
        for (t in listOf("benkpress 80 kilo 8 reps", "jeg tok benkpress 80 kilo 8 reps", "Tok benkpress 80 kilo 8 reps.")) assertEquals(t, bench, logged(t, norwegian)?.sets)
        assertEquals(3, logged("squat 3 sets of 5 at 100 kilos", english)?.sets?.size)
        assertTrue(logged("yesterday at 6 pm I did bench press 80 kilos 8 reps", english)?.at != null)
        assertTrue(logged("i går klokka 18 tok jeg benkpress 80 kilo 8 reps", norwegian)?.at != null)
    }

    @Test fun `questions, plans, wishes and half a set go to the coach`() {
        for (t in listOf(
            "should I do bench press 80 kilos 8 reps?", "should I do bench press 80 kilos 8 reps", "can I bench 100 kg", "make me a plan with 3 sets of 10", "my goal is 100 kilos in bench press",
            "I did bench press", "is bench press 80 kilos 8 reps good", "I want to bench press 100 kilos 5 reps", "next week bench press 85 kilos 8 reps", "bench press 80 kilos 8 reps is too heavy",
            "bench press 80 kilos 8 reps hurts my shoulder", "I couldn't... what about squat 100 kilos 5 reps", "bench press 80 kilos 8 reps?", "tomorrow I do squat 3 sets of 5 at 100 kilos", "I'm going to squat 100 kilos 5 reps",
            "I didn't do bench press 80 kilos 8 reps", "undo", "finish workout", "8 reps",
        )) assertNull(t, logged(t, english))
        for (t in listOf(
            "bør jeg ta benkpress 80 kilo 8 reps?", "bør jeg ta benkpress 80 kilo 8 reps", "kan jeg ta 100 kilo i benkpress", "lag en plan med 3 sett med 10 reps knebøy", "målet mitt er 100 kilo i benkpress",
            "jeg tok benkpress", "er benkpress 80 kilo 8 reps bra", "jeg vil ta benkpress 100 kilo 5 reps", "neste uke benkpress 85 kilo 8 reps", "benkpress 80 kilo 8 reps gjør vondt i skulderen", "i morgen tar jeg knebøy 100 kilo 5 reps",
            "jeg tok ikke benkpress 80 kilo 8 reps", "angre",
        )) assertNull(t, logged(t, norwegian))
    }

    @Test fun `no plan before the coach has asked about the goal`() {
        val week = (1..7).map { WeekDay(it, "Workout", "") }
        val eager = CoachReply("Here is your week.", week, emptyList())
        assertNull(Coach.held(eager, first = true).week)
        assertTrue('?' in Coach.held(eager, first = true).text)
        assertEquals(eager, Coach.held(eager, first = false))
        val advice = CoachReply("How many days?", null, listOf("squat"))
        assertEquals(advice, Coach.held(advice, first = true))
        fun prompt(first: Boolean) = Coach.prompt(Catalog.builtIn, CoachFacts("", emptyList(), "", "", "", first = first))
        assertTrue("must be null now" in prompt(true) && "must be null now" !in prompt(false))
    }

    @Test fun `the coach opens by name`() {
        for (t in listOf("coach", "open coach", "open AI coach", "open the AI coach", "AI coach")) assertEquals(t, Command.Open(Target.COACH), english.parse(t))
        for (t in listOf("coach", "åpne coach", "treneren", "åpne AI coach")) assertEquals(t, Command.Open(Target.COACH), norwegian.parse(t))
        assertEquals(Command.Coach, english.parse("ask the coach what I should train"))
    }

    @Test fun `everything is shown once before anything comes back`() {
        val all = Examples.coach(false)
        assertTrue(all.size >= 12)
        val shown = Examples.shuffled(all, Random(3)).take(all.size * 5).toList()
        shown.chunked(all.size).forEach { assertEquals(all.toSet(), it.toSet()) }
        shown.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
        assertNotEquals(Examples.shuffled(all, Random(1)).first(), Examples.shuffled(all, Random(5)).first())
        assertTrue(Examples.coach(false, kg = false).any { "20 pounds" in it } && Examples.coach(false, kg = true).none { "pound" in it })
        assertTrue(Examples.log(false, kg = false).none { "kilo" in it })
    }
}
