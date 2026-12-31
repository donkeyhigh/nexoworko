package com.nexoworko.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import com.nexoworko.app.App
import com.nexoworko.app.R
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.ui.Folding
import com.nexoworko.app.ui.next
import com.nexoworko.app.ui.pretty
import com.nexoworko.app.ui.setLine
import kotlinx.coroutines.runBlocking

/** The session list of the start screen as a widget. With [buttons] it has two big ones above it, and shortcuts at the end. */
abstract class SessionWidget(val buttons: Boolean = false) : GymWidget(emptyList())
class ListWidget : SessionWidget()
class ListQuickWidget : SessionWidget(buttons = true)
/** "List + Log what is done" from before it became one with [ListQuickWidget]. It can no longer be added, but those on a home screen live on. */
class ListDoneWidget : SessionWidget(buttons = true)

object SessionList {
    /** What a tap in the list does. */
    enum class Tap { FOLD, MARK, ADD, EDIT, CHANGE, EXERCISE, PICK, OLDER, NEWER, NOW }

    const val TAP = "tap"
    const val ARG = "arg"
    const val TYPE = "type"

    private const val VIEW_TYPES = 6
    /** The buttons, the box for folding and the edges around them. */
    private const val FOLD_WIDTH = 92
    private const val TOP_HEIGHT = 74
    /** Below this only the numbers fit, without the set types beside them. */
    private const val ROOM_FOR_TYPES = 215
    /** Below this a set is only called by its number. */
    private const val ROOM_FOR_WORDS = 300
    private const val ROOM_FOR_BOTH = 230
    /** Height for the rest, the way back and some of the list. */
    private const val ROOM_FOR_BARS = 170

    /** Kept for one session, so a new one starts with every exercise the way the switch says. */
    fun write(f: Folding, session: Long?): String = (listOf("${session ?: 0}", "${f.open}") + f.except).joinToString("\n")
    fun read(saved: String?, session: Long?): Folding {
        val l = saved?.split("\n")?.takeIf { it.size >= 2 } ?: return Folding()
        return Folding(l[1] == "true", if (l[0] == "${session ?: 0}") l.drop(2).toSet() else emptySet())
    }

    private fun prefs(c: Context) = c.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    /** The session going on, or the older one this widget has been leafed back to. */
    private fun shown(c: Context, id: Int, f: Widgets.Facts) = Widgets.back(c, id, f).let { if (it == 0) f.open else f.older.getOrNull(it - 1) }
    private fun folding(c: Context, id: Int, f: Widgets.Facts) = read(prefs(c).getString("fold_$id", null), shown(c, id, f)?.id)

    suspend fun fold(c: Context, id: Int, change: (Folding) -> Folding) {
        val f = Widgets.facts(c)
        prefs(c).edit().putString("fold_$id", write(change(folding(c, id, f)), shown(c, id, f)?.id)).apply()
    }

    class Row(val id: Long, val views: RemoteViews)

    private fun tap(what: Tap, arg: String = "", type: SetType? = null) = Intent().putExtra(TAP, what.name).putExtra(ARG, arg).putExtra(TYPE, type?.name)

    /** Every line of the list. An exercise is a card made of several lines, so a long one can be scrolled through. */
    fun rows(c: Context, id: Int, f: Widgets.Facts, w: Int, shortcuts: Boolean): List<Row> {
        val out = mutableListOf<Row>()
        fun row(key: String, layout: Int, fill: RemoteViews.() -> Unit) { out += Row(key.hashCode().toLong(), RemoteViews(c.packageName, layout).apply(fill)) }
        val folding = folding(c, id, f)
        val back = Widgets.back(c, id, f)
        val session = shown(c, id, f)
        if (back > 0 && session != null) row("leaf", R.layout.widget_list_leaf) {
            setTextViewText(R.id.widget_title, session.startedAt.toDate().pretty())
            setViewVisibility(R.id.widget_back, if (back < f.older.size) View.VISIBLE else View.INVISIBLE)
            setOnClickFillInIntent(R.id.widget_back, tap(Tap.OLDER))
            setOnClickFillInIntent(R.id.widget_forward, tap(Tap.NEWER))
        }
        val groups = session?.let { f.data.setsBySession[it.id] }.orEmpty().groupBy { it.exerciseId }
        if (groups.isEmpty()) row("empty", R.layout.widget_list_note) { setTextViewText(R.id.widget_value, "Nothing yet. What you say is saved right away.") }
        groups.forEach { (e, sets) ->
            val name = f.data.exerciseById[e]?.name ?: "Unknown exercise"
            val kind = f.data.exerciseById[e]?.kind ?: Kind.WEIGHT
            val open = folding.isOpen(e)
            row("head $e", R.layout.widget_list_head) {
                setTextViewText(R.id.widget_value, name)
                setContentDescription(R.id.widget_value, "$name, ${if (open) "expanded" else "minimized"}")
                setInt(R.id.widget_item, "setBackgroundResource", if (open) R.drawable.widget_card_top else R.drawable.widget_card)
                setContentDescription(R.id.widget_edit, "Edit $name")
                setOnClickFillInIntent(R.id.widget_item, tap(Tap.FOLD, e))
                setOnClickFillInIntent(R.id.widget_edit, tap(Tap.EXERCISE, "${sets.last().id}"))
            }
            if (!open) return@forEach
            var working = 0
            sets.forEachIndexed { i, s ->
                val title = if (s.warmup) "Warm-up" else "Set ${++working}"
                row("set ${s.id}", R.layout.widget_list_set) {
                    setTextViewText(R.id.widget_value, setLine(if (w >= ROOM_FOR_WORDS) title else if (s.warmup) "W" else "$working", s, kind).spanned())
                    setInt(R.id.widget_item, "setBackgroundResource", if (i == 0) R.color.widget_card else R.drawable.widget_card_next)
                    setContentDescription(R.id.widget_value, setLine(title, s, kind).text)
                    setOnClickFillInIntent(R.id.widget_value, tap(Tap.EDIT, "${s.id}"))
                    SetType.entries.forEach { t ->
                        val (area, chip) = when (t) {
                            SetType.FAILURE -> R.id.widget_failure to R.id.widget_failure_chip
                            SetType.DROP -> R.id.widget_drop to R.id.widget_drop_chip
                            SetType.MYO -> R.id.widget_myo to R.id.widget_myo_chip
                        }
                        val on = s.marks and t.bit != 0
                        setViewVisibility(area, if (w < ROOM_FOR_TYPES) View.GONE else View.VISIBLE)
                        setInt(chip, "setBackgroundResource", if (on) R.drawable.widget_chip_on else R.drawable.widget_chip_off)
                        setTextColor(chip, if (on) 0xFF10150A.toInt() else 0xFFA6B0B8.toInt())
                        setContentDescription(chip, "${t.label}, $title, ${if (on) "on" else "off"}")
                        setOnClickFillInIntent(area, tap(Tap.MARK, "${s.id}", t))
                    }
                }
            }
            row("add $e", R.layout.widget_list_add) {
                val next = next(sets)
                setTextViewText(R.id.widget_value, "Add set (${setLine("", next, kind).text})")
                setOnClickFillInIntent(R.id.widget_item, tap(Tap.ADD, "${next.id}"))
                setOnClickFillInIntent(R.id.widget_edit, tap(Tap.CHANGE, "${next.id}"))
            }
        }
        // The shortcuts are down here, so they take no room from the list.
        if (shortcuts && back == 0) f.shortcuts.filter { it.id !in groups }.forEach { e ->
            row("often ${e.id}", R.layout.widget_list_go) {
                setTextViewText(R.id.widget_value, f.data.starred(e) + (f.data.setsByExercise[e.id].orEmpty().lastOrNull()?.let { " · ${it.describe(e.kind)}" } ?: ""))
                setOnClickFillInIntent(R.id.widget_item, tap(Tap.PICK, e.id))
            }
        }
        if (back > 0 || f.older.isNotEmpty()) row("older", R.layout.widget_list_go) {
            setTextViewText(R.id.widget_value, if (back > 0) "Back to this session" else "Older sessions")
            setOnClickFillInIntent(R.id.widget_item, tap(if (back > 0) Tap.NOW else Tap.OLDER))
        }
        return out
    }

    private fun AnnotatedString.spanned() = SpannableString(text).also { t ->
        spanStyles.forEach { s ->
            if (s.item.color.isSpecified) t.setSpan(ForegroundColorSpan(s.item.color.toArgb()), s.start, s.end, 0)
            if (s.item.fontWeight != null) t.setSpan(StyleSpan(Typeface.BOLD), s.start, s.end, 0)
        }
    }

    /** The list view itself is always the same one, so Android keeps the place it was scrolled to. */
    fun draw(c: Context, manager: AppWidgetManager, id: Int, widget: SessionWidget, f: Widgets.Facts, w: Int, h: Int, toTop: Boolean) {
        val root = RemoteViews(c.packageName, if (!widget.buttons) R.layout.widget_list else R.layout.widget_list_top)
        val open = folding(c, id, f).open
        fun switch(view: Int, action: String, on: Boolean) = root.run {
            setInt(view, "setBackgroundResource", if (on) R.drawable.widget_fold_on else android.R.color.transparent)
            setTextColor(view, if (on) 0xFFF5F7F8.toInt() else 0xFFA6B0B8.toInt())
            setOnClickPendingIntent(view, PendingIntent.getBroadcast(
                c, id, Intent(action).setClass(c, widget.javaClass).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ))
        }
        switch(R.id.widget_minimize, Widgets.MINIMIZE, !open)
        switch(R.id.widget_expand, Widgets.EXPAND, open)
        if (!widget.buttons) {
            root.setTextViewText(R.id.widget_title, if (w < ROOM_FOR_WORDS) "Session" else "This session")
            root.setOnClickPendingIntent(R.id.widget_title, Widgets.home(c))
        }
        else {
            val both = w >= ROOM_FOR_BOTH
            val each = (w - FOLD_WIDTH) / (if (both) 2 else 1) - 6
            fun button(view: Int, block: WidgetBlock) = root.run { removeAllViews(view); addView(view, Widgets.tile(c, id, Tile(block, 0, 0, 1, 1), f, each, TOP_HEIGHT)) }
            button(R.id.widget_say, WidgetBlock.TALK)
            root.setViewVisibility(R.id.widget_same, if (both) View.VISIBLE else View.GONE)
            button(R.id.widget_same, WidgetBlock.SAME)
        }
        // On a low widget the list needs the room, and a mistake is more urgent than the clock.
        val room = h - (if (widget.buttons) 86 else 44) >= ROOM_FOR_BARS
        root.setViewVisibility(R.id.widget_undo, if (f.undo.isEmpty()) View.GONE else View.VISIBLE)
        if (f.undo.isNotEmpty()) {
            val told = WorkoutLog.told(f.undo) { f.data.exerciseById[it] }
            root.setTextViewText(R.id.widget_undone, "Undo $told")
            root.setOnClickPendingIntent(R.id.widget_undo, Alarms.takeBack(c, f.undo.map { it.id }))
        }
        val rest = (c.applicationContext as App).prefs.rest?.takeIf { room || f.undo.isEmpty() }
        root.setViewVisibility(R.id.widget_rest, if (rest == null) View.GONE else View.VISIBLE)
        if (rest != null) {
            root.setChronometerCountDown(R.id.widget_clock, true)
            root.setChronometer(R.id.widget_clock, SystemClock.elapsedRealtime() + rest.first - System.currentTimeMillis(), null, true)
            root.setOnClickPendingIntent(R.id.widget_rest_more, Alarms.more(c))
            root.setOnClickPendingIntent(R.id.widget_rest_skip, Alarms.skip(c))
        }
        // Android fills in what was tapped, so this one has to be mutable. It names a window no other app can open.
        root.setPendingIntentTemplate(R.id.widget_scroll, PendingIntent.getActivity(
            c, id, Intent(c, TapActivity::class.java).setData(Uri.fromParts("nexoworko", "$id", null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
        ))
        if (Build.VERSION.SDK_INT >= 31) {
            val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(VIEW_TYPES)
            rows(c, id, f, w, widget.buttons).forEach { items.addItem(it.id, it.views) }
            root.setRemoteAdapter(R.id.widget_scroll, items.build())
            if (toTop) root.setScrollPosition(R.id.widget_scroll, 0)
            manager.updateAppWidget(id, root)
        } else {
            root.setRemoteAdapter(R.id.widget_scroll, Intent(c, ListService::class.java).setData(Uri.fromParts("nexoworko", "$id", null)))
            manager.updateAppWidget(id, root)
            manager.notifyAppWidgetViewDataChanged(id, R.id.widget_scroll)
            if (toTop) manager.partiallyUpdateAppWidget(id, RemoteViews(c.packageName, root.layoutId).apply { setScrollPosition(R.id.widget_scroll, 0) })
        }
    }

    /** Hands out the same lines one by one, the way it had to be done before Android 12. */
    class Lines(private val c: Context, private val id: Int) : RemoteViewsService.RemoteViewsFactory {
        private var rows = emptyList<Row>()
        override fun onCreate() = Unit
        override fun onDestroy() = Unit
        override fun onDataSetChanged() {
            val manager = AppWidgetManager.getInstance(c)
            val buttons = manager.getAppWidgetInfo(id)?.provider?.className != ListWidget::class.java.name
            rows = runBlocking { rows(c, id, Widgets.facts(c), Widgets.width(manager, id) - 12, buttons) }
        }
        override fun getCount() = rows.size
        override fun getViewAt(at: Int): RemoteViews? = rows.getOrNull(at)?.views
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = VIEW_TYPES
        override fun getItemId(at: Int) = rows.getOrNull(at)?.id ?: at.toLong()
        override fun hasStableIds() = true
    }
}

class ListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = SessionList.Lines(applicationContext, intent.data?.schemeSpecificPart?.toIntOrNull() ?: 0)
}
