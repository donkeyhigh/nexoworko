package com.nexoworko.app.widget

import com.nexoworko.app.widget.Widgets.textSize
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import com.nexoworko.app.App
import com.nexoworko.app.R
import com.nexoworko.app.data.Fasting
import com.nexoworko.app.data.Kind
import com.nexoworko.app.data.SetType
import com.nexoworko.app.data.WorkoutLog
import com.nexoworko.app.data.describe
import com.nexoworko.app.data.toDate
import com.nexoworko.app.notify.Alarms
import com.nexoworko.app.ui.Fit
import com.nexoworko.app.ui.FitCell
import com.nexoworko.app.ui.Fits
import com.nexoworko.app.ui.Folding
import com.nexoworko.app.ui.Names
import com.nexoworko.app.ui.next
import com.nexoworko.app.ui.pretty
import com.nexoworko.app.ui.setLine
import kotlinx.coroutines.runBlocking

/** The session list of the start screen as a widget. With [buttons] it has shortcuts at the end. */
abstract class SessionWidget(val buttons: Boolean = false) : GymWidget(emptyList())
class ListWidget : SessionWidget()
class ListQuickWidget : SessionWidget(buttons = true)
/** "List + Log what is done" from before it became one with [ListQuickWidget]. It can no longer be added, but those on a home screen live on. */
class ListDoneWidget : SessionWidget(buttons = true)

object SessionList {
    /** What a tap in the list does. */
    enum class Tap { FOLD, MARK, REMOVE, ADD, EDIT, CHANGE, EXERCISE, PICK, OLDER, NEWER, NOW }

    const val TAP = "tap"
    const val ARG = "arg"
    const val TYPE = "type"

    private const val VIEW_TYPES = 6
    /** Below this only the numbers fit, without the set types beside them. */
    private const val ROOM_FOR_TYPES = 215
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
            textSize(c, R.id.widget_title, 17)
            setViewVisibility(R.id.widget_back, if (back < f.older.size) View.VISIBLE else View.INVISIBLE)
            setOnClickFillInIntent(R.id.widget_back, tap(Tap.OLDER))
            setOnClickFillInIntent(R.id.widget_forward, tap(Tap.NEWER))
        }
        val groups = session?.let { f.data.setsBySession[it.id] }.orEmpty().groupBy { it.exerciseId }
        if (groups.isEmpty()) row("empty", R.layout.widget_list_note) {
            setTextViewText(R.id.widget_value, "Nothing yet. What you say is saved right away.")
            textSize(c, R.id.widget_value, 16)
        }
        groups.forEach { (e, sets) ->
            val name = f.data.exerciseById[e]?.name ?: "Unknown exercise"
            val kind = f.data.exerciseById[e]?.kind ?: Kind.WEIGHT
            val open = folding.isOpen(e)
            row("head $e", R.layout.widget_list_head) {
                setTextViewText(R.id.widget_value, name)
                textSize(c, R.id.widget_value, 20)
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
                    val room = w - 2 - 42 - 8 - if (w < ROOM_FOR_TYPES) 0 else 122
                    val px = room * c.resources.displayMetrics.density
                    val big = 16 * Widgets.textPx(c)
                    // On one line, or with a line for each number, but never broken inside one.
                    val short = if (s.warmup) "W" else "$working"
                    val line = listOf(title, short).map { setLine(it, s, kind) }.firstOrNull { width(it.text, big) <= px } ?: setLine(short, s, kind, "\n")
                    setTextViewText(R.id.widget_value, line.spanned())
                    setTextViewTextSize(R.id.widget_value, TypedValue.COMPLEX_UNIT_PX, Fits.size(line.text, px, big, ::width))
                    setContentDescription(R.id.widget_remove, "Remove $title")
                    setOnClickFillInIntent(R.id.widget_remove, tap(Tap.REMOVE, "${s.id}"))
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
                        // The three grow only as far as their boxes.
                        c.resources.displayMetrics.let { m -> setTextViewTextSize(chip, TypedValue.COMPLEX_UNIT_PX, 13 * minOf(m.density * 1.04f, m.density * c.resources.configuration.fontScale)) }
                        setInt(chip, "setBackgroundResource", if (on) R.drawable.widget_chip_on else R.drawable.widget_chip_off)
                        setTextColor(chip, if (on) 0xFF10150A.toInt() else 0xFFA6B0B8.toInt())
                        setContentDescription(chip, "${t.label}, $title, ${if (on) "on" else "off"}")
                        setOnClickFillInIntent(area, tap(Tap.MARK, "${s.id}", t))
                    }
                }
            }
            row("add $e", R.layout.widget_list_add) {
                val next = next(sets)
                val numbers = setLine("", next, kind).text
                setTextViewText(R.id.widget_value, numbers)
                textSize(c, R.id.widget_add_text, 14)
                textSize(c, R.id.widget_again_text, 14)
                // The numbers may take two lines, but none of them is ever split.
                setTextViewTextSize(R.id.widget_value, TypedValue.COMPLEX_UNIT_PX, Fits.size(numbers, ((w - 28) / 2 - 13) * c.resources.displayMetrics.density, 14 * Widgets.textPx(c), ::width))
                setContentDescription(R.id.widget_add, "${Names.ADD}, $name")
                setContentDescription(R.id.widget_again, "${Names.SAME}, $name, $numbers")
                setOnClickFillInIntent(R.id.widget_add, tap(Tap.CHANGE, "${next.id}"))
                setOnClickFillInIntent(R.id.widget_again, tap(Tap.ADD, "${next.id}"))
            }
        }
        // The shortcuts are down here, so they take no room from the list.
        if (shortcuts && back == 0) f.shortcuts.filter { it.id !in groups }.forEach { e ->
            row("often ${e.id}", R.layout.widget_list_go) {
                setTextViewText(R.id.widget_value, f.data.starred(e) + (f.data.setsByExercise[e.id].orEmpty().lastOrNull()?.let { " · ${it.describe(e.kind)}" } ?: ""))
                textSize(c, R.id.widget_value, 16)
                setOnClickFillInIntent(R.id.widget_item, tap(Tap.PICK, e.id))
            }
        }
        if (back > 0 || f.older.isNotEmpty()) row("older", R.layout.widget_list_go) {
            setTextViewText(R.id.widget_value, if (back > 0) "Back to this session" else "Older sessions")
            textSize(c, R.id.widget_value, 16)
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

    private val paint by lazy { Paint().apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) } }
    /** How wide a text is, with a little to spare, as launchers may draw it a hair wider. */
    private fun width(text: String, size: Float): Float = synchronized(this) { paint.textSize = size; paint.measureText(text) * 1.04f }

    /** Large text gets taller buttons where the widget has the height for it. The layout itself has 108. */
    private fun topHeight(c: Context, h: Int): Int =
        if (Build.VERSION.SDK_INT < 31) 108 else if (h < 200) 84 else if (h < 300) 108 else (108 * c.resources.configuration.fontScale.coerceIn(1f, 1.35f)).toInt()

    /** The buttons of the start screen. The numbers for the room in them follow the layout. */
    private fun top(c: Context, root: RemoteViews, id: Int, widget: SessionWidget, f: Widgets.Facts, w: Int, h: Int) = root.run {
        val m = c.resources.displayMetrics
        val height = topHeight(c, h)
        if (Build.VERSION.SDK_INT >= 31) setViewLayoutHeight(R.id.widget_top, height.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        setInt(R.id.widget_top, "setLayoutDirection", if (Widgets.logLeft(c)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)
        val (speak, sounds) = (c.applicationContext as App).prefs.settings.value.let { it.speak to it.sounds }
        val listed = shown(c, id, f)?.let { f.data.setsBySession[it.id] }.orEmpty().map { it.exerciseId }.toSet()
        val anyOpen = folding(c, id, f).anyOpen(listed)
        val fast = f.data.fast
        val now = System.currentTimeMillis()
        // The digits are as wide as each other, so the words fit the whole day.
        val fastWords = if (fast == null) Names.FAST else "${Fasting.dayPart(fast, now)}00:00 ${Names.FAST}"
        val inner = (w - 8) * 0.68f - 4
        val left = (inner * 0.53f - 14) * m.density
        val right = (inner * 0.47f - 14) * m.density
        val (size, fits) = Fits.together(
            listOf(FitCell(fastWords, left, fast == null), FitCell(Names.SETTINGS, right), FitCell(Names.fold(anyOpen), left)),
            ((height - 12) / 2f - 8) * m.density, 14 * Widgets.textPx(c), 6 * m.density, ::width,
        )
        fun key(fit: Fit, room: Float, box: Int, icon: Int, text: Int) {
            setViewVisibility(icon, if (fit.icon) View.VISIBLE else View.GONE)
            setTextViewText(text, fit.text)
            setInt(text, "setMaxLines", fit.lines.size)
            // Android picks the size that fills the view, so the view is made as wide as the words.
            val side = ((room + 8 * m.density - fit.lines.maxOf { width(it, size) } - (if (fit.icon) 20 * m.density else 0f)) / 2).toInt().coerceAtLeast(0)
            setViewPadding(box, side, 0, side, 0)
        }
        key(fits[0], left, R.id.widget_fast_in, R.id.widget_fast_icon, R.id.widget_fast_text)
        key(fits[1], right, R.id.widget_settings_in, R.id.widget_settings_icon, R.id.widget_settings_text)
        key(fits[2], left, R.id.widget_fold_in, R.id.widget_fold_icon, R.id.widget_fold_text)
        // These two share the room of one button, so they have a size of their own.
        val half = (inner * 0.235f - 10) * m.density
        val (small, mutes) = Fits.together(listOf(FitCell(Names.MUTE_VOICE, half, false), FitCell(Names.MUTE_ALL, half, false)), ((height - 12) / 2f - 8) * m.density, 13 * Widgets.textPx(c), 6 * m.density, ::width)
        listOf(R.id.widget_mute_text to speak, R.id.widget_silence_text to sounds).forEachIndexed { i, (text, on) ->
            setTextViewText(text, mutes[i].text)
            setInt(text, "setMaxLines", mutes[i].lines.size)
            val side = ((half + 4 * m.density - mutes[i].lines.maxOf { width(it, small) }) / 2).toInt().coerceAtLeast(0)
            setViewPadding(text, side, 0, side, 0)
            setTextColor(text, if (on) 0xFFF5F7F8.toInt() else 0xFFC8FF3E.toInt())
        }
        setViewVisibility(R.id.widget_fast_text, if (fast == null) View.VISIBLE else View.GONE)
        listOf(R.id.widget_fast_time, R.id.widget_fast_words).forEach { setViewVisibility(it, if (fast == null) View.GONE else View.VISIBLE) }
        if (fast != null) {
            fun clock(view: Int, format: String) {
                setString(view, "setTimeZone", Fasting.zone(fast))
                setCharSequence(view, "setFormat12Hour", format)
                setCharSequence(view, "setFormat24Hour", format)
            }
            setInt(R.id.widget_fast_time, "setMaxLines", fits[0].lines.size)
            clock(R.id.widget_fast_time, Fasting.dayPart(fast, now).let { if (it.isEmpty()) "" else "'$it'" } + "HH:mm" + (if (fits[0].lines.size > 1) "'\n" else "' ") + "${Names.FAST}'")
            val days = Fasting.days(fast, now)
            clock(R.id.widget_fast_words, "'${Names.FAST}, " + (if (days == 0L) "" else "$days day${if (days == 1L) "" else "s"} ") + "'H' hours 'm' minutes'")
        }
        setImageViewResource(R.id.widget_fold_icon, if (anyOpen) R.drawable.ic_widget_minimize else R.drawable.ic_widget_maximize)
        setContentDescription(R.id.widget_mute_text, "Mute the voice, ${if (speak) "off" else "on"}")
        setContentDescription(R.id.widget_silence_text, "Mute the voice and all sounds, ${if (sounds) "off" else "on"}")
        fun act(view: Int, action: String) = setOnClickPendingIntent(view, PendingIntent.getBroadcast(
            c, id, Intent(action).setClass(c, widget.javaClass).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ))
        setOnClickPendingIntent(R.id.widget_say, Widgets.say(c))
        setOnClickPendingIntent(R.id.widget_top_fast, Widgets.askFast(c))
        setOnClickPendingIntent(R.id.widget_top_settings, Widgets.settings(c))
        act(R.id.widget_top_fold, if (anyOpen) Widgets.MINIMIZE else Widgets.EXPAND)
        act(R.id.widget_top_mute, if (speak) Widgets.MUTE else Widgets.UNMUTE)
        act(R.id.widget_top_silence, if (sounds) Widgets.SILENCE else Widgets.SOUND)
    }

    /** The list view itself is always the same one, so Android keeps the place it was scrolled to. */
    fun draw(c: Context, manager: AppWidgetManager, id: Int, widget: SessionWidget, f: Widgets.Facts, w: Int, h: Int, toTop: Boolean) {
        val root = RemoteViews(c.packageName, R.layout.widget_list)
        top(c, root, id, widget, f, w, h)
        // On a low widget the list needs the room, and a mistake is more urgent than the clock.
        val room = h - topHeight(c, h) >= ROOM_FOR_BARS
        val gone = f.removed
        root.setViewVisibility(R.id.widget_undo, if (f.undo.isEmpty() && gone == null) View.GONE else View.VISIBLE)
        if (gone != null) {
            root.setTextViewText(R.id.widget_undone, "Put back ${WorkoutLog.told(gone.sets) { f.data.exerciseById[it] }}")
            root.setOnClickPendingIntent(R.id.widget_undo, Alarms.putBack(c))
        }
        if (f.undo.isNotEmpty()) {
            val told = WorkoutLog.told(f.undo) { f.data.exerciseById[it] }
            root.setTextViewText(R.id.widget_undone, "Undo $told")
            root.setOnClickPendingIntent(R.id.widget_undo, Alarms.takeBack(c, f.undo.map { it.id }))
        }
        val rest = (c.applicationContext as App).prefs.rest?.takeIf { room || f.undo.isEmpty() && gone == null }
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
