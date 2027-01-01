package com.nexoworko.app

import com.nexoworko.app.data.Catalog
import com.nexoworko.app.data.DistanceUnit
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WeightUnit
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.short
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.ParseContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitsTest {
    private fun imperial() { Units.weight = WeightUnit.LB; Units.distance = DistanceUnit.IMPERIAL }
    @After fun metric() { Units.weight = WeightUnit.KG; Units.distance = DistanceUnit.METRIC }
    private fun set(kg: Double, km: Double = 0.0) = SetEntry(1, 1, "x", kg, 8, distanceKm = km, createdAt = 1)

    @Test fun `metric is the default and changes nothing`() {
        assertEquals("80 kg × 8", set(80.0).describe(Kind.WEIGHT))
        assertEquals("80×8", set(80.0).short(Kind.WEIGHT))
        assertEquals("5.2 km", Units.length(5.2))
        assertEquals("400 m", Units.length(0.4))
        assertEquals("1 km", Units.length(1.0))
        assertEquals(82.5, Units.stepMass(80.0, true, 2.5, 5.0), 0.0)
        assertEquals("16.3 t", Units.total(16256.0))
    }

    @Test fun `pounds, feet and miles`() {
        imperial()
        assertEquals("225 lb × 8", set(225 * 0.45359237).describe(Kind.WEIGHT))
        assertEquals("176.4 lb", Units.mass(80.0))
        assertEquals("176.4×8", set(80.0).short(Kind.WEIGHT))
        assertEquals("100 ft", Units.length(100 * 0.0003048))
        assertEquals("3 mi", Units.length(3 * 1.609344))
        assertEquals("225 pounds, times 8", Units.aloud("225 lb × 8"))
        assertEquals(listOf(45.0, 45.0) to 0.0, Stats.plates(225.0, 45.0, Stats.POUND_PLATES))
    }

    @Test fun `stepping in pounds gives exactly what the voice gives`() {
        imperial()
        var kg = 80.0
        kg = Units.stepMass(kg, true, 2.5, 5.0)
        assertEquals(180.0, Units.shown(kg), 0.0)
        repeat(9) { kg = Units.stepMass(kg, true, 2.5, 5.0) }
        val said = CommandParser(Catalog.builtIn, pounds = true).parse("bench press 225 for 8") as Command.Log
        assertEquals(said.sets.single().weightKg, kg, 0.0)
        assertEquals(175.0, Units.shown(Units.stepMass(80.0, false, 2.5, 5.0)), 0.0)
        assertEquals(0.0, Units.stepMass(0.0, false, 2.5, 5.0), 0.0)
    }

    @Test fun `a named unit always wins`() {
        val lb = CommandParser(Catalog.builtIn, pounds = true)
        val kg = CommandParser(Catalog.builtIn)
        fun CommandParser.weight(s: String) = (parse(s) as Command.Log).sets.single().weightKg
        assertEquals(80.0, lb.weight("bench press 80 kilos 8 reps"), 0.0)
        assertEquals(180 * 0.45359237, kg.weight("bench press 180 pounds 8 reps"), 0.0)
        assertEquals(180 * 0.45359237, lb.weight("bench press 180 for 8"), 0.0)
        // Only the weight is converted, and a weight kept from before stays what it was.
        val again = lb.parse("9 reps", ParseContext("bench-press", 100.0, 8)) as Command.Log
        assertEquals(100.0 to 9, again.sets.single().let { it.weightKg to it.reps })
        assertEquals(Command.BodyWeight(81.65), lb.parse("I weigh 180"))
        assertEquals(3 * 1.609344, (kg.parse("running 3 miles 30 minutes") as Command.Log).sets.single().distanceKm, 1e-9)
        assertEquals(0.3048, (kg.parse("rowing machine 1000 feet 5 minutes") as Command.Log).sets.single().distanceKm, 1e-9)
    }
}
