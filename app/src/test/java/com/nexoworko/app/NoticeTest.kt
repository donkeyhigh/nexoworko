package com.nexoworko.app

import com.nexoworko.app.data.Session
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.notify.Notice
import com.nexoworko.app.ui.GymData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeTest {
    private val before = Session(1, startedAt = 1, endedAt = 2)
    private val now = Session(2, startedAt = 100)
    private fun set(id: Long, session: Long, kg: Double, reps: Int) = SetEntry(id, session, "bench-press", kg, reps, createdAt = id)

    @Test fun `nothing is shown without a running workout`() = assertNull(Notice.of(GymData(true, sessions = listOf(before)), "bench-press", null))

    @Test fun `a new workout has nothing to undo or repeat`() {
        val n = Notice.of(GymData(true, sessions = listOf(now)), null, null)!!
        assertEquals("Workout running" to "0 sets", n.title to n.text)
        assertFalse(n.canRepeat || n.canUndo)
    }

    @Test fun `the rest shows what comes next`() {
        val d = GymData(true, sessions = listOf(now, before), sets = listOf(set(1, 1, 80.0, 8), set(2, 1, 85.0, 6), set(3, 2, 80.0, 8)))
        val n = Notice.of(d, "bench-press", 5000)!!
        assertEquals("Bench Press" to "Rest · last 80 kg × 8 · next 85 kg × 6", n.title to n.text)
        assertTrue(n.canRepeat && n.canUndo)
        assertEquals("1 set · last 80 kg × 8 · next 85 kg × 6", Notice.of(d, "bench-press", null)!!.text)
    }
}
