package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Favourite
import com.nexoworko.app.data.GymDatabase
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import com.nexoworko.app.widget.Design
import com.nexoworko.app.widget.Setup
import com.nexoworko.app.widget.Tile
import com.nexoworko.app.widget.WidgetBlock
import com.nexoworko.app.widget.QuickWidget
import com.nexoworko.app.widget.Widgets
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FavouriteTest {
    private val en = CommandParser(Catalog.builtIn)
    private val no = CommandParser(Catalog.builtIn, norwegian = true)
    private val onBench = ParseContext("bench-press", 80.0, 8)

    @Test fun `a star can be given and taken by voice`() {
        listOf("favorite leg press", "favourite leg press", "add leg press to my favorites", "add leg press to favourites", "make leg press a favorite", "leg press is a favorite")
            .forEach { assertEquals(it, Command.Favourite("leg-press", true), en.parse(it, onBench)) }
        listOf("unfavorite leg press", "remove leg press from favorites", "delete leg press from my favorites", "leg press is no longer a favorite")
            .forEach { assertEquals(it, Command.Favourite("leg-press", false), en.parse(it, onBench)) }
        assertEquals(Command.Favourite("bench-press", true), en.parse("add this to my favorites", onBench))
        assertEquals(Command.Favourite("bench-press", false), en.parse("remove it from favorites", onBench))
        listOf("favoriser beinpress", "legg til beinpress i favoritter", "beinpress favoritt").forEach { assertEquals(it, Command.Favourite("leg-press", true), no.parse(it)) }
        listOf("fjern beinpress fra favoritter", "fjern beinpress fra favorittene mine").forEach { assertEquals(it, Command.Favourite("leg-press", false), no.parse(it)) }
    }

    @Test fun `other sentences are left alone`() {
        listOf("favorite", "what is my favorite exercise", "leg press 140 kilos 8 reps", "remove that", "undo", "favorite leg press 140 kilos 8 reps", "add 5 kilos")
            .forEach { assertFalse(it, en.parse(it) is Command.Favourite) }
        assertEquals(Command.Undo, en.parse("remove the last set", onBench))
    }

    private fun set(id: Long, exercise: String) = SetEntry(id, id, exercise, 50.0, 8, createdAt = id)
    private fun data(vararg stars: String) = GymData(
        true, sessions = (1L..5L).map { Session(it, it) }, sets = listOf(set(1, "squat"), set(2, "squat"), set(3, "squat"), set(4, "deadlift"), set(5, "deadlift")), favourites = stars.toSet(),
    )

    @Test fun `favourites come first among the shortcuts, the most used one in front`() {
        assertEquals(listOf("squat", "deadlift"), data().shortcuts(4).map { it.id })
        assertEquals(listOf("leg-press", "squat", "deadlift"), data("leg-press").shortcuts(4).map { it.id })
        assertEquals(listOf("deadlift", "leg-press", "squat"), data("leg-press", "deadlift").shortcuts(4).map { it.id })
        assertEquals(listOf("deadlift", "leg-press"), data("leg-press", "deadlift").shortcuts(2).map { it.id })
        // One that has been deleted since is left out.
        assertEquals(listOf("squat"), data("custom-gone").shortcuts(1).map { it.id })
    }

    @Test fun `backups keep the favourites, and old ones have none`() {
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), favourites = listOf(Favourite("leg-press", 3)))
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
        assertTrue(Json.decodeFromString<Backup>("""{"createdAt":1,"sessions":[],"sets":[]}""").favourites.isEmpty())
    }

    @Test fun `the migration makes the table Room expects`() {
        fun tables(version: Int) = Json.parseToJsonElement(File("schemas/com.nexoworko.app.data.GymDatabase/$version.json").readText()).jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
            .map { it.jsonObject }.associateBy { it.getValue("tableName").jsonPrimitive.content }
        assertEquals(tables(11), tables(12) - "favourites")
        val sql = tables(12).getValue("favourites").getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", "favourites").replace("`", "").replace(" )", ")")
        assertEquals(sql, GymDatabase.FAVOURITES)
        assertEquals(11 to 12, GymDatabase.FROM_11_TO_12.let { it.startVersion to it.endVersion })
    }

    @Test fun `setups from before the blocks were merged still load`() {
        val saved = """[{"id":"setup-1","name":"Mine","design":{"tiles":[{"block":"DONE","x":0,"y":0,"w":4,"h":2},{"block":"AGAIN","x":0,"y":2,"w":2,"h":1},{"block":"OFTEN_1","x":2,"y":2,"w":2,"h":1}]}}]"""
        val design = Json.decodeFromString<List<Setup>>(saved).single().design.merged()
        assertEquals(Design(listOf(Tile(WidgetBlock.TALK, 0, 0, 4, 2), Tile(WidgetBlock.SAME, 0, 2, 2, 1), Tile(WidgetBlock.OFTEN_1, 2, 2, 2, 1))), design)
        assertTrue(Design.TEMPLATES.all { (_, d) -> d == d.merged() })
    }

    @Test fun `merged widgets are no longer offered but keep their receiver`() {
        val names = Widgets.ready.map { it.second.javaClass.simpleName }
        val manifest = File("src/main/AndroidManifest.xml").readText()
        for ((old, xml) in listOf("DoneWidget" to "widget_done", "ListDoneWidget" to "widget_list_done")) {
            assertFalse(old in names)
            assertTrue(old, "\".widget.$old\"" in manifest)
            assertTrue(xml, "hide_from_picker" in File("src/main/res/xml/$xml.xml").readText())
        }
        assertEquals(listOf(WidgetBlock.TALK, WidgetBlock.SAME), QuickWidget().blocks(70))
        assertEquals(4, QuickWidget().blocks(150).size)
    }
}
