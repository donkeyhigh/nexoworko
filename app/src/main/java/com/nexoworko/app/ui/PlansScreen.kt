package com.nexoworko.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Plan
import com.nexoworko.app.data.moved

@Composable
private fun PlanRow(data: GymData, p: Plan, onStart: ((Plan) -> Unit)?, onClick: () -> Unit) = RowCard(onClick) {
    Column(Modifier.weight(1f)) {
        Text(p.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(p.exerciseIds.mapNotNull { data.exerciseById[it]?.name }.joinToString(", ").ifEmpty { "No exercises yet" }, fontSize = 16.sp, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (onStart != null && p.exerciseIds.isNotEmpty()) IconTile(Icons.Filled.PlayArrow, "Start ${p.name}", { onStart(p) }, Modifier.padding(start = 10.dp), color = Accent, tint = OnAccent)
    else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
}

/** Own plans to change, and the built-in ones to copy. All of them can be started right here. */
@Composable
fun PlansScreen(vm: GymViewModel, data: GymData, onBack: () -> Unit, onStart: (Plan) -> Unit, onPlan: (String) -> Unit) {
    var naming by remember { mutableStateOf(false) }
    val start = onStart.takeIf { data.active == null }
    val own = data.plans.filter { it.custom }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("My plans", onBack)
        BigButton("NEW PLAN", { naming = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent)
        if (own.isEmpty()) Text("No plans of your own yet. Make one, copy a built-in one below, or save a workout as a plan.", fontSize = 18.sp, color = Muted)
        own.forEach { p -> PlanRow(data, p, start) { onPlan(p.id) } }
        Heading("Built in")
        data.plans.filter { !it.custom }.forEach { p -> PlanRow(data, p, start) { onPlan(p.id) } }
    }
    if (naming) NameDialog("Name the plan", "", { naming = false }) { naming = false; vm.newPlan(it, emptyList(), onPlan) }
}

/** The exercises of one plan. An own plan can be changed right here, and every change is saved at once. */
@Composable
fun PlanScreen(vm: GymViewModel, data: GymData, id: String, onBack: () -> Unit, onPlan: (String) -> Unit, onExercise: (String) -> Unit, onStart: (Plan) -> Unit) {
    val p = data.plans.firstOrNull { it.id == id } ?: return
    var naming by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<String?>(null) }
    var swapping by remember { mutableStateOf<String?>(null) }
    val ids = p.exerciseIds
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title(p.name, onBack) { if (p.custom) IconTile(Icons.Filled.Edit, "Rename the plan", { naming = true }) }
        if (data.active == null && ids.isNotEmpty()) BigButton("START", { onStart(p) }, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, color = Accent)
        if (ids.isEmpty()) Text("No exercises yet", fontSize = 18.sp, color = Muted)
        else if (p.custom) Text("Tap one to swap or remove it. The arrows change the order.", fontSize = 16.sp, color = Muted)
        ids.forEachIndexed { n, e ->
            val exercise = data.exerciseById[e]
            RowCard({ if (p.custom) open = e else onExercise(e) }) {
                Column(Modifier.weight(1f)) {
                    Text("${n + 1}. ${exercise?.name ?: "Deleted exercise"}", fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                    exercise?.let { Text(it.about, fontSize = 15.sp, color = Muted); data.warning(it)?.let { w -> Text("⚠ $w", fontSize = 15.sp, color = Warm) } }
                }
                if (p.custom && ids.size > 1) OrderButtons(exercise?.name.orEmpty(), n, ids.size) { vm.changePlan(p.copy(exerciseIds = ids.moved(n, it))) }
            }
        }
        if (p.custom) BigButton("ADD EXERCISE", { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = if (ids.isEmpty()) Accent else CardHigh)
        BigButton(if (p.custom) "MAKE A COPY" else "COPY AND CHANGE", { vm.newPlan("My ${p.name.removePrefix("My ")}", data.fitted(p).exerciseIds, onPlan) }, Modifier.fillMaxWidth(), icon = Icons.Filled.ContentCopy, fontSize = 18.sp)
        if (p.custom) BigButton("DELETE THE PLAN", { deleting = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Delete, color = Card, contentColor = Danger, fontSize = 18.sp)
    }
    if (naming) NameDialog("Name the plan", p.name, { naming = false }) { naming = false; vm.changePlan(p.copy(name = it)) }
    if (adding) ExerciseDialog(data, "Add to ${p.name}", { it.id !in ids }, { adding = false }) { adding = false; vm.changePlan(p.copy(exerciseIds = ids + it.id)) }
    open?.let { e ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(data.exerciseById[e]?.name ?: "Deleted exercise", fontSize = 24.sp, fontWeight = FontWeight.Black) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (e in data.exerciseById) BigButton("SHOW THE EXERCISE", { open = null; onExercise(e) }, Modifier.fillMaxWidth(), fontSize = 18.sp)
                    BigButton("SWAP FOR ANOTHER", { swapping = e; open = null }, Modifier.fillMaxWidth(), fontSize = 18.sp)
                    BigButton("REMOVE", { vm.changePlan(p.copy(exerciseIds = ids - e)); open = null }, Modifier.fillMaxWidth(), fontSize = 18.sp, contentColor = Danger)
                    BigButton("CANCEL", { open = null }, Modifier.fillMaxWidth(), fontSize = 18.sp, color = Card)
                }
            },
        )
    }
    swapping?.let { old -> ExerciseDialog(data, "What instead?", { it.id !in ids }, { swapping = null }) { new -> swapping = null; vm.changePlan(p.copy(exerciseIds = ids.map { if (it == old) new.id else it })) } }
    if (deleting) Confirm("Delete ${p.name}?", "What you have logged stays.", "DELETE", onNo = { deleting = false }) { deleting = false; onBack(); vm.deletePlan(id) }
}

@Composable
internal fun OrderButtons(name: String, at: Int, count: Int, onMove: (Int) -> Unit) = Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    IconTile(Icons.Filled.KeyboardArrowUp, "Move $name up", { if (at > 0) onMove(at - 1) }, Modifier.size(52.dp), tint = if (at > 0) Ink else Card)
    IconTile(Icons.Filled.KeyboardArrowDown, "Move $name down", { if (at < count - 1) onMove(at + 1) }, Modifier.size(52.dp), tint = if (at < count - 1) Ink else Card)
}

@Composable
internal fun NameDialog(title: String, first: String, onClose: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(first) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = { OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") }, textStyle = TextStyle(fontSize = 22.sp, color = Ink)) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("CANCEL", onClose, Modifier.weight(1f), fontSize = 17.sp)
                BigButton("SAVE", { onSave(name.trim()) }, Modifier.weight(1f), color = Accent, enabled = name.isNotBlank())
            }
        },
    )
}
