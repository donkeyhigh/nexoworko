package com.nexoworko.app.widget

/** The page of the app a block comes from. */
enum class WidgetPage(val label: String) { TRAIN("Train"), CALENDAR("Calendar"), EXERCISES("Exercises"), PROGRESS("Progress") }

/** One thing a widget can show. Buttons act, the others inform. [w] and [h] are the size it gets when added. */
enum class WidgetBlock(val label: String, val about: String, val button: Boolean, val page: WidgetPage, val w: Int, val h: Int) {
    TALK("Log it", "say what you did", true, WidgetPage.TRAIN, 2, 1),
    START("Start workout", "or continue it", true, WidgetPage.TRAIN, 2, 1),
    SAME("Same", "the next set like last time", true, WidgetPage.TRAIN, 2, 1),
    PLAN("Plan", "starts a plan", true, WidgetPage.TRAIN, 2, 1),
    FAST("Fast", "on and off, with a timer", true, WidgetPage.TRAIN, 2, 1),
    FAST_LOG("Fasting log", "your last fast", false, WidgetPage.TRAIN, 2, 1),
    LAST("Last workout", "or the one now", false, WidgetPage.TRAIN, 2, 1),
    QUOTE("Quote", "tap for another", false, WidgetPage.TRAIN, 4, 1),
    CALENDAR("Calendar", "days you trained", false, WidgetPage.CALENDAR, 4, 3),
    EXERCISE("Exercise", "last and best set", false, WidgetPage.EXERCISES, 2, 1),
    SEARCH("Find exercise", "opens the list", true, WidgetPage.EXERCISES, 2, 1),
    WEEK("This week", "workouts and weight lifted", false, WidgetPage.PROGRESS, 2, 1),
    STREAK("Streak", "weeks in a row", false, WidgetPage.PROGRESS, 2, 1),
    RECORD("Latest record", "your newest best", false, WidgetPage.PROGRESS, 2, 1),
    CHART("Lifted per week", "the last 8 weeks", false, WidgetPage.PROGRESS, 4, 2),
    /** The same as [TALK] now. Only for setups and backups that have it. */
    DONE("Log by voice", "say what you did", true, WidgetPage.TRAIN, 4, 2),
    /** The same as [SAME] now. */
    AGAIN("Last set again", "logs it once more", true, WidgetPage.TRAIN, 2, 1),
    OFTEN_1("Shortcut 1", "a favorite, or what you do most", true, WidgetPage.TRAIN, 2, 1),
    LOG("Session log", "what you did, latest first", false, WidgetPage.TRAIN, 4, 3),
    UNDO("Undo", "takes back the last set", true, WidgetPage.TRAIN, 2, 1),
    FAILURE("To failure", "checks it for the last set", true, WidgetPage.TRAIN, 2, 1),
    DROP("Drop Down Set", "checks it for the last set", true, WidgetPage.TRAIN, 2, 1),
    MYO("MYO rep", "checks it for the last set", true, WidgetPage.TRAIN, 2, 1),
    OFTEN_2("Shortcut 2", "the next favorite", true, WidgetPage.TRAIN, 2, 1),
    COACH("Coach", "ask it anything", true, WidgetPage.TRAIN, 2, 1),
}

/** Two pairs of blocks became one each. The old names stay in the list, because saved setups use them. */
val WidgetBlock.merged: WidgetBlock get() = when (this) { WidgetBlock.DONE -> WidgetBlock.TALK; WidgetBlock.AGAIN -> WidgetBlock.SAME; else -> this }

object WidgetLayout {
    /** What belongs to logging by voice comes first in the editor, in front of the many plans. */
    val LOGGING = listOf(WidgetBlock.TALK, WidgetBlock.SAME, WidgetBlock.COACH, WidgetBlock.LOG, WidgetBlock.FAILURE, WidgetBlock.DROP, WidgetBlock.MYO, WidgetBlock.UNDO)

    private const val MIN_ROW = 56
    private const val MIN_CELL = 84

    /**
     * Arranges [blocks] in rows for a widget of [width] x [height] dp. Buttons share rows with buttons and facts with
     * facts; a quote gets its own row while there is room. Blocks that do not fit are left out from the end.
     */
    fun rows(blocks: List<WidgetBlock>, width: Int, height: Int): List<List<WidgetBlock>> {
        val maxRows = (height / MIN_ROW).coerceAtLeast(1)
        val maxPerRow = (width / MIN_CELL).coerceIn(1, 4)
        for (perRow in (if (width < 2 * MIN_CELL) 1 else 2).coerceAtMost(maxPerRow)..maxPerRow) {
            group(blocks, perRow).let { if (it.size <= maxRows) return it }
        }
        // Too small for everything: ignore the grouping and fill what there is.
        return blocks.take(maxRows * maxPerRow).chunked(maxPerRow)
    }

    /** [row] with LOG IT first or last, for the hand that holds the phone. The others keep their order. */
    fun handed(row: List<WidgetBlock>, left: Boolean): List<WidgetBlock> =
        if (WidgetBlock.TALK !in row) row else (row - WidgetBlock.TALK).let { if (left) listOf(WidgetBlock.TALK) + it else it + WidgetBlock.TALK }

    private fun group(blocks: List<WidgetBlock>, perRow: Int): List<List<WidgetBlock>> {
        val rows = mutableListOf<MutableList<WidgetBlock>>()
        for (b in blocks) {
            val row = rows.lastOrNull()
            val fits = row != null && row.size < perRow && row[0].button == b.button && b != WidgetBlock.QUOTE && row[0] != WidgetBlock.QUOTE
            if (fits) row!! += b else rows += mutableListOf(b)
        }
        return rows
    }
}
