package com.nexoworko.app

import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Kit
import com.nexoworko.app.data.Load
import com.nexoworko.app.data.MyKit
import com.nexoworko.app.data.OwnedKit
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.Todo
import com.nexoworko.app.ui.GymData
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoTest {
    private val bench = Catalog.builtIn.first { it.name == "Bench Press" }
    private fun set(at: Long, warmup: Boolean = false, id: String = bench.id) = SetEntry(at, 1, id, 80.0, 8, warmup = warmup, createdAt = at)
    private val todo = Todo(bench.id, sets = 3, weightKg = 80.0, reps = 8, since = 100)

    @Test fun `only work sets from after it was added count`() {
        assertEquals(1, todo.count(listOf(set(99), set(100), set(101, warmup = true), set(102, id = "squat"))))
        assertFalse(todo.done(listOf(set(100), set(101))))
        assertTrue(todo.done(listOf(set(100), set(101), set(102), set(103))))
        assertEquals(3, todo.count(listOf(set(100), set(101), set(102), set(103))))
    }

    @Test fun `what is not done waits for the next workout and starts afresh`() {
        val squat = Todo("squat", sets = 1, reps = 5, since = 100)
        val left = Todo.afterWorkout(listOf(todo, squat), listOf(set(100), set(101), set(102, id = "squat")), 500)
        assertEquals(listOf(todo.copy(since = 500)), left)
        assertEquals("keeps its place", 100, left.single().place)
        assertEquals(0, left.single().count(listOf(set(100), set(101))))
    }

    @Test fun `it reads well for every kind`() {
        assertEquals("3 × 8 · 80 kg", todo.describe(Kind.WEIGHT))
        assertEquals("3 × 8", todo.copy(weightKg = 0.0).describe(Kind.BODYWEIGHT))
        assertEquals("3 × 8 · +80 kg", todo.describe(Kind.BODYWEIGHT))
        assertEquals("3 × 0:45", Todo("plank", 3, seconds = 45, since = 0).describe(Kind.TIMED))
        assertEquals("20:00 · 4 km", Todo("walk", seconds = 1200, distanceKm = 4.0, since = 0).describe(Kind.CARDIO))
    }

    @Test fun `it starts from last time, or from the weights there are`() {
        val sets = listOf(set(10, warmup = true).copy(weightKg = 40.0), set(11), set(12))
        val d = GymData(loaded = true, sessions = listOf(Session(1, startedAt = 1, endedAt = 20)), sets = sets)
        val t = d.newTodo(bench)
        assertEquals(listOf(2, 8), listOf(t.sets, t.reps))
        assertEquals(80.0, t.weightKg, 0.0)
        val kit = MyKit(true, listOf(OwnedKit(Kit.DUMBBELLS.name).with(listOf(Load(6.0, 2)))))
        assertEquals(6.0, GymData(kit = kit).newTodo(Catalog.builtIn.first { it.name == "Dumbbell Curl" }).weightKg, 0.0)
        Catalog.builtIn.forEach { e -> GymData().newTodo(e).let { assertTrue(e.name, it.sets > 0 && (it.reps > 0) != (it.seconds > 0)) } }
    }

    @Test fun `it survives a backup`() {
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), todos = listOf(todo))
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
    }
}
