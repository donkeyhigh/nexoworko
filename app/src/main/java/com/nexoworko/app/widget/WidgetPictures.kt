package com.nexoworko.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.nexoworko.app.data.weekStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Tiles that widgets cannot build from text and buttons. Sizes are in dp. */
object WidgetPictures {
    private const val ACCENT = 0xFFC8FF3E.toInt()
    private const val ON_ACCENT = 0xFF10150A.toInt()
    private const val INK = 0xFFF5F7F8.toInt()
    private const val MUTED = 0xFFA6B0B8.toInt()
    private const val DIM = 0xFF3A434B.toInt()

    private inline fun draw(c: Context, w: Int, h: Int, block: Canvas.(Paint) -> Unit): Bitmap {
        val d = c.resources.displayMetrics.density
        val bitmap = Bitmap.createBitmap((w * d).toInt().coerceAtLeast(1), (h * d).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { scale(d, d) }.block(Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD })
        return bitmap
    }

    private fun Canvas.centered(text: String, x: Float, y: Float, p: Paint) {
        p.textAlign = Paint.Align.CENTER
        drawText(text, x, y - (p.ascent() + p.descent()) / 2, p)
    }

    /** The month when there is room, otherwise this week. Training days are filled. */
    fun calendar(c: Context, today: LocalDate, trained: Set<LocalDate>, w: Int, h: Int) = draw(c, w, h) { p ->
        val month = h >= 120 && w >= 120
        val pad = if (w < 110) 4f else 10f
        val first = if (month) today.withDayOfMonth(1).weekStart() else today.weekStart()
        val weeks = if (month) generateSequence(first) { it.plusWeeks(1) }.takeWhile { it <= today.withDayOfMonth(today.lengthOfMonth()) }.count() else 1
        val title = if (month) 22f else 0f
        if (month) {
            p.textSize = 15f; p.color = INK; p.textAlign = Paint.Align.LEFT
            drawText(today.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)), pad + 2, pad + 14, p)
        }
        val cellW = (w - 2 * pad) / 7
        val cellH = (h - 2 * pad - title) / (weeks + 1)
        val r = minOf(cellW, cellH) / 2 * 0.88f
        fun x(i: Int) = pad + cellW * (i + 0.5f)
        fun y(i: Int) = pad + title + cellH * (i + 0.5f)
        "MTWTFSS".forEachIndexed { i, ch -> p.textSize = minOf(r * 1.1f, 14f); p.color = MUTED; centered("$ch", x(i), y(0), p) }
        for (i in 0 until weeks * 7) {
            val day = first.plusDays(i.toLong())
            if (month && day.month != today.month) continue
            val cx = x(i % 7)
            val cy = y(i / 7 + 1)
            val on = day in trained
            if (on) { p.color = ACCENT; drawCircle(cx, cy, r, p) }
            if (day == today) { p.color = if (on) INK else ACCENT; p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f; drawCircle(cx, cy, r, p); p.style = Paint.Style.FILL }
            p.textSize = minOf(r * 1.15f, 17f)
            p.color = if (on) ON_ACCENT else if (day > today) MUTED else INK
            centered("${day.dayOfMonth}", cx, cy, p)
        }
    }

    /** Bars per week, this week in colour. */
    fun chart(c: Context, volumes: List<Double>, w: Int, h: Int) = draw(c, w, h) { p ->
        val pad = if (w < 110) 6f else 12f
        val title = if (h >= 90 && w >= 110) 22f else 0f
        if (title > 0) { p.textSize = 14f; p.color = MUTED; p.textAlign = Paint.Align.LEFT; drawText("Lifted per week", pad, pad + 12, p) }
        val top = volumes.maxOrNull()?.takeIf { it > 0 } ?: 1.0
        val step = (w - 2 * pad) / volumes.size
        val room = h - 2 * pad - title
        volumes.forEachIndexed { i, v ->
            p.color = if (i == volumes.lastIndex) ACCENT else DIM
            val bar = (room * v / top).toFloat().coerceAtLeast(3f)
            drawRoundRect(RectF(pad + step * i + step * 0.12f, h - pad - bar, pad + step * (i + 1) - step * 0.12f, h - pad), 5f, 5f, p)
        }
    }
}
