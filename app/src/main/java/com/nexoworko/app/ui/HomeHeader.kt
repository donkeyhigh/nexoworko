package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.data.Fasting

private val Edge = Color(0xFF2C3238)

/** The name, one button that opens or closes every exercise, the voice and the fast below it, and the settings. */
@Composable
fun HomeHeader(vm: GymViewModel, data: GymData, anyOpen: Boolean, onOpenAll: (Boolean) -> Unit, onNeedNotifications: () -> Unit, onSettings: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    // On a narrow phone or with large text the buttons get a line of their own, so the name and the settings always fit.
    val beside = maxWidth / LocalDensity.current.fontScale >= 330.dp
    val name: @Composable RowScope.() -> Unit = {
        Text("nexoworko", Modifier.weight(1f), fontSize = 24.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
    val settings: @Composable () -> Unit = {
        IconButton(onSettings, Modifier.size(width = 42.dp, height = 48.dp)) { Icon(Icons.Outlined.Settings, "Settings", Modifier.size(26.dp), tint = Muted) }
    }
    if (beside) Row(verticalAlignment = Alignment.CenterVertically) {
        name()
        Buttons(vm, data, anyOpen, onOpenAll, onNeedNotifications, Modifier.width(172.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)))
        settings()
    } else Column {
        Row(verticalAlignment = Alignment.CenterVertically) { name(); settings() }
        Buttons(vm, data, anyOpen, onOpenAll, onNeedNotifications, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Buttons(vm: GymViewModel, data: GymData, anyOpen: Boolean, onOpenAll: (Boolean) -> Unit, onNeedNotifications: () -> Unit, modifier: Modifier) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf(false) }
    Column(modifier) {
        Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenAll(!anyOpen) }.heightIn(min = 48.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            Face(if (anyOpen) "Minimize All" else "Expand All", null, Color(0xFF343A44), Ink, 14)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.weight(0.8f).toggleable(!s.speak, role = Role.Switch) { vm.setSpeak(!it) }.semantics { contentDescription = "Mute the voice"; stateDescription = if (s.speak) "Off" else "On" }
                    .heightIn(min = 48.dp).padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (s.speak) Face("Mute", Icons.AutoMirrored.Filled.VolumeUp, Card, Ink, 12, silent = true)
                else Face("Muted", Icons.AutoMirrored.Filled.VolumeOff, Warm, OnAccent, 12, silent = true)
            }
            val fast = data.fast
            val now = ticking(1000)
            // The same question as the large button asks, so a stray tap neither starts nor ends a fast.
            Box(
                Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = if (fast == null) "Start a fast" else "Stop or change it") { asking = true }
                    .semantics { contentDescription = if (fast == null) "Fasting" else "Fasting for ${Fasting.describe(fast.length(now))}" }
                    .heightIn(min = 48.dp).padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (fast == null) Face("Fasting", null, Card, Ink, 12, silent = true)
                else Face("Fasting ${Fasting.clock(fast.length(now)).substringBeforeLast(':')}", null, Cool, OnAccent, 12, silent = true)
            }
        }
    }
    if (asking) FastDialog(data.fasts, s.fastGoal, { vm.startFast(it); if (s.fastNotice) onNeedNotifications() }, vm::stopFast, vm::saveFast) { asking = false }
}

/** What is seen of a button. The part around it can be tapped too. [silent] when the button says it better itself. */
@Composable
private fun Face(text: String, icon: ImageVector?, color: Color, ink: Color, size: Int, silent: Boolean = false) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(shape).background(color).border(1.dp, if (color == Card) Edge else color, shape).padding(horizontal = 4.dp)
            .then(if (silent) Modifier.clearAndSetSemantics { } else Modifier),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(15.dp), tint = ink)
        Text(text, fontSize = size.sp, letterSpacing = 0.sp, lineHeight = (size + 2).sp, fontWeight = FontWeight.Medium, color = ink, textAlign = TextAlign.Center, maxLines = 2)
    }
}
