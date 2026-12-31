package com.nexoworko.app.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.nexoworko.app.App
import com.nexoworko.app.data.Fast
import com.nexoworko.app.ui.FastDialog
import com.nexoworko.app.ui.Ink
import com.nexoworko.app.ui.NexoTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The question a fasting widget asks, on top of the home screen. */
class FastActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        val goal = app.prefs.settings.value.fastGoal
        setContent {
            val fasts by remember { app.dao.fasts() }.collectAsState(null)
            NexoTheme {
                CompositionLocalProvider(LocalContentColor provides Ink) {
                    fasts?.let { FastDialog(it, goal, { at -> change { start(at) } }, { at -> change { stop(at) } }, { f: Fast -> change { save(f) } }, ::finish) }
                }
            }
        }
    }

    /** Goes on after the window has closed. The widgets are redrawn with every change. */
    private fun change(what: suspend com.nexoworko.app.data.FastLog.() -> Unit) {
        val app = application as App
        CoroutineScope(Dispatchers.IO).launch { app.fasts.what() }
    }
}
