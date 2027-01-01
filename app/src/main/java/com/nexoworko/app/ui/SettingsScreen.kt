package com.nexoworko.app.ui

import com.nexoworko.app.data.capital
import androidx.compose.material3.AlertDialog
import com.nexoworko.app.data.DistanceUnit
import com.nexoworko.app.data.WeightUnit
import com.nexoworko.app.data.Units
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import android.app.UiModeManager
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings as AndroidSettings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.nexoworko.app.BuildConfig
import com.nexoworko.app.ai.ApiKeys
import com.nexoworko.app.data.BackupProvider
import com.nexoworko.app.data.Settings
import com.nexoworko.app.data.VoiceLanguage
import com.nexoworko.app.data.formatSeconds
import com.nexoworko.app.data.trim
import com.nexoworko.app.voice.Persona
import java.time.LocalDate

/** Each page of the settings, in the order they are listed. */
enum class SettingsPage(val label: String, val about: String, val icon: ImageVector) {
    VOICE("Voice", "who talks, and what you say", Icons.Outlined.Mic),
    WORKOUT("Workout", "units, rest and equipment", Icons.Filled.FitnessCenter),
    NOTIFICATIONS("Notifications", "what you are told, and when", Icons.Outlined.Notifications),
    AI("AI", "the key for the coach", Icons.Filled.AutoAwesome),
    DATA("Data", "backup, export and import", Icons.Outlined.Save),
}

@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(title, onBack); content() }

/** The way to the five pages, with what is looked for most right here: the sound, the widgets and the update. */
@Composable
fun SettingsScreen(vm: GymViewModel, s: Settings, onBack: () -> Unit, onPage: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    Page("Settings", onBack) {
        ToggleTile("Sound", s.speak, vm::setSpeak, sub = if (s.speak) "Speaks out loud" else "Muted. You still get the words as text")
        ToggleTile("LOG IT on the left", s.logLeft, { on -> vm.changeSettings { it.copy(logLeft = on) } }, sub = if (s.logLeft) "In the widgets too" else "It is on the right now")
        SettingsPage.entries.forEach { p ->
            RowCard({ onPage(p) }) {
                Icon(p.icon, null, Modifier.padding(end = 16.dp).size(28.dp), tint = Accent)
                Column(Modifier.weight(1f)) {
                    Text(p.label, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(p.about.capital(), fontSize = 16.sp, color = Muted)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
            }
        }
        BigButton("WIDGETS", { context.startActivity(android.content.Intent(context, com.nexoworko.app.widget.WidgetActivity::class.java)) }, Modifier.fillMaxWidth(), sub = "add one or build your own")
        Heading("App version ${BuildConfig.VERSION_NAME}")
        UpdateCard(vm, always = true)
        Text("Updates come from github.com/donkeyhigh/nexoworko", Modifier.padding(bottom = 16.dp), fontSize = 15.sp, color = Muted)
        // Android draws these itself, so the app can only point at the switch.
        if (context.getSystemService(UiModeManager::class.java).nightMode != UiModeManager.MODE_NIGHT_YES) {
            Heading("Dark mode")
            BigButton("MAKE THE PHONE DARK TOO", { runCatching { context.startActivity(Intent(AndroidSettings.ACTION_DISPLAY_SETTINGS)) } }, Modifier.fillMaxWidth(), fontSize = 18.sp, sub = "keyboard, notifications and file picker")
            Text("nexoworko is always dark. Those parts belong to Android and follow the phone.", fontSize = 16.sp, color = Muted)
        }
    }
}

@Composable
fun SettingsPageScreen(vm: GymViewModel, s: Settings, page: SettingsPage, onBack: () -> Unit, onCommands: () -> Unit, onGuide: () -> Unit, onKit: () -> Unit, onNeedNotifications: () -> Unit) = Page(page.label, onBack) {
    when (page) {
        SettingsPage.VOICE -> VoicePage(vm, s, onCommands, onGuide)
        SettingsPage.WORKOUT -> WorkoutPage(vm, s, onKit)
        SettingsPage.NOTIFICATIONS -> NotificationsPage(vm, s, onNeedNotifications)
        SettingsPage.AI -> AiPage(vm, s)
        SettingsPage.DATA -> DataPage(vm, s)
    }
}

/** Asks before the voice for adults, every time it is chosen. */
@Composable
fun AdultDialog(onNo: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onNo,
    title = { Text("Are you sure you want this shit?", fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Black) },
    text = { Text("Swearing and crude jokes. For adults.", fontSize = 16.sp, color = Muted) },
    confirmButton = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton("Hell yea! Give it to me!", onYes, Modifier.fillMaxWidth(), color = Accent)
            BigButton("Nope. Screw this..", onNo, Modifier.fillMaxWidth())
        }
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.VoicePage(vm: GymViewModel, s: Settings, onCommands: () -> Unit, onGuide: () -> Unit) {
    Heading("Who talks back")
    var asking by remember { mutableStateOf(false) }
    if (asking) AdultDialog({ asking = false }) { asking = false; vm.setPersona(Persona.RUDE, agreed = true) }
    Persona.choices.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { p -> Choice(p.label, p == s.persona, Modifier.weight(1f)) { if (p == Persona.RUDE && p != s.persona) asking = true else vm.setPersona(p) } }
        }
    }
    Panel {
        Text(s.persona.about, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("“${s.persona.sample(saysNorwegian())}”", Modifier.padding(top = 4.dp), fontSize = 17.sp, lineHeight = 21.sp, color = Cool)
    }
    ToggleTile("Sound", s.speak, vm::setSpeak, sub = if (s.speak) "Speaks out loud" else "Muted. You still get the words as text")
    if (s.speak) {
        val hasKey = remember { vm.hasGeminiKey() }
        val problem by vm.voiceProblem.collectAsState()
        ToggleTile("AI voice", s.aiVoice && hasKey, { on -> if (hasKey) vm.setAiVoice(on) }, sub = when {
            !hasKey -> "More alive. Needs a Gemini key, see AI in Settings"
            !s.aiVoice -> "More alive. Sends the words to Google and uses your Gemini quota"
            else -> problem?.let { "$it. The phone's voice helps out" } ?: "New sentences take a moment, then they are kept on the phone"
        })
        val ai = s.aiVoice && hasKey
        val voices = vm.voiceChoices(s.persona, ai)
        if (voices > 1) BigButton("ANOTHER VOICE", { vm.setPersona(s.persona, (s.voiceTurn + 1) % voices) }, Modifier.fillMaxWidth(), height = 64.dp, fontSize = 17.sp, sub = "${s.voiceTurn.mod(voices) + 1} of $voices" + if (ai) " AI voices" else " on this phone")
    }

    if (s.speak) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val voices = vm.voiceChoices(Persona.COACH, s.aiVoice && vm.hasGeminiKey())
        BigButton("HEAR COACH", { vm.hearCoach() }, Modifier.weight(1f), height = 64.dp, fontSize = 17.sp, sub = "calm and dry")
        if (voices > 1) BigButton("CHANGE", { vm.hearCoach((s.coachTurn + 1) % voices) }, Modifier.weight(1f), height = 64.dp, fontSize = 17.sp, sub = "coach ${s.coachTurn.mod(voices) + 1} of $voices")
    }

    Heading("Voice language")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VoiceLanguage.entries.forEach { l -> Choice(l.label, l == s.language) { vm.changeSettings { it.copy(language = l) } } }
    }
    Text("What you speak. The app answers in English. The two brutally honest ones joke in Norwegian, if the phone has a Norwegian voice.", fontSize = 16.sp, color = Muted)
    BigButton("MY COMMANDS", onCommands, Modifier.fillMaxWidth(), sub = "your own words and short forms")
    BigButton("WHAT CAN I SAY?", onGuide, Modifier.fillMaxWidth(), sub = "everything the app understands")
    ToggleTile("Volume up = mic", s.volumeKeyMic, { on -> vm.changeSettings { it.copy(volumeKeyMic = on) } }, sub = "During a workout")

    ToggleTile("Hands-free", s.handsFree, { on -> vm.changeSettings { it.copy(handsFree = on) } }, sub = "Mic opens when the rest is over")
}

@Composable
private fun ColumnScope.WorkoutPage(vm: GymViewModel, s: Settings, onKit: () -> Unit) {
    BigButton("MY EQUIPMENT", onKit, Modifier.fillMaxWidth(), sub = "what you have, and how heavy")
    Panel { SmallStepper(if (s.restSeconds == 0) "Off" else formatSeconds(s.restSeconds), "rest between sets", { vm.changeSettings { it.copy(restSeconds = (it.restSeconds - 15).coerceAtLeast(0)) } }, { vm.changeSettings { it.copy(restSeconds = (it.restSeconds + 15).coerceAtMost(600)) } }) }
    if (s.restSeconds > 0) ToggleTile("Rest after every set", s.restAnywhere, { on -> vm.changeSettings { it.copy(restAnywhere = on) } }, sub = if (s.restAnywhere) "Also what you log without starting a workout" else "Only in a started workout")
    Panel { SmallStepper(Units.shown(s.barWeight).trim(), "${Units.weight.label} barbell", { vm.changeSettings { it.copy(barWeight = Units.stepMass(it.barWeight, false, 2.5, 5.0)) } }, { vm.changeSettings { it.copy(barWeight = Units.stepMass(it.barWeight, true, 2.5, 5.0).coerceAtMost(50.0)) } }) }
    ToggleTile("Stay on the lock screen", s.overLock, { on -> vm.changeSettings { it.copy(overLock = on) } }, sub = "Train without unlocking. The rest of the app still asks")
    ToggleTile("Celebrate records", s.celebrate, { on -> vm.changeSettings { it.copy(celebrate = on) } })

    Heading("Units")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WeightUnit.entries.forEach { u -> Choice(if (u == WeightUnit.KG) "Kilos (kg)" else "Pounds (lb)", u == s.weightUnit, Modifier.weight(1f)) { vm.setWeightUnit(u) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DistanceUnit.entries.forEach { u -> Choice(if (u == DistanceUnit.METRIC) "Meters, km" else "Feet, miles", u == s.distanceUnit, Modifier.weight(1f)) { vm.changeSettings { it.copy(distanceUnit = u) } } }
    }
    Text("Old workouts are kept and shown in the unit you pick. You can always say the other one: \"${if (s.weightUnit == WeightUnit.KG) "180 pounds" else "80 kilos"}\".", fontSize = 16.sp, color = Muted)
}

@Composable
private fun ColumnScope.NotificationsPage(vm: GymViewModel, s: Settings, onNeedNotifications: () -> Unit) {
    val context = LocalContext.current
    fun switch(on: Boolean, change: (Settings) -> Settings) { vm.changeSettings(change); if (on) onNeedNotifications() }
    ToggleTile("All notifications", s.notifications, { on -> switch(on) { it.copy(notifications = on) } }, sub = if (s.notifications) "Off silences every one of them" else "Your choices are kept for later")
    if (s.notifications) {
        // Android has the last word, and says nothing when it turns them down.
        val allowed = remember(LocalWindowInfo.current.isWindowFocused) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
        if (!allowed) BigButton("BLOCKED BY ANDROID", { runCatching { context.startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)) } }, Modifier.fillMaxWidth(), color = Warm, sub = "tap to allow notifications")
        ToggleTile("Rest is over", s.restNotice, { on -> switch(on) { it.copy(restNotice = on) } }, sub = "When the app is not on screen")
        ToggleTile("Running workout", s.lockScreen, { on -> switch(on) { it.copy(lockScreen = on) } }, sub = "Rest timer, SAME and UNDO on the lock screen")
        ToggleTile("Training days", s.remindersOn, { on -> switch(on) { it.copy(remindersOn = on) } }, sub = "Reminds you on the days you pick")
        if (s.remindersOn) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").withIndex().chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (i, d) ->
                    val on = i + 1 in s.trainingDays
                    BigButton(d, { vm.changeSettings { it.copy(trainingDays = if (on) it.trainingDays - (i + 1) else it.trainingDays + (i + 1)) } }, Modifier.weight(1f), color = if (on) Accent else CardHigh, height = 64.dp, fontSize = 18.sp)
                }
            }
        }
        ToggleTile("After a break", s.nudgeOn, { on -> switch(on) { it.copy(nudgeOn = on) } }, sub = "When you have not trained for some days")
        if (s.nudgeOn) Panel { SmallStepper(if (s.inactivityDays == 1) "1 day" else "${s.inactivityDays} days", "without a workout", { vm.changeSettings { it.copy(inactivityDays = (it.inactivityDays - 1).coerceAtLeast(1)) } }, { vm.changeSettings { it.copy(inactivityDays = (it.inactivityDays + 1).coerceAtMost(30)) } }) }
        if (s.remindersOn || s.nudgeOn) Panel { SmallStepper("%02d:%02d".format(s.reminderMinute / 60, s.reminderMinute % 60), "time for reminders", { vm.changeSettings { it.copy(reminderMinute = (it.reminderMinute + 1410) % 1440) } }, { vm.changeSettings { it.copy(reminderMinute = (it.reminderMinute + 30) % 1440) } }) }
        ToggleTile("Fasting goal", s.fastNotice, { on -> switch(on) { it.copy(fastNotice = on) } }, sub = "When a fast reaches ${s.fastGoal} h")
        ToggleTile("Weekly report", s.weeklyReport, { on -> switch(on) { it.copy(weeklyReport = on) } }, sub = "Sunday at 18:00")
        ToggleTile("Monthly report", s.monthlyReport, { on -> switch(on) { it.copy(monthlyReport = on) } }, sub = "The 1st at 10:00")
    }
}

@Composable
private fun ColumnScope.AiPage(vm: GymViewModel, s: Settings) {
    val clipboard = LocalClipboardManager.current
    val links = LocalUriHandler.current
    var aiStatus by remember { mutableStateOf<List<String>>(emptyList()) }
    var keysChanged by remember { mutableIntStateOf(0) }
    var fetching by rememberSaveable { mutableStateOf(false) }
    var guide by rememberSaveable { mutableStateOf(false) }

    fun paste(save: (String) -> Unit) {
        val key = ApiKeys.clean(clipboard.getText()?.text) ?: run { aiStatus = listOf("No API key copied yet. Copy the whole key first"); return }
        save(key)
        keysChanged++
        aiStatus = listOf("Key saved. Testing…")
        vm.testAi { aiStatus = it }
    }

    fun saveGemini(key: String) {
        vm.setGeminiKey(key) { aiStatus = it }
        keysChanged++
        fetching = false
    }

    // Back from Google with a key copied: take it without another tap. Android only shares the clipboard with a focused app.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) { if (focused && fetching) ApiKeys.find(clipboard.getText()?.text)?.let(::saveGemini) }

    Text("Plain phrases are read by the app itself. If that fails, your words and a short recent log go to Gemini, then to the backup. Turning speech into text is done by Android's own speech service.", fontSize = 16.sp, color = Muted)
    val hasGemini = remember(keysChanged) { vm.hasGeminiKey() }
    val hasBackup = remember(keysChanged, s.backupProvider) { vm.hasBackupKey() }
    if (hasGemini) BigButton(if (guide) "HIDE HELP" else "HOW TO GET A NEW KEY", { guide = !guide }, Modifier.fillMaxWidth(), fontSize = 17.sp, height = 60.dp)
    if (!hasGemini || guide) Panel {
        Text("Get your Gemini key", fontSize = 20.sp, fontWeight = FontWeight.Black)
        listOf(
            "Tap GET KEY. Google AI Studio opens.",
            "Sign in with your Google account and accept the terms.",
            "Tap Create API key, or use the one Google has made for you.",
            "Copy the whole key.",
            "Come back here. The app picks it up, or tap PASTE.",
        ).forEachIndexed { i, step ->
            Row(Modifier.padding(top = 8.dp)) {
                Text("${i + 1}", Modifier.width(28.dp), fontSize = 18.sp, fontWeight = FontWeight.Black, color = Accent)
                Text(step, fontSize = 17.sp)
            }
        }
        Text(
            "New keys usually start with AQ. and older ones with AIza. Both can be used, but Google turns down old keys marked Unrestricted. A new key can take a minute to start working. Keep it to yourself.",
            Modifier.padding(vertical = 10.dp), fontSize = 15.sp, color = Muted,
        )
        BigButton("GET KEY", { if (runCatching { links.openUri(ApiKeys.GEMINI_PAGE) }.isSuccess) fetching = true else aiStatus = listOf("Open ${ApiKeys.GEMINI_PAGE} in a browser") }, Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.OpenInNew, color = Accent, sub = "aistudio.google.com")
    }
    BigButton(
        if (hasGemini) "✓ GEMINI KEY" else "PASTE GEMINI KEY",
        { ApiKeys.clean(clipboard.getText()?.text)?.let(::saveGemini) ?: run { aiStatus = listOf("No API key copied yet. Copy the whole key first") } },
        Modifier.fillMaxWidth(), icon = Icons.Filled.ContentPaste, sub = if (hasGemini) "tap to replace from clipboard" else "copy it first, then tap",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BackupProvider.entries.forEach { p -> BigButton(p.label, { vm.changeSettings { it.copy(backupProvider = p) } }, Modifier.weight(if (p == BackupProvider.OPENROUTER) 1.4f else 1f), color = if (p == s.backupProvider) Accent else CardHigh, height = 64.dp, fontSize = 15.sp) }
    }
    BigButton(if (hasBackup) "✓ ${s.backupProvider.label.uppercase()} KEY" else "PASTE ${s.backupProvider.label.uppercase()} KEY", { paste(vm::setBackupKey) }, Modifier.fillMaxWidth(), icon = Icons.Filled.ContentPaste, sub = "backup if Gemini is down")
    if (hasGemini || hasBackup) BigButton("TEST AI", { aiStatus = listOf("Testing…"); vm.testAi { aiStatus = it } }, Modifier.fillMaxWidth())
    aiStatus.forEach { Text(it, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun ColumnScope.DataPage(vm: GymViewModel, s: Settings) {
    var note by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf<Uri?>(null) }
    val fileName = "nexoworko-${LocalDate.now()}.json"
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let { u -> vm.export(u) { m -> note = m } } }
    val auto = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let { u -> vm.enableAutoBackup(u) { m -> note = m } } }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importing = it }

    BigButton(if (s.backupUri != null) "✓ AUTO BACKUP" else "AUTO BACKUP", { auto.launch("nexoworko-backup.json") }, Modifier.fillMaxWidth(), sub = if (s.backupUri != null) "after every workout · tap to move" else "pick where to save after workouts")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("EXPORT", { export.launch(fileName) }, Modifier.weight(1f), icon = Icons.Filled.Upload, fontSize = 17.sp)
        BigButton("IMPORT", { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, Modifier.weight(1f), icon = Icons.Filled.Download, fontSize = 17.sp)
    }
    if (note.isNotEmpty()) Text(note, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    importing?.let { uri ->
        Confirm("Replace everything?", "The backup replaces all workouts on this phone.", "REPLACE", onNo = { importing = null }) { importing = null; vm.import(uri) { note = it } }
    }
}
