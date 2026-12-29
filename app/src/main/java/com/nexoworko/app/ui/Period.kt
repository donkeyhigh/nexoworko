package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoworko.app.data.weekStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val dayName: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
internal val monthName: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

internal enum class Span(val label: String) { DAY("Day"), WEEK("Week"), MONTH("Month") }

/** The day, week or month around [day]. [until] is the first day after it. */
internal data class Period(val span: Span, val day: LocalDate) {
    val from: LocalDate = when (span) { Span.DAY -> day; Span.WEEK -> day.weekStart(); Span.MONTH -> day.withDayOfMonth(1) }
    val until: LocalDate = when (span) { Span.DAY -> from.plusDays(1); Span.WEEK -> from.plusWeeks(1); Span.MONTH -> from.plusMonths(1) }
    val before: Period get() = Period(span, from.minusDays(1))
    val title: String get() = when (span) { Span.DAY -> day.pretty(); Span.WEEK -> "${from.format(dayName)} – ${until.minusDays(1).format(dayName)}"; Span.MONTH -> from.format(monthName) }
    val totals: String get() = when (span) { Span.DAY -> "This day"; Span.WEEK -> "Weekly totals"; Span.MONTH -> "Monthly totals" }
}

/** Chooses between day, week and month, and goes back and forth in time. */
@Composable
internal fun PeriodBar(p: Period, onChange: (Period) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val later = !p.until.isAfter(LocalDate.now())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Span.entries.forEach { s -> Choice(s.label, p.span == s, Modifier.weight(1f)) { onChange(p.copy(span = s)) } } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconTile(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Earlier", { onChange(p.before) })
        Text(p.title, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        IconTile(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Later", { if (later) onChange(p.copy(day = p.until)) }, tint = if (later) Ink else Muted)
    }
}

/** What a day in the month shows: a number in [color], and how many times when it was more than once. */
internal class DayMark(val number: Int, val times: Int, val color: Color, val dark: Boolean, val told: String)

@Composable
internal fun MonthGrid(first: LocalDate, mark: (LocalDate) -> DayMark?, onDay: (LocalDate) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    val today = LocalDate.now()
    Row { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), fontSize = 16.sp, color = Muted, textAlign = TextAlign.Center) } }
    val offset = first.dayOfWeek.value - 1
    repeat((offset + first.lengthOfMonth() + 6) / 7) { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(7) { c ->
                val n = r * 7 + c - offset + 1
                if (n !in 1..first.lengthOfMonth()) Box(Modifier.weight(1f).height(58.dp))
                else {
                    val d = first.withDayOfMonth(n)
                    val later = d.isAfter(today)
                    val m = if (later) null else mark(d)
                    Column(
                        Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(12.dp)).background(CardHigh.copy(alpha = 0.45f))
                            .then(if (d == today) Modifier.border(2.dp, Ink, RoundedCornerShape(12.dp)) else Modifier)
                            .clickable(enabled = !later) { onDay(d) }
                            .semantics { contentDescription = "${d.format(dayName)}, ${m?.told ?: "nothing"}" },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("$n", fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = if (later) Muted else Ink)
                            if (m != null && m.times in 2..9) Text("×${m.times}", Modifier.padding(start = 3.dp), fontSize = 12.sp, lineHeight = 14.sp, color = Accent, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            m?.number?.toString().orEmpty(), Modifier.fillMaxWidth().padding(horizontal = 3.dp).clip(RoundedCornerShape(50)).background(m?.color ?: Color.Transparent).padding(vertical = 3.dp),
                            fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Black, color = if (m?.dark == true) OnAccent else Ink, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
