package com.nexoworko.app

import com.nexoworko.app.data.Catalog
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.ParsedSet
import com.nexoworko.app.voice.endsHandsFree
import com.nexoworko.app.voice.safeHandsFree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {
    private val parser = CommandParser(Catalog.builtIn)
    private val bench = ParseContext("bench-press", 80.0, 8)

    private fun log(text: String, ctx: ParseContext = ParseContext()): List<ParsedSet> {
        val c = parser.parse(text, ctx)
        assertTrue("'$text' gave $c", c is Command.Log)
        return (c as Command.Log).sets
    }

    private fun expect(text: String, id: String, vararg sets: Pair<Double, Int>, ctx: ParseContext = ParseContext()) =
        assertEquals(text, sets.map { ParsedSet(id, it.first, it.second) }, log(text, ctx))

    @Test fun `plain sets in many phrasings`() {
        listOf(
            "bench press 80 kilos 8 reps", "Bench press, 80 kg for 8", "bench 80 for 8", "bench 80 x 8", "bench 80x8",
            "bench press 8 reps at 80 kilos", "8 reps of bench press at 80", "I did bench press 80 kg 8 times",
            "bench press eighty kilos eight reps", "bench 80 8", "bench press 80kg 8 wraps", "bench 80 by 8",
        ).forEach { expect(it, "bench-press", 80.0 to 8) }
    }

    @Test fun `decimals and number words`() {
        expect("squat 102.5 kilos 5 reps", "squat", 102.5 to 5)
        expect("squat 102,5 kilos 5 reps", "squat", 102.5 to 5)
        expect("squat one hundred and two point five kilos five reps", "squat", 102.5 to 5)
        expect("deadlift a hundred and eighty for three", "deadlift", 180.0 to 3)
        expect("squat a hundred for 5", "squat", 100.0 to 5)
        expect("overhead press forty two and a half for six", "overhead-press", 42.5 to 6)
    }

    @Test fun `several sets at once`() {
        val three = arrayOf(80.0 to 8, 80.0 to 8, 80.0 to 8)
        listOf(
            "bench 3 sets of 8 at 80", "bench press 3 x 8 at 80 kilos", "bench 80 kg 3 x 8", "bench 80 kg x 8 x 3",
            "three sets of eight reps with eighty kilos bench press", "bench 3 times 8 at 80",
        ).forEach { expect(it, "bench-press", *three) }
        expect("bench 80 for 8, 85 for 6 and 90 for 4", "bench-press", 80.0 to 8, 85.0 to 6, 90.0 to 4)
        expect("bench 80 kg 8 reps, 85 kg 6 reps", "bench-press", 80.0 to 8, 85.0 to 6)
        expect("8 reps at 80, 6 reps at 85", "bench-press", 80.0 to 8, 85.0 to 6, ctx = bench)
    }

    @Test fun `several exercises`() {
        assertEquals(
            listOf(ParsedSet("bench-press", 80.0, 8), ParsedSet("squat", 100.0, 5)),
            log("bench 80 for 8 and then squat 100 for 5"),
        )
    }

    @Test fun `context fills the gaps`() {
        expect("82.5 for 6", "bench-press", 82.5 to 6, ctx = bench)
        expect("7 reps", "bench-press", 80.0 to 7, ctx = bench)
        expect("8", "bench-press", 80.0 to 8, ctx = ParseContext("bench-press", 80.0))
        expect("80 kilos", "bench-press", 80.0 to 8, ctx = ParseContext("bench-press", null, 8))
        assertEquals(Command.Draft("bench-press", 80.0, null), parser.parse("bench press 80 kilos"))
        assertEquals(Command.Draft("squat", null, 5), parser.parse("squat 5 reps", bench))
    }

    @Test fun `longest exercise name wins`() {
        expect("incline dumbbell press 30 for 10", "incline-dumbbell-press", 30.0 to 10)
        expect("close grip bench press 60 for 8", "close-grip-bench-press", 60.0 to 8)
        expect("romanian deadlifts 100 for 8", "romanian-deadlift", 100.0 to 8)
        expect("one arm dumbbell rows 35 for 10", "dumbbell-row", 35.0 to 10)
        expect("dumbbell flies 14 for 12", "dumbbell-fly", 14.0 to 12)
        expect("tricep push downs 25 for 12", "triceps-pushdown", 25.0 to 12)
        expect("lat pull downs 60 for 12", "lat-pulldown", 60.0 to 12)
    }

    @Test fun `bodyweight timed and cardio`() {
        expect("pull ups 10 reps", "pull-up", 0.0 to 10)
        expect("12 push-ups", "push-up", 0.0 to 12)
        expect("weighted pull ups plus 20 kilos 6 reps", "pull-up", 20.0 to 6)
        assertEquals(listOf(ParsedSet("plank", seconds = 90)), log("plank 1:30"))
        assertEquals(listOf(ParsedSet("plank", seconds = 60)), log("plank for sixty seconds"))
        assertEquals(listOf(ParsedSet("treadmill", seconds = 1200, distanceKm = 3.5)), log("treadmill 20 minutes 3.5 kilometers"))
        assertEquals(listOf(ParsedSet("rowing-machine", distanceKm = 2.0)), log("rower 2000 meters"))
    }

    @Test fun `pounds become kilos and warm-ups are marked`() {
        assertEquals(61.2, log("bench 135 pounds for 5").single().weightKg, 0.05)
        assertTrue(log("warm up set bench 40 for 10").single().warmup)
    }

    @Test fun `control phrases`() {
        assertEquals(Command.Undo, parser.parse("undo that"))
        assertEquals(Command.Same, parser.parse("Same again", bench))
        assertEquals(Command.Next, parser.parse("next exercise"))
        assertEquals(Command.Finish, parser.parse("finish workout"))
        assertEquals(Command.Fasted(true), parser.parse("I'm fasted today"))
        assertEquals(Command.Fasted(false), parser.parse("not fasted"))
        assertEquals(Command.Rest(90), parser.parse("rest 90 seconds"))
        assertEquals(Command.Rest(120), parser.parse("rest for two minutes"))
        assertEquals(Command.AskLast("deadlift"), parser.parse("What did I deadlift last time?"))
        assertEquals(Command.AskBest("bench-press"), parser.parse("what's my best bench press"))
        assertEquals(Command.Select("leg-press"), parser.parse("leg press"))
    }

    @Test fun `hands-free ignores chatter and never ends the workout`() {
        fun safe(t: String) = parser.parse(t, bench).safeHandsFree
        listOf("I'm done", "finish workout", "are you using this bench", "how was your weekend", "nice weather today").forEach { assertFalse(it, safe(it)) }
        listOf("8 reps", "eight", "82.5 for 6", "same again", "undo", "next exercise").forEach { assertTrue(it, safe(it)) }
        listOf("8 reps", "same again", "rest 60 seconds").forEach { assertTrue(it, parser.parse(it, bench).endsHandsFree) }
        listOf("80 kilos", "undo", "next exercise", "squat").forEach { assertFalse(it, parser.parse(it, bench).endsHandsFree) }
    }

    @Test fun `supersets, rests, pain and body weight`() {
        assertEquals(Command.Superset("bench-press", "barbell-row"), parser.parse("superset with barbell row", bench))
        assertEquals(Command.Superset("squat", "lying-leg-curl"), parser.parse("super set squat and leg curl"))
        assertEquals(Command.Superset("lying-leg-curl", "squat"), parser.parse("superset leg curl and squat"))
        assertEquals(Command.Superset("bench-press", "barbell-curl"), parser.parse("superset bench press and barbell curl"))
        assertEquals(Command.EndSuperset, parser.parse("stop superset", bench))
        assertEquals(Command.Unclear, parser.parse("superset with bench press", bench))
        assertEquals(Command.RestAlways(180), parser.parse("always rest 3 minutes", bench))
        assertEquals(Command.Rest(180), parser.parse("rest 3 minutes", bench))
        assertEquals(Command.Pain("Left shoulder hurts"), parser.parse("my left shoulder hurts", bench))
        assertEquals(Command.Pain("Pain in lower back"), parser.parse("I have a pain in lower back", bench))
        assertEquals(Command.PainGone("shoulder doesnt hurt anymore"), parser.parse("shoulder doesn't hurt anymore", bench))
        assertEquals(Command.PainGone("my knee is better"), parser.parse("my knee is better", bench))
        assertEquals(Command.Pain("Hurt my knee"), parser.parse("I hurt my knee"))
        assertEquals(Command.Pain("Bench press hurts my shoulder", "bench-press"), parser.parse("bench press hurts my shoulder"))
        assertEquals(Command.BodyWeight(82.5), parser.parse("I weigh 82.5 kilos", bench))
        assertEquals(Command.BodyWeight(81.65), parser.parse("body weight 180 pounds", bench))
        // None of this may take over ordinary sets.
        assertTrue(parser.parse("back extension 12 reps") is Command.Log)
        assertTrue(parser.parse("bodyweight squat 20 reps") is Command.Log)
        assertTrue(parser.parse("80 kilos 8 reps", bench) is Command.Log)
    }

    @Test fun `supersets, pain and body weight in norwegian`() {
        val no = CommandParser(Catalog.builtIn, norwegian = true)
        assertEquals(Command.Superset("bench-press", "barbell-row"), no.parse("supersett med stangroing", bench))
        assertEquals(Command.Pain("Pain in left shoulder"), no.parse("jeg har vondt i venstre skulder", bench))
        assertTrue(no.parse("skulderen min er bedre") is Command.PainGone)
        assertEquals(Command.Pain("Right knee hurts"), no.parse("høyre kne gjør vondt", bench))
        assertEquals(Command.BodyWeight(82.0), no.parse("jeg veier 82 kilo", bench))
        assertEquals(Command.RestAlways(120), no.parse("alltid pause 2 minutter", bench))
    }

    @Test fun `refuses to guess`() {
        listOf(
            "purple machine thing 80 for 8", "80 for 8 on the wobbly board", "bench 80 for 8 squat 100 for 5",
            "bench 8000 for 8", "bench 80 for 900", "", "hello there", "bench 80 kg 90 kg",
        ).forEach { assertEquals(it, Command.Unclear, parser.parse(it, bench)) }
        assertEquals(Command.Unclear, parser.parse("80 for 8"))
    }

    @Test fun `every catalog name and alias finds its own exercise`() {
        Catalog.builtIn.forEach { assertEquals(it.name, it.id, parser.findExercise(it.name)?.id) }
        val clashes = Catalog.builtIn.flatMap { e -> e.aliases.filter { parser.findExercise(it)?.id != e.id }.map { "${e.id}: $it" } }
        assertEquals(emptyList<String>(), clashes)
    }

    @Test fun `norwegian phrases`() {
        val no = CommandParser(Catalog.builtIn, norwegian = true)
        fun sets(t: String, c: ParseContext = ParseContext()) = no.parse(t, c).let { r -> (r as? Command.Log)?.sets ?: error("'$t' gave $r") }
        listOf("Benkpress 80 kilo 8 repetisjoner", "benkpress åtti kilo åtte reps", "8 reps benkpress på 80 kilo", "jeg tok benkpress 80 kg 8 ganger")
            .forEach { assertEquals(it, listOf(ParsedSet("bench-press", 80.0, 8)), sets(it)) }
        assertEquals(listOf(ParsedSet("squat", 102.5, 5)), sets("knebøy hundre og to komma fem kilo fem reps"))
        assertEquals(listOf(ParsedSet("squat", 82.5, 5)), sets("knebøy to og åtti og en halv kilo fem reps"))
        assertEquals(List(3) { ParsedSet("deadlift", 140.0, 5) }, sets("markløft tre sett med fem reps på 140 kilo"))
        assertEquals(listOf(ParsedSet("romanian-deadlift", 100.0, 8)), sets("rumensk markløft 100 kilo 8 reps"))
        assertEquals(listOf(ParsedSet("lat-pulldown", 60.0, 12)), sets("nedtrekk 60 kilo 12 reps"))
        assertEquals(listOf(ParsedSet("plank", seconds = 60)), sets("planke 60 sekunder"))
        assertEquals(listOf(ParsedSet("treadmill", seconds = 1200, distanceKm = 3.0)), sets("tredemølle tjue minutter 3 kilometer"))
        assertEquals(listOf(ParsedSet("incline-dumbbell-press", 30.0, 10)), sets("incline dumbbell press 30 kilo 10 reps"))
        assertEquals(listOf(ParsedSet("bench-press", 82.5, 6)), sets("82,5 kilo 6 reps", bench))
        assertEquals(Command.Undo, no.parse("angre"))
        assertEquals(Command.Same, no.parse("samme igjen", bench))
        assertEquals(Command.Next, no.parse("neste øvelse"))
        assertEquals(Command.Finish, no.parse("avslutt økten"))
        assertEquals(Command.Fasted(true), no.parse("jeg er fastende"))
        assertEquals(Command.Rest(120), no.parse("pause to minutter"))
        assertEquals(Command.AskLast("deadlift"), no.parse("hva tok jeg i markløft sist"))
        assertEquals(Command.Unclear, no.parse("den rare maskinen 80 kilo 8 reps", bench))
    }
}
