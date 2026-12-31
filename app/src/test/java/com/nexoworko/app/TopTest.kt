package com.nexoworko.app

import com.nexoworko.app.data.Fast
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Fasting.HOUR
import com.nexoworko.app.data.Fasting.MINUTE
import com.nexoworko.app.ui.FitCell
import com.nexoworko.app.ui.Fits
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The buttons at the top of the start screen and the list widgets. */
class TopTest {
    private val start = 1_790_000_037_123L
    private val fast = Fast(1, start)

    @Test fun `the clock has hours on the first day and days after that`() {
        assertEquals("00:00", Fasting.short(fast, start))
        assertEquals("05:37", Fasting.short(fast, start + 5 * HOUR + 37 * MINUTE))
        assertEquals("23:59", Fasting.short(fast, start + 24 * HOUR - MINUTE))
        assertEquals("01:00:00", Fasting.short(fast, start + 24 * HOUR))
        assertEquals("01:02:15", Fasting.short(fast, start + 26 * HOUR + 15 * MINUTE))
        assertEquals("02:00:01", Fasting.short(fast, start + 48 * HOUR + MINUTE))
        assertEquals("a clock set back", "00:00", Fasting.short(fast, start - HOUR))
        assertEquals("05:00", Fasting.short(fast.copy(endedAt = start + 5 * HOUR), start + 9 * HOUR))
    }

    @Test fun `in words`() {
        assertEquals("0 minutes", Fasting.words(fast, start))
        assertEquals("1 minute", Fasting.words(fast, start + MINUTE))
        assertEquals("1 day 2 hours 15 minutes", Fasting.words(fast, start + 26 * HOUR + 15 * MINUTE))
        assertEquals("2 days 1 hour", Fasting.words(fast, start + 49 * HOUR))
    }

    /** What a clock on a widget shows: the time of day in the zone, with the days in front. */
    @Test fun `the clock of the widget agrees with the app all the time`() {
        for (shift in 0 until 1440 step 7) {
            val f = Fast(1, start + shift * MINUTE + shift * 41L)
            val zone = TimeZone.getTimeZone(Fasting.zone(f))
            assertEquals("a zone Android knows", Fasting.zone(f), zone.id)
            // Android turns it into this kind of zone, which goes no further than 18 hours.
            val clock = DateTimeFormatter.ofPattern("HH:mm").withZone(zone.toZoneId())
            for (m in listOf(0L, 1, 59, 60, 719, 1439, 1440, 1441, 2879, 2880, 4000)) for (s in listOf(0L, 30_000, 59_000)) {
                val now = f.startedAt + m * MINUTE + s
                assertEquals(Fasting.short(f, now), Fasting.dayPart(f, now) + clock.format(Instant.ofEpochMilli(now)))
            }
        }
    }

    @Test fun `the day changes when the hours start over`() {
        val first = Fasting.nextDay(fast, start)
        assertEquals("23:59", Fasting.short(fast, first - 1))
        assertEquals("01:00:00", Fasting.short(fast, first))
        assertEquals(first + 24 * HOUR, Fasting.nextDay(fast, first))
    }

    // Letters are about this wide.
    private fun width(t: String, size: Float) = t.length * size * 0.62f

    @Test fun `words stay whole and inside, the icon goes first`() {
        val long = listOf("01:02:15 FAST", "SETTINGS", "MAXIMIZE ALL", "MUTED")
        var last = 0f
        for (w in 36..200 step 2) for (scale in listOf(1f, 1.3f, 2f)) {
            val cells = long.map { FitCell(it, w.toFloat()) }
            val (size, fits) = Fits.together(cells, 44f, 14 * scale, 4f, ::width)
            fits.zip(cells).forEach { (f, c) ->
                assertEquals(c.words, f.lines.joinToString(" "))
                assertTrue("$w $scale $f", f.lines.all { width(it, size) + (if (f.icon) Fits.ICON * size else 0f) <= c.width })
                assertTrue(f.lines.size * size * 1.2f <= 44f)
            }
            if (scale == 1f) { assertTrue("wider is never smaller by much", size >= last * 0.77f); last = size }
        }
        assertTrue(Fits.together(long.map { FitCell(it, 160f) }, 44f, 14f, 4f, ::width).second.all { it.icon })
        assertTrue(Fits.together(long.map { FitCell(it, 100f) }, 44f, 14f, 4f, ::width).second.any { !it.icon })
    }

    @Test fun `numbers break only between them`() {
        val text = "142.5\u00A0kg\u00A0· 12\u00A0reps"
        val size = Fits.size(text, 60f, 14f, ::width)
        assertTrue(text.split(' ').all { width(it, size) <= 60.01f })
        assertEquals(14f, Fits.size(text, 300f, 14f, ::width))
    }
}
