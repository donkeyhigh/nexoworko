package com.nexoworko.app

import com.nexoworko.app.data.Quotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuotesTest {
    private val day = LocalDate.of(2026, 12, 29)

    @Test fun `all forty quotes are complete and different`() {
        assertEquals(40, Quotes.all.map { it.text }.toSet().size)
        assertTrue(Quotes.all.all { it.text.isNotBlank() && it.who.isNotBlank() && it.show.isNotBlank() })
    }

    @Test fun `stays the same all day and changes when asked`() {
        assertEquals(Quotes.forDay(day), Quotes.forDay(day))
        assertNotEquals(Quotes.forDay(day), Quotes.forDay(day, skip = 1))
        assertEquals(40, (0 until 40).map { Quotes.forDay(day, it) }.toSet().size)
    }

    @Test fun `every quote is shown once per forty days`() {
        val start = LocalDate.ofEpochDay(40L * 520)
        assertEquals(40, (0L until 40).map { Quotes.forDay(start.plusDays(it)) }.toSet().size)
    }
}
