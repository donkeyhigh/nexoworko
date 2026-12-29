package com.nexoworko.app

import com.nexoworko.app.notify.Alarms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReminderTest {
    private val tuesday = LocalDate.of(2026, 12, 29)
    private fun title(last: LocalDate?, days: Set<Int>, away: Int = 4) = Alarms.reminderText(tuesday, last, days, away)?.first

    @Test fun `reminds on training days unless already trained`() {
        assertEquals("Training day", title(tuesday.minusDays(2), setOf(2)))
        assertEquals("Training day", title(null, setOf(2)))
        assertNull(title(tuesday, setOf(2)))
        assertNull(title(tuesday.minusDays(2), setOf(1, 3)))
    }

    @Test fun `nudges after a break only when that is on`() {
        assertEquals("The gym misses you", title(tuesday.minusDays(4), setOf(1)))
        assertNull(title(tuesday.minusDays(3), setOf(1)))
        assertNull(title(tuesday.minusDays(30), setOf(1), away = 0))
        assertNull(title(null, setOf(1)))
    }
}
