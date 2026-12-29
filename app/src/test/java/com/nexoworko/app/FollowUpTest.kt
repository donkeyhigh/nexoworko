package com.nexoworko.app

import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParsedSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowUpTest {
    private val en = CommandParser(Catalog.builtIn)
    private val no = CommandParser(Catalog.builtIn, norwegian = true)
    private val last = ParsedSet("bench-press", 80.0, 10)
    private val plank = ParsedSet("plank", seconds = 60)

    private fun fixes(p: CommandParser, from: ParsedSet, to: ParsedSet, vararg said: String) = said.forEach { val c = p.followUp(it, from); assertEquals(it, to, c?.to); assertFalse(it, c!!.again) }
    private fun repeats(p: CommandParser, from: ParsedSet, to: ParsedSet, vararg said: String) = said.forEach { val c = p.followUp(it, from); assertEquals(it, to, c?.to); assertTrue(it, c!!.again) }

    @Test fun `a correction changes the right number`() {
        fixes(en, last, last.copy(reps = 12), "no, I meant 12", "I meant 12 reps", "no 12", "make it 12", "it was 12 reps", "not 10 but 12", "sorry, 12 not 10", "no, not 10, 12")
        fixes(en, last, last.copy(weightKg = 85.0), "no I meant 85", "it was 85 kilos", "not 80 but 85", "make that 85 kg", "change it to 85")
        fixes(en, last, last.copy(exerciseId = "squat"), "no, I meant squats", "that was squat")
        fixes(en, last, ParsedSet("bench-press", 85.0, 12), "it was 85 kilos 12 reps", "I meant 85 for 12")
        fixes(en, plank, plank.copy(seconds = 45), "no, 45", "it was 45 seconds")
        fixes(no, last, last.copy(reps = 12), "nei, jeg mente 12", "nei 12", "ikke 10 men 12", "det var 12 repetisjoner")
        fixes(no, last, last.copy(weightKg = 85.0), "jeg mente 85 kilo", "nei, det skulle være 85")
        fixes(no, last, last.copy(exerciseId = "squat"), "nei, jeg mente knebøy")
    }

    @Test fun `the same with a change is a new set`() {
        repeats(en, last, last.copy(weightKg = 85.0), "same with 5 kilos more", "5 kg more", "same but 5 kilos heavier", "same with 85 kilos", "same but 85")
        repeats(en, last, last.copy(weightKg = 77.5), "2.5 kilos less", "same weight but 2.5 kilos lighter")
        repeats(en, last, last.copy(reps = 12), "2 reps more", "same with 12 reps", "same weight for 12")
        repeats(no, last, last.copy(weightKg = 85.0), "samme med 5 kilo mer", "5 kilo tyngre")
        repeats(no, last, last.copy(reps = 8), "samme vekt med 2 reps mindre")
        repeats(en, plank, plank.copy(seconds = 75), "15 seconds more")
    }

    @Test fun `ordinary talk is left alone`() {
        for (said in listOf("same", "same again", "no", "80 for 8", "bench press 80 for 8", "no pain in my knee", "it was great", "I mean it", "one more", "12", "next", "not fasted", "no it was a plank", "make it 900 kilos", "remove goal"))
            assertNull(said, en.followUp(said, last))
        for (said in listOf("samme igjen", "nei", "ikke fastende", "en gang til", "det var tungt")) assertNull(said, no.followUp(said, last))
    }

    @Test fun `the AI gets the talk and can replace the last set`() {
        val text = AiClient.prompt(Catalog.builtIn, "bench-press", "", "User: ninety for five\nYou: 90 kg × 5")
        assertTrue(text.contains("User: ninety for five"))
        val a = AiClient.parseReply("""{"sets":[{"exercise_id":"squat","weight_kg":80,"reps":10}],"replace":true}""", setOf("squat"), "t")
        assertTrue(a!!.replace)
        assertNull(AiClient.parseReply("""{"sets":[],"replace":true}""", setOf("squat"), "t"))
    }
}
