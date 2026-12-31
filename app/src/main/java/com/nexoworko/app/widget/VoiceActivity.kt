package com.nexoworko.app.widget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.nexoworko.app.App
import com.nexoworko.app.BuildConfig
import com.nexoworko.app.MainActivity
import com.nexoworko.app.ui.GymViewModel
import com.nexoworko.app.ui.Ink
import com.nexoworko.app.ui.NexoTheme
import com.nexoworko.app.ui.VoicePanel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The voice button of a widget. It listens at once, logs what is said and shows the result, all on top of the home screen. */
class VoiceActivity : ComponentActivity() {
    private val vm: GymViewModel get() = (application as App).gym
    /** False until a workout that was running has been picked up again. */
    private var ready by mutableStateOf(false)
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.micPressed() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val undoing = intent.action == Widgets.UNDO
        lifecycleScope.launch {
            vm.data.first { it.loaded }
            if (savedInstanceState == null) {
                vm.returned().join()
                // A question from last time has nothing to do with what is said now.
                vm.stopListening()
                vm.dropDraft()
                vm.dropPages()
            }
            vm.setAtLog(true)
            ready = true
            if (savedInstanceState != null || undoing) return@launch
            val said = if (BuildConfig.DEBUG) intent.getStringExtra("say") else null
            if (said != null) vm.handle(listOf(said)) else mic()
        }
        setContent {
            NexoTheme {
                CompositionLocalProvider(LocalContentColor provides Ink) {
                    if (ready) VoicePanel(vm, undoing, ::mic, ::openApp, ::finish)
                }
            }
        }
    }

    private fun mic() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.micPressed()
        else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    /** What was only offered here must not open pages the next time the app is used. */
    override fun finish() {
        if (!toApp) vm.dropPages()
        super.finish()
    }

    private var toApp = false
    private fun openApp() {
        toApp = true
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    override fun onStart() {
        super.onStart()
        (application as App).shows(this, true)
    }

    override fun onStop() {
        super.onStop()
        (application as App).shows(this, false)
        // The app may have come up instead, and is listening by now.
        if (!(application as App).visible) vm.stopListening()
        (application as App).refreshWidgets()
    }
}
