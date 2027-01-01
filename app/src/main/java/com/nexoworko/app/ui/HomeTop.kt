package com.nexoworko.app.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.voice.Examples

private val Edge = Color(0xFF2C3238)
private val Key = Color(0xFF282E38)
private const val GAP = 6
private const val PAD = 4

/** The names the start screen and its widget share, so the same button is called the same everywhere. */
object Names {
    const val LOG = "LOG IT"
    const val SAME = "SAME"
    const val ADD = "ADD SET"
    const val FAST = "FAST"
    const val SETTINGS = "SETTINGS"
    const val MINIMIZE = "MINIMIZE ALL"
    const val MAXIMIZE = "MAXIMIZE ALL"
    const val MUTE_VOICE = "MUTE VOICE"
    const val MUTE_ALL = "MUTE ALL"
    const val COACH = "COACH"
    fun fold(anyOpen: Boolean) = if (anyOpen) MINIMIZE else MAXIMIZE
}

/** The voice button, and four small ones beside it. While it listens, what it hears takes their place, so nothing below moves. */
@Composable
fun HomeTop(vm: GymViewModel, data: GymData, ui: WorkoutUi, anyOpen: Boolean, onOpenAll: (Boolean) -> Unit, onSettings: () -> Unit, onMic: () -> Unit, onNeedNotifications: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf(false) }
    val fast = data.fast
    val now = thisMinute()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
    val fastWords = if (fast == null) Names.FAST else "${Fasting.short(fast, now)} ${Names.FAST}"
    val say = maxWidth * 0.32f
    val inner = maxWidth - say - 8.dp - (2 * GAP).dp
    val left = inner * 0.53f
    val right = inner - left
    val (size, fits) = remember(maxWidth, density, fastWords, anyOpen) {
        with(density) {
            // Large text may make the buttons taller, up to a point.
            Fits.together(
                listOf(FitCell(fastWords, (left - (GAP + 2 * PAD).dp).toPx(), fast == null), FitCell(Names.SETTINGS, (right - (GAP + 2 * PAD).dp).toPx()), FitCell(Names.fold(anyOpen), (left - (GAP + 2 * PAD).dp).toPx())),
                56.dp.toPx(), 14.sp.toPx(), 7.dp.toPx(),
            ) { t, px -> measurer.measure(t, style.copy(fontSize = px.toSp())).size.width.toFloat() }.let { (px, f) -> px.toSp() to f }
        }
    }
    // These two share the room of one button, so they have a size of their own and no picture.
    val (muteSize, mutes) = remember(maxWidth, density) {
        with(density) {
            val room = (right / 2 - (GAP + 4).dp).toPx()
            Fits.together(listOf(FitCell(Names.MUTE_VOICE, room, false), FitCell(Names.MUTE_ALL, room, false)), 42.dp.toPx(), 13.sp.toPx(), 7.dp.toPx()) { t, px -> measurer.measure(t, style.copy(fontSize = px.toSp())).size.width.toFloat() }.let { (px, f) -> px.toSp() to f }
        }
    }
    val cell = with(density) { maxOf(50.dp, (size * 1.2f).toDp() * fits.maxOf { it.lines.size } + (GAP + 6).dp, (muteSize * 1.2f).toDp() * mutes.maxOf { it.lines.size } + (GAP + 4).dp) }
    Row(Modifier.fillMaxWidth().height(cell * 2 + (2 * GAP).dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.logLeft) LogIt(ui, onMic, Modifier.width(say).fillMaxHeight(), say)
        Box(Modifier.weight(1f).fillMaxHeight().border(1.dp, Edge, RoundedCornerShape(16.dp)).padding(GAP.dp)) {
            if (ui.phase == VoicePhase.IDLE) Column {
                Row(Modifier.weight(1f)) {
                    Face(fits[0], size, Icons.Filled.Timer, Modifier.width(left), if (fast == null) Ink else Cool, if (fast == null) "${Names.FAST}, start a fast" else "${Names.FAST}, ${Fasting.words(fast, now)}") { asking = true }
                    Face(fits[1], size, Icons.Filled.Settings, Modifier.width(right), Ink, Names.SETTINGS, onSettings)
                }
                Row(Modifier.weight(1f)) {
                    Face(fits[2], size, if (anyOpen) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull, Modifier.width(left), Ink, Names.fold(anyOpen)) { onOpenAll(!anyOpen) }
                    Key(
                        mutes[0], muteSize, Icons.AutoMirrored.Filled.VolumeOff, if (s.speak) Ink else Accent,
                        Modifier.width(right / 2).toggleable(!s.speak, role = Role.Switch) { vm.setSpeak(!it) }.semantics { contentDescription = "Mute the voice"; stateDescription = if (s.speak) "Off" else "On" },
                    )
                    Key(
                        mutes[1], muteSize, Icons.AutoMirrored.Filled.VolumeOff, if (s.sounds) Ink else Accent,
                        Modifier.width(right / 2).toggleable(!s.sounds, role = Role.Switch) { vm.setSound(!it) }.semantics { contentDescription = "Mute the voice and all sounds"; stateDescription = if (s.sounds) "Off" else "On" },
                    )
                }
            } else Heard(ui, Modifier.fillMaxSize())
        }
        if (!s.logLeft) LogIt(ui, onMic, Modifier.width(say).fillMaxHeight(), say)
    }
    if (asking) FastDialog(data.fasts, s.fastGoal, { vm.startFast(it); if (s.fastNotice) onNeedNotifications() }, vm::stopFast, vm::saveFast) { asking = false }
}

/** The words heard so far, or what could be said. */
@Composable
private fun Heard(ui: WorkoutUi, modifier: Modifier) = Column(modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center) {
    val waiting = ui.heard.isEmpty() && ui.phase == VoicePhase.LISTENING
    if (waiting && ui.message.isEmpty()) {
        Text("Say something like", fontSize = 13.sp, lineHeight = 16.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Rotating(remember { Examples.log() }, 4_000, Modifier.fillMaxWidth(), fontSize = 17.sp, lines = 3)
    } else Text(ui.heard.let { if (it.length > 90) "…" + it.takeLast(90).substringAfter(' ') else it }.ifEmpty { ui.message.ifEmpty { "Thinking…" } }, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 4, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun LogIt(ui: WorkoutUi, onMic: () -> Unit, modifier: Modifier, width: Dp) {
    val listening = ui.phase == VoicePhase.LISTENING
    val color by animateColorAsState(if (listening) Danger else if (ui.phase == VoicePhase.THINKING) Warm else Accent, label = "log")
    val words = when (ui.phase) { VoicePhase.LISTENING -> "LISTENING"; VoicePhase.THINKING -> "THINKING"; VoicePhase.IDLE -> Names.LOG }
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontWeight = FontWeight.Black, letterSpacing = 0.sp)
    val size = with(LocalDensity.current) { Fits.size(words.replace(' ', '\u00A0'), (width - 12.dp).toPx(), 22.sp.toPx().coerceAtMost(30.dp.toPx())) { t, px -> measurer.measure(t, style.copy(fontSize = px.toSp())).size.width * 1.02f }.toSp() }
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(color).clickable(role = Role.Button, onClick = onMic).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(if (listening) Icons.Filled.GraphicEq else Icons.Filled.Mic, null, Modifier.size(44.dp), tint = OnAccent)
        Text(words, style = style, fontSize = size, color = OnAccent, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Face(fit: Fit, size: TextUnit, icon: ImageVector, modifier: Modifier, ink: Color, about: String, onClick: () -> Unit) =
    Key(fit, size, icon, ink, modifier.clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = about })

/** What is seen is a little smaller than what can be tapped. */
@Composable
private fun Key(fit: Fit, size: TextUnit, icon: ImageVector, ink: Color, modifier: Modifier) = Box(modifier.fillMaxSize().padding((GAP / 2).dp).clip(RoundedCornerShape(10.dp)).background(Key).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (fit.icon) with(LocalDensity.current) { Icon(icon, null, Modifier.padding(end = (size * 0.35f).toDp()).size((size * 1.2f).toDp()), tint = ink) }
        Text(fit.text, fontSize = size, lineHeight = size * 1.2f, letterSpacing = 0.sp, fontWeight = FontWeight.Medium, color = ink, textAlign = TextAlign.Center, softWrap = false)
    }
}
