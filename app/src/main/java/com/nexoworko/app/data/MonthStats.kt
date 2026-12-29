package com.nexoworko.app.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** What stood out in one month of the calendar, good and bad. */
class MonthStats(
    /** All workouts there have ever been. */
    val total: Int,
    val workouts: Int,
    /** Averages for one week of this month. */
    val weekly: Double, val weeklySets: Double, val weeklyVolume: Double,
    val records: List<Record>,
    /** The exercises done in most workouts, with the number. */
    val often: List<Pair<String, Int>>,
    /** Used to be done regularly and hardly was: workouts now, and in the two months before. */
    val rare: List<Triple<String, Int, Int>>,
    /** The best this month is clearly below the best of the three months before. */
    val weaker: List<Triple<String, SetEntry, SetEntry>>,
) {
    companion object {
        /** Lows need a history, or everything new would look bad. */
        private const val ENOUGH = 6

        /** [sets] must be oldest first. */
        fun of(month: YearMonth, sets: List<SetEntry>, exercises: Map<String, Exercise>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): MonthStats? {
            val real = sets.filter { !it.warmup && it.exerciseId in exercises }
            if (real.isEmpty()) return null
            val from = month.atDay(1)
            val until = month.plusMonths(1).atDay(1)
            fun between(a: LocalDate, b: LocalDate) = real.filter { it.createdAt.toDate(zone).let { d -> d >= a && d < b } }
            val now = between(from, until)
            fun workouts(l: List<SetEntry>) = l.groupBy { it.exerciseId }.mapValues { (_, s) -> s.distinctBy { it.sessionId }.size }
            val total = real.distinctBy { it.sessionId }.size
            // Days before the first set ever and after today are not there to be trained.
            val first = maxOf(from, real.first().createdAt.toDate(zone))
            val days = ChronoUnit.DAYS.between(first, minOf(until, today.plusDays(1))).coerceAtLeast(7) / 7.0
            val here = workouts(now)
            val earlier = workouts(between(from.minusMonths(2), from))
            val before = between(from.minusMonths(3), from).groupBy { it.exerciseId }
            val told = total >= ENOUGH && now.isNotEmpty() && ChronoUnit.DAYS.between(from, today) >= 14
            return MonthStats(
                total, now.distinctBy { it.sessionId }.size, now.distinctBy { it.sessionId }.size / days, now.size / days,
                now.sumOf { it.weightKg * it.reps * exercises.getValue(it.exerciseId).loadFactor } / days,
                Stats.allRecords(real) { exercises[it]?.kind }.filter { it.set.createdAt.toDate(zone).let { d -> d >= from && d < until } }.asReversed(),
                here.toList().sortedByDescending { it.second }.take(3),
                if (!told) emptyList() else earlier.filter { (id, n) -> n >= 3 && (here[id] ?: 0) * 4 <= n }.map { (id, n) -> Triple(id, here[id] ?: 0, n) }.sortedWith(compareBy({ it.second }, { -it.third })).take(3),
                if (!told) emptyList() else now.groupBy { it.exerciseId }.mapNotNull { (id, l) ->
                    val old = before[id]?.takeIf { b -> b.distinctBy { it.sessionId }.size >= 2 } ?: return@mapNotNull null
                    val kind = exercises.getValue(id).kind
                    val a = l.maxBy { score(it, kind) }
                    val b = old.maxBy { score(it, kind) }
                    if (score(a, kind) < score(b, kind) * 0.95) Triple(id, a, b) else null
                }.sortedBy { (id, a, b) -> exercises.getValue(id).kind.let { score(a, it) / score(b, it) } }.take(3),
            )
        }

        /** One number that says how good a set was. */
        private fun score(s: SetEntry, kind: Kind): Double = when (kind) {
            Kind.CARDIO -> if (s.distanceKm > 0) s.distanceKm * 1000 else s.seconds / 60.0
            Kind.TIMED -> s.seconds.toDouble()
            // With more than twelve reps the estimate is rough, but it is the same for both.
            else -> if (s.weightKg > 0) s.weightKg * (1 + s.reps / 30.0) else s.reps / 100.0
        }
    }
}
