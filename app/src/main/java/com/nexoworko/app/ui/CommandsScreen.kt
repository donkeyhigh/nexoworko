package com.nexoworko.app.ui

import com.nexoworko.app.data.capital
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.ArgType
import com.nexoworko.app.data.CommandAction
import com.nexoworko.app.data.CustomCommand
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.Settings
import com.nexoworko.app.data.Target
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.full
import com.nexoworko.app.data.formatSeconds
import com.nexoworko.app.voice.Command
import com.nexoworko.app.voice.Shortcuts

/** What an own command does, in a few words. */
fun CustomCommand.summary(data: GymData): String {
    val action = kind ?: return "means \"$sentence\""
    val detail = when (action.arg) {
        ArgType.NONE -> null
        ArgType.SECONDS -> formatSeconds(arg.toIntOrNull() ?: 90)
        ArgType.EXERCISE -> data.exerciseById[arg]?.name ?: "exercise is gone"
        ArgType.ANY_EXERCISE -> if (arg.isEmpty()) "current exercise" else data.exerciseById[arg]?.name ?: "exercise is gone"
        ArgType.PLAN -> data.plans.firstOrNull { it.id == arg }?.name ?: "plan is gone"
        ArgType.SCREEN -> Target.entries.firstOrNull { it.name == arg }?.label
    }
    return action.label + if (detail == null) "" else ": $detail"
}

/** What a command would do, for the preview. [text] is what the AI would get. */
fun GymData.explain(c: Command, text: String): String {
    fun name(id: String?) = exerciseById[id]?.name ?: "an exercise that is gone"
    return when (c) {
        is Command.Log -> "Logs " + c.sets.groupBy { it.exerciseId }.map { (id, sets) ->
            name(id) + " " + sets.joinToString(", ") { s ->
                SetEntry(0, 0, id, s.weightKg, s.reps, s.seconds, s.distanceKm, createdAt = 0, marks = s.marks).full(exerciseById.getValue(id).kind)
            }
        }.joinToString("; ")
        is Command.Select -> "Goes to ${name(c.exerciseId)}"
        is Command.Draft -> (if (c.exerciseId == null) "Asks for the " else "Goes to ${name(c.exerciseId)}, then asks for the ") + (c.missing(exerciseById[c.exerciseId])?.label ?: "rest")
        is Command.Edit -> if (c.again) "Logs the last set again with a change" else "Corrects the last set"
        is Command.HowTo -> "Shows how to do ${name(c.exerciseId)}"
        is Command.AskLast -> "Tells you your last ${name(c.exerciseId)}"
        is Command.AskBest -> "Tells you your best ${name(c.exerciseId)}"
        is Command.Fasted -> if (c.on) "Marks the session as fasted" else "Marks the session as not fasted"
        is Command.FastGoal -> "Fasting goal: ${c.hours} h"
        is Command.Fast -> when (c.on) { true -> "Starts a fast"; false -> "Ends the fast"; null -> "Tells you how long you have fasted" }
        is Command.Rest -> "Starts a rest of ${formatSeconds(c.seconds)}"
        is Command.RestAlways -> "Always rests ${formatSeconds(c.seconds)} after the current exercise"
        is Command.Superset -> "Superset: ${name(c.first)} + ${name(c.second)}"
        Command.EndSuperset -> "Ends the superset"
        is Command.Pain -> "Notes that something hurts"
        is Command.PainGone -> "Removes an injury"
        is Command.BodyWeight -> "Saves body weight ${Units.mass(c.kg)}"
        is Command.SetGoal -> "Sets a goal for ${name(c.target.exerciseId)}"
        is Command.AskGoal -> "Tells you how far it is to your ${name(c.exerciseId)} goal"
        is Command.Favourite -> if (c.on) "Makes ${name(c.exerciseId)} a favorite" else "Removes ${name(c.exerciseId)} from your favorites"
        is Command.DropGoal -> "Removes your ${name(c.exerciseId)} goal"
        Command.Coach -> "Asks the coach: \"$text\""
        is Command.Talk -> "Just talk"
        Command.Same -> "Logs the same set again"
        Command.Undo -> "Undoes the last set, after asking you"
        Command.Next -> "Goes to the next exercise in the plan"
        Command.Finish -> "Finishes the workout, after asking you"
        Command.SkipRest -> "Skips the rest"
        Command.Buttons -> "Shows the buttons"
        Command.Missing -> "Needs an exercise on screen first"
        is Command.UsePlan -> "Switches to ${plans.firstOrNull { it.id == c.planId }?.name ?: "a plan that is gone"}"
        is Command.Open -> "Opens ${c.target.label}"
        Command.Unclear -> "Asks the AI: \"$text\""
    }
}

@Composable
private fun Scrolling(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }

@Composable
fun CommandsScreen(vm: GymViewModel, data: GymData, onBack: () -> Unit, onGuide: () -> Unit, onEdit: (CustomCommand) -> Unit) {
    var help by rememberSaveable { mutableStateOf(false) }
    Scrolling {
        Title("My commands", onBack)
        BigButton(if (help) "HIDE" else "HOW IT WORKS", { help = !help }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 17.sp)
        if (help) Panel {
            Tip("Short forms", "\"bp\" can mean \"bench press\". Then \"bp ${if (Units.example.startsWith("80")) "80" else "180"} 8\" logs a set.")
            Tip("Actions", "\"water break\" can start a two minute rest. Pick the action from a list.")
            Tip("Good to know", "Say only the command, plus numbers if it needs them. It asks before it undoes a set or finishes the workout.")
        }
        BigButton("NEW COMMAND", { onEdit(CustomCommand(phrases = "")) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent)
        data.commands.forEach { c ->
            RowCard({ onEdit(c) }) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(c.phraseList.joinToString(", ") { "\"$it\"" }, fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Black, color = if (c.enabled) Ink else Muted)
                    Text(c.summary(data), fontSize = 16.sp, color = Muted)
                }
                BigButton(if (c.enabled) "✓ ON" else "OFF", { vm.enableCommand(c, !c.enabled) }, Modifier.width(84.dp), height = 64.dp, fontSize = 17.sp, color = if (c.enabled) Accent else CardHigh)
            }
        }
        val used = data.commands.flatMap { it.phraseList }
        val examples = Shortcuts.examples.filter { it.phrases !in used }
        if (examples.isNotEmpty()) {
            Heading("Ideas to start from")
            examples.forEach { c ->
                RowCard({ onEdit(c) }) {
                    Column(Modifier.weight(1f)) {
                        Text("\"${c.phrases}\"", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(c.summary(data), fontSize = 16.sp, color = Muted)
                    }
                    Text("USE", fontSize = 17.sp, fontWeight = FontWeight.Black, color = Accent)
                }
            }
        }
        BigButton("WHAT CAN I SAY?", onGuide, Modifier.fillMaxWidth(), sub = "everything built in")
    }
}

@Composable
private fun Tip(title: String, text: String) {
    Text(title, Modifier.padding(top = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Black, color = Accent)
    Text(text, fontSize = 17.sp, lineHeight = 22.sp)
}

private val fieldText = TextStyle(fontSize = 20.sp, color = Ink)
private val fieldShape = RoundedCornerShape(20.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandEditScreen(vm: GymViewModel, data: GymData, ui: WorkoutUi, start: CustomCommand, onBack: () -> Unit, withMic: (() -> Unit) -> Unit) {
    var phrases by rememberSaveable { mutableStateOf(start.phrases) }
    var typed by rememberSaveable { mutableStateOf("") }
    var sentence by rememberSaveable { mutableStateOf(start.sentence) }
    var action by rememberSaveable { mutableStateOf(start.action) }
    var arg by rememberSaveable { mutableStateOf(start.arg) }
    var acting by rememberSaveable { mutableStateOf(start.action.isNotEmpty()) }
    var trying by rememberSaveable { mutableStateOf<String?>(null) }
    var micNote by remember { mutableStateOf("") }
    var pickingAction by remember { mutableStateOf(false) }
    var pickingExercise by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    // The microphone must not stay open behind another screen.
    DisposableEffect(Unit) { onDispose { vm.stopListening() } }

    if (pickingExercise) {
        BackHandler { pickingExercise = false }
        ExercisesScreen(data, vm, true, { pickingExercise = false }) { arg = it; pickingExercise = false }
        return
    }

    val list = phrases.lines().filter { it.isNotBlank() }
    fun add(text: String) {
        val clean = text.replace("\n", " ").trim().take(Shortcuts.MAX_PHRASE)
        if (clean.isNotEmpty() && list.none { Shortcuts.words(it) == Shortcuts.words(clean) }) phrases = (list + clean).joinToString("\n")
    }
    // Words still in the field count too, so nobody has to find the plus first.
    val all = (list + typed.trim()).filter { it.isNotEmpty() }
    val kind = CommandAction.entries.firstOrNull { it.name == action }
    val command = start.copy(phrases = all.joinToString("\n"), sentence = if (acting) "" else sentence.trim(), action = if (acting) action else "", arg = if (acting) arg else "")
    val missing = when {
        all.isEmpty() -> "Add what you want to say"
        !acting && sentence.isBlank() -> "Write what it means"
        acting && kind == null -> "Pick an action"
        acting && kind?.arg in setOf(ArgType.EXERCISE, ArgType.PLAN, ArgType.SCREEN) && arg.isEmpty() -> "Pick the ${if (kind?.arg == ArgType.EXERCISE) "exercise" else if (kind?.arg == ArgType.PLAN) "plan" else "screen"}"
        else -> Shortcuts.problem(all, start.id, data.commands)
    }

    Scrolling {
        Title(if (start.id == 0L) "New command" else "Edit command", onBack) { if (start.id != 0L) IconTile(Icons.Filled.Delete, "Delete command", { deleting = true }) }

        Heading("When I say")
        list.forEach { p ->
            Panel(padding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("\"$p\"", Modifier.weight(1f), fontSize = 21.sp, fontWeight = FontWeight.Black)
                    IconTile(Icons.Filled.Close, "Remove $p", { phrases = (list - p).joinToString("\n") }, color = Color.Transparent)
                }
            }
        }
        OutlinedTextField(
            typed, { typed = it.replace("\n", " ").take(Shortcuts.MAX_PHRASE) }, Modifier.fillMaxWidth(), singleLine = true, textStyle = fieldText, shape = fieldShape,
            placeholder = { Text(if (list.isEmpty()) "bp" else "Another way to say it", fontSize = 20.sp) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add(typed); typed = "" }),
            trailingIcon = { if (typed.isNotBlank()) IconTile(Icons.Filled.Add, "Add phrase", { add(typed); typed = "" }, color = Color.Transparent) },
        )
        val listening = ui.phase == VoicePhase.LISTENING
        BigButton(
            if (listening) "LISTENING" else "SAY IT",
            { micNote = ""; withMic { vm.listenOnce({ add(it) }, { micNote = it }) } }, Modifier.fillMaxWidth(),
            icon = if (listening) Icons.Filled.GraphicEq else Icons.Filled.Mic, color = if (listening) Danger else CardHigh,
            sub = if (listening) ui.heard.ifEmpty { "say it the way you will in the gym" } else "saves what the phone really hears",
        )
        Text(micNote.ifEmpty { "Say short forms two or three times. The phone may hear them differently each time, and every version is kept." }, fontSize = 16.sp, color = if (micNote.isEmpty()) Muted else Warm)
        all.firstNotNullOfOrNull { p -> vm.builtIn(p).takeIf { it != Command.Unclear }?.let { p to it } }?.let { (p, c) ->
            Text("The app already knows \"$p\": ${data.explain(c, p).replaceFirstChar(Char::lowercase)}. Yours will be used instead.", fontSize = 16.sp, color = Warm)
        }

        Heading("It should")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Mean this", !acting, Modifier.weight(1f)) { acting = false }
            Choice("Do this", acting, Modifier.weight(1f)) { acting = true; if (action.isEmpty()) pickingAction = true }
        }
        if (!acting) {
            OutlinedTextField(
                sentence, { sentence = it.replace("\n", " ").take(300) }, Modifier.fillMaxWidth(), textStyle = fieldText, shape = fieldShape, minLines = 2,
                placeholder = { Text("What you really mean, in plain words", fontSize = 20.sp) }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("weight" to "{weight}", "reps" to "{reps} reps").forEach { (label, text) ->
                    BigButton("+ ${label.uppercase()}", { sentence = "${sentence.trim()} $text".trim() }, Modifier.weight(1f), height = 64.dp, fontSize = 17.sp, enabled = "{$label}" !in sentence)
                }
            }
            Text("The app reads it itself when it can. Otherwise the sentence goes to the AI. {weight} and {reps} are filled in with the numbers you say.", fontSize = 16.sp, color = Muted)
        } else {
            BigButton(kind?.label ?: "PICK AN ACTION", { pickingAction = true }, Modifier.fillMaxWidth(), sub = if (kind == null) null else "tap to change")
            when (kind?.arg) {
                ArgType.SECONDS -> (arg.toIntOrNull() ?: 90).let { s ->
                    Panel { SmallStepper(formatSeconds(s), "rest", { arg = "${(s - 15).coerceAtLeast(15)}" }, { arg = "${(s + 15).coerceAtMost(900)}" }) }
                }
                ArgType.EXERCISE -> BigButton(data.exerciseById[arg]?.name ?: "PICK EXERCISE", { pickingExercise = true }, Modifier.fillMaxWidth())
                ArgType.ANY_EXERCISE -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("The one on screen", arg.isEmpty(), Modifier.weight(1f)) { arg = "" }
                    Choice(data.exerciseById[arg]?.name ?: "Always the same…", arg.isNotEmpty(), Modifier.weight(1f)) { pickingExercise = true }
                }
                ArgType.PLAN -> Flow { data.plans.forEach { p -> Choice(p.name, p.id == arg) { arg = p.id } } }
                ArgType.SCREEN -> Flow { Target.entries.forEach { t -> Choice(t.label, t.name == arg) { arg = t.name } } }
                else -> Unit
            }
        }

        if (missing == null) {
            Heading("Try it")
            val numbers = !acting && sentence.none(Char::isDigit) && ("{" in sentence || vm.tryOut(all.first(), command)?.first is Command.Select)
            val said = trying ?: (all.first() + if (numbers) " ${Units.example.filter { it.isDigit() || it == ' ' }.trim().replace(Regex(" +"), " ")}" else "")
            OutlinedTextField(said, { trying = it.replace("\n", " ").take(100) }, Modifier.fillMaxWidth(), singleLine = true, textStyle = fieldText, shape = fieldShape)
            val result = vm.tryOut(said, command)
            val lost = result?.first == Command.Unclear && !vm.hasAi
            Panel {
                Text(
                    if (result == null) "This does not match your command" else if (lost) "Not understood: \"${result.second}\". Try other words, or add an AI key in Settings" else data.explain(result.first, result.second),
                    fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (result == null || lost || result.first == Command.Missing) Warm else Accent,
                )
                Text("Only a test. Nothing is logged.", fontSize = 15.sp, color = Muted)
            }
        } else Text(missing, Modifier.padding(top = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Warm)
        BigButton("SAVE", { vm.saveCommand(command); onBack() }, Modifier.fillMaxWidth(), color = Accent, enabled = missing == null, height = 84.dp, fontSize = 24.sp)
    }

    if (pickingAction) AlertDialog(
        onDismissRequest = { pickingAction = false },
        title = { Text("What should it do?", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CommandAction.entries.forEach { a ->
                    Choice(a.label, a.name == action, Modifier.fillMaxWidth()) {
                        if (a.name != action) { action = a.name; arg = if (a.arg == ArgType.SECONDS) "90" else "" }
                        pickingAction = false
                    }
                }
            }
        },
        confirmButton = { BigButton("CANCEL", { pickingAction = false }, Modifier.fillMaxWidth()) },
    )
    if (deleting) Confirm("Delete this command?", all.joinToString(", ") { "\"$it\"" }, "DELETE", onNo = { deleting = false }) { deleting = false; vm.deleteCommand(start.id); onBack() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Flow(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }

/** Everything that can be said, the user's own commands first. */
@Composable
fun GuideScreen(data: GymData, settings: Settings, onBack: () -> Unit, onCommands: () -> Unit, onEdit: (CustomCommand) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val words = query.lowercase().split(" ").filter { it.isNotBlank() }
    fun hit(vararg text: String) = words.all { w -> text.any { it.lowercase().contains(w) } }
    val own = data.commands.filter { c -> c.enabled && hit(c.phrases, c.summary(data)) }
    val groups = Guide.groups.map { g -> g to g.lines.filter { hit(it.english, it.norwegian, it.does, g.title) } }.filter { it.second.isNotEmpty() }
    Scrolling {
        Title("What can I say?", onBack)
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = fieldText, shape = fieldShape, placeholder = { Text("Search, for example rest", fontSize = 20.sp) },
            trailingIcon = { if (query.isNotEmpty()) IconTile(Icons.Filled.Close, "Clear", { query = "" }, color = Color.Transparent) },
        )
        if (own.isNotEmpty()) {
            Heading("My commands")
            own.forEach { c ->
                RowCard({ onEdit(c) }) {
                    Column {
                        Text(c.phraseList.joinToString(", ") { "\"$it\"" }, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Accent)
                        Text(c.summary(data), fontSize = 16.sp, color = Muted)
                    }
                }
            }
        }
        if (words.isEmpty()) BigButton(if (own.isEmpty()) "ADD MY OWN" else "ALL MY COMMANDS", onCommands, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 17.sp)
        groups.forEach { (g, lines) ->
            Heading(g.title)
            Panel {
                lines.forEach { l ->
                    Text("\"${Guide.phrase(l, settings.language).capital()}\"", Modifier.padding(top = 4.dp), fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
                    Text(l.does, fontSize = 16.sp, color = Muted)
                }
            }
        }
        if (own.isEmpty() && groups.isEmpty()) Text("Nothing matches. You can make it a command of your own.", fontSize = 18.sp, color = Muted)
    }
}
