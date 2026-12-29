package com.nexoworko.app

import com.nexoworko.app.ai.Coach
import com.nexoworko.app.ai.CoachFacts
import com.nexoworko.app.data.Backup
import com.nexoworko.app.data.BodyGoal
import com.nexoworko.app.data.BodyPlan
import com.nexoworko.app.data.BuiltInPlans
import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.Change
import com.nexoworko.app.data.Effort
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Kit
import com.nexoworko.app.data.Kits
import com.nexoworko.app.data.Load
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.Moves
import com.nexoworko.app.data.MyKit
import com.nexoworko.app.data.OwnedKit
import com.nexoworko.app.data.Target
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import java.time.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KitTest {
    private fun exercise(name: String) = Catalog.builtIn.first { it.name == name }
    private fun own(vararg kit: Pair<Kit, List<Load>>) = MyKit(true, kit.map { (k, l) -> OwnedKit(k.name).with(l) })
    private val nothing = own()
    private val dumbbells = own(Kit.DUMBBELLS to listOf(Load(10.0, 2), Load(5.0, 2), Load(16.0, 1)))

    @Test fun `suggested weights start with the usual ones and include all that is owned`() {
        fun usual(q: Equipment, vararg kg: Double) = OwnedKit(MyKit.usualKey(q)).with(kg.map { Load(it, 1) })
        val curl = exercise("Dumbbell Curl")
        val many = (1..12).map { Load(it * 2.0, 2) }
        for (on in listOf(true, false)) {
            val kit = MyKit(on, listOf(OwnedKit(Kit.DUMBBELLS.name).with(many), usual(Equipment.DUMBBELL, 12.0, 9.0)))
            val data = GymData(kit = kit)
            val hints = data.weightHints(curl)
            assertEquals(listOf(9.0, 12.0), hints.take(2))
            assertTrue(many.all { it.kg in hints } && hints.size == 13)
            assertTrue("usual weights are no equipment", kit.owned.keys == setOf(Kit.DUMBBELLS))
        }
        assertEquals(12.0, GymData(kit = MyKit(rows = listOf(usual(Equipment.BARBELL, 40.0, 12.0)))).firstWeight(exercise("Squat")), 0.0)
        // Few or none of one's own still gives a real choice.
        for (kit in listOf(MyKit(), dumbbells, nothing)) Catalog.builtIn.filter { it.equipment != Equipment.CARDIO }.forEach { e ->
            val hints = GymData(kit = kit).weightHints(e)
            assertTrue(e.name, hints.size >= 8 && hints.distinct().size == hints.size && hints.all { it > 0 })
        }
        assertTrue(GymData(kit = dumbbells).weightHints(curl).containsAll(listOf(5.0, 10.0, 16.0)))
    }

    @Test fun `every exercise with equipment knows what it needs`() {
        val ids = Catalog.builtIn.map { it.id }.toSet()
        assertEquals(emptySet<String>(), Kits.named - ids)
        val free = Catalog.builtIn.filter { Kits.needs(it).isEmpty() }
        assertEquals("only bodyweight exercises need nothing", emptyList<String>(), free.filter { it.equipment != Equipment.BODYWEIGHT && it.equipment != Equipment.CARDIO }.map { it.name })
        assertEquals("home exercises need nothing", emptyList<String>(), Moves.home.filter { id -> free.none { it.id == id } })
        val used = Catalog.builtIn.flatMap { Kits.needs(it).flatten() }.toSet()
        assertEquals("nothing to tick in vain", emptyList<Kit>(), Kit.entries - used)
    }

    @Test fun `turned off everything is there, turned on only what fits`() {
        assertTrue(Catalog.builtIn.all(MyKit()::has))
        assertTrue(nothing.has(exercise("Push-Up")))
        assertFalse(nothing.has(exercise("Lat Pulldown")))
        assertTrue(dumbbells.has(exercise("Dumbbell Curl")))
        assertEquals(listOf(Kit.BENCH), dumbbells.missing(exercise("Dumbbell Bench Press")))
        assertTrue("an adjustable bench can lie flat", own(Kit.DUMBBELLS to emptyList(), Kit.INCLINE to emptyList()).has(exercise("Dumbbell Bench Press")))
        val off = MyKit(true, listOf(OwnedKit(Kit.DUMBBELLS.name, owned = false)))
        assertFalse(off.has(exercise("Dumbbell Curl")))
    }

    @Test fun `weights follow what there is and how many`() {
        val curl = exercise("Dumbbell Curl")
        val pairs = dumbbells.weights(curl)!!
        if (curl.loadFactor == 2) assertEquals("a single one is no pair", listOf(5.0, 10.0), pairs)
        assertEquals(10.0, dumbbells.next(curl, 5.0, true)!!, 0.001)
        assertNull(dumbbells.next(curl, pairs.last(), true))
        assertEquals(5.0, dumbbells.fit(curl, 9.0), 0.001)
        assertEquals("lighter than the lightest", 5.0, dumbbells.fit(curl, 2.0), 0.001)
        assertNull("weights not entered", own(Kit.DUMBBELLS to emptyList()).weights(curl))
    }

    @Test fun `a bar takes plates in pairs`() {
        val kit = own(Kit.BARBELL to emptyList(), Kit.PLATES to listOf(Load(10.0, 4), Load(2.5, 2), Load(20.0, 1)))
        val row = exercise("Barbell Row")
        assertEquals(listOf(20.0, 25.0, 40.0, 45.0, 60.0, 65.0), kit.weights(row))
        assertEquals(listOf(10.0, 10.0, 2.5), kit.plates(65.0))
        assertNull(kit.plates(50.0))
        assertEquals(45.0, kit.next(row, 40.0, true)!!, 0.001)
        val many = own(Kit.BARBELL to emptyList(), Kit.PLATES to listOf(0.5, 1.25, 2.5, 5.0, 10.0, 15.0, 20.0, 25.0).map { Load(it, 40) })
        val start = System.nanoTime()
        assertTrue(many.weights(row)!!.size > 100)
        assertTrue("quick enough for the screen", System.nanoTime() - start < 1_500_000_000)
    }

    @Test fun `plans are made of what there is`() {
        val today = LocalDate.of(2026, 12, 29)
        for (kit in listOf(nothing, dumbbells)) for (effort in Effort.entries) {
            val d = GymData(loaded = true, kit = kit)
            val changes = listOf(Change(Measure.WEIGHT, 70.0, 75.0))
            val goal = BodyGoal(changes = Json.encodeToString(changes), effort = effort.name, startDay = today.toEpochDay(), endDay = today.plusWeeks(20).toEpochDay())
            val week = d.planWeek(goal)
            assertEquals(7, week.size)
            week.forEach { day ->
                assertTrue("${day.title}: ${day.list}", day.list.all { kit.has(d.exerciseById.getValue(it.id)) })
                assertEquals("no doubles", day.list.size, day.list.map { it.id }.distinct().size)
            }
            assertEquals(effort.workouts, week.count { it.list.isNotEmpty() })
            BuiltInPlans.all.forEach { p ->
                val ids = d.fitted(p).exerciseIds
                assertTrue(p.name, ids.isNotEmpty() && ids.all { kit.has(d.exerciseById.getValue(it)) })
            }
        }
        assertEquals(BuiltInPlans.all, BuiltInPlans.all.map(GymData()::fitted))
    }

    @Test fun `growing takes longer with little equipment, losing weight does not`() {
        val all = Catalog.builtIn
        val arm = Change(Measure.ARM, 35.0, 37.0)
        val lose = Change(Measure.WEIGHT, 90.0, 84.0)
        val heavy = own(Kit.DUMBBELLS to listOf(Load(30.0, 2)))
        val light = own(Kit.DUMBBELLS to listOf(Load(3.0, 2)))
        assertEquals(1.0, nothing.speed(lose, 80.0, all), 0.0)
        assertEquals(1.0, MyKit().speed(arm, 80.0, all), 0.0)
        assertTrue(nothing.speed(arm, 80.0, all) in 0.6..0.95)
        assertTrue(heavy.speed(arm, 80.0, all) > light.speed(arm, 80.0, all))
        assertTrue(BodyPlan.weeks(listOf(arm), 1.0) { light.speed(it, 80.0, all) } > BodyPlan.weeks(listOf(arm), 1.0))
    }

    @Test fun `the coach hears about it`() {
        val lacking = Catalog.builtIn.filterNot(dumbbells::has).map { it.id }.toSet()
        val facts = CoachFacts(injuries = "", avoid = emptyList(), week = "", talk = "", recent = "", kit = dumbbells.describe(), lacking = lacking)
        val text = Coach.prompt(Catalog.builtIn, facts)
        assertTrue(text.contains("Dumbbells: 2 × 5 kg, 2 × 10 kg, 1 × 16 kg"))
        assertFalse(text.contains("lat-pulldown"))
        assertNotEquals("nothing", dumbbells.describe())
    }

    @Test fun `it opens by voice and survives a backup`() {
        val parser = CommandParser(Catalog.builtIn)
        assertEquals(Command.Open(Target.KIT), parser.parse("my equipment"))
        assertEquals(Command.Open(Target.KIT), CommandParser(Catalog.builtIn, true).parse("utstyret mitt"))
        val b = Backup(createdAt = 1, sessions = emptyList(), sets = emptyList(), kit = dumbbells.rows)
        assertEquals(b, Json.decodeFromString<Backup>(Json.encodeToString(b)))
    }
}
