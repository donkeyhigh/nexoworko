package com.nexoworko.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Settings
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.formatSeconds
import com.nexoworko.app.strava.StravaActivityInfo
import com.nexoworko.app.strava.StravaFile
import com.nexoworko.app.strava.StravaKeys
import com.nexoworko.app.strava.StravaPost
import java.time.LocalDate
import java.time.YearMonth

/** Strava wants the user to be told. */
private const val GONE = "Disconnected. The key and everything from Strava are deleted from this phone."
private const val API_PAGE = "https://www.strava.com/settings/api"

@Composable
internal fun ColumnScope.StravaPage(vm: GymViewModel, s: Settings) {
    val account by vm.strava.account.collectAsState()
    val context = LocalContext.current
    val links = LocalUriHandler.current
    var note by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(false) }
    if (account.connected) {
        Panel {
            Text("✓ Connected" + if (account.name.isEmpty()) "" else " as ${account.name}", fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text("Open a workout and tap SEND TO STRAVA, also an old one.", Modifier.padding(top = 6.dp), fontSize = 17.sp)
        }
        ToggleTile("Send by itself", s.stravaAuto, vm.strava::setAuto, sub = if (s.stravaAuto) "When you finish a workout, or three hours after the last set" else "Off. You choose what to send")
        ToggleTile("Show Strava in the calendar", s.stravaShow && account.canRead, { on ->
            if (!on) vm.strava.hide() else if (account.canRead) vm.strava.show()
            else vm.strava.keys()?.let { k -> if (runCatching { context.startActivity(vm.strava.ask(k, read = true)) }.isFailure) note = "There is no browser on this phone" }
        }, sub = if (account.canRead) "Runs, rides and everything else, on their day" else "Runs, rides and everything else. Strava asks you first")
        if (account.problem.isNotEmpty()) Text(account.problem, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Warm)
        if (note.isNotEmpty()) Text(note, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        What()
        Text(
            "What is fetched is the name, kind, time, distance, heart rate and device of your activities, but not those set to Only You. It is shown to you alone, is not kept on the phone, does not count in your statistics and never reaches the coach or any AI. Turn it off, or disconnect, and it is gone at once.",
            fontSize = 16.sp, color = Muted,
        )
        BigButton("DISCONNECT", { asking = true }, Modifier.fillMaxWidth(), fontSize = 18.sp, contentColor = Danger, sub = "what is on Strava stays there")
        if (asking) Confirm("Disconnect from Strava?", "The key and everything fetched from Strava are deleted from this phone.", "DISCONNECT", onNo = { asking = false }) { asking = false; gone = true; Toast.makeText(context, GONE, Toast.LENGTH_LONG).show(); vm.strava.disconnect() }
        return
    }
    if (gone) Text("✓ $GONE", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    val saved = remember { vm.strava.keys() }
    var id by rememberSaveable { mutableStateOf(saved?.id.orEmpty()) }
    // Not kept with the state of the screen, which Android writes to disk.
    var secret by remember { mutableStateOf(saved?.secret.orEmpty()) }
    if (account.problem.isNotEmpty()) Text(account.problem, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Warm)
    Panel {
        Text("Connect to Strava", fontSize = 20.sp, fontWeight = FontWeight.Black)
        listOf(
            "You need a Strava subscription. Strava asks that of everybody who makes a key.",
            "Tap MAKE A KEY and sign in to Strava.",
            "Make an app. Any name and website will do, but write localhost as Authorization Callback Domain.",
            "Copy Client ID and Client Secret into the boxes here.",
            "Tap CONNECT, and let nexoworko upload activities.",
        ).forEachIndexed { i, step ->
            Row(Modifier.padding(top = 8.dp)) {
                Text("${i + 1}", Modifier.width(28.dp), fontSize = 18.sp, fontWeight = FontWeight.Black, color = Accent)
                Text(step, Modifier.weight(1f), fontSize = 17.sp)
            }
        }
        Text("The key is yours alone. Strava does not allow sharing it, so friends have to make their own.", Modifier.padding(vertical = 10.dp), fontSize = 15.sp, color = Muted)
        BigButton("MAKE A KEY", { if (runCatching { links.openUri(API_PAGE) }.isFailure) note = "Open $API_PAGE in a browser" }, Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.OpenInNew, sub = "strava.com/settings/api")
    }
    val style = TextStyle(fontSize = 20.sp, color = Ink)
    OutlinedTextField(id, { id = it.filter(Char::isDigit).take(12) }, Modifier.fillMaxWidth(), label = { Text("Client ID") }, singleLine = true, textStyle = style, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    OutlinedTextField(secret, { secret = it.filter(Char::isLetterOrDigit).take(80) }, Modifier.fillMaxWidth(), label = { Text("Client Secret") }, singleLine = true, textStyle = style, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
    val ready = id.isNotEmpty() && secret.length >= 20 && !account.busy
    BigButton(
        if (account.busy) "CONNECTING…" else "CONNECT", { if (runCatching { context.startActivity(vm.strava.ask(StravaKeys(id, secret), read = s.stravaShow)) }.isFailure) note = "There is no browser on this phone" },
        Modifier.fillMaxWidth(), color = if (ready) Accent else CardHigh, enabled = ready, sub = if (ready) "opens Strava" else null,
    )
    if (note.isNotEmpty()) Text(note, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    What()
}

@Composable
private fun What() {
    val links = LocalUriHandler.current
    Text(
    "Strava gets the day, time and name of the workout, and its exercises, sets, reps and weights. Warm-ups, body weight, injuries, fasting and notes stay here. Who can see it is up to your settings on Strava.",
        fontSize = 16.sp, color = Muted,
    )
    BigButton("PRIVACY AND HELP", { runCatching { links.openUri("https://github.com/donkeyhigh/nexoworko#strava-optional") } }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 16.sp)
}

/** What Strava has on [day], apart from the workouts that came from here. On its own, because it may not be mixed with the log. */
@Composable
internal fun StravaDay(vm: GymViewModel, s: Settings, day: LocalDate) {
    val account by vm.strava.account.collectAsState()
    val months by vm.strava.months.collectAsState()
    val posts by vm.strava.posts.collectAsState()
    val problem by vm.strava.showProblem.collectAsState()
    if (!s.stravaShow || !account.canRead) return
    val month = YearMonth.from(day)
    // Again when the app comes back, in case an hour has gone.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(month, focused) { if (focused) vm.strava.load(month) }
    val links = LocalUriHandler.current
    var all by rememberSaveable { mutableStateOf(false) }
    val own = posts.orEmpty().values.mapNotNull { it.activityId }.toSet()
    val list = months[month]?.list?.filter { it.id !in own }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("From Strava")
        if (problem.isNotEmpty() && list == null) Text(problem, fontSize = 16.sp, color = Warm)
        else if (list == null) Text(if (month > YearMonth.now()) "Nothing yet" else "Fetching…", fontSize = 16.sp, color = Muted)
        else {
            val shown = if (all) list else list.filter { it.day == day }
            if (shown.isEmpty()) Text(if (all) "Nothing this month" else "Nothing on this day", fontSize = 16.sp, color = Muted)
            shown.forEach { a ->
                RowCard({ runCatching { links.openUri("https://www.strava.com/activities/${a.id}") } }) {
                    Column(Modifier.weight(1f)) {
                        Text((if (all) "${a.day.dayOfMonth}. " else "") + a.name.ifEmpty { a.sport }, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(a.line(), fontSize = 16.sp, color = Cool)
                        if (a.device.isNotEmpty()) Text(a.device, fontSize = 15.sp, color = Muted)
                        Text("View on Strava", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            val more = list.size - list.count { it.day == day }
            if (all || more > 0) BigButton(if (all) "ONLY THIS DAY" else "THE WHOLE MONTH", { all = !all }, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 16.sp, sub = if (all) null else "$more more from Strava")
        }
    }
}

/** "Run · 5.2 km · 28:10 · 151 bpm". */
internal fun StravaActivityInfo.line() = listOfNotNull(sport.ifEmpty { null }, Units.length(km).takeIf { km > 0 }, formatSeconds(seconds).takeIf { seconds > 0 }, pulse?.let { "$it bpm" }).joinToString(" · ")

/** Sends a workout, or tells how that went. Nothing for somebody who does not use Strava. */
@Composable
internal fun StravaButton(vm: GymViewModel, data: GymData, id: Long) {
    val account by vm.strava.account.collectAsState()
    val posts by vm.strava.posts.collectAsState()
    val post = (posts ?: return)[id]
    val s = data.sessionById[id] ?: return
    val sets = data.setsBySession[id].orEmpty()
    val links = LocalUriHandler.current
    var asking by remember { mutableStateOf(false) }
    if (post == null && !account.connected || s.endedAt == null || sets.all { it.warmup }) return
    val wide = Modifier.fillMaxWidth()
    val view: @Composable (Modifier) -> Unit = { m -> BigButton("View on Strava", { runCatching { links.openUri("https://www.strava.com/activities/${post?.activityId}") } }, m, fontSize = 17.sp, height = 64.dp) }
    when (post?.state) {
        null -> BigButton("SEND TO STRAVA", { vm.strava.send(id) }, wide, icon = Icons.Filled.Upload, sub = "exercises, sets, reps and weights")
        StravaPost.WAITING -> Panel {
            Text("On its way to Strava", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Cool)
            Text(
                if (!account.connected) "Connect to Strava again in Settings. Then it is sent"
                else if (post.uploadId != null) "Strava is working on it" else if (post.tries > 0) "Did not get through yet. It is sent by itself" else "Sending…",
                fontSize = 16.sp, color = Muted,
            )
        }
        StravaPost.SENT -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val changed = remember(s, sets, post) { post.print.isNotEmpty() && post.print != StravaFile.print(s, sets) }
            Text(if (changed) "On Strava, but changed here since" else "✓ Sent to Strava", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (changed) Warm else Accent)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (post.activityId != null) view(Modifier.weight(1.3f))
                if (account.connected) BigButton("SEND AGAIN", { asking = true }, Modifier.weight(1f), fontSize = 17.sp, height = 64.dp)
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Not sent to Strava. ${post.problem}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Warm)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (post.activityId != null) view(Modifier.weight(1.3f))
                if (account.connected) BigButton("TRY AGAIN", { vm.strava.send(id) }, Modifier.weight(1f), fontSize = 17.sp, height = 64.dp)
            }
        }
    }
    if (asking) Confirm("Send it again?", "Delete the old one on Strava first. Otherwise Strava turns the new one down as a copy.", "SEND AGAIN", danger = false, onNo = { asking = false }) { asking = false; vm.strava.send(id) }
}
