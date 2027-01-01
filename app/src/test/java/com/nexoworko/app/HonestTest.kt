package com.nexoworko.app

import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.ai.AiSpeech
import com.nexoworko.app.ai.Manual
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.voice.Examples
import com.nexoworko.app.voice.Facts
import com.nexoworko.app.voice.Honest
import com.nexoworko.app.voice.Moment
import com.nexoworko.app.voice.PepTalk
import com.nexoworko.app.voice.Persona
import com.nexoworko.app.voice.Topic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HonestTest {
    private val both = listOf(Persona.BLUNT, Persona.RUDE)
    private val swearing = Regex("fuck|shit|\\bass\\b|asshole|bastard|\\bhell\\b|goddamn|prick|\\bpiss|dick|\\bcrap|faen|jævl|jævel|helvete|dritt?|drit|rasshøl|ræv|kuk|pule|fanden", RegexOption.IGNORE_CASE)
    private fun all(p: Persona, no: Boolean) = Moment.entries.flatMap { m -> Honest.lines(p, m, no)!!.let { it.hard + it.kind } } + Topic.entries.flatMap { Honest.talk(p, it, no).orEmpty() }

    @Test fun `both have enough to say, in both languages, and know which one it is`() {
        for (p in both) for (no in listOf(false, true)) {
            for (m in Moment.entries) assertTrue("$p $m", Honest.lines(p, m, no)!!.let { it.hard.isNotEmpty() && it.kind.isNotEmpty() })
            assertTrue(Honest.lines(p, Moment.SET, no)!!.let { it.hard.size + it.kind.size } >= 16)
            val lines = all(p, no)
            assertEquals(lines.size, lines.distinct().size)
            lines.forEach { assertEquals(it, no, Honest.norwegian(it)); assertTrue(it, it.split(' ').size <= 40) }
        }
        assertFalse(Honest.norwegian("Bench Press, 80 kilos, 8 reps."))
    }

    @Test fun `only the one for adults swears, and it does so most of the time`() {
        for (no in listOf(false, true)) {
            all(Persona.BLUNT, no).forEach { assertFalse(it, swearing.containsMatchIn(it)) }
            all(Persona.RUDE, no).let { l -> val n = l.count(swearing::containsMatchIn); assertTrue("$n of ${l.size}: ${l.filterNot(swearing::containsMatchIn)}", n >= l.size * 0.75) }
        }
        (Persona.choices - Persona.RUDE).forEach { p -> Moment.entries.forEach { m -> p.lines(m).forEach { assertFalse(it, swearing.containsMatchIn(it)) } } }
    }

    @Test fun `nobody is insulted for who they are, and nobody is threatened`() {
        val never = Regex("fag|retard|cunt|whore|\\bslut\\b|bitch|pussy|nigg|kill you|hurt you|fat\\b|ugly|homo|hore|kjerring|fitte|mongo|neger|svarting|jøde|muslim|drepe deg|banke deg|feit|stygg|gutt|jente|\\bboy|\\bgirl|\\bkid|\\bson\\b", RegexOption.IGNORE_CASE)
        for (p in both) for (no in listOf(false, true)) all(p, no).forEach { assertFalse(it, never.containsMatchIn(it)) }
    }

    @Test fun `some praise gets through, more after a record`() {
        val facts = Facts(100.0, 8, 9)
        for (p in both) for (no in listOf(false, true)) {
            fun share(m: Moment): Double {
                val kind = Honest.lines(p, m, no)!!.kind.mapNotNull { facts.fill(it, no) }
                return (0 until 4000).count { p.line(m, "", Random(it * 7919), facts, no) in kind } / 4000.0
            }
            assertTrue("${share(Moment.SET)}", share(Moment.SET) in 0.2..0.3)
            assertTrue("${share(Moment.RECORD)}", share(Moment.RECORD) in 0.44..0.56)
        }
    }

    @Test fun `numbers come from the log or not at all`() {
        for (p in both) for (no in listOf(false, true)) for (m in Moment.entries) {
            repeat(300) { assertFalse('{' in p.line(m, "", Random(it), Facts(), no)) }
            // Without the days there is nothing to say about a break, and it must not crash.
            if (m != Moment.BACK) assertTrue(p.line(m, "", Random(1), Facts(), no).isNotEmpty())
            var before = ""
            repeat(60) { val now = p.line(m, before, Random(it), Facts(62.5, 6, 8), no); assertFalse('{' in now); assertNotEquals(before, now); before = now }
        }
        assertEquals("62.5 kilos and 6", Facts(62.5, 6).fill("{weight} and {reps}", false))
        assertEquals("62,5 kilo", Facts(62.5, 6).fill("{weight}", true))
        assertNull(Facts(62.5, 1).fill("{reps} reps", false)); assertNull(Facts(0.0, 8).fill("{weight}", false)); assertNull(Facts(days = 0).fill("{days} days", false))
        assertTrue((0 until 400).any { "100 kilos" in Persona.RUDE.line(Moment.SET, "", Random(it), Facts(100.0, 8)) })
    }

    @Test fun `the user's own line is there word for word`() =
        assertTrue("Oh, new record huh? You think you're all that, huh? Well fuck you AND your record. Fuck you." in Honest.lines(Persona.RUDE, Moment.RECORD, false)!!.hard)

    @Test fun `health is never joked about`() {
        listOf(
            "my shoulder hurts", "I feel so fat", "I'm depressed", "I lost weight", "I ate too much today", "I have a fever", "body weight 82 kilos", "I haven't eaten in 3 days", "Your back pain is noted",
            "jeg har vondt i kneet", "jeg er syk", "jeg føler meg feit", "jeg har gått ned i vekt", "jeg gråter hele tiden",
        ).forEach { assertTrue(it, Honest.careful(it)) }
        listOf("I can't be bothered to train", "give me a pep talk", "bench press 80 kilos 8 reps", "I want ice cream", "jeg orker ikke trene", "chest day", "medicine ball slams 10 reps", "medisinball 10 reps", "sykkel 20 minutter", "dødløft 100 kilo 5 reps").forEach { assertFalse(it, Honest.careful(it)) }
        for (p in both) for (no in listOf(false, true)) {
            assertEquals(PepTalk.lines(Persona.MAN, Topic.DOWN), PepTalk.lines(p, Topic.DOWN, no))
            assertEquals(listOf(PepTalk.CARE), PepTalk.lines(p, Topic.SERIOUS, no))
        }
    }

    @Test fun `the one for adults is last, and stays out of notifications`() {
        assertEquals(Persona.RUDE, Persona.choices.last()); assertFalse(Persona.COACH in Persona.choices)
        assertEquals(listOf(Persona.RUDE), Persona.entries.filterNot { it.clean })
        assertTrue("18+" in Persona.RUDE.label)
    }

    @Test fun `the coach sounds like nobody else`() {
        // Lowered further than this, a voice sounds like a machine.
        for (p in listOf(Persona.COACH, Persona.BLUNT, Persona.RUDE)) assertTrue(p.pitch in 0.9f..1f && p.rate in 0.95f..1.05f)
        assertTrue("deep" in AiSpeech.tone(Persona.COACH)); assertEquals(4, AiSpeech.voices(Persona.COACH).distinct().size)
        assertFalse(Persona.COACH.chatty)
    }

    @Test fun `a remark that sounds good goes before the others`() {
        val wanted = Persona.RUDE.lines(Moment.SET).ifEmpty { Honest.lines(Persona.RUDE, Moment.SET, false)!!.hard }.last()
        for (i in 1..30) assertEquals(wanted, Persona.RUDE.line(Moment.SET) { it == wanted })
        assertEquals("Even my hair is impressed.", Persona.LIFEGUARD.line(Moment.SET) { it == "Even my hair is impressed." })
        assertTrue(Persona.RUDE.line(Moment.SET) { false }.isNotEmpty())
    }

    @Test fun `the AI is told where the jokes stop`() {
        for (p in both) AiClient.acting(p, true).let { assertTrue("Norwegian" in it && "eating disorder" in it && "body, weight" in it && "disability" in it) }
        assertEquals("", AiClient.acting(null as Persona?))
    }

    @Test fun `questions about the app are answered without an AI`() {
        for (no in listOf(false, true)) Examples.starters(no).app.forEach { assertNotNull(it, Manual.answer(it)) }
        assertTrue("cross" in Manual.answer("how do I delete a set?")!!); assertTrue("Widgets" in Manual.answer("Hvordan får jeg en widget på hjemskjermen?")!!)
        assertTrue("EXPORT" in Manual.answer("how do I move everything to a new phone")!!)
        for (no in listOf(false, true)) Examples.starters(no).let { it.silly + it.goals + it.start }.forEach { assertNull(it, Manual.answer(it)) }
        listOf("how many sets should I do?", "my back hurts, what should I do", "make me a week plan").forEach { assertNull(it, Manual.answer(it)) }
        assertTrue(Manual.all.length < 5500)
        assertTrue(Catalog.builtIn.isNotEmpty() && Manual.all in com.nexoworko.app.ai.Coach.prompt(Catalog.builtIn, com.nexoworko.app.ai.CoachFacts("", emptyList(), "", "", "")).lines().joinToString("\n") { it.trim() })
    }
}
