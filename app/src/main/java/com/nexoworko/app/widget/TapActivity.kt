package com.nexoworko.app.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.nexoworko.app.App
import com.nexoworko.app.data.SetType
import com.nexoworko.app.ui.next
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Receives every tap in a session list, does what it is about or opens the right window, and is gone before it is seen. */
class TapActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle()
        finish()
    }

    private fun handle() {
        val app = application as App
        val id = intent.data?.schemeSpecificPart?.toIntOrNull() ?: return
        val arg = intent.getStringExtra(SessionList.ARG).orEmpty()
        when (val tap = SessionList.Tap.entries.firstOrNull { it.name == intent.getStringExtra(SessionList.TAP) } ?: return) {
            SessionList.Tap.FOLD -> work { SessionList.fold(app, id) { it.toggle(arg) }; Widgets.draw(app, listOf(id)) }
            SessionList.Tap.MARK -> work {
                val type = SetType.entries.firstOrNull { it.name == intent.getStringExtra(SessionList.TYPE) } ?: return@work
                val set = app.dao.allSets().firstOrNull { it.id == arg.toLongOrNull() } ?: return@work
                app.gym.markSets(listOf(set), type, set.marks and type.bit == 0)
            }
            SessionList.Tap.ADD -> work {
                app.gym.awaitRestored()
                val set = app.gym.data.first { it.loaded }.sets.firstOrNull { it.id == arg.toLongOrNull() } ?: return@work
                app.gym.addSet(next(listOf(set)))
            }
            SessionList.Tap.EDIT, SessionList.Tap.CHANGE, SessionList.Tap.EXERCISE -> startActivity(
                Intent(this, SetActivity::class.java).setAction(tap.name).putExtra(SessionList.ARG, arg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
            SessionList.Tap.PICK -> startActivity(Widgets.entry(this, Widgets.PICK, arg))
            SessionList.Tap.HISTORY -> startActivity(Widgets.entry(this, Widgets.HISTORY))
        }
    }

    /** Goes on after this has closed. The log redraws the widgets itself when it changes. */
    private fun work(what: suspend () -> Unit) { CoroutineScope(Dispatchers.Main).launch { what() } }
}
