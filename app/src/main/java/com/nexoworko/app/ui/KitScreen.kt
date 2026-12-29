package com.nexoworko.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Kit
import com.nexoworko.app.data.Load
import com.nexoworko.app.data.Settings
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WeightUnit
import com.nexoworko.app.data.trim
import kotlin.math.abs

/** What the user has to train with. Exercises, plans, weights and estimates follow it. */
@Composable
fun KitScreen(vm: GymViewModel, data: GymData, settings: Settings, onBack: () -> Unit) {
    var weighing by remember { mutableStateOf<Kit?>(null) }
    var choosing by remember { mutableStateOf<Equipment?>(null) }
    val kit = data.kit
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("My equipment", onBack)
        Text("Tick what you can use. A chair or a wall need not be listed.", fontSize = 17.sp, color = Muted)
        ToggleTile(
            "Use only this", settings.onlyMine, { on -> vm.changeSettings { it.copy(onlyMine = on) } }, Modifier.fillMaxWidth(),
            sub = if (settings.onlyMine) "${data.exercises.count(kit::has)} of ${data.exercises.size} exercises fit. Turn off at a gym" else "Off: everything is shown, as in a gym",
        )
        val lacking = data.week.sumOf { d -> d.list.count { i -> data.exerciseById[i.id]?.let(kit::has) == false } }
        if (lacking > 0) BigButton(
            "FIT MY WEEK TO THIS", vm::fitWeek, Modifier.fillMaxWidth(), icon = Icons.Filled.SwapHoriz, color = Accent, fontSize = 19.sp,
            sub = if (lacking == 1) "1 exercise needs something else" else "$lacking exercises need something else",
        )
        Kit.entries.groupBy { it.group }.forEach { (group, items) ->
            Heading(group)
            items.filter { it.pieces > 0 }.forEach { k ->
                ToggleTile(k.label, k in kit.owned, { vm.setKit(k, it) }, Modifier.fillMaxWidth(), sub = if (k in kit.owned) null else "with weights and how many")
                if (k in kit.owned) LoadList(vm, k, kit.owned.getValue(k)) { weighing = k }
            }
            items.filter { it.pieces == 0 }.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { k -> ToggleTile(k.label, k in kit.owned, { vm.setKit(k, it) }, Modifier.weight(1f), sub = if (k == Kit.BARBELL) Units.mass(settings.barWeight) else null) }
                    if (pair.size == 1) Column(Modifier.weight(1f)) { }
                }
            }
            if (group == Kit.DUMBBELLS.group) {
                Heading("Usual weights")
                Text("Suggested first when you add an exercise, or leave out the weight.", fontSize = 17.sp, color = Muted)
                Loads.equipment.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { q ->
                            val picked = kit.usual(q)
                            BigButton(
                                Loads.label(q), { choosing = q }, Modifier.weight(1f), fontSize = 18.sp,
                                sub = if (picked.isEmpty()) "tap to choose" else picked.joinToString(" · ") { Units.shown(it).trim() } + " " + Units.weight.label,
                            )
                        }
                    }
                }
            }
        }
    }
    weighing?.let { k -> LoadDialog(vm, k, kit.owned[k].orEmpty()) { weighing = null } }
    choosing?.let { q ->
        val picked = kit.usual(q)
        val owned = data.exercises.filter { it.equipment == q }.flatMap(kit::loose)
        // What was typed or is owned gets a button too.
        val all = (picked + owned + Loads.common(q)).sorted().fold(emptyList<Double>()) { l, w -> if (l.isNotEmpty() && w - l.last() < 0.05) l else l + w }
        WeightDialog(
            Loads.label(q), "Tap the ones you normally use, in ${Units.weight.label}." + if (q == Equipment.DUMBBELL) " Count one dumbbell, not the pair." else if (q == Equipment.BARBELL) " Count the bar too." else "",
            all, { w -> picked.any { abs(it - w) < 0.05 } }, { w -> vm.toggleUsual(q, picked.firstOrNull { abs(it - w) < 0.05 } ?: w) },
        ) { choosing = null }
    }
}

@Composable
private fun LoadList(vm: GymViewModel, k: Kit, loads: List<Load>, onAdd: () -> Unit) = Panel {
    if (loads.isEmpty()) Text(if (k == Kit.PLATES) "Add your plates, so the app knows what you can load." else "Add your weights, so the app only suggests those.", fontSize = 16.sp, color = Muted)
    loads.forEach { l ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Units.mass(l.kg), Modifier.weight(1f), fontSize = 21.sp, fontWeight = FontWeight.Black)
            IconTile(Icons.Filled.Remove, "One less of ${Units.mass(l.kg)}", { vm.setLoad(k, l.kg, l.count - 1) })
            Text("× ${l.count}", Modifier.padding(horizontal = 14.dp), fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Accent)
            IconTile(Icons.Filled.Add, "One more of ${Units.mass(l.kg)}", { vm.setLoad(k, l.kg, l.count + 1) })
        }
    }
    BigButton(if (loads.isEmpty()) "ADD WEIGHTS" else "MORE WEIGHTS", onAdd, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, icon = Icons.Filled.Add)
}

/** The usual weights as buttons, and a field for the others. */
private fun usual(k: Kit): List<Double> = (
    if (Units.weight == WeightUnit.LB) when (k) {
        Kit.PLATES -> listOf(2.5, 5.0, 10.0, 25.0, 35.0, 45.0)
        Kit.KETTLEBELLS -> listOf(10.0, 15.0, 20.0, 25.0, 35.0, 45.0, 55.0, 70.0)
        else -> listOf(3.0, 5.0, 8.0, 10.0, 12.0, 15.0, 20.0, 25.0, 30.0, 35.0, 40.0, 45.0, 50.0, 60.0)
    } else when (k) {
        Kit.PLATES -> listOf(0.5, 1.25, 2.5, 5.0, 10.0, 15.0, 20.0, 25.0)
        Kit.KETTLEBELLS -> listOf(4.0, 6.0, 8.0, 10.0, 12.0, 16.0, 20.0, 24.0, 28.0, 32.0)
        else -> listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0, 12.0, 14.0, 16.0, 18.0, 20.0, 22.0, 24.0, 26.0, 28.0, 30.0)
    }
).map(Units::kg)

@Composable
private fun LoadDialog(vm: GymViewModel, k: Kit, loads: List<Load>, onClose: () -> Unit) {
    fun find(kg: Double) = loads.firstOrNull { abs(it.kg - kg) < 0.01 }
    WeightDialog(
        k.label, "Tap the ones you have, in ${Units.weight.label}. Each tap adds ${if (k.pieces == 2) "a pair" else "one"}; change the number in the list." + if (k == Kit.DUMBBELLS) " For adjustable dumbbells, tap every weight they can be set to." else "",
        usual(k), { find(it) != null }, { kg -> find(kg).let { old -> vm.setLoad(k, old?.kg ?: kg, if (old == null) k.pieces else 0) } }, onClose,
    )
}

/** Weights to tap on and off, and a field for the others. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeightDialog(title: String, help: String, choices: List<Double>, isOn: (Double) -> Boolean, onTap: (Double) -> Unit, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val typed = text.trim().replace(',', '.').toDoubleOrNull()?.let(Units::kg)?.takeIf { it > 0 && it <= 400 }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(help, fontSize = 16.sp, color = Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { kg -> Choice(Units.shown(kg).trim(), isOn(kg)) { onTap(kg) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        text, { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(6) }, Modifier.weight(1f), singleLine = true, label = { Text("Other ${Units.weight.label}") },
                        textStyle = TextStyle(fontSize = 20.sp, color = Ink), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    BigButton("ADD", { typed?.let { if (!isOn(it)) onTap(it) }; text = "" }, height = 60.dp, fontSize = 17.sp, enabled = typed != null)
                }
            }
        },
        // A number that was typed but not added yet counts as well.
        confirmButton = { BigButton("DONE", { typed?.let { if (!isOn(it)) onTap(it) }; onClose() }, Modifier.fillMaxWidth(), color = Accent) },
    )
}

/** Common weights per kind of equipment, for choosing the usual ones and for suggestions. */
object Loads {
    val equipment = listOf(Equipment.DUMBBELL, Equipment.KETTLEBELL, Equipment.BARBELL, Equipment.MACHINE, Equipment.CABLE, Equipment.BODYWEIGHT)
    fun label(q: Equipment) = when (q) {
        Equipment.DUMBBELL -> "Dumbbells"
        Equipment.KETTLEBELL -> "Kettlebells"
        Equipment.MACHINE -> "Machines"
        Equipment.CABLE -> "Cables"
        Equipment.BODYWEIGHT -> "Added weight"
        else -> q.label
    }

    fun common(q: Equipment): List<Double> = (
        if (Units.weight == WeightUnit.LB) when (q) {
            Equipment.DUMBBELL -> listOf(5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 35.0, 40.0, 50.0, 60.0)
            Equipment.KETTLEBELL -> listOf(10.0, 15.0, 20.0, 25.0, 35.0, 45.0, 55.0, 70.0)
            Equipment.BARBELL -> listOf(45.0, 65.0, 95.0, 115.0, 135.0, 155.0, 185.0, 205.0, 225.0, 275.0, 315.0)
            Equipment.BODYWEIGHT -> listOf(2.5, 5.0, 10.0, 15.0, 20.0, 25.0, 35.0, 45.0)
            else -> listOf(10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 80.0, 100.0, 120.0, 150.0, 200.0)
        } else when (q) {
            Equipment.DUMBBELL -> listOf(2.0, 4.0, 6.0, 8.0, 10.0, 12.0, 14.0, 16.0, 20.0, 24.0, 30.0)
            Equipment.KETTLEBELL -> listOf(4.0, 8.0, 12.0, 16.0, 20.0, 24.0, 28.0, 32.0)
            Equipment.BARBELL -> listOf(20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0, 100.0, 120.0, 140.0)
            Equipment.BODYWEIGHT -> listOf(1.25, 2.5, 5.0, 7.5, 10.0, 15.0, 20.0, 25.0)
            else -> listOf(5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 80.0, 100.0)
        }
    ).map(Units::kg)
}
