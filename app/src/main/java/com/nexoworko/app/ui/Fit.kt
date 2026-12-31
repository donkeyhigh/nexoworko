package com.nexoworko.app.ui

/** How the words of a button are shown, so they always stay inside it. */
data class Fit(val lines: List<String>, val icon: Boolean) { val text get() = lines.joinToString("\n") }

/** The words of one button and the room for them, without its padding. [icon] when it has one to leave out. */
class FitCell(val words: String, val width: Float, val icon: Boolean = true)

/** Buttons that stand together share one text size. The icons go first, then the size shrinks or the words take two lines. Nothing is ever cut. */
object Fits {
    private const val LINE = 1.2f
    /** The icon and the space after it, for a text of size 1. */
    const val ICON = 1.55f

    /** [height] is the room in each button. All sizes are in the unit [measure] uses for the width of a text of some size. */
    fun together(cells: List<FitCell>, height: Float, big: Float, small: Float, measure: (String, Float) -> Float): Pair<Float, List<Fit>> {
        val steps = generateSequence(big) { it * 0.97f }.takeWhile { it > small }.toList() + small
        fun one(c: FitCell, size: Float, icon: Boolean) = measure(c.words, size) + (if (icon) ICON * size else 0f) <= c.width && LINE * size <= height
        fun single(c: FitCell, size: Float) = if (c.icon && one(c, size, true)) Fit(listOf(c.words), true) else if (one(c, size, false)) Fit(listOf(c.words), false) else null
        fun split(c: FitCell, size: Float): Fit? {
            val at = c.words.lastIndexOf(' ')
            val lines = if (at < 0) return null else listOf(c.words.take(at), c.words.drop(at + 1))
            return Fit(lines, false).takeIf { lines.all { l -> measure(l, size) <= c.width } && 2 * LINE * size <= height }
        }
        steps.takeWhile { it >= big * 0.78f }.forEach { s -> if (cells.all { one(it, s, it.icon) }) return s to cells.map { Fit(listOf(it.words), it.icon) } }
        steps.takeWhile { it >= big * 0.84f }.forEach { s -> cells.mapNotNull { single(it, s) }.let { if (it.size == cells.size) return s to it } }
        steps.forEach { s -> cells.mapNotNull { single(it, s) ?: split(it, s) }.let { if (it.size == cells.size) return s to it } }
        return small to cells.map { single(it, small) ?: split(it, small) ?: Fit(it.words.split(' '), false) }
    }

    /** The largest size at which every part of [text] between spaces that may break fits in [width]. */
    fun size(text: String, width: Float, big: Float, measure: (String, Float) -> Float): Float =
        text.split(' ', '\n').maxOf { measure(it, big) }.let { if (it <= width) big else big * width / it }
}
