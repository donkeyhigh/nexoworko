package com.nexoworko.app.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nexoworko.app.App
import com.nexoworko.app.MainActivity
import com.nexoworko.app.R
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.toDate
import com.nexoworko.app.data.PlanMaker
import com.nexoworko.app.data.WeekDay
import com.nexoworko.app.data.describe
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.ui.GymViewModel
import com.nexoworko.app.ui.MonthReport
import com.nexoworko.app.ui.snapshot
import com.nexoworko.app.voice.Moment
import com.nexoworko.app.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object Alarms {
    const val REST = "rest"
    const val DAILY = "daily"
    const val WIDGETS = "widgets"
    const val WEEKLY = "weekly"
    const val MONTHLY = "monthly"
    const val FAST = "fast"
    const val SAME = "same"
    const val EXTEND = "extend"
    const val SKIP = "skip"
    const val UNDO = "undo"
    /** Checks a set type for the sets logged last, or takes it off again. */
    const val MARK = "mark"
    /** The buttons of the widgets that log a set at once. */
    const val LOG_SAME = "log_same"
    const val LOG_AGAIN = "log_again"
    /** Takes back the sets whose ids are in the address of the intent. */
    const val TAKE_BACK = "take_back"
    /** Puts back the sets that were removed last. */
    const val PUT_BACK = "put_back"
    private const val WORKOUT = "workout"
    private const val WORKOUT_CHANNEL = "workout"
    // A channel keeps the sound it was made with, so the silent ones have new names.
    private const val REST_CHANNEL = "rest_silent"
    private const val REMINDER_CHANNEL = "reminders_silent"
    private const val GOAL_CHANNEL = "goals"

    fun createChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        listOf("rest_timer", "reminders").forEach(nm::deleteNotificationChannel)
        nm.createNotificationChannel(NotificationChannel(REST_CHANNEL, "Rest timer", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 150, 400)
        })
        // Silent, but not of low importance: many phones keep those off the lock screen.
        nm.createNotificationChannel(NotificationChannel(WORKOUT_CHANNEL, "Running workout", NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        nm.createNotificationChannel(NotificationChannel(REMINDER_CHANNEL, "Reminders and reports", NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null)
            enableVibration(true)
        })
        // Reaching a goal is the only thing here that makes a sound.
        nm.createNotificationChannel(NotificationChannel(GOAL_CHANNEL, "Goals reached", NotificationManager.IMPORTANCE_DEFAULT))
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

    /** For the buttons under the countdown on a widget. */
    fun more(c: Context) = intent(c, EXTEND)
    fun skip(c: Context) = intent(c, SKIP)

    /** The address keeps a button drawn earlier from taking back anything else than what it says. */
    fun takeBack(c: Context, ids: List<Long>): PendingIntent = PendingIntent.getBroadcast(
        c, 0, Intent(c, AlarmReceiver::class.java).setAction(TAKE_BACK).setData(Uri.fromParts("sets", ids.joinToString(","), null)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun putBack(c: Context): PendingIntent = PendingIntent.getBroadcast(c, 0, Intent(c, AlarmReceiver::class.java).setAction(PUT_BACK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun startRest(c: Context, at: Long) {
        NotificationManagerCompat.from(c).cancel(REST.hashCode())
        set(c, at, REST)
    }

    fun cancelRest(c: Context) {
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, REST))
        NotificationManagerCompat.from(c).cancel(REST.hashCode())
    }

    /** Takes away what is already shown of the kinds the user has turned off. */
    fun hideUnwanted(c: Context) {
        val s = (c.applicationContext as App).prefs.settings.value
        val on = mapOf(REST to s.restNotice, DAILY to (s.remindersOn || s.nudgeOn), WEEKLY to s.weeklyReport, MONTHLY to s.monthlyReport, FAST to s.fastNotice)
        on.forEach { (tag, wanted) -> if (!s.notifications || !wanted) NotificationManagerCompat.from(c).cancel(tag.hashCode()) }
    }

    fun scheduleDaily(c: Context) {
        val s = (c.applicationContext as App).prefs.settings.value
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, DAILY))
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, WEEKLY))
        if (s.notifications && s.weeklyReport) set(c, nextReport(LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), WEEKLY)
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, MONTHLY))
        if (s.notifications && s.monthlyReport) set(c, nextMonth(LocalDateTime.now(), c.applicationContext.let { it as App }.prefs.monthTold).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), MONTHLY)
        if (!s.notifications || !s.remindersOn && !s.nudgeOn) return
        val time = LocalDate.now().atTime(s.reminderMinute / 60, s.reminderMinute % 60)
        val next = if (time.isAfter(LocalDateTime.now())) time else time.plusDays(1)
        set(c, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), DAILY)
    }

    /** The first of the month at ten. Up to two days late when the phone was off then and [told] says it is still to come. */
    fun nextMonth(now: LocalDateTime, told: String): LocalDateTime {
        val first = now.toLocalDate().withDayOfMonth(1).atTime(10, 0)
        return when {
            told == YearMonth.from(now).toString() || now.dayOfMonth > 3 -> first.plusMonths(1)
            first.isAfter(now) -> first
            else -> now.plusMinutes(1)
        }
    }

    private val fastLock = Mutex()

    /**
     * Waits for the running fast to reach its goal, or tells about it when it just did or did while the phone was off.
     * When the user has [changed] something, a goal already behind is known and needs no telling.
     */
    suspend fun scheduleFast(c: Context, changed: Boolean): Unit = fastLock.withLock {
        val app = c.applicationContext as App
        val s = app.prefs.settings.value
        val nm = NotificationManagerCompat.from(c)
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, FAST))
        val at = app.dao.allFasts().firstOrNull { it.endedAt == null }?.let { Fasting.goalAt(it, s.fastGoal) }
        when {
            at == null -> nm.cancel(FAST.hashCode())
            at > System.currentTimeMillis() -> { nm.cancel(FAST.hashCode()); set(c, at, FAST) }
            at != app.prefs.fastTold -> {
                app.prefs.fastTold = at
                if (!changed && s.fastNotice && s.notifications) notify(c, FAST, "Fasting goal reached", "${s.fastGoal} h done. Stop the fast, or keep going.")
            }
        }
    }

    /** Sunday at six in the evening. */
    fun nextReport(now: LocalDateTime): LocalDateTime {
        val sunday = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(18, 0)
        return if (sunday.isAfter(now)) sunday else sunday.plusWeeks(1)
    }

    /** The running workout with its buttons. Shown on the lock screen without unlocking. */
    fun showWorkout(c: Context, n: Notice) {
        val open = Widgets.workout(c)
        val b = NotificationCompat.Builder(c, WORKOUT_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification).setColor(c.getColor(R.color.accent))
            .setContentTitle(n.title).setContentText(n.text)
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setShowWhen(false)
        // The standard buttons are hidden until the notification is opened, and far too small for a gym.
        fun view(layout: Int) = RemoteViews(c.packageName, layout).apply {
            setTextViewText(R.id.title, n.title)
            setTextViewText(R.id.text, n.text)
            val resting = n.restEndsAt != null
            setViewVisibility(R.id.clock, if (resting) View.VISIBLE else View.GONE)
            if (n.restEndsAt != null) {
                setChronometerCountDown(R.id.clock, true)
                setChronometer(R.id.clock, SystemClock.elapsedRealtime() + n.restEndsAt - System.currentTimeMillis(), null, true)
            }
            fun button(id: Int, shown: Boolean, action: String) {
                setViewVisibility(id, if (shown) View.VISIBLE else View.GONE)
                setOnClickPendingIntent(id, intent(c, action))
            }
            button(R.id.same, n.canRepeat, SAME)
            if (layout == R.layout.notice_big) {
                button(R.id.extend, resting, EXTEND)
                button(R.id.skip, resting, SKIP)
                button(R.id.undo, !resting && n.canUndo, UNDO)
            }
        }
        b.setStyle(NotificationCompat.DecoratedCustomViewStyle()).setCustomContentView(view(R.layout.notice_small)).setCustomBigContentView(view(R.layout.notice_big))
        try { NotificationManagerCompat.from(c).notify(WORKOUT.hashCode(), b.build()) } catch (_: SecurityException) { }
    }

    fun hideWorkout(c: Context) = NotificationManagerCompat.from(c).cancel(WORKOUT.hashCode())

    fun notify(c: Context, tag: String, title: String, text: String) {
        val open = if (tag == FAST) Widgets.fasting(c) else if (tag == MONTHLY) Widgets.lastMonth(c) else if (tag == REST) Widgets.workout(c) else PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, when (tag) { REST -> REST_CHANNEL; FAST -> GOAL_CHANNEL; else -> REMINDER_CHANNEL })
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(c.getColor(R.color.accent))
            .setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true)
            .setSilent(!(c.applicationContext as App).prefs.settings.value.sounds)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(if (tag == REST) NotificationCompat.VISIBILITY_PUBLIC else NotificationCompat.VISIBILITY_PRIVATE)
            .apply { if (tag == REST) setTimeoutAfter(120_000) else if (tag == FAST) addAction(0, "Stop or change", Widgets.askFast(c)) }
            .build()
        // Permission can be off; the app works without notifications.
        try { NotificationManagerCompat.from(c).notify(tag.hashCode(), n) } catch (_: SecurityException) { }
    }

    /** What to say today, or null to stay quiet. */
    fun reminderText(today: LocalDate, lastSession: LocalDate?, trainingDays: Set<Int>, inactivityDays: Int, plan: WeekDay? = null): Pair<String, String>? {
        if (lastSession == today) return null
        val away = lastSession?.let { ChronoUnit.DAYS.between(it, today).toInt() }
        return when {
            today.dayOfWeek.value in trainingDays && plan?.list?.isNotEmpty() == true -> "Today: ${plan.title}" to plan.goal.ifEmpty { "Let's go." }
            today.dayOfWeek.value in trainingDays -> "Training day" to
                if (away == null) "Time for your first session." else "Last session was $away day${if (away == 1) "" else "s"} ago. Let's go."
            inactivityDays > 0 && away != null && away >= inactivityDays -> "The gym misses you" to "It has been $away days. A short session counts."
            else -> null
        }
    }
}

/** What the running workout shows outside the app. */
data class Notice(val title: String, val text: String, val restEndsAt: Long?, val canRepeat: Boolean, val canUndo: Boolean) {
    companion object {
        /** Null when no workout is running. */
        fun of(d: GymData, exerciseId: String?, restEndsAt: Long?): Notice? {
            val session = d.active ?: return null
            val sets = d.setsBySession[session.id].orEmpty()
            val e = d.exerciseById[exerciseId]
            val next = e?.let(d::sameAsLast)?.describe(e.kind)
            val last = sets.lastOrNull()?.let { s -> d.exerciseById[s.exerciseId]?.let { s.describe(it.kind) } }
            val count = if (sets.size == 1) "1 set" else "${sets.size} sets"
            return Notice(
                e?.name ?: "Workout running",
                listOfNotNull(if (restEndsAt != null) "Rest" else count, last?.let { "last $it" }, next?.takeIf { it != last }?.let { "next $it" }).joinToString(" · "),
                restEndsAt, next != null, sets.isNotEmpty(),
            )
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    /** Android may have closed the app in the meantime, so wait until the workout is picked up again. */
    private fun gym(app: App, action: suspend GymViewModel.() -> Unit) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                withTimeoutOrNull(5000) { app.gym.awaitRestored(); app.gym.action(); delay(1000) }
            } finally {
                pending.finish()
            }
        }
    }

    /** Logs from the home screen and tells what it was, because there is no other window that does. */
    private fun logged(app: App, action: GymViewModel.() -> Unit) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val set = withTimeoutOrNull(6000) {
                    app.gym.awaitRestored()
                    app.gym.data.first { it.loaded }
                    val before = app.dao.allSets().maxOfOrNull { it.id } ?: 0
                    app.gym.action()
                    app.gym.data.map { d -> d.sets.maxByOrNull { it.id } }.first { it != null && it.id > before }
                }
                val e = set?.let { app.gym.data.value.exerciseById[it.exerciseId] }
                Toast.makeText(app, if (set == null || e == null) "Nothing was logged" else "Logged ${e.name} ${set.describe(e.kind)}", Toast.LENGTH_SHORT).show()
                Widgets.drawAll(app)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        when (intent.action) {
            // A banner would cover the top buttons, so the open app only vibrates.
            // The countdown on the screen goes first. This is for when another page is open.
            Alarms.REST -> if (app.visible) { app.sfx.restOver(); gym(app) { delay(1500); restOver() } } else {
                if (app.prefs.settings.value.let { it.notifications && it.restNotice }) {
                    // A silent notice does not vibrate either, and nobody would notice it.
                    if (!app.prefs.settings.value.sounds) app.sfx.restOver()
                    Alarms.notify(context, Alarms.REST, "Rest is over", app.prefs.settings.value.persona.takeIf { it.clean }?.line(Moment.NEXT).orEmpty().ifEmpty { "Next set. You've got this." })
                }
                gym(app) { restOver() }
            }
            Alarms.SAME -> gym(app) { logSame() }
            Alarms.LOG_SAME -> logged(app) { logSame() }
            Alarms.LOG_AGAIN -> logged(app) { logAgain(null) }
            Alarms.EXTEND -> gym(app) { extendRest() }
            Alarms.SKIP -> gym(app) { skipRest() }
            Alarms.UNDO -> gym(app) { undo() }
            Alarms.PUT_BACK -> gym(app) {
                data.first { it.loaded }
                val back = putBack()
                Toast.makeText(app, if (back == null) "Nothing to put back" else "$back is back", Toast.LENGTH_SHORT).show()
                Widgets.drawAll(app)
            }
            Alarms.TAKE_BACK -> {
                val ids = intent.data?.schemeSpecificPart.orEmpty().split(",").mapNotNull(String::toLongOrNull)
                gym(app) {
                    data.first { it.loaded }
                    val gone = takeBack(ids)
                    Toast.makeText(app, if (gone == null) "Already removed" else "Removed $gone", Toast.LENGTH_SHORT).show()
                    Widgets.drawAll(app)
                }
            }
            Alarms.MARK -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val type = SetType.entries.firstOrNull { it.name == intent.data?.schemeSpecificPart } ?: return@launch
                        val line = Widgets.facts(context).lastLine
                        val on = line.lastOrNull()?.let { it.marks and type.bit == 0 } ?: return@launch
                        line.forEach { app.dao.update(it.copy(marks = SetType.with(it.marks, type, on))) }
                        Widgets.drawAll(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Alarms.WIDGETS -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch { try { Widgets.drawAll(context) } finally { pending.finish() } }
            }
            Alarms.FAST -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch { try { Alarms.scheduleFast(context, changed = false); Widgets.drawAll(context) } finally { pending.finish() } }
            }
            Alarms.MONTHLY -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        app.prefs.monthTold = YearMonth.now().toString()
                        val r = MonthReport.of(app.dao.snapshot(), LocalDate.now().withDayOfMonth(1).minusMonths(1), app.prefs.settings.value.fastGoal, System.currentTimeMillis())
                        if (!r.empty) r.notice().let { Alarms.notify(context, Alarms.MONTHLY, it.first, it.second) }
                        Alarms.scheduleDaily(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Alarms.WEEKLY -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val d = app.dao.snapshot()
                        Stats.weekReport(d.sets, d.exerciseById, LocalDate.now())?.let { Alarms.notify(context, Alarms.WEEKLY, it.first, it.second) }
                        Alarms.scheduleDaily(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Alarms.DAILY -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val s = app.prefs.settings.value
                        Alarms.reminderText(LocalDate.now(), app.dao.lastSessionStart()?.toDate(), if (s.remindersOn) s.trainingDays else emptySet(), if (s.nudgeOn) s.inactivityDays else 0, PlanMaker.on(LocalDate.now(), app.dao.allWeek(), app.dao.allBodyGoals().firstOrNull()))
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
