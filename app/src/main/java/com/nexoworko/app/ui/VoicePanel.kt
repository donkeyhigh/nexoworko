package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Target
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.full
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.Need
import kotlinx.coroutines.delay

/** Logs by voice on top of the home screen: the microphone, what is missing, and what was logged with a way to correct it. */
@Composable
fun VoicePanel(vm: GymViewModel, undoing: Boolean, onMic: () -> Unit, onApp: () -> Unit, onClose: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var writing by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val before = remember { ui.batches.flatten().toSet() }
    val ids = ui.batches.lastOrNull { b -> b.any { it !in before } }.orEmpty()
    val logged = data.sets.filter { it.id in ids }

    // Only somebody who asks for a page of the app gets it. What merely has more to show there offers a button.
    val asksForPage = ui.open != null && ui.open != Target.COACH
    LaunchedEffect(asksForPage) { if (asksForPage) onApp() }
    val more = ui.open == Target.COACH || ui.how != null || ui.showInjuries
    // Nothing left to do: gone by itself, unless somebody is changing something.
    val finished = !undoing && logged.isNotEmpty() && ui.phase == VoicePhase.IDLE && ui.draft == null && ui.pep == null && ui.celebration == null && ui.sore == null && ui.confirm == null && !more && !writing && !touched
    LaunchedEffect(finished, ids) { if (finished) { delay(7000); onClose() } }

    Box(
        Modifier.fillMaxSize().background(Color(0x99000000)).clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close", onClick = onClose).safeDrawingPadding().padding(12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Card)
                .pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); touched = true } } }
                .pointerInput(Unit) { detectTapGestures { } }.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (undoing) "Undo" else "Log by voice", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Black)
                IconTile(Icons.AutoMirrored.Filled.OpenInNew, "Open the app", onApp)
                IconTile(Icons.Filled.Close, "Close", onClose)
            }
            if (undoing) { UndoLast(vm, data, onClose); return@Column }
            if (logged.isNotEmpty()) Logged(vm, data, logged)
            val draft = ui.draft
            if (draft != null) Question(vm, data, draft, ui, { writing = true }, Modifier.fillMaxWidth().height(250.dp))
            // Teaching new words needs the app, where the words are kept meanwhile.
            else Feedback(ui, { onApp() }, onApp, { writing = true }, {}, null, hint = "\"Leg press ${Units.example} 2 sets\"", chatty = settings.persona.chatty)
            if (more) BigButton("SEE IT IN THE APP", onApp, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp, icon = Icons.AutoMirrored.Filled.OpenInNew)
            MicButton(ui, onMic, Modifier.fillMaxWidth().height(if (logged.isEmpty()) 172.dp else 150.dp), idle = if (logged.isEmpty()) "LOG WHAT YOU DID" else "LOG MORE", small = "")
            if (logged.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("UNDO", vm::undo, Modifier.weight(1f), height = 64.dp, fontSize = 18.sp, icon = Icons.AutoMirrored.Filled.Undo)
                BigButton("DONE", onClose, Modifier.weight(1f), height = 64.dp, fontSize = 18.sp, icon = Icons.Filled.Check, color = Accent)
            }
        }
    }
    val asked = ui.draft?.let { it.missing(data.exerciseById[it.exerciseId]) }
    if (writing && asked != null && asked != Need.EXERCISE) NumberDialog(data, ui.draft!!, asked, { writing = false }) { writing = false; vm.fill(it) }
    else if (writing) WriteDialog(ui, { writing = false }) { text, instead -> writing = false; vm.write(text, instead) }
    ui.sore?.let { SoreQuestion(it, ui.phase == VoicePhase.LISTENING, vm::listenSore, vm::answerSore) }
    ui.confirm?.let { c ->
        if (c == Command.Finish) Confirm("Finish workout?", "Your own command asked for this.", "FINISH", danger = false, onNo = { vm.answerConfirm(false) }) { vm.answerConfirm(true) }
        else Confirm("Undo the last set?", "It is removed from the log.", "UNDO", onNo = { vm.answerConfirm(false) }) { vm.answerConfirm(true) }
    }
    ui.pep?.let { PepCard(it, ui, onMic) { vm.closePep(); vm.hush() } }
    ui.celebration?.let { CelebrationOverlay(it, vm::dismissCelebration) }
}

/** What was logged just now. Every number can be tapped, in case it was heard wrong. */
@Composable
private fun Logged(vm: GymViewModel, data: GymData, sets: List<SetEntry>) = Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
    sets.groupBy { it.exerciseId }.forEach { (id, list) ->
        val e = data.exerciseById[id]
        val common = list.fold(SetType.ALL) { m, x -> m and x.marks }
        Text(e?.name ?: "Unknown exercise", fontSize = 25.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black)
        SetLines(vm, e?.kind ?: Kind.WEIGHT, list, known = common)
        SetTypes(common, Modifier.padding(top = 4.dp, bottom = 10.dp)) { type, on -> vm.markSets(list, type, on) }
    }
}

/** A stray tap on the home screen must not remove anything, so this asks first. */
@Composable
private fun UndoLast(vm: GymViewModel, data: GymData, onClose: () -> Unit) {
    var last by remember { mutableStateOf<List<SetEntry>?>(null) }
    LaunchedEffect(Unit) { last = vm.undoable() }
    val sets = last ?: return
    val e = data.exerciseById[sets.lastOrNull()?.exerciseId]
    if (sets.isEmpty() || e == null) Text("Nothing was logged lately.", fontSize = 18.sp)
    else {
        Text(e.name, fontSize = 25.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black)
        Text((if (sets.size > 1) "${sets.size} sets, the last one " else "") + sets.last().full(e.kind), fontSize = 18.sp, color = Muted)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton(if (sets.isEmpty()) "CLOSE" else "KEEP", onClose, Modifier.weight(1f))
        if (sets.isNotEmpty()) BigButton("UNDO", { vm.undo(); onClose() }, Modifier.weight(1f), icon = Icons.AutoMirrored.Filled.Undo, color = Accent)
    }
}
