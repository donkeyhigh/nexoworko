package com.nexoworko.app.ui

import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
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
    /** Whether there is something to close among the exercises [ids]. Without any, it is what the switch says. */
    fun anyOpen(ids: Collection<String>) = if (ids.isEmpty()) open else ids.any(::isOpen)
    fun toggle(id: String) = copy(except = if (id in except) except - id else except + id)
}

/** The list of the session going on, which stays open for three hours after the last set: a card for each exercise, a line for each set. */
@Composable
fun SessionCards(vm: GymViewModel, data: GymData, folding: Folding, onToggle: (String) -> Unit, onSession: (Long) -> Unit, onLog: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(data, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { now = System.currentTimeMillis(); delay(20_000) } } }
    val s = WorkoutLog.current(now, data.sessions) { data.setsBySession[it].orEmpty() }
    val groups = s?.let { data.setsBySession[it.id] }.orEmpty().groupBy { it.exerciseId }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (groups.isEmpty()) Text("Nothing yet. What you say is saved right away.", fontSize = 17.sp, color = Muted)
        groups.forEach { (id, sets) ->
            ExerciseCard(vm, data, data.exerciseById[id], sets, folding.isOpen(id), { onToggle(id) }) { editing = id }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onLog).heightIn(min = 52.dp).padding(start = 14.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Older sessions", Modifier.weight(1f), fontSize = 17.sp)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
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
        if (open) Column(Modifier.padding(end = 14.dp, bottom = 14.dp)) {
            val before = remember(data, sets.first().sessionId) { e?.let { data.lastTime(it, sets.first().sessionId) }.orEmpty() }
            if (before.isNotEmpty()) Text("Last time: ${before.replace(" · ", "\u00A0·\u00A0").replace(Regex("(\\d) (?=[a-z])"), "$1\u00A0")}", Modifier.padding(start = 14.dp, bottom = 4.dp), fontSize = 15.sp, lineHeight = 19.sp, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            var working = 0
            sets.forEachIndexed { i, s ->
                val title = if (s.warmup) "Warm-up" else "Set ${++working}"
                if (i > 0) HorizontalDivider(Modifier.padding(start = 14.dp), color = Line)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // As far from the set types as it gets, with a dead strip beside it.
                    Box(Modifier.size(44.dp, 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { vm.deleteSet(s.id) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, "Remove $title", Modifier.size(18.dp), tint = Muted)
                    }
                    Spacer(Modifier.width(8.dp))
                    SetText(title, if (s.warmup) "W" else "$working", s, kind, Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Change") { change = s }.heightIn(min = 48.dp))
                    SetType.entries.forEach { t -> TypeChip(t, title, s.marks and t.bit != 0) { vm.markSets(listOf(s), t, it) } }
                }
            }
            val next = next(sets)
            AddOrSame(name, setLine("", next, kind).text, { adding = true }) { vm.addSet(next) }
        }
    }
    change?.let { s -> EditSetDialog(data, s, sets, { list, to -> vm.moveSets(list, to); change = null }, kind, { change = null }, { vm.deleteSet(s.id); change = null }) { vm.updateSet(it); change = null } }
    if (adding) EditSetDialog(data, next(sets), emptyList(), { _, _ -> }, kind, { adding = false }, null) { vm.addSet(it); adding = false }
}

/** The numbers of a set on one line where they fit, if need be with only the [number] in front. Otherwise it breaks between the numbers, never inside one. */
@Composable
private fun SetText(title: String, number: String, s: SetEntry, kind: Kind, modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
    val measurer = rememberTextMeasurer()
    val room = constraints.maxWidth.toFloat()
    val long = setLine(title, s, kind)
    val density = LocalDensity.current
    fun width(text: String, px: Float) = with(density) { measurer.measure(text, TextStyle(fontSize = px.toSp(), fontWeight = FontWeight.SemiBold), softWrap = false).size.width * 1.02f }
    val big = with(density) { 16.sp.toPx() }
    val line = if (width(long.text, big) <= room) long else setLine(number, s, kind).takeIf { width(it.text, big) <= room } ?: setLine(number, s, kind, "\n")
    val size = with(density) { Fits.size(line.text, room, big, ::width).toSp() }
    Text(line, Modifier.semantics { contentDescription = long.text }, fontSize = size, lineHeight = size * 1.25f)
}

/** The last line of an open card: one more set with other numbers, or the last one once more right away. The numbers stay whole, however narrow it is. */
@Composable
private fun AddOrSame(exercise: String, numbers: String, onAdd: () -> Unit, onSame: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 14.dp, top = 6.dp)) {
    val measurer = rememberTextMeasurer()
    val room = (maxWidth - 8.dp) / 2 - 12.dp
    val size = with(LocalDensity.current) { Fits.size(numbers, room.toPx(), 15.sp.toPx()) { t, px -> measurer.measure(t, TextStyle(fontSize = px.toSp(), letterSpacing = 0.sp)).size.width * 1.02f }.toSp() }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val half = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1F252C))
        Row(half.clickable(role = Role.Button, onClickLabel = "Fill in the numbers", onClick = onAdd).semantics { contentDescription = "${Names.ADD}, $exercise" }.padding(6.dp), Arrangement.Center, Alignment.CenterVertically) {
            Icon(Icons.Filled.Add, null, Modifier.size(20.dp), tint = Muted)
            Text(Names.ADD, Modifier.padding(start = 6.dp), fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
        }
        Column(half.clickable(role = Role.Button, onClickLabel = "Log it once more", onClick = onSame).semantics { contentDescription = "${Names.SAME}, $exercise, $numbers" }.padding(6.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Repeat, null, Modifier.size(18.dp), tint = Muted)
                Text(Names.SAME, Modifier.padding(start = 6.dp), fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
            }
            Text(numbers, fontSize = size, lineHeight = size * 1.25f, letterSpacing = 0.sp, color = Muted, textAlign = TextAlign.Center)
        }
    }
}

/** The set one more would be: the last working set, done as a standard one. */
internal fun next(sets: List<SetEntry>): SetEntry = (sets.lastOrNull { !it.warmup } ?: sets.last()).copy(warmup = false, marks = 0)

/** "Set 1: 80 kg · 8 reps", weight first, with every number and its unit in the colour of its kind. It breaks only at the dot. */
/** [between] is what stands between the numbers: a dot, or a new line where they have little room. */
internal fun setLine(title: String, s: SetEntry, kind: Kind, between: String = "\u00A0· "): AnnotatedString = buildAnnotatedString {
    if (title.isNotEmpty()) append("${title.replace(' ', '\u00A0')}: ")
    parts(listOf(s), kind).filter { it.what != Value.SETS }.sortedByDescending { it.what == Value.WEIGHT }.forEachIndexed { i, p ->
        if (i > 0) withStyle(SpanStyle(color = Muted)) { append(between) }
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
            // The three stand beside the numbers, so they grow only as far as their boxes.
            fontSize = with(LocalDensity.current) { minOf(13.sp.toPx(), 13.5.dp.toPx()).toSp() }, lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (on) FontWeight.Black else FontWeight.Medium, color = if (on) OnAccent else Muted, maxLines = 1, softWrap = false,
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
                val often = remember(data) { data.shortcuts(maxOf(8, data.favourites.size)) }
                if (often.isNotEmpty()) Text(if (data.favourites.isEmpty()) "Done most" else "Favorites and done most", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Muted, textAlign = TextAlign.Start)
                often.forEach { e -> BigButton(data.starred(e), { onPick(e.id) }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, sub = data.setsByExercise[e.id].orEmpty().lastOrNull { !it.warmup }?.describe(e.kind)) }
            }
        },
        confirmButton = {},
    )
}
