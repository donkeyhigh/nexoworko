package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.BodyGoal
import com.nexoworko.app.data.BodyPlan
import com.nexoworko.app.data.Change
import com.nexoworko.app.data.Effort
import com.nexoworko.app.data.Measure
import com.nexoworko.app.data.trim
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.round

private val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private const val DAY_MS = 86_400_000L

private fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
private fun Measure.text(v: Double?): String = v?.let { (round(shown(it) * 10) / 10).trim() }.orEmpty()

/** Where the body is, where it should be, and how to get there: by effort or by a date. */
@Composable
fun BodyScreen(vm: GymViewModel, data: GymData, onBack: () -> Unit, onCalendar: () -> Unit, onKit: () -> Unit, onCoach: () -> Unit) {
    var changing by rememberSaveable { mutableStateOf(false) }
    val goal = data.bodyGoal
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Body goals", { if (changing) changing = false else onBack() })
        if (goal == null || changing) Form(vm, data, goal, onKit) { changing = false } else Progress(vm, data, goal, { changing = true }, onCalendar, onCoach)
        Text("Estimates, and bodies differ. Not for anyone under 18, pregnant, or with an eating disorder: talk to a doctor first.", Modifier.padding(vertical = 6.dp), fontSize = 15.sp, color = Muted)
    }
}

@Composable
private fun Form(vm: GymViewModel, data: GymData, old: BodyGoal?, onKit: () -> Unit, onSaved: () -> Unit) {
    val now = remember { mutableStateMapOf<Measure, String>().apply { Measure.entries.forEach { put(it, it.text(data.measured(it))) } } }
    val wanted = remember { mutableStateMapOf<Measure, String>().apply { Measure.goals.forEach { m -> put(m, m.text(old?.list?.firstOrNull { it.measure == m }?.to)) } } }
    var byDate by rememberSaveable { mutableStateOf(false) }
    var effort by rememberSaveable { mutableStateOf(old?.level ?: Effort.MEDIUM) }
    val today = LocalDate.now()
    var end by rememberSaveable { mutableLongStateOf(old?.endDay?.takeIf { it > today.toEpochDay() } ?: today.plusWeeks(12).toEpochDay()) }

    /** A number that was not touched keeps its exact value, so a change of units does not move it. */
    fun value(m: Measure, text: String?, known: Double?): Double? = if (text == m.text(known)) known else number(text.orEmpty())?.let(m::stored)
    val height = value(Measure.HEIGHT, now[Measure.HEIGHT], data.measured(Measure.HEIGHT))
    val changes = Measure.goals.mapNotNull { m ->
        val from = value(m, now[m], data.measured(m)) ?: return@mapNotNull null
        val to = value(m, wanted[m], old?.list?.firstOrNull { it.measure == m }?.to) ?: return@mapNotNull null
        Change(m, from, to).takeIf { m.text(from) != m.text(to) }
    }
    val missing = Measure.goals.firstOrNull { number(wanted[it].orEmpty()) != null && number(now[it].orEmpty()) == null }
    val problem = if (missing != null) "Fill in ${missing.label.lowercase()} now as well" else BodyPlan.problem(changes, height)

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Fill in what you want to change", Modifier.weight(1f), fontSize = 16.sp, color = Muted)
            Text("NOW", Modifier.width(88.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Muted, textAlign = TextAlign.Center)
            Text("WANTED", Modifier.width(88.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Accent, textAlign = TextAlign.Center)
        }
        Measure.entries.forEach { m ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(m.label, fontSize = 18.sp, fontWeight = FontWeight.Bold); Text(m.unit, fontSize = 14.sp, color = Muted) }
                Field(now[m].orEmpty(), "${m.label} now") { now[m] = it }
                if (m == Measure.HEIGHT) Box(Modifier.width(84.dp)) else Field(wanted[m].orEmpty(), "${m.label} wanted") { wanted[m] = it }
            }
        }
    }
    if (problem != null) Text(problem, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Warm)
    val ready = changes.isNotEmpty() && problem == null
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Choice("By effort", !byDate, Modifier.weight(1f)) { byDate = false }
        Choice("By date", byDate, Modifier.weight(1f)) { byDate = true }
    }
    if (!byDate) Effort.entries.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { e ->
                BigButton(
                    e.label.uppercase(), { effort = e }, Modifier.weight(1f), color = if (e == effort) Accent else CardHigh, fontSize = 19.sp,
                    sub = if (ready) BodyPlan.about(BodyPlan.weeks(changes, e.factor, data::speed)) else "${e.workouts} workouts a week",
                )
            }
        }
    } else DateButton(LocalDate.ofEpochDay(end), today) { end = it.toEpochDay() }

    if (ready) {
        val goalEnd = if (byDate) LocalDate.ofEpochDay(end) else BodyPlan.end(changes, effort, today, data::speed)
        val level = if (byDate) BodyPlan.effortFor(changes, today, goalEnd, data::speed) else effort
        if (level == null) Panel {
            val first = BodyPlan.end(changes, Effort.INTENSE, today, data::speed)
            val calm = BodyPlan.end(changes, Effort.MEDIUM, today, data::speed)
            Text("Too fast to be healthy", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Warm)
            Text("With an intense effort it takes until ${first.format(date)}. ${calm.format(date)} is easier to keep up.", fontSize = 17.sp)
            BigButton("USE ${calm.format(date).uppercase()}", { end = calm.toEpochDay() }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 18.sp)
        } else {
            Work(changes, level, today, goalEnd)
            val extra = BodyPlan.weeks(changes, level.factor, data::speed) - BodyPlan.weeks(changes, level.factor)
            BigButton(
                "MY EQUIPMENT", onKit, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 17.sp,
                sub = when { !data.kit.on -> "counted as a full gym"; extra < 0.5 -> "counted in, and it is enough"; else -> "adds ${BodyPlan.about(extra)} to this" },
            )
            BigButton("SAVE THE GOAL", {
                val values = Measure.entries.mapNotNull { m -> value(m, now[m], data.measured(m))?.let { m to it } }.toMap()
                vm.saveBodyGoal(BodyGoal.of(changes, level, today, goalEnd), values)
                onSaved()
            }, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, color = Accent)
        }
    }
    if (old != null) BigButton("KEEP THE OLD GOAL", onSaved, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
}

@Composable
private fun Field(value: String, name: String, onChange: (String) -> Unit) = OutlinedTextField(
    value, { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }.take(6)) }, Modifier.width(84.dp).semantics { contentDescription = name }, singleLine = true,
    textStyle = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink, textAlign = TextAlign.Center), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
)

/** What the goal asks for, a day, a week and a month at a time. */
@Composable
private fun Work(changes: List<Change>, level: Effort, start: LocalDate, end: LocalDate) = Panel {
    val weeks = (end.toEpochDay() - start.toEpochDay()) / 7.0
    Text("Done around ${end.format(date)}", fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black)
    Text("${BodyPlan.about(weeks).replaceFirstChar(Char::uppercase)} with ${level.label.lowercase()} effort", fontSize = 17.sp, color = Muted)
    val monthly = (level.workouts * 4.345).toInt()
    listOf(
        Triple("Every day", "${level.minutes} min brisk walk", 1.0),
        Triple("Every week", "${level.workouts} workouts", 7.0),
        Triple("Every month", "$monthly workouts", 30.4),
    ).forEach { (title, work, days) ->
        Row(Modifier.padding(top = 6.dp)) {
            Column(Modifier.weight(1f)) { Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Accent); Text(work, fontSize = 16.sp) }
            Column(horizontalAlignment = Alignment.End) {
                changes.forEach { c -> Text("${c.measure.label} ${if (c.to < c.from) "−" else "+"}${BodyPlan.amount(c, weeks, days)}", fontSize = 16.sp, color = Muted) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateButton(day: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    BigButton(day.format(date), { open = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.CalendarMonth, sub = "tap to choose the end date")
    if (!open) return
    // The picker counts in UTC days.
    val state = rememberDatePickerState(day.toEpochDay() * DAY_MS, selectableDates = object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / DAY_MS >= today.toEpochDay() + 7
        override fun isSelectableYear(year: Int) = year in today.year..today.year + 5
    })
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = { BigButton("USE THIS DATE", { state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / DAY_MS)) }; open = false }, Modifier.padding(12.dp), color = Accent, height = 60.dp, fontSize = 17.sp) },
    ) { DatePicker(state) }
}

@Composable
private fun Progress(vm: GymViewModel, data: GymData, goal: BodyGoal, onChange: () -> Unit, onCalendar: () -> Unit, onCoach: () -> Unit) {
    var replacing by remember { mutableStateOf(false) }
    var measuring by remember { mutableStateOf<Measure?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val end = LocalDate.ofEpochDay(goal.endDay)
    val start = LocalDate.ofEpochDay(goal.startDay)
    Panel {
        Text(goalStatus(data, goal, today), fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black, color = Accent)
        Text("${goal.level.label} effort until ${end.format(date)}", fontSize = 17.sp, color = Muted)
        goal.list.forEach { c -> ChangeRow(data, c) { measuring = c.measure } }
        Text("Measure at the same time of day, once a week. Tap a line to write it down.", Modifier.padding(top = 4.dp), fontSize = 16.sp, color = Muted)
    }
    Work(goal.list, goal.level, start, end)
    // The equipment may have changed since the goal was made.
    val left = goal.list.mapNotNull { c -> (data.measured(c.measure) ?: c.from).takeUnless(c::reached)?.let { c.copy(from = it) } }
    val likely = if (left.isEmpty()) end else BodyPlan.end(left, goal.level, today, data::speed)
    if (data.kit.on && left.any { data.speed(it) < 0.99 } && likely.isAfter(end.plusDays(7)))
        Text("With the equipment you have, ${likely.format(date)} is more likely. Tap Change to move the goal.", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Warm)
    val made = data.week.isNotEmpty()
    if (made) BigButton("SEE IT IN THE CALENDAR", onCalendar, Modifier.fillMaxWidth(), icon = Icons.Filled.CalendarMonth, color = Accent, fontSize = 19.sp, sub = "what to do every day")
    BigButton(if (made) "MAKE A NEW PLAN" else "MAKE THE PLAN", { if (made) replacing = true else vm.planFromGoal() }, Modifier.fillMaxWidth(), color = if (made) CardHigh else Accent, fontSize = 18.sp, sub = "from this goal, without AI")
    if (replacing) Confirm("Replace your week plan?", "The app makes a new one from this goal. What you have logged stays.", "REPLACE", danger = false, onNo = { replacing = false }) { replacing = false; vm.planFromGoal() }
    BigButton("PLAN IT WITH THE COACH", {
        onCoach()
        vm.askCoach(
            "Make me a week plan with ${goal.level.workouts} workouts and about ${goal.level.minutes} minutes of walking a day. My goal by ${end.format(date)}: " +
                goal.list.joinToString(", ") { c -> "${c.measure.label.lowercase()} from ${c.measure.describe(data.measured(c.measure) ?: c.from)} to ${c.measure.describe(c.to)}" } + ".",
        )
    }, Modifier.fillMaxWidth(), icon = Icons.Filled.AutoAwesome, fontSize = 18.sp, sub = "sends these goals to the AI coach")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("CHANGE", onChange, Modifier.weight(1f), icon = Icons.Filled.Edit, fontSize = 17.sp)
        BigButton("DELETE", { deleting = true }, Modifier.weight(1f), color = Card, contentColor = Danger, fontSize = 17.sp)
    }
    if (deleting) Confirm("Delete the body goal?", "Your measurements stay.", "DELETE", onNo = { deleting = false }) { deleting = false; vm.deleteBodyGoal() }
    measuring?.let { m ->
        var text by remember { mutableStateOf(m.text(data.measured(m))) }
        val v = number(text)?.let(m::stored)?.takeIf { it in m.range }
        AlertDialog(
            onDismissRequest = { measuring = null },
            title = { Text("${m.label} today", fontSize = 24.sp, fontWeight = FontWeight.Black) },
            text = { Row(verticalAlignment = Alignment.CenterVertically) { Field(text, "${m.label} today") { text = it }; Text(m.unit, Modifier.padding(start = 10.dp), fontSize = 20.sp) } },
            confirmButton = { BigButton("SAVE", { v?.let { vm.measure(m, it) }; measuring = null }, Modifier.fillMaxWidth(), color = Accent, enabled = v != null) },
        )
    }
}

private fun goalStatus(data: GymData, goal: BodyGoal, today: LocalDate): String {
    val list = goal.list
    if (list.all { c -> c.reached(data.measured(c.measure) ?: c.from) }) return "You did it!"
    val done = list.map { c -> c.progress(data.measured(c.measure) ?: c.from) }.average()
    val gone = (today.toEpochDay() - goal.startDay).toDouble() / (goal.endDay - goal.startDay).coerceAtLeast(1)
    return when {
        gone > 1 -> "Time is up. Set a new date"
        gone < 0.05 -> "Good start"
        done >= gone - 0.1 -> "On track"
        else -> "A little behind. Keep going"
    }
}

@Composable
private fun ChangeRow(data: GymData, c: Change, onClick: () -> Unit) {
    val now = data.measured(c.measure) ?: c.from
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Write down ${c.measure.label.lowercase()}", onClick = onClick).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(c.measure.label, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(c.measure.describe(now), fontSize = 19.sp, fontWeight = FontWeight.Black)
            Text(if (c.reached(now)) "  ✓" else "  → ${c.measure.describe(c.to)}", fontSize = 17.sp, color = if (c.reached(now)) Accent else Muted)
        }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(CardHigh)) {
            Box(Modifier.fillMaxWidth(c.progress(now)).height(12.dp).clip(RoundedCornerShape(6.dp)).background(if (c.reached(now)) Accent else Cool))
        }
    }
}

/** The way in from the Progress page. */
@Composable
fun BodyGoalCard(data: GymData, onOpen: () -> Unit) {
    val goal = data.bodyGoal
    if (goal == null) BigButton("SET BODY GOALS", onOpen, Modifier.fillMaxWidth(), icon = Icons.Filled.Flag, sub = "weight, waist and more, by effort or date")
    else Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Show body goals", onClick = onOpen)) {
        Row {
            Text("Body goals · until ${LocalDate.ofEpochDay(goal.endDay).format(date)}", Modifier.weight(1f), fontSize = 17.sp, color = Muted)
            Text("›", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Cool)
        }
        Text(goalStatus(data, goal, LocalDate.now()), fontSize = 22.sp, fontWeight = FontWeight.Black, color = Accent)
        goal.list.forEach { ChangeRow(data, it, onOpen) }
    }
}
