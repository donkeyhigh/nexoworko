package com.nexoworko.app.calendar

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * A calendar of the app's own among the calendars on the phone. Only that one is ever written to, and turning the sync
 * off removes it with everything in it. It belongs to no account, so nothing is uploaded.
 */
class PhoneCalendar(private val context: Context) {
    private val resolver = context.contentResolver

    val allowed: Boolean get() = PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** Android only lets a local calendar be made and removed by whoever calls itself its sync adapter. */
    private fun own(uri: Uri): Uri = uri.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, context.packageName).appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build()

    private fun find(): Long? = resolver.query(
        Calendars.CONTENT_URI, arrayOf(Calendars._ID), "${Calendars.ACCOUNT_NAME} = ? AND ${Calendars.ACCOUNT_TYPE} = ?",
        arrayOf(context.packageName, CalendarContract.ACCOUNT_TYPE_LOCAL), null,
    )?.use { if (it.moveToFirst()) it.getLong(0) else null }

    private fun create(): Long = ContentUris.parseId(
        resolver.insert(own(Calendars.CONTENT_URI), ContentValues().apply {
            put(Calendars.ACCOUNT_NAME, context.packageName)
            put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(Calendars.OWNER_ACCOUNT, context.packageName)
            put(Calendars.NAME, "nexoworko")
            put(Calendars.CALENDAR_DISPLAY_NAME, "nexoworko")
            put(Calendars.CALENDAR_COLOR, 0xFF6E9A00.toInt())
            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
            put(Calendars.CALENDAR_TIME_ZONE, ZoneId.systemDefault().id)
            put(Calendars.VISIBLE, 1)
            put(Calendars.SYNC_EVENTS, 1)
        })!!,
    )

    /** Replaces everything in the app's calendar with [entries]. */
    fun write(entries: List<Entry>) {
        val calendar = find() ?: create()
        val events = own(Events.CONTENT_URI)
        val work = arrayListOf(ContentProviderOperation.newDelete(events).withSelection("${Events.CALENDAR_ID} = ?", arrayOf("$calendar")).build())
        entries.mapTo(work) { ContentProviderOperation.newInsert(events).withValues(values(it, calendar)).build() }
        work.chunked(200).forEach { resolver.applyBatch(CalendarContract.AUTHORITY, ArrayList(it)) }
    }

    fun remove() { find()?.let { resolver.delete(own(ContentUris.withAppendedId(Calendars.CONTENT_URI, it)), null, null) } }

    private fun values(e: Entry, calendar: Long) = ContentValues().apply {
        val zone = if (e.minute == null) ZoneOffset.UTC else ZoneId.systemDefault()
        val start = e.date.atStartOfDay().plusMinutes((e.minute ?: 0).toLong()).atZone(zone)
        put(Events.CALENDAR_ID, calendar)
        put(Events.TITLE, e.title)
        put(Events.DESCRIPTION, e.text)
        put(Events.DTSTART, start.toInstant().toEpochMilli())
        put(Events.EVENT_TIMEZONE, if (e.minute == null) "UTC" else ZoneId.systemDefault().id)
        put(Events.ALL_DAY, if (e.minute == null) 1 else 0)
        // It says what to do, not that the time is taken.
        put(Events.AVAILABILITY, Events.AVAILABILITY_FREE)
        if (e.weekly) {
            put(Events.RRULE, rule(e))
            put(Events.DURATION, if (e.minute == null) "P1D" else "PT${e.minutes}M")
        } else {
            put(Events.DTEND, (if (e.minute == null) start.plusDays(1) else start.plusMinutes(e.minutes.toLong())).toInstant().toEpochMilli())
        }
    }

    companion object {
        val PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        private val day = DateTimeFormatter.BASIC_ISO_DATE

        internal fun rule(e: Entry, zone: ZoneId = ZoneId.systemDefault()): String {
            val until: LocalDate = e.until ?: return "FREQ=WEEKLY"
            // The end must be written the same way as the start: a date for whole days, otherwise a moment in UTC.
            return "FREQ=WEEKLY;UNTIL=" + if (e.minute == null) until.format(day)
            else until.atTime(23, 59, 59).atZone(zone).withZoneSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
        }
    }
}
