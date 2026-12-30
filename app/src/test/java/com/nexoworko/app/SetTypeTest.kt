package com.nexoworko.app

import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.GymDatabase
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.full
import com.nexoworko.app.ui.CardHigh
import com.nexoworko.app.ui.Folding
import com.nexoworko.app.ui.Value
import com.nexoworko.app.ui.colored
import com.nexoworko.app.ui.next
import com.nexoworko.app.ui.parts
import com.nexoworko.app.ui.setLine
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.voice.ParsedSet
import androidx.compose.ui.graphics.luminance
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SetTypeTest {
    private val en = CommandParser(Catalog.builtIn)
    private val no = CommandParser(Catalog.builtIn, norwegian = true)
    private val f = SetType.FAILURE.bit
    private val d = SetType.DROP.bit
    private val m = SetType.MYO.bit

    private fun sets(text: String, p: CommandParser = en, ctx: ParseContext = ParseContext()): List<ParsedSet> =
        (p.parse(text, ctx) as? Command.Log)?.sets ?: throw AssertionError("$text gave ${p.parse(text, ctx)}")
    private fun press(kg: Double, reps: Int, marks: Int = 0) = ParsedSet("leg-press", kg, reps, marks = marks)

    @Test fun `the example from the user`() {
        for (s in listOf("leg press 140kg 3 reps 2 sets", "leg press 140 kilos 3 reps 2 sets", "Leg press, 140 kg, 2 sets of 3 reps", "two sets of leg press 140 kilos three reps"))
            assertEquals(s, List(2) { press(140.0, 3) }, sets(s))
        assertEquals(List(2) { press(140.0, 3) }, sets("beinpress 140 kilo 3 reps 2 sett", no))
    }

    @Test fun `set types in English`() {
        mapOf(
            "leg press 140 kg 3 reps to failure" to f, "leg press 140 kg 3 reps till failure" to f, "leg press 140 kg for 3 to complete failure" to f, "leg press 140 kg 3 reps failure" to f,
            "drop set leg press 140 kg 3 reps" to d, "leg press drop down set 140 kg 3 reps" to d, "leg press 140 kg 3 reps dropset" to d, "leg press 140 x 3 drop set" to d,
            "leg press 140 kg 3 myo reps" to m, "leg press 140 kg 3 reps myo rep" to m, "leg press 140 kg 3 mayo reps" to m, "myo rep match leg press 140 kg 3 reps" to m,
            "leg press 140 kg 3 reps drop set to failure" to (f or d), "leg press 140 kg 3 myo reps drop set to failure" to (f or d or m), "leg press 140 kg 3 reps" to 0,
        ).forEach { (said, marks) -> assertEquals(said, listOf(press(140.0, 3, marks)), sets(said)) }
    }

    @Test fun `set types in Norwegian`() {
        mapOf(
            "beinpress 140 kilo 3 reps til failure" to f, "beinpress 140 kilo 3 reps til utmattelse" to f, "beinpress 140 kilo 3 reps dropsett" to d, "beinpress 140 kilo 3 reps drop set" to d,
            "beinpress 140 kilo 3 myoreps" to m, "beinpress 140 kilo 3 myo reps til failure" to (m or f),
        ).forEach { (said, marks) -> assertEquals(said, listOf(press(140.0, 3, marks)), sets(said, no)) }
        assertEquals(listOf(press(140.0, 3), press(140.0, 3, f)), sets("beinpress 140 kilo 3 reps 2 sett siste settet til failure", no))
    }

    @Test fun `counted set types are sets and reps`() {
        assertEquals(List(3) { press(100.0, 8, d) }, sets("leg press 3 drop sets of 8 at 100 kg"))
        assertEquals(List(3) { press(100.0, 8, d) }, sets("three drop sets of leg press 100 kg 8 reps"))
        assertEquals(List(3) { press(100.0, 12, m) }, sets("leg press 100 kg 12 reps 3 myo rep sets"))
        assertEquals(List(2) { press(100.0, 8, f) }, sets("leg press 100 kg 8 reps 2 sets to failure"))
        assertEquals("only the last", listOf(press(100.0, 8), press(100.0, 8), press(100.0, 8, f)), sets("leg press 3 sets of 8 at 100 kg last one to failure"))
    }

    @Test fun `a type belongs to its own part of the sentence`() {
        assertEquals(listOf(press(100.0, 8), press(80.0, 6, f)), sets("leg press 100 kg 8 reps then 80 kg 6 reps to failure"))
        assertEquals(listOf(press(100.0, 8), press(60.0, 12, d)), sets("leg press 100 kg 8 reps drop set 60 kg 12 reps"))
        assertEquals(listOf(press(100.0, 8), press(60.0, 12, d), press(40.0, 15, d)), sets("leg press 100 kg 8 reps drop set 60 kg 12 reps drop set 40 kg 15 reps"))
    }

    @Test fun `several exercises in one breath`() {
        val bench = ParsedSet("bench-press", 80.0, 8)
        for (s in listOf("leg press 140 kg 3 reps 2 sets bench press 80 kg 8 reps", "leg press 140kg 3 reps 2 sets, bench press 80 kg 8 reps", "leg press 140 kg 3 reps 2 sets and bench press 80 kg 8 reps"))
            assertEquals(s, List(2) { press(140.0, 3) } + bench, sets(s))
        assertEquals(listOf(press(140.0, 3, f), bench, ParsedSet("plank", seconds = 60)), sets("leg press 140 kg 3 reps to failure bench press 80 kg 8 reps plank 60 seconds"))
        assertEquals(listOf(press(140.0, 3), ParsedSet("treadmill", seconds = 1200, distanceKm = 3.0)), sets("leg press 140 kg 3 reps treadmill 20 minutes 3 km"))
        // Whose are the two sets? Better to ask than to guess.
        for (s in listOf("leg press 140 kg 3 reps 2 sets of bench press 80 kg 8 reps", "140 kg leg press 3 reps bench press 80 kg 8 reps", "leg press bench press 80 kg 8 reps"))
            assertEquals(s, Command.Unclear, en.parse(s))
    }

    @Test fun `what is missing is asked for, and the type is kept`() {
        val c = en.parse("leg press to failure") as Command.Draft
        assertEquals(f, c.marks)
        val more = en.answer("140 kilos", c)!!
        val done = en.answer("3 with myo reps", more)!!
        assertEquals(listOf(press(140.0, 3, f or m)), done.parsed(Catalog.builtIn.first { it.id == "leg-press" }))
        assertEquals(listOf(press(100.0, 5, d)), sets("5 reps drop set", ctx = ParseContext("leg-press", 100.0, 8)))
    }

    @Test fun `the type can be corrected afterwards`() {
        val last = press(140.0, 3)
        for (s in listOf("to failure", "that was to failure", "it was to failure", "I went to failure")) assertEquals(s, Command.Edit(last, last.copy(marks = f), false), en.followUp(s, last))
        assertEquals(Command.Edit(last, last.copy(marks = d), false), en.followUp("make it a drop set", last))
        assertEquals(Command.Edit(last, last.copy(marks = f), false, one = true), en.followUp("the last one was to failure", last))
        val both = press(140.0, 3, f or d)
        assertEquals(both.copy(marks = f), en.followUp("not a drop set", both)!!.to)
        assertEquals(Command.Edit(last, last.copy(marks = m), true), en.followUp("same again with myo reps", last))
        assertEquals(last.copy(marks = f), no.followUp("det var til failure", last)!!.to)
        assertEquals("the type stays with other corrections", both.copy(reps = 5), en.followUp("I meant 5 reps", both)!!.to)
        assertNull(en.followUp("drop set 60 kg 10 reps", last))
    }

    @Test fun `the AI can say it too`() {
        val a = AiClient.parseReply("""{"sets":[{"exercise_id":"leg-press","weight_kg":140,"reps":3,"types":["failure","Drop","sideways"]},{"exercise_id":"leg-press","weight_kg":140,"reps":3}]}""", setOf("leg-press"), "x")!!
        assertEquals(listOf(press(140.0, 3, f or d), press(140.0, 3)), a.sets)
        assertTrue(AiClient.prompt(Catalog.builtIn, null, "").contains("\"types\""))
    }

    private fun set(id: Long, at: Long, marks: Int = 0, session: Long = 1, e: String = "leg-press") = SetEntry(id, session, e, 140.0, 3, createdAt = at, marks = marks)

    @Test fun `lines, words and marks`() {
        assertEquals(listOf(2, 1), WorkoutLog.lines(listOf(set(1, 1), set(2, 2), set(3, 3, f))).map { it.size })
        assertEquals("140 kg × 3", set(1, 1).full(Kind.WEIGHT))
        assertEquals("140 kg × 3 (failure, myo reps)", set(1, 1, f or m).full(Kind.WEIGHT))
        assertEquals("140×3   140×3 failure", colored(listOf(set(1, 1), set(2, 2, f)), Kind.WEIGHT).text)
        var marks = SetType.with(0, SetType.DROP, true)
        marks = SetType.with(marks, SetType.MYO, true)
        assertEquals(listOf(SetType.DROP, SetType.MYO), SetType.of(marks))
        assertEquals(m, SetType.with(marks, SetType.DROP, false))
    }

    @Test fun `only the numbers that matter`() {
        fun text(s: SetEntry, k: Kind, all: Boolean = false) = parts(listOf(s, s), k, all).joinToString(" ") { it.number + it.unit }
        val s = SetEntry(1, 1, "x", createdAt = 1)
        assertEquals("2sets 3reps 140kg", text(set(1, 1), Kind.WEIGHT))
        assertEquals("2sets 10reps", text(s.copy(reps = 10), Kind.BODYWEIGHT))
        assertEquals("2sets 10reps 0kg", text(s.copy(reps = 10), Kind.BODYWEIGHT, all = true))
        assertEquals("2sets 20min 3km", text(s.copy(seconds = 1200, distanceKm = 3.0), Kind.CARDIO))
        assertEquals("2sets 60sec", text(s.copy(seconds = 60), Kind.TIMED))
        // Kilos in the log, pounds on screen.
        try { Units.weight = com.nexoworko.app.data.WeightUnit.LB; assertEquals("2sets 3reps 308.6lb", text(set(1, 1), Kind.WEIGHT)) } finally { Units.weight = com.nexoworko.app.data.WeightUnit.KG }
    }

    @Test fun `a line for each set, and one more like the last`() {
        assertEquals("Set\u00A01: 140\u00A0kg\u00A0· 3\u00A0reps", setLine("Set 1", set(1, 1), Kind.WEIGHT).text)
        assertEquals("28\u00A0min\u00A0· 5\u00A0km", setLine("", SetEntry(1, 1, "treadmill", seconds = 1680, distanceKm = 5.0, createdAt = 1), Kind.CARDIO).text)
        val warm = set(3, 3).copy(warmup = true)
        assertEquals("the last working set, as a standard one", 2L to 0, next(listOf(set(1, 1), set(2, 2, f), warm)).let { it.id to it.marks })
        assertFalse(next(listOf(warm)).warmup)
    }

    @Test fun `the switch does all and a tap does one`() {
        var x = Folding(true).toggle("a")
        assertFalse(x.isOpen("a")); assertTrue(x.isOpen("b")); assertTrue(x.toggle("a").isOpen("a"))
        x = Folding(false).toggle("a")
        assertTrue(x.isOpen("a")); assertFalse(x.isOpen("b"))
        assertEquals(listOf("F", "DDS", "MYO"), SetType.entries.map { it.chip })
    }

    @Test fun `every kind of number has its own readable colour`() {
        assertEquals(Value.entries.size, Value.entries.map { it.argb }.distinct().size)
        Value.entries.forEach { v -> assertTrue(v.name, (v.color.luminance() + 0.05) / (CardHigh.luminance() + 0.05) >= 4.5) }
    }

    private val hour = 3_600_000L
    private val minute = 60_000L

    @Test fun `the list is open for three hours and is then archived`() {
        val start = 1_000 * hour
        val sets = mapOf(1L to listOf(set(1, start), set(2, start + hour)), 2L to listOf(set(3, start - 48 * hour, session = 2)))
        fun open(now: Long, end: Long? = null) = WorkoutLog.current(now, listOf(Session(1, start, end), Session(2, start - 48 * hour, start - 47 * hour))) { sets[it].orEmpty() }?.id
        // Running, finished by hand, and logged without a workout: all the same.
        for (end in listOf(null, start + hour + minute, start + hour)) {
            assertEquals(1L, open(start + hour, end)); assertEquals(1L, open(start + 4 * hour - minute, end))
            assertNull(open(start + 4 * hour, end)); assertNull(open(start + 30 * hour, end))
        }
        assertEquals(start + 4 * hour, WorkoutLog.closesAt(Session(1, start), sets.getValue(1)))
        // What is logged goes into the list that is open, and a new one after that.
        val all = listOf(Session(1, start, start + hour))
        assertEquals(1L, WorkoutLog.sessionFor(start + 4 * hour - minute, all) { sets[it].orEmpty() }?.id)
        assertNull(WorkoutLog.sessionFor(start + 4 * hour + 1, all) { sets[it].orEmpty() })
    }

    @Test fun `a workout just started has an empty list`() {
        val now = 1_000 * hour
        val done = listOf(set(1, now - hour))
        assertEquals(2L, WorkoutLog.current(now, listOf(Session(2, now - minute), Session(1, now - hour, now - hour))) { if (it == 1L) done else emptyList() }?.id)
        assertNull("a finished one without sets is nothing", WorkoutLog.current(now, listOf(Session(1, now - hour, now - hour))) { emptyList() })
    }

    /** Room refuses to open a migrated database that differs from its own idea of the table, so compare with that. */
    @Test fun `the migration makes the table Room expects`() {
        fun columns(version: Int) = Json.parseToJsonElement(File("schemas/com.nexoworko.app.data.GymDatabase/$version.json").readText()).jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
            .map { it.jsonObject }.associate { e -> e.getValue("tableName").jsonPrimitive.content to e.getValue("fields").jsonArray.map { it.jsonObject } }
        val old = columns(10)
        val new = columns(11)
        assertEquals(old - "sets", new - "sets")
        val added = new.getValue("sets") - old.getValue("sets").toSet()
        assertEquals(old.getValue("sets"), new.getValue("sets") - added.toSet())
        val c = added.single()
        fun text(key: String) = c.getValue(key).jsonPrimitive.content
        assertEquals("true", text("notNull"))
        assertEquals(listOf("ALTER TABLE sets ADD COLUMN ${text("columnName")} ${text("affinity")} NOT NULL DEFAULT ${text("defaultValue")}"), GymDatabase.SETS_TO_11)
        assertEquals(10 to 11, GymDatabase.FROM_10_TO_11.let { it.startVersion to it.endVersion })
    }

    @Test fun `backups keep the type, and old ones are standard sets`() {
        val b = Backup(createdAt = 1, sessions = listOf(Session(1, 1)), sets = listOf(set(1, 1, f or m), set(2, 2)))
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
        val old = Json.decodeFromString<Backup>("""{"createdAt":1,"sessions":[{"id":1,"startedAt":1}],"sets":[{"id":1,"sessionId":1,"exerciseId":"squat","weightKg":100.0,"reps":5,"warmup":true,"createdAt":1}]}""")
        assertEquals(0, old.sets.single().marks); assertTrue(old.sets.single().warmup)
    }

    @Test fun `other sentences are left alone`() {
        assertEquals(Command.Undo, en.parse("delete last set"))
        assertEquals(listOf(ParsedSet("squat", 100.0, 5)), sets("squat 100 for 5"))
        assertEquals("asked about, as before", Command.Unclear, en.parse("bench press 80 kg 8 reps last set"))
        assertFalse(sets("bench press 80 kg 8 reps").any { it.marks != 0 })
    }
}
