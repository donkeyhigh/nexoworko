package com.nexoworko.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.HowTos
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Risk
import com.nexoworko.app.data.Todo
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.trim
import com.nexoworko.app.voice.CommandParser
import kotlin.math.abs
import kotlin.math.roundToInt

/** The exercises to do in this workout, ticked off one by one. */
@Composable
fun TodoScreen(vm: GymViewModel, data: GymData, onBack: () -> Unit, onAdd: () -> Unit, onHow: (String) -> Unit, onGo: () -> Unit) {
    var changing by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Exercise?>(null) }
    val list = data.todos.mapNotNull { t -> data.exerciseById[t.exerciseId]?.let { t to it } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Title("My list", onBack) {
                if (list.isNotEmpty()) IconTile(if (changing) Icons.Filled.Check else Icons.Filled.Edit, if (changing) "Done changing" else "Change the list", { changing = !changing })
            }
        }
        item {
            Text(
                if (list.isEmpty()) "Nothing here yet. Add what you want to do, and tick it off as you go."
                else "${list.count { data.isDone(it.first) }} of ${list.size} done. Tap one to do it, or ✓ when it is done.",
                fontSize = 17.sp, color = Muted,
            )
        }
        items(list, key = { it.first.exerciseId }) { (t, e) ->
            val done = data.isDone(t)
            RowCard({ if (changing) editing = e else { vm.select(e.id); onGo() } }) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = if (done) Muted else Ink, textDecoration = if (done) TextDecoration.LineThrough else null)
                    Text(t.describe(e.kind), fontSize = 17.sp, color = if (done) Muted else Accent, fontWeight = FontWeight.Bold)
                    val count = t.count(data.setsByExercise[e.id].orEmpty())
                    if (!done && count > 0) Text("$count of ${t.sets} sets done", fontSize = 15.sp, color = Cool)
                    if (!done && data.risk(e) != Risk.OK) Text("⚠ ${data.warning(e)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (data.risk(e) == Risk.AVOID) Danger else Warm)
                }
                if (changing) {
                    IconTile(Icons.Filled.Edit, "Change ${e.name}", { editing = e }, Modifier.padding(start = 8.dp))
                    IconTile(Icons.Filled.Delete, "Remove ${e.name} from the list", { vm.removeTodo(e.id) }, Modifier.padding(start = 8.dp), tint = Danger)
                } else {
                    if (e.id in HowTos.all) IconTile(Icons.Filled.QuestionMark, "How to do ${e.name}", { onHow(e.id) }, Modifier.padding(start = 8.dp))
                    TodoCheck(vm, data, t, e, Modifier.padding(start = 8.dp))
                }
            }
        }
        item { BigButton("ADD EXERCISE", onAdd, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = if (list.isEmpty()) Accent else CardHigh) }
    }
    editing?.let { e -> TodoDialog(data, e, { editing = null }, { vm.addTodo(it); editing = null }) { vm.addTodo(it, done = true); editing = null } }
}

/** Logs the sets that are missing. A second tap takes them away again, after asking. */
@Composable
fun TodoCheck(vm: GymViewModel, data: GymData, t: Todo, e: Exercise, modifier: Modifier = Modifier) {
    var asking by remember { mutableStateOf(false) }
    val done = data.isDone(t)
    IconTile(
        Icons.Filled.Check, if (done) "${e.name} is done" else "Mark ${e.name} as done", { if (done) asking = true else vm.checkTodo(t) }, modifier,
        color = if (done) Accent else CardHigh, tint = if (done) OnAccent else Ink,
    )
    if (asking) {
        val n = t.logged(data.setsByExercise[e.id].orEmpty()).size
        Confirm("Not done after all?", "${if (n == 1) "The set" else "The $n sets"} logged for ${e.name} will be removed.", "REMOVE THEM", onNo = { asking = false }) { asking = false; vm.uncheckTodo(t) }
    }
}

/** The exercise list, with the numbers to fill in for the one that is picked. */
@Composable
fun PickScreen(vm: GymViewModel, data: GymData, onBack: () -> Unit, onHow: (String) -> Unit, onAdded: () -> Unit) {
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    ExercisesScreen(data, vm, true, onBack, onHow = onHow) { picked = it }
    picked?.let(data.exerciseById::get)?.let { e -> TodoDialog(data, e, { picked = null }, { vm.addTodo(it); picked = null; onAdded() }) { vm.addTodo(it, done = true); picked = null; onAdded() } }
}

private fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

/** Fills in what to do of [e], or what was just done. Without [onAdd] it only writes down what was done. With [asks] both buttons lead on to a question. */
@Composable
fun TodoDialog(data: GymData, e: Exercise, onClose: () -> Unit, onAdd: ((Todo) -> Unit)?, asks: Boolean = false, onDone: (Todo) -> Unit) {
    val old = remember { data.todo(e.id)?.takeUnless { onAdd == null || data.isDone(it) } }
    val start = remember { old ?: data.newTodo(e) }
    val hints = remember { data.weightHints(e) }
    var sets by remember { mutableStateOf("${start.sets}") }
    var weight by remember { mutableStateOf(Units.shown(start.weightKg).trim()) }
    var reps by remember { mutableStateOf("${start.reps}") }
    var time by remember { mutableStateOf(if (e.kind == Kind.CARDIO) (start.seconds / 60.0).let { (it * 10).roundToInt() / 10.0 }.trim() else "${start.seconds}") }
    var far by remember { mutableStateOf(Units.shownDistance(start.distanceKm).trim()) }
    val counted = e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT
    val cardio = e.kind == Kind.CARDIO

    val n = if (cardio) 1 else number(sets)?.toInt()?.takeIf { it in 1..20 }
    // An untouched weight keeps its exact kilos, which pounds on screen would round.
    val kg = if (cardio) 0.0 else if (weight == Units.shown(start.weightKg).trim()) start.weightKg else hints.firstOrNull { weight == Units.shown(it).trim() } ?: if (weight.isBlank()) 0.0 else number(weight)?.let(Units::kg)?.takeIf { it in 0.0..CommandParser.MAX_KG }
    val r = if (!counted) 0 else number(reps)?.toInt()?.takeIf { it in 1..CommandParser.MAX_REPS.toInt() }
    val sec = if (counted) 0 else if (cardio && time.isBlank()) 0 else number(time)?.let { (it * if (cardio) 60 else 1).roundToInt() }?.takeIf { it in 0..86_400 }
    val km = if (!cardio || far.isBlank()) 0.0 else number(far)?.let { it * Units.distance.km }?.takeIf { it in 0.0..500.0 }
    val todo = if (n == null || kg == null || r == null || sec == null || km == null || !counted && sec == 0 && km == 0.0) null
    else start.copy(sets = n, weightKg = kg, reps = r, seconds = sec, distanceKm = km)

    fun whole(text: String, by: Int, from: Int, most: Int) = "${((number(text)?.toInt() ?: from) + by).coerceIn(from, most)}"
    fun heavier(up: Boolean) {
        val now = kg ?: 0.0
        val step = when (e.equipment) { Equipment.DUMBBELL -> 1.0; Equipment.KETTLEBELL -> 2.0; else -> 2.5 }
        weight = Units.shown(if (data.kit.weights(e) != null) data.kit.next(e, now, up) ?: now else Units.stepMass(now, up, step, 5.0).coerceAtMost(CommandParser.MAX_KG)).trim()
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(e.name, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!cardio) NumberRow("sets", sets, { sets = it }) { up -> sets = whole(sets, if (up) 1 else -1, 1, 20) }
                if (counted) NumberRow("reps", reps, { reps = it }) { up -> reps = whole(reps, if (up) 1 else -1, 1, CommandParser.MAX_REPS.toInt()) }
                if (!cardio) NumberRow(Units.weight.label + if (e.kind == Kind.BODYWEIGHT || e.kind == Kind.TIMED) " added" else if (e.loadFactor == 2) " per hand" else "", weight, { weight = it }, ::heavier)
                if (e.kind == Kind.WEIGHT || !cardio && data.kit.usual(e.equipment).isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    hints.forEach { w -> Choice(Units.shown(w).trim(), kg != null && abs(kg - w) < 0.05) { weight = Units.shown(w).trim() } }
                }
                if (e.kind == Kind.TIMED) NumberRow("seconds", time, { time = it }) { up -> time = whole(time, if (up) 5 else -5, 5, 86_400) }
                if (cardio) NumberRow("minutes", time, { time = it }) { up -> time = whole(time, if (up) 1 else -1, 0, 1440) }
                if (cardio) NumberRow(Units.distance.label, far, { far = it }) { up -> far = Units.shownDistance(Units.stepLength(km ?: 0.0, up).coerceAtMost(500.0)).trim() }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (asks) {
                    BigButton("ALREADY COMPLETED", { todo?.let(onDone) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, color = Accent, enabled = todo != null)
                    BigButton("ADD TO…", { todo?.let { onAdd?.invoke(it) } }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, sub = "today, every week or a plan", enabled = todo != null)
                } else if (onAdd == null) BigButton(if (n == 1) "ADD THE SET" else "ADD THE SETS", { todo?.let(onDone) }, Modifier.fillMaxWidth(), color = Accent, enabled = todo != null)
                else BigButton(if (old == null) "ADD TO MY LIST" else "SAVE", { todo?.let(onAdd) }, Modifier.fillMaxWidth(), color = Accent, enabled = todo != null)
                if (onAdd != null && !asks) BigButton("ALREADY DONE", { todo?.let(onDone) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, sub = "log it now", enabled = todo != null)
            }
        },
    )
}

@Composable
private fun NumberRow(unit: String, value: String, onValue: (String) -> Unit, onStep: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    IconTile(Icons.Filled.Remove, "Less $unit", { onStep(false) })
    OutlinedTextField(
        value, { v -> onValue(v.filter { it.isDigit() || it == '.' || it == ',' }.take(6)) }, Modifier.weight(1f), singleLine = true, label = { Text(unit) },
        textStyle = TextStyle(fontSize = 22.sp, color = Ink, fontWeight = FontWeight.Black, textAlign = TextAlign.Center), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
    IconTile(Icons.Filled.Add, "More $unit", { onStep(true) })
}
