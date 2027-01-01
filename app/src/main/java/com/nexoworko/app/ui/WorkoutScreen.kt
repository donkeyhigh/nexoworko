package com.nexoworko.app.ui

import com.nexoworko.app.data.capital
import androidx.compose.ui.platform.LocalDensity
import com.nexoworko.app.data.WeightUnit
import com.nexoworko.app.data.Units
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.nexoworko.app.voice.Command
import androidx.compose.material.icons.automirrored.filled.Backspace
import com.nexoworko.app.voice.CommandParser
import com.nexoworko.app.voice.Examples
import com.nexoworko.app.voice.Need
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.HowTos
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Kit
import com.nexoworko.app.data.MyKit
import com.nexoworko.app.data.Risk
import com.nexoworko.app.data.Settings
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.formatSeconds
import com.nexoworko.app.data.signed
import com.nexoworko.app.data.trim
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WorkoutScreen(vm: GymViewModel, data: GymData, ui: WorkoutUi, settings: Settings, onPick: () -> Unit, onSuperset: () -> Unit, onInjuries: () -> Unit, onHow: (String) -> Unit, onTeach: (String) -> Unit, onGuide: () -> Unit, onMic: () -> Unit, onSession: (Long) -> Unit, onFinish: () -> Unit) {
    var writing by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    val session = data.active
    val exercise = ui.exerciseId?.let { data.exerciseById[it] }
    val buttons = ui.buttons && exercise != null

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ui.restEndsAt != null) RestBar(ui, vm, data, exercise)
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // The time, fasting and every set to correct are in there.
            val count = session?.let { data.setsBySession[it.id] }.orEmpty().size
            BigButton("LOG", { session?.let { onSession(it.id) } }, Modifier.weight(1f), icon = Icons.Filled.Edit, height = 64.dp, fontSize = 18.sp, sub = if (count == 1) "1 set" else "$count sets")
            BigButton("FINISH", { finishing = true }, Modifier.weight(1f), icon = Icons.Filled.Flag, height = 64.dp, fontSize = 18.sp)
        }

        // An answer too long for its row covers the exercise card until it is tapped, so the buttons stay put.
        var long by remember(ui.message, ui.teach) { mutableStateOf(false) }
        var open by remember(ui.message, ui.teach) { mutableStateOf(true) }
        Box {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExerciseCard(vm, data, exercise, onPick, onInjuries, onHow) { if (data.superset.isEmpty()) onSuperset() else vm.endSuperset() }
                Feedback(ui, onTeach, onGuide, { writing = true }, { long = true }, if (long) ({ open = true }) else null, chatty = settings.persona.chatty)
            }
            val draft = ui.draft
            if (draft != null) Question(vm, data, draft, ui, { writing = true }, Modifier.matchParentSize())
            else if (long && open && ui.phase == VoicePhase.IDLE) LongAnswer(ui, onTeach, { writing = true }, Modifier.matchParentSize()) { open = false }
        }

        if (exercise != null) SetTypes(ui.marks[exercise.id] ?: 0, onChange = vm::markNext)
        if (buttons) {
            Steppers(vm, data.kit, ui, exercise, settings, Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(
                    if (ui.warmup) "✓ WARM\nUP" else "WARM\nUP?", vm::toggleWarmup, Modifier.weight(1f), height = 96.dp, fontSize = 17.sp,
                    color = if (ui.warmup) Warm else CardHigh,
                )
                BigButton("SET DONE", vm::logFromButtons, Modifier.weight(2f), icon = Icons.Filled.Check, color = Accent, height = 96.dp, fontSize = 24.sp)
            }
        } else {
            val same = exercise?.let { data.sameAsLast(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(
                    Names.SAME, vm::logSame, Modifier.weight(1.5f), icon = Icons.Filled.Repeat, height = 84.dp, fontSize = 22.sp,
                    sub = same?.describe(exercise.kind) ?: "nothing yet", enabled = same != null,
                )
                BigButton("UNDO", vm::undo, Modifier.weight(1f), icon = Icons.AutoMirrored.Filled.Undo, height = 84.dp, fontSize = 18.sp)
            }
            MicButton(ui, onMic, Modifier.weight(1f).fillMaxWidth())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val b = Modifier.weight(1f)
            if (buttons) {
                BigButton("VOICE", { vm.setButtons(false) }, b, icon = Icons.Filled.Mic, height = 72.dp, fontSize = 15.sp, stacked = true)
                BigButton("UNDO", vm::undo, b, icon = Icons.AutoMirrored.Filled.Undo, height = 72.dp, fontSize = 15.sp, stacked = true)
            } else {
                BigButton("BUTTONS", { vm.setButtons(true); if (exercise == null) onPick() }, b, icon = Icons.Filled.TouchApp, height = 72.dp, fontSize = 16.sp)
            }
            if (ui.plan != null) BigButton("NEXT", vm::nextExercise, b, icon = Icons.Filled.SkipNext, height = 72.dp, fontSize = if (buttons) 15.sp else 17.sp, stacked = buttons)
            else BigButton(if (data.todos.isEmpty()) "EXERCISES" else "LIST ${data.todos.count(data::isDone)}/${data.todos.size}", onPick, b, icon = Icons.AutoMirrored.Filled.List, height = 72.dp, fontSize = if (buttons) 14.sp else 16.sp, stacked = buttons)
        }
    }

    val asked = ui.draft?.let { it.missing(data.exerciseById[it.exerciseId]) }
    if (writing && asked != null && asked != Need.EXERCISE) NumberDialog(data, ui.draft, asked, { writing = false }) { writing = false; vm.fill(it) }
    else if (writing) WriteDialog(ui, { writing = false }) { text, instead -> writing = false; vm.write(text, instead) }
    if (finishing) {
        val sets = session?.let { data.setsBySession[it.id] }.orEmpty()
        Confirm(
            "Finish workout?",
            (if (sets.isEmpty()) "Nothing is logged, so this session will not be saved."
            else "${sets.size} sets · ${sets.distinctBy { it.exerciseId }.size.let { if (it == 1) "1 exercise" else "$it exercises" }} · ${Units.total(data.volume(sets))} lifted") + data.todos.count { !data.isDone(it) }.let { if (it == 0) "" else "\n\n$it on your list ${if (it == 1) "is" else "are"} not done and will wait for next time." },
            "FINISH", danger = false, onNo = { finishing = false },
        ) { finishing = false; vm.finishWorkout(); onFinish() }
    }
}

@Composable
private fun ExerciseCard(vm: GymViewModel, data: GymData, exercise: Exercise?, onPick: () -> Unit, onInjuries: () -> Unit, onHow: (String) -> Unit, onSuperset: () -> Unit) = Box {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Frost).heightIn(min = 158.dp)
            .clickable(role = Role.Button, onClickLabel = "Change exercise", onClick = onPick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        if (exercise == null) {
            Text("Tap to pick an exercise", fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text("Or just say it: \"bench press ${Units.example}\"", fontSize = 17.sp, color = Muted)
            return@Column
        }
        val warning = data.warning(exercise)
        val beside = Modifier.padding(end = 62.dp)
        val listed = data.todo(exercise.id)
        // Room for the check mark beside the question mark.
        val low = if (listed != null) Modifier.padding(end = 138.dp) else beside
        data.partner(exercise.id)?.let { Text("Superset with ${it.name}", beside, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Cool, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        val history = remember(data, exercise.id) { data.history(exercise) }
        val today = history.firstOrNull { it.sessionId == data.active?.id }
        val before = history.firstOrNull { it.sessionId != data.active?.id }
        Text(exercise.name, beside, fontSize = 27.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val last = before?.sets?.filter { !it.warmup }
        Text(if (last.isNullOrEmpty()) AnnotatedString("First time") else AnnotatedString("Last: ") + colored(last, exercise.kind), beside, fontSize = 17.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (today != null) {
            Text(
                AnnotatedString("Today: ") + colored(today.sets.takeLast(4), exercise.kind),
                low, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            // At most five lines, so the buttons below stay where they are.
            if (before != null && today.best != null && warning == null) {
                val d = Stats.delta(today, before)
                val main = if (exercise.kind == Kind.TIMED || exercise.kind == Kind.CARDIO) d.seconds.toDouble() to "${d.seconds.toDouble().signed()} sec"
                else d.weight to "${Units.massChange(d.weight)}   ${d.reps.toDouble().signed()} reps"
                Text("Vs last: ${main.second}", low, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = deltaColor(if (main.first != 0.0) main.first else d.reps.toDouble()))
            }
        } else {
            val step = Stats.suggestWeight(before, exercise)
            // With known weights it is the next one there is.
            val top = before?.sets?.filter { !it.warmup }?.maxOfOrNull { it.weightKg } ?: 0.0
            val known = data.kit.weights(exercise) != null
            val heavier = if (step != null && known) data.kit.next(exercise, top, true) else step
            if (step != null && heavier == null) Text("Heaviest you have. Add reps", low, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Accent, maxLines = 1)
            val lighter = if (step == null) Stats.lighterWeight(history, exercise)?.let { data.kit.fit(exercise, it) }?.takeIf { it < top } else null
            if (heavier != null) Text("Ready for ${Units.mass(heavier)}", low, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Accent)
            if (lighter != null) Text("Stuck? Go lighter today: ${Units.mass(lighter)}", low, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val target = data.target(exercise.id)?.takeIf { data.superset.isEmpty() }
        if (listed != null) {
            val done = data.isDone(listed)
            Text(
                if (done) "✓ ${listed.describe(exercise.kind)}" else "${listed.count(data.setsByExercise[exercise.id].orEmpty())} of ${listed.describe(exercise.kind)}".takeIf { exercise.kind != Kind.CARDIO } ?: listed.describe(exercise.kind),
                low, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (done) Accent else Cool, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        } else if (target != null) {
            val (day, item) = target
            Text("Plan ${item.describe()} · ${item.done(data.daySets(day))} of ${item.sets} done", beside, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val goal = data.goals[exercise.id]
        if (goal != null && target == null && listed == null && warning == null && data.superset.isEmpty()) {
            val sets = data.setsByExercise[exercise.id].orEmpty()
            Text("Goal ${goal.describe()} · ${goal.left(sets)}", beside, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (warning != null) {
            val hurt = data.risk(exercise) != Risk.OK
            Text(if (hurt) "⚠ $warning ›" else "⚠ $warning", low.fillMaxWidth().clickable(enabled = hurt, onClickLabel = "Show injuries", onClick = onInjuries).padding(vertical = 4.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Warm, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (exercise != null) {
        val on = data.superset.isNotEmpty()
        IconTile(if (on) Icons.Filled.LinkOff else Icons.Filled.Link, if (on) "End superset" else "Superset with another exercise", onSuperset, Modifier.align(Alignment.TopEnd).padding(6.dp), color = if (on) Cool else CardHigh, tint = if (on) OnAccent else Ink)
        if (exercise.id in HowTos.all) IconTile(Icons.Filled.QuestionMark, "How to do ${exercise.name}", { onHow(exercise.id) }, Modifier.align(Alignment.TopEnd).padding(top = 76.dp, end = 6.dp))
        data.todo(exercise.id)?.let { TodoCheck(vm, data, it, exercise, Modifier.align(Alignment.TopEnd).padding(top = 76.dp, end = if (exercise.id in HowTos.all) 76.dp else 6.dp)) }
    }
}

/** Asks for what was left out. It covers the exercise card, so the buttons below stay put. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Question(vm: GymViewModel, data: GymData, draft: Command.Draft, ui: WorkoutUi, onWrite: () -> Unit, modifier: Modifier) = Column(
    // Takes the taps, or they would reach the buttons of the card behind it.
    modifier.clip(RoundedCornerShape(22.dp)).background(Card).pointerInput(Unit) { detectTapGestures { } }.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    var picking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(data.question(draft), fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // While it listens, show what it hears. A misheard answer is asked for again.
            val heard = if (ui.phase == VoicePhase.LISTENING) ui.heard.ifEmpty { "Listening…" } else if (ui.problem) ui.message else data.known(draft)
            if (heard.isNotEmpty()) Text(heard, fontSize = 15.sp, color = if (ui.problem) Warm else Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconTile(Icons.Filled.Keyboard, "Write the answer", onWrite)
        IconTile(Icons.Filled.Close, "Never mind", vm::dropDraft)
    }
    FlowRow(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        data.hints(draft).forEach { (label, filled) -> BigButton(label, { vm.fill(filled) }, height = 64.dp, fontSize = 18.sp, color = CardHigh) }
        if (draft.missing(data.exerciseById[draft.exerciseId]) == Need.EXERCISE) BigButton("OTHER…", { picking = true }, height = 64.dp, fontSize = 18.sp, color = Accent)
    }
    if (picking) ExerciseDialog(data, "Which exercise was it?", onClose = { picking = false }) { picking = false; vm.fill(draft.copy(exerciseId = it.id)) }
}

/** For when talking does not work: write it, or correct what was heard. */
@Composable
internal fun WriteDialog(ui: WorkoutUi, onClose: () -> Unit, onSend: (String, Boolean) -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue()) }
    var fixing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val send = { if (text.text.isNotBlank()) onSend(text.text, fixing) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (fixing) "Correct it" else "Write it", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth().focusRequester(focus), textStyle = TextStyle(fontSize = 20.sp, color = Ink), maxLines = 4,
                    placeholder = { Text("Bench press ${Units.example}", fontSize = 18.sp, color = Muted) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }),
                )
                if (ui.said.isNotEmpty() && !fixing) {
                    Text("Last: \"${ui.said}\"", fontSize = 17.sp, color = Muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    BigButton("CORRECT THAT", { fixing = true; text = TextFieldValue(ui.said, TextRange(ui.said.length)) }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
                }
                if (fixing && ui.saidSets.isNotEmpty()) Text(if (ui.saidSets.size == 1) "The set it logged is replaced." else "The ${ui.saidSets.size} sets it logged are replaced.", fontSize = 17.sp, color = Cool)
            }
        },
        confirmButton = { BigButton("SEND", { send() }, Modifier.fillMaxWidth(), color = Accent, enabled = text.text.isNotBlank()) },
    )
}

/** Large keys like those for a PIN, for questions that only a number can answer. */
@Composable
internal fun NumberDialog(data: GymData, draft: Command.Draft, need: Need, onClose: () -> Unit, onDone: (Command.Draft) -> Unit) {
    var text by remember { mutableStateOf("") }
    val cardio = data.exerciseById[draft.exerciseId]?.kind == Kind.CARDIO
    val n = text.toDoubleOrNull()
    val filled = when (need) {
        Need.WEIGHT -> n?.let(Units::kg)?.takeIf { it > 0 && it <= CommandParser.MAX_KG }?.let { draft.copy(weightKg = it) }
        Need.REPS -> n?.toInt()?.takeIf { it in 1..CommandParser.MAX_REPS.toInt() }?.let { draft.copy(reps = it) }
        else -> n?.let { it * if (cardio) 60 else 1 }?.toInt()?.takeIf { it in 1..86_400 }?.let { draft.copy(seconds = it) }
    }
    val unit = when (need) { Need.WEIGHT -> Units.weight.label; Need.REPS -> "reps"; else -> if (cardio) "minutes" else "seconds" }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(data.question(draft), fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${text.ifEmpty { "–" }} $unit", Modifier.fillMaxWidth(), fontSize = 34.sp, fontWeight = FontWeight.Black, color = if (text.isEmpty() || filled != null) Ink else Warm, textAlign = TextAlign.Center)
                listOf("123", "456", "789", if (need == Need.WEIGHT) ".0<" else " 0<").forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            when (k) {
                                ' ' -> Box(Modifier.weight(1f))
                                '<' -> IconTile(Icons.AutoMirrored.Filled.Backspace, "Delete", { text = text.dropLast(1) }, Modifier.weight(1f))
                                else -> BigButton("$k", { if (text.length < 5 && !(k == '.' && ('.' in text || text.isEmpty()))) text += k }, Modifier.weight(1f), height = 64.dp, fontSize = 26.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { BigButton("OK", { filled?.let(onDone) }, Modifier.fillMaxWidth(), color = Accent, enabled = filled != null) },
    )
}

@Composable
private fun LongAnswer(ui: WorkoutUi, onTeach: (String) -> Unit, onWrite: () -> Unit, modifier: Modifier, onClose: () -> Unit) = Column(
    modifier.clip(RoundedCornerShape(22.dp)).background(Card).clickable(onClickLabel = "Close", onClick = onClose).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val base = LocalTextStyle.current
        // The largest letters that show every word. Scrolls only if even the smallest are too large.
        val style = remember(ui.message, constraints, base) {
            val styles = (20 downTo 14).map { base.copy(fontSize = it.sp, lineHeight = (it * 1.22f).sp, fontWeight = FontWeight.Bold) }
            styles.firstOrNull { measurer.measure(ui.message, it, constraints = Constraints(maxWidth = constraints.maxWidth)).size.height <= constraints.maxHeight } ?: styles.last()
        }
        Text(ui.message, Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), style = style, color = if (ui.problem) Warm else Ink)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Tap to close", Modifier.weight(1f), fontSize = 15.sp, color = Muted)
        ui.teach?.let { BigButton("TEACH THIS", { onTeach(it) }, height = 64.dp, fontSize = 16.sp, color = Accent) }
        IconTile(Icons.Filled.Keyboard, "Write instead", onWrite, Modifier.padding(start = 8.dp))
    }
}

@Composable
internal fun Feedback(ui: WorkoutUi, onTeach: (String) -> Unit, onGuide: () -> Unit, onWrite: () -> Unit, onTooLong: () -> Unit, onOpen: (() -> Unit)?, hint: String = "Say \"${Units.example}\" · more ›", chatty: Boolean = false) {
    val text = when (ui.phase) {
        VoicePhase.LISTENING -> ui.heard.ifEmpty { ui.message.ifEmpty { "Listening…" } }
        VoicePhase.THINKING -> ui.heard
        VoicePhase.IDLE -> ui.message.ifEmpty { hint }
    }
    val teach = ui.teach.takeIf { ui.phase == VoicePhase.IDLE }
    val hinting = ui.phase == VoicePhase.IDLE && ui.message.isEmpty()
    val examples = remember { Examples.log() }
    val waiting = ui.phase == VoicePhase.LISTENING && ui.heard.isEmpty() && ui.message.isEmpty()
    // Fixed height: the buttons below must never move under a finger.
    Row(
        Modifier.fillMaxWidth().height(if (chatty) 92.dp else 64.dp)
            .then(if (hinting) Modifier.clickable(role = Role.Button, onClickLabel = "What can I say?", onClick = onGuide) else Modifier)
            .then(if (onOpen != null && ui.phase == VoicePhase.IDLE) Modifier.clickable(onClickLabel = "Read all of it", onClick = onOpen) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        val line = ui.line.takeIf { ui.phase == VoicePhase.IDLE || ui.handsFree && ui.heard.isEmpty() }.orEmpty()
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        if (waiting && line.isEmpty()) Rotating(examples, 4_000, Modifier.fillMaxWidth(), 18.sp, 2, color = Muted, align = TextAlign.Center)
        else if (line.isEmpty() || ui.message.isNotEmpty()) Text(
            text, fontSize = if (teach != null) 17.sp else 20.sp, lineHeight = if (teach != null) 21.sp else 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            color = if (ui.problem) Warm else if (hinting) Muted else Ink,
            maxLines = if (teach != null && line.isEmpty()) 3 else 2, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (ui.phase == VoicePhase.IDLE && it.hasVisualOverflow) onTooLong() },
        )
        if (line.isNotEmpty()) Text(line, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = Cool, textAlign = TextAlign.Center, maxLines = if (ui.message.isEmpty()) 4 else 2, overflow = TextOverflow.Ellipsis)
        }
        if (teach != null) BigButton("TEACH", { onTeach(teach) }, height = 64.dp, fontSize = 16.sp, color = Accent)
        IconTile(Icons.Filled.Keyboard, "Write instead", onWrite)
    }
}

@Composable
fun MicButton(ui: WorkoutUi, onMic: () -> Unit, modifier: Modifier = Modifier, idle: String = Names.LOG, small: String = "Ask \"What can I say?\" for help..") {
    val listening = ui.phase == VoicePhase.LISTENING
    val color by animateColorAsState(if (listening && ui.handsFree) Cool else if (listening) Danger else if (ui.phase == VoicePhase.THINKING) Warm else Accent, label = "mic")
    val pulse = if (listening) {
        rememberInfiniteTransition(label = "pulse").animateFloat(1f, 1.18f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "scale").value
    } else 1f
    val label = when (ui.phase) {
        VoicePhase.LISTENING -> if (ui.handsFree) "HANDS-FREE" else "LISTENING"
        VoicePhase.THINKING -> "THINKING"
        VoicePhase.IDLE -> idle
    }
    Column(
        modifier.clip(RoundedCornerShape(30.dp)).background(color).clickable(role = Role.Button, onClickLabel = label, onClick = onMic),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The words come first where there is little room.
        Icon(if (listening) Icons.Filled.GraphicEq else Icons.Filled.Mic, label, Modifier.weight(1f, fill = false).heightIn(max = 92.dp).aspectRatio(1f, matchHeightConstraintsFirst = true).scale(pulse), tint = OnAccent)
        Text(label, fontSize = 26.sp, fontWeight = FontWeight.Black, color = OnAccent)
        // The empty line keeps the microphone in place while it listens.
        Text(if (ui.phase == VoicePhase.IDLE) small else "", Modifier.padding(horizontal = 12.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = OnAccent, textAlign = TextAlign.Center)
    }
}

/** The countdown with its buttons. Nothing when there is no rest. */
@Composable
internal fun RestBar(ui: WorkoutUi, vm: GymViewModel, data: GymData, exercise: Exercise?) {
    var changing by remember { mutableStateOf(false) }
    if (changing && exercise != null) RestDialog(vm, data, exercise) { changing = false }
    val end = ui.restEndsAt ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(end) {
        while (System.currentTimeMillis() < end) {
            now = System.currentTimeMillis()
            // Once for every second that is shown, and not more.
            delay((end - now - 1).coerceAtLeast(0) % 1000 + 5)
        }
        vm.restElapsed()
    }
    val left = ((end - now + 999) / 1000).toInt().coerceAtLeast(0)
    BoxWithConstraints {
        val measurer = rememberTextMeasurer()
        val style = LocalTextStyle.current.copy(fontWeight = FontWeight.Black)
        // What is left for the words of a button with this [share] of the row, without the two gaps and its own padding.
        fun room(share: Float) = (maxWidth - 20.dp) * (share / 2.9f) - 24.dp
        // Both buttons stay on one line in the same size, also with large text.
        val size = with(LocalDensity.current) {
            listOf("+30" to 0.8f, "SKIP" to 0.9f).minOf { (words, share) ->
                Fits.size(words, room(share).toPx(), 20.sp.toPx()) { t, px -> measurer.measure(t, style.copy(fontSize = px.toSp()), softWrap = false).size.width * 1.02f }
            }.toSp()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1.2f).height(64.dp).clip(RoundedCornerShape(22.dp)).background(Card).clickable(onClickLabel = "Change the rest for this exercise") { changing = true }) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((left.toFloat() / ui.restTotal.coerceAtLeast(1)).coerceIn(0f, 1f)).background(Cool.copy(alpha = 0.35f)))
                // On one line beside the buttons, also on a narrow phone with large text.
                val room = maxWidth
                Text("Rest ${formatSeconds(left)}", Modifier.align(Alignment.Center), fontSize = with(LocalDensity.current) { minOf(24.sp.toPx(), (room * 0.165f).toPx()).toSp() }, maxLines = 1, softWrap = false, fontWeight = FontWeight.Black)
            }
            BigButton("+30", vm::extendRest, Modifier.weight(0.8f), height = 64.dp, fontSize = size)
            BigButton("SKIP", vm::skipRest, Modifier.weight(0.9f), height = 64.dp, fontSize = size)
        }
    }
}

/** Rest for one exercise, or the common one from Settings. */
@Composable
fun RestDialog(vm: GymViewModel, data: GymData, e: Exercise, onClose: () -> Unit) {
    val own = data.rests[e.id]
    val now = vm.restFor(e.id)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Rest after ${e.name}", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = { SmallStepper(formatSeconds(now), if (own == null) "same as in Settings" else "only this exercise", { vm.setRest(e.id, now - 15) }, { vm.setRest(e.id, now + 15) }) },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (own != null) BigButton("USE THE COMMON REST", { vm.setRest(e.id, null) }, Modifier.fillMaxWidth(), fontSize = 17.sp)
                BigButton("DONE", onClose, Modifier.fillMaxWidth(), color = Accent)
            }
        },
    )
}

@Composable
private fun Steppers(vm: GymViewModel, mine: MyKit, ui: WorkoutUi, e: Exercise, settings: Settings, modifier: Modifier) {
    var plates by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val row = Modifier.weight(1f)
        when (e.kind) {
            Kind.CARDIO -> {
                Stepper(formatSeconds(ui.seconds), "minutes", { vm.setSeconds(ui.seconds - 60) }, { vm.setSeconds(ui.seconds + 60) }, row)
                Stepper(Units.shownDistance(ui.distance).trim(), Units.distance.label, { vm.setDistance(Units.stepLength(ui.distance, false)) }, { vm.setDistance(Units.stepLength(ui.distance, true)) }, row)
            }
            Kind.TIMED -> {
                Stepper(Units.shown(ui.weight).trim(), Units.weight.label, { vm.setWeight(Units.stepMass(ui.weight, false, 2.5, 5.0)) }, { vm.setWeight(Units.stepMass(ui.weight, true, 2.5, 5.0)) }, row)
                Stepper(formatSeconds(ui.seconds), "time", { vm.setSeconds(ui.seconds - 5) }, { vm.setSeconds(ui.seconds + 5) }, row)
            }
            else -> {
                val step = when (e.equipment) { Equipment.DUMBBELL -> 1.0; Equipment.KETTLEBELL -> 2.0; else -> 2.5 }
                val name = Units.weight.label
                // Steps go between the weights there are.
                val kit = mine.takeIf { it.weights(e) != null }
                fun stepped(up: Boolean) = if (kit != null) kit.next(e, ui.weight, up) ?: ui.weight else Units.stepMass(ui.weight, up, step, 5.0)
                val unit = when {
                    e.equipment == Equipment.BARBELL -> "$name · plates"
                    e.loadFactor == 2 -> "$name per hand"
                    e.kind == Kind.BODYWEIGHT -> "$name added"
                    else -> name
                }
                Stepper(Units.shown(ui.weight).trim(), unit, { vm.setWeight(stepped(false)) }, { vm.setWeight(stepped(true)) }, row,
                    onValue = if (e.equipment == Equipment.BARBELL) ({ plates = true }) else null)
                Stepper("${ui.reps}", "reps", { vm.setReps(ui.reps - 1) }, { vm.setReps(ui.reps + 1) }, row)
            }
        }
    }
    if (plates) PlatesDialog(ui.weight, settings.barWeight, mine) { plates = false }
}

@Composable
private fun Stepper(value: String, unit: String, minus: () -> Unit, plus: () -> Unit, modifier: Modifier, onValue: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RepeatButton(Icons.Filled.Remove, "Less ${unit.substringBefore(' ')}", minus, Modifier.weight(1f).fillMaxHeight())
        Column(
            Modifier.weight(1.1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                .then(if (onValue != null) Modifier.clickable(role = Role.Button, onClick = onValue) else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text(value, fontSize = 42.sp, lineHeight = 44.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(unit.capital(), fontSize = 15.sp, lineHeight = 17.sp, color = Muted, textAlign = TextAlign.Center)
        }
        RepeatButton(Icons.Filled.Add, "More ${unit.substringBefore(' ')}", plus, Modifier.weight(1f).fillMaxHeight())
    }
}

/** Steps once per tap and keeps stepping while held. */
@Composable
private fun RepeatButton(icon: ImageVector, description: String, onStep: () -> Unit, modifier: Modifier) {
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier.clip(RoundedCornerShape(22.dp)).background(if (pressed) Accent else CardHigh)
            .semantics { role = Role.Button; contentDescription = description; onClick { step(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true
                    step()
                    val job = scope.launch { delay(450); while (true) { step(); delay(90) } }
                    waitForUpOrCancellation()
                    job.cancel()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(52.dp), tint = if (pressed) OnAccent else Ink) }
}

@Composable
private fun PlatesDialog(totalKg: Double, barKg: Double, kit: MyKit, onClose: () -> Unit) {
    val pounds = Units.weight == WeightUnit.LB
    val total = Units.shown(totalKg)
    val bar = Units.shown(barKg)
    val own = kit.plates(totalKg)?.map(Units::shown)
    val known = kit.on && !kit.owned[Kit.PLATES].isNullOrEmpty()
    val (plates, missing) = if (own != null) own to 0.0 else Stats.plates(total, bar, if (pounds) Stats.POUND_PLATES else Stats.KILO_PLATES)
    val scale = if (pounds) 0.45 else 1.0
    val colors = if (pounds) mapOf(45.0 to Color(0xFF3E8BFF), 35.0 to Color(0xFFFFD43B), 25.0 to Color(0xFF40C463)) else mapOf(25.0 to Color(0xFFE5484D), 20.0 to Color(0xFF3E8BFF), 15.0 to Color(0xFFFFD43B), 10.0 to Color(0xFF40C463))
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${total.trim()} ${Units.weight.label}", fontSize = 32.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Per side, on a ${bar.trim()} ${Units.weight.label} bar", fontSize = 18.sp, color = Muted)
                Row(Modifier.height(110.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    plates.forEach { p ->
                        val h: Dp = when { p * scale >= 20 -> 110.dp; p * scale >= 15 -> 95.dp; p * scale >= 10 -> 80.dp; p * scale >= 4 -> 62.dp; else -> 46.dp }
                        Box(Modifier.size(18.dp, h).clip(RoundedCornerShape(5.dp)).background(colors[p] ?: Ink))
                    }
                    if (plates.isEmpty()) Text("Just the bar", fontSize = 22.sp)
                }
                Text(plates.groupBy { it }.map { "${it.value.size} × ${it.key.trim()}" }.joinToString("   "), fontSize = 24.sp, fontWeight = FontWeight.Black)
                if (known && own == null) Text("Your own plates cannot make this weight", fontSize = 16.sp, color = Warm)
                else if (missing > 0.001) Text("${missing.trim()} ${Units.weight.label} cannot be loaded with standard plates", fontSize = 16.sp, color = Warm)
            }
        },
        confirmButton = { BigButton("OK", onClose, Modifier.fillMaxWidth(), color = Accent) },
    )
}
