package com.nexoworko.app

import android.app.Application
import android.app.UiModeManager
import android.os.Build
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.room.Room
import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.ai.AiSpeech
import com.nexoworko.app.data.FastLog
import com.nexoworko.app.data.GymDatabase
import com.nexoworko.app.data.Prefs
import com.nexoworko.app.data.Secrets
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.strava.Strava
import com.nexoworko.app.ui.GymViewModel
import com.nexoworko.app.update.Updater
import com.nexoworko.app.voice.Sfx
import com.nexoworko.app.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class App : Application(), ViewModelStoreOwner {
    /** Lives as long as the process, so the lock screen buttons and the app share one running workout. */
    override val viewModelStore = ViewModelStore()
    val gym: GymViewModel by lazy { ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(this))[GymViewModel::class.java] }

    val prefs by lazy { Prefs(this) }
    val secrets by lazy { Secrets(this) }
    val dao by lazy { Room.databaseBuilder(this, GymDatabase::class.java, "gym.db").addMigrations(GymDatabase.FROM_1_TO_2, GymDatabase.FROM_2_TO_3, GymDatabase.FROM_3_TO_4, GymDatabase.FROM_4_TO_5, GymDatabase.FROM_5_TO_6, GymDatabase.FROM_6_TO_7, GymDatabase.FROM_7_TO_8, GymDatabase.FROM_8_TO_9, GymDatabase.FROM_9_TO_10, GymDatabase.FROM_10_TO_11, GymDatabase.FROM_11_TO_12, GymDatabase.FROM_12_TO_13).build().dao() }
    val ai by lazy { AiClient({ secrets.gemini }, { prefs.settings.value.backupProvider }, secrets::backupKey) }

    val strava by lazy { Strava(this) }

    val speech by lazy { AiSpeech({ secrets.gemini }, AiSpeech.kept(File(noBackupFilesDir, "voice"), File(cacheDir, "voice"))) }

    val fasts by lazy { FastLog(dao) { Alarms.scheduleFast(this, changed = true); Widgets.drawAll(this) } }
    val updater by lazy { Updater(this) }
    val sfx by lazy { Sfx(this) { prefs.settings.value.sounds } }

    private val shown = java.util.Collections.synchronizedSet(mutableSetOf<Any>())
    /** True while the app or its small voice window is on screen. */
    val visible: Boolean get() = shown.isNotEmpty()
    fun shows(window: Any, on: Boolean) { if (on) shown += window else shown -= window }

    /** Leaving the app and every change of the log are the moments to redraw them. */
    fun refreshWidgets() {
        CoroutineScope(Dispatchers.IO).launch {
            // Lets a set or a finished workout reach the database first.
            delay(300)
            Widgets.drawAll(this@App)
        }
    }

    override fun onCreate() {
        super.onCreate()
        // The app is always dark, also the parts Android draws for it.
        if (Build.VERSION.SDK_INT >= 31) getSystemService(UiModeManager::class.java).setApplicationNightMode(UiModeManager.MODE_NIGHT_YES)
        // Loads the units before a widget or the weekly report needs them.
        prefs
        Alarms.createChannels(this)
        // Nothing on screen waits for this.
        CoroutineScope(Dispatchers.IO).launch { Alarms.scheduleDaily(this@App); Alarms.scheduleFast(this@App, changed = false) }
    }
}
