package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.trim

/** Every kind of number has its own colour, the same in the app and on the widgets, so a log can be scanned at a glance. */
enum class Value(val argb: Long) {
    SETS(0xFFFF9EC7), REPS(0xFF66AAFF), WEIGHT(0xFFC8FF3E), TIME(0xFFFFC65C), DISTANCE(0xFFB9A5FF);

    val color get() = Color(argb)
}

/** One number of a set, with its unit. */
data class Amount(val what: Value, val number: String, val unit: String)

/** The numbers that matter for equal sets of an exercise. [all] also gives the ones that are zero, so they can be filled in. */
fun parts(line: List<SetEntry>, kind: Kind, all: Boolean = false): List<Amount> {
    val s = line.last()
    return listOfNotNull(
        Amount(Value.SETS, "${line.size}", if (line.size == 1) "set" else "sets"),
        if (kind == Kind.WEIGHT || kind == Kind.BODYWEIGHT) Amount(Value.REPS, "${s.reps}", if (s.reps == 1) "rep" else "reps") else null,
        if (kind == Kind.TIMED) Amount(Value.TIME, "${s.seconds}", "sec") else null,
        if (kind == Kind.CARDIO && (all || s.seconds > 0)) Amount(Value.TIME, (Math.round(s.seconds / 6.0) / 10.0).trim(), "min") else null,
        if (kind == Kind.CARDIO && (all || s.distanceKm > 0)) Amount(Value.DISTANCE, Units.shownDistance(s.distanceKm).trim(), Units.distance.label) else null,
        if (kind != Kind.CARDIO && (all || s.weightKg > 0 || kind == Kind.WEIGHT)) Amount(Value.WEIGHT, Units.shown(s.weightKg).trim(), Units.weight.label) else null,
    )
}

/** Sets in one line of text, such as "80×8  80×7 failure", with every number in its colour. */
fun colored(sets: List<SetEntry>, kind: Kind): AnnotatedString = buildAnnotatedString {
    fun put(p: Amount) = withStyle(SpanStyle(color = p.what.color, fontWeight = FontWeight.Bold)) { append(p.number) }
    sets.forEachIndexed { i, s ->
        if (i > 0) append("   ")
        if (s.warmup) append("w ")
        val p = parts(listOf(s), kind).filter { it.what != Value.SETS }
        val weight = p.firstOrNull { it.what == Value.WEIGHT }
        val reps = p.firstOrNull { it.what == Value.REPS }
        if (reps != null) {
            if (weight != null) { put(weight); append("×") }
            put(reps)
        } else p.forEachIndexed { n, it -> if (n > 0) append(" "); put(it); append(" ${it.unit}") }
        if (s.marks != 0) append(" " + SetType.describe(s.marks))
    }
}

/** The three ways to do a set, each with its own check mark. None of them is a standard set. */
@Composable
fun SetTypes(marks: Int, modifier: Modifier = Modifier, onChange: (SetType, Boolean) -> Unit) = Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SetType.entries.forEach { t ->
        val on = marks and t.bit != 0
        Row(
            Modifier.weight(if (t == SetType.DROP) 1.25f else 1f).clip(RoundedCornerShape(14.dp)).background(if (on) Accent else CardHigh)
                .toggleable(on, role = Role.Checkbox) { onChange(t, it) }.heightIn(min = 48.dp).padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, null, Modifier.size(18.dp), tint = if (on) OnAccent else Muted)
            Text(t.label, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = if (on) OnAccent else Ink, maxLines = 2)
        }
    }
}
