package com.nexoworko.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.MonthStats
import com.nexoworko.app.data.Units
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.trim
import java.time.LocalDate
import java.time.YearMonth

/** Totals, averages, and the best and the weakest of the month in the calendar. */
@Composable
internal fun MonthPanel(data: GymData, month: YearMonth, onExercise: (String) -> Unit) {
    val today = LocalDate.now()
    val s = remember(data, month, today) { MonthStats.of(month, data.sets, data.exerciseById, today) } ?: return
    fun name(id: String) = data.exerciseById[id]?.name.orEmpty()
    fun kind(id: String) = data.exerciseById.getValue(id).kind
    fun one(d: Double) = (Math.round(d * 10) / 10.0).trim()
    fun times(n: Int) = if (n == 1) "1 workout" else "$n workouts"
    Panel {
        Text(month.format(monthName), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Muted)
        Row {
            Stat("${s.workouts}", if (s.workouts == 1) "workout" else "workouts", Modifier.weight(1f), Accent)
            Stat("${s.total}", "workouts in all", Modifier.weight(1f))
        }
        if (s.workouts == 0) return@Panel
        Text("Average per week", Modifier.padding(top = 8.dp), fontSize = 16.sp, color = Muted)
        Row {
            Stat(one(s.weekly), "workouts", Modifier.weight(1f))
            Stat(one(s.weeklySets), "sets", Modifier.weight(1f))
            Stat(Units.total(s.weeklyVolume), "lifted", Modifier.weight(1.2f))
        }
        if (s.records.isNotEmpty()) {
            Part("New records: ${s.records.size}", Accent)
            s.records.distinctBy { it.set.exerciseId }.take(3).forEach { r -> r.set.exerciseId.let { Line(name(it), r.set.describe(kind(it))) { onExercise(it) } } }
        }
        Part("Done most", Accent)
        s.often.forEach { (id, n) -> Line(name(id), times(n)) { onExercise(id) } }
        if (s.rare.isEmpty() && s.weaker.isEmpty()) return@Panel
        Part("Needs attention", Warm)
        s.rare.forEach { (id, n, before) -> Line(name(id), (if (n == 0) "not done" else times(n)) + ", $before in the 2 months before") { onExercise(id) } }
        s.weaker.forEach { (id, a, b) -> Line(name(id), "best ${a.describe(kind(id))}, was ${b.describe(kind(id))}") { onExercise(id) } }
    }
}

@Composable
private fun Part(text: String, color: Color) = Text(text, Modifier.padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = color)

@Composable
private fun Line(name: String, value: String, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Show the exercise", onClick = onClick).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(name, Modifier.weight(1f), fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
    Text(value, Modifier.weight(1f).padding(start = 8.dp), fontSize = 16.sp, lineHeight = 19.sp, color = Muted, textAlign = TextAlign.End)
}
