package com.nexoworko.app.voice

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** When something was done, if that was said: "yesterday", "two hours ago", "on Monday at 6 pm", "i går klokka 18". */
object SaidTime {
    /** [vague] means that only the day was said, so the time of day is a guess. */
    data class At(val time: Long, val vague: Boolean = false)

    /** [text] is what is left when the words about time are taken out. */
    data class Split(val text: String, val at: At)

    // Own borders, because the usual ones do not know Norwegian letters everywhere.
    private fun rx(s: String) = Regex("(?<![\\p{L}\\d])(?:$s)(?![\\p{L}\\d])")

    private val COUNTS = mapOf(
        "a couple of" to 2, "couple of" to 2, "a few" to 3, "et par" to 2, "noen" to 3, "a" to 1, "an" to 1,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "en" to 1, "ett" to 1, "et" to 1, "to" to 2, "tre" to 3, "fire" to 4, "fem" to 5, "seks" to 6, "sju" to 7, "syv" to 7, "åtte" to 8, "ni" to 9, "ti" to 10, "elleve" to 11, "tolv" to 12,
    )
    private val N = "(\\d{1,3}|" + COUNTS.keys.sortedByDescending { it.length }.joinToString("|") + ")"
    private fun count(s: String) = s.toIntOrNull() ?: COUNTS[s] ?: 1

    /** Questions, comparisons and other things that are about time in another way. */
    private val OTHER = rx("same|samme|as|som|than|what|whats|how|when|have i|did i|hva|hvor|når|har jeg|goal|goals|mål|målet|fast|fasted|fasting|faste|fasten|fastet|weigh|veier|hurts?|vondt|rest|pause|plan|coach")

    private val HALF_HOUR = rx("(?:for )?(?:about |ca\\.? |omtrent )?(?:half an hour|en halvtime|en halv time) (?:ago|siden)")
    private val AGO = rx("(?:for )?(?:about |around |ca\\.? |omtrent )?$N (minutes?|mins?|minutter|minutt|hours?|timer|time|days?|dager|dag|weeks?|uker|uke) (?:ago|siden)")

    private val DAYS = listOf(
        rx("(?:the )?day before yesterday|i forgårs|forgårs") to 2L,
        rx("yesterday|last(?= night)|i går|igår") to 1L,
        rx("earlier today|today|this(?= (?:morning|afternoon|evening))|tidligere i dag|i dag") to 0L,
    )
    private val WEEKDAYS = listOf("monday|mandag", "tuesday|tirsdag", "wednesday|onsdag", "thursday|torsdag", "friday|fredag", "saturday|lørdag", "sunday|søndag")
        .mapIndexed { i, s -> rx("(?:(?:on|last|this|på|sist|forrige|nå) )*(?:$s)") to DayOfWeek.of(i + 1) }

    private enum class Part(val hour: Int, val late: Boolean) { MORNING(8, false), NOON(11, false), AFTERNOON(15, true), EVENING(19, true) }
    private val PARTS = listOf(
        rx("(?:in the |i )?morning|i morges|morges|i dag tidlig|tidlig") to Part.MORNING,
        rx("i formiddag|formiddag") to Part.NOON,
        rx("(?:in the )?afternoon|i ettermiddag|ettermiddag") to Part.AFTERNOON,
        rx("(?:in the )?evening|tonight|(?:at )?night|i kveld|kveld") to Part.EVENING,
    )

    private val AMPM = rx("(?:(?:at|around|about) )*$N(?:[:.](\\d{2}))? ?(am|pm|a\\.m|p\\.m)\\.?")
    private val CLOCK = rx("(?:(?:at|around|about|rundt) )*(?:kl\\.?|klokka|klokken) ?$N(?:[:.](\\d{2}))?|(?:at|around) (\\d{1,2}):(\\d{2})|(?:(?:at|around|about) )*$N o ?'?clock")
    /** "Yesterday at 18", but not "yesterday at 80 for 8" or "at 20 kilos". */
    private val BARE = Regex("^\\s*at (\\d{1,2})(?![\\p{L}\\d.,:])(?!\\s*(?:kg|kgs|kilos?|kilograms?|lbs?|pounds?|for|x|times|reps?|sets?|\\d|km|min|sec))")

    fun split(text: String, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Split? {
        var s = text.lowercase().replace("’", "'").replace(Regex("\\s+"), " ").trim()
        if (OTHER.containsMatchIn(s)) return null
        fun cut(m: MatchResult) { s = s.removeRange(m.range).let { it.substring(0, m.range.first) + " " + it.substring(m.range.first) } }

        HALF_HOUR.find(s)?.let { cut(it); return Split(s.trim(), At(now - 30 * MINUTE)) }
        val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var date: LocalDate? = null
        var after = -1
        AGO.find(s)?.let { m ->
            val n = count(m.groupValues[1])
            val unit = m.groupValues[2]
            cut(m)
            when {
                unit.startsWith("min") -> return Split(s.trim(), At(now - n * MINUTE))
                unit.startsWith("h") || unit.startsWith("t") -> return Split(s.trim(), At(now - n * 60 * MINUTE))
                else -> { after = m.range.first; date = today.minusDays(n * if (unit.startsWith("w") || unit.startsWith("u")) 7L else 1L) }
            }
        }
        if (date == null) DAYS.firstNotNullOfOrNull { (r, back) -> r.find(s)?.let { it to back } }?.let { (m, back) -> cut(m); after = m.range.first; date = today.minusDays(back) }
        if (date == null) WEEKDAYS.firstNotNullOfOrNull { (r, d) -> r.find(s)?.let { it to d } }?.let { (m, d) -> cut(m); after = m.range.first; date = today.with(TemporalAdjusters.previous(d)) }
        val part = PARTS.firstNotNullOfOrNull { (r, p) -> r.find(s)?.let { it to p } }?.let { (m, p) -> cut(m); p }

        var hour = -1
        var minute = 0
        var sure = false
        AMPM.find(s)?.takeIf { count(it.groupValues[1]) in 1..12 }?.let { m ->
            hour = count(m.groupValues[1]) % 12 + if (m.groupValues[3].startsWith("p")) 12 else 0
            minute = m.groupValues[2].toIntOrNull() ?: 0
            sure = true
            cut(m)
        }
        if (hour < 0) CLOCK.find(s)?.let { m ->
            val g = m.groupValues
            val said = g[1].ifEmpty { g[3] }.ifEmpty { g[5] }
            hour = count(said)
            minute = g[2].ifEmpty { g[4] }.toIntOrNull() ?: 0
            sure = said.startsWith("0")
            cut(m)
        }
        if (hour < 0 && after >= 0) BARE.find(s.substring(after))?.let { m ->
            hour = m.groupValues[1].toInt()
            s = s.substring(0, after) + " " + s.substring(after + m.range.last + 1)
        }
        if (hour > 23 || minute > 59) return null
        if (date == null && part == null && hour < 0) return null

        fun at(d: LocalDate, h: Int) = d.atTime(h, minute).atZone(zone).toInstant().toEpochMilli()
        val day = date ?: today
        if (hour < 0) {
            if (part == null && day == today) return Split(s.trim(), At(now))
            return Split(s.trim(), At(minOf(at(day, part?.hour ?: 17), now), vague = part == null))
        }
        // Six without more is six in the evening, unless that is still to come.
        val late = hour + 12
        if (!sure && hour in 1..11 && (part?.late == true || part == null && hour <= 7 && at(day, late) <= now)) hour = late
        val time = at(day, hour)
        return Split(s.trim(), At(if (time <= now) time else if (date == null) at(day.minusDays(1), hour) else now))
    }

    private const val MINUTE = 60_000L
}
