package com.nexoworko.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.describe
import kotlinx.coroutines.delay

/** The start screen is plain and dark, without the picture the other pages have. */
val HomeBackground = Color(0xFF111315)
private val Line = Color(0xFF2C3238)
private val Chip = Color(0xFF59626C)

/** Which exercises on the start screen are open: what the switch says, except for the ones tapped since. */
data class Folding(val open: Boolean = true, val except: Set<String> = emptySet()) {
    fun isOpen(id: String) = (id in except) != open
    fun toggle(id: String) = copy(except = if (id in except) except - id else except + id)
}

/** "Minimize All" and "Expand All", with the last choice filled. */
@Composable
fun FoldSwitch(open: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, Line, RoundedCornerShape(12.dp)).background(Card).selectableGroup().padding(horizontal = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    for ((label, value) in listOf("Minimize All" to false, "Expand All" to true)) Box(
        Modifier.selectable(open == value, role = Role.RadioButton) { onChange(value) }.heightIn(min = 48.dp).padding(vertical = 8.dp), contentAlignment = Alignment.Center,
    ) {
        Text(
            label, Modifier.clip(RoundedCornerShape(9.dp)).background(if (open == value) Color(0xFF343A44) else Color.Transparent).padding(horizontal = 6.dp, vertical = 7.dp),
            fontSize = 12.sp, letterSpacing = 0.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, color = if (open == value) Ink else Muted, maxLines = 1,
        )
    }
}

/** The one big button of the start screen. While it listens it shows what it hears. */
@Composable
fun SayButton(ui: WorkoutUi, remark: String, onMic: () -> Unit) {
    val listening = ui.phase == VoicePhase.LISTENING
    val color by animateColorAsState(if (listening) Danger else if (ui.phase == VoicePhase.THINKING) Warm else Accent, label = "say")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(RoundedCornerShape(14.dp)).background(color).clickable(role = Role.Button, onClick = onMic).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(OnAccent), contentAlignment = Alignment.Center) {
            Icon(if (listening) Icons.Filled.GraphicEq else Icons.Outlined.Mic, null, Modifier.size(26.dp), tint = color)
        }
        Column(Modifier.weight(1f)) {
        Text(
            when (ui.phase) {
                VoicePhase.LISTENING -> ui.heard.ifEmpty { "Listening…" }
                VoicePhase.THINKING -> ui.heard.ifEmpty { "Thinking…" }
                VoicePhase.IDLE -> "Say what you did"
            },
            fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = OnAccent, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (remark.isNotEmpty() && ui.phase == VoicePhase.IDLE) Text(remark, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = OnAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The list of the session going on, which stays open for three hours after the last set: a card for each exercise, a line for each set. */
@Composable
fun SessionCards(vm: GymViewModel, data: GymData, folding: Folding, onToggle: (String) -> Unit, onSession: (Long) -> Unit, onLog: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(data) { while (true) { now = System.currentTimeMillis(); delay(20_000) } }
    val s = WorkoutLog.current(now, data.sessions) { data.setsBySession[it].orEmpty() }
    val groups = s?.let { data.setsBySession[it.id] }.orEmpty().groupBy { it.exerciseId }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("This session", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onLog).heightIn(min = 48.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Older sessions", fontSize = 16.sp, color = Muted)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
            }
        }
        if (groups.isEmpty()) Text("Nothing yet. What you say is saved right away.", fontSize = 17.sp, color = Muted)
        groups.forEach { (id, sets) ->
            ExerciseCard(vm, data, data.exerciseById[id], sets, folding.isOpen(id), { onToggle(id) }) { editing = id }
        }
    }
    val sets = groups[editing].orEmpty()
    if (sets.isNotEmpty() && s != null) SessionExerciseDialog(vm, data, sets, { editing = null }) { editing = null; onSession(s.id) }
}

@Composable
private fun ExerciseCard(vm: GymViewModel, data: GymData, e: Exercise?, sets: List<SetEntry>, open: Boolean, onToggle: () -> Unit, onEdit: () -> Unit) {
    val name = e?.name ?: "Unknown exercise"
    val kind = e?.kind ?: Kind.WEIGHT
    var change by remember { mutableStateOf<SetEntry?>(null) }
    var adding by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Card).border(1.dp, Line, shape)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) "Minimize" else "Expand", onClick = onToggle)
                .semantics { stateDescription = if (open) "Expanded" else "Minimized" }.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, Modifier.weight(1f), fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onEdit).padding(6.dp).border(1.dp, Line, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Edit, "Edit $name", Modifier.size(19.dp), tint = Muted) }
        }
        if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            var working = 0
            sets.forEachIndexed { i, s ->
                val title = if (s.warmup) "Warm-up" else "Set ${++working}"
                if (i > 0) HorizontalDivider(color = Line)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Change") { change = s }.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                        Text(setLine(title, s, kind), fontSize = 16.sp, lineHeight = 20.sp)
                    }
                    SetType.entries.forEach { t -> TypeChip(t, title, s.marks and t.bit != 0) { vm.markSets(listOf(s), t, it) } }
                }
            }
            val next = next(sets)
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1F252C)).clickable(role = Role.Button) { vm.addSet(next) }.padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, null, Modifier.size(20.dp), tint = Muted)
                Text("Add set (${setLine("", next, kind)})", Modifier.weight(1f).padding(start = 8.dp, top = 6.dp, bottom = 6.dp), fontSize = 16.sp, lineHeight = 20.sp)
                Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClickLabel = "Change it before adding") { adding = true }.heightIn(min = 48.dp).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.clip(RoundedCornerShape(9.dp)).background(Color(0xFF282E38)).border(1.dp, Color(0xFF3A414C), RoundedCornerShape(9.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) { Icon(Icons.Outlined.Edit, null, Modifier.size(17.dp), tint = Ink); Text("Edit", fontSize = 15.sp, fontWeight = FontWeight.Medium) }
                }
            }
        }
    }
    change?.let { s -> EditSetDialog(data, s, sets, { list, to -> vm.moveSets(list, to); change = null }, kind, { change = null }, { vm.deleteSet(s.id); change = null }) { vm.updateSet(it); change = null } }
    if (adding) EditSetDialog(data, next(sets), emptyList(), { _, _ -> }, kind, { adding = false }, null) { vm.addSet(it); adding = false }
}

/** The set one more would be: the last working set, done as a standard one. */
internal fun next(sets: List<SetEntry>): SetEntry = (sets.lastOrNull { !it.warmup } ?: sets.last()).copy(warmup = false, marks = 0)

/** "Set 1: 80 kg · 8 reps", weight first, with every number and its unit in the colour of its kind. It breaks only at the dot. */
internal fun setLine(title: String, s: SetEntry, kind: Kind): AnnotatedString = buildAnnotatedString {
    if (title.isNotEmpty()) append("${title.replace(' ', '\u00A0')}: ")
    parts(listOf(s), kind).filter { it.what != Value.SETS }.sortedByDescending { it.what == Value.WEIGHT }.forEachIndexed { i, p ->
        if (i > 0) withStyle(SpanStyle(color = Muted)) { append("\u00A0· ") }
        if (title.isEmpty()) append("${p.number}\u00A0${p.unit}")
        else withStyle(SpanStyle(color = p.what.color, fontWeight = FontWeight.SemiBold)) { append("${p.number}\u00A0${p.unit}") }
    }
}

/** Small to look at, but as tall as the line to hit. */
@Composable
private fun TypeChip(type: SetType, set: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier.toggleable(on, role = Role.Checkbox, onValueChange = onChange).semantics { contentDescription = "${type.label}, $set" }
            .height(48.dp).width(if (type == SetType.FAILURE) 38.dp else 47.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            type.chip, Modifier.clip(shape).background(if (on) Accent else Color.Transparent).border(1.dp, if (on) Accent else Chip, shape).padding(horizontal = 7.dp, vertical = 4.dp),
            fontSize = 13.sp, lineHeight = 16.sp, fontWeight = if (on) FontWeight.Black else FontWeight.Medium, color = if (on) OnAccent else Muted, maxLines = 1, softWrap = false,
        )
    }
}

/** Everything about one exercise in this session, and the way to the details of the session. */
@Composable
internal fun SessionExerciseDialog(vm: GymViewModel, data: GymData, sets: List<SetEntry>, onClose: () -> Unit, onSession: () -> Unit) {
    val e = data.exerciseById[sets.first().exerciseId]
    val kind = e?.kind ?: Kind.WEIGHT
    var change by remember { mutableStateOf<SetEntry?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(e?.name ?: "Unknown exercise", fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SetLines(vm, kind, sets, onEdit = { change = it })
                Spacer(Modifier.height(8.dp))
                Text("All sets", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Muted)
                SetTypes(sets.fold(SetType.ALL) { m, x -> m and x.marks }, Modifier.padding(top = 4.dp)) { type, on -> vm.markSets(sets, type, on) }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("SESSION DETAILS", onSession, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 17.sp, sub = "date, time, fasting and all exercises")
                BigButton("DONE", onClose, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp, color = Accent)
            }
        },
    )
    change?.let { s -> EditSetDialog(data, s, sets, { list, to -> vm.moveSets(list, to); change = null }, kind, { change = null }, { vm.deleteSet(s.id); change = null }) { vm.updateSet(it); change = null } }
}

/** Without talking: write a sentence, or tap one of the exercises done most, filled in with the last numbers. */
@Composable
fun ByHandDialog(data: GymData, onClose: () -> Unit, onWrite: () -> Unit, onPick: (String) -> Unit) {
    var searching by remember { mutableStateOf(false) }
    if (searching) { ExerciseDialog(data, "What did you do?", onClose = onClose) { onPick(it.id) }; return }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Add by hand", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("FIND EXERCISE", { searching = true }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp, icon = Icons.Filled.Search, color = Accent)
                BigButton("WRITE IT", onWrite, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp, icon = Icons.Filled.Keyboard, sub = "the same way as you would say it")
                val often = remember(data) { data.often(8) }
                if (often.isNotEmpty()) Text("Done most", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Muted, textAlign = TextAlign.Start)
                often.forEach { e -> BigButton(e.name, { onPick(e.id) }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, sub = data.setsByExercise[e.id].orEmpty().lastOrNull { !it.warmup }?.describe(e.kind)) }
            }
        },
        confirmButton = {},
    )
}
