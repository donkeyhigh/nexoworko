package com.nexoworko.app

import com.nexoworko.app.ui.Backdrops
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BackdropTest {
    private val oslo = TimeZone.getTimeZone("Europe/Oslo")
    private val start = 1_798_542_000_000L // a full hour

    @Test fun `every picture gets its hour before one comes back`() {
        val seen = (0 until Backdrops.pictures.size).map { Backdrops.index(start + it * Backdrops.HOUR, oslo) }
        assertEquals(12, seen.toSet().size)
        assertEquals(seen.first(), Backdrops.index(start + 12 * Backdrops.HOUR, oslo))
    }

    @Test fun `changes exactly on the hour`() {
        val now = start + 17 * 60_000L
        val next = now + Backdrops.untilNext(now, oslo)
        assertEquals(43 * 60_000L, next - now)
        assertEquals(Backdrops.index(now, oslo), Backdrops.index(next - 1, oslo))
        assertNotEquals(Backdrops.index(now, oslo), Backdrops.index(next, oslo))
    }

    @Test fun `follows the clock on the wall in half hour time zones`() {
        val india = TimeZone.getTimeZone("Asia/Kolkata")
        assertEquals(30 * 60_000L, Backdrops.untilNext(start, india))
    }
}
