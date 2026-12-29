package com.nexoworko.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.Reading
import com.nexoworko.app.data.Readings
import com.nexoworko.app.data.toDate
import com.nexoworko.app.data.trim
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.round

private enum class Back(val label: String, val days: Long) { MONTH("Month", 31), QUARTER("3 months", 92), YEAR("Year", 366), ALL("All", 100_000) }

/** The number alone, where three stand next to each other. */
private fun Measure.plain(v: Double) = (round(shown(v) * 10) / 10).trim()
private fun Measure.change(v: Double) = plain(abs(v)).let { if (it == "0") it else (if (v < 0) "−" else "+") + it }

/** Every reading of the scale and the tape, with a graph. Tap one to correct it. */
@Composable
fun BodyLogScreen(vm: GymViewModel, data: GymData, first: Measure, onBack: () -> Unit) {
    var measure by rememberSaveable { mutableStateOf(first) }
    var back by rememberSaveable { mutableStateOf(Back.QUARTER) }
    var editing by remember { mutableStateOf<Reading?>(null) }
    val now = System.currentTimeMillis()
    val all = data.readings(measure)
    val list = all.filter { it.at >= now - back.days * 24 * Fasting.HOUR }
    val wanted = data.bodyGoal?.list?.firstOrNull { it.measure == measure }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Measurements", onBack)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The ones in use come first.
            Measure.entries.sortedBy { if (data.readings(it).isEmpty()) 1 else 0 }.forEach { m -> Choice(m.label, m == measure) { measure = m } }
        }
        BigButton("ADD ${measure.label.uppercase()}", { editing = Reading(0, all.lastOrNull()?.value ?: 0.0, now) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent, sub = "today or an earlier day")
        if (all.isEmpty()) Panel {
            Text("Nothing written down yet", fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text("Add a number once a week, and the graph shows where it is going.", fontSize = 17.sp, color = Muted)
        } else {
            Panel {
                Row {
                    Stat(measure.describe(all.last().value), all.last().at.toDate().pretty(), Modifier.weight(1f), Accent)
                    if (wanted != null) Stat(measure.describe(wanted.to), "your goal", Modifier.weight(1f), Cool)
                }
                listOf(7L to "week", 30L to "month", 365L to "year").mapNotNull { (d, n) -> Readings.change(all, d, now)?.let { n to it } }.takeIf { it.isNotEmpty() }?.let { changes ->
                    Row(Modifier.padding(top = 6.dp)) { changes.forEach { (n, v) -> Stat(measure.change(v), "${measure.unit}, last $n", Modifier.weight(1f)) } }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Back.entries.forEach { b -> Choice(b.label, b == back) { back = b } } }
            Panel {
                if (list.size > 1) LineChart(list.map { it.at.toDate() to round(measure.shown(it.value) * 10) / 10 }, wanted?.let { round(measure.shown(it.to) * 10) / 10 })
                else Text("The graph needs two readings in this time.", fontSize = 17.sp, color = Muted)
                if (list.isNotEmpty()) Row(Modifier.padding(top = 8.dp)) {
                    Stat(measure.plain(list.minOf { it.value }), "lowest", Modifier.weight(1f))
                    Stat(measure.plain(list.map { it.value }.average()), "average", Modifier.weight(1f))
                    Stat(measure.plain(list.maxOf { it.value }), "highest", Modifier.weight(1f))
                }
            }
            if (list.isNotEmpty()) Heading("History")
            list.asReversed().forEach { r ->
                RowCard({ editing = r }) {
                    Column(Modifier.weight(1f)) {
                        Text(measure.describe(r.value), fontSize = 21.sp, fontWeight = FontWeight.Black)
                        Text(r.at.toDate().let { d -> if (d.year == LocalDate.now().year) d.pretty() else "${d.pretty()} ${d.year}" }, fontSize = 16.sp, color = Muted)
                    }
                    all.getOrNull(all.indexOf(r) - 1)?.let { Text(measure.change(r.value - it.value), Modifier.padding(end = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Muted) }
                    Icon(Icons.Filled.Edit, "Edit", tint = Muted)
                }
            }
        }
    }
    editing?.let { r -> ReadingDialog(vm, data, measure, r) { editing = null } }
}

/** One number and the day it belongs to. A reading without an id is new. */
@Composable
fun ReadingDialog(vm: GymViewModel, data: GymData, m: Measure, r: Reading, onClose: () -> Unit) {
    val shown = if (r.value > 0) (round(m.shown(r.value) * 10) / 10).trim() else ""
    var text by remember { mutableStateOf(if (r.id == 0L) "" else shown) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (r.id == 0L) runCatching { focus.requestFocus() } }
    var day by remember { mutableStateOf(r.at.toDate()) }
    var picking by remember { mutableStateOf(false) }
    // An untouched number keeps its exact value.
    val value = (if (text == shown && r.value > 0) r.value else text.replace(',', '.').toDoubleOrNull()?.let(m::stored))?.takeIf { it in m.range }
    val at = if (day == r.at.toDate()) r.at else Readings.time(day, System.currentTimeMillis())
    val other = Readings.sameDay(data.readings(m), at, r.id)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (r.id == 0L) "Add ${m.label.lowercase()}" else "Change ${m.label.lowercase()}", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        text, { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(6) }, Modifier.weight(1f).focusRequester(focus), singleLine = true, label = { Text(if (r.id == 0L && shown.isNotEmpty()) "Last was $shown" else m.label) },
                        textStyle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black, color = Ink, textAlign = TextAlign.Center), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Text(m.unit, Modifier.padding(start = 12.dp), fontSize = 22.sp)
                }
                BigButton(day.pretty(), { picking = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.CalendarMonth, sub = "tap to change the day")
                if (text.isNotEmpty() && value == null) Text("Between ${m.describe(m.range.start)} and ${m.describe(m.range.endInclusive)}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Warm)
                else if (other != null) Text("Replaces ${m.describe(other.value)} from the same day", fontSize = 17.sp, color = Warm)
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("SAVE", { value?.let { vm.saveReading(m, Reading(r.id, it, at)) }; onClose() }, Modifier.fillMaxWidth(), color = Accent, enabled = value != null)
                if (r.id != 0L) BigButton("DELETE", { vm.deleteReading(m, r.id); onClose() }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, icon = Icons.Filled.Delete, color = Card, contentColor = Danger)
                else BigButton("CANCEL", onClose, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
            }
        },
    )
    if (picking) PickDay(day, { picking = false }) { day = it; picking = false }
}
