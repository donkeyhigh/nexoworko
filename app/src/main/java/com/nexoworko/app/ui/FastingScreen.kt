package com.nexoworko.app.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nexoworko.app.data.Fast
import com.nexoworko.app.data.Fasting
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** The time now, renewed every [every] ms while it is on screen. */
@Composable
private fun ticking(every: Long): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, every) {
        // Stands still while nobody looks.
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(every)
            }
        }
    }
    return now
}

/** The time now, renewed when the minute on the phone's clock changes, and at once when the screen comes back. */
@Composable
internal fun thisMinute(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                // Shorter steps than a minute, in case somebody sets the clock.
                delay((Fasting.MINUTE - now % Fasting.MINUTE + 20).coerceAtMost(10_000))
            }
        }
    }
    return now
}

/** "20:30" or "8:30 PM", as the phone shows it. */
@Composable
private fun clockFormat(): DateTimeFormatter {
    val context = LocalContext.current
    return remember { clockFormat(context) }
}

private fun clockFormat(c: Context) = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(c)) "HH:mm" else "h:mm a", Locale.ENGLISH)
internal fun Long.atClock(c: Context): String = local().format(clockFormat(c))

private fun Long.local() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
private fun Long.told(clock: DateTimeFormatter) = local().let { "${it.toLocalDate().pretty()} ${it.format(clock)}" }

/** The day is said once when it is the same. */
private fun Fast.period(clock: DateTimeFormatter): String {
    val end = endedAt ?: return "${startedAt.told(clock)} → still fasting"
    val sameDay = end.local().toLocalDate() == startedAt.local().toLocalDate()
    return "${startedAt.told(clock)} → ${if (sameDay) end.local().format(clock) else if (LocalDate.now().minusDays(1) <= end.local().toLocalDate()) end.told(clock) else end.local().format(DateTimeFormatter.ofPattern("EEE ", Locale.ENGLISH)) + end.local().format(clock)}"
}

/** The button for the start screen: shows the running clock, and leads to the log. */
@Composable
fun FastButton(vm: GymViewModel, data: GymData, onNeedNotifications: () -> Unit, onLog: (() -> Unit)?) {
    var asking by remember { mutableStateOf(false) }
    val fast = data.fast
    val s by vm.settings.collectAsState()
    val now = ticking(1000)
    val clock = clockFormat()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        BigButton(
            if (fast == null) Names.FAST else "${Names.FAST} ${Fasting.clock(fast.length(now))}", { asking = true }, Modifier.weight(1f), icon = Icons.Filled.Timer,
            color = if (fast == null) CardHigh else Cool, contentColor = if (fast == null) Ink else OnAccent, fontSize = 20.sp,
            sub = if (fast == null) data.fasts.firstOrNull()?.let { "last one ${Fasting.describe(it.length(now))}" } ?: "start now or earlier" else if (onLog == null) "since ${fast.startedAt.told(clock)}"
            else Fasting.left(fast, s.fastGoal, now)?.let { "$it to ${s.fastGoal} h" } ?: "✓ ${s.fastGoal} h reached",
        )
        if (onLog != null) IconTile(Icons.Filled.History, "Earlier fasts", onLog)
    }
    if (asking) FastDialog(data.fasts, s.fastGoal, { vm.startFast(it); if (s.fastNotice) onNeedNotifications() }, vm::stopFast, vm::saveFast) { asking = false }
}

private enum class Step { ASK, STARTED, STOPPED, MOVED }

/** Starts or stops a fast, now or at an earlier time. The widgets open it too. */
@Composable
fun FastDialog(fasts: List<Fast>, goal: Int, onStart: (Long) -> Unit, onStop: (Long) -> Unit, onSave: (Fast) -> Unit, onClose: () -> Unit) {
    var step by remember { mutableStateOf(Step.ASK) }
    // The dialog must not turn from start to stop while it closes.
    val fast = remember { fasts.firstOrNull { it.endedAt == null } }
    val clock = clockFormat()
    when (step) {
        Step.ASK -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text(if (fast == null) "Start from now or earlier?" else "Fasting ${Fasting.clock(fast.length(ticking(1000)))}", fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black) },
            text = if (fast == null) null else ({ Text("Since ${fast.startedAt.told(clock)}\n" + (Fasting.left(fast, goal, System.currentTimeMillis())?.let { "$it to $goal h" } ?: "✓ $goal h reached"), fontSize = 18.sp, lineHeight = 24.sp, color = Muted) }),
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (fast == null) {
                        BigButton("NOW", { onStart(System.currentTimeMillis()); onClose() }, Modifier.fillMaxWidth(), color = Accent)
                        BigButton("EARLIER", { step = Step.STARTED }, Modifier.fillMaxWidth(), sub = "pick when you started")
                    } else {
                        BigButton("STOP NOW", { onStop(System.currentTimeMillis()); onClose() }, Modifier.fillMaxWidth(), color = Accent)
                        BigButton("STOPPED EARLIER", { step = Step.STOPPED }, Modifier.fillMaxWidth())
                        BigButton("CHANGE THE START", { step = Step.MOVED }, Modifier.fillMaxWidth(), sub = "and keep fasting")
                    }
                    BigButton("CANCEL", onClose, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, color = Card)
                }
            },
        )
        Step.STARTED -> EarlierDialog("When did you start?", System.currentTimeMillis(), "START THEN", { Fasting.problem(Fast(startedAt = it), fasts, System.currentTimeMillis()) }, onClose) { onStart(it); onClose() }
        Step.STOPPED -> EarlierDialog("When did you stop?", System.currentTimeMillis(), "STOP THEN", { Fasting.problem(fast!!.copy(endedAt = it), fasts, System.currentTimeMillis()) }, onClose) { onStop(it); onClose() }
        Step.MOVED -> EarlierDialog("When did you start?", fast!!.startedAt, "SAVE", { Fasting.problem(fast.copy(startedAt = it), fasts, System.currentTimeMillis()) }, onClose) { onSave(fast.copy(startedAt = it)); onClose() }
    }
}

/** Day and time of a moment that has been. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EarlierDialog(title: String, first: Long, yes: String, problem: (Long) -> String?, onClose: () -> Unit, onPick: (Long) -> Unit) {
    val now = ticking(20_000)
    val today = LocalDate.now()
    val state = rememberTimePickerState(first.local().hour, first.local().minute, DateFormat.is24HourFormat(LocalContext.current))
    var day by remember { mutableStateOf(first.local().toLocalDate()) }
    var other by remember { mutableStateOf(false) }
    val at = day.atTime(state.hour, state.minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val wrong = problem(at)
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column {
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text(wrong ?: "${at.told(clockFormat())} · ${Fasting.describe((now - at).coerceAtLeast(0))} ago", fontSize = 17.sp, lineHeight = 21.sp, color = if (wrong == null) Cool else Warm)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(today.minusDays(1) to 1.5f, today to 1f).forEach { (d, wide) ->
                        BigButton(d.pretty(), { day = d }, Modifier.weight(wide), height = 60.dp, fontSize = 16.sp, color = if (day == d) Accent else CardHigh)
                    }
                    IconTile(Icons.Filled.CalendarMonth, "Another day", { other = true }, color = if (day < today.minusDays(1)) Accent else CardHigh, tint = if (day < today.minusDays(1)) OnAccent else Ink)
                }
                TimePicker(state, colors = clockColors())
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("CANCEL", onClose, Modifier.weight(1f), height = 64.dp, fontSize = 17.sp)
                BigButton(yes, { onPick(at) }, Modifier.weight(1.2f), height = 64.dp, fontSize = 17.sp, color = Accent, enabled = wrong == null)
            }
        },
    )
    if (other) PickDay(day, { other = false }) { day = it; other = false }
}

/** All fasts by day, week or month. Tap one to change it. */
@Composable
fun FastingScreen(vm: GymViewModel, data: GymData, onNeedNotifications: () -> Unit, onBack: () -> Unit) {
    var span by rememberSaveable { mutableStateOf(Span.MONTH) }
    var shown by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var editing by remember { mutableStateOf<Fast?>(null) }
    var aiming by remember { mutableStateOf(false) }
    val s by vm.settings.collectAsState()
    val goal = s.fastGoal
    val now = ticking(20_000)
    val clock = clockFormat()
    val today = LocalDate.now()
    val day = LocalDate.parse(shown)
    val period = Period(span, day)
    val (from, until) = period.from to period.until
    fun open(d: LocalDate) { shown = d.toString(); span = Span.DAY }
    val range = Fasting.bounds(from, until)
    val list = Fasting.within(range, data.fasts, now)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Fasting", onBack)
        FastButton(vm, data, onNeedNotifications, null)
        GoalCard(data.fasts, goal, now, clock) { aiming = true }
        PeriodBar(period) { span = it.span; shown = it.day.toString() }
        Panel {
            when (span) {
                Span.DAY -> {
                    DayBar(range, data.fasts, now, 44)
                    Row { listOf(0, 6, 12, 18).forEach { h -> Text(LocalTime.of(h, 0).format(clock), Modifier.weight(1f), fontSize = 14.sp, color = Muted) } }
                }
                Span.WEEK -> repeat(7) { i ->
                    val d = from.plusDays(i.toLong())
                    val hours = Fasting.bounds(d, d.plusDays(1))
                    val total = Fasting.total(hours, data.fasts, now)
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = !d.isAfter(today), onClickLabel = "Show the day") { open(d) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(d.format(DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)), Modifier.width(66.dp), fontSize = 17.sp, fontWeight = if (d == today) FontWeight.Black else FontWeight.Medium, color = if (d.isAfter(today)) Muted else Ink)
                        Box(Modifier.weight(1f)) { DayBar(hours, data.fasts, now, 26) }
                        Text(if (total == 0L) "–" else "${(total / Fasting.HOUR.toDouble()).roundToInt()} h", Modifier.width(52.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    }
                }
                Span.MONTH -> MonthGrid(from, { d ->
                    // Stronger when the goal was reached.
                    Fasting.hours(d, data.fasts, now).takeIf { it.isNotEmpty() }?.let { each ->
                        val done = Fasting.score(Fasting.bounds(d, d.plusDays(1)), data.fasts, goal, now).first > 0
                        DayMark(each.sum(), each.size, if (done) Cool else Cool.copy(alpha = 0.55f), done, "${each.sum()} hours fasted" + (if (each.size > 1) " in ${each.size} fasts" else "") + if (done) ", goal reached" else "")
                    }
                }, ::open)
            }
        }
        BigButton("ADD FAST", { editing = suggested(data.fasts, goal, if (span == Span.DAY) day else today, now) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent, sub = "one you forgot to start")
        Panel {
            Text(period.totals, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
            if (span == Span.DAY) Stat(Fasting.describe(Fasting.total(range, data.fasts, now)), "fasted", color = Cool)
            else {
                val sum = Fasting.totals(from, until, data.fasts, now)
                Row {
                    Stat("${sum.days}", if (sum.days == 1) "fast day" else "fast days", Modifier.weight(1f))
                    Stat(Fasting.hoursText(sum.time), "total time", Modifier.weight(1f), Cool)
                    Stat(Fasting.hoursText(sum.perDay), "average per fast day", Modifier.weight(1.2f))
                }
            }
            val (reached, of) = Fasting.score(range, data.fasts, goal, now)
            if (of > 0) Text("$reached of $of reached $goal h", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (reached == of) Cool else Ink)
        }
        if (data.fasts.isNotEmpty()) Panel {
            Text("All time", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
            Row {
                Stat("${data.fasts.size}", if (data.fasts.size == 1) "fast" else "fasts", Modifier.weight(1f))
                Stat(Fasting.describe(data.fasts.maxOf { it.length(now) }), "longest fast", Modifier.weight(2.2f))
            }
        }
        if (list.isNotEmpty()) Heading("History")
        if (list.isEmpty()) Text("No fasts here", fontSize = 18.sp, color = Muted)
        list.forEach { f ->
            RowCard({ editing = f }) {
                Column(Modifier.weight(1f)) {
                    Text((if (Fasting.reached(f, goal, now)) "✓ " else "") + Fasting.describe(f.length(now)), fontSize = 21.sp, fontWeight = FontWeight.Black, color = if (f.endedAt == null) Cool else Ink)
                    Text(f.period(clock), fontSize = 16.sp, color = Muted)
                }
                Icon(Icons.Filled.Edit, "Edit", tint = Muted)
            }
        }
    }
    if (aiming) GoalDialog(goal, s.fastNotice, { vm.changeSettings { o -> o.copy(fastGoal = it) } }, { on -> vm.changeSettings { it.copy(fastNotice = on) }; if (on) onNeedNotifications() }) { aiming = false }
    editing?.let { f -> FastEditDialog(f, data.fasts, { vm.deleteFast(f) }, vm::saveFast) { editing = null } }
}

/** The goal and how far the running fast has come. Tap to change it. */
@Composable
private fun GoalCard(fasts: List<Fast>, goal: Int, now: Long, clock: DateTimeFormatter, onClick: () -> Unit) {
    val fast = fasts.firstOrNull { it.endedAt == null }
    val left = fast?.let { Fasting.left(it, goal, now) }
    val streak = Fasting.streak(fasts, goal, now)
    RowCard(onClick) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (fast == null) "Goal $goal h" else left ?: "✓ $goal h reached", fontSize = 21.sp, fontWeight = FontWeight.Black, color = if (fast != null && left == null) Cool else Ink)
            if (fast != null && left != null) Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(CardHigh)) {
                Box(Modifier.fillMaxWidth((fast.length(now) / (goal * Fasting.HOUR).toFloat()).coerceIn(0f, 1f)).height(12.dp).background(Cool))
            }
            listOfNotNull(
                if (fast != null && left != null) "$goal h at ${Fasting.goalAt(fast, goal).told(clock)}" else null,
                if (streak > 1) "$streak days in a row" else null,
            ).joinToString(" · ").ifEmpty { if (fast == null) "tap to change" else null }?.let { Text(it, fontSize = 16.sp, color = Muted) }
        }
        Icon(Icons.Filled.Edit, "Change the goal", tint = Muted)
    }
}

@Composable
private fun GoalDialog(goal: Int, notice: Boolean, onGoal: (Int) -> Unit, onNotice: (Boolean) -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text("Fasting goal", fontSize = 24.sp, fontWeight = FontWeight.Black) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallStepper("$goal h", if (goal < 24) "goal · ${24 - goal} h to eat" else "goal · a whole day", { onGoal((goal - 1).coerceIn(Fasting.GOALS)) }, { onGoal((goal + 1).coerceIn(Fasting.GOALS)) })
            listOf(listOf(12, 14, 16), listOf(18, 20, 24)).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { h -> BigButton("$h h", { onGoal(h) }, Modifier.weight(1f), height = 60.dp, fontSize = 18.sp, color = if (h == goal) Accent else CardHigh) }
                }
            }
            ToggleTile("Tell me when I reach it", notice, onNotice, Modifier.fillMaxWidth())
        }
    },
    confirmButton = { BigButton("DONE", onClose, Modifier.fillMaxWidth(), height = 64.dp, color = Accent) },
)

/** A fast that ended on [day], at the usual times when there are any. */
private fun suggested(all: List<Fast>, goal: Int, day: LocalDate, now: Long): Fast {
    val zone = ZoneId.systemDefault()
    val usual = all.firstOrNull { it.endedAt != null }
    val end = day.atTime(usual?.endedAt?.local()?.toLocalTime() ?: LocalTime.NOON).atZone(zone).toInstant().toEpochMilli().coerceAtMost(now)
    val first = Fast(startedAt = end - (usual?.length(now) ?: (goal * Fasting.HOUR)), endedAt = end)
    // The same times on the latest day with room for them.
    return (0..30L).asSequence().map { d -> first.copy(startedAt = first.startedAt - d * 24 * Fasting.HOUR, endedAt = end - d * 24 * Fasting.HOUR) }.firstOrNull { Fasting.problem(it, all, now) == null } ?: first
}

/** 24 hours from left to right, with the fasted ones filled. */
@Composable
private fun DayBar(range: LongRange, fasts: List<Fast>, now: Long, height: Int) {
    val parts = Fasting.parts(range, fasts, now)
    Canvas(Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(8.dp)).background(CardHigh)) {
        parts.forEach { (a, b) -> drawRect(Cool, Offset(a * size.width, 0f), Size((b - a) * size.width, size.height)) }
        for (q in 1..3) drawRoundRect(Ink.copy(alpha = 0.25f), Offset(size.width * q / 4 - 1, 0f), Size(2f, size.height), CornerRadius.Zero)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun clockColors() = TimePickerDefaults.colors(
    clockDialColor = CardHigh, selectorColor = Accent, clockDialSelectedContentColor = OnAccent, clockDialUnselectedContentColor = Ink,
    timeSelectorSelectedContainerColor = Accent, timeSelectorSelectedContentColor = OnAccent, timeSelectorUnselectedContainerColor = CardHigh, timeSelectorUnselectedContentColor = Ink,
    periodSelectorSelectedContainerColor = Accent, periodSelectorSelectedContentColor = OnAccent, periodSelectorUnselectedContainerColor = CardHigh, periodSelectorUnselectedContentColor = Ink,
)

/** A day and a time that open their own pickers. */
@Composable
internal fun MomentPicker(at: Long, what: String, onPick: (Long) -> Unit) {
    var day by remember { mutableStateOf(false) }
    var time by remember { mutableStateOf(false) }
    val old = at.local()
    Moment(at, clockFormat(), what, { day = true }) { time = true }
    if (day) PickDay(old.toLocalDate(), { day = false }) { day = false; onPick(it.atTime(old.toLocalTime()).atZone(old.zone).toInstant().toEpochMilli()) }
    if (time) PickTime(what, old.toLocalTime(), { time = false }) { time = false; onPick(old.toLocalDate().atTime(it).atZone(old.zone).toInstant().toEpochMilli()) }
}

private enum class Part { START_DAY, START_TIME, END_DAY, END_TIME }

/** Start and end of one fast. "Still fasting" leaves the end open. */
@Composable
private fun FastEditDialog(first: Fast, all: List<Fast>, onDelete: () -> Unit, onSave: (Fast) -> Unit, onClose: () -> Unit) {
    var fast by remember { mutableStateOf(first) }
    var picking by remember { mutableStateOf<Part?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val now = ticking(20_000)
    val clock = clockFormat()
    val wrong = Fasting.problem(fast, all, now)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (first.id == 0L) "Add a fast" else "Change the fast", fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Started", fontSize = 17.sp, color = Muted)
                Moment(fast.startedAt, clock, "Start", { picking = Part.START_DAY }) { picking = Part.START_TIME }
                Text("Ended", Modifier.padding(top = 6.dp), fontSize = 17.sp, color = Muted)
                fast.endedAt?.let { Moment(it, clock, "End", { picking = Part.END_DAY }) { picking = Part.END_TIME } }
                Choice("Still fasting", fast.endedAt == null, Modifier.fillMaxWidth()) { fast = fast.copy(endedAt = if (fast.endedAt == null) first.endedAt ?: now else null) }
                Text(wrong ?: Fasting.describe(fast.length(now)), Modifier.fillMaxWidth().padding(top = 6.dp), fontSize = 20.sp, fontWeight = FontWeight.Black, color = if (wrong == null) Cool else Warm, textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("SAVE", { onSave(fast); onClose() }, Modifier.fillMaxWidth(), color = Accent, enabled = wrong == null)
                if (first.id != 0L) BigButton("DELETE", { deleting = true }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp, icon = Icons.Filled.Delete, color = Card, contentColor = Danger)
            }
        },
    )
    val part = picking
    if (part != null) {
        val start = part == Part.START_DAY || part == Part.START_TIME
        val old = (if (start) fast.startedAt else fast.endedAt ?: now).local()
        fun set(at: java.time.ZonedDateTime) { at.toInstant().toEpochMilli().let { fast = if (start) fast.copy(startedAt = it) else fast.copy(endedAt = it) }; picking = null }
        if (part == Part.START_DAY || part == Part.END_DAY) PickDay(old.toLocalDate(), { picking = null }) { set(it.atTime(old.toLocalTime()).atZone(old.zone)) }
        else PickTime(if (start) "Started at" else "Ended at", old.toLocalTime(), { picking = null }) { set(old.toLocalDate().atTime(it).atZone(old.zone)) }
    }
    if (deleting) Confirm("Delete this fast?", "It is removed from the log.", "DELETE", onNo = { deleting = false }) { deleting = false; onDelete(); onClose() }
}

@Composable
private fun Moment(at: Long, clock: DateTimeFormatter, what: String, onDay: () -> Unit, onTime: () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    BigButton(at.local().toLocalDate().pretty(), onDay, Modifier.weight(1.2f).semantics { contentDescription = "$what day" }, height = 64.dp, fontSize = 18.sp)
    BigButton(at.local().format(clock), onTime, Modifier.weight(1f).semantics { contentDescription = "$what time" }, height = 64.dp, fontSize = 20.sp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickTime(title: String, first: LocalTime, onClose: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(first.hour, first.minute, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black) },
        text = { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) { TimePicker(state, colors = clockColors()) } },
        confirmButton = { BigButton("USE THIS TIME", { onPick(LocalTime.of(state.hour, state.minute)) }, Modifier.fillMaxWidth(), color = Accent, height = 64.dp) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickDay(first: LocalDate, onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    val dayMs = 24 * Fasting.HOUR
    val today = LocalDate.now()
    // The picker counts in UTC days.
    val state = rememberDatePickerState(first.toEpochDay() * dayMs, selectableDates = object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / dayMs <= today.toEpochDay()
        override fun isSelectableYear(year: Int) = year <= today.year
    })
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = { BigButton("USE THIS DAY", { state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / dayMs)) } ?: onClose() }, Modifier.padding(12.dp), color = Accent, height = 60.dp, fontSize = 17.sp) },
    ) { DatePicker(state) }
}
