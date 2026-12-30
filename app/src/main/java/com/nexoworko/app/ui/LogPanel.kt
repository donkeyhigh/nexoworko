package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.PlanItem
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Todo
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.Week
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import com.nexoworko.app.data.trim
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.Need
import kotlinx.coroutines.delay

/** How many exercises of a session the start screen shows. The rest is one tap away. */
private const val SHOWN = 5

/** Says and shows what is done: the microphone, quick picks and the list of this session. Nothing here starts a workout. */
@Composable
fun LogPanel(vm: GymViewModel, data: GymData, ui: WorkoutUi, picked: String?, onPicked: (String?) -> Unit, onMic: () -> Unit, onTeach: (String) -> Unit, onGuide: () -> Unit, onSession: (Long) -> Unit, onLog: () -> Unit) {
    var writing by remember { mutableStateOf(false) }
    val settings by vm.settings.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val draft = ui.draft
        if (draft != null) Question(vm, data, draft, ui, { writing = true }, Modifier.fillMaxWidth().height(250.dp))
        // The bar at the bottom says what was logged, with a way back. It stays away while a workout runs.
        else Feedback(if (data.active == null && ui.message.startsWith("✓")) ui.copy(message = "") else ui, onTeach, onGuide, { writing = true }, {}, null, hint = "Say what you did: \"bench press ${Units.example}\"", chatty = settings.persona.chatty)
        MicButton(ui, onMic, Modifier.fillMaxWidth().height(172.dp), idle = "LOG WHAT YOU DID", small = "\"yesterday at 6 pm\" works too")
        val often = remember(data) { data.often(8) }
        if (often.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            often.forEach { e ->
                BigButton(e.name, { onPicked(e.id) }, Modifier.widthIn(max = 210.dp), height = 68.dp, fontSize = 16.sp, sub = data.setsByExercise[e.id].orEmpty().lastOrNull { !it.warmup }?.describe(e.kind))
            }
        }
        SessionList(vm, data, onSession, onLog)
    }
    val asked = ui.draft?.let { it.missing(data.exerciseById[it.exerciseId]) }
    if (writing && asked != null && asked != Need.EXERCISE) NumberDialog(data, ui.draft, asked, { writing = false }) { writing = false; vm.fill(it) }
    else if (writing) WriteDialog(ui, { writing = false }) { text, instead -> writing = false; vm.write(text, instead) }
    picked?.let(data.exerciseById::get)?.let { e -> DoneDialog(vm, data, e) { onPicked(null) } }
}

/** The list of the workout going on, which stays open for three hours after the last set. The arrows leaf through the ones before it. */
@Composable
private fun SessionList(vm: GymViewModel, data: GymData, onSession: (Long) -> Unit, onLog: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(data) { while (true) { now = System.currentTimeMillis(); delay(20_000) } }
    val current = WorkoutLog.current(now, data.sessions) { data.setsBySession[it].orEmpty() }
    val older = data.sessions.filter { it.id != current?.id && data.setsBySession[it.id].orEmpty().isNotEmpty() }
    // A new list comes up by itself, whatever was looked at before.
    var back by rememberSaveable(current?.id, data.setsBySession[current?.id]?.size) { mutableIntStateOf(0) }
    val s = if (back == 0) current else older.getOrNull(back - 1)
    val groups = s?.let { data.setsBySession[it.id] }.orEmpty().groupBy { it.exerciseId }.entries.toList().let { if (back == 0) it.sortedByDescending { g -> g.value.last().createdAt } else it }
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (s == null) "New session" else if (back == 0) "This session" else s.startedAt.toDate().pretty(), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconTile(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "The session before", { if (back < older.size) back++ }, Modifier.height(48.dp), color = Color.Transparent, tint = if (back < older.size) Ink else CardHigh)
            IconTile(Icons.AutoMirrored.Filled.KeyboardArrowRight, "The session after", { if (back > 0) back-- }, Modifier.height(48.dp), color = Color.Transparent, tint = if (back > 0) Ink else CardHigh)
        }
        if (groups.isEmpty()) Text("Nothing yet. What you say is saved right away.", fontSize = 17.sp)
        groups.take(SHOWN).forEach { (id, sets) ->
            val name = data.exerciseById[id]?.name ?: "Unknown exercise"
            // Checked only when it is true for all of them. The lines tell them apart otherwise.
            val common = sets.fold(SetType.ALL) { m, x -> m and x.marks }
            Column(Modifier.padding(top = 10.dp)) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Edit $name") { s?.let { onSession(it.id) } }, verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f), fontSize = 25.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black)
                    Icon(Icons.Filled.Edit, "Edit $name", Modifier.padding(10.dp), tint = Muted)
                }
                SetLines(vm, data.exerciseById[id]?.kind ?: Kind.WEIGHT, sets, known = common)
                SetTypes(common, Modifier.padding(top = 4.dp)) { type, on -> vm.markSets(sets, type, on) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (s != null) Text(if (groups.size > SHOWN) "${groups.size - SHOWN} more ›" else "Details ›", Modifier.clickable(onClickLabel = "Show the workout") { onSession(s.id) }.heightIn(min = 44.dp).padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool)
            Text("All sessions ›", Modifier.clickable(onClickLabel = "Show the training log", onClick = onLog).heightIn(min = 44.dp).padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool)
        }
    }
}

/** "18:04–18:40", or only when it began while it is short or still going on. */
internal fun GymData.clock(sessionId: Long, context: android.content.Context): String {
    val s = sessionById[sessionId] ?: return ""
    val end = s.endedAt?.takeIf { it - s.startedAt >= Fasting.MINUTE } ?: return s.startedAt.atClock(context)
    return "${s.startedAt.atClock(context)}–${end.atClock(context)}"
}

private enum class Field { SETS, REPS, WEIGHT, SECONDS, MINUTES, DISTANCE }

/** The sets of one exercise, alike ones together. Every number opens the keys to change it. [known] set types are shown elsewhere. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetLines(vm: GymViewModel, kind: Kind, sets: List<SetEntry>, known: Int = 0, onEdit: ((SetEntry) -> Unit)? = null) {
    var editing by remember { mutableStateOf<Pair<List<Long>, Field>?>(null) }
    val lines = WorkoutLog.lines(sets)
    Column {
        lines.forEach { line ->
            val s = line.last()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    parts(line, kind, all = onEdit != null).forEach { p ->
                        Number(p) {
                            editing = line.map { it.id } to when (p.what) {
                                Value.SETS -> Field.SETS
                                Value.REPS -> Field.REPS
                                Value.WEIGHT -> Field.WEIGHT
                                Value.TIME -> if (kind == Kind.CARDIO) Field.MINUTES else Field.SECONDS
                                Value.DISTANCE -> Field.DISTANCE
                            }
                        }
                    }
                    val notes = listOfNotNull("warm-up".takeIf { s.warmup }, SetType.describe(s.marks and known.inv()).ifEmpty { null })
                    if (notes.isNotEmpty()) Text(notes.joinToString(", "), Modifier.padding(start = 6.dp).align(Alignment.CenterVertically), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (s.warmup) Warm else Ink)
                }
                if (onEdit != null) Icon(Icons.Filled.Edit, "More changes", Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onEdit(s) }.padding(12.dp), tint = Muted)
            }
        }
    }
    val (ids, field) = editing ?: return
    val line = sets.filter { it.id in ids }.ifEmpty { return }
    val s = line.last()
    val close = { editing = null }
    fun change(f: (SetEntry) -> SetEntry) { vm.changeSets(line, f); close() }
    when (field) {
        Field.SETS -> PadDialog("How many sets?", "sets", "${line.size}", false, { it in 0.0..50.0 }, close, note = { if (it == 0.0) "This deletes the line" else null }) { vm.setCount(line, it.toInt()); close() }
        Field.REPS -> PadDialog("How many reps?", "reps", "${s.reps}", false, { it in 1.0..CommandParser.MAX_REPS }, close) { n -> change { it.copy(reps = n.toInt()) } }
        Field.WEIGHT -> PadDialog("What weight?", Units.weight.label, Units.shown(s.weightKg).trim(), true, { Units.kg(it) in 0.0..CommandParser.MAX_KG }, close) { n -> change { it.copy(weightKg = Units.kg(n)) } }
        Field.SECONDS -> PadDialog("How many seconds?", "seconds", "${s.seconds}", false, { it in 1.0..86_400.0 }, close) { n -> change { it.copy(seconds = n.toInt()) } }
        Field.MINUTES -> PadDialog("How many minutes?", "minutes", (Math.round(s.seconds / 6.0) / 10.0).trim(), true, { it <= 1440 && (it > 0 || s.distanceKm > 0) }, close) { n -> change { it.copy(seconds = Math.round(n * 60).toInt()) } }
        Field.DISTANCE -> PadDialog("How far?", Units.distance.label, Units.shownDistance(s.distanceKm).trim(), true, { it * Units.distance.km <= 500 && (it > 0 || s.seconds > 0) }, close) { n -> change { it.copy(distanceKm = n * Units.distance.km) } }
    }
}

/** A number to tap, in the colour of its kind, with its unit in small print. */
@Composable
private fun Number(p: Amount, onClick: () -> Unit) = Row(
    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Change", onClick = onClick).padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(p.number, Modifier.clip(RoundedCornerShape(8.dp)).background(CardHigh).padding(horizontal = 9.dp, vertical = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.what.color)
    Text(p.unit, Modifier.padding(start = 5.dp), fontSize = 15.sp, color = Muted)
}

/** Large keys for one number. The first key replaces [start]. */
@Composable
fun PadDialog(title: String, unit: String, start: String, decimal: Boolean, valid: (Double) -> Boolean, onClose: () -> Unit, note: (Double) -> String? = { null }, onDone: (Double) -> Unit) {
    var text by remember { mutableStateOf(start) }
    var fresh by remember { mutableStateOf(true) }
    val n = text.toDoubleOrNull()?.takeIf(valid)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${text.ifEmpty { "–" }} $unit", Modifier.fillMaxWidth(), fontSize = 34.sp, fontWeight = FontWeight.Black, color = if (text.isEmpty() || n != null) { if (fresh) Muted else Ink } else Warm, textAlign = TextAlign.Center)
                n?.let(note)?.let { Text(it, Modifier.fillMaxWidth(), fontSize = 16.sp, color = Warm, textAlign = TextAlign.Center) }
                listOf("123", "456", "789", if (decimal) ".0<" else " 0<").forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            when (k) {
                                ' ' -> Box(Modifier.weight(1f))
                                '<' -> IconTile(Icons.AutoMirrored.Filled.Backspace, "Delete", { text = if (fresh) "" else text.dropLast(1); fresh = false }, Modifier.weight(1f))
                                else -> BigButton("$k", {
                                    val now = if (fresh) "" else text
                                    if (now.length < 6 && !(k == '.' && '.' in now)) { text = if (k == '.' && now.isEmpty()) "0." else now + k; fresh = false }
                                }, Modifier.weight(1f), height = 64.dp, fontSize = 26.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { BigButton("OK", { n?.let(onDone) }, Modifier.fillMaxWidth(), color = Accent, enabled = n != null) },
    )
}

/** Fill in [e], then say whether it is done or something to do. */
@Composable
fun DoneDialog(vm: GymViewModel, data: GymData, e: Exercise, onClose: () -> Unit) {
    var done by remember { mutableStateOf<Todo?>(null) }
    var adding by remember { mutableStateOf<Todo?>(null) }
    val d = done
    val a = adding
    if (d != null) WhenDialog("When did you do it?", { done = null }) { vm.logDone(d, it); onClose() }
    else if (a != null) AddDialog(vm, data, e, a, { adding = null }, onClose)
    else TodoDialog(data, e, onClose, { adding = it }, asks = true) { done = it }
}

/** Now, or a day and a time. Hands over null for now. */
@Composable
fun WhenDialog(title: String, onClose: () -> Unit, onPick: (Long?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    var at by remember { mutableLongStateOf(now - Fasting.HOUR) }
    val early = at <= System.currentTimeMillis()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = if (!picking) null else ({
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MomentPicker(at, "Done") { at = it }
                if (!early) Text("That is in the future", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Warm)
            }
        }),
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (picking) BigButton("LOG IT", { onPick(at) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, color = Accent, enabled = early)
                else {
                    BigButton("NOW", { onPick(null) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, color = Accent)
                    BigButton("SET DATE/TIME", { picking = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.CalendarMonth)
                }
                BigButton("BACK", { if (picking) picking = false else onClose() }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
            }
        },
    )
}

private enum class Place { ALL, DAY, PLAN, NAME }

/** Where to put something that is still to be done: the list for today, a day of every week, or a plan. */
@Composable
private fun AddDialog(vm: GymViewModel, data: GymData, e: Exercise, t: Todo, onBack: () -> Unit, onClose: () -> Unit) {
    var place by remember { mutableStateOf(Place.ALL) }
    var name by remember { mutableStateOf("") }
    fun finish(text: String) { vm.tell("${e.name} added to $text"); onClose() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(when (place) { Place.ALL -> "Add ${e.name} to"; Place.DAY -> "Which day, every week?"; Place.PLAN -> "Which plan?"; Place.NAME -> "Name the plan" }, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val full = Modifier.fillMaxWidth()
                when (place) {
                    Place.ALL -> {
                        BigButton("TODAY'S WORKOUT", { vm.addTodo(t); finish("your list") }, full, color = Accent, sub = "the list you tick off")
                        BigButton("EVERY WEEK", { place = Place.DAY }, full, sub = "a fixed day in My week")
                        BigButton("A PLAN", { place = Place.PLAN }, full, sub = "start it when you like")
                    }
                    Place.DAY -> {
                        val week = data.week.ifEmpty { Week.empty }
                        val item = PlanItem(e.id, t.sets, t.reps, if (e.kind == Kind.CARDIO && t.seconds == 0) 1200 else t.seconds)
                        week.forEach { d -> BigButton(d.name, { vm.changeWeek(Week.add(week, d.day, item)); finish(d.name) }, full, height = 60.dp, fontSize = 18.sp, sub = if (d.list.isEmpty()) Week.REST else "${d.title} · ${d.list.size}") }
                    }
                    Place.PLAN -> {
                        BigButton("NEW PLAN", { place = Place.NAME }, full, color = Accent)
                        data.plans.filter { it.custom }.forEach { p ->
                            BigButton(p.name, { if (e.id !in p.exerciseIds) vm.changePlan(p.copy(exerciseIds = p.exerciseIds + e.id)); finish(p.name) }, full, height = 60.dp, fontSize = 18.sp, sub = if (e.id in p.exerciseIds) "already in it" else "${p.exerciseIds.size} exercises")
                        }
                        Text("A plan remembers the exercise. Sets and weight come from last time.", fontSize = 15.sp, color = Muted)
                    }
                    Place.NAME -> OutlinedTextField(name, { name = it.take(30) }, full, singleLine = true, textStyle = TextStyle(fontSize = 22.sp, color = Ink))
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("BACK", { when (place) { Place.ALL -> onBack(); Place.NAME -> place = Place.PLAN; else -> place = Place.ALL } }, Modifier.weight(1f), height = 60.dp, fontSize = 17.sp)
                if (place == Place.NAME) BigButton("SAVE", { vm.newPlan(name.trim(), listOf(e.id)) {}; finish(name.trim()) }, Modifier.weight(1f), height = 60.dp, color = Accent, enabled = name.isNotBlank())
            }
        },
    )
}

/** What the app just did, with a way back, for a few seconds. */
@Composable
fun ToldBar(told: Told, vm: GymViewModel, modifier: Modifier = Modifier) {
    LaunchedEffect(told.id) { delay(8000); vm.toldEnough(told) }
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(CardHigh).padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("✓ ${told.text}", Modifier.weight(1f), fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (told.undo) BigButton("UNDO", vm::undo, height = 60.dp, fontSize = 17.sp, icon = Icons.AutoMirrored.Filled.Undo, color = Accent)
    }
}
