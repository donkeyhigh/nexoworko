package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.data.PlanItem
import com.nexoworko.app.data.Risk
import com.nexoworko.app.data.Week
import com.nexoworko.app.data.WeekDay
import com.nexoworko.app.data.moved
import com.nexoworko.app.voice.Examples
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/** Leads to the coach, with something to ask it. */
@Composable
fun CoachButton(onClick: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val room = maxWidth / LocalDensity.current.fontScale
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardHigh).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${Names.COACH}, plans and advice from an AI" }.padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.AutoAwesome, null, Modifier.size(30.dp))
            Text(Names.COACH, Modifier.clearAndSetSemantics { }, fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
        val norwegian = saysNorwegian()
        Rotating(remember(norwegian) { Examples.coach(norwegian) }, 6_000, Modifier.fillMaxWidth(), 15.sp, if (room < 260.dp) 4 else if (room < 345.dp) 3 else 2, before = if (norwegian) "Prøv: " else "Try: ", color = Muted, align = TextAlign.Center)
    }
}

/** A talk with the AI: advice, and a week plan with choices along the way. */
@Composable
fun CoachScreen(vm: GymViewModel, data: GymData, ui: WorkoutUi, onBack: () -> Unit, onSettings: () -> Unit, onExercise: (String) -> Unit, onWeek: () -> Unit, withMic: (() -> Unit) -> Unit) {
    val coach by vm.coach.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf("") }
    // The last question is being corrected.
    var fixing by rememberSaveable { mutableStateOf(false) }
    val mine = coach.turns.indexOfLast { it.mine }
    var replacing by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val choice = Week.choice(coach.draft)
    val listening = ui.phase == VoicePhase.LISTENING
    val size = coach.turns.size + (if (coach.draft.isNotEmpty()) 1 else 0) + (if (coach.busy) 1 else 0)
    // With a new plan, start at what the coach says about it.
    LaunchedEffect(size) { if (size > 0) list.animateScrollToItem(if (coach.draft.isNotEmpty() && !coach.busy) coach.turns.size else size) }
    DisposableEffect(Unit) { onDispose { vm.stopListening() } }

    fun use() { if (data.week.isEmpty()) { vm.useDraft(); onWeek() } else replacing = true }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Coach", onBack) { if (coach.turns.isNotEmpty()) IconTile(Icons.Filled.Delete, "Clear the talk", { vm.clearCoach(); fixing = false }) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, contentPadding = PaddingValues(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                if (!vm.hasAi) Panel {
                    Text("The coach is an AI and needs a key", fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("A free Gemini key is enough. Paste it in Settings. Sets you have done are logged without it.", fontSize = 17.sp, color = Muted)
                    BigButton("OPEN SETTINGS", onSettings, Modifier.fillMaxWidth(), color = Accent)
                }
                if (!vm.hasAi && coach.turns.isEmpty()) Starters("Or ask about the app", Examples.starters(saysNorwegian()).app, vm::tellCoach)
                if (vm.hasAi && coach.turns.isEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val norwegian = saysNorwegian()
                    val starters = remember(norwegian) { Examples.starters(norwegian) }
                    Starters("Try saying something like", starters.silly, vm::askCoach)
                    Starters("Or try something more specific", starters.goals, vm::askCoach)
                    Text("Or start straight away", Modifier.padding(top = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.Black)
                    starters.start.forEach { BigButton(it, { vm.askCoach(it) }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp) }
                    Text("The coach asks until it knows your goal. Nothing goes into your week before you say yes.", fontSize = 16.sp)
                    Starters("Or ask about the app", starters.app, vm::askCoach)
                    Text("The coach is an AI, not a doctor. Sets you tell it about are logged and stay on the phone. For everything else the AI gets what you write, a short recent log, your week plan and what hurts.", fontSize = 15.sp, color = Muted)
                }
            }
            itemsIndexed(coach.turns) { i, t ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (t.mine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        t.text,
                        Modifier.padding(start = if (t.mine) 40.dp else 0.dp, end = if (t.mine) 0.dp else 24.dp).clip(RoundedCornerShape(22.dp))
                            .background(if (t.mine) Cool else Card).padding(horizontal = 16.dp, vertical = 12.dp),
                        fontSize = 18.sp, lineHeight = 24.sp, color = if (t.mine) OnAccent else if (t.problem) Warm else Ink,
                    )
                    if (i == mine && !fixing) BigButton("CORRECT IT", { vm.stopListening(); text = t.text; fixing = true }, height = 60.dp, fontSize = 16.sp, icon = Icons.Filled.Edit)
                    t.exercises.mapNotNull(data.exerciseById::get).forEach { e ->
                        BigButton(e.name, { onExercise(e.id) }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 18.sp, sub = e.muscle.label + if (data.risk(e) == Risk.CAREFUL) " · go light" else "")
                    }
                    if (t.logged.isNotEmpty() && data.sets.any { it.id in t.logged }) BigButton("UNDO", { vm.undoFromCoach(t.logged) }, height = 60.dp, fontSize = 17.sp, icon = Icons.AutoMirrored.Filled.Undo)
                    else if (t.logged.isNotEmpty()) Text("Taken back", fontSize = 15.sp, color = Muted)
                    if (t.problem && i == coach.turns.lastIndex && coach.retry != null) BigButton("TRY AGAIN", vm::retryCoach, color = Accent, height = 60.dp)
                }
            }
            if (coach.busy) item { Text("Thinking… a whole week can take half a minute.", Modifier.padding(8.dp), fontSize = 17.sp, color = Warm) }
            if (coach.draft.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (choice != null) ChoicePanel(data, choice, coach.asked - Week.choices(coach.draft) + 1, coach.asked, { vm.choose(choice.first.day, choice.second, it) }, vm::settleChoices)
                    else BigButton("USE THIS PLAN", ::use, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, color = Accent)
                    Panel {
                        Text("Your week", fontSize = 22.sp, fontWeight = FontWeight.Black)
                        coach.draft.forEach { d ->
                            Text("${d.name} · ${d.title}", Modifier.padding(top = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (d.list.isEmpty()) Muted else Accent)
                            if (d.goal.isNotEmpty()) Text(d.goal, fontSize = 16.sp)
                            if (d.list.isNotEmpty()) Text(d.list.joinToString("\n") { i -> "${data.exerciseById[i.id]?.name} ${i.describe()}" + data.exerciseById[i.or]?.let { " (or ${it.name})" }.orEmpty() }, fontSize = 16.sp, color = Muted)
                        }
                        Text("Want something else? Just say it, like \"make Friday shorter\".", Modifier.padding(top = 8.dp), fontSize = 16.sp, color = Muted)
                    }
                    BigButton("NO THANKS", vm::dropWeekDraft, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
                }
            }
            item { if (coach.turns.any { !it.mine && !it.app && it.logged.isEmpty() }) Text("Advice from an AI, not from a doctor. Stop if it hurts, and see a doctor or physio about sharp pain, numbness, or pain that lasts.", fontSize = 15.sp, color = Muted) }
        }
        if (listening || problem.isNotEmpty()) Text(if (listening) ui.heard.ifEmpty { "Listening…" } else problem, Modifier.fillMaxWidth(), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (listening) Ink else Warm)
        if (fixing) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Correct the text and send it again", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool)
            BigButton("CANCEL", { fixing = false; text = "" }, height = 60.dp, fontSize = 16.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                text, { text = it.take(1500) }, Modifier.weight(1f), textStyle = TextStyle(fontSize = 19.sp, color = Ink), maxLines = 4,
                placeholder = { Text(if (choice != null) "Say or write your pick" else "Ask, or tell what you did", fontSize = 18.sp, color = Muted) },
            )
            if (text.isNotBlank()) IconTile(Icons.AutoMirrored.Filled.Send, "Send", { if (fixing) { vm.correctCoach(text); fixing = false; text = "" } else if (!coach.busy) { vm.tellCoach(text); text = "" } }, color = Accent, tint = OnAccent)
            else IconTile(
                if (listening) Icons.Filled.GraphicEq else Icons.Filled.Mic, if (listening) "Stop listening" else "Talk to the coach",
                { if (!coach.busy) { problem = ""; withMic { vm.listenOnce({ vm.tellCoach(it, aloud = true) }) { problem = it } } } },
                color = if (listening) Danger else Accent, tint = OnAccent,
            )
        }
    }
    if (replacing) Confirm("Replace your week plan?", "The plan you have now is removed. What you have logged stays.", "REPLACE", danger = false, onNo = { replacing = false }) { replacing = false; vm.useDraft(); onWeek() }
}

/** Things to say under a heading. A tap says it. */
@Composable
private fun Starters(title: String, all: List<String>, onAsk: (String) -> Unit) {
    Text(title, Modifier.padding(top = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.Black)
    all.forEach { Text("\"$it\"", Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).clickable(role = Role.Button, onClickLabel = "Ask the coach") { onAsk(it) }.padding(horizontal = 16.dp, vertical = 13.dp), fontSize = 18.sp, lineHeight = 23.sp) }
}

@Composable
private fun ChoicePanel(data: GymData, choice: Pair<WeekDay, PlanItem>, number: Int, count: Int, onPick: (String) -> Unit, onRest: () -> Unit) {
    val (day, item) = choice
    Panel {
        Text("Choice $number of $count", fontSize = 16.sp, color = Muted)
        Text("${day.name}: which one do you want?", fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black)
        listOf(item.id, item.or).mapNotNull(data.exerciseById::get).forEach { e ->
            BigButton(e.name, { onPick(e.id) }, Modifier.fillMaxWidth(), color = Accent, fontSize = 20.sp, sub = "${item.swapped(e).describe()} · ${e.equipment.label.lowercase()}")
        }
        BigButton("PICK THE REST FOR ME", onRest, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
    }
}

@Composable
private fun Bar(done: Int, all: Int) = Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(CardHigh)) {
    if (all > 0) Box(Modifier.fillMaxWidth(done.toFloat() / all).height(12.dp).clip(RoundedCornerShape(6.dp)).background(if (done == all) Accent else Cool))
}

/** The goal of the day on the start page. [onStart] is null while a workout is running. */
@Composable
fun TodayCard(vm: GymViewModel, data: GymData, day: WeekDay, onWeek: () -> Unit, onStart: (() -> Unit)?) {
    val today = LocalDate.now()
    val (done, all) = remember(data, today) { Week.progress(day, data.daySets(day, today)) }
    Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Show the week", onClick = onWeek)) {
        Row {
            Text("Today's goal", Modifier.weight(1f), fontSize = 17.sp, color = Muted)
            Text("My week ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool)
        }
        Text(day.title, fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
        if (day.goal.isNotEmpty()) Text(day.goal, fontSize = 18.sp)
        if (all > 0) {
            Bar(done, all)
            Text(if (done == all) "✓ Done" else "$done of $all sets", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (done == all) Accent else Muted)
            if (onStart != null && done < all) BigButton("START TODAY'S PLAN", onStart, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, color = Accent, fontSize = 20.sp)
        } else RestTick(vm, day, today)
    }
}

@Composable
private fun RestTick(vm: GymViewModel, day: WeekDay, today: LocalDate) {
    val on = Week.rested(day, today)
    BigButton(if (on) "✓ DONE" else "MARK AS DONE", { vm.tickDay(day, !on) }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, contentColor = if (on) Accent else Ink)
}

/** The seven days with their goals and what is done this week. */
@Composable
fun WeekScreen(vm: GymViewModel, data: GymData, onBack: () -> Unit, onCoach: () -> Unit, onExercise: (String) -> Unit, onStart: (WeekDay) -> Unit) {
    var deleting by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Int, PlanItem>?>(null) }
    var changing by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf<Int?>(null) }
    val today = LocalDate.now()
    val list = rememberLazyListState(if (data.week.isEmpty()) 0 else today.dayOfWeek.value.let { if (it > 1) it else 0 })
    LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Title("My week", onBack) }
        if (data.week.isEmpty()) {
            item {
                Panel {
                    Text("No week plan yet", fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("Tell the coach what you want, and get a plan with a goal for every day.", fontSize = 18.sp)
                    BigButton("ASK THE COACH", onCoach, Modifier.fillMaxWidth(), icon = Icons.Filled.AutoAwesome, color = Accent)
                    BigButton("MAKE IT MYSELF", { vm.changeWeek(Week.empty) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Edit, sub = "start with seven empty days")
                }
            }
            return@LazyColumn
        }
        items(data.week, key = { it.day }) { d ->
            val now = d.day == today.dayOfWeek.value
            val logged = remember(data, d, today) { data.daySets(d, today) }
            val (done, all) = Week.progress(d, logged)
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.name + if (now) " · today" else "", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (now) Accent else Muted)
                        Text(d.title, fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
                    }
                    IconTile(Icons.Filled.MoreVert, "Change ${d.name}", { changing = d.day })
                }
                if (d.goal.isNotEmpty()) Text(d.goal, fontSize = 18.sp)
                d.list.forEach { i ->
                    val e = data.exerciseById[i.id] ?: return@forEach
                    val n = i.done(logged)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Show exercise") { onExercise(e.id) }.padding(vertical = 8.dp)) {
                            Text((if (n == i.sets) "✓ " else "") + e.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (n == i.sets) Accent else Ink)
                            Text(i.describe() + if (n in 1 until i.sets) " · $n done" else "", fontSize = 16.sp, color = Muted)
                            data.warning(e)?.let { Text("⚠ $it", fontSize = 15.sp, color = Warm) }
                        }
                        IconTile(Icons.Filled.Edit, "Change ${e.name}", { editing = d.day to i })
                    }
                }
                BigButton("ADD EXERCISE", { adding = d.day }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, height = 60.dp, fontSize = 17.sp)
                if (all > 0) {
                    Bar(done, all)
                    if (data.active == null && done < all) BigButton("START", { onStart(d) }, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, color = if (now) Accent else CardHigh, height = 64.dp)
                } else if (now || Week.rested(d, today)) RestTick(vm, d, today)
            }
        }
        item { BigButton("CHANGE IT WITH THE COACH", onCoach, Modifier.fillMaxWidth(), icon = Icons.Filled.AutoAwesome, fontSize = 18.sp) }
        item { BigButton("DELETE THE WEEK PLAN", { deleting = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Delete, color = Card, contentColor = Danger, fontSize = 18.sp) }
    }
    if (deleting) Confirm("Delete the week plan?", "What you have logged stays.", "DELETE", onNo = { deleting = false }) { deleting = false; vm.deleteWeek() }
    changing?.let { n -> data.week.firstOrNull { it.day == n }?.let { d -> DayDialog(data.week, d, { changing = null }) { changing = null; vm.changeWeek(it) } } }
    adding?.let { n ->
        val d = data.week.firstOrNull { it.day == n } ?: return@let
        ExerciseDialog(data, "Add to ${d.name}", { e -> d.list.none { it.id == e.id } }, { adding = null }) { e ->
            val t = data.newTodo(e)
            val item = PlanItem(e.id, t.sets, t.reps, t.seconds)
            adding = null
            vm.changeWeek(Week.add(data.week, n, item))
            editing = n to item
        }
    }
    editing?.let { (n, i) ->
        val d = data.week.firstOrNull { it.day == n }
        val at = d?.list?.indexOf(i) ?: -1
        // Just added, and not saved yet.
        if (d == null || at < 0) return@let
        var swapping by remember { mutableStateOf(false) }
        var sets by remember { mutableIntStateOf(i.sets) }
        var amount by remember { mutableIntStateOf(if (i.seconds > 0) i.seconds else i.reps) }
        val step = if (i.seconds >= 300) 300 else if (i.seconds > 0) 5 else 1
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("${data.exerciseById[i.id]?.name} on ${d.name}", fontSize = 24.sp, fontWeight = FontWeight.Black) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SmallStepper("$sets", if (sets == 1) "set" else "sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(10) })
                    // Long efforts stay long and short ones short, since they are counted in different ways.
                    SmallStepper(
                        if (step == 300) "${amount / 60}" else "$amount", if (step == 300) "minutes" else if (step == 5) "seconds" else "reps",
                        { amount = (amount - step).coerceAtLeast(step) }, { amount = (amount + step).coerceAtMost(if (step == 300) 7200 else if (step == 5) 295 else 50) },
                    )
                    BigButton("SWAP FOR ANOTHER", { swapping = true }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
                    if (d.list.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Number ${at + 1} of ${d.list.size}", Modifier.weight(1f), fontSize = 18.sp)
                        OrderButtons(data.exerciseById[i.id]?.name.orEmpty(), at, d.list.size) { vm.saveDay(d.with(d.list.moved(at, it))) }
                    }
                    Text("Move to", fontSize = 18.sp, color = Muted)
                    DayRow(d.day) { to -> vm.changeWeek(Week.add(Week.remove(data.week, d.day, i), to, edited(i, sets, amount))); editing = null }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("REMOVE", { vm.saveDay(d.with(d.list - i)); editing = null }, Modifier.weight(1f), fontSize = 17.sp, contentColor = Danger)
                    BigButton("SAVE", { vm.saveDay(d.with(d.list.map { x -> if (x == i) edited(i, sets, amount) else x })); editing = null }, Modifier.weight(1f), color = Accent)
                }
            },
        )
        if (swapping) ExerciseDialog(data, "What instead?", { e -> d.list.none { it.id == e.id } }, { swapping = false }) { e -> vm.saveDay(d.with(d.list.map { if (it == i) edited(i, sets, amount).swapped(e) else it })); editing = null }
    }
}

private fun edited(i: PlanItem, sets: Int, amount: Int) = if (i.seconds > 0) i.copy(sets = sets, seconds = amount) else i.copy(sets = sets, reps = amount)

/** The six other days. */
@Composable
private fun DayRow(but: Int, onPick: (Int) -> Unit) = (1..7).filter { it != but }.chunked(3).forEach { row ->
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        row.forEach { n -> BigButton(DayOfWeek.of(n).getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH), { onPick(n) }, Modifier.weight(1f), height = 60.dp, fontSize = 17.sp) }
    }
}

/** What a day is called, what it is for, and its place in the week. */
@Composable
private fun DayDialog(week: List<WeekDay>, d: WeekDay, onClose: () -> Unit, onSave: (List<WeekDay>) -> Unit) {
    var title by remember { mutableStateOf(d.title) }
    var goal by remember { mutableStateOf(d.goal) }
    fun changed(list: List<PlanItem> = d.list) = week.map { if (it.day == d.day) d.copy(title = title.trim().ifEmpty { d.title }, goal = goal.trim()).with(list) else it }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(d.name, fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") }, textStyle = TextStyle(fontSize = 20.sp, color = Ink))
                OutlinedTextField(goal, { goal = it.take(120) }, Modifier.fillMaxWidth(), label = { Text("Goal for the day") }, textStyle = TextStyle(fontSize = 18.sp, color = Ink))
                Text("Trade places with", fontSize = 18.sp, color = Muted)
                DayRow(d.day) { onSave(Week.swap(changed(), d.day, it)) }
                if (d.list.isNotEmpty()) BigButton("MAKE IT A REST DAY", { onSave(changed(emptyList()).map { if (it.day == d.day) it.copy(title = Week.REST, goal = "") else it }) }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, contentColor = Danger, sub = "removes the exercises")
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("CANCEL", onClose, Modifier.weight(1f), fontSize = 17.sp)
                BigButton("SAVE", { onSave(changed()) }, Modifier.weight(1f), color = Accent)
            }
        },
    )
}
