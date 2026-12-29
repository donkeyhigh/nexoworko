package com.nexoworko.app.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nexoworko.app.App
import com.nexoworko.app.MainActivity
import com.nexoworko.app.R
import com.nexoworko.app.data.toDate
import com.nexoworko.app.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object Alarms {
    const val REST = "rest"
    const val DAILY = "daily"
    const val WIDGETS = "widgets"
    private const val REST_CHANNEL = "rest_timer"
    private const val REMINDER_CHANNEL = "reminders"

    fun createChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(REST_CHANNEL, "Rest timer", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 150, 400)
        })
        nm.createNotificationChannel(NotificationChannel(REMINDER_CHANNEL, "Workout reminders", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun intent(c: Context, action: String) = PendingIntent.getBroadcast(
        c, action.hashCode(), Intent(c, AlarmReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun set(c: Context, at: Long, action: String) {
        val am = c.getSystemService(AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c, action))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c, action))
    }

    fun startRest(c: Context, at: Long) {
        NotificationManagerCompat.from(c).cancel(REST.hashCode())
        set(c, at, REST)
    }

    fun cancelRest(c: Context) {
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, REST))
        NotificationManagerCompat.from(c).cancel(REST.hashCode())
    }

    fun scheduleDaily(c: Context) {
        val s = (c.applicationContext as App).prefs.settings.value
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, DAILY))
        if (!s.remindersOn) return
        val time = LocalDate.now().atTime(s.reminderMinute / 60, s.reminderMinute % 60)
        val next = if (time.isAfter(LocalDateTime.now())) time else time.plusDays(1)
        set(c, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), DAILY)
    }

    fun notify(c: Context, tag: String, title: String, text: String) {
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, if (tag == REST) REST_CHANNEL else REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(c.getColor(R.color.accent))
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply { if (tag == REST) setTimeoutAfter(120_000) }
            .build()
        // Permission can be off; the app works without notifications.
        try { NotificationManagerCompat.from(c).notify(tag.hashCode(), n) } catch (_: SecurityException) { }
    }

    /** What to say today, or null to stay quiet. */
    fun reminderText(today: LocalDate, lastSession: LocalDate?, trainingDays: Set<Int>, inactivityDays: Int): Pair<String, String>? {
        if (lastSession == today) return null
        val away = lastSession?.let { ChronoUnit.DAYS.between(it, today).toInt() }
        return when {
            today.dayOfWeek.value in trainingDays -> "Training day" to
                if (away == null) "Time for your first session." else "Last session was $away day${if (away == 1) "" else "s"} ago. Let's go."
            inactivityDays > 0 && away != null && away >= inactivityDays -> "The gym misses you" to "It has been $away days. A short session counts."
            else -> null
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        when (intent.action) {
            // A banner would cover the top buttons, so the open app only makes a sound.
            Alarms.REST -> if (app.visible) app.sfx.restOver() else Alarms.notify(context, Alarms.REST, "Rest is over", "Next set. You've got this.")
            Alarms.WIDGETS -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch { try { Widgets.drawAll(context) } finally { pending.finish() } }
            }
            Alarms.DAILY -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val s = app.prefs.settings.value
                        Alarms.reminderText(LocalDate.now(), app.dao.lastSessionStart()?.toDate(), s.trainingDays, s.inactivityDays)
                            ?.let { Alarms.notify(context, Alarms.DAILY, it.first, it.second) }
                        Alarms.scheduleDaily(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED)) {
            Alarms.scheduleDaily(context)
        }
    }
}
