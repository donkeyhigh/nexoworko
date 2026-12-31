package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.BuiltInPlans
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Stats
import com.nexoworko.app.ui.Folding
import com.nexoworko.app.widget.Design
import com.nexoworko.app.widget.SessionList
import com.nexoworko.app.widget.Setup
import com.nexoworko.app.widget.Setups
import com.nexoworko.app.widget.Tile
import com.nexoworko.app.widget.WidgetBlock
import com.nexoworko.app.widget.WidgetBlock.*
import com.nexoworko.app.widget.WidgetLayout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class WidgetTest {
    private val dashboard = listOf(START, TALK, WEEK, LAST, QUOTE)

    @Test fun `adapts to the size`() {
        assertEquals(listOf(listOf(START, TALK), listOf(WEEK, LAST), listOf(QUOTE)), WidgetLayout.rows(dashboard, 320, 260))
        assertEquals(dashboard.map { listOf(it) }, WidgetLayout.rows(dashboard, 100, 400))
        assertEquals(listOf(listOf(TALK, SAME)), WidgetLayout.rows(listOf(TALK, SAME), 320, 70))
        assertEquals(listOf(listOf(TALK)), WidgetLayout.rows(listOf(TALK, SAME), 70, 70))
    }

    @Test fun `never makes more rows than fit and keeps the first blocks`() {
        for (w in 40..500 step 20) for (h in 40..600 step 20) {
            val rows = WidgetLayout.rows(WidgetBlock.entries, w, h)
            assertTrue(rows.isNotEmpty() && rows.all { it.isNotEmpty() })
            assertTrue("$w x $h", rows.size <= maxOf(1, h / 56))
            assertEquals(WidgetBlock.entries.take(rows.flatten().size), rows.flatten())
        }
    }

    private fun Design.sound() = tiles.indices.all { i -> tiles.indices.all { j -> i == j || !tiles[i].overlaps(tiles[j]) } } &&
        tiles.all { it.x >= 0 && it.y >= 0 && it.w > 0 && it.h > 0 && it.x + it.w <= Design.COLUMNS && it.y + it.h <= Design.MAX_ROWS }

    @Test fun `a dropped tile stays where it was dropped and others make room`() {
        val d = Design(listOf(Tile(TALK, 0, 0, 2, 1), Tile(START, 2, 0, 2, 1)))
        val swapped = d.put(Tile(TALK, 2, 0, 2, 1), 0)!!
        assertEquals(listOf(Tile(TALK, 2, 0, 2, 1), Tile(START, 0, 0, 2, 1)), swapped.tiles)
        val big = d.put(Tile(TALK, 0, 0, 4, 2), 0)!!
        assertEquals(Tile(TALK, 0, 0, 4, 2), big.tiles[0])
        assertEquals(Tile(START, 0, 2, 2, 1), big.tiles[1])
    }

    @Test fun `fills up with small tiles and then says no`() {
        var d = Design()
        repeat(Design.COLUMNS * Design.MAX_ROWS) { d = d.add(Tile(WEEK, 0, 0, 1, 1))!! }
        assertTrue(d.sound())
        assertNull(d.add(Tile(WEEK, 0, 0, 1, 1)))
        assertNull(d.put(Tile(WEEK, 0, 0, 2, 1), 0))
    }

    @Test fun `random editing never overlaps, loses or grows out of the grid`() {
        val r = Random(7)
        repeat(300) {
            var d = Design()
            repeat(25) {
                val t = Tile(WidgetBlock.entries.random(r), r.nextInt(-1, 6), r.nextInt(-1, 9), r.nextInt(1, 6), r.nextInt(1, 5))
                val index = d.tiles.indices.randomOrNull(r)?.takeIf { r.nextBoolean() }
                val next = d.put(t, index) ?: return@repeat
                assertTrue(next.sound())
                assertEquals(d.tiles.size + if (index == null) 1 else 0, next.tiles.size)
                d = next
            }
        }
    }

    @Test fun `templates fit and use plans that exist`() {
        for ((name, d) in Design.TEMPLATES) {
            assertTrue(name, d.sound())
            d.tiles.filter { it.block == PLAN }.forEach { t -> assertTrue(t.arg, BuiltInPlans.all.any { it.id == t.arg }) }
        }
    }

    @Test fun `old backups without the new parts can still be read`() {
        val b = Json.decodeFromString<Backup>("""{"createdAt":1,"sessions":[{"id":1,"startedAt":1}],"sets":[]}""")
        assertEquals("", b.sessions.single().superset)
        assertTrue(b.widgets.isEmpty() && b.pain.isEmpty() && b.rests.isEmpty() && b.bodyWeights.isEmpty())
    }

    @Test fun `size buttons go all the way up and down`() {
        var t = Tile(QUOTE, 0, 0, 1, 1)
        repeat(Design.SIZES.size - 1) { t = Design.nextSize(t, true)!!.let { (w, h) -> t.copy(w = w, h = h) } }
        assertEquals(4 to 4, t.w to t.h)
        assertNull(Design.nextSize(t, true))
        repeat(Design.SIZES.size - 1) { t = Design.nextSize(t, false)!!.let { (w, h) -> t.copy(w = w, h = h) } }
        assertEquals(1 to 1, t.w to t.h)
    }

    @Test fun `copies get their own name and setups survive saving`() {
        assertEquals("Push 2", Setups.freeName("Push", listOf("Push")))
        assertEquals("Push 3", Setups.freeName("Push 2", listOf("Push", "Push 2")))
        val s = listOf(Setup("a", "Push", Design.STARTER))
        assertEquals(s, Json.decodeFromString<List<Setup>>(Json.encodeToString(s)))
    }

    @Test fun `finds the newest record`() {
        fun set(id: Long, exercise: String, kg: Double, warmup: Boolean = false) = SetEntry(id, 1, exercise, kg, 5, warmup = warmup, createdAt = id)
        assertNull(Stats.latestRecord(listOf(set(1, "squat", 100.0))))
        assertEquals(3L, Stats.latestRecord(listOf(set(1, "squat", 100.0), set(2, "bench", 60.0), set(3, "squat", 105.0), set(4, "bench", 60.0), set(5, "bench", 90.0, true)))!!.id)
    }

    @Test fun `counts weeks in a row`() {
        val today = LocalDate.of(2026, 12, 29) // Tuesday
        fun streak(vararg ago: Long) = Stats.weekStreak(ago.map { today.minusDays(it) }, today)
        assertEquals(0, streak())
        assertEquals(1, streak(0))
        assertEquals(3, streak(0, 1, 7, 14))
        assertEquals(2, streak(7, 14)) // nothing yet this week
        assertEquals(0, streak(14))
        assertEquals(1, streak(1, 14))
    }

    @Test fun `folding of a session list is kept until the next session`() {
        val f = Folding(open = false).toggle("bench-press").toggle("own, one")
        val saved = SessionList.write(f, 7)
        assertEquals(f, SessionList.read(saved, 7))
        assertTrue(SessionList.read(saved, 7).isOpen("bench-press"))
        // The switch stays, the single exercises do not.
        assertEquals(Folding(open = false), SessionList.read(saved, 8))
        assertEquals(Folding(open = false), SessionList.read(saved, null))
        assertEquals(Folding(), SessionList.read(null, 7))
        assertEquals(Folding(), SessionList.read("nonsense", 7))
    }

    @Test fun `a widget never has two buttons that do the same`() {
        val d = Design(listOf(Tile(TALK, 0, 0, 2, 1), Tile(DONE, 0, 1, 2, 2), Tile(SAME, 2, 0, 2, 1), Tile(AGAIN, 2, 1, 2, 1), Tile(PLAN, 0, 3, 2, 1, "push"), Tile(PLAN, 2, 3, 2, 1, "pull")))
        val now = d.merged()
        assertEquals(listOf(COACH, TALK, SAME, UNDO, PLAN, PLAN), now.tiles.map { it.block })
        assertEquals(d.tiles.map { listOf(it.x, it.y, it.w, it.h) }, now.tiles.map { listOf(it.x, it.y, it.w, it.h) })
        assertEquals(now, now.merged())
        assertTrue(now.has(Tile(TALK, 0, 0, 1, 1)) && now.has(Tile(PLAN, 0, 0, 1, 1, "push")) && !now.has(Tile(PLAN, 0, 0, 1, 1, "legs")))
        for ((_, t) in Design.TEMPLATES) assertEquals(t, t.merged())
    }

    @Test fun `log it stands on the side of the hand`() {
        assertEquals(listOf(SAME, TALK), WidgetLayout.handed(listOf(TALK, SAME), false))
        assertEquals(listOf(TALK, SAME, OFTEN_1), WidgetLayout.handed(listOf(SAME, TALK, OFTEN_1), true))
        assertEquals(listOf(WEEK, LAST), WidgetLayout.handed(listOf(WEEK, LAST), true))
        for ((name, d) in Design.TEMPLATES) for (left in listOf(false, true)) {
            val h = d.handed(left)
            assertTrue(name, h.sound() && h.handed(left) == h)
            h.tiles.firstOrNull { it.block == TALK }?.let { t -> assertTrue(name, if (left) 2 * t.x + t.w <= Design.COLUMNS else 2 * t.x + t.w >= Design.COLUMNS) }
        }
    }

    @Test fun `a taller voice log gives the room to the list`() {
        for (h in 300..600 step 20) Design.voiceLog(h).let { d -> assertTrue("$h", h * d.tiles[0].h / d.rows in 110..150) }
        assertTrue(Design.voiceLog(600).tiles[1].h > Design.voiceLog(360).tiles[1].h)
    }

    @Test fun `the one folding button closes while anything is open`() {
        val ids = listOf("squat", "bench-press")
        assertTrue(Folding(true).anyOpen(ids))
        assertTrue(!Folding(false).anyOpen(ids))
        assertTrue(Folding(false).toggle("squat").anyOpen(ids))
        assertTrue(!Folding(true).toggle("squat").toggle("bench-press").anyOpen(ids))
        // An empty list keeps the last choice.
        assertTrue(Folding(true).anyOpen(emptyList()) && !Folding(false).anyOpen(emptyList()))
    }
}
