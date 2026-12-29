package com.nexoworko.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.nexoworko.app.App
import com.nexoworko.app.R
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Quotes
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.data.Units
import com.nexoworko.app.ui.pretty
import com.nexoworko.app.ui.atClock
import com.nexoworko.app.ui.snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** The home screen widgets. They differ only in which blocks they start with, and all can be resized. */
abstract class GymWidget(val blocks: List<WidgetBlock>) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work(context) { Widgets.draw(context, ids.toList()) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        work(context) { Widgets.draw(context, listOf(id)) }

    override fun onDeleted(context: Context, ids: IntArray) = Widgets.forget(context, ids)

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            Widgets.NEXT_QUOTE -> work(context) { Widgets.nextQuote(context, id); Widgets.draw(context, listOf(id)) }
            Widgets.PINNED -> if (id != AppWidgetManager.INVALID_APPWIDGET_ID) work(context) {
                intent.getStringExtra(Widgets.SETUP)?.let { Widgets.link(context, id, it) }
                Widgets.draw(context, listOf(id))
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun work(context: Context, block: suspend () -> Unit) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try { block() } finally { pending.finish() } }
    }
}

class TalkWidget : GymWidget(listOf(WidgetBlock.TALK))
class StartWidget : GymWidget(listOf(WidgetBlock.START))
class QuickWidget : GymWidget(listOf(WidgetBlock.TALK, WidgetBlock.SAME))
class ProgressWidget : GymWidget(listOf(WidgetBlock.WEEK, WidgetBlock.STREAK))
class QuoteWidget : GymWidget(listOf(WidgetBlock.QUOTE))
class DashboardWidget : GymWidget(listOf(WidgetBlock.START, WidgetBlock.TALK, WidgetBlock.WEEK, WidgetBlock.LAST, WidgetBlock.QUOTE))
class FastWidget : GymWidget(listOf(WidgetBlock.FAST, WidgetBlock.FAST_LOG))
class DoneWidget : GymWidget(listOf(WidgetBlock.DONE, WidgetBlock.AGAIN, WidgetBlock.OFTEN_1, WidgetBlock.OFTEN_2))
/** Shows a [Setup] the user has made. Any number can be placed. */
class CustomWidget : GymWidget(emptyList())

object Widgets {
    const val NEXT_QUOTE = "com.nexoworko.app.NEXT_QUOTE"
    const val PINNED = "com.nexoworko.app.WIDGET_PINNED"
    const val SETUP = "setup"

    // What the app should do when opened from a widget.
    const val TALK = "com.nexoworko.app.TALK"
    const val START = "com.nexoworko.app.START"
    const val SAME = "com.nexoworko.app.SAME"
    /** For the log of what is done. These never start a workout. */
    const val DONE = "com.nexoworko.app.DONE"
    const val AGAIN = "com.nexoworko.app.AGAIN"
    const val PICK = "com.nexoworko.app.PICK"
    const val PLAN = "com.nexoworko.app.PLAN"
    const val FASTING = "com.nexoworko.app.FASTING"
    const val LAST_MONTH = "com.nexoworko.app.LAST_MONTH"
    const val CALENDAR = "com.nexoworko.app.CALENDAR"
    const val EXERCISES = "com.nexoworko.app.EXERCISES"
    const val EXERCISE = "com.nexoworko.app.EXERCISE"
    const val PROGRESS = "com.nexoworko.app.PROGRESS"

    /** Not exported, so other apps cannot open the mic or log sets through it. */
    private const val ENTRY = "com.nexoworko.app.WidgetEntry"

    val ready: List<Pair<String, GymWidget>> = listOf(
        "Talk" to TalkWidget(), "Start workout" to StartWidget(), "Quick log" to QuickWidget(), "Log what is done" to DoneWidget(), "Progress" to ProgressWidget(),
        "Quote of the day" to QuoteWidget(), "Dashboard" to DashboardWidget(), "Fasting" to FastWidget(),
    )

    private fun prefs(c: Context) = c.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    /** The saved setup a placed widget uses. */
    fun linked(c: Context, id: Int): String? = prefs(c).getString("setup_$id", null)
    fun link(c: Context, id: Int, setup: String) = prefs(c).edit().putString("setup_$id", setup).apply()
    fun uses(c: Context, setup: String): Int =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, CustomWidget::class.java)).count { linked(c, it) == setup }

    fun forget(c: Context, ids: IntArray) = prefs(c).edit().apply { ids.forEach { remove("setup_$it"); remove("quote_$it") } }.apply()

    /** How many times today the user asked this widget for another quote. */
    private fun quoteSkip(c: Context, id: Int): Int {
        val (day, skip) = prefs(c).getString("quote_$id", null)?.split(":")?.map { it.toLong() } ?: return 0
        return if (day == LocalDate.now().toEpochDay()) skip.toInt() else 0
    }

    fun nextQuote(c: Context, id: Int) =
        prefs(c).edit().putString("quote_$id", "${LocalDate.now().toEpochDay()}:${quoteSkip(c, id) + 1}").apply()

    private fun placed(c: Context): List<Int> {
        val m = AppWidgetManager.getInstance(c)
        return (ready.map { it.second.javaClass } + CustomWidget::class.java).flatMap { m.getAppWidgetIds(ComponentName(c, it)).toList() }
    }

    suspend fun drawAll(c: Context) = draw(c, placed(c))

    suspend fun facts(c: Context) = Facts((c.applicationContext as App).dao.snapshot())

    suspend fun draw(c: Context, ids: List<Int>) {
        if (ids.isEmpty()) return
        val manager = AppWidgetManager.getInstance(c)
        val facts = facts(c)
        val setups = Setups(c).all().associateBy { it.id }
        ids.forEach { id ->
            val o = manager.getAppWidgetOptions(id)
            // In portrait Android reports the real size as the smallest width and the largest height.
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 160
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 90
            val provider = manager.getAppWidgetInfo(id)?.provider?.className
            val blocks = ready.firstOrNull { it.second.javaClass.name == provider }?.second?.blocks
            val spots = if (blocks != null) spots(blocks, w - 12, h - 12) else spots(setups[linked(c, id)]?.design ?: Design.STARTER)
            manager.updateAppWidget(id, render(c, id, spots, facts, w - 12, h - 12))
        }
        scheduleMidnight(c)
    }

    /** "Yesterday", the week and the quote change at midnight. Does not wake the phone. */
    private fun scheduleMidnight(c: Context) {
        val at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 5_000
        val intent = Intent(c, com.nexoworko.app.notify.AlarmReceiver::class.java).setAction(com.nexoworko.app.notify.Alarms.WIDGETS)
        c.getSystemService(AlarmManager::class.java)
            .set(AlarmManager.RTC, at, PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    }

    /** Asks the launcher to place a widget, with [setup] if it is the user's own. False when the launcher cannot do that. */
    fun pin(c: Context, widget: GymWidget, setup: Setup? = null, facts: Facts? = null): Boolean {
        val manager = AppWidgetManager.getInstance(c)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val placed = setup?.let {
            // Mutable because Android fills in the id of the new widget.
            PendingIntent.getBroadcast(
                c, it.id.hashCode(), Intent(c, widget.javaClass).setAction(PINNED).putExtra(SETUP, it.id),
                PendingIntent.FLAG_UPDATE_CURRENT or if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
            )
        }
        // Shows the user's own design in the confirmation instead of the general example.
        val look = if (setup == null || facts == null) null
        else Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, render(c, 0, spots(setup.design), facts, 250, 180)) }
        return manager.requestPinAppWidget(ComponentName(c, widget.javaClass), look, placed)
    }

    /** Everything the tiles need to know, read once per redraw. */
    class Facts(val data: GymData) {
        val today: LocalDate = LocalDate.now()
        private val weeks = Stats.weekly(data.sets, data::factor, today, 2)
        val week = weeks[1]
        val before = weeks[0]
        val streak = Stats.weekStreak(data.sets.map { it.createdAt.toDate() }, today)
        val active = data.active
        val activeSets = active?.let { data.setsBySession[it.id] }.orEmpty()
        val current = activeSets.lastOrNull()?.let { data.exerciseById[it.exerciseId] }
        val same = current?.let { data.sameAsLast(it) }
        val last = data.sessions.firstOrNull { it.endedAt != null }
        val lastSet = data.sets.lastOrNull()
        val often = data.often(2)
        val trained = data.sets.map { it.createdAt.toDate() }.toSet()
        val volumes = Stats.weekly(data.sets, data::factor, today, 8).map { it.volume }
        val record = Stats.latestRecord(data.sets)
        /** The ones done most, or the big lifts before there is a history. */
        val favourites = data.sets.groupingBy { it.exerciseId }.eachCount().entries.sortedByDescending { it.value }
            .mapNotNull { data.exerciseById[it.key] }.take(8).ifEmpty { data.exercises.take(8) }
    }

    private fun sets(n: Int) = "$n set${if (n == 1) "" else "s"}"

    /** A tile on a grid of [columns] x [rows]. */
    private class Spot(val tile: Tile, val columns: Int, val rows: Int)

    private fun spots(blocks: List<WidgetBlock>, w: Int, h: Int): List<Spot> {
        val rows = WidgetLayout.rows(blocks, w, h)
        return rows.flatMapIndexed { y, cells -> cells.mapIndexed { x, b -> Spot(Tile(b, x, y, 1, 1), cells.size, rows.size) } }
    }

    private fun spots(d: Design): List<Spot> = d.tiles.map { Spot(it, Design.COLUMNS, d.rows) }

    private val rowLayouts = intArrayOf(
        R.layout.widget_row_1, R.layout.widget_row_2, R.layout.widget_row_3, R.layout.widget_row_4,
        R.layout.widget_row_5, R.layout.widget_row_6, R.layout.widget_row_7, R.layout.widget_row_8,
    )
    private val columnLayouts = intArrayOf(R.layout.widget_column_1, R.layout.widget_column_2, R.layout.widget_column_3, R.layout.widget_column_4)

    /** [w] and [h] only decide how much text to show. Android divides the space, because launchers may report the wrong size. */
    private fun render(c: Context, id: Int, spots: List<Spot>, f: Facts, w: Int, h: Int): RemoteViews {
        fun row(n: Int) = RemoteViews(c.packageName, rowLayouts[n - 1])
        fun column(n: Int) = RemoteViews(c.packageName, columnLayouts[n - 1])
        val root = RemoteViews(c.packageName, R.layout.widget_root)
        root.removeAllViews(R.id.widget_root)
        spots.forEach { s ->
            val t = s.tile
            val cell = column(t.w)
            cell.addView(R.id.widget_column, tile(c, id, t, f, w * t.w / s.columns - 6, h * t.h / s.rows - 6))
            val line = row(t.h)
            if (t.x > 0) line.addView(R.id.widget_row, column(t.x))
            line.addView(R.id.widget_row, cell)
            (s.columns - t.x - t.w).let { if (it > 0) line.addView(R.id.widget_row, column(it)) }
            val slot = RemoteViews(c.packageName, R.layout.widget_slot)
            if (t.y > 0) slot.addView(R.id.widget_slot, row(t.y))
            slot.addView(R.id.widget_slot, line)
            (s.rows - t.y - t.h).let { if (it > 0) slot.addView(R.id.widget_slot, row(it)) }
            root.addView(R.id.widget_root, slot)
        }
        return root
    }

    /** One tile of [w] x [h] dp. The editor shows these too, so what you see there is what you get. */
    fun tile(c: Context, id: Int, tile: Tile, f: Facts, w: Int, h: Int): RemoteViews = when (tile.block) {
        WidgetBlock.TALK -> button(c, R.drawable.ic_widget_mic, "TALK", "say your set", open(c, TALK), w, h)
        WidgetBlock.START ->
            if (f.active == null) button(c, R.drawable.ic_widget_play, "START", "new workout", open(c, START), w, h)
            else button(c, R.drawable.ic_widget_play, "CONTINUE", "${sets(f.activeSets.size)} so far", open(c, START), w, h)
        WidgetBlock.SAME ->
            if (f.same == null || f.current == null) button(c, R.drawable.ic_widget_repeat, "SAME", "after your first set", open(c, START), w, h, dark = true)
            else button(c, R.drawable.ic_widget_repeat, "SAME", f.same.describe(f.current.kind), open(c, SAME), w, h, dark = true)
        WidgetBlock.DONE -> button(c, R.drawable.ic_widget_mic, "LOG IT", "say what you did", open(c, DONE), w, h)
        WidgetBlock.AGAIN -> {
            val e = f.lastSet?.let { f.data.exerciseById[it.exerciseId] }
            if (f.lastSet == null || e == null) button(c, R.drawable.ic_widget_repeat, "AGAIN", "after your first set", open(c, DONE), w, h, dark = true)
            else button(c, R.drawable.ic_widget_repeat, "AGAIN", "${e.name} ${f.lastSet.describe(e.kind)}", open(c, AGAIN), w, h, dark = true)
        }
        WidgetBlock.OFTEN_1, WidgetBlock.OFTEN_2 -> {
            val e = f.often.getOrNull(if (tile.block == WidgetBlock.OFTEN_1) 0 else 1)
            if (e == null) button(c, R.drawable.ic_widget_search, "FIND", "exercises", open(c, EXERCISES), w, h, dark = true)
            else button(c, R.drawable.ic_widget_play, e.name, f.data.setsByExercise[e.id].orEmpty().lastOrNull()?.describe(e.kind) ?: "log it", open(c, PICK, e.id), w, h, dark = true)
        }
        WidgetBlock.PLAN -> {
            val plan = f.data.plans.firstOrNull { it.id == tile.arg }
            button(c, R.drawable.ic_widget_play, plan?.name ?: "Plan", if (plan == null) "deleted" else "${plan.exerciseIds.size} exercises", open(c, PLAN, tile.arg), w, h, dark = true)
        }
        WidgetBlock.FAST -> f.data.fast.let { fast ->
            // A question on top of the home screen, so a stray tap neither starts nor ends anything.
            val ask = askFast(c)
            val goal = (c.applicationContext as App).prefs.settings.value.fastGoal
            if (fast == null) button(c, R.drawable.ic_widget_fast, "FAST", "tap to start", ask, w, h, dark = true)
            else RemoteViews(c.packageName, R.layout.widget_fast).apply {
                // Android counts on by itself, so the clock runs without waking the app.
                setChronometer(R.id.widget_value, SystemClock.elapsedRealtime() - fast.length(System.currentTimeMillis()), null, true)
                setTextViewText(R.id.widget_title, when {
                    Fasting.reached(fast, goal, System.currentTimeMillis()) -> if (w < 150) "✓ $goal h" else "✓ $goal h REACHED"
                    w < 150 -> "FASTED"
                    else -> "FASTING · goal ${Fasting.goalAt(fast, goal).atClock(c)}"
                })
                setViewVisibility(R.id.widget_title, if (h < 44) View.GONE else View.VISIBLE)
                setViewVisibility(R.id.widget_icon, if (w < 150) View.GONE else View.VISIBLE)
                tighten(c, w)
                setOnClickPendingIntent(R.id.widget_cell, ask)
            }
        }
        WidgetBlock.FAST_LOG -> {
            val done = f.data.fasts.filter { it.endedAt != null }
            val lately = done.take(7).map { it.length(0) }
            fact(
                c, "Last fast", done.firstOrNull()?.let { Fasting.describe(it.length(0)) } ?: "None yet",
                if (lately.size < 2) "see and change" else "usually ${Math.round(lately.average() / Fasting.HOUR)} h", open(c, FASTING), w, h,
            )
        }
        WidgetBlock.SEARCH -> button(c, R.drawable.ic_widget_search, "FIND", "exercises", open(c, EXERCISES), w, h, dark = true)
        WidgetBlock.WEEK -> {
            val n = f.week.sessions
            val missing = f.before.volume - f.week.volume
            val unit = if (n == 1) "workout" else "workouts"
            if (w < NARROW) fact(c, "Week", "$n", unit, open(c, PROGRESS), w, h)
            else fact(
                c, "This week", "$n $unit",
                Units.total(f.week.volume) + if (f.before.volume <= 0) " lifted" else if (missing > 0) " · ${Units.total(missing)} to go" else " · beat last week",
                open(c, PROGRESS), w, h,
            )
        }
        WidgetBlock.STREAK -> {
            val unit = if (f.streak == 1) "week" else "weeks"
            if (w < NARROW) fact(c, "Streak", "${f.streak}", unit, open(c, PROGRESS), w, h)
            else fact(
                c, "Streak", "${f.streak} $unit",
                if (f.streak == 0) "start one today" else if (f.week.sessions == 0) "train to keep it" else "keep it going", open(c, PROGRESS), w, h,
            )
        }
        WidgetBlock.LAST -> when {
            f.active != null -> fact(c, "Now", f.current?.name ?: "Workout", sets(f.activeSets.size), open(c, START), w, h)
            f.last == null -> fact(c, "Last workout", "None yet", "today is a good day", open(c, START), w, h)
            else -> {
                val n = sets(f.data.setsBySession[f.last.id].orEmpty().size)
                fact(c, "Last workout", f.last.startedAt.toDate().pretty(), if (f.last.name.isEmpty()) n else "${f.last.name} · $n", open(c, CALENDAR), w, h)
            }
        }
        WidgetBlock.EXERCISE -> {
            val e = f.data.exerciseById[tile.arg]
            val history = e?.let { f.data.history(it) }.orEmpty()
            val last = history.firstOrNull()?.best
            val best = Stats.best(history.flatMap { it.sets })
            fact(
                c, e?.name ?: "Exercise", if (e == null) "Deleted" else last?.describe(e.kind) ?: "Not yet",
                if (e != null && best != null) "best ${best.describe(e.kind)}" else "", open(c, EXERCISE, tile.arg), w, h,
            )
        }
        WidgetBlock.RECORD -> {
            val e = f.record?.let { f.data.exerciseById[it.exerciseId] }
            if (f.record == null || e == null) fact(c, "Latest record", "None yet", "go and set one", open(c, PROGRESS), w, h)
            else fact(c, "Latest record", f.record.describe(e.kind), e.name, open(c, EXERCISE, e.id), w, h)
        }
        WidgetBlock.CALENDAR -> picture(
            c, WidgetPictures.calendar(c, f.today, f.trained, w, h),
            "${f.trained.count { it.month == f.today.month && it.year == f.today.year }} training days this month", open(c, CALENDAR),
        )
        WidgetBlock.CHART -> picture(c, WidgetPictures.chart(c, f.volumes, w, h), "${Units.total(f.week.volume)} lifted this week", open(c, PROGRESS))
        WidgetBlock.QUOTE -> {
            val q = Quotes.forDay(f.today, quoteSkip(c, id))
            val provider = AppWidgetManager.getInstance(c).getAppWidgetInfo(id)?.provider ?: ComponentName(c, QuoteWidget::class.java)
            val next = Intent(NEXT_QUOTE).setComponent(provider).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            RemoteViews(c.packageName, R.layout.widget_quote).apply {
                setTextViewText(R.id.widget_value, "“${q.text}”")
                setTextViewText(R.id.widget_sub, q.credit)
                setViewVisibility(R.id.widget_sub, if (h < 60) View.GONE else View.VISIBLE)
                setOnClickPendingIntent(R.id.widget_cell, PendingIntent.getBroadcast(c, id, next, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }

    private const val NARROW = 110

    private fun RemoteViews.tighten(c: Context, w: Int) {
        if (w >= NARROW) return
        val px = (6 * c.resources.displayMetrics.density).toInt()
        setViewPadding(R.id.widget_cell, px, px, px, px)
    }

    private fun picture(c: Context, bitmap: android.graphics.Bitmap, about: String, tap: PendingIntent) = RemoteViews(c.packageName, R.layout.widget_picture).apply {
        setImageViewBitmap(R.id.widget_icon, bitmap)
        setContentDescription(R.id.widget_icon, about)
        setOnClickPendingIntent(R.id.widget_cell, tap)
    }

    /** The address makes each plan and exercise its own intent; Android would mix them up otherwise. */
    fun fasting(c: Context) = open(c, FASTING)
    fun lastMonth(c: Context) = open(c, LAST_MONTH)

    /** Asks whether to start or stop the fast, on top of whatever is open. */
    fun askFast(c: Context): PendingIntent = PendingIntent.getActivity(c, 0, Intent(c, FastActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun open(c: Context, action: String, arg: String = ""): PendingIntent = PendingIntent.getActivity(
        c, 0,
        Intent(action, if (arg.isEmpty()) null else Uri.fromParts("nexoworko", arg, null))
            .setComponent(ComponentName(c.packageName, ENTRY)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun isEntry(intent: Intent) = intent.component?.className == ENTRY

    private fun button(c: Context, icon: Int, label: String, sub: String, tap: PendingIntent, w: Int, h: Int, dark: Boolean = false): RemoteViews {
        val tall = h >= 84 || w < NARROW && h >= 50
        val layout = if (tall) { if (dark) R.layout.widget_button_tall_dark else R.layout.widget_button_tall } else if (dark) R.layout.widget_button_dark else R.layout.widget_button
        return RemoteViews(c.packageName, layout).apply {
            setImageViewResource(R.id.widget_icon, icon)
            // A long word needs the room more than the icon does.
            setViewVisibility(R.id.widget_icon, if (!tall && w < 150 && label.length > 5) View.GONE else View.VISIBLE)
            setTextViewText(R.id.widget_value, label)
            setTextViewText(R.id.widget_sub, sub)
            setViewVisibility(R.id.widget_sub, if (w < NARROW || h < 50) View.GONE else View.VISIBLE)
            tighten(c, w)
            setOnClickPendingIntent(R.id.widget_cell, tap)
        }
    }

    private fun fact(c: Context, title: String, value: String, sub: String, tap: PendingIntent, w: Int, h: Int) =
        RemoteViews(c.packageName, R.layout.widget_fact).apply {
            setTextViewText(R.id.widget_title, title)
            setTextViewText(R.id.widget_value, value)
            setTextViewText(R.id.widget_sub, sub)
            setViewVisibility(R.id.widget_sub, if (h < 56 || sub.isEmpty()) View.GONE else View.VISIBLE)
            tighten(c, w)
            setOnClickPendingIntent(R.id.widget_cell, tap)
        }
}
