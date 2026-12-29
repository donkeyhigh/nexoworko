package com.nexoworko.app

import android.app.Application
import androidx.room.Room
import com.nexoworko.app.ai.AiClient
import com.nexoworko.app.data.GymDatabase
import com.nexoworko.app.data.Prefs
import com.nexoworko.app.data.Secrets
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.update.Updater
import com.nexoworko.app.voice.Sfx
import com.nexoworko.app.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class App : Application() {
    val prefs by lazy { Prefs(this) }
    val secrets by lazy { Secrets(this) }
    val dao by lazy { Room.databaseBuilder(this, GymDatabase::class.java, "gym.db").addMigrations(GymDatabase.FROM_1_TO_2).build().dao() }
    val ai by lazy { AiClient({ secrets.gemini }, { prefs.settings.value.backupProvider }, secrets::backupKey) }

    val updater by lazy { Updater(this) }
    val sfx by lazy { Sfx(this) }

    /** True while the app is on screen. */
    @Volatile var visible = false

    /** Widgets are only seen when the app is not, so leaving the app is the moment to redraw them. */
    fun refreshWidgets() {
        CoroutineScope(Dispatchers.IO).launch {
            // Lets a set or a finished workout reach the database first.
            delay(300)
            Widgets.drawAll(this@App)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Alarms.createChannels(this)
        Alarms.scheduleDaily(this)
    }
}
