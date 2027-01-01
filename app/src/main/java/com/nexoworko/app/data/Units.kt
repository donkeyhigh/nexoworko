package com.nexoworko.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt

enum class WeightUnit(val label: String, val spoken: String, val kg: Double) { KG("kg", "kilos", 1.0), LB("lb", "pounds", 0.45359237) }
enum class DistanceUnit(val label: String, val small: String, val km: Double, val smallKm: Double) {
    METRIC("km", "m", 1.0, 0.001), IMPERIAL("mi", "ft", 1.609344, 0.0003048)
}

/**
 * The log always holds kilos and kilometers. This turns them into what the user reads and back, so switching units
 * never changes a stored workout. The fields are Compose state: every screen follows a change at once.
 */
object Units {
    var weight by mutableStateOf(WeightUnit.KG)
    var distance by mutableStateOf(DistanceUnit.METRIC)

    /** Kilos as a number in the chosen unit. Pounds are rounded, because 80 kg is 176.3698 lb. */
    fun shown(kg: Double): Double = if (weight == WeightUnit.KG) kg else round(kg / weight.kg * 10) / 10
    fun kg(shown: Double): Double = if (weight == WeightUnit.KG) shown else shown * weight.kg

    fun mass(kg: Double): String = "${shown(kg).trim()} ${weight.label}"
    fun massChange(kg: Double): String = "${shown(kg).signed()} ${weight.label}"
    /** Whole units, for sums and estimates. */
    fun roundMass(kg: Double): String = "${shown(kg).roundToInt()} ${weight.label}"

    /** Kilos lifted over many sets, shortened when it gets long. */
    fun total(kg: Double): String {
        val v = shown(kg)
        return when {
            v < 10_000 -> "${v.roundToInt()} ${weight.label}"
            weight == WeightUnit.KG -> "%.1f t".format(java.util.Locale.US, v / 1000)
            else -> "%.1fk lb".format(java.util.Locale.US, v / 1000)
        }
    }

    /** One step up or down. An odd weight in pounds, such as one logged in kilos, first lands on a full step. */
    fun stepMass(kg: Double, up: Boolean, metric: Double, pounds: Double): Double {
        if (weight == WeightUnit.KG) return (kg + if (up) metric else -metric).coerceAtLeast(0.0)
        val steps = shown(kg) / pounds
        val on = abs(steps - round(steps)) < 0.001
        val next = if (on) round(steps) + (if (up) 1 else -1) else if (up) ceil(steps) else floor(steps)
        return kg((next * pounds).coerceAtLeast(0.0))
    }

    fun shownDistance(km: Double): Double = if (distance == DistanceUnit.METRIC) km else round(km / distance.km * 100) / 100

    /** Short distances read better in meters or feet. */
    fun length(km: Double): String {
        val v = km / distance.km
        return if (v < (if (distance == DistanceUnit.METRIC) 0.995 else 0.245)) "${(km / distance.smallKm).roundToInt()} ${distance.small}" else "${shownDistance(km).trim()} ${distance.label}"
    }
    fun lengthChange(km: Double): String = "${shownDistance(km).signed()} ${distance.label}"
    fun stepLength(km: Double, up: Boolean): Double =
        ((round(km / distance.km * 10) + if (up) 1 else -1) / 10).coerceAtLeast(0.0) * distance.km

    /** The written form as the voice should say it. */
    fun aloud(text: String): String = text.replace(" ×", ", times").replace(Regex("\\b(kg|lb|km|mi|ft|m)\\b")) {
        when (it.value) { "kg" -> "kilos"; "lb" -> "pounds"; "km" -> "kilometers"; "mi" -> "miles"; "ft" -> "feet"; else -> "meters" }
    }

    /** What to say, as an example on screen. */
    val example: String get() = if (weight == WeightUnit.KG) "80 kilos 8 reps" else "180 pounds 8 reps"
}

/** Without the unit, for lists of sets. */
fun SetEntry.short(kind: Kind): String = describe(kind).replace(" ${Units.weight.label} × ", "×")

private val SYMBOLS = setOf("kg", "lb", "km", "mi", "m", "ft", "cm", "in", "h", "min", "s", "nexoworko")

/** A small text of its own begins with a capital, unless it begins with a unit or the name of the app. */
fun String.capital(): String = if (substringBefore(' ') in SYMBOLS) this else replaceFirstChar(Char::uppercaseChar)
