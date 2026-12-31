package com.nexoworko.app.widget

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** A block at a place in the grid. [arg] is the plan or exercise it is about. */
@Serializable
data class Tile(val block: WidgetBlock, val x: Int, val y: Int, val w: Int, val h: Int, val arg: String = "") {
    fun overlaps(o: Tile) = x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h
}

/** A widget the user has built: tiles on a grid of [COLUMNS] columns. The grid stretches to the size of the widget. */
@Serializable
data class Design(val tiles: List<Tile> = emptyList()) {
    /**
     * With the blocks of today, for a design made before some of them were merged. Never two buttons that do the same:
     * the largest stays, and the others become something the widget does not have yet.
     */
    fun merged(): Design {
        val now = tiles.map { it.copy(block = it.block.merged) }
        val first = now.filter { it.block.button }.groupBy { it.block to it.arg }.mapValues { (_, same) -> same.maxBy { it.w * it.h } }
        val spare = SPARE.filter { b -> now.none { it.block == b } }.toMutableList()
        return Design(now.mapNotNull { t ->
            if (!t.block.button || first[t.block to t.arg] === t) t else spare.removeFirstOrNull()?.let { t.copy(block = it, arg = "") }
        })
    }

    /** With LOG IT on the side the user wants it. Only for designs that come with the app; the user's own stay as they were built. */
    fun handed(left: Boolean): Design {
        val log = tiles.firstOrNull { it.block == WidgetBlock.TALK } ?: return this
        val middle = 2 * log.x + log.w
        return if (if (left) middle <= COLUMNS else middle >= COLUMNS) this else Design(tiles.map { it.copy(x = COLUMNS - it.x - it.w) })
    }

    /** A button is offered once per widget. */
    fun has(t: Tile) = t.block.button && tiles.any { it.block == t.block && it.arg == t.arg }

    val rows get() = tiles.maxOfOrNull { it.y + it.h } ?: 0

    /**
     * Puts [tile] exactly where the user dropped it, replacing number [index] if given. Tiles in the way move to a free
     * place, or shrink when there is none. Null when they cannot fit at all.
     */
    fun put(tile: Tile, index: Int? = null): Design? {
        val t = tile.copy(
            w = tile.w.coerceIn(1, COLUMNS), h = tile.h.coerceIn(1, MAX_ROWS),
        ).let { it.copy(x = it.x.coerceIn(0, COLUMNS - it.w), y = it.y.coerceIn(0, MAX_ROWS - it.h)) }
        val result = tiles.toMutableList()
        val at = index ?: result.size.also { result += t }
        result[at] = t
        val blocked = result.indices.filter { it != at && result[it].overlaps(t) }
        val taken = result.filterIndexed { i, _ -> i !in blocked }.toMutableList()
        for (i in blocked) {
            val spot = fit(result[i], taken) ?: return null
            result[i] = spot
            taken += spot
        }
        return Design(result)
    }

    /** Adds a tile in the first free place. */
    fun add(tile: Tile): Design? = fit(tile, tiles)?.let { Design(tiles + it) }

    fun remove(index: Int) = Design(tiles.filterIndexed { i, _ -> i != index })

    private fun fit(t: Tile, taken: List<Tile>): Tile? {
        val visible = maxOf(rows, VISIBLE_ROWS)
        val sizes = listOf(t.w to t.h, t.w to 1, minOf(t.w, 2) to t.h, minOf(t.w, 2) to 1, 1 to 1).distinct()
        return sizes.firstNotNullOfOrNull { (w, h) -> free(t.copy(w = w, h = h), taken, visible) }
            ?: sizes.firstNotNullOfOrNull { (w, h) -> free(t.copy(w = w, h = h), taken, MAX_ROWS) }
    }

    private fun free(t: Tile, taken: List<Tile>, rows: Int): Tile? {
        for (y in 0..rows - t.h) for (x in 0..COLUMNS - t.w) t.copy(x = x, y = y).let { if (taken.none(it::overlaps)) return it }
        return null
    }

    companion object {
        const val COLUMNS = 4
        const val MAX_ROWS = 8
        const val VISIBLE_ROWS = 4
        private val SPARE = listOf(WidgetBlock.COACH, WidgetBlock.UNDO, WidgetBlock.FAST, WidgetBlock.START, WidgetBlock.SEARCH)

        /** What the "smaller" and "bigger" buttons step through. */
        val SIZES = listOf(1 to 1, 2 to 1, 2 to 2, 4 to 1, 4 to 2, 4 to 3, 4 to 4)

        fun nextSize(t: Tile, bigger: Boolean): Pair<Int, Int>? {
            val area = t.w * t.h
            return if (bigger) SIZES.firstOrNull { it.first * it.second > area || it.first * it.second == area && it.first > t.w }
            else SIZES.lastOrNull { it.first * it.second < area || it.first * it.second == area && it.first < t.w }
        }

        /** Places to start from when building a widget. */
        val TEMPLATES: List<Pair<String, Design>> by lazy {
            listOf(
                "Voice log" to VOICE_LOG,
                "Starter" to STARTER,
                "Dashboard" to Design(listOf(
                    Tile(WidgetBlock.START, 0, 0, 2, 1), Tile(WidgetBlock.TALK, 2, 0, 2, 1), Tile(WidgetBlock.WEEK, 0, 1, 2, 1),
                    Tile(WidgetBlock.LAST, 2, 1, 2, 1), Tile(WidgetBlock.QUOTE, 0, 2, 4, 1),
                )),
                "Big mic" to Design(listOf(Tile(WidgetBlock.TALK, 0, 0, 4, 2), Tile(WidgetBlock.SAME, 0, 2, 2, 1), Tile(WidgetBlock.LAST, 2, 2, 2, 1))),
                "Numbers" to Design(listOf(
                    Tile(WidgetBlock.WEEK, 0, 0, 2, 1), Tile(WidgetBlock.STREAK, 2, 0, 1, 1), Tile(WidgetBlock.TALK, 3, 0, 1, 1),
                    Tile(WidgetBlock.CHART, 0, 1, 4, 2), Tile(WidgetBlock.RECORD, 0, 3, 4, 1),
                )),
                "Calendar" to Design(listOf(Tile(WidgetBlock.CALENDAR, 0, 0, 4, 3), Tile(WidgetBlock.START, 0, 3, 2, 1), Tile(WidgetBlock.STREAK, 2, 3, 2, 1))),
                "My plans" to Design(listOf("push", "pull", "legs", "full-body").mapIndexed { i, id -> Tile(WidgetBlock.PLAN, i % 2 * 2, i / 2, 2, 1, id) }),
                "Blank" to Design(),
            )
        }

        /** One big button to talk to, and what it has logged in this session. */
        val VOICE_LOG = voiceLog(360)
        /** In a taller widget the button stays as it is and the list gets the room. */
        fun voiceLog(height: Int) = Design(listOf(Tile(WidgetBlock.TALK, 0, 0, 4, 2), Tile(WidgetBlock.LOG, 0, 2, 4, (height / 60 - 2).coerceIn(3, MAX_ROWS))))
        val STARTER = Design(listOf(Tile(WidgetBlock.TALK, 0, 0, 2, 2), Tile(WidgetBlock.START, 2, 0, 2, 1), Tile(WidgetBlock.STREAK, 2, 1, 2, 1)))
    }
}

/** A saved, named design. Every widget that uses it follows its changes; a copy is independent. */
@Serializable
data class Setup(val id: String, val name: String, val design: Design)

/** Kept apart from the widget ids, so setups survive a change of phone while the ids do not. */
class Setups(context: Context) {
    private val p = context.getSharedPreferences("widget_setups", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun all(): List<Setup> = runCatching { json.decodeFromString<List<Setup>>(p.getString("all", null) ?: "[]") }.getOrDefault(emptyList())
        .map { s -> s.copy(design = s.design.merged()) }
    fun get(id: String?): Setup? = all().firstOrNull { it.id == id }

    fun save(s: Setup) {
        val old = all()
        write(if (old.any { it.id == s.id }) old.map { if (it.id == s.id) s else it } else old + s)
    }

    fun delete(id: String) = write(all().filter { it.id != id })
    private fun write(l: List<Setup>) = p.edit().putString("all", json.encodeToString(l)).apply()

    companion object {
        fun newId() = "setup-${System.currentTimeMillis().toString(36)}"

        /** "Push day" -> "Push day 2" -> "Push day 3" */
        fun freeName(name: String, taken: Collection<String>): String {
            if (name !in taken) return name
            val base = name.replace(Regex(" \\d+$"), "")
            return generateSequence(2) { it + 1 }.map { "$base $it" }.first { it !in taken }
        }
    }
}
