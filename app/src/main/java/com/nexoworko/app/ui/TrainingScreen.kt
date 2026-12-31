package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Session
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.signed
import com.nexoworko.app.data.toDate
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun GymData.totals(from: LocalDate, until: LocalDate) = WorkoutLog.totals(from, until, sessions, { setsBySession[it].orEmpty() }, ::factor)

/** All workouts by day, week or month, and a way to add one that was forgotten. */
@Composable
fun TrainingScreen(vm: GymViewModel, data: GymData, onBack: () -> Unit, onSession: (Long) -> Unit) {
    var span by rememberSaveable { mutableStateOf(Span.MONTH) }
    var shown by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var adding by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val p = Period(span, LocalDate.parse(shown))
    val byDay = remember(data.sessions, data.sets) { data.sessions.filter { data.setsBySession[it.id].orEmpty().isNotEmpty() }.groupBy { it.startedAt.toDate() } }
    fun working(d: LocalDate) = byDay[d].orEmpty().sumOf { s -> data.setsBySession[s.id].orEmpty().count { !it.warmup } }
    fun open(d: LocalDate) { shown = d.toString(); span = Span.DAY }
    val list = data.sessions.filter { it.startedAt.toDate().let { d -> d >= p.from && d < p.until } }
    val now = remember(data, p) { data.totals(p.from, p.until) }
    val before = remember(data, p) { data.totals(p.before.from, p.before.until) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Training log", onBack)
        PeriodBar(p) { span = it.span; shown = it.day.toString() }
        if (span == Span.MONTH) Panel {
            MonthGrid(p.from, { d -> byDay[d]?.let { l -> working(d).let { n -> DayMark(n, l.size, if (l.any { it.fasted }) Cool else Accent, true, "$n sets") } } }, ::open)
            Text("The number is working sets. Blue is a fasted workout.", Modifier.padding(top = 4.dp), fontSize = 15.sp, color = Muted)
        }
        if (span == Span.WEEK) Panel {
            val most = (0L..6L).maxOf { working(p.from.plusDays(it)) }.coerceAtLeast(1)
            repeat(7) { i ->
                val d = p.from.plusDays(i.toLong())
                val n = working(d)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = !d.isAfter(today), onClickLabel = "Show the day") { open(d) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(d.format(DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)), Modifier.width(66.dp), fontSize = 17.sp, fontWeight = if (d == today) FontWeight.Black else FontWeight.Medium, color = if (d.isAfter(today)) Muted else Ink)
                    Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(8.dp)).background(CardHigh)) {
                        if (n > 0) Box(Modifier.fillMaxWidth(n.toFloat() / most).height(26.dp).background(if (byDay[d].orEmpty().any { it.fasted }) Cool else Accent))
                    }
                    Text(if (n == 0) "–" else if (n == 1) "1 set" else "$n sets", Modifier.width(70.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }
        }
        BigButton("ADD WORKOUT", { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent, sub = "one you forgot to log")
        Panel {
            Text(p.totals, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
            Row {
                Stat("${now.workouts}", if (now.workouts == 1) "workout" else "workouts", Modifier.weight(1f))
                Stat("${now.sets}", "sets", Modifier.weight(1f))
            }
            Row {
                Stat(Units.total(now.volume), "lifted", Modifier.weight(1f), Accent)
                Stat(Fasting.describe(now.time), "training time", Modifier.weight(1f))
            }
            if (span != Span.DAY && before.workouts > 0) {
                val what = if (span == Span.WEEK) "week" else "month"
                Text("Compared with the $what before", Modifier.padding(top = 6.dp), fontSize = 16.sp, color = Muted)
                val (w, v) = (now.workouts - before.workouts) to (now.volume - before.volume)
                Text("${w.toDouble().signed()} workouts · ${if (v < 0) "−" else "+"}${Units.total(Math.abs(v))}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (byDay.isNotEmpty()) Panel {
            val all = remember(data) { data.totals(LocalDate.of(1970, 1, 1), today.plusDays(1)) }
            Text("All time", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
            Row {
                Stat("${all.workouts}", if (all.workouts == 1) "workout" else "workouts", Modifier.weight(1f))
                Stat(Units.total(all.volume), "lifted", Modifier.weight(1f))
                Stat(Fasting.hoursText(all.time), "training", Modifier.weight(1f))
            }
        }
        if (list.isEmpty()) Text("No workouts here", fontSize = 18.sp, color = Muted) else Heading("Workouts")
        list.forEach { s -> SessionRow(data, s.id) { onSession(s.id) } }
    }
    if (adding) WorkoutTimeDialog(null, if (span == Span.DAY) p.day else today, { adding = false }) { start, end, name -> adding = false; vm.addWorkout(start, end ?: start, name, onSession) }
}

/** When a workout was, how long it took and what it is called. [old] is null for a new one. */
@Composable
fun WorkoutTimeDialog(old: Session?, day: LocalDate, onClose: () -> Unit, onSave: (Long, Long?, String) -> Unit) {
    val now = remember { System.currentTimeMillis() }
    // A new one was over an hour before now, or at five in the afternoon on another day.
    var start by remember { mutableLongStateOf(old?.startedAt ?: if (day == now.toDate()) now - Fasting.HOUR else day.atTime(17, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()) }
    // One told in a single sentence has no length yet.
    var minutes by remember { mutableIntStateOf(old?.endedAt?.let { ((it - old.startedAt) / Fasting.MINUTE).toInt().takeIf { m -> m > 0 } ?: 5 } ?: 60) }
    var name by remember { mutableStateOf(old?.name.orEmpty()) }
    val running = old != null && old.endedAt == null
    // Whole minutes are shown, so untouched ones keep their seconds.
    val end = if (running) null else if (old?.startedAt == start && ((old.endedAt!! - start) / Fasting.MINUTE).toInt() == minutes) old.endedAt else start + minutes * Fasting.MINUTE
    val wrong = WorkoutLog.problem(start, end, now)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (old == null) "Add a workout" else "Change the workout", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Started", fontSize = 17.sp, color = Muted)
                MomentPicker(start, "Start") { start = it }
                if (!running) SmallStepper(Fasting.describe(minutes * Fasting.MINUTE), "how long it took", { minutes = ((minutes - 1) / 5 * 5).coerceAtLeast(5) }, { minutes = (minutes / 5 * 5 + 5).coerceAtMost(720) })
                OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name, if you like") }, textStyle = TextStyle(fontSize = 20.sp, color = Ink))
                if (wrong != null) Text(wrong, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Warm)
                else if (old == null) Text("You add the exercises next.", fontSize = 16.sp, color = Muted)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("CANCEL", onClose, Modifier.weight(1f), fontSize = 17.sp)
                BigButton(if (old == null) "NEXT" else "SAVE", { onSave(start, end, name.trim()) }, Modifier.weight(1f), color = Accent, enabled = wrong == null)
            }
        },
    )
}

/** A short way to one exercise: the favourites and then the latest ones first, and a search. */
@Composable
fun ExerciseDialog(data: GymData, title: String, allow: (Exercise) -> Boolean = { true }, onClose: () -> Unit, onPick: (Exercise) -> Unit) {
    var query by remember { mutableStateOf("") }
    val list = remember(query, data.exercises, data.favourites) {
        val words = query.lowercase().split(" ", "-").filter { it.isNotBlank() }
        val recent = data.sets.asReversed().map { it.exerciseId }.distinct()
        data.exercises.filter { e -> allow(e) && words.all { w -> (listOf(e.name, e.muscle.label, e.equipment.label) + e.aliases).any { it.lowercase().contains(w) } } }
            .sortedWith(compareBy({ it.id !in data.favourites }, { recent.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it.name }))
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search") }, textStyle = TextStyle(fontSize = 20.sp, color = Ink))
                LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.id }) { e -> BigButton(data.starred(e), { onPick(e) }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp, sub = e.muscle.label) }
                }
                if (list.isEmpty()) Text("Nothing matches", fontSize = 18.sp, color = Muted)
            }
        },
        confirmButton = { BigButton("CANCEL", onClose, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 17.sp) },
    )
}
