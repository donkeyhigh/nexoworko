package com.nexoworko.app.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a shared workout or month says. Injuries and notes are left out on purpose, and body weight unless the user adds it. */
data class ShareCard(val title: String, val date: String, val stats: List<Pair<String, String>>, val rows: List<Row>, val more: Int, val picture: Int) {
    data class Row(val name: String, val best: String, val sets: String, val badge: String?)

    companion object {
        const val MAX_ROWS = 8
        private val day = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)

        /** Null when there is nothing to show. */
        fun of(d: GymData, sessionId: Long): ShareCard? {
            val s = d.sessionById[sessionId] ?: return null
            val sets = d.setsBySession[sessionId].orEmpty().filter { !it.warmup && it.exerciseId in d.exerciseById }
            if (sets.isEmpty()) return null
            val records = Stats.sessionRecords(d.sets, sessionId)
            val rows = sets.groupBy { it.exerciseId }.map { (id, list) ->
                val e = d.exerciseById.getValue(id)
                val goal = d.goals[id]?.takeIf { g ->
                    g.reached(list) && !g.reached(d.setsByExercise[id].orEmpty().filter { it.createdAt < list.first().createdAt })
                }
                Row(e.name, Stats.best(list)!!.describe(e.kind), if (list.size == 1) "1 set" else "${list.size} sets", if (goal != null) "GOAL REACHED" else if (id in records) "NEW RECORD" else null)
            }
            val minutes = (((s.endedAt ?: sets.last().createdAt) - s.startedAt) / 60_000).toInt()
            val volume = d.volume(sets)
            return ShareCard(
                s.name.ifEmpty { "Workout" } + if (s.fasted) " · fasted" else "", s.startedAt.toDate().format(day),
                listOfNotNull(
                    (if (minutes >= 60) "%d:%02d".format(Locale.US, minutes / 60, minutes % 60) else "$minutes") to (if (minutes >= 60) "hours" else "minutes"),
                    "${sets.size}" to if (sets.size == 1) "set" else "sets",
                    (Units.total(volume) to "lifted").takeIf { volume > 0 },
                ),
                // With a long workout, what was special must not be cut off.
                rows.sortedByDescending { it.badge != null }.take(MAX_ROWS).let { kept -> rows.filter { it in kept } }, (rows.size - MAX_ROWS).coerceAtLeast(0),
                Backdrops.pictures[Math.floorMod(sessionId, Backdrops.pictures.size.toLong()).toInt()],
            )
        }
    }
}

object SharePicture {
    private const val W = 1080
    private const val PAD = 72f

    suspend fun send(context: Context, card: ShareCard, title: String = "Share the workout") {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            // Recent ones may still be on their way out through another app.
            dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 86_400_000 }?.forEach { it.delete() }
            File(dir, "nexoworko-${System.currentTimeMillis()}.png").also { f ->
                val bitmap = draw(context, card)
                f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("nexoworko", uri)
        context.startActivity(Intent.createChooser(send, title))
    }

    fun draw(context: Context, card: ShareCard): Bitmap {
        val rowHeight = 128f
        val top = 560f
        val height = (top + card.rows.size * rowHeight + (if (card.more > 0) 70 else 0) + 130).toInt().coerceAtLeast(1350)
        val bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        BitmapFactory.decodeResource(context.resources, card.picture)?.let { p ->
            val scale = maxOf(W / p.width.toFloat(), height / p.height.toFloat())
            val w = (W / scale).toInt()
            val h = (height / scale).toInt()
            val x = (p.width - w) / 2
            val y = (p.height - h) / 2
            c.drawBitmap(p, Rect(x, y, x + w, y + h), Rect(0, 0, W, height), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        c.drawColor(Background.copy(alpha = 0.45f).toArgb())

        fun paint(size: Float, color: Int, bold: Boolean = true) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color; typeface = Typeface.create("sans-serif${if (bold) "-black" else ""}", Typeface.NORMAL)
        }
        fun text(t: String, x: Float, y: Float, p: TextPaint, room: Float = W - PAD - x) = c.drawText(TextUtils.ellipsize(t, p, room, TextUtils.TruncateAt.END).toString(), x, y, p)
        val ink = Ink.toArgb()
        val muted = Muted.toArgb()
        val accent = Accent.toArgb()

        text(card.date, PAD, 120f, paint(38f, muted, bold = false))
        text(card.title, PAD, 212f, paint(84f, ink))
        c.drawRoundRect(RectF(PAD - 24, 268f, W - PAD + 24, 468f), 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        val column = (W - 2 * PAD) / card.stats.size
        card.stats.forEachIndexed { i, (value, label) ->
            text(value, PAD + 16 + i * column, 372f, paint(72f, OnAccent.toArgb()), column - 24)
            text(label, PAD + 16 + i * column, 426f, paint(36f, OnAccent.toArgb(), bold = false), column - 24)
        }
        card.rows.forEachIndexed { i, r ->
            val y = top + i * rowHeight
            val best = paint(48f, accent)
            val width = best.measureText(r.best)
            c.drawText(r.best, W - PAD - width, y + 22, best)
            text(r.name, PAD, y + 12, paint(46f, ink), W - 2 * PAD - width - 30)
            val small = paint(34f, muted, bold = false)
            text(r.sets, PAD, y + 60, small)
            r.badge?.let { text("★ $it", PAD + small.measureText(r.sets) + 28, y + 60, paint(34f, Warm.toArgb())) }
        }
        if (card.more > 0) text("+ ${card.more} more", PAD, top + card.rows.size * rowHeight + 20, paint(38f, muted))
        text("nexoworko", PAD, height - 60f, paint(40f, accent))
        return bitmap
    }
}
