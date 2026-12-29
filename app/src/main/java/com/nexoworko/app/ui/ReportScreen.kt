package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.signed
import com.nexoworko.app.data.toDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val shortMonth = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

/** Training, fasting and weight in one month. [first] is how many months back it opens. */
@Composable
fun ReportScreen(vm: GymViewModel, data: GymData, first: Int, onBack: () -> Unit, onLog: () -> Unit, onFasting: () -> Unit, onMeasure: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsState()
    var back by rememberSaveable { mutableIntStateOf(first) }
    var year by rememberSaveable { mutableStateOf(false) }
    var withWeight by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val month = LocalDate.now().withDayOfMonth(1).minusMonths(back.toLong())
    val r = remember(data, month, year, s.fastGoal, s.weightUnit) { MonthReport.of(data, month, s.fastGoal, System.currentTimeMillis(), year) }
    val (a, b) = r.now to r.before
    val other = b.from.format(shortMonth) + if (year) " ${b.from.year}" else ""

    @Composable
    fun Heads() = Row {
        Text("", Modifier.weight(1.1f))
        listOf(month.format(shortMonth), other, "change").forEach { Text(it, Modifier.weight(1f), fontSize = 15.sp, color = Muted, textAlign = TextAlign.End, maxLines = 1) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Monthly report", onBack)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Month before", { back++ })
            Text(month.format(monthName), Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            IconTile(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Month after", { if (back > 0) back-- }, tint = if (back > 0) Ink else Muted)
        }
        Panel { MarkedMonth(data, month, s.fastGoal) }
        Text("Compare with", fontSize = 16.sp, color = Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Last month", !year, Modifier.weight(1f)) { year = false }
            Choice("Last year", year, Modifier.weight(1f)) { year = true }
        }
        if (r.running) Text("The month is not over, so it is compared with 1–${b.until.minusDays(1).dayOfMonth} $other.", fontSize = 16.sp, color = Muted)

        Heading("Training")
        Panel {
            val (t, o) = a.training to b.training
            Heads()
            MonthRow("Workouts", "${t.workouts}", "${o.workouts}", (t.workouts - o.workouts).toDouble())
            MonthRow("Sets", "${t.sets}", "${o.sets}", (t.sets - o.sets).toDouble())
            (t.volume - o.volume).let { MonthRow("Lifted", Units.total(t.volume), Units.total(o.volume), it, MonthReport.change(it, Units::total).substringBefore(' ')) }
            (t.time - o.time).toDouble().let { MonthRow("Time", Fasting.hoursText(t.time), Fasting.hoursText(o.time), it, MonthReport.change(it) { v -> Fasting.hoursText(v.toLong()) }) }
            MonthRow("Records", "${a.records.size}", "${b.records.size}", (a.records.size - b.records.size).toDouble())
            if (a.muscles.isNotEmpty()) Note("Most sets: ${a.muscles.take(3).joinToString(", ") { (m, n) -> "${m.label.lowercase()} $n" }}")
            if (a.fastedWorkouts > 0) Note("${a.fastedWorkouts} of ${t.workouts} fasted", Cool)
            a.records.asReversed().distinctBy { it.set.exerciseId }.take(3).forEach { rec -> data.exerciseById[rec.set.exerciseId]?.let { Note("★ ${it.name} ${rec.set.describe(it.kind)}", Accent) } }
        }
        BigButton("TRAINING LOG", onLog, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)

        Heading("Fasting")
        Panel {
            val (f, o) = a.fasting to b.fasting
            if (f.days == 0 && o.days == 0) Text("No fasts", fontSize = 18.sp, color = Muted)
            else {
                Heads()
                MonthRow("Fast days", "${f.days}", "${o.days}", (f.days - o.days).toDouble())
                (f.time - o.time).toDouble().let { MonthRow("Time", Fasting.hoursText(f.time), Fasting.hoursText(o.time), it, MonthReport.change(it) { v -> Fasting.hoursText(v.toLong()) }) }
                MonthRow("Goal met", "${a.score.first}", "${b.score.first}", (a.score.first - b.score.first).toDouble())
                if (a.score.second > 0) Note("${a.score.first} of ${a.score.second} fasts reached ${s.fastGoal} h", Cool)
                if (a.longest > 0) Note("Longest ${Fasting.describe(a.longest)} · average ${Fasting.hoursText(f.perDay)} per fast day", Cool)
            }
        }
        BigButton("FASTING LOG", onFasting, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)

        Heading("Weight and measurements")
        Panel {
            if (r.changes.isEmpty()) Text("Nothing measured", fontSize = 18.sp, color = Muted)
            r.weight?.let { w ->
                Row {
                    // Three weights only fit without the unit, so the labels say it.
                    fun bare(v: Double) = Measure.WEIGHT.describe(v).substringBefore(' ')
                    val unit = Units.weight.label
                    if (w.start != null) Stat(bare(w.start.value), "$unit ${if (w.start.at < Fasting.bounds(a.from, a.until).first) "before" else "first"}", Modifier.weight(1f))
                    Stat(bare(w.end.value), "$unit ${if (r.running) "now" else "at the end"}", Modifier.weight(1f))
                    w.by?.let { Stat(MonthReport.change(it, ::bare), "$unit change", Modifier.weight(1f)) }
                }
                val range = Fasting.bounds(a.from, a.until)
                val points = data.readings(Measure.WEIGHT).filter { it.at in range || it.id == w.start?.id }
                if (points.size > 1) LineChart(points.map { it.at.toDate() to Units.shown(it.value) })
            }
            // Up or down is only good or bad to the user, so these have no color.
            r.changes.filter { it.measure != Measure.WEIGHT }.forEach { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(c.measure.label, Modifier.weight(1f), fontSize = 17.sp)
                    Text(c.measure.describe(c.end.value), fontSize = 17.sp, fontWeight = FontWeight.Black)
                    c.by?.let { Text(MonthReport.change(it, c.measure::describe), Modifier.padding(start = 12.dp), fontSize = 17.sp, color = Muted) }
                }
            }
        }
        BigButton("MEASUREMENTS", onMeasure, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)

        Heading("Share")
        if (r.weight != null) ToggleTile("Weight in the picture", withWeight, { withWeight = it }, Modifier.fillMaxWidth())
        BigButton(
            "SHARE AS PICTURE", { scope.launch { failed = runCatching { SharePicture.send(context, r.card(data, withWeight), "Share the month") }.isFailure } },
            Modifier.fillMaxWidth(), icon = Icons.Filled.Share, color = Accent, enabled = !r.empty, sub = if (failed) "that did not work, try again" else null,
        )
    }
}

@Composable
private fun Note(text: String, color: Color = Ink) = Text(text, Modifier.padding(top = 2.dp), fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = color)

/** The days of the month with a dot for each thing that was done. */
@Composable
private fun MarkedMonth(data: GymData, first: LocalDate, goal: Int) {
    val now = System.currentTimeMillis()
    val today = LocalDate.now()
    val trained = remember(data) { data.sessions.filter { data.setsBySession[it.id].orEmpty().isNotEmpty() }.map { it.startedAt.toDate() }.toSet() }
    val weighed = remember(data) { data.bodyWeights.map { it.createdAt.toDate() }.toSet() }
    Row { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), fontSize = 15.sp, color = Muted, textAlign = TextAlign.Center) } }
    val offset = first.dayOfWeek.value - 1
    repeat((offset + first.lengthOfMonth() + 6) / 7) { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(7) { c ->
                val n = r * 7 + c - offset + 1
                if (n !in 1..first.lengthOfMonth()) Box(Modifier.weight(1f).height(44.dp))
                else {
                    val d = first.withDayOfMonth(n)
                    val fasted = d <= today && Fasting.hours(d, data.fasts, now).isNotEmpty()
                    val reached = fasted && Fasting.score(Fasting.bounds(d, d.plusDays(1)), data.fasts, goal, now).first > 0
                    val told = listOfNotNull("trained".takeIf { d in trained }, (if (reached) "fasting goal reached" else "fasted").takeIf { fasted }, "weighed".takeIf { d in weighed })
                    Column(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(CardHigh.copy(alpha = 0.45f))
                            .clearAndSetSemantics { contentDescription = "${d.format(dayName)}, ${told.joinToString(", ").ifEmpty { "nothing" }}" },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Text("$n", fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = if (d > today) Muted else Ink)
                        Row(Modifier.height(9.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (d in trained) Dot(Accent)
                            if (fasted) Dot(if (reached) Cool else Cool.copy(alpha = 0.45f))
                            if (d in weighed) Dot(Warm)
                        }
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(Accent to "trained", Cool to "fasted", Warm to "weighed").forEach { (color, what) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Dot(color); Text(what, fontSize = 15.sp, color = Muted) }
        }
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(9.dp).clip(CircleShape).background(color))

@Composable
private fun MonthRow(label: String, now: String, before: String, delta: Double, change: String = delta.signed()) = Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1.1f), fontSize = 16.sp)
    Text(now, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.End, maxLines = 1)
    Text(before, Modifier.weight(1f), fontSize = 16.sp, color = Muted, textAlign = TextAlign.End, maxLines = 1)
    Text(change, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = deltaColor(delta), maxLines = 1)
}
