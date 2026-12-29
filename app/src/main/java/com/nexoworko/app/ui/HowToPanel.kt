package com.nexoworko.app.ui

import android.provider.Settings.Global
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Exercise
import com.nexoworko.app.data.HowTos
import com.nexoworko.app.data.Move
import com.nexoworko.app.data.Moves
import com.nexoworko.app.data.Muscle
import com.nexoworko.app.data.Part
import com.nexoworko.app.data.Point
import com.nexoworko.app.data.Prop

/** How to do an exercise: a moving figure when there is one, then the steps. Shows nothing for the user's own exercises. */
@Composable
fun HowToPanel(e: Exercise) {
    val how = HowTos.all[e.id] ?: return
    Panel {
        Text("How to do it", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
        Moves.all[e.id]?.let { MoveFigure(e, it) }
        how.steps.forEachIndexed { i, s ->
            Row(Modifier.padding(top = 4.dp)) {
                Text("${i + 1}", Modifier.width(26.dp), fontSize = 19.sp, fontWeight = FontWeight.Black, color = Accent)
                Text(s, fontSize = 18.sp, lineHeight = 23.sp)
            }
        }
        Tip("Avoid", how.avoid, Warm)
        if (how.easier.isNotEmpty()) Tip("Easier", how.easier, Cool)
        if (how.harder.isNotEmpty()) Tip("Harder", how.harder, Cool)
    }
}

@Composable
private fun Tip(label: String, text: String, color: Color) = Column(Modifier.padding(top = 6.dp)) {
    Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color)
    Text(text, fontSize = 17.sp, lineHeight = 22.sp)
}

private fun worked(m: Muscle): Part? = when (m) {
    Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.BICEPS, Muscle.FOREARMS -> Part.ARM
    Muscle.BACK, Muscle.CORE -> Part.TORSO
    Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES -> Part.LEG
    Muscle.FULL_BODY, Muscle.CARDIO -> null
}

/** Width of the picture at the closest, measured like the figures. */
private const val SPAN = 125f

/** The figure goes through the movement over and over. A tap stops it, and starts it again. */
@Composable
private fun MoveFigure(e: Exercise, move: Move) {
    val context = LocalContext.current
    // Someone who turned animations off on the phone starts it with a tap.
    var playing by rememberSaveable(e.id) { mutableStateOf(Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) > 0f) }
    var time by remember(e.id) { mutableLongStateOf(move.frames.first().move.toLong()) }
    LaunchedEffect(e.id, playing) {
        var last = -1L
        while (playing) withFrameMillis { now -> if (last >= 0) time += (now - last).coerceAtMost(100); last = now }
    }
    // Each stop begins with the way to it.
    var left = (time % move.frames.sumOf { it.move + it.hold }).toInt()
    var i = 0
    while (left >= move.frames[i].let { it.move + it.hold }) { left -= move.frames[i].let { it.move + it.hold }; i++ }
    val frame = move.frames[i]
    val before = move.frames[(i + move.frames.size - 1) % move.frames.size]
    val t = FastOutSlowInEasing.transform((left / frame.move.toFloat()).coerceAtMost(1f))
    val bounds = remember(e.id) { bounds(move) }
    val part = worked(e.muscle)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = if (playing) "Stop the animation" else "Play the animation") { playing = !playing }
            .semantics { contentDescription = "Animation of ${e.name}" },
        verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Low movements get a low picture.
            val tall = maxWidth / maxOf(bounds.width, SPAN) * bounds.height + 6.dp
            Canvas(Modifier.fillMaxWidth().height(tall.coerceAtMost(230.dp))) { figure(move, Moves.between(before.pose, frame.pose, t, move.front), bounds, part) }
            if (!playing) Icon(Icons.Filled.PlayArrow, null, Modifier.align(Alignment.TopEnd).padding(4.dp), tint = Muted)
        }
        Text(frame.say, Modifier.fillMaxWidth(), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Accent, textAlign = TextAlign.Center, minLines = 1, maxLines = 1)
    }
}

/** Everything the figure and what it leans on will need, with the floor at the bottom. */
private fun bounds(m: Move): Rect {
    val all = m.frames.flatMapIndexed { i, f ->
        val next = m.frames[(i + 1) % m.frames.size].pose
        listOf(0f, 0.25f, 0.5f, 0.75f).flatMap { t ->
            val s = Moves.solve(Moves.between(f.pose, next, t, m.front), m.front)
            s.bones.flatMap { it.joints } + Point(s.head.x - 4, s.head.y + 4) + Point(s.head.x + 4, s.head.y + 4)
        }
    } + m.props.flatMap { p -> when (p) { is Prop.Wall -> listOf(Point(p.x, 0f)); is Prop.Box -> listOf(Point(p.left, 0f), Point(p.right, p.height)) } }
    return Rect(all.minOf { it.x } - 5, 0f, all.maxOf { it.x } + 5, all.maxOf { it.y } + 5)
}

private fun DrawScope.figure(m: Move, pose: com.nexoworko.app.data.Pose, b: Rect, worked: Part?) {
    val floor = size.height - 3.dp.toPx()
    // Movements on the floor would look huge if they always filled the picture.
    val scale = minOf(size.width / b.width, floor / b.height, size.width / SPAN)
    val x0 = size.width / 2 - (b.left + b.width / 2) * scale
    fun at(p: Point) = Offset(x0 + p.x * scale, floor - p.y * scale)
    val grey = Muted.copy(alpha = 0.55f)
    m.props.forEach { p ->
        when (p) {
            is Prop.Wall -> drawLine(grey, at(Point(p.x, 0f)), Offset(at(Point(p.x, 0f)).x, 0f), 2.5f * scale)
            is Prop.Box -> drawRoundRect(grey, at(Point(p.left, p.height)), Size((p.right - p.left) * scale, p.height * scale), androidx.compose.ui.geometry.CornerRadius(2 * scale))
        }
    }
    drawLine(grey, Offset(0f, floor), Offset(size.width, floor), 2.dp.toPx())
    val width = 5.4f * scale
    val figure = Moves.solve(pose, m.front)
    fun head() = drawCircle(Ink, Moves.HEAD * scale, at(figure.head))
    figure.bones.forEach { bone ->
        val color = if (bone.part == worked) Accent else Ink
        val path = Path().apply {
            val j = bone.joints.map(::at)
            moveTo(j[0].x, j[0].y)
            // The back bends softly, joints do not.
            if (bone.part == Part.TORSO) { val c = j[1] * 2f - (j[0] + j[2]) / 2f; quadraticTo(c.x, c.y, j[2].x, j[2].y) } else j.drop(1).forEach { lineTo(it.x, it.y) }
        }
        if (bone.part == Part.TORSO) head()
        drawPath(path, if (bone.near || m.front) color else lerp(color, Card, 0.55f), style = Stroke(if (bone.part == Part.TORSO) width * 1.35f else width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
