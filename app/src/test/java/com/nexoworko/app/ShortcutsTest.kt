package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.CommandAction
import com.nexoworko.app.data.CustomCommand
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.Target
import com.nexoworko.app.ui.Guide
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.ParsedSet
import com.nexoworko.app.voice.Shortcuts
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutsTest {
    private val parser = CommandParser(Catalog.builtIn)
    private val norwegian = CommandParser(Catalog.builtIn, norwegian = true)
    private val plain = CustomCommand(1, "bp", "bench press")
    private val holes = CustomCommand(2, "bp", "bench press {weight} kg {reps} reps")
    private val rest = CustomCommand(3, "water break\ndrink", action = CommandAction.REST.name, arg = "120")
    private val bench = Command.Log(listOf(ParsedSet("bench-press", 80.0, 8)))

    private fun text(said: String, c: CustomCommand, no: Boolean = false) = Shortcuts.find(said, listOf(c), no)?.text

    @Test fun `a short form stands for a sentence and numbers may follow`() {
        for (c in listOf(plain, holes)) for (said in listOf("bp 80 8", "BP 80 kilos 8 reps", "B P 80 for 8", "b.p. 80x8", "bp eighty kilos eight reps"))
            assertEquals("$said with ${c.sentence}", bench, parser.parseWritten(text(said, c)!!))
        assertEquals(Command.Select("bench-press"), parser.parseWritten(text("bp", plain)!!))
        assertEquals(Command.Select("bench-press"), parser.parseWritten(text("bp", holes)!!))
    }

    @Test fun `numbers find their place by unit`() {
        assertEquals(bench, parser.parseWritten(text("bp 8 reps 80 kilos", holes)!!))
        val pounds = parser.parseWritten(text("bp 180 pounds 8", holes)!!) as Command.Log
        assertEquals(81.6, pounds.sets.single().weightKg, 0.1)
        assertTrue(parser.parseWritten(text("bp 80", holes)!!) is Command.Draft)
    }

    @Test fun `anything else around it is left alone`() {
        listOf("my bp is high", "bp felt great", "bpm 80", "bp 80 8 and squat 100 5", "abp").forEach { assertNull(it, text(it, plain)) }
        assertNull("too many numbers", text("bp 80 8 3", holes))
        assertNull("complete on its own", text("heavy 5", CustomCommand(phrases = "heavy", sentence = "bench press 100 kg 3 reps")))
        assertNull("an action takes no numbers", Shortcuts.find("water break 5", listOf(rest)))
        assertNull("switched off", Shortcuts.find("bp", listOf(plain.copy(enabled = false))))
    }

    @Test fun `norwegian and accents`() {
        assertEquals(bench, norwegian.parseWritten(text("bp åtti kilo åtte reps", plain, true)!!))
        assertEquals(bench, norwegian.parseWritten(text("bp 80 8", plain.copy(sentence = "benkpress"), true)!!))
        assertNotNull(Shortcuts.find("Nå er jeg tørst!", listOf(rest.copy(phrases = "nå er jeg tørst"))))
        assertNull(Shortcuts.find("nå er jeg trøtt", listOf(rest.copy(phrases = "nå er jeg tørst"))))
    }

    @Test fun `actions become commands`() {
        assertEquals(Command.Rest(120), Shortcuts.action(Shortcuts.find("drink", listOf(rest))!!.command, null))
        fun act(a: CommandAction, arg: String = "", on: String? = "squat") = Shortcuts.action(CustomCommand(phrases = "x", action = a.name, arg = arg), on)
        assertEquals(Command.AskBest("squat"), act(CommandAction.BEST))
        assertEquals(Command.AskBest("deadlift"), act(CommandAction.BEST, "deadlift"))
        assertNull(act(CommandAction.LAST, on = null))
        assertEquals(Command.Open(Target.PROGRESS), act(CommandAction.OPEN, "PROGRESS"))
        CommandAction.entries.forEach { assertNotEquals(it.name, Command.Unclear, act(it, if (it == CommandAction.OPEN) "GUIDE" else "")) }
    }

    @Test fun `the longest phrase wins`() {
        val long = CustomCommand(9, "bp heavy", "bench press 100 kg 3 reps")
        assertEquals(9L, Shortcuts.find("bp heavy", listOf(plain, long))!!.command.id)
    }

    @Test fun `phrases that cannot work are refused`() {
        assertNotNull(Shortcuts.problem(listOf("80 8"), 0, emptyList()))
        assertNotNull(Shortcuts.problem(listOf("!!"), 0, emptyList()))
        assertNotNull(Shortcuts.problem(listOf("B P"), 0, listOf(plain)))
        assertNull(Shortcuts.problem(listOf("bp"), plain.id, listOf(plain)))
        Shortcuts.examples.forEach { assertNull(Shortcuts.problem(it.phraseList, 0, emptyList())) }
    }

    @Test fun `only the words are offered for teaching`() {
        assertEquals("bp", Shortcuts.teachable("bp 80 kilos 8 reps"))
        assertEquals("the usual", Shortcuts.teachable("the usual"))
        assertEquals("", Shortcuts.teachable("80 8"))
    }

    @Test fun `the guide only lists what the app understands`() {
        val ctx = ParseContext("bench-press", 80.0, 8)
        val last = com.nexoworko.app.voice.ParsedSet("bench-press", 80.0, 8)
        fun CommandParser.read(s: String) = followUp(s, last) ?: parse(s, ctx)
        Guide.groups.filter { !it.needsAi }.flatMap { it.lines }.forEach {
            assertNotEquals(it.english, Command.Unclear, parser.read(it.english))
            assertNotEquals(it.norwegian, Command.Unclear, norwegian.read(it.norwegian))
            assertEquals(it.english, parser.read(it.english)::class, norwegian.read(it.norwegian)::class)
        }
    }

    @Test fun `backups keep commands and injuries, and old ones still open`() {
        val json = Json { ignoreUnknownKeys = true }
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), injuries = listOf(Injury(1, "SHOULDER", "left", createdAt = 1)), commands = listOf(plain, rest))
        assertEquals(b, json.decodeFromString<Backup>(json.encodeToString(b)))
        assertTrue(json.decodeFromString<Backup>("""{"createdAt":1,"sessions":[],"sets":[]}""").commands.isEmpty())
    }
}
