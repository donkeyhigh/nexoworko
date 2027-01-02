package com.nexoworko.app

import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableLongStateOf
import android.app.KeyguardManager
import com.nexoworko.app.ui.AdultDialog
import android.view.ViewTreeObserver
import android.view.View
import android.os.SystemClock
import com.nexoworko.app.ui.Fits
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.data.CustomCommand
import com.nexoworko.app.data.Target
import com.nexoworko.app.voice.Command
import com.nexoworko.app.ui.Accent
import com.nexoworko.app.ui.Backdrop
import com.nexoworko.app.ui.HomeBackground
import com.nexoworko.app.ui.CalendarScreen
import com.nexoworko.app.ui.ToldBar
import com.nexoworko.app.ui.CelebrationOverlay
import com.nexoworko.app.ui.PepCard
import com.nexoworko.app.ui.CommandEditScreen
import com.nexoworko.app.calendar.PhoneCalendar
import com.nexoworko.app.data.Measure
import com.nexoworko.app.ui.BodyLogScreen
import com.nexoworko.app.ui.BodyScreen
import com.nexoworko.app.ui.InjuryScreen
import com.nexoworko.app.ui.PlanScreen
import com.nexoworko.app.ui.PlansScreen
import com.nexoworko.app.ui.RecordsScreen
import com.nexoworko.app.ui.ReportScreen
import com.nexoworko.app.ui.TrainingScreen
import com.nexoworko.app.ui.CoachScreen
import com.nexoworko.app.ui.CommandsScreen
import com.nexoworko.app.ui.WeekScreen
import com.nexoworko.app.ui.Confirm
import com.nexoworko.app.ui.GuideScreen
import com.nexoworko.app.ui.ExerciseDetailScreen
import com.nexoworko.app.ui.ExercisesScreen
import com.nexoworko.app.ui.FastingScreen
import com.nexoworko.app.ui.Frost
import com.nexoworko.app.ui.GymViewModel
import com.nexoworko.app.ui.HomeScreen
import com.nexoworko.app.ui.InjuriesScreen
import com.nexoworko.app.ui.KitScreen
import com.nexoworko.app.ui.PickScreen
import com.nexoworko.app.ui.TodoScreen
import com.nexoworko.app.ui.Ink
import com.nexoworko.app.ui.UpdatePrompt
import com.nexoworko.app.ui.Muted
import com.nexoworko.app.ui.NexoTheme
import com.nexoworko.app.ui.SessionScreen
import com.nexoworko.app.ui.SettingsPage
import com.nexoworko.app.ui.SettingsPageScreen
import com.nexoworko.app.ui.SettingsScreen
import com.nexoworko.app.ui.SoreQuestion
import com.nexoworko.app.ui.StatsScreen
import com.nexoworko.app.ui.VoicePhase
import com.nexoworko.app.ui.WorkoutScreen
import com.nexoworko.app.widget.Widgets

sealed interface Screen {
    data object Home : Screen
    data object Calendar : Screen
    data object Exercises : Screen
    data object Progress : Screen
    data object Workout : Screen
    data object Picker : Screen
    data object SupersetPicker : Screen
    data object Settings : Screen
    data class SettingsPart(val page: SettingsPage) : Screen
    data object Injuries : Screen
    data object Commands : Screen
    data object Guide : Screen
    data object Coach : Screen
    data object Week : Screen
    data object Body : Screen
    data object Kit : Screen
    data object Fasting : Screen
    data object Todo : Screen
    data object Log : Screen
    data object Plans : Screen
    data object Records : Screen
    /** [back] is the number of months back. */
    data class Report(val back: Int) : Screen
    data class PlanView(val id: String) : Screen
    data class InjuryView(val id: Long) : Screen
    data class BodyLog(val measure: Measure) : Screen
    /** Edits [command]; one without an id is new. */
    data class CommandEditor(val command: CustomCommand) : Screen
    data class Detail(val id: String) : Screen
    data class SessionView(val id: Long) : Screen
}

/** What may be shown without unlocking the phone, when the user has turned that on. Not the settings, the body or the history. */
private val Screen.fitsLock get() = this == Screen.Workout || this == Screen.Home || this == Screen.Picker || this == Screen.SupersetPicker || this == Screen.Todo

/** How long the screen stays on after the last touch, set or rest. */
private const val AWAKE_MS = 10 * 60_000L

class MainActivity : ComponentActivity() {
    private val vm: GymViewModel get() = (application as App).gym
    private var workoutVisible = false
    /** Everything said on the start screen is something done. */
    private var atLog = false
    /** Volume up talks on the start screen too, where everything said is logged. */
    private var talkKey = false
    private var widgetAction by mutableStateOf<Intent?>(null)
    /** The phone is locked, and the app is shown on top of that. */
    private var locked by mutableStateOf(false)
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    /** The last touch or key, to know whether anybody is still there. */
    private var touchedAt by mutableLongStateOf(SystemClock.elapsedRealtime())

    override fun onUserInteraction() {
        super.onUserInteraction()
        touchedAt = SystemClock.elapsedRealtime()
    }

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) afterMic()
    }
    private var afterMic: () -> Unit = {}
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A recreated activity gets its first intent again; that tap is already handled.
        val replay = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!replay && Widgets.isEntry(intent)) widgetAction = intent
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        if (Build.VERSION.SDK_INT >= 31) splashScreen.setOnExitAnimationListener { it.remove() }
        // Keeps the empty window for the moment the log takes to load, instead of drawing a page without it. Never long, whatever happens.
        val since = SystemClock.uptimeMillis()
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val ready = vm.data.value.loaded && widgetAction == null || SystemClock.uptimeMillis() - since > 1_500
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this) else content.postInvalidateOnAnimation()
                return ready
            }
        })
        setContent { NexoTheme { CompositionLocalProvider(LocalContentColor provides Ink) { Root() } } }
    }

    /** Debug builds accept a phrase from adb, because the emulator has no usable microphone. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (Widgets.isEntry(intent)) widgetAction = intent
        if (BuildConfig.DEBUG) intent.getStringExtra("say")?.let { vm.handle(listOf(it)) }
        // A pretend Strava, because the real one needs a subscription.
        if (BuildConfig.DEBUG) intent.getStringExtra("strava")?.let { (application as App).prefs.stravaServer = it }
    }

    private fun mic() = withMic(vm::micPressed)

    /** Does it now, or once the user has allowed the microphone. */
    private fun withMic(action: () -> Unit) {
        afterMic = action
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) action()
        else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    private val askCalendar = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) vm.setCalendarSync(true) else vm.calendarProblem.value = "Allow the calendar in Android's app settings to use this"
    }

    /** Turns the calendar sync on, once the user has allowed it. */
    private fun withCalendar() {
        if (PhoneCalendar.PERMISSIONS.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) vm.setCalendarSync(true)
        else askCalendar.launch(PhoneCalendar.PERMISSIONS)
    }

    private fun notifications() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Volume up works as a physical talk button, so logging needs no touch at all. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP && talkKey && vm.settings.value.volumeKeyMic) {
            if (event.repeatCount == 0) mic()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP && talkKey && vm.settings.value.volumeKeyMic) true else super.onKeyUp(keyCode, event)

    override fun onStart() {
        super.onStart()
        (application as App).shows(this, true)
        vm.returned()
        vm.autoCheckForUpdate()
    }

    /** The voice window of a widget logs too, and may have been open in between. */
    override fun onResume() {
        super.onResume()
        locked = keyguard.isKeyguardLocked
        touchedAt = SystemClock.elapsedRealtime()
        vm.setAtLog(atLog)
    }

    override fun onStop() {
        super.onStop()
        (application as App).shows(this, false)
        vm.stopListening()
        (application as App).refreshWidgets()
    }

    @Composable
    private fun Root() {
        val data by vm.data.collectAsStateWithLifecycle()
        val ui by vm.ui.collectAsStateWithLifecycle()
        val settings by vm.settings.collectAsStateWithLifecycle()
        val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
        ReportDrawnWhen { data.loaded }
        // A new start goes straight to a running workout, otherwise to Train. Decided before anything is drawn, so neither flashes by.
        var begun by remember { mutableStateOf(false) }
        if (data.loaded && !begun) {
            begun = true
            if (data.active != null && widgetAction == null) stack.add(Screen.Workout)
        }
        val screen = stack.last()
        // The exercise being filled in on the start screen.
        var picked by rememberSaveable { mutableStateOf<String?>(null) }
        val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
        val go: (Screen) -> Unit = { stack.add(it) }

        LaunchedEffect(widgetAction, data.loaded) {
            val action = widgetAction ?: return@LaunchedEffect
            if (!data.loaded) return@LaunchedEffect
            vm.awaitRestored()
            val arg = action.data?.schemeSpecificPart.orEmpty()
            val running = vm.data.value.active != null
            val open: (List<Screen>) -> Unit = { stack.clear(); stack.addAll(it) }
            when (action.action) {
                Widgets.PROGRESS -> open(listOf(Screen.Progress))
                Widgets.FASTING -> open(listOf(Screen.Home, Screen.Fasting))
                Widgets.LAST_MONTH -> open(listOf(Screen.Progress, Screen.Report(1)))
                Widgets.SESSION -> arg.toLongOrNull()?.takeIf { it in vm.data.value.sessionById }?.let { open(listOf(Screen.Home, Screen.SessionView(it))) }
                Widgets.HOME -> open(listOf(Screen.Home))
                Widgets.COACH -> open(listOf(Screen.Home, Screen.Coach))
                // The notification may be tapped just after the workout ended, and must not start another.
                Widgets.WORKOUT -> open(listOfNotNull(Screen.Home, Screen.Workout.takeIf { running }))
                Widgets.SETTINGS -> open(listOf(Screen.Home, Screen.Settings))
                Widgets.CALENDAR -> open(listOf(Screen.Calendar))
                Widgets.EXERCISES -> open(listOf(Screen.Exercises))
                // In the middle of a workout the exercise is something to do, not something to read about.
                Widgets.EXERCISE -> if (arg in vm.data.value.exerciseById) {
                    if (running) { open(listOf(Screen.Home, Screen.Workout)); vm.select(arg) } else open(listOf(Screen.Exercises, Screen.Detail(arg)))
                }
                else -> {
                    if (!running) vm.startWorkout(fasted = false, chosen = vm.data.value.plans.firstOrNull { action.action == Widgets.PLAN && it.id == arg })
                    open(listOf(Screen.Home, Screen.Workout))
                }
            }
            widgetAction = null
        }
        // A voice command can end the workout while its screen is open.
        LaunchedEffect(data.active == null) {
            if (data.loaded && data.active == null && ui.exerciseId == null && ui.plan == null && screen == Screen.Workout && stack.size > 1) {
                kotlinx.coroutines.delay(400)
                if (vm.data.value.active == null) back()
            }
        }
        DisposableEffect(screen) {
            atLog = screen == Screen.Home
            vm.setAtLog(atLog)
            workoutVisible = screen == Screen.Workout
            talkKey = workoutVisible || screen == Screen.Home
            if (!workoutVisible) vm.endHandsFree()
            onDispose { }
        }
        // The screen stays on during a workout, but not for a phone somebody forgot on a bench.
        LaunchedEffect(screen == Screen.Workout, data.sets.size, ui.restEndsAt) {
            if (screen != Screen.Workout) return@LaunchedEffect window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val rest = ((ui.restEndsAt ?: 0) - System.currentTimeMillis()).coerceAtLeast(0)
            snapshotFlow { touchedAt }.collectLatest {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                kotlinx.coroutines.delay(rest + AWAKE_MS)
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        // On top of the lock screen there is only what it takes to train. Anything else asks to be unlocked first, and is not drawn until then.
        val shut = locked && !screen.fitsLock
        LaunchedEffect(data.active != null, settings.overLock, screen) {
            locked = keyguard.isKeyguardLocked
            val over = data.active != null && settings.overLock
            if (over && locked && !screen.fitsLock) keyguard.requestDismissKeyguard(this@MainActivity, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { locked = false; setShowWhenLocked(false) }
                override fun onDismissCancelled() { if (stack.last() == screen) { stack.clear(); stack.addAll(listOf(Screen.Home, Screen.Workout)) } }
            })
            else setShowWhenLocked(over && screen.fitsLock)
        }
        LaunchedEffect(ui.showInjuries) {
            if (ui.showInjuries) { if (stack.last() != Screen.Injuries) go(Screen.Injuries); vm.injuriesShown() }
        }
        LaunchedEffect(ui.open) {
            val to = when (ui.open ?: return@LaunchedEffect) {
                Target.CALENDAR -> Screen.Calendar
                Target.EXERCISES -> Screen.Exercises
                Target.PROGRESS -> Screen.Progress
                Target.INJURIES -> Screen.Injuries
                Target.SETTINGS -> Screen.Settings
                Target.COMMANDS -> Screen.Commands
                Target.GUIDE -> Screen.Guide
                Target.COACH -> Screen.Coach
                Target.WEEK -> Screen.Week
                Target.BODY -> Screen.Body
                Target.KIT -> Screen.Kit
                Target.FASTING -> Screen.Fasting
                Target.LOG -> Screen.Log
                Target.PLANS -> Screen.Plans
                Target.RECORDS -> Screen.Records
                Target.REPORT -> Screen.Report(0)
                Target.MEASUREMENTS -> Screen.BodyLog(Measure.WEIGHT)
            }
            if (stack.last() != to) go(to)
            vm.opened()
        }
        LaunchedEffect(ui.how) {
            ui.how?.let { if (stack.last() != Screen.Detail(it)) go(Screen.Detail(it)); vm.howShown() }
        }
        // Going back finds a list as it was left. Screens that are closed start afresh next time.
        val places = rememberSaveableStateHolder()
        val open = stack.map { it.toString() }.toSet()
        val known = remember { mutableSetOf<String>() }
        LaunchedEffect(open) { (known - open).forEach(places::removeState); known.clear(); known.addAll(open) }
        BackHandler(stack.size > 1) { back() }

        Box(Modifier.fillMaxSize()) {
            if (screen == Screen.Home) Box(Modifier.fillMaxSize().background(HomeBackground)) else Backdrop()
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f)) {
                    if (data.loaded && !shut) places.SaveableStateProvider(screen.toString()) { when (screen) {
                        Screen.Home -> HomeScreen(vm, data, ui, picked, { picked = it }, ::mic, { go(Screen.CommandEditor(vm.commandFor(it))) }, { go(Screen.Guide) }, { notifications(); go(Screen.Workout) }, { go(Screen.SessionView(it)) }, { go(Screen.Injuries) }, { go(Screen.Settings) }, { go(Screen.Coach) }, { go(Screen.Week) }, { go(Screen.Body) }, { go(Screen.Fasting) }, { go(Screen.Log) }, { go(Screen.Plans) }, ::notifications)
                        Screen.Calendar -> CalendarScreen(vm, data, settings, ::withCalendar, { go(Screen.Week) }, { vm.startWorkout(false, it.plan()); go(Screen.Workout) }, { go(Screen.Fasting) }, { go(Screen.Log) }, { go(Screen.Detail(it)) }) { go(Screen.SessionView(it)) }
                        Screen.Fasting -> FastingScreen(vm, data, ::notifications, back)
                        is Screen.Report -> ReportScreen(vm, data, screen.back, back, { go(Screen.Log) }, { go(Screen.Fasting) }) { go(Screen.BodyLog(Measure.WEIGHT)) }
                        Screen.Records -> RecordsScreen(data, back) { go(Screen.Detail(it)) }
                        is Screen.InjuryView -> InjuryScreen(vm, data, screen.id, back)
                        Screen.Plans -> PlansScreen(vm, data, back, { notifications(); vm.startWorkout(data.fast != null, it); go(Screen.Workout) }) { go(Screen.PlanView(it)) }
                        is Screen.PlanView -> PlanScreen(vm, data, screen.id, back, { stack.removeAll { it is Screen.PlanView }; go(Screen.PlanView(it)) }, { go(Screen.Detail(it)) }) { notifications(); vm.startWorkout(data.fast != null, it); go(Screen.Workout) }
                        Screen.Log -> TrainingScreen(vm, data, back) { go(Screen.SessionView(it)) }
                        is Screen.BodyLog -> BodyLogScreen(vm, data, screen.measure, back)
                        Screen.Exercises -> ExercisesScreen(data, vm, false, null, { go(Screen.Injuries) }, { go(Screen.Kit) }) { go(Screen.Detail(it)) }
                        Screen.Progress -> StatsScreen(vm, data, { go(Screen.Body) }, { go(Screen.BodyLog(Measure.WEIGHT)) }, { go(Screen.Records) }, { go(Screen.Report(0)) }) { go(Screen.Detail(it)) }
                        Screen.Workout -> WorkoutScreen(vm, data, ui, settings, { go(if (data.todos.isEmpty()) Screen.Picker else Screen.Todo) }, { go(Screen.SupersetPicker) }, { go(Screen.Injuries) }, { go(Screen.Detail(it)) }, { go(Screen.CommandEditor(vm.commandFor(it))) }, { go(Screen.Guide) }, ::mic, { go(Screen.SessionView(it)) }, back)
                        Screen.Picker -> PickScreen(vm, data, back, { go(Screen.Detail(it)) }) { stack.remove(Screen.Picker); if (Screen.Todo !in stack) go(Screen.Todo) }
                        Screen.Todo -> TodoScreen(vm, data, back, { go(Screen.Picker) }, { go(Screen.Detail(it)) }, back)
                        Screen.SupersetPicker -> ExercisesScreen(data, vm, true, back, onHow = { go(Screen.Detail(it)) }) { other -> ui.exerciseId?.let { vm.startSuperset(it, other) }; back() }
                        Screen.Body -> BodyScreen(vm, data, back, { stack.clear(); stack.add(Screen.Calendar) }, { go(Screen.Kit) }, { go(Screen.BodyLog(it)) }) { stack.remove(Screen.Coach); go(Screen.Coach) }
                        Screen.Coach -> CoachScreen(vm, data, ui, back, { go(Screen.SettingsPart(SettingsPage.AI)) }, { go(Screen.Detail(it)) }, { stack.remove(Screen.Week); go(Screen.Week) }, ::withMic)
                        Screen.Week -> WeekScreen(vm, data, back, { stack.remove(Screen.Coach); go(Screen.Coach) }, { go(Screen.Detail(it)) }) { notifications(); vm.startWorkout(false, it.plan()); go(Screen.Workout) }
                        Screen.Injuries -> InjuriesScreen(vm, data, ui, back, { go(Screen.Coach) }, { go(Screen.InjuryView(it)) }) { old, new ->
                            if (data.active == null) go(Screen.Detail(new))
                            else { vm.swap(old, new); stack.clear(); stack.addAll(listOf(Screen.Home, Screen.Workout)) }
                        }
                        Screen.Settings -> SettingsScreen(vm, settings, back) { go(Screen.SettingsPart(it)) }
                        is Screen.SettingsPart -> SettingsPageScreen(vm, settings, screen.page, back, { go(Screen.Commands) }, { go(Screen.Guide) }, { go(Screen.Kit) }, ::notifications)
                        Screen.Kit -> KitScreen(vm, data, settings, back)
                        Screen.Commands -> CommandsScreen(vm, data, back, { go(Screen.Guide) }) { go(Screen.CommandEditor(it)) }
                        Screen.Guide -> GuideScreen(data, settings, back, { go(Screen.Commands) }) { go(Screen.CommandEditor(it)) }
                        is Screen.CommandEditor -> CommandEditScreen(vm, data, ui, screen.command, back, ::withMic)
                        is Screen.Detail -> ExerciseDetailScreen(vm, data, screen.id, back) { go(Screen.SessionView(it)) }
                        is Screen.SessionView -> SessionScreen(vm, data, screen.id, back, { if (stack.last() != Screen.SessionView(it)) go(Screen.SessionView(it)) }) { go(Screen.Detail(it)) }
                    } }
                }
                if (screen != Screen.Workout && screen != Screen.Picker && screen != Screen.Todo && screen != Screen.SupersetPicker && screen != Screen.Coach && screen !is Screen.CommandEditor) NavBar(stack.first { it in tabs.map { t -> t.first } }) { stack.clear(); stack.add(it) }
            }
            // The coach says what it has logged in the talk itself.
            if (screen != Screen.Workout && screen != Screen.Coach && ui.draft == null && ui.celebration == null) ToldBar(ui.told, if (screen == Screen.Home) ui.line else "", vm, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 76.dp))
            // Never in the middle of a workout; the start screen keeps the button.
            if (data.loaded) UpdatePrompt(vm, busy = data.active != null)
            ui.confirm?.let { c ->
                if (c == Command.Finish) Confirm("Finish workout?", "Your own command asked for this.", "FINISH", danger = false, onNo = { vm.answerConfirm(false) }) { vm.answerConfirm(true) }
                else Confirm("Undo the last set?", "It is removed from the log.", "UNDO", onNo = { vm.answerConfirm(false) }) { vm.answerConfirm(true) }
            }
            ui.sore?.let { SoreQuestion(it, ui.phase == VoicePhase.LISTENING, { withMic(vm::listenSore) }, vm::answerSore) }
            ui.pep?.let { PepCard(it, ui, { withMic(vm::micPressed) }) { vm.closePep(); vm.hush() } }
            val asksAgain by vm.asksAgain.collectAsStateWithLifecycle()
            if (asksAgain) AdultDialog({ vm.askedAgain(false) }) { vm.askedAgain(true) }
            ui.celebration?.let { CelebrationOverlay(it, vm::dismissCelebration) }
        }
    }

    private val tabs = listOf(
        Triple(Screen.Home, "Train", Icons.Filled.FitnessCenter),
        Triple(Screen.Calendar, "Calendar", Icons.Filled.CalendarMonth),
        Triple(Screen.Exercises, "Exercises", Icons.AutoMirrored.Filled.List),
        Triple(Screen.Progress, "Progress", Icons.AutoMirrored.Filled.TrendingUp),
    )

    @Composable
    private fun NavBar(current: Screen, onSelect: (Screen) -> Unit) {
        // The words share one size, so a large text setting does not cut them.
        val measurer = rememberTextMeasurer()
        val bold = LocalTextStyle.current.copy(fontWeight = FontWeight.Black)
        BoxWithConstraints(Modifier.fillMaxWidth().height(76.dp).background(Frost)) { 
            val wide = maxWidth
            val size = with(LocalDensity.current) {
                val room = wide.toPx() / tabs.size - 6.dp.toPx()
                tabs.minOf { t -> Fits.size(t.second, room, 14.sp.toPx().coerceAtMost(18.dp.toPx())) { s, px -> measurer.measure(s, bold.copy(fontSize = px.toSp())).size.width * 1.02f } }.toSp()
            }
            Row { tabs.forEach { (screen: Screen, label: String, icon: ImageVector) ->
                val on = screen == current
                val color: Color = if (on) Accent else Muted
                Column(
                    Modifier.weight(1f).height(76.dp).selectable(on, role = Role.Tab) { onSelect(screen) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, null, Modifier.size(32.dp), tint = color)
                    Text(label, fontSize = size, maxLines = 1, softWrap = false, fontWeight = if (on) FontWeight.Black else FontWeight.Medium, color = color)
                }
            }
        } }
    }
}
