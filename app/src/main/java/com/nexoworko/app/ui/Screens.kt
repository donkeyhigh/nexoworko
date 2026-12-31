package com.nexoworko.app.ui

import com.nexoworko.app.data.Units
import com.nexoworko.app.data.WorkoutLog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.IconButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import com.nexoworko.app.data.Risk
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Equipment
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.Goal

import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.HowTos
import com.nexoworko.app.data.Moves
import com.nexoworko.app.data.PlanMaker
import com.nexoworko.app.data.WeekDay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.Quotes
import com.nexoworko.app.data.Reading
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Settings
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.formatSeconds
import com.nexoworko.app.data.signed
import com.nexoworko.app.data.toDate
import com.nexoworko.app.data.trim
import com.nexoworko.app.data.weekStart
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val shortDay = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
fun LocalDate.pretty(): String = when (this) {
    LocalDate.now() -> "Today"
    LocalDate.now().minusDays(1) -> "Yesterday"
    else -> format(dayFormat)
}

private val pad = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp)

@Composable
private fun Page(state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) =
    LazyColumn(Modifier.fillMaxSize(), state, contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

// ---- Home ----------------------------------------------------------------------------------------------------------

/** Where the rest of the start screen begins, after the header, the log and the arrow. */
private const val MORE = 3

@Composable
fun HomeScreen(vm: GymViewModel, data: GymData, ui: WorkoutUi, picked: String?, onPicked: (String?) -> Unit, onMic: () -> Unit, onTeach: (String) -> Unit, onGuide: () -> Unit, onWorkout: () -> Unit, onSession: (Long) -> Unit, onInjuries: () -> Unit, onSettings: () -> Unit, onCoach: () -> Unit, onWeek: () -> Unit, onBody: () -> Unit, onFasting: () -> Unit, onLog: () -> Unit, onPlans: () -> Unit, onNeedNotifications: () -> Unit) {
    val fasted = data.fast != null
    val active = data.active
    val weeks = remember(data) { Stats.weekly(data.sets, data::factor, LocalDate.now(), 2) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var folding by remember { mutableStateOf(Folding(vm.expanded)) }
    Page(list) {
        item {
            val listed = remember(data) { WorkoutLog.current(System.currentTimeMillis(), data.sessions) { data.setsBySession[it].orEmpty() }?.let { data.setsBySession[it.id] }.orEmpty().map { it.exerciseId }.toSet() }
            HomeHeader(vm, folding.anyOpen(listed), { vm.expanded = it; folding = Folding(it) }, onSettings)
        }
        item(key = "log") { LogPanel(vm, data, ui, folding, { folding = folding.toggle(it) }, picked, onPicked, onMic, onTeach, onGuide, onWorkout, onSession, onLog) }
        // Everything else is one tap or a swipe further down.
        item {
            Box(Modifier.fillMaxWidth().padding(bottom = 12.dp), contentAlignment = Alignment.Center) {
                IconButton({ scope.launch { list.animateScrollToItem(MORE) } }, Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF333844))) { Icon(Icons.Filled.KeyboardArrowDown, "Workouts, fasting, plans and more", Modifier.size(28.dp), tint = Ink) }
            }
        }
        item { UpdateCard(vm, always = false) }
        if (active == null) item {
            BigButton(
                "START WORKOUT", { vm.startWorkout(fasted); onWorkout() },
                Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, color = Accent, height = 96.dp, fontSize = 26.sp,
                sub = data.todos.size.takeIf { it > 0 }?.let { n -> if (n == 1) "1 exercise on your list" else "$n exercises on your list" },
            )
        }
        item { FastButton(vm, data, onNeedNotifications, onFasting) }
        data.today()?.let { day -> item { TodayCard(vm, data, day, onWeek, if (active != null) null else ({ vm.startWorkout(fasted, day.plan()); onWorkout() })) } }
        // The plan ends with the goal, so ask for a new one.
        if (data.week.isNotEmpty() && data.bodyGoal.let { it != null && it.endDay < LocalDate.now().toEpochDay() }) item { BodyGoalCard(data, onBody) }
        item { BigButton("AI COACH", onCoach, Modifier.fillMaxWidth(), icon = Icons.Filled.AutoAwesome, sub = if (data.week.isEmpty()) "get a week plan, or ask for advice" else "change your week, or ask for advice") }
        // Right after a workout is when it is fun to show it.
        val done = data.sessions.firstOrNull()?.takeIf { active == null && (it.endedAt ?: 0) > System.currentTimeMillis() - 3 * 3_600_000 }
        if (done != null && data.setsBySession[done.id].orEmpty().any { !it.warmup }) item { ShareButton(data, done.id, "SHARE THE WORKOUT") }
        if (data.injuries.isNotEmpty()) item {
            RowCard(onInjuries) {
                Column(Modifier.weight(1f)) {
                    Text("⚠ " + data.injuries.joinToString(", ") { it.title }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Warm)
                    Text("What to swap, and what to do instead", fontSize = 16.sp, color = Muted)
                }
            }
        }
        item { QuoteCard() }
        item {
            val (before, now) = weeks
            Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Show the training log", onClick = onLog)) {
                Row { Text("This week", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted); Text("Training log ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool) }
                Row {
                    Stat("${now.sessions}", "workouts", Modifier.weight(0.8f))
                    Stat("${now.sets}", "sets", Modifier.weight(0.8f))
                    Stat(Units.total(now.volume), "lifted", Modifier.weight(1.2f))
                }
                if (before.volume > 0) {
                    val d = now.volume - before.volume
                    // Mid-week a bare minus would only be discouraging, so show the target instead.
                    Text(
                        if (d >= 0) "+${Units.roundMass(d)} vs last week" else "Last week ${Units.total(before.volume)} · ${Units.total(-d)} to go",
                        fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (d >= 0) Accent else Muted,
                    )
                }
            }
        }
        if (active == null) {
            item { Heading("Start from a plan") }
            items(data.plans.chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { p ->
                        BigButton(p.name, { vm.startWorkout(fasted, p); onWorkout() }, Modifier.weight(1f), height = 80.dp, sub = "${p.exerciseIds.size} exercises")
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
            item { BigButton("MY PLANS", onPlans, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp, icon = Icons.Filled.Edit, sub = "make, change and copy plans") }
        }
    }
}

/** Below the start button on purpose: quotes vary in length and must not move it. */
@Composable
private fun QuoteCard() {
    val today = LocalDate.now()
    var skip by rememberSaveable(today.toString()) { mutableIntStateOf(0) }
    val q = Quotes.forDay(today, skip)
    Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Show another quote") { skip++ }) {
        Text("Quote of the day", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Muted)
        Text("“${q.text}”", fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
        Text(q.credit, fontSize = 16.sp, color = Accent)
    }
}

@Composable
fun SessionRow(data: GymData, id: Long, onClick: () -> Unit) {
    val s = data.sessionById[id] ?: return
    val sets = data.setsBySession[id].orEmpty()
    RowCard(onClick) {
        Column(Modifier.weight(1f)) {
            Text(s.startedAt.toDate().pretty() + if (s.name.isNotEmpty()) " · ${s.name}" else "", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(data.clock(id, androidx.compose.ui.platform.LocalContext.current), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Cool)
            Text(
                sets.map { it.exerciseId }.distinct().mapNotNull { data.exerciseById[it]?.name }.joinToString(", ").ifEmpty { "No sets" },
                fontSize = 16.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (s.fasted) Text("FASTED", Modifier.padding(start = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.Black, color = Cool)
    }
}

// ---- Exercise browser and picker -------------------------------------------------------------------------------------

@Composable
fun ExercisesScreen(data: GymData, vm: GymViewModel, picking: Boolean, onBack: (() -> Unit)?, onInjuries: () -> Unit = {}, onKit: () -> Unit = {}, onHow: ((String) -> Unit)? = null, onExercise: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var muscle by rememberSaveable { mutableStateOf<String?>(null) }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var home by rememberSaveable { mutableStateOf(false) }
    var own by rememberSaveable { mutableStateOf(false) }
    val mine = remember(data.exercises) { data.exercises.filter { it.id.startsWith("custom-") } }
    var starred by rememberSaveable { mutableStateOf(false) }
    val filtered = muscle != null || equipment != null || home || own || starred
    val recent = remember(data) { data.sets.asReversed().map { it.exerciseId }.distinct().mapNotNull(data.exerciseById::get).filter(data.kit::has).filter { it.id !in data.favourites }.take(3) }
    val favourites = remember(data) { data.shortcuts(data.favourites.size) }
    val clear = { muscle = null; equipment = null; home = false; own = false; starred = false; searching = false; query = "" }

    // The ones there is no equipment for can still be found.
    var all by rememberSaveable { mutableStateOf(false) }
    // A tap on a star does not move the line under the finger; the order is made anew the next time.
    val first = remember(query, muscle, equipment, home, own, starred) { data.favourites }
    val found = remember(data.exercises, query, muscle, equipment, home, own, starred) {
        val words = query.lowercase().split(" ", "-").filter { it.isNotBlank() }
        data.exercises.filter { e ->
            (!home || e.id in Moves.home) && (!own || e.id.startsWith("custom-")) && (!starred || e.id in first) && (muscle == null || e.muscle.name == muscle) && (equipment == null || e.equipment.name == equipment) &&
                words.all { w -> (listOf(e.name, e.muscle.label, e.muscle.group, e.equipment.label) + e.aliases).any { it.lowercase().contains(w) } }
        }.sortedWith(compareBy({ it.id !in first }, { it.name }))
    }
    val list = if (all) found else found.filter(data.kit::has)

    androidx.activity.compose.BackHandler(filtered || searching) { clear() }
    Page {
        item {
            val title = muscle?.let { Muscle.valueOf(it).label } ?: equipment?.let { Equipment.valueOf(it).label } ?: if (home) "At home" else if (own) "My own" else if (starred) "Favorites" else if (picking) "Pick exercise" else "Exercises"
            Title(title, if (filtered || searching) ({ clear() }) else onBack) {
                if (!searching) IconTile(Icons.Filled.Search, "Search", { searching = true })
            }
        }
        if (searching) item {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().height(72.dp).focusRequester(focus), singleLine = true, textStyle = TextStyle(fontSize = 22.sp, color = Ink),
                placeholder = { Text("Exercise or muscle", fontSize = 20.sp) }, shape = RoundedCornerShape(20.dp),
                trailingIcon = { if (query.isNotEmpty()) IconTile(Icons.Filled.Close, "Clear", { query = "" }, color = Color.Transparent) },
            )
        }
        if (filtered || (searching && query.isNotBlank())) {
            if (home) item { Text("No equipment, or just a wall or a chair." + if (picking) "" else " Tap one to see how it is done.", fontSize = 17.sp, color = Muted) }
            if (home) list.groupBy { it.muscle }.toSortedMap().forEach { (m, some) ->
                item(key = "h" + m.name) { Heading(m.label) }
                items(some, key = { it.id }) { e -> ExerciseRow(vm, data, e, onHow) { onExercise(e.id) } }
            } else items(list, key = { it.id }) { e -> ExerciseRow(vm, data, e, onHow) { onExercise(e.id) } }
            val hidden = found.count { !data.kit.has(it) }
            if (hidden > 0) item { BigButton(if (all) "ONLY MY EQUIPMENT" else "SHOW $hidden MORE", { all = !all }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 17.sp, sub = if (all) null else "that need other equipment") }
            if (found.isEmpty()) item { Text("Nothing matches. You can add it yourself.", fontSize = 18.sp, color = Muted) }
            item { BigButton("ADD NEW EXERCISE", { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add) }
        } else {
            // With the equipment there is, like the rest of the page. The button shows them all.
            val fit = favourites.filter(data.kit::has).take(4)
            if (favourites.isNotEmpty()) {
                items(fit, key = { "f" + it.id }) { e -> ExerciseRow(vm, data, e, onHow) { onExercise(e.id) } }
                item { BigButton("FAVORITES", { starred = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Star, sub = if (favourites.size == 1) "only the one with a star" else "only the ${favourites.size} with a star") }
            }
            if (!picking) item { BigButton("SOMETHING HURTS?", onInjuries, Modifier.fillMaxWidth(), icon = Icons.Filled.Healing, sub = "see what to swap") }
            if (!picking) item { BigButton("MY EQUIPMENT", onKit, Modifier.fillMaxWidth(), icon = Icons.Filled.FitnessCenter, sub = if (data.kit.on) "${data.usable.size} exercises fit" else "show only what you can do") }
            if (mine.isNotEmpty()) item { BigButton("MY OWN", { own = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Edit, sub = if (mine.size == 1) "the exercise you made" else "the ${mine.size} exercises you made") }
            item { BigButton("AT HOME", { home = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Home, sub = "no equipment needed") }
            if (recent.isNotEmpty()) {
                item { Heading("Recent") }
                items(recent, key = { "r" + it.id }) { e -> ExerciseRow(vm, data, e, onHow) { onExercise(e.id) } }
            }
            Muscle.entries.groupBy { it.group }.forEach { (group, muscles) ->
                item { Heading(group) }
                items(muscles.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { m -> BigButton(m.label, { muscle = m.name }, Modifier.weight(1f), height = 80.dp) }
                    }
                }
            }
            item { Heading("By equipment") }
            items(Equipment.entries.filter { q -> q != Equipment.CARDIO && data.usable.any { it.equipment == q } }.chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { q -> BigButton(q.label, { equipment = q.name }, Modifier.weight(1f), color = Card) }
                }
            }
            item { BigButton("ADD NEW EXERCISE", { adding = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add) }
        }
    }
    if (adding) AddExerciseDialog(query, muscle, onClose = { adding = false }) { name, m, e -> adding = false; vm.addExercise(name, m, e, onExercise) }
}

@Composable
private fun ExerciseRow(vm: GymViewModel?, data: GymData, e: Exercise, onHow: ((String) -> Unit)? = null, onClick: () -> Unit) = RowCard(onClick) {
    val best = remember(data.sets, e.id) { Stats.best(data.setsByExercise[e.id].orEmpty()) }
    Column(Modifier.weight(1f)) {
        Text(e.name, fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
        Text(e.about, fontSize = 15.sp, color = Muted)
        if (data.risk(e) != Risk.OK) Text("⚠ ${data.warning(e)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (data.risk(e) == Risk.AVOID) Danger else Warm)
    }
    if (best != null) Text(best.describe(e.kind), Modifier.padding(start = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Accent)
    // Where a tap picks the exercise, the explanation needs its own button.
    if (onHow != null && e.id in HowTos.all) IconTile(Icons.Filled.QuestionMark, "How to do ${e.name}", { onHow(e.id) }, Modifier.padding(start = 8.dp))
    if (vm != null) StarTile(e.name, e.id in data.favourites, Modifier.padding(start = 4.dp), Color.Transparent) { vm.setFavourite(e.id, it) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExerciseDialog(initial: String, initialMuscle: String?, old: Exercise? = null, problem: (String, Muscle, Equipment) -> String? = { _, _, _ -> null }, onClose: () -> Unit, onAdd: (String, Muscle, Equipment) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    var muscle by remember { mutableStateOf(initialMuscle?.let(Muscle::valueOf) ?: Muscle.CHEST) }
    var equipment by remember { mutableStateOf(old?.equipment ?: Equipment.MACHINE) }
    val wrong = problem(name, muscle, equipment)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (old == null) "New exercise" else "Change the exercise", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") }, textStyle = TextStyle(fontSize = 20.sp, color = Ink))
                if (wrong != null) Text(wrong, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Warm)
                Heading("Muscle")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Muscle.entries.forEach { m -> Choice(m.label, m == muscle) { muscle = m; if (m == Muscle.CARDIO) equipment = Equipment.CARDIO } }
                }
                Heading("Equipment")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Equipment.entries.forEach { q -> Choice(q.label, q == equipment) { equipment = q } }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("CANCEL", onClose, Modifier.weight(1f), fontSize = 17.sp)
                BigButton(if (old == null) "ADD" else "SAVE", { onAdd(name, muscle, equipment) }, Modifier.weight(1f), color = Accent, enabled = name.isNotBlank() && wrong == null)
            }
        },
    )
}

@Composable
fun Choice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    BigButton(if (selected) "✓ $label" else label, onClick, modifier, color = if (selected) Accent else CardHigh, height = 60.dp, fontSize = 17.sp)

// ---- One exercise ----------------------------------------------------------------------------------------------------

@Composable
fun ExerciseDetailScreen(vm: GymViewModel, data: GymData, id: String, onBack: () -> Unit, onSession: (Long) -> Unit) {
    val e = data.exerciseById[id] ?: return
    val history = remember(data, id) { data.history(e) }
    val sets = data.setsByExercise[id].orEmpty()
    val weeks = remember(data, id) { Stats.weekly(sets, data::factor, LocalDate.now(), 8) }
    val timed = e.kind == Kind.TIMED || e.kind == Kind.CARDIO
    val own = id.startsWith("custom-")
    var changing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var reach by rememberSaveable { mutableStateOf(Reach.HALF) }
    if (changing) AddExerciseDialog(e.name, e.muscle.name, e, { n, m, q -> vm.exerciseProblem(id, n, m, q) }, { changing = false }) { n, m, q -> changing = false; vm.changeExercise(id, n, m, q) }
    if (moving) ExerciseDialog(data, "Which one instead?", { it.kind == e.kind && it.id != id }, { moving = false }) { moving = false; onBack(); vm.deleteExercise(id, it) }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete ${e.name}?", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = { Text((if (sets.isEmpty()) "Nothing is logged for it." else "${sets.size} ${if (sets.size == 1) "set is" else "sets are"} logged for it.") + " It also leaves your plans and your week.", fontSize = 18.sp) },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sets.isNotEmpty()) BigButton("KEEP THE SETS", { deleting = false; moving = true }, Modifier.fillMaxWidth(), color = Accent, sub = "move them to another exercise")
                BigButton(if (sets.isEmpty()) "DELETE" else "DELETE IT ALL", { deleting = false; onBack(); vm.deleteExercise(id, null) }, Modifier.fillMaxWidth(), color = Danger)
                BigButton("CANCEL", { deleting = false }, Modifier.fillMaxWidth())
            }
        },
    )
    Page {
        item { Title(e.name, onBack) { if (own) IconTile(Icons.Filled.Edit, "Change the exercise", { changing = true }); StarTile(e.name, id in data.favourites) { vm.setFavourite(id, it) } } }
        item { Text((if (own) "Your own · " else "") + e.about + if (e.loadFactor == 2) " · weight per hand" else "", fontSize = 17.sp, color = Muted) }
        item { HowToPanel(e) }
        item {
            var resting by remember { mutableStateOf(false) }
            var noting by remember { mutableStateOf(false) }
            var aiming by remember { mutableStateOf(false) }
            var listing by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!data.kit.has(e)) Panel {
                    Text("Needs ${data.kit.missing(e).joinToString(" and ") { it.label.lowercase() }}", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Warm)
                    Text("Not ticked under My equipment.", fontSize = 16.sp, color = Muted)
                    data.replacements(e).take(3).takeIf { it.isNotEmpty() }?.let { Text("Instead: " + it.joinToString(", ") { a -> a.name }, fontSize = 17.sp) }
                }
                if (data.risk(e) != Risk.OK) Panel {
                    Text("⚠ ${data.warning(e)}", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (data.risk(e) == Risk.AVOID) Danger else Warm)
                    data.alternatives(e).takeIf { it.isNotEmpty() }?.let { Text("Instead: " + it.joinToString(", ") { a -> a.name }, fontSize = 17.sp) }
                }
                data.pain.filter { it.exerciseId == id }.forEach { n ->
                    RowCard({}) {
                        Column(Modifier.weight(1f)) {
                            Text(n.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Warm)
                            Text(n.createdAt.toDate().pretty(), fontSize = 15.sp, color = Muted)
                        }
                        IconTile(Icons.Filled.Delete, "Delete note", { vm.deletePain(n.id) })
                    }
                }
                val listed = data.todo(id)?.takeUnless(data::isDone)
                BigButton("LOG OR ADD", { listing = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent, sub = listed?.let { "on your list: ${it.describe(e.kind)}" } ?: "done already, or to do later")
                if (listing) DoneDialog(vm, data, e) { listing = false }
                val goal = data.goals[id]
                if (goal != null) GoalPanel(e.name, goal, sets, showName = false) { aiming = true }
                else BigButton("SET A GOAL", { aiming = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Flag)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (e.kind != Kind.CARDIO) BigButton("REST ${formatSeconds(vm.restFor(id))}", { resting = true }, Modifier.weight(1f), fontSize = 17.sp, sub = if (id in data.rests) "own rest" else "common rest")
                    BigButton("PAIN NOTE", { noting = true }, Modifier.weight(1f), fontSize = 17.sp, sub = "for next time")
                }
            }
            if (resting) RestDialog(vm, data, e) { resting = false }
            if (aiming) GoalDialog(e, data.goals[id], sets, { aiming = false }, { vm.deleteGoal(id); aiming = false }) { vm.setGoal(it); aiming = false }
            if (noting) {
                var text by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { noting = false },
                    title = { Text("What hurts?", fontSize = 24.sp, fontWeight = FontWeight.Black) },
                    text = { OutlinedTextField(text, { text = it.take(120) }, Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = 20.sp, color = Ink)) },
                    confirmButton = { BigButton("SAVE", { vm.addPain(id, text); noting = false }, Modifier.fillMaxWidth(), color = Accent) },
                )
            }
        }
        if (own) item { BigButton("DELETE THE EXERCISE", { deleting = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Delete, color = Card, contentColor = Danger, fontSize = 18.sp) }
        if (history.isEmpty()) {
            item { Panel { Text("Nothing logged yet", fontSize = 22.sp, fontWeight = FontWeight.Bold); Text("Your records, weekly averages and progress show up here.", fontSize = 17.sp, color = Muted) } }
            return@Page
        }
        item {
            Panel {
                Row {
                    Stat(Stats.best(sets)?.describe(e.kind) ?: "—", "best set", Modifier.weight(1.3f), Accent)
                    val rm = sets.filter { !it.warmup }.maxOfOrNull(Stats::oneRepMax) ?: 0.0
                    if (rm > 0) Stat(Units.roundMass(rm), "estimated 1 rep max", Modifier.weight(1f))
                }
            }
        }
        val points = history.asReversed().mapNotNull { h ->
            h.best?.let { h.date.toDate() to when {
                e.kind == Kind.CARDIO && it.distanceKm > 0 -> Units.shownDistance(it.distanceKm)
                timed -> it.seconds / 60.0
                it.weightKg > 0 -> Units.shown(it.weightKg)
                else -> it.reps.toDouble()
            } }
        }
        val today = LocalDate.now()
        val since = when (reach) { Reach.WEEKS -> today.minusWeeks(8); Reach.HALF -> today.minusMonths(6); Reach.YEAR -> today.minusYears(1); Reach.ALL -> points.firstOrNull()?.first ?: today }
        val seen = points.filter { it.first >= since }
        if (points.size > 1) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Reaches(reach) { reach = it }
                Panel {
                    Text("Best set per workout", fontSize = 17.sp, color = Muted)
                    if (seen.size > 1) LineChart(seen) else Text("The graph needs two workouts in this time.", fontSize = 17.sp)
                }
            }
        }
        if (!timed) item {
            Panel {
                Text("Weekly average", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
                val shown = weeks.filter { it.sets > 0 }.asReversed()
                if (shown.isEmpty()) Text("Nothing in the last 8 weeks", fontSize = 17.sp)
                shown.forEachIndexed { i, w ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (w.week == LocalDate.now().weekStart()) "This week" else w.week.format(shortDay), Modifier.weight(1f), fontSize = 17.sp)
                        Text("${Units.mass((w.averageWeight * 10).roundToInt() / 10.0)} × ${((w.averageReps * 10).roundToInt() / 10.0).trim()}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        val d = shown.getOrNull(i + 1)?.let { w.averageWeight - it.averageWeight }
                        Text(d?.let { ((Units.shown(it) * 10).roundToInt() / 10.0).signed() }.orEmpty(), Modifier.padding(start = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = deltaColor(d ?: 0.0))
                    }
                }
            }
        }
        val fasted = history.filter { it.fasted }.mapNotNull { it.best?.weightKg }
        val fed = history.filter { !it.fasted }.mapNotNull { it.best?.weightKg }
        if (!timed && fasted.isNotEmpty() && fed.isNotEmpty() && fasted.max() > 0) item {
            Panel {
                Text("Average best set", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
                Row {
                    Stat(Units.mass((fasted.average() * 10).roundToInt() / 10.0), "fasted (${fasted.size})", Modifier.weight(1f), Cool)
                    Stat(Units.mass((fed.average() * 10).roundToInt() / 10.0), "not fasted (${fed.size})", Modifier.weight(1f))
                }
            }
        }
        item { Heading("History") }
        items(history.size, key = { history[it].sessionId }) { i ->
            val h = history[i]
            RowCard({ onSession(h.sessionId) }) {
                Column(Modifier.weight(1f)) {
                    Text(h.date.toDate().pretty() + if (h.fasted) " · fasted" else "", fontSize = 17.sp, color = Muted)
                    Text(colored(h.sets, e.kind), fontSize = 19.sp)
                }
                history.getOrNull(i + 1)?.let { DeltaText(Stats.delta(h, it), e.kind) }
            }
        }
    }
}

@Composable
private fun DeltaText(d: com.nexoworko.app.data.Delta, kind: Kind) {
    val lines = when (kind) {
        Kind.TIMED -> listOf(d.seconds.toDouble() to "${d.seconds.toDouble().signed()} s")
        Kind.CARDIO -> listOf(d.seconds.toDouble() to "${(d.seconds / 60.0).signed()} min", d.distanceKm to Units.lengthChange(d.distanceKm))
        else -> listOf(d.weight to Units.massChange(d.weight), d.reps.toDouble() to "${d.reps.toDouble().signed()} reps")
    }
    Column(Modifier.padding(start = 10.dp), horizontalAlignment = Alignment.End) {
        lines.forEach { (v, t) -> Text(t, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = deltaColor(v)) }
    }
}

/** [goal] is drawn as a line across. Without a [range] the scale follows the points. */
@Composable
internal fun LineChart(points: List<Pair<LocalDate, Double>>, goal: Double? = null, range: ClosedFloatingPointRange<Double>? = null) {
    val lo = range?.start ?: minOf(points.minOf { it.second }, goal ?: Double.MAX_VALUE)
    val hi = range?.endInclusive ?: maxOf(points.maxOf { it.second }, goal ?: -Double.MAX_VALUE)
    val firstDay = points.first().first.toEpochDay()
    val days = points.last().first.toEpochDay() - firstDay
    val span = (hi - lo).takeIf { it > 0 } ?: 1.0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.height(130.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(hi.trim(), fontSize = 15.sp, color = Muted)
            if (hi > lo) Text(lo.trim(), fontSize = 15.sp, color = Muted)
        }
        Canvas(Modifier.weight(1f).height(130.dp).padding(horizontal = 12.dp, vertical = 10.dp).semantics { contentDescription = "From ${points.first().second.trim()} to ${points.last().second.trim()}" }) {
            fun up(v: Double) = if (hi == lo) size.height / 2 else (size.height * (1 - (v - lo) / span)).toFloat()
            // Placed by date, so a long break looks like one.
            fun at(i: Int) = Offset(if (days > 0) size.width * (points[i].first.toEpochDay() - firstDay) / days else size.width * i / (points.size - 1), up(points[i].second))
            if (goal != null) drawLine(Cool, Offset(0f, up(goal)), Offset(size.width, up(goal)), 4f)
            val path = Path().apply { points.indices.forEach { i -> at(i).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            drawPath(path, Accent, style = Stroke(6f))
            points.indices.forEach { drawCircle(Accent, if (it == points.lastIndex) 13f else 7f, at(it)) }
        }
    }
    Row { Text(points.first().first.format(shortDay), Modifier.weight(1f), fontSize = 15.sp, color = Muted); Text(points.last().first.format(shortDay), fontSize = 15.sp, color = Muted) }
}

// ---- Calendar --------------------------------------------------------------------------------------------------------

@Composable
fun CalendarScreen(vm: GymViewModel, data: GymData, settings: Settings, onSync: () -> Unit, onWeek: () -> Unit, onStart: (WeekDay) -> Unit, onFasting: () -> Unit, onLog: () -> Unit, onExercise: (String) -> Unit, onSession: (Long) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selected by rememberSaveable { mutableStateOf(today.toString()) }
    val ym = YearMonth.parse(month)
    val chosen = LocalDate.parse(selected)
    val now = System.currentTimeMillis()
    val byDay = remember(data.sessions) { data.sessions.groupBy { it.startedAt.toDate() } }
    Page {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month", { month = ym.minusMonths(1).toString() })
                Text(ym.format(monthFormat), Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                IconTile(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month", { month = ym.plusMonths(1).toString() })
            }
        }
        item {
            Panel(padding = PaddingValues(8.dp)) {
                Row { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), fontSize = 16.sp, color = Muted, textAlign = TextAlign.Center) } }
                val offset = ym.atDay(1).dayOfWeek.value - 1
                val rows = (offset + ym.lengthOfMonth() + 6) / 7
                repeat(rows) { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(7) { c ->
                            val n = r * 7 + c - offset + 1
                            if (n !in 1..ym.lengthOfMonth()) Box(Modifier.weight(1f).height(50.dp))
                            else {
                                val day = ym.atDay(n)
                                // A workout that was opened and never used is no training.
                                val done = byDay[day]?.filter { data.setsBySession[it.id].orEmpty().isNotEmpty() }?.takeIf { it.isNotEmpty() }
                                val planned = done == null && !day.isBefore(today) &&
                                    if (data.week.isEmpty()) settings.remindersOn && day.dayOfWeek.value in settings.trainingDays
                                    else PlanMaker.on(day, data.week, data.bodyGoal)?.list?.isNotEmpty() == true
                                val goalDay = data.bodyGoal?.endDay == day.toEpochDay()
                                val fasts = if (day.isAfter(today)) emptyList() else Fasting.hours(day, data.fasts, now)
                                Box(
                                    Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp))
                                        .background(when { done == null -> CardHigh.copy(alpha = 0.45f); done.any { it.fasted } -> Cool; else -> Accent })
                                        .then(if (day == chosen) Modifier.border(3.dp, Ink, RoundedCornerShape(14.dp)) else Modifier)
                                        .clickable { selected = day.toString() }
                                        .semantics { contentDescription = "${day.format(dayFormat)}${if (done != null) ", trained" else if (planned) ", planned" else ""}${if (goalDay) ", goal day" else ""}${if (fasts.isNotEmpty()) ", fasted ${fasts.joinToString(" and ")} hours" else ""}" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (fasts.isNotEmpty()) Text(
                                        "${fasts.sum()}h", Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp), fontSize = 13.sp, lineHeight = 15.sp,
                                        fontWeight = FontWeight.Bold, maxLines = 1, color = if (done != null) OnAccent else Cool,
                                    )
                                    Text("$n", Modifier.padding(bottom = if (fasts.isEmpty()) 0.dp else 14.dp), fontSize = 19.sp, fontWeight = if (day == today) FontWeight.Black else FontWeight.Medium, color = if (done != null) OnAccent else Ink)
                                    if (goalDay) Icon(Icons.Filled.Flag, null, Modifier.align(Alignment.TopEnd).padding(3.dp).size(15.dp), tint = if (done != null) OnAccent else Accent)
                                    if (planned) Box(Modifier.align(if (fasts.isEmpty()) Alignment.BottomCenter else Alignment.TopStart).padding(5.dp).size(7.dp).clip(CircleShape).background(Warm))
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Legend(Accent, "Trained"); Legend(Cool, "Trained fasted")
                if (settings.remindersOn || data.week.isNotEmpty()) Legend(Warm, "Planned")
            }
            if (data.fasts.isNotEmpty()) Text("16h is how long you fasted, on the day the fast ended", Modifier.padding(top = 4.dp), fontSize = 15.sp, color = Muted)
        }
        item { Heading(chosen.pretty()) }
        val sessions = byDay[chosen].orEmpty()
        val plan = if (chosen.isBefore(today)) null else PlanMaker.on(chosen, data.week, data.bodyGoal)
        if (sessions.isEmpty() && plan == null) item { Text(if (chosen.isAfter(today)) "Nothing yet" else "Rest day", fontSize = 20.sp) }
        val fasted = Fasting.total(Fasting.bounds(chosen, chosen.plusDays(1)), data.fasts, now)
        if (fasted > 0) item {
            RowCard(onFasting) {
                Text("Fasted ${Fasting.describe(fasted)}", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Cool)
                Text("Change ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool)
            }
        }
        items(sessions, key = { it.id }) { SessionRow(data, it.id) { onSession(it.id) } }
        if (plan != null) item { DayPlan(data, plan, chosen, onWeek, if (chosen == today && data.active == null && plan.list.isNotEmpty()) ({ onStart(plan) }) else null) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!chosen.isAfter(today)) BigButton("ADD WORKOUT", { adding = true }, Modifier.weight(1f), fontSize = 17.sp, sub = "on this day")
                BigButton("TRAINING LOG", onLog, Modifier.weight(1f), fontSize = 17.sp, sub = "totals and history")
            }
        }
        item { MonthPanel(data, ym, onExercise) }
        item {
            val problem by vm.calendarProblem.collectAsStateWithLifecycle()
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToggleTile("Show in the phone's calendar", settings.calendarSync, { if (it) onSync() else vm.setCalendarSync(false) }, Modifier.fillMaxWidth(), sub = "Your workouts and plan, kept up to date")
                if (problem.isNotEmpty()) Text(problem, fontSize = 16.sp, color = Warm)
            }
        }
    }
    if (adding) WorkoutTimeDialog(null, chosen, { adding = false }) { start, end, name -> adding = false; vm.addWorkout(start, end ?: start, name, onSession) }
}

/** What to do on a day that is not over yet. */
@Composable
private fun DayPlan(data: GymData, plan: WeekDay, date: LocalDate, onWeek: () -> Unit, onStart: (() -> Unit)?) = Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Change the week plan", onClick = onWeek)) {
    Row {
        Text("Planned", Modifier.weight(1f), fontSize = 17.sp, color = Muted)
        Text("Change ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Cool)
    }
    Text(plan.title, fontSize = 22.sp, fontWeight = FontWeight.Black)
    if (plan.goal.isNotEmpty()) Text(plan.goal, fontSize = 18.sp)
    plan.list.forEach { i -> data.exerciseById[i.id]?.let { Text("${it.name} ${i.describe()}", fontSize = 17.sp, color = Muted) } }
    data.bodyGoal?.let { g ->
        val week = PlanMaker.measuring(date, g)
        val last = date.toEpochDay() == g.endDay
        if (week != null || last) Text(
            (if (last) "Goal day: " else "Measure after week $week. Aim for ") + PlanMaker.aim(date, g).joinToString(", ") { (m, v) -> "${m.label.lowercase()} ${m.describe(v)}" },
            Modifier.padding(top = 6.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Accent,
        )
    }
    if (onStart != null) BigButton("START", onStart, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, color = Accent, height = 64.dp)
}

@Composable
private fun Legend(color: Color, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(14.dp).clip(CircleShape).background(color)); Text(text, Modifier.padding(start = 6.dp), fontSize = 15.sp, color = Muted)
}

/** "Chest · Barbell", and only "Cardio" when both are the same. */
internal val Exercise.about get() = listOf(muscle.label, equipment.label).distinct().joinToString(" · ")

/** Makes a picture of the workout and hands it to the app the user picks. */
@Composable
private fun ShareButton(data: GymData, sessionId: Long, label: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    BigButton(label, {
        val card = ShareCard.of(data, sessionId) ?: return@BigButton
        busy = true
        scope.launch {
            failed = runCatching { SharePicture.send(context, card) }.isFailure
            busy = false
        }
    }, Modifier.fillMaxWidth(), icon = Icons.Filled.Share, enabled = !busy, sub = if (failed) "that failed, try again" else "a picture of what you lifted")
}

// ---- One session -----------------------------------------------------------------------------------------------------

@Composable
fun SessionScreen(vm: GymViewModel, data: GymData, id: Long, onBack: () -> Unit, onCopied: (Long) -> Unit, onExercise: (String) -> Unit) {
    val s = data.sessionById[id]
    // Undoing or deleting the last set takes the workout with it.
    if (s == null) { androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }; return }
    val sets = data.setsBySession[id].orEmpty()
    var again by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SetEntry?>(null) }
    var naming by remember { mutableStateOf(false) }
    var timing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<Exercise?>(null) }
    Page {
        item { Title(s.startedAt.toDate().pretty() + if (s.name.isNotEmpty()) " · ${s.name}" else "", onBack) { IconTile(Icons.Filled.Edit, "Change day, time and name", { timing = true }) } }
        item {
            Panel {
                Text(data.clock(id, androidx.compose.ui.platform.LocalContext.current), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Cool)
                Row {
                    val minutes = (((s.endedAt ?: System.currentTimeMillis()) - s.startedAt) / 60_000).toInt()
                    Stat("$minutes", "minutes", Modifier.weight(0.8f))
                    Stat("${sets.count { !it.warmup }}", "sets", Modifier.weight(0.7f))
                    Stat(Units.total(data.volume(sets)), "lifted", Modifier.weight(1.2f))
                }
            }
        }
        item { BigButton("ADD EXERCISE", { picking = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = if (sets.isEmpty()) Accent else CardHigh, sub = if (sets.isEmpty()) "what you did in this workout" else null) }
        if (sets.any { !it.warmup }) item { ShareButton(data, id, "SHARE") }
        item { ToggleTile("Fasted session", s.fasted, { vm.setFasted(s, it) }) }
        sets.groupBy { it.exerciseId }.forEach { (exerciseId, list) ->
            val e = data.exerciseById[exerciseId]
            item(key = "h$exerciseId") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onExercise(exerciseId) }.padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e?.name ?: "Unknown exercise", fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
                        val context = androidx.compose.ui.platform.LocalContext.current
                        Text(listOf(list.first(), list.last()).map { it.createdAt.atClock(context) }.distinct().joinToString("–") + if (s.fasted) " · fasted" else "", fontSize = 15.sp, color = Muted)
                    }
                    if (e != null) {
                        val h = remember(data, exerciseId) { data.history(e) }
                        val i = h.indexOfFirst { it.sessionId == id }
                        h.getOrNull(i + 1)?.let { DeltaText(Stats.delta(h[i], it), e.kind) }
                        IconTile(Icons.Filled.Add, "Add sets of ${e.name}", { adding = e }, Modifier.padding(start = 10.dp))
                    }
                }
            }
            item(key = "s$exerciseId") { Panel(padding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) { SetLines(vm, e?.kind ?: Kind.WEIGHT, list, onEdit = { editing = it }) } }
        }
        val notes = data.notes.filter { it.sessionId == id }
        if (notes.isNotEmpty()) {
            item { Heading("Said, but not logged yet") }
            items(notes, key = { "n${it.id}" }) { n ->
                RowCard({}) {
                    Text("\"${n.text}\"", Modifier.weight(1f), fontSize = 18.sp)
                    IconTile(Icons.Filled.Delete, "Delete note", { vm.deleteNote(n.id) })
                }
            }
        }
        if (sets.isNotEmpty()) item { BigButton("LOG IT AGAIN", { again = true }, Modifier.fillMaxWidth().padding(top = 14.dp), icon = Icons.Filled.ContentCopy, sub = "the same workout, now or another day") }
        if (sets.isNotEmpty()) item { BigButton("SAVE AS PLAN", { naming = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Save) }
        item { BigButton("DELETE WORKOUT", { deleting = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Delete, color = Card, contentColor = Danger) }
    }
    if (again) WhenDialog("When did you do it again?", { again = false }) { at -> again = false; vm.copyWorkout(id, at, onCopied) }
    if (deleting) Confirm("Delete workout?", "All ${sets.size} sets are removed for good.", "DELETE", onNo = { deleting = false }) { deleting = false; onBack(); vm.deleteSession(id) }
    if (timing) WorkoutTimeDialog(s, s.startedAt.toDate(), { timing = false }) { start, end, name -> timing = false; vm.changeWorkout(s, start, end, name) }
    if (picking) ExerciseDialog(data, "What did you do?", onClose = { picking = false }) { picking = false; adding = it }
    adding?.let { e -> TodoDialog(data, e, { adding = null }, null) { vm.addSets(id, it); adding = null } }
    editing?.let { set -> EditSetDialog(data, set, sets.filter { it.exerciseId == set.exerciseId }, { list, to -> vm.moveSets(list, to); editing = null }, data.exerciseById[set.exerciseId]?.kind ?: Kind.WEIGHT, { editing = null }, { vm.deleteSet(set.id); editing = null }) { vm.updateSet(it); editing = null } }
    if (naming) {
        var name by remember { mutableStateOf(s.name) }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Name the plan", fontSize = 24.sp, fontWeight = FontWeight.Black) },
            text = { OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true, textStyle = TextStyle(fontSize = 22.sp, color = Ink)) },
            confirmButton = { BigButton("SAVE", { vm.savePlan(name, sets.map { it.exerciseId }.distinct()); naming = false }, Modifier.fillMaxWidth(), color = Accent) },
        )
    }
}

@Composable
internal fun EditSetDialog(data: GymData, set: SetEntry, siblings: List<SetEntry>, onMove: (List<SetEntry>, String) -> Unit, kind: Kind, onClose: () -> Unit, /** Null for a set that is not logged yet. */ onDelete: (() -> Unit)?, onSave: (SetEntry) -> Unit) {
    var weight by remember { mutableDoubleStateOf(set.weightKg) }
    var reps by remember { mutableIntStateOf(set.reps) }
    var seconds by remember { mutableIntStateOf(set.seconds) }
    var km by remember { mutableDoubleStateOf(set.distanceKm) }
    var warmup by remember { mutableStateOf(set.warmup) }
    var marks by remember { mutableIntStateOf(set.marks) }
    var picking by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf<Exercise?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (onDelete == null) "Add set" else "Edit set", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (kind != Kind.CARDIO) SmallStepper(Units.shown(weight).trim(), Units.weight.label, { weight = Units.stepMass(weight, false, 0.5, 1.0) }, { weight = Units.stepMass(weight, true, 0.5, 1.0) })
                if (kind == Kind.WEIGHT || kind == Kind.BODYWEIGHT) SmallStepper("$reps", "reps", { reps = (reps - 1).coerceAtLeast(1) }, { reps++ })
                else SmallStepper(formatSeconds(seconds), "time", { seconds = (seconds - 15).coerceAtLeast(0) }, { seconds += 15 })
                if (kind == Kind.CARDIO) SmallStepper(Units.shownDistance(km).trim(), Units.distance.label, { km = Units.stepLength(km, false) }, { km = Units.stepLength(km, true) })
                Choice("Warm-up", warmup, Modifier.fillMaxWidth()) { warmup = !warmup }
                SetTypes(marks) { type, on -> marks = SetType.with(marks, type, on) }
                if (onDelete != null) BigButton("WRONG EXERCISE?", { picking = true }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onDelete != null) BigButton("DELETE", onDelete, Modifier.weight(1f), fontSize = 17.sp, contentColor = Danger)
                BigButton(if (onDelete == null) "ADD" else "SAVE", { onSave(set.copy(weightKg = weight, reps = reps, seconds = seconds, distanceKm = km, warmup = warmup, marks = marks)) }, Modifier.weight(1f), color = Accent)
            }
        },
    )
    // Reps cannot become minutes, so only exercises that are counted the same way fit.
    if (picking) ExerciseDialog(data, "Which one was it?", { it.kind == kind && it.id != set.exerciseId }, { picking = false }) { picking = false; if (siblings.size > 1) wrong = it else onMove(listOf(set), it.id) }
    wrong?.let { e ->
        AlertDialog(
            onDismissRequest = { wrong = null },
            title = { Text("Move to ${e.name}", fontSize = 24.sp, fontWeight = FontWeight.Black) },
            text = null,
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("ONLY THIS SET", { onMove(listOf(set), e.id) }, Modifier.fillMaxWidth())
                    BigButton("ALL ${siblings.size} SETS", { onMove(siblings, e.id) }, Modifier.fillMaxWidth())
                }
            },
        )
    }
}

@Composable
fun SmallStepper(value: String, unit: String, minus: () -> Unit, plus: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconTile(Icons.Filled.Remove, "Less $unit", minus)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black)
            Text(unit, fontSize = 15.sp, color = Muted, textAlign = TextAlign.Center)
        }
        IconTile(Icons.Filled.Add, "More $unit", plus)
    }
}

// ---- Stats -----------------------------------------------------------------------------------------------------------

@Composable
fun StatsScreen(vm: GymViewModel, data: GymData, onBody: () -> Unit, onMeasure: () -> Unit, onRecords: () -> Unit, onReport: () -> Unit, onExercise: (String) -> Unit) {
    val today = LocalDate.now()
    val weeks = remember(data, today) { Stats.weekly(data.sets, data::factor, today, 2) }
    Page {
        item { Title("Progress") }
        item { BodyWeightPanel(vm, data, onMeasure) }
        item { BodyGoalCard(data, onBody) }
        item { BigButton("MONTHLY REPORT", onReport, Modifier.fillMaxWidth(), icon = Icons.Filled.CalendarMonth, sub = "training, fasting and weight") }
        if (data.sets.isEmpty()) {
            item { Panel { Icon(Icons.Filled.FitnessCenter, null, Modifier.size(48.dp), tint = Accent); Text("Log a workout to see your progress", fontSize = 22.sp, fontWeight = FontWeight.Bold) } }
            return@Page
        }
        val goals = data.goals.values.filter { it.exerciseId in data.exerciseById }
        if (goals.isNotEmpty()) {
            item { Heading("Goals") }
            items(goals, key = { "g" + it.exerciseId }) { g -> GoalPanel(data.exerciseById.getValue(g.exerciseId).name, g, data.setsByExercise[g.exerciseId].orEmpty(), showName = true) { onExercise(g.exerciseId) } }
        }
        val (last, now) = weeks.takeLast(2)
        item {
            Panel {
                Text("This week, compared with last week", fontSize = 17.sp, color = Muted)
                Compare("Workouts", "${now.sessions}", (now.sessions - last.sessions).toDouble())
                Compare("Sets", "${now.sets}", (now.sets - last.sets).toDouble())
                (now.volume - last.volume).let { d -> Compare("Weight lifted", Units.total(now.volume), d, (if (d < 0) "−" else "+") + Units.total(kotlin.math.abs(d))) }
                val records = remember(data, today) { Stats.recordsSince(data.sets, today.weekStart()).mapNotNull { data.exerciseById[it.exerciseId]?.name } }
                if (records.isNotEmpty()) Text("New records: ${records.joinToString(", ")}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Accent)
                val forgotten = remember(data, today) { Stats.forgotten(data.sets, { data.exerciseById[it]?.muscle }, today) }
                if (forgotten.isNotEmpty()) Text("Not trained yet: ${forgotten.joinToString(", ") { it.label.lowercase() }}", fontSize = 16.sp, color = Warm)
            }
        }
        item { BigButton("RECORDS", onRecords, Modifier.fillMaxWidth(), icon = Icons.Filled.EmojiEvents, sub = "newest, and best of each") }
        item { ReachPanels(data) }
        item { Heading("Your lifts") }
        items(data.sets.asReversed().map { it.exerciseId }.distinct().mapNotNull(data.exerciseById::get), key = { it.id }) { e -> ExerciseRow(null, data, e) { onExercise(e.id) } }
    }
}

@Composable
private fun GoalPanel(name: String, g: Goal, sets: List<SetEntry>, showName: Boolean, onClick: () -> Unit) {
    val done = g.reached(sets)
    Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = if (showName) "Show exercise" else "Change goal", onClick = onClick)) {
        Text(if (showName) name else "Goal", fontSize = 17.sp, color = Muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.describe(), Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text(if (done) "✓ REACHED" else g.left(sets), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (done) Accent else Cool)
        }
        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(CardHigh)) {
            Box(Modifier.fillMaxWidth(g.progress(sets)).height(14.dp).clip(RoundedCornerShape(7.dp)).background(if (done) Accent else Cool))
        }
        if (done) Text("Tap to aim higher".takeIf { !showName } ?: "Time for a new one?", fontSize = 16.sp, color = Muted)
    }
}

@Composable
private fun GoalDialog(e: Exercise, old: Goal?, sets: List<SetEntry>, onClose: () -> Unit, onDelete: () -> Unit, onSave: (Goal) -> Unit) {
    val best = remember { Stats.best(sets) }
    val step = if (Units.weight == com.nexoworko.app.data.WeightUnit.KG) 2.5 else 5.0
    // Starts a little above the best so far, on a weight that can be loaded.
    val start = remember { Units.kg(kotlin.math.ceil(Units.shown((best?.weightKg ?: 0.0) * 1.05) / step) * step) }
    var weight by remember { mutableDoubleStateOf(old?.weightKg ?: if (e.kind == Kind.WEIGHT) start.takeIf { it > 0 } ?: Units.kg(step * 16) else 0.0) }
    var reps by remember { mutableIntStateOf(old?.reps ?: if (e.kind == Kind.BODYWEIGHT) (best?.reps ?: 8) + 2 else 1) }
    var seconds by remember { mutableIntStateOf(old?.seconds ?: if (e.kind == Kind.TIMED) (best?.seconds ?: 50) / 10 * 10 + 10 else 0) }
    var km by remember { mutableDoubleStateOf(old?.distanceKm ?: if (e.kind == Kind.CARDIO) Units.stepLength(best?.distanceKm ?: 4.0, true) else 0.0) }
    val goal = Goal(e.id, weight, reps = if (e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT) reps else 0, seconds = seconds, distanceKm = km, createdAt = System.currentTimeMillis())
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Goal for ${e.name}", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (e.kind != Kind.CARDIO) SmallStepper(Units.shown(weight).trim(), Units.weight.label + if (e.kind == Kind.BODYWEIGHT) " added" else if (e.loadFactor == 2) " per hand" else "", { weight = Units.stepMass(weight, false, 2.5, 5.0).coerceAtLeast(if (e.kind == Kind.WEIGHT) Units.kg(step) else 0.0) }, { weight = Units.stepMass(weight, true, 2.5, 5.0).coerceAtMost(700.0) })
                if (e.kind == Kind.WEIGHT || e.kind == Kind.BODYWEIGHT) SmallStepper("$reps", if (reps == 1) "rep" else "reps", { reps = (reps - 1).coerceAtLeast(1) }, { reps = (reps + 1).coerceAtMost(300) })
                if (e.kind == Kind.TIMED) SmallStepper(formatSeconds(seconds), "time", { seconds = (seconds - 10).coerceAtLeast(10) }, { seconds += 10 })
                if (e.kind == Kind.CARDIO) SmallStepper(Units.shownDistance(km).trim(), Units.distance.label, { km = Units.stepLength(km, false).coerceAtLeast(Units.distance.km / 10) }, { km = Units.stepLength(km, true) })
                Text(if (goal.reached(sets)) "You have already done this. Aim higher!" else goal.left(sets).replaceFirstChar(Char::uppercase), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (goal.reached(sets)) Warm else Cool)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (old == null) BigButton("CANCEL", onClose, Modifier.weight(1f), fontSize = 17.sp) else BigButton("REMOVE", onDelete, Modifier.weight(1f), fontSize = 17.sp, contentColor = Danger)
                BigButton("SAVE", { onSave(goal) }, Modifier.weight(1f), color = Accent, enabled = !goal.reached(sets))
            }
        },
    )
}

/** Body weight over time, and how the big lifts compare with it. */
@Composable
private fun BodyWeightPanel(vm: GymViewModel, data: GymData, onMeasure: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    val latest = data.bodyWeights.lastOrNull()
    Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Show all measurements", onClick = onMeasure)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Body weight · history ›", fontSize = 17.sp, color = Muted)
                Text(latest?.let { Units.mass(it.kg) } ?: "Say \"I weigh ${Units.example.substringBefore(" 8")}\"", fontSize = if (latest == null) 18.sp else 30.sp, fontWeight = FontWeight.Black)
                data.bodyWeights.firstOrNull { it.createdAt >= System.currentTimeMillis() - 30L * 86_400_000 }?.takeIf { it != latest }?.let {
                    Text("${Units.massChange(((latest!!.kg - it.kg) * 10).roundToInt() / 10.0)} in 30 days", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            IconTile(Icons.Filled.Add, "Add body weight", { adding = true })
        }
        if (data.bodyWeights.size > 1) LineChart(data.bodyWeights.takeLast(30).map { it.createdAt.toDate() to Units.shown(it.kg) })
        if (latest != null) {
            val lifts = remember(data) {
                listOf("bench-press", "squat", "deadlift", "overhead-press").mapNotNull { id ->
                    data.setsByExercise[id].orEmpty().filter { !it.warmup }.maxOfOrNull(Stats::oneRepMax)?.takeIf { it > 0 }?.let { data.exerciseById[id]?.name to it / latest.kg }
                }
            }
            if (lifts.isNotEmpty()) Text("Estimated 1 rep max against body weight", Modifier.padding(top = 8.dp), fontSize = 15.sp, color = Muted)
            lifts.forEach { (name, ratio) ->
                Row { Text(name.orEmpty(), Modifier.weight(1f), fontSize = 18.sp); Text("%.2f ×".format(Locale.US, ratio), fontSize = 19.sp, fontWeight = FontWeight.Black, color = Accent) }
            }
        }
    }
    if (adding) ReadingDialog(vm, data, Measure.WEIGHT, Reading(0, latest?.kg ?: 0.0, System.currentTimeMillis())) { adding = false }
}

@Composable
private fun Compare(label: String, value: String, delta: Double, change: String = delta.signed()) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), fontSize = 19.sp)
    Text(value, fontSize = 22.sp, fontWeight = FontWeight.Black)
    Text(change, Modifier.padding(start = 12.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = deltaColor(delta))
}
