package com.nexoworko.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Confetti(random: Random) {
    val angle = -PI / 2 + (random.nextDouble() - 0.5) * 2.4
    val speed = 0.9 + random.nextDouble() * 1.5
    val burst = random.nextInt(3)
    val spin = (random.nextFloat() - 0.5f) * 900
    val width = 14f + random.nextFloat() * 20
    val sway = random.nextDouble() * 6
    val color = listOf(Accent, Cool, Warm, Danger, Color(0xFFE58CFF), Ink).random(random)
}

/** Covers the whole screen, so any touch at all dismisses it. */
@Composable
fun CelebrationOverlay(c: Celebration, onDone: () -> Unit) {
    var time by remember(c) { mutableFloatStateOf(0f) }
    val pop = remember(c) { Animatable(0.2f) }
    val pieces = remember(c) { val r = Random(System.nanoTime()); List(180) { Confetti(r) } }
    LaunchedEffect(c) { pop.animateTo(1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessLow)) }
    LaunchedEffect(c) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - start) / 1e9f }
    }
    LaunchedEffect(c) { delay(6500); onDone() }

    Box(Modifier.fillMaxSize().background(Color(0xF20A0C0E)).clickable(onClickLabel = "Continue", onClick = onDone), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // Slow light rays behind the trophy.
            val center = Offset(size.width / 2, size.height * 0.36f)
            repeat(12) { i ->
                rotate(i * 30f + time * 14, center) {
                    drawRect(Accent.copy(alpha = 0.07f), Offset(center.x - 34f, center.y - size.height), Size(68f, size.height))
                }
            }
            for (p in pieces) {
                val t = time - 0.45f - p.burst * 0.7f
                if (t < 0) continue
                val x = size.width * (0.2f + p.burst * 0.3f) + (cos(p.angle) * p.speed * t * size.width * 0.55 + sin(t * 4 + p.sway) * 18).toFloat()
                val y = size.height * 0.62f + ((sin(p.angle) * p.speed * t * 0.62 + 0.42 * t * t) * size.height).toFloat()
                if (y > size.height + 40) continue
                rotate(p.spin * t, Offset(x, y)) { drawRect(p.color, Offset(x - p.width / 2, y - p.width / 4), Size(p.width, p.width / 2)) }
            }
        }
        Column(Modifier.padding(20.dp).scale(pop.value), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.EmojiEvents, null, Modifier.size(150.dp).rotate(sin(time * 5) * 7), tint = Accent)
            Text(c.headline, fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.Black, color = Accent, textAlign = TextAlign.Center)
            Text(c.exercise, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(c.value, fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            if (c.types.isNotEmpty()) Text(c.types.joinToString(" · ") { it.headline }, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Cool, textAlign = TextAlign.Center)
            Text(c.line, Modifier.padding(top = 14.dp), fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black, color = Warm, textAlign = TextAlign.Center)
            Text("“${c.quote.text}”", fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(c.quote.credit, fontSize = 16.sp, color = Accent, textAlign = TextAlign.Center)
            Text("Tap anywhere", Modifier.padding(top = 18.dp), fontSize = 17.sp, color = Muted)
        }
    }
}
