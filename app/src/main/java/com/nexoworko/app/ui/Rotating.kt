package com.nexoworko.app.ui

import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nexoworko.app.App
import com.nexoworko.app.data.VoiceLanguage
import com.nexoworko.app.voice.Examples
import kotlinx.coroutines.delay

/** Whether the user talks Norwegian to the app, for examples of what to say. */
@Composable
internal fun saysNorwegian(): Boolean {
    val settings by (LocalContext.current.applicationContext as App).prefs.settings.collectAsStateWithLifecycle()
    return settings.language == VoiceLanguage.NORWEGIAN
}

/** One of [all] at a time, for [every] ms or longer when there is more to read. It stands still where animations are off, and stops when it is not on screen. */
@Composable
internal fun rotating(all: List<String>, every: Long): String {
    val context = LocalContext.current
    val order = remember(all) { Examples.shuffled(all).iterator() }
    var shown by remember(all) { mutableStateOf(order.next()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(all, owner) {
        if (Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { delay(maxOf(every, 2_000 + 60L * shown.length)); shown = order.next() } }
    }
    return shown
}

/** [rotating] with a soft change between them, as high as [lines] lines whatever it shows. Screen readers are not told about each one. */
@Composable
internal fun Rotating(all: List<String>, every: Long, modifier: Modifier = Modifier, fontSize: TextUnit, lines: Int, before: String = "", color: Color = Ink, align: TextAlign = TextAlign.Start) =
    Crossfade(rotating(all, every), modifier.clearAndSetSemantics { }, tween(700), label = "example") {
        Text("$before\"$it\"", modifier, fontSize = fontSize, lineHeight = fontSize * 1.25f, fontWeight = FontWeight.SemiBold, color = color, textAlign = align, minLines = lines, maxLines = lines, overflow = TextOverflow.Ellipsis)
    }
