package com.nexoworko.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.InjuryNote
import com.nexoworko.app.data.Readings
import com.nexoworko.app.data.toDate

internal fun painColor(level: Int): Color = when { level <= 2 -> Accent; level <= 5 -> Warm; else -> Danger }
internal fun course(change: Int): String = when { change < 0 -> "getting better"; change > 0 -> "getting worse"; else -> "about the same" }

/** One injury over time: how much it hurts, what was noted, and when it healed. */
@Composable
fun InjuryScreen(vm: GymViewModel, data: GymData, id: Long, onBack: () -> Unit) {
    val i = (data.injuries + data.healed).firstOrNull { it.id == id } ?: return
    val notes = data.injuryNotes[id].orEmpty()
    var noting by remember { mutableStateOf<InjuryNote?>(null) }
    var changing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val days = (((i.healedAt ?: now) - i.createdAt) / (24 * Fasting.HOUR)).toInt() + 1
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title(i.title, onBack) { IconTile(Icons.Filled.Edit, "Change what and when", { changing = true }) }
        Panel {
            if (i.healedAt != null) Text("✓ Healed ${i.healedAt.toDate().pretty()}", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Accent)
            Row {
                notes.lastOrNull()?.let { Stat("${it.level} of 10", "pain, ${it.createdAt.toDate().pretty()}", Modifier.weight(1.3f), painColor(it.level)) }
                if (notes.size > 1) Stat("${notes.maxOf { it.level }}", "worst", Modifier.weight(0.7f))
                Stat("$days", if (days == 1) "day" else "days", Modifier.weight(0.7f))
            }
            Injuries.course(notes)?.let { Text(course(it).replaceFirstChar(Char::uppercase), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (it < 0) Accent else if (it > 0) Warm else Muted) }
            Text("Since ${i.createdAt.toDate().pretty()}", fontSize = 16.sp, color = Muted)
            data.exerciseById[i.exerciseId]?.let { Text("Noted during ${it.name}", fontSize = 16.sp, color = Muted) }
        }
        if (i.healedAt == null) BigButton("HOW IS IT TODAY?", { noting = InjuryNote(0, id, notes.lastOrNull()?.level ?: 5, "", now) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent, sub = "write down how much it hurts")
        // One point a day, the last one.
        val line = notes.groupBy { it.createdAt.toDate() }.map { (d, l) -> d to l.last().level.toDouble() }
        if (line.size > 1) Panel {
            Text("Pain from 0 to 10", fontSize = 16.sp, color = Muted)
            LineChart(line, range = 0.0..10.0)
        }
        if (i.healedAt == null) BigButton("IT HAS HEALED", { vm.heal(i, true) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, sub = "the history stays")
        else BigButton("IT HURTS AGAIN", { vm.heal(i, false) }, Modifier.fillMaxWidth(), sub = "opens this one again")
        if (notes.isNotEmpty()) Heading("History")
        notes.asReversed().forEach { n ->
            RowCard({ noting = n }) {
                Text("${n.level}", Modifier.padding(end = 16.dp), fontSize = 26.sp, fontWeight = FontWeight.Black, color = painColor(n.level))
                Column(Modifier.weight(1f)) {
                    Text(n.createdAt.toDate().pretty(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (n.text.isNotEmpty()) Text(n.text, fontSize = 16.sp, color = Muted)
                }
                Icon(Icons.Filled.Edit, "Edit", tint = Muted)
            }
        }
        BigButton("DELETE", { deleting = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Delete, color = Card, contentColor = Danger, fontSize = 18.sp)
    }
    noting?.let { n -> PainDialog(n, { noting = null }, { vm.deleteInjuryNote(n.id); noting = null }) { vm.saveInjuryNote(it); noting = null } }
    if (changing) InjuryDialog(i, { changing = false }) { part, side, at -> changing = false; vm.changeInjury(i.copy(part = part.name, side = side, createdAt = at)) }
    if (deleting) Confirm("Delete ${i.title.lowercase()}?", "Everything noted about it goes too. Choose \"It has healed\" to keep the history.", "DELETE", onNo = { deleting = false }) { deleting = false; onBack(); vm.deleteInjury(i.id) }
}

@Composable
private fun PainDialog(n: InjuryNote, onClose: () -> Unit, onDelete: () -> Unit, onSave: (InjuryNote) -> Unit) {
    var level by remember { mutableIntStateOf(n.level) }
    var text by remember { mutableStateOf(n.text) }
    var day by remember { mutableStateOf(n.createdAt.toDate()) }
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("How much does it hurt?", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                (0..10).chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { l -> BigButton("$l", { level = l }, Modifier.weight(1f), height = 60.dp, color = if (l == level) painColor(l) else CardHigh) }
                        if (row.size < 4) Text("", Modifier.weight((4 - row.size).toFloat()))
                    }
                }
                Text("0 is no pain, 10 is the worst there is", fontSize = 16.sp, color = Muted)
                OutlinedTextField(text, { text = it.take(200) }, Modifier.fillMaxWidth(), label = { Text("Note, if you like") }, textStyle = TextStyle(fontSize = 18.sp, color = Ink))
                BigButton(day.pretty(), { picking = true }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 18.sp, icon = Icons.Filled.CalendarMonth)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (n.id != 0L) BigButton("DELETE", onDelete, Modifier.weight(1f), fontSize = 17.sp, contentColor = Danger)
                else BigButton("CANCEL", onClose, Modifier.weight(1f), fontSize = 17.sp)
                BigButton("SAVE", { onSave(n.copy(level = level, text = text.trim(), createdAt = if (day == n.createdAt.toDate()) n.createdAt else Readings.time(day, System.currentTimeMillis()))) }, Modifier.weight(1f), color = Accent)
            }
        },
    )
    if (picking) PickDay(day, { picking = false }) { day = it; picking = false }
}
