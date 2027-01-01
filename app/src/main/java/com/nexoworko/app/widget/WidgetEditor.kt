package com.nexoworko.app.widget

import com.nexoworko.app.data.capital
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexoworko.app.ui.Accent
import com.nexoworko.app.ui.Background
import com.nexoworko.app.ui.BigButton
import com.nexoworko.app.ui.Card
import com.nexoworko.app.ui.CardHigh
import com.nexoworko.app.ui.Confirm
import com.nexoworko.app.ui.IconTile
import com.nexoworko.app.ui.Ink
import com.nexoworko.app.ui.Muted
import com.nexoworko.app.ui.OnAccent
import com.nexoworko.app.ui.Warm
import kotlin.math.roundToInt

/** The real widget tile, placed on a grid with cells of [unitW] x [unitH]. */
@Composable
fun TilePreview(tile: Tile, facts: Widgets.Facts, unitW: Dp, unitH: Dp, modifier: Modifier = Modifier) {
    Box(modifier.offset(unitW * tile.x, unitH * tile.y).size(unitW * tile.w, unitH * tile.h)) { TileView(tile, facts, unitW * tile.w, unitH * tile.h) }
}

@Composable
private fun TileView(tile: Tile, facts: Widgets.Facts, w: Dp, h: Dp) {
    val dpW = w.value.roundToInt()
    val dpH = h.value.roundToInt()
    key(tile.block, tile.arg, dpW, dpH) {
        AndroidView(
            factory = { c -> FrameLayout(c).also { it.addView(Widgets.tile(c, 0, tile, facts, dpW - 6, dpH - 6).apply(c, it)) } },
            modifier = Modifier.fillMaxSize(),
        )
    }
    // Lies on top, so a touch moves or scrolls instead of pressing the widget button.
    Box(Modifier.fillMaxSize().pointerInput(Unit) { })
}

private class Dragged(val tile: Tile, val index: Int?, val center: Offset)

@Composable
fun WidgetEditor(setup: Setup, saved: Boolean, facts: Widgets.Facts, sharedBy: Int, onClose: () -> Unit, onSave: (Setup) -> Unit) {
    var name by remember { mutableStateOf(setup.name) }
    var design by remember { mutableStateOf(setup.design) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var page by remember { mutableStateOf(WidgetPage.TRAIN) }
    var leaving by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf<Dragged?>(null) }
    var canvas by remember { mutableStateOf(Rect.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val rows = (design.rows + 1).coerceIn(Design.VISIBLE_ROWS, Design.MAX_ROWS)
    val close = { if (design != setup.design || name != setup.name) leaving = true else onClose() }
    BackHandler { if (picking) picking = false else close() }

    fun change(d: Design?) { full = d == null; if (d != null) design = d }
    fun add(t: Tile) { val d = design.add(t); change(d); if (d != null) selected = d.tiles.lastIndex }

    /** The cell a dragged tile would land in, or null outside the widget. */
    fun target(d: Dragged): Tile? {
        if (canvas.width <= 0 || !canvas.contains(d.center)) return null
        val uw = canvas.width / Design.COLUMNS
        val uh = canvas.height / rows
        val x = ((d.center.x - canvas.left) / uw - d.tile.w / 2f).roundToInt().coerceIn(0, Design.COLUMNS - d.tile.w)
        val y = ((d.center.y - canvas.top) / uh - d.tile.h / 2f).roundToInt().coerceIn(0, (rows - d.tile.h).coerceAtLeast(0))
        return d.tile.copy(x = x, y = y)
    }
    fun drop() {
        val d = drag ?: return
        drag = null
        val next = target(d)?.let { design.put(it, d.index) ?: return change(null) } ?: return
        change(next)
        selected = d.index ?: next.tiles.lastIndex
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconTile(Icons.AutoMirrored.Filled.ArrowBack, "Back", close)
                OutlinedTextField(
                    name, { name = it.take(30) }, Modifier.weight(1f).semantics { contentDescription = "Widget name" },
                    textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Black), singleLine = true, shape = RoundedCornerShape(20.dp),
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Card.copy(alpha = 0.5f))) {
                val uw = maxWidth / Design.COLUMNS
                val uh = minOf(maxHeight / rows, 92.dp)
                Box(Modifier.size(maxWidth, uh * rows).onGloballyPositioned { canvas = it.boundsInRoot() }) {
                    for (y in 0 until rows) for (x in 0 until Design.COLUMNS) {
                        Box(Modifier.offset(uw * x, uh * y).size(uw, uh).padding(3.dp).border(1.dp, CardHigh, RoundedCornerShape(16.dp)).clickable(onClickLabel = "Unselect") { selected = null })
                    }
                    drag?.let(::target)?.let { t ->
                        Box(Modifier.offset(uw * t.x, uh * t.y).size(uw * t.w, uh * t.h).padding(3.dp).background(Accent.copy(alpha = 0.3f), RoundedCornerShape(20.dp)))
                    }
                    design.tiles.forEachIndexed { i, tile ->
                        key(i, design.tiles.size) {
                            CanvasTile(
                                tile, facts, uw, uh, i == selected, hidden = drag?.index == i,
                                onSelect = { selected = i; full = false },
                                onDrag = { center -> drag = Dragged(design.tiles[i], i, center) },
                                onDrop = ::drop, onCancel = { drag = null },
                                onResize = { w, h -> design.tiles[i].let { t -> if (w != t.w || h != t.h) change(design.put(t.copy(w = w, h = h), i)) } },
                                rows = rows,
                            )
                        }
                    }
                }
            }
            val tile = selected?.let { design.tiles.getOrNull(it) }
            if (tile == null) Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (full) "No room for that. Make something smaller first" else if (sharedBy > 1) "Changes all $sharedBy widgets that use this" else "Drag things up here, or tap one to change its size",
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (full) Warm else Muted,
                )
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val index = selected!!
                fun step(bigger: Boolean) = Design.nextSize(tile, bigger)?.let { (w, h) -> design.put(tile.copy(w = w, h = h), index) }
                BigButton("SMALLER", { change(step(false)) }, Modifier.weight(1f), fontSize = 15.sp, height = 60.dp, enabled = Design.nextSize(tile, false) != null)
                BigButton("BIGGER", { change(step(true)) }, Modifier.weight(1f), fontSize = 15.sp, height = 60.dp, enabled = Design.nextSize(tile, true) != null)
                BigButton("REMOVE", { design = design.remove(index); selected = null; full = false }, Modifier.weight(1f), fontSize = 15.sp, height = 60.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WidgetPage.entries.forEach { p ->
                    Box(
                        Modifier.weight(if (p == WidgetPage.TRAIN) 0.8f else 1f).height(52.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (p == page) Accent else CardHigh).selectable(p == page, role = Role.Tab) { page = p },
                        contentAlignment = Alignment.Center,
                    ) { Text(p.label, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, color = if (p == page) OnAccent else Ink) }
                }
            }
            LazyRow(Modifier.height(84.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (page == WidgetPage.EXERCISES) item { BigButton("PICK ANY", { picking = true }, Modifier.height(84.dp), icon = Icons.Filled.Search, fontSize = 17.sp, sub = "all exercises") }
                items(palette(page, facts).filterNot { design.has(it.first) }, key = { "${it.first.block}${it.first.arg}" }) { (t, label, about) ->
                    PaletteItem(label, about, onAdd = { add(t) }, onDrag = { drag = Dragged(t, null, it) }, onDrop = ::drop, onCancel = { drag = null })
                }
            }
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ok = design.tiles.isNotEmpty()
                val title = name.trim().ifEmpty { setup.name }
                BigButton("SAVE", { onSave(setup.copy(name = title, design = design)) }, Modifier.weight(1f), icon = Icons.Filled.Check, color = Accent, enabled = ok)
                if (saved) BigButton("SAVE AS NEW", { onSave(Setup(Setups.newId(), if (title == setup.name) Setups.freeName("$title 2", listOf(setup.name)) else title, design)) }, Modifier.weight(1f), fontSize = 17.sp, enabled = ok)
            }
        }
        // The tile under the finger, above everything else.
        drag?.let { d ->
            val density = LocalDensity.current
            val w = with(density) { (canvas.width / Design.COLUMNS).toDp() } * d.tile.w
            val h = with(density) { (canvas.height / rows).toDp() } * d.tile.h
            Box(
                Modifier.offset {
                    IntOffset((d.center.x - origin.x - w.toPx() / 2).roundToInt(), (d.center.y - origin.y - h.toPx() / 2).roundToInt())
                }.size(w, h).alpha(0.85f),
            ) { TileView(d.tile, facts, w, h) }
        }
        if (picking) ExercisePicker(facts, { picking = false }) { picking = false; add(Tile(WidgetBlock.EXERCISE, 0, 0, 2, 1, it)) }
    }
    if (leaving) Confirm("Leave without saving?", "Your changes to this widget are lost.", "LEAVE", onNo = { leaving = false }, onYes = onClose)
}

@Composable
private fun CanvasTile(
    tile: Tile, facts: Widgets.Facts, uw: Dp, uh: Dp, selected: Boolean, hidden: Boolean, rows: Int,
    onSelect: () -> Unit, onDrag: (Offset) -> Unit, onDrop: () -> Unit, onCancel: () -> Unit, onResize: (Int, Int) -> Unit,
) {
    // Gestures outlive recompositions, so they must read the latest values.
    val select by rememberUpdatedState(onSelect)
    val dragTo by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    val cancel by rememberUpdatedState(onCancel)
    val resize by rememberUpdatedState(onResize)
    val now by rememberUpdatedState(tile)
    val unit by rememberUpdatedState(with(LocalDensity.current) { Offset(uw.toPx(), uh.toPx()) })
    val rowCount by rememberUpdatedState(rows)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var stretch by remember { mutableStateOf<Offset?>(null) }

    fun size(by: Offset) = (now.w + by.x / unit.x).roundToInt().coerceIn(1, Design.COLUMNS - now.x) to (now.h + by.y / unit.y).roundToInt().coerceIn(1, rowCount - now.y)

    Box(Modifier.offset(uw * tile.x, uh * tile.y).size(uw * tile.w, uh * tile.h).alpha(if (hidden) 0.15f else 1f)) {
        TileView(tile, facts, uw * tile.w, uh * tile.h)
        Box(
            Modifier.fillMaxSize().padding(3.dp)
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .border(if (selected) 3.dp else 0.dp, if (selected) Color.White else Color.Transparent, RoundedCornerShape(20.dp))
                .semantics { contentDescription = "Tile ${tile.block.label}" }
                .pointerInput(Unit) {
                    var center = Offset.Zero
                    detectDragGestures(
                        onDragStart = { center = bounds.center; select(); dragTo(center) },
                        onDragEnd = { drop() }, onDragCancel = { cancel() },
                    ) { change, by -> change.consume(); center += by; dragTo(center) }
                }
                .clickable(onClickLabel = "Select") { select() },
        )
        if (selected && !hidden) {
            stretch?.let { by ->
                val (w, h) = size(by)
                Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(uw * w, uh * h).padding(3.dp).border(3.dp, Accent, RoundedCornerShape(20.dp)))
            }
            Box(
                Modifier.align(Alignment.BottomEnd).size(44.dp).semantics { contentDescription = "Drag to resize" }.pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { stretch = Offset.Zero },
                        onDragEnd = { stretch?.let { size(it).let { (w, h) -> resize(w, h) } }; stretch = null },
                        onDragCancel = { stretch = null },
                    ) { change, by -> change.consume(); stretch = (stretch ?: Offset.Zero) + by }
                },
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(Modifier.size(32.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.OpenInFull, null, Modifier.size(18.dp), tint = OnAccent)
                }
            }
        }
    }
}

@Composable
private fun PaletteItem(label: String, about: String, onAdd: () -> Unit, onDrag: (Offset) -> Unit, onDrop: () -> Unit, onCancel: () -> Unit) {
    val dragTo by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    val cancel by rememberUpdatedState(onCancel)
    var at by remember { mutableStateOf(Offset.Zero) }
    Column(
        Modifier.width(140.dp).height(84.dp).onGloballyPositioned { at = it.positionInRoot() }
            .clip(RoundedCornerShape(20.dp)).background(CardHigh)
            // Up picks the thing up, sideways scrolls the row.
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragTo(at + it) }, onDragEnd = { drop() }, onDragCancel = { cancel() },
                ) { change, _ -> change.consume(); dragTo(at + change.position) }
            }
            .clickable(onClickLabel = "Add") { onAdd() }.padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
        Text(about.capital(), fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What can be added from a page. Plans and exercises are listed one by one, with the favourites and the most used exercises first. */
private fun palette(page: WidgetPage, f: Widgets.Facts): List<Triple<Tile, String, String>> =
    (WidgetLayout.LOGGING + WidgetBlock.entries).map { it.merged }.distinct().filter { it.page == page }.flatMap { b ->
        when (b) {
            WidgetBlock.PLAN -> f.data.plans.map { Triple(Tile(b, 0, 0, b.w, b.h, it.id), it.name, "starts this plan") }
            WidgetBlock.EXERCISE -> f.likely.map { Triple(Tile(b, 0, 0, b.w, b.h, it.id), it.name, b.about) }
            else -> listOf(Triple(Tile(b, 0, 0, b.w, b.h), b.label, b.about))
        }
    }

@Composable
private fun ExercisePicker(f: Widgets.Facts, onClose: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val words = query.lowercase().split(" ").filter { it.isNotBlank() }
    val found = remember(query) { f.data.exercises.sortedWith(compareBy({ it.id !in f.data.favourites }, { it.name })).filter { e -> words.all { it in "${e.name} ${e.muscle.group}".lowercase() } } }
    Column(Modifier.fillMaxSize().background(Background).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.weight(1f), placeholder = { Text("Name or muscle", fontSize = 20.sp) }, textStyle = TextStyle(fontSize = 20.sp), singleLine = true, shape = RoundedCornerShape(20.dp))
            IconTile(Icons.Filled.Close, "Close", onClose)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(found, key = { it.id }) { e -> BigButton(f.data.starred(e), { onPick(e.id) }, Modifier.fillMaxWidth(), sub = e.muscle.group, height = 68.dp) }
        }
    }
}
