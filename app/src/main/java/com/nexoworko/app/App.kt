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

class App : Application() {
    val prefs by lazy { Prefs(this) }
    val secrets by lazy { Secrets(this) }
    val dao by lazy { Room.databaseBuilder(this, GymDatabase::class.java, "gym.db").build().dao() }
    val ai by lazy { AiClient({ secrets.gemini }, { prefs.settings.value.backupProvider }, secrets::backupKey) }

    val updater by lazy { Updater(this) }
    val sfx by lazy { Sfx(this) }

    /** True while the app is on screen. */
    @Volatile var visible = false

    override fun onCreate() {
        super.onCreate()
        Alarms.createChannels(this)
        Alarms.scheduleDaily(this)
    }
}
