package com.nexoworko.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.nexoworko.app.ui.DoneDialog
import com.nexoworko.app.ui.EditSetDialog
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.ui.GymViewModel
import com.nexoworko.app.ui.Ink
import com.nexoworko.app.ui.NexoTheme
import com.nexoworko.app.ui.SessionExerciseDialog
import com.nexoworko.app.ui.next

/** Dialogs on top of the home screen: change a set, change one before adding it, see all of one exercise, or fill in one of the exercises done most. */
class SetActivity : ComponentActivity() {
    companion object {
        /** The address keeps the intents of different exercises apart. */
        fun intent(c: Context, tap: SessionList.Tap, arg: String): Intent = Intent(c, SetActivity::class.java).setAction(tap.name).setData(Uri.fromParts("nexoworko", arg, null)).putExtra(SessionList.ARG, arg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }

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
        if (intent.action == SessionList.Tap.PICK.name) {
            val e = data.exerciseById[arg]
            if (e == null) LaunchedEffect(Unit) { finish() } else DoneDialog(vm, data, e, ::finish)
            return
        }
        // Kept as it was when the window opened, also while the change is being saved.
        val set by remember { mutableStateOf(data.sets.firstOrNull { it.id == arg.toLongOrNull() }) }
        val s = set
        if (s == null) { LaunchedEffect(Unit) { finish() }; return }
        if (intent.action == SessionList.Tap.EXERCISE.name) {
            val sets = data.setsBySession[s.sessionId].orEmpty().filter { it.exerciseId == s.exerciseId }
            if (sets.isEmpty()) LaunchedEffect(Unit) { finish() }
            else SessionExerciseDialog(vm, data, sets, ::finish) { startActivity(Widgets.entry(this, Widgets.SESSION, "${s.sessionId}")); finish() }
            return
        }
        val kind = data.exerciseById[s.exerciseId]?.kind ?: Kind.WEIGHT
        if (intent.action == SessionList.Tap.CHANGE.name) EditSetDialog(data, next(listOf(s)), emptyList(), { _, _ -> }, kind, ::finish, null) { vm.addSetTo(it); finish() }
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
