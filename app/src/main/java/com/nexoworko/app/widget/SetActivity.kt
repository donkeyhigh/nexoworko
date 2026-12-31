package com.nexoworko.app.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.App
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.ui.EditSetDialog
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.ui.GymViewModel
import com.nexoworko.app.ui.Ink
import com.nexoworko.app.ui.NexoTheme
import com.nexoworko.app.ui.SessionExerciseDialog
import com.nexoworko.app.ui.next

/** The dialogs of the session list on top of the home screen: change a set, change one before adding it, or see all of one exercise. */
class SetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vm = (application as App).gym
        setContent {
            val data by vm.data.collectAsStateWithLifecycle()
            val ready by produceState(false) { vm.awaitRestored(); value = true }
            NexoTheme { CompositionLocalProvider(LocalContentColor provides Ink) { if (ready && data.loaded) Question(vm, data) } }
        }
    }

    @Composable
    private fun Question(vm: GymViewModel, data: GymData) {
        val arg = intent.getStringExtra(SessionList.ARG).orEmpty()
        if (intent.action == SessionList.Tap.EXERCISE.name) {
            val session = remember(data) { WorkoutLog.current(System.currentTimeMillis(), data.sessions) { data.setsBySession[it].orEmpty() } }
            val sets = data.setsBySession[session?.id].orEmpty().filter { it.exerciseId == arg }
            if (session == null || sets.isEmpty()) LaunchedEffect(Unit) { finish() }
            else SessionExerciseDialog(vm, data, sets, ::finish) { startActivity(Widgets.entry(this, Widgets.SESSION, "${session.id}")); finish() }
            return
        }
        // Kept as it was when the window opened, also while the change is being saved.
        val set by remember { mutableStateOf(data.sets.firstOrNull { it.id == arg.toLongOrNull() }) }
        val s = set
        if (s == null) { LaunchedEffect(Unit) { finish() }; return }
        val kind = data.exerciseById[s.exerciseId]?.kind ?: Kind.WEIGHT
        if (intent.action == SessionList.Tap.CHANGE.name) EditSetDialog(data, next(listOf(s)), emptyList(), { _, _ -> }, kind, ::finish, null) { vm.addSet(it); finish() }
        else EditSetDialog(
            data, s, data.setsBySession[s.sessionId].orEmpty().filter { it.exerciseId == s.exerciseId }, { list, to -> vm.moveSets(list, to); finish() }, kind, ::finish, { vm.deleteSet(s.id); finish() },
        ) { vm.updateSet(it); finish() }
    }

    override fun onStart() {
        super.onStart()
        (application as App).shows(this, true)
    }

    override fun onStop() {
        super.onStop()
        (application as App).shows(this, false)
    }
}
