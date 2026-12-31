package com.nexoworko.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.nexoworko.app.App
import com.nexoworko.app.ui.Accent
import com.nexoworko.app.ui.Background
import com.nexoworko.app.ui.BigButton
import com.nexoworko.app.ui.Confirm
import com.nexoworko.app.ui.Heading
import com.nexoworko.app.ui.Ink
import com.nexoworko.app.ui.Muted
import com.nexoworko.app.ui.NexoTheme
import com.nexoworko.app.ui.Panel
import com.nexoworko.app.ui.Title
import com.nexoworko.app.ui.Warm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opened by the launcher to set up one widget, and from Settings to add widgets and edit saved setups. */
class WidgetActivity : ComponentActivity() {
    private val widgetId by lazy { intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) }
    private val placing get() = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    private val store by lazy { Setups(this) }
    private var setups by mutableStateOf(emptyList<Setup>())
    private var editing by mutableStateOf<Setup?>(null)
    private var choosing by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (placing) {
            // Leaving without choosing means the launcher must not add the widget.
            setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            if (AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.packageName != packageName) return finish()
        }
        setups = store.all()
        if (placing) {
            editing = store.get(Widgets.linked(this, widgetId))
            choosing = editing == null && setups.isEmpty()
        }
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        setContent {
            NexoTheme {
                CompositionLocalProvider(LocalContentColor provides Ink) {
                    var facts by remember { mutableStateOf<Widgets.Facts?>(null) }
                    LaunchedEffect(Unit) { facts = withContext(Dispatchers.IO) { Widgets.facts(this@WidgetActivity) } }
                    Box(Modifier.fillMaxSize().background(Background).safeDrawingPadding()) {
                        val f = facts ?: return@Box
                        val e = editing
                        if (e == null && choosing) Templates(f)
                        else if (e == null) SetupList(f)
                        else androidx.compose.runtime.key(e.id) {
                            WidgetEditor(
                                setup = e, saved = setups.any { it.id == e.id }, facts = f, sharedBy = Widgets.uses(this@WidgetActivity, e.id),
                                onClose = { editing = null }, onSave = ::save,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun fresh(design: Design) = Setup(Setups.newId(), Setups.freeName("My widget", setups.map { it.name }), design)

    private fun save(s: Setup) {
        store.save(s)
        setups = store.all()
        editing = null
        if (placing) use(s) else (application as App).refreshWidgets()
    }

    /** Gives the widget being set up this look and goes back to the launcher. */
    private fun use(s: Setup) {
        Widgets.link(this, widgetId, s.id)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { Widgets.drawAll(this@WidgetActivity) }
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }

    @Composable
    private fun Preview(d: Design, f: Widgets.Facts) = BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp).background(Background, RoundedCornerShape(24.dp)).padding(4.dp)) {
        val unit = maxWidth / Design.COLUMNS
        Box(Modifier.fillMaxWidth().height(unit * 0.8f * d.rows)) { d.tiles.forEach { TilePreview(it, f, unit, unit * 0.8f) } }
    }

    @Composable
    private fun Templates(f: Widgets.Facts) {
        val back = { if (placing && setups.isEmpty()) finish() else choosing = false }
        BackHandler { back() }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Title("Start from", onBack = back)
            Text("Everything can be moved, resized and swapped afterwards.", fontSize = 17.sp, color = Muted)
            Design.TEMPLATES.map { (name, d) -> name to d.handed(Widgets.logLeft(this@WidgetActivity)) }.forEach { (name, design) ->
                Panel {
                    if (design.tiles.isNotEmpty()) Preview(design, f)
                    BigButton(name.uppercase(), { editing = fresh(design); choosing = false }, Modifier.fillMaxWidth(), color = Accent)
                }
            }
            Box(Modifier.height(20.dp))
        }
    }

    @Composable
    private fun SetupList(f: Widgets.Facts) {
        var failed by remember { mutableStateOf(false) }
        var deleting by remember { mutableStateOf<Setup?>(null) }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Title(if (placing) "Choose a setup" else "Widgets", onBack = ::finish)
            if (failed) Text("This launcher cannot do that. Hold an empty spot on the home screen and choose Widgets.", fontSize = 17.sp, color = Warm)
            BigButton("NEW WIDGET", { choosing = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add, color = Accent, height = 88.dp, sub = "build it your way")
            setups.forEach { s ->
                Panel {
                    Text(s.name, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    if (!placing) Widgets.uses(this@WidgetActivity, s.id).let { n -> Text(if (n == 0) "Not on the home screen" else "On the home screen: $n", fontSize = 15.sp, color = Muted) }
                    Preview(s.design, f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigButton(if (placing) "USE" else "ADD", { if (placing) use(s) else failed = !Widgets.pin(this@WidgetActivity, CustomWidget(), s, f) }, Modifier.weight(1f), color = Accent, fontSize = 18.sp)
                        BigButton("EDIT", { editing = s }, Modifier.weight(1f), fontSize = 18.sp)
                    }
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigButton("COPY", { editing = copyOf(s) }, Modifier.weight(1f), fontSize = 18.sp)
                        BigButton("DELETE", { deleting = s }, Modifier.weight(1f), fontSize = 18.sp)
                    }
                }
            }
            if (!placing) {
                Heading("Ready-made")
                Text("Tap one to put it on the home screen. Hold it there to change its size.", fontSize = 17.sp, color = Muted)
                Widgets.ready.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { (name, widget) -> BigButton(name, { failed = !Widgets.pin(this@WidgetActivity, widget) }, Modifier.weight(1f), fontSize = 18.sp) }
                    }
                }
            }
            Box(Modifier.height(20.dp))
        }
        deleting?.let { s ->
            val n = Widgets.uses(this, s.id)
            Confirm("Delete ${s.name}?", if (n == 0) "This cannot be undone." else "It is on the home screen. Widgets using it go back to the starting look.", "DELETE", onNo = { deleting = null }) {
                store.delete(s.id); setups = store.all(); deleting = null
                (application as App).refreshWidgets()
            }
        }
    }

    private fun copyOf(s: Setup) = s.copy(id = Setups.newId(), name = Setups.freeName(s.name, setups.map { it.name }))
}
