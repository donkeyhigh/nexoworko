package com.nexoworko.app

import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.PepTalk
import com.nexoworko.app.voice.Persona
import com.nexoworko.app.voice.Topic
import com.nexoworko.app.voice.safeHandsFree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PepTalkTest {
    private val parser = CommandParser(Catalog.builtIn)
    private val norwegian = CommandParser(Catalog.builtIn, norwegian = true)
    private val ctx = ParseContext("squat", 100.0, 5)
    private fun talks(topic: Topic, vararg said: String, p: CommandParser = parser) = said.forEach { assertEquals(it, Command.Talk(topic), p.parse(it, ctx)) }

    @Test fun `free talk is understood`() {
        talks(Topic.CRAVING, "oh man, I'm about to eat a bunch of ice-cream..", "I'm craving chocolate so bad", "I want to eat 2 pizzas", "I ate way too much today", "should I do push ups instead of having ice cream")
        talks(Topic.TIRED, "I don't feel like training today", "I can't be bothered", "give me some motivation", "I'm so lazy", "I'm going to give up")
        talks(Topic.DOWN, "I'm not losing any weight", "the scale won't move", "I feel so fat", "I'm not getting stronger")
        talks(Topic.WIN, "I'm so proud of myself", "I finally lost weight", "I didn't eat the cake")
        talks(Topic.CRAVING, "jeg har så lyst på is", "nå spiser jeg sjokolade", p = norwegian)
        talks(Topic.TIRED, "jeg orker ikke trene i dag", "jeg er så sliten", p = norwegian)
    }

    @Test fun `trouble comes before everything else`() {
        talks(Topic.SERIOUS, "I hate myself, I ate a whole cake", "I haven't eaten in 3 days", "I made myself throw up after dinner", "I want to die")
        talks(Topic.SERIOUS, "jeg hater kroppen min", p = norwegian)
        assertEquals(listOf(PepTalk.CARE), Persona.entries.map { PepTalk.line(it, Topic.SERIOUS) }.distinct())
    }

    @Test fun `sets, pain and plans are still what they were`() {
        listOf("bench press 80 kilos 8 reps", "lat pulldown 50 kilos 10 reps", "8 reps", "same again", "I weigh 82.5 kilos", "push-ups 20 reps", "my left shoulder hurts", "undo", "finish workout").forEach {
            assertFalse(it, parser.parse(it, ctx) is Command.Talk)
        }
        listOf("I want to lose weight", "make me a workout plan, I'm so lazy", "my back hurts, what should I do").forEach { assertEquals(it, Command.Coach, parser.parse(it, ctx)) }
        assertFalse(Command.Talk(Topic.TIRED).safeHandsFree)
    }

    @Test fun `everybody has short answers of their own without network`() {
        for (p in Persona.choices) for (t in Topic.entries - Topic.SERIOUS) {
            val lines = PepTalk.lines(p, t)
            assertTrue("$p $t", lines.size >= 2 && lines.all { it.split(' ').size <= 45 })
            repeat(10) { assertNotEquals(lines[0], PepTalk.line(p, t, lines[0])) }
        }
    }

    @Test fun `the AI is told how to talk, and its talk is recognised`() {
        val prompt = AiClient.prompt(Catalog.builtIn, null, "")
        assertTrue("\"talk\" to true" in prompt && "no shame" in prompt && "eating disorder" in prompt)
        val a = AiClient.parseReply("""{"sets":[],"reply":"Tea first?","talk":true}""", setOf("squat"), "x")!!
        assertTrue(a.talk && a.reply == "Tea first?")
        assertFalse(AiClient.parseReply("""{"sets":[{"exercise_id":"squat","weight_kg":100,"reps":5}],"talk":true}""", setOf("squat"), "x")!!.talk)
    }
}
