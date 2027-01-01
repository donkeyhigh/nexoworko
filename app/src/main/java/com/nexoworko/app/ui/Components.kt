package com.nexoworko.app.ui

import com.nexoworko.app.data.capital
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Background = Color(0xFF0A0C0E)
val Card = Color(0xFF171B1F)
/** Card that lets a little of the picture behind through. Dialogs use the solid one. */
val Frost = Card.copy(alpha = 0.62f)
val CardHigh = Color(0xFF242A30)
val Accent = Color(0xFFC8FF3E)
val OnAccent = Color(0xFF10150A)
val Ink = Color(0xFFF5F7F8)
val Muted = Color(0xFFA6B0B8)
val Warm = Color(0xFFFFB347)
val Danger = Color(0xFFFF6B6B)
val Cool = Color(0xFF6FD3FF)

@Composable
fun NexoTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Accent, onPrimary = OnAccent, background = Background, onBackground = Ink, surface = Card, onSurface = Ink,
        surfaceVariant = CardHigh, onSurfaceVariant = Muted, surfaceContainerHigh = Card, error = Danger,
    ),
    content = content,
)

/** The one button used everywhere. Never smaller than 64 dp so it can be hit with sweaty hands. */
@Composable
fun BigButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = CardHigh,
    contentColor: Color = if (color == Accent || color == Warm || color == Danger) OnAccent else Ink,
    height: Dp = 72.dp,
    fontSize: TextUnit = 20.sp,
    sub: String? = null,
    enabled: Boolean = true,
    stacked: Boolean = false,
) {
    Surface(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = height), shape = RoundedCornerShape(22.dp),
        color = if (enabled) color else Card, contentColor = if (enabled) contentColor else Muted,
    ) {
        if (stacked && icon != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(icon, null, Modifier.size(30.dp))
                Text(label, fontSize = fontSize, fontWeight = FontWeight.Black, maxLines = 1)
            }
        } else Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(30.dp))
                if (label.isNotEmpty()) Spacer(Modifier.width(10.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (label.isNotEmpty()) {
                    Text(label, fontSize = fontSize, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (sub != null) Text(sub.capital(), fontSize = 15.sp, textAlign = TextAlign.Center, maxLines = if (LocalDensity.current.fontScale > 1f) 2 else 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** On/off tile. State shows as text and colour, not colour alone. */
@Composable
fun ToggleTile(label: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, sub: String? = null, height: Dp = 72.dp) {
    Surface(
        onClick = { onChange(!on) }, modifier = modifier.heightIn(min = height), shape = RoundedCornerShape(22.dp),
        color = if (on) Accent.copy(alpha = 0.16f).compositeOver(Card) else Frost, border = BorderStroke(2.dp, if (on) Accent else CardHigh),
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
                if (sub != null) Text(sub.capital(), fontSize = 15.sp, color = Muted)
            }
            Spacer(Modifier.width(8.dp))
            Text(if (on) "✓ YES" else "NO", fontSize = 18.sp, fontWeight = FontWeight.Black, color = if (on) Accent else Muted)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RowCard(onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(20.dp)).background(Frost)
            .combinedClickable(role = Role.Button, onLongClick = onLongClick, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

@Composable
fun Panel(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(18.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Frost).padding(padding),
        verticalArrangement = Arrangement.spacedBy(6.dp), content = content,
    )
}

@Composable
fun Title(text: String, onBack: (() -> Unit)? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconTile(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
            Spacer(Modifier.width(14.dp))
        }
        Text(text, Modifier.weight(1f), fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.Black, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        action?.invoke()
    }
}

@Composable
fun IconTile(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = CardHigh, tint: Color = Ink) {
    Surface(onClick = onClick, modifier = modifier.size(64.dp), shape = RoundedCornerShape(20.dp), color = color) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, Modifier.size(32.dp), tint = tint) }
    }
}

/** Turns a favourite on and off. */
@Composable
fun StarTile(name: String, on: Boolean, modifier: Modifier = Modifier, color: Color = CardHigh, onChange: (Boolean) -> Unit) =
    IconTile(if (on) Icons.Filled.Star else Icons.Outlined.StarBorder, if (on) "Remove $name from favorites" else "Add $name to favorites", { onChange(!on) }, modifier, color, tint = if (on) Accent else Muted)

@Composable
fun Heading(text: String) = Text(text, Modifier.padding(top = 14.dp, bottom = 2.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Muted)

@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier, color: Color = Ink) {
    Column(modifier) {
        Text(value, fontSize = 26.sp, lineHeight = 29.sp, fontWeight = FontWeight.Black, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label.capital(), fontSize = 14.sp, lineHeight = 17.sp, color = Muted)
    }
}

@Composable
fun Confirm(title: String, text: String, yes: String, danger: Boolean = true, onNo: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onNo,
    title = { Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black) },
    text = { Text(text, fontSize = 18.sp) },
    confirmButton = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(yes, onYes, Modifier.fillMaxWidth(), color = if (danger) Danger else Accent)
            BigButton("CANCEL", onNo, Modifier.fillMaxWidth())
        }
    },
)

fun deltaColor(v: Double) = when { v > 0.004 -> Accent; v < -0.004 -> Warm; else -> Muted }

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))
