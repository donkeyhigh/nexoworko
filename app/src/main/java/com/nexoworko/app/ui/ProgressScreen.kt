package com.nexoworko.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.signed
import com.nexoworko.app.data.toDate
import com.nexoworko.app.data.weekStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** How far back to look. [bars] is the number of weeks or months shown. */
internal enum class Reach(val label: String, val months: Boolean, val bars: Int) { WEEKS("8 weeks", false, 8), HALF("6 months", true, 6), YEAR("Year", true, 12), ALL("All", true, 0) }
private enum class What(val label: String) { WEIGHT("Weight"), SETS("Sets"), WORKOUTS("Workouts") }

private val short = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val shortMonth = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

@Composable
internal fun Reaches(now: Reach, onPick: (Reach) -> Unit) = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Reach.entries.forEach { r -> Choice(r.label, r == now) { onPick(r) } }
}

/** Training over a time the user picks: bars to tap, and sets per muscle for the same time. */
@Composable
internal fun ReachPanels(data: GymData) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val today = LocalDate.now()
    var reach by rememberSaveable { mutableStateOf(Reach.WEEKS) }
    var what by rememberSaveable { mutableStateOf(What.WEIGHT) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val bars = remember(data, today, reach) {
        if (!reach.months) Stats.weekly(data.sets, data::factor, today, reach.bars)
        // At most two years of bars fit, and all of them are still counted below.
        else Stats.monthly(data.sets, data::factor, today, if (reach == Reach.ALL) Stats.months(data.sets, today).coerceIn(2, 24) else reach.bars)
    }
    fun value(w: com.nexoworko.app.data.WeekStat): Double = when (what) { What.WEIGHT -> w.volume; What.SETS -> w.sets.toDouble(); What.WORKOUTS -> w.sessions.toDouble() }
    fun told(v: Double) = if (what == What.WEIGHT) Units.total(v) else "${Math.round(v)} ${what.label.lowercase()}"
    Heading("Over time")
    Reaches(reach) { reach = it; picked = null }
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { What.entries.forEach { w -> Choice(w.label, w == what, Modifier.weight(if (w == What.SETS) 0.8f else 1.1f)) { what = w } } }
        val bar = bars.firstOrNull { it.week.toString() == picked } ?: bars.last()
        val title = if (reach.months) bar.week.format(monthName) else if (bar.week == today.weekStart()) "This week" else "Week of ${bar.week.format(short)}"
        Text(title, Modifier.padding(top = 8.dp), fontSize = 16.sp, color = Muted)
        Text("${Units.total(bar.volume)} · ${bar.sets} sets · ${bar.sessions} workouts", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        val max = bars.maxOf(::value).coerceAtLeast(1.0)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(if (bars.size > 12) 2.dp else 5.dp)) {
            bars.forEachIndexed { i, w ->
                Column(Modifier.weight(1f).clickable(onClickLabel = "Show the numbers") { picked = w.week.toString() }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "${w.week.format(if (reach.months) monthName else short)}: ${told(value(w))}" }) {
                        val h = (size.height * (value(w) / max)).toFloat().coerceAtLeast(5f)
                        drawRoundRect(if (w === bar) Accent else Accent.copy(alpha = 0.4f), Offset(0f, size.height - h), Size(size.width, h), CornerRadius(minOf(12f, size.width / 3)))
                    }
                    // With many bars only every third has room for its name.
                    if (bars.size <= 12 || i % 3 == (bars.size - 1) % 3) Text(
                        if (!reach.months) w.week.format(short).replace(" ", "\n") else w.week.format(shortMonth).let { if (bars.size > 6) it.take(1) else it },
                        fontSize = 13.sp, lineHeight = 15.sp, color = Muted, textAlign = TextAlign.Center,
                    )
                }
            }
        }
        val trained = bars.filter { it.sessions > 0 }
        if (trained.isNotEmpty()) Text("Average ${told(trained.sumOf(::value) / trained.size)} in the ${if (reach.months) "months" else "weeks"} you trained", Modifier.padding(top = 4.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
    val from = if (reach == Reach.ALL) LocalDate.of(1970, 1, 1) else bars.first().week
    val counts = remember(data, from) {
        data.sets.filter { !it.warmup && it.createdAt.toDate() >= from }.groupingBy { data.exerciseById[it.exerciseId]?.muscle }.eachCount().filterKeys { it != null }.toList().sortedByDescending { it.second }
    }
    if (counts.isNotEmpty()) Panel {
        Text("Sets per muscle, ${if (reach == Reach.ALL) "all time" else "since ${from.format(short)}"}", fontSize = 17.sp, color = Muted)
        counts.forEach { (m, n) ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m!!.label, Modifier.weight(0.9f), fontSize = 17.sp)
                Box(Modifier.weight(1f).height(18.dp)) { Box(Modifier.fillMaxWidth(n.toFloat() / counts.first().second).height(18.dp).clip(RoundedCornerShape(6.dp)).background(Accent)) }
                Text("$n", Modifier.width(52.dp), fontSize = 18.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.End)
            }
        }
    }
}

/** One month next to the one before, or the same month last year. */
@Composable
internal fun MonthPanel(data: GymData) {
    val today = LocalDate.now()
    var back by rememberSaveable { mutableIntStateOf(0) }
    var year by rememberSaveable { mutableStateOf(false) }
    val month = today.withDayOfMonth(1).minusMonths(back.toLong())
    val other = if (year) month.minusYears(1) else month.minusMonths(1)
    val (a, b) = remember(data, month, other) { listOf(month, other).map { m -> WorkoutLog.totals(m, m.plusMonths(1), data.sessions, { data.setsBySession[it].orEmpty() }, data::factor) } }
    val records = remember(data) { Stats.allRecords(data.sets) { data.exerciseById[it]?.kind } }
    fun records(m: LocalDate) = records.count { it.set.createdAt.toDate().withDayOfMonth(1) == m }
    Heading("Compare months")
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Month before", { back++ })
            Text(month.format(monthName), Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            IconTile(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Month after", { if (back > 0) back-- }, tint = if (back > 0) Ink else Muted)
        }
        Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Last month", !year, Modifier.weight(1f)) { year = false }
            Choice("Last year", year, Modifier.weight(1f)) { year = true }
        }
        Row {
            Text("", Modifier.weight(1.1f))
            Text(month.format(shortMonth), Modifier.weight(1f), fontSize = 15.sp, color = Muted, textAlign = TextAlign.End)
            Text(other.format(shortMonth) + if (year) " ${other.year}" else "", Modifier.weight(1f), fontSize = 15.sp, color = Muted, textAlign = TextAlign.End)
            Text("change", Modifier.weight(1f), fontSize = 15.sp, color = Muted, textAlign = TextAlign.End)
        }
        MonthRow("Workouts", "${a.workouts}", "${b.workouts}", (a.workouts - b.workouts).toDouble())
        MonthRow("Sets", "${a.sets}", "${b.sets}", (a.sets - b.sets).toDouble())
        (a.volume - b.volume).let { d -> MonthRow("Lifted", Units.total(a.volume), Units.total(b.volume), d, (if (d < 0) "−" else "+") + Units.total(abs(d))) }
        (a.time - b.time).let { d -> MonthRow("Time", Fasting.hoursText(a.time), Fasting.hoursText(b.time), d.toDouble(), (if (d < 0) "−" else "+") + Fasting.hoursText(abs(d))) }
        MonthRow("Records", "${records(month)}", "${records(other)}", (records(month) - records(other)).toDouble())
        if (back == 0) Text("This month is not over yet.", Modifier.padding(top = 4.dp), fontSize = 15.sp, color = Muted)
    }
}

@Composable
private fun MonthRow(label: String, now: String, before: String, delta: Double, change: String = delta.signed()) = Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1.1f), fontSize = 16.sp)
    Text(now, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.End, maxLines = 1)
    Text(before, Modifier.weight(1f), fontSize = 16.sp, color = Muted, textAlign = TextAlign.End, maxLines = 1)
    Text(change, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = deltaColor(delta), maxLines = 1)
}

/** Every record since the start, or the best there is in each exercise. */
@Composable
fun RecordsScreen(data: GymData, onBack: () -> Unit, onExercise: (String) -> Unit) {
    var best by rememberSaveable { mutableStateOf(false) }
    val all = remember(data) { Stats.allRecords(data.sets) { data.exerciseById[it]?.kind }.asReversed() }
    val tops = remember(data) { data.setsByExercise.mapNotNull { (id, l) -> data.exerciseById[id]?.let { e -> Stats.best(l)?.let { e to it } } }.sortedBy { it.first.name } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Title("Records", onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Newest first", !best, Modifier.weight(1f)) { best = false }
                Choice("Best of each", best, Modifier.weight(1f)) { best = true }
            }
        }
        if (best) items(tops, key = { it.first.id }) { (e, s) ->
            RowCard({ onExercise(e.id) }) {
                Column(Modifier.weight(1f)) { Text(e.name, fontSize = 19.sp, fontWeight = FontWeight.Bold); Text(dated(s.createdAt.toDate()), fontSize = 16.sp, color = Muted) }
                Text(s.describe(e.kind), fontSize = 18.sp, fontWeight = FontWeight.Black, color = Accent)
            }
        } else {
            if (all.isEmpty()) item { Text("No records yet. The first time you do an exercise sets the mark, and beating it gives a record.", fontSize = 18.sp, color = Muted) }
            all.groupBy { it.set.createdAt.toDate().withDayOfMonth(1) }.forEach { (m, list) ->
                item(key = m.toString()) { Heading("${m.format(monthName)} · ${list.size}") }
                items(list, key = { it.set.id }) { r ->
                    val e = data.exerciseById.getValue(r.set.exerciseId)
                    RowCard({ onExercise(e.id) }) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name, fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                            Text("${dated(r.set.createdAt.toDate())} · was ${r.before.describe(e.kind)}", fontSize = 16.sp, color = Muted)
                        }
                        Text(r.set.describe(e.kind), Modifier.padding(start = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Black, color = Accent)
                    }
                }
            }
        }
    }
}

private fun dated(d: LocalDate) = if (d.year == LocalDate.now().year) d.pretty() else "${d.pretty()} ${d.year}"
