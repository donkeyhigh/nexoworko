package com.nexoworko.app.widget

import com.nexoworko.app.data.capital
import android.util.TypedValue
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import com.nexoworko.app.App
import com.nexoworko.app.R
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.Quotes
import com.nexoworko.app.data.SetEntry
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.Removed
import com.nexoworko.app.data.Stats
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import com.nexoworko.app.notify.AlarmReceiver
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.ui.Folding
import com.nexoworko.app.ui.GymData
import com.nexoworko.app.ui.Names
import com.nexoworko.app.data.Units
import com.nexoworko.app.ui.parts
import com.nexoworko.app.ui.pretty
import com.nexoworko.app.ui.atClock
import com.nexoworko.app.ui.snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** The home screen widgets. They differ only in which blocks they start with, and all can be resized. */
abstract class GymWidget(val blocks: List<WidgetBlock>, /** An arrangement for a widget of this height, for when the size of the tiles matters. */ val design: ((Int) -> Design)? = null) : AppWidgetProvider() {
    /** What there is room for in a widget of this height. */
    open fun blocks(height: Int): List<WidgetBlock> = blocks

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work(context) { Widgets.draw(context, ids.toList()) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        work(context) { Widgets.draw(context, listOf(id)) }

    override fun onDeleted(context: Context, ids: IntArray) = Widgets.forget(context, ids)

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            Widgets.NEXT_QUOTE -> work(context) { Widgets.nextQuote(context, id); Widgets.draw(context, listOf(id)) }
            Widgets.MINIMIZE, Widgets.EXPAND -> work(context) { SessionList.fold(context, id) { Folding(intent.action == Widgets.EXPAND) }; Widgets.draw(context, listOf(id)) }
            // Changing the setting redraws every widget.
            Widgets.MUTE, Widgets.UNMUTE -> work(context) { withContext(Dispatchers.Main) { (context.applicationContext as App).gym.setSpeak(intent.action == Widgets.UNMUTE) } }
            Widgets.SILENCE, Widgets.SOUND -> work(context) { withContext(Dispatchers.Main) { (context.applicationContext as App).gym.setSound(intent.action == Widgets.SOUND) } }
            Widgets.OLDER, Widgets.NEWER -> work(context) { Widgets.leaf(context, id, if (intent.action == Widgets.OLDER) 1 else -1); Widgets.draw(context, listOf(id)) }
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
open class QuickWidget : GymWidget(listOf(WidgetBlock.TALK, WidgetBlock.SAME, WidgetBlock.OFTEN_1, WidgetBlock.OFTEN_2)) {
    /** In one row there is only room for the two big ones. */
    override fun blocks(height: Int) = if (height < 100) blocks.take(2) else blocks
}
/** "Log what is done" from before it became one with [QuickWidget]. It can no longer be added, but those on a home screen live on. */
class DoneWidget : QuickWidget()
class ProgressWidget : GymWidget(listOf(WidgetBlock.WEEK, WidgetBlock.STREAK))
class QuoteWidget : GymWidget(listOf(WidgetBlock.QUOTE))
class DashboardWidget : GymWidget(listOf(WidgetBlock.START, WidgetBlock.TALK, WidgetBlock.WEEK, WidgetBlock.LAST, WidgetBlock.QUOTE))
class FastWidget : GymWidget(listOf(WidgetBlock.FAST, WidgetBlock.FAST_LOG))
class VoiceLogWidget : GymWidget(listOf(WidgetBlock.TALK, WidgetBlock.LOG), Design::voiceLog)
/** Shows a [Setup] the user has made. Any number can be placed. */
class CustomWidget : GymWidget(emptyList())

object Widgets {
    const val NEXT_QUOTE = "com.nexoworko.app.NEXT_QUOTE"
    const val OLDER = "com.nexoworko.app.LOG_OLDER"
    const val NEWER = "com.nexoworko.app.LOG_NEWER"
    const val MINIMIZE = "com.nexoworko.app.MINIMIZE"
    const val EXPAND = "com.nexoworko.app.EXPAND"
    const val MUTE = "com.nexoworko.app.MUTE"
    const val UNMUTE = "com.nexoworko.app.UNMUTE"
    const val SILENCE = "com.nexoworko.app.SILENCE"
    const val SOUND = "com.nexoworko.app.SOUND"
    const val PINNED = "com.nexoworko.app.WIDGET_PINNED"
    const val SETUP = "setup"

    // What the app should do when opened from a widget.
    const val START = "com.nexoworko.app.START"
    /** For the log of what is done. These never start a workout. */
    const val SESSION = "com.nexoworko.app.SESSION"
    const val DONE = "com.nexoworko.app.DONE"
    const val UNDO = "com.nexoworko.app.UNDO"
    const val PLAN = "com.nexoworko.app.PLAN"
    const val FASTING = "com.nexoworko.app.FASTING"
    const val LAST_MONTH = "com.nexoworko.app.LAST_MONTH"
    const val SETTINGS = "com.nexoworko.app.SETTINGS"
    const val COACH = "com.nexoworko.app.COACH"
    const val WORKOUT = "com.nexoworko.app.WORKOUT"
    const val HOME = "com.nexoworko.app.HOME"
    const val CALENDAR = "com.nexoworko.app.CALENDAR"
    const val EXERCISES = "com.nexoworko.app.EXERCISES"
    const val EXERCISE = "com.nexoworko.app.EXERCISE"
    const val PROGRESS = "com.nexoworko.app.PROGRESS"

    /** Not exported, so other apps cannot open the mic or log sets through it. */
    private const val ENTRY = "com.nexoworko.app.WidgetEntry"

    val ready: List<Pair<String, GymWidget>> = listOf(
        "Session list" to ListWidget(), "List + Quick log" to ListQuickWidget(),
        "Voice log" to VoiceLogWidget(), "Log it" to TalkWidget(), "Start workout" to StartWidget(), "Quick log" to QuickWidget(), "Progress" to ProgressWidget(),
        "Quote of the day" to QuoteWidget(), "Dashboard" to DashboardWidget(), "Fasting" to FastWidget(),
    )

    /** Merged into others: "Log what is done" is Quick log now. Not offered any more, but still drawn where they are placed. */
    private val merged: List<GymWidget> = listOf(DoneWidget(), ListDoneWidget())
    private val all get() = ready.map { it.second } + merged

    private fun prefs(c: Context) = c.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    /** The saved setup a placed widget uses. */
    fun linked(c: Context, id: Int): String? = prefs(c).getString("setup_$id", null)
    fun link(c: Context, id: Int, setup: String) = prefs(c).edit().putString("setup_$id", setup).apply()
    fun uses(c: Context, setup: String): Int =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, CustomWidget::class.java)).count { linked(c, it) == setup }

    fun forget(c: Context, ids: IntArray) = prefs(c).edit().apply { ids.forEach { remove("setup_$it"); remove("quote_$it"); remove("list_$it"); remove("fold_$it") } }.apply()

    /** How many times today the user asked this widget for another quote. */
    private fun quoteSkip(c: Context, id: Int): Int {
        val (day, skip) = prefs(c).getString("quote_$id", null)?.split(":")?.map { it.toLong() } ?: return 0
        return if (day == LocalDate.now().toEpochDay()) skip.toInt() else 0
    }

    fun nextQuote(c: Context, id: Int) =
        prefs(c).edit().putString("quote_$id", "${LocalDate.now().toEpochDay()}:${quoteSkip(c, id) + 1}").apply()

    /** How many sessions back the list of this widget is. A new set brings the open list back. */
    fun back(c: Context, id: Int, f: Facts): Int {
        val (set, back) = prefs(c).getString("list_$id", null)?.split(":")?.map { it.toLong() } ?: return 0
        return if (set == (f.lastSet?.id ?: 0)) back.toInt().coerceIn(0, f.older.size) else 0
    }

    /** Leaves the older sessions. */
    fun backToNow(c: Context, id: Int) = prefs(c).edit().remove("list_$id").apply()

    suspend fun leaf(c: Context, id: Int, by: Int) = facts(c).let { f -> prefs(c).edit().putString("list_$id", "${f.lastSet?.id ?: 0}:${(back(c, id, f) + by).coerceIn(0, f.older.size)}").apply() }

    private fun placed(c: Context): List<Int> {
        val m = AppWidgetManager.getInstance(c)
        return (all.map { it.javaClass } + CustomWidget::class.java).flatMap { m.getAppWidgetIds(ComponentName(c, it)).toList() }
    }

    suspend fun drawAll(c: Context) = draw(c, placed(c))

    suspend fun facts(c: Context) = (c.applicationContext as App).let { app ->
        Facts(app.dao.snapshot(), app.prefs.logged?.takeIf { System.currentTimeMillis() - it.first < WorkoutLog.UNDO_MS }, app.prefs.removed)
    }

    /** In portrait Android reports the real size as the smallest width and the largest height. */
    fun width(manager: AppWidgetManager, id: Int): Int = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 160

    /** [toTop] scrolls a session list back up, for when it shows something else. */
    suspend fun draw(c: Context, ids: List<Int>, toTop: Boolean = false) {
        if (ids.isEmpty()) return
        val manager = AppWidgetManager.getInstance(c)
        val facts = facts(c)
        val setups = Setups(c).all().associateBy { it.id }
        ids.forEach { id ->
            val o = manager.getAppWidgetOptions(id)
            val w = width(manager, id)
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 90
            val provider = manager.getAppWidgetInfo(id)?.provider?.className
            val widget = all.firstOrNull { it.javaClass.name == provider }
            if (widget is SessionWidget) { SessionList.draw(c, manager, id, widget, facts, w - 12, h - 12, toTop); return@forEach }
            val blocks = widget?.blocks(h)
            val spots = if (widget?.design != null) spots(widget.design.invoke(h - 12)) else if (blocks != null) spots(blocks, w - 12, h - 12, logLeft(c)) else spots(setups[linked(c, id)]?.design ?: Design.STARTER.handed(logLeft(c)))
            manager.updateAppWidget(id, render(c, id, spots, facts, w - 12, h - 12))
        }
        scheduleRedraw(c, facts)
    }

    /** "Yesterday", the week and the quote change at midnight, and the list of a session is put away when it is over, like the button that takes back a set. At most ten minutes late. Does not wake the phone. */
    private fun scheduleRedraw(c: Context, f: Facts) {
        val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val at = minOf(midnight, f.open?.let { WorkoutLog.closesAt(it, f.data.setsBySession[it.id].orEmpty()) } ?: midnight, f.undoUntil ?: midnight) + 5_000
        val intent = Intent(c, com.nexoworko.app.notify.AlarmReceiver::class.java).setAction(com.nexoworko.app.notify.Alarms.WIDGETS)
        c.getSystemService(AlarmManager::class.java)
            .setWindow(AlarmManager.RTC, at, 10 * 60_000L, PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        scheduleDay(c, f)
    }

    /** The clock of a fast runs by itself, but the days in front of it are written by the app: once every 24 hours, on the minute. Asleep, the phone does it when it wakes. */
    private fun scheduleDay(c: Context, f: Facts) {
        val am = c.getSystemService(AlarmManager::class.java)
        val day = PendingIntent.getBroadcast(
            c, 0, Intent(c, com.nexoworko.app.notify.AlarmReceiver::class.java).setAction(com.nexoworko.app.notify.Alarms.WIDGETS).setData(Uri.fromParts("nexoworko", "day", null)), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val at = f.data.fast?.let { Fasting.nextDay(it, System.currentTimeMillis()) } ?: return am.cancel(day)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, at + 50, day) else am.set(AlarmManager.RTC, at + 50, day)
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
    class Facts(val data: GymData, private val logged: Pair<Long, List<Long>>? = null, removed: Removed? = null) {
        /** What was removed after that, which is then what can be put back. */
        val removed = removed?.takeIf { it.at > (logged?.first ?: 0) }
        /** What was logged last, while a widget offers to take it back, and until when. */
        val undo = if (this.removed != null) emptyList() else data.sets.filter { it.id in logged?.second.orEmpty() }
        val undoUntil = (this.removed?.at ?: logged?.first?.takeIf { undo.isNotEmpty() })?.plus(WorkoutLog.UNDO_MS)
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
        /** The session whose list is open, and the ones that are archived. */
        val open = WorkoutLog.current(System.currentTimeMillis(), data.sessions) { data.setsBySession[it].orEmpty() }
        val older = data.sessions.filter { it.id != open?.id && !data.setsBySession[it.id].isNullOrEmpty() }
        /** The sets logged last that are alike: what "to failure" is about. */
        val lastLine = open?.let { WorkoutLog.lines(data.setsBySession[it.id].orEmpty()).lastOrNull() }.orEmpty()
        /** Every favourite, and what is done most when there are few. */
        val shortcuts = data.shortcuts(data.favourites.size.coerceIn(2, 8))
        val trained = data.sets.map { it.createdAt.toDate() }.toSet()
        val volumes = Stats.weekly(data.sets, data::factor, today, 8).map { it.volume }
        val record = Stats.latestRecord(data.sets)
        /** To choose from: the favourites and the ones done most, or the big lifts before there is a history. */
        val likely = data.sets.groupingBy { it.exerciseId }.eachCount().entries.sortedByDescending { it.value }.mapNotNull { data.exerciseById[it.key] }
            .let { most -> (data.favourites.mapNotNull(data.exerciseById::get) + most).distinct().take(maxOf(8, data.favourites.size)).ifEmpty { data.exercises.take(8) } }
    }

    private fun sets(n: Int) = "$n set${if (n == 1) "" else "s"}"

    /** A tile on a grid of [columns] x [rows]. */
    private class Spot(val tile: Tile, val columns: Int, val rows: Int)

    fun logLeft(c: Context) = (c.applicationContext as App).prefs.settings.value.logLeft

    /** Text in widgets follows the phone's text size up to a point. A widget cannot grow, so beyond it words would only be split and cut. */
    fun RemoteViews.textSize(c: Context, view: Int, sp: Int) = setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_PX, sp * textPx(c))
    fun textPx(c: Context) = c.resources.displayMetrics.density * minOf(c.resources.configuration.fontScale, 1.3f)

    private fun spots(blocks: List<WidgetBlock>, w: Int, h: Int, left: Boolean): List<Spot> {
        val rows = WidgetLayout.rows(blocks, w, h).map { r -> WidgetLayout.handed(r, left) }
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
        // Android fills a scrolling list only from the outermost layer, so that is done last. One widget can have one.
        val lists = mutableListOf<(RemoteViews) -> Unit>().takeIf { id != 0 && Build.VERSION.SDK_INT >= 31 }
        spots.forEach { s ->
            val t = s.tile
            val cell = column(t.w)
            cell.addView(R.id.widget_column, tile(c, id, t, f, w * t.w / s.columns - 6, h * t.h / s.rows - 6, lists))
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
        lists?.forEach { it(root) }
        return root
    }

    /** One tile of [w] x [h] dp. The editor shows these too, so what you see there is what you get. [lists] takes what has to be done on the whole widget. */
    fun tile(c: Context, id: Int, tile: Tile, f: Facts, w: Int, h: Int, lists: MutableList<(RemoteViews) -> Unit>? = null): RemoteViews = when (tile.block.merged) {
        WidgetBlock.TALK -> button(c, R.drawable.ic_widget_mic, Names.LOG, if (h < 84 && w < 200) "say your set" else "say what you did", ask(c, DONE), w, h, big = true)
        WidgetBlock.START ->
            if (f.active == null) button(c, R.drawable.ic_widget_play, "START", "workout", open(c, START), w, h)
            else button(c, R.drawable.ic_widget_play, "CONTINUE", "workout · ${sets(f.activeSets.size)}", open(c, START), w, h)
        WidgetBlock.SAME ->
            // Outside a workout there is no last time to follow, so it is the last set once more.
            if (f.same == null || f.current == null) again(c, f, w, h)
            else button(c, R.drawable.ic_widget_repeat, Names.SAME, f.same.describe(f.current.kind), log(c, Alarms.LOG_SAME), w, h, dark = true)
        WidgetBlock.DONE, WidgetBlock.AGAIN -> error("Merged into others")
        WidgetBlock.COACH -> button(c, R.drawable.ic_widget_coach, Names.COACH, "ask it anything", open(c, COACH), w, h, dark = true)
        WidgetBlock.LOG -> log(c, id, f, w, h, lists)
        WidgetBlock.UNDO -> button(c, R.drawable.ic_widget_undo, "UNDO", if (f.lastLine.isEmpty()) "nothing to undo" else "the last set", ask(c, UNDO), w, h, dark = true)
        WidgetBlock.FAILURE, WidgetBlock.DROP, WidgetBlock.MYO -> {
            val type = when (tile.block) { WidgetBlock.FAILURE -> SetType.FAILURE; WidgetBlock.DROP -> SetType.DROP; else -> SetType.MYO }
            val s = f.lastLine.lastOrNull()
            val e = s?.let { f.data.exerciseById[it.exerciseId] }
            val on = s != null && s.marks and type.bit != 0
            val tap = if (s == null) ask(c, DONE) else PendingIntent.getBroadcast(
                c, 0, Intent(c, com.nexoworko.app.notify.AlarmReceiver::class.java).setAction(com.nexoworko.app.notify.Alarms.MARK).setData(Uri.fromParts("nexoworko", type.name, null)),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            button(c, if (on) R.drawable.ic_widget_check else R.drawable.ic_widget_uncheck, type.label, if (s == null || e == null) "after your first set" else "${e.name} ${s.describe(e.kind)}", tap, w, h, dark = !on)
        }
        WidgetBlock.OFTEN_1, WidgetBlock.OFTEN_2 -> {
            val e = f.shortcuts.getOrNull(if (tile.block == WidgetBlock.OFTEN_1) 0 else 1)
            if (e == null) button(c, R.drawable.ic_widget_search, "FIND", "exercises", open(c, EXERCISES), w, h, dark = true)
            else button(c, R.drawable.ic_widget_play, f.data.starred(e), f.data.setsByExercise[e.id].orEmpty().lastOrNull()?.describe(e.kind) ?: "log it", PendingIntent.getActivity(c, 0, SetActivity.intent(c, SessionList.Tap.PICK, e.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE), w, h, dark = true)
        }
        WidgetBlock.PLAN -> {
            val plan = f.data.plans.firstOrNull { it.id == tile.arg }
            button(c, R.drawable.ic_widget_play, plan?.name ?: "Plan", if (plan == null) "deleted" else "${plan.exerciseIds.size} exercises", open(c, PLAN, tile.arg), w, h, dark = true)
        }
        WidgetBlock.FAST -> f.data.fast.let { fast ->
            // A question on top of the home screen, so a stray tap neither starts nor ends anything.
            val ask = askFast(c)
            val goal = (c.applicationContext as App).prefs.settings.value.fastGoal
            if (fast == null) button(c, R.drawable.ic_widget_fast, Names.FAST, "tap to start", ask, w, h, dark = true)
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

    private fun again(c: Context, f: Facts, w: Int, h: Int): RemoteViews {
        val e = f.lastSet?.let { f.data.exerciseById[it.exerciseId] }
        return if (f.lastSet == null || e == null) button(c, R.drawable.ic_widget_repeat, Names.SAME, "after your first set", ask(c, DONE), w, h, dark = true)
        else button(c, R.drawable.ic_widget_repeat, Names.SAME, "${e.name} ${f.lastSet.describe(e.kind)}", log(c, Alarms.LOG_AGAIN), w, h, dark = true)
    }

    /** Logs without opening anything. */
    private fun log(c: Context, action: String): PendingIntent =
        PendingIntent.getBroadcast(c, 0, Intent(c, AlarmReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** "2 sets  3 reps  140 kg", a line for each kind of set, with the colours of the app. */
    private fun numbers(sets: List<SetEntry>, kind: Kind): CharSequence = SpannableStringBuilder().apply {
        WorkoutLog.lines(sets).forEachIndexed { i, line ->
            if (i > 0) append("\n")
            parts(line, kind).forEachIndexed { n, p ->
                if (n > 0) append("  ")
                val from = length
                append(p.number)
                setSpan(ForegroundColorSpan(p.what.argb.toInt()), from, length, 0)
                setSpan(StyleSpan(Typeface.BOLD), from, length, 0)
                append("\u00A0${p.unit}")
            }
            listOfNotNull("warm-up".takeIf { line.last().warmup }, SetType.describe(line.last().marks).ifEmpty { null }).forEach { append(" · $it") }
        }
    }

    /** The open session, or an earlier one after a tap on the arrows. It scrolls where Android can do that without a service of its own. */
    private fun log(c: Context, id: Int, f: Facts, w: Int, h: Int, lists: MutableList<(RemoteViews) -> Unit>?): RemoteViews {
        val back = if (id == 0) 0 else back(c, id, f)
        val s = if (back == 0) f.open else f.older.getOrNull(back - 1)
        val sets = s?.let { f.data.setsBySession[it.id] }.orEmpty()
        val title = if (sets.isEmpty()) "New session" else if (back == 0) "This session" else s!!.startedAt.toDate().pretty()
        val groups = sets.groupBy { it.exerciseId }.entries.toList().let { if (back == 0) it.sortedByDescending { g -> g.value.last().createdAt } else it }
        fun kind(e: String) = f.data.exerciseById[e]?.kind ?: Kind.WEIGHT
        fun name(e: String) = f.data.exerciseById[e]?.name ?: "Unknown exercise"
        val tap = if (s == null) ask(c, DONE) else open(c, SESSION, "${s.id}")
        // Too small for a list: only what was done last.
        if (h < 96 || w < NARROW) return groups.firstOrNull().let { g -> fact(c, title, g?.let { name(it.key) } ?: "Nothing yet", g?.let { numbers(WorkoutLog.lines(it.value).last(), kind(it.key)) } ?: "say what you do", tap, w, h) }
        val scrolls = lists != null && lists.isEmpty()
        fun item(e: String, list: List<SetEntry>) = RemoteViews(c.packageName, R.layout.widget_log_item).apply {
            setTextViewText(R.id.widget_value, name(e))
            setTextViewText(R.id.widget_sub, numbers(list, kind(e)))
            textSize(c, R.id.widget_value, 19)
            textSize(c, R.id.widget_sub, 15)
        }
        return RemoteViews(c.packageName, if (scrolls) R.layout.widget_log_scroll else R.layout.widget_log).apply {
            setTextViewText(R.id.widget_title, title)
            setOnClickPendingIntent(R.id.widget_cell, tap)
            val provider = AppWidgetManager.getInstance(c).getAppWidgetInfo(id)?.provider
            fun arrow(view: Int, action: String, there: Boolean) {
                setViewVisibility(view, if (there) View.VISIBLE else View.INVISIBLE)
                if (provider != null) setOnClickPendingIntent(view, PendingIntent.getBroadcast(c, id, Intent(action).setComponent(provider).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
            arrow(R.id.widget_back, OLDER, back < f.older.size)
            arrow(R.id.widget_forward, NEWER, back > 0)
            var rest = if (groups.isEmpty()) "Nothing yet. Say what you do, and it is listed here." else ""
            if (scrolls) {
                if (Build.VERSION.SDK_INT >= 31) lists!! += { root ->
                    val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
                    groups.forEachIndexed { i, (e, list) -> items.addItem(i.toLong(), item(e, list).apply { setOnClickFillInIntent(R.id.widget_item, Intent()) }) }
                    root.setRemoteAdapter(R.id.widget_scroll, items.build())
                }
                setViewVisibility(R.id.widget_scroll, if (groups.isEmpty()) View.GONE else View.VISIBLE)
                // Android fills in the tapped row, so this one has to be mutable. It names the app's own window, which no other app can open.
                if (s != null) setPendingIntentTemplate(R.id.widget_scroll, open(c, SESSION, "${s.id}", mutable = true))
            } else {
                removeAllViews(R.id.widget_list)
                var room = h - 48
                val fits = groups.takeWhile { (_, list) -> room -= 34 + 20 * WorkoutLog.lines(list).size; room >= 0 }.ifEmpty { groups.take(1) }
                fits.forEach { (e, list) -> addView(R.id.widget_list, item(e, list)) }
                if (fits.size < groups.size) rest = "${groups.size - fits.size} more"
            }
            // Its own name: the rows have a widget_sub too, and Android changes the first one it finds.
            setTextViewText(R.id.widget_more, rest)
            textSize(c, R.id.widget_more, 15)
            if (!scrolls) textSize(c, R.id.widget_title, 14)
            setViewVisibility(R.id.widget_more, if (rest.isEmpty()) View.GONE else View.VISIBLE)
        }
    }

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
    fun settings(c: Context) = open(c, SETTINGS)
    /** The running workout, for its notifications. */
    fun workout(c: Context) = open(c, WORKOUT)
    /** The LOG IT button. */
    fun say(c: Context) = ask(c, DONE)
    fun fasting(c: Context) = open(c, FASTING)
    fun lastMonth(c: Context) = open(c, LAST_MONTH)

    /** Asks whether to start or stop the fast, on top of whatever is open. */
    fun askFast(c: Context): PendingIntent = PendingIntent.getActivity(c, 0, Intent(c, FastActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Listens, or asks about undoing, in a small window on top of the home screen. */
    private fun ask(c: Context, action: String): PendingIntent = PendingIntent.getActivity(c, 0, Intent(c, VoiceActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun entry(c: Context, action: String, arg: String = ""): Intent = Intent(action, if (arg.isEmpty()) null else Uri.fromParts("nexoworko", arg, null))
        .setComponent(ComponentName(c.packageName, ENTRY)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun open(c: Context, action: String, arg: String = "", mutable: Boolean = false): PendingIntent = PendingIntent.getActivity(
        c, if (mutable) 1 else 0,
        entry(c, action, arg),
        PendingIntent.FLAG_UPDATE_CURRENT or if (!mutable) PendingIntent.FLAG_IMMUTABLE else if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
    )

    fun isEntry(intent: Intent) = intent.component?.className == ENTRY

    private fun button(c: Context, icon: Int, label: String, sub: String, tap: PendingIntent, w: Int, h: Int, dark: Boolean = false, big: Boolean = false): RemoteViews {
        val tall = h >= 84 || w < NARROW && h >= 50
        val layout = if (big && h >= 110 && w >= 150) R.layout.widget_button_big else if (tall) { if (dark) R.layout.widget_button_tall_dark else R.layout.widget_button_tall } else if (dark) R.layout.widget_button_dark else R.layout.widget_button
        return RemoteViews(c.packageName, layout).apply {
            setImageViewResource(R.id.widget_icon, icon)
            // A long word needs the room more than the icon does.
            setViewVisibility(R.id.widget_icon, if (!tall && w < 150 && label.length > 5) View.GONE else View.VISIBLE)
            setTextViewText(R.id.widget_value, label)
            setTextViewText(R.id.widget_sub, sub.capital())
            setViewVisibility(R.id.widget_sub, if (w < NARROW || h < 50) View.GONE else View.VISIBLE)
            tighten(c, w)
            setOnClickPendingIntent(R.id.widget_cell, tap)
        }
    }

    private fun fact(c: Context, title: String, value: String, sub: CharSequence, tap: PendingIntent, w: Int, h: Int) =
        RemoteViews(c.packageName, R.layout.widget_fact).apply {
            setTextViewText(R.id.widget_title, title)
            // With large text a low tile has room for the value alone.
            setViewVisibility(R.id.widget_title, if (h < 56 && c.resources.configuration.fontScale > 1.4f) View.GONE else View.VISIBLE)
            setContentDescription(R.id.widget_value, "$title, $value")
            // On one line, so it shrinks instead of losing its last word.
            setTextViewText(R.id.widget_value, value.replace(' ', '\u00A0'))
            setTextViewText(R.id.widget_sub, if (sub is String) sub.capital() else sub)
            setViewVisibility(R.id.widget_sub, if (h < 56 || sub.isEmpty()) View.GONE else View.VISIBLE)
            tighten(c, w)
            setOnClickPendingIntent(R.id.widget_cell, tap)
        }
}
