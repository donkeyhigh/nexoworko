package com.nexoworko.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.BodyPart
import com.nexoworko.app.data.BuiltInPlans
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Injuries
import com.nexoworko.app.data.Injury
import com.nexoworko.app.data.Readings
import com.nexoworko.app.data.Risk
import com.nexoworko.app.data.toDate
import java.time.LocalDate

/** What hurts, which exercises that affects and what to do instead. */
@Composable
fun InjuriesScreen(vm: GymViewModel, data: GymData, ui: WorkoutUi, onBack: () -> Unit, onCoach: () -> Unit, onOpen: (Long) -> Unit, onSwap: (String, String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    // The exercises this person really does; without history, the ones in the built-in plans.
    val mine = remember(data, ui.plan, ui.exerciseId) {
        val since = System.currentTimeMillis() - 60L * 86_400_000
        val ids = listOfNotNull(ui.exerciseId) + ui.plan?.exerciseIds.orEmpty() + data.superset +
            data.sets.asReversed().filter { it.createdAt >= since }.map { it.exerciseId } + data.plans.filter { it.custom }.flatMap { it.exerciseIds }
        ids.ifEmpty { BuiltInPlans.all.flatMap { it.exerciseIds } }.distinct().mapNotNull(data.exerciseById::get)
    }
    val today = listOfNotNull(ui.exerciseId) + ui.plan?.exerciseIds.orEmpty()
    val swaps = mine.filter { data.risk(it) == Risk.AVOID }.sortedByDescending { it.id in today }
    val light = mine.filter { data.risk(it) == Risk.CAREFUL }
    val rest = data.exercises.filter { data.risk(it) == Risk.AVOID && it !in swaps }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Injuries", onBack)
        if (data.injuries.isEmpty()) Text("Nothing hurts. Say \"my left shoulder hurts\" during a workout, or add it here.", fontSize = 18.sp)
        data.injuries.forEach { i ->
            val notes = data.injuryNotes[i.id].orEmpty()
            Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Show how it goes") { onOpen(i.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(i.title, fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black, color = Warm)
                        Text("since ${i.createdAt.toDate().pretty().replaceFirst("Today", "today").replaceFirst("Yesterday", "yesterday")}", fontSize = 16.sp, color = Muted)
                        val last = notes.lastOrNull()
                        Text(if (last == null) "How much does it hurt? ›" else "Pain ${last.level} of 10" + Injuries.course(notes)?.let { ", ${course(it)}" }.orEmpty() + " ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (last == null) Cool else painColor(last.level))
                    }
                    BigButton("HEALED", { vm.heal(i, true) }, height = 64.dp, fontSize = 17.sp)
                }
            }
        }
        BigButton(if (data.injuries.isEmpty()) "SOMETHING HURTS" else "ADD ANOTHER", { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = if (data.injuries.isEmpty()) Accent else CardHigh)

        if (data.healed.isNotEmpty()) Heading("Healed")
        data.healed.forEach { i ->
            RowCard({ onOpen(i.id) }) {
                Column(Modifier.weight(1f)) {
                    Text(i.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${i.createdAt.toDate().pretty()} – ${i.healedAt!!.toDate().pretty()}", fontSize = 16.sp, color = Muted)
                }
                Text("✓", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Accent)
            }
        }

        if (data.injuries.isNotEmpty()) {
            BigButton("ASK THE COACH", { onCoach(); vm.askCoach("What can I do about my sore ${data.injuries.joinToString(" and ") { it.title.lowercase() }}?") }, Modifier.fillMaxWidth(), sub = "advice and gentle exercises")
            Text(
                "Rules of thumb, not a diagnosis. Stop if it hurts. See a doctor or physio about sharp pain, swelling, numbness, or pain that lasts.",
                fontSize = 16.sp, color = Muted,
            )
            if (swaps.isNotEmpty()) {
                Heading("Swap these")
                Text(if (data.active != null) "Tap one to use it in this workout." else "Tap one to read about it.", fontSize = 16.sp, color = Muted)
                swaps.forEach { e -> SwapCard(data, e, e.id in today) { onSwap(e.id, it) } }
            } else Text("None of your usual exercises need swapping.", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Accent)
            if (light.isNotEmpty()) {
                Heading("Go light on these")
                Panel { Text(light.joinToString(", ") { it.name }, fontSize = 18.sp) }
            }
            if (rest.isNotEmpty()) {
                Heading("Also avoid")
                Panel { Text(rest.joinToString(", ") { it.name }, fontSize = 16.sp, color = Muted) }
            }
        }
    }
    if (adding) InjuryDialog(null, { adding = false }) { part, side, _ -> adding = false; vm.addInjury(part, side) }
}

@Composable
private fun SwapCard(data: GymData, e: Exercise, today: Boolean, onPick: (String) -> Unit) = Panel {
    Text(e.name, fontSize = 21.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black, color = Danger)
    if (today) Text("in this workout", fontSize = 15.sp, color = Muted)
    data.alternatives(e).forEach { a ->
        BigButton(a.name, { onPick(a.id) }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp, sub = a.muscle.label + if (data.risk(a) == Risk.CAREFUL) " · go light" else "")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InjuryDialog(old: Injury?, onClose: () -> Unit, onAdd: (BodyPart, String, Long) -> Unit) {
    var part by remember { mutableStateOf(old?.bodyPart) }
    var side by remember { mutableStateOf(old?.side.orEmpty()) }
    var day by remember { mutableStateOf(old?.createdAt?.toDate() ?: LocalDate.now()) }
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("What hurts?", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("left", "right").forEach { s -> Choice(s.uppercase(), side == s, Modifier.weight(1f)) { side = if (side == s) "" else s } }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BodyPart.entries.forEach { p -> Choice(p.label, p == part) { part = p } }
                }
                if (old != null) BigButton("Since ${day.pretty()}", { picking = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.CalendarMonth, fontSize = 18.sp)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("CANCEL", onClose, Modifier.weight(1f), fontSize = 17.sp)
                BigButton("SAVE", { part?.let { onAdd(it, if (it.sided) side else "", if (day == old?.createdAt?.toDate()) old.createdAt else Readings.time(day, System.currentTimeMillis())) } }, Modifier.weight(1f), color = Accent, enabled = part != null)
            }
        },
    )
    if (picking) PickDay(day, { picking = false }) { day = it; picking = false }
}

/** Asked right after something is noted. The injury is saved whatever the answer is. */
@Composable
fun SoreQuestion(where: String, listening: Boolean, onMic: () -> Unit, onAnswer: (Boolean?) -> Unit) = AlertDialog(
    onDismissRequest = { onAnswer(null) },
    title = { Text("Your $where hurts", fontSize = 24.sp, fontWeight = FontWeight.Black) },
    text = { Text("It is noted. Do you want help to get better, or just avoid exercises that load it?", fontSize = 18.sp) },
    confirmButton = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton("HELP ME GET BETTER", { onAnswer(true) }, Modifier.fillMaxWidth(), color = Accent, fontSize = 19.sp, sub = "asks the AI coach")
            BigButton("JUST AVOID IT", { onAnswer(false) }, Modifier.fillMaxWidth(), color = Accent, fontSize = 19.sp, sub = "swaps exercises in your plan")
            BigButton(if (listening) "LISTENING…" else "ANSWER BY VOICE", onMic, Modifier.fillMaxWidth(), icon = Icons.Filled.Mic, fontSize = 17.sp)
        }
    },
)
