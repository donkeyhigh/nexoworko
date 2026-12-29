package com.nexoworko.app

import com.nexoworko.app.data.Quotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuotesTest {
    private val day = LocalDate.of(2026, 12, 29)

    @Test fun `all quotes are complete and different`() {
        assertEquals(44, Quotes.all.size)
        assertEquals(44, Quotes.all.map { it.text }.toSet().size)
        assertTrue(Quotes.all.all { it.text.isNotBlank() && it.who.isNotBlank() && it.show.isNotBlank() })
    }

    @Test fun `credits the character and the show`() {
        assertEquals("Shoresy · Shoresy", Quotes.all.first().credit)
        assertTrue(Quotes.all.all { it.credit == "${it.who} · ${it.show}" })
    }

    @Test fun `stays the same all day and changes when asked`() {
        assertEquals(Quotes.forDay(day), Quotes.forDay(day))
        assertNotEquals(Quotes.forDay(day), Quotes.forDay(day, skip = 1))
        assertEquals(44, (0 until 44).map { Quotes.forDay(day, it) }.toSet().size)
    }

    @Test fun `every quote is shown once per round`() {
        val start = LocalDate.ofEpochDay(44L * 470)
        assertEquals(44, (0L until 44).map { Quotes.forDay(start.plusDays(it)) }.toSet().size)
    }
}
