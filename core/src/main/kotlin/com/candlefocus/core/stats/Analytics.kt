package com.candlefocus.core.stats

import com.candlefocus.core.session.Session
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class RangeKind { WEEK, MONTH, YEAR, CUSTOM }

/** An inclusive range of calendar days. */
data class DateRange(val kind: RangeKind, val start: LocalDate, val end: LocalDate) {
    init { require(!end.isBefore(start)) { "end before start" } }

    val days: Long get() = end.toEpochDay() - start.toEpochDay() + 1

    operator fun contains(day: LocalDate): Boolean = !day.isBefore(start) && !day.isAfter(end)

    /** The same-length range just before this one (for "compared with last week"). */
    fun previous(): DateRange = when (kind) {
        RangeKind.WEEK -> week(start.minusWeeks(1))
        RangeKind.MONTH -> month(start.minusMonths(1))
        RangeKind.YEAR -> year(start.minusYears(1))
        RangeKind.CUSTOM -> DateRange(kind, start.minusDays(days), start.minusDays(1))
    }

    fun next(): DateRange = when (kind) {
        RangeKind.WEEK -> week(start.plusWeeks(1))
        RangeKind.MONTH -> month(start.plusMonths(1))
        RangeKind.YEAR -> year(start.plusYears(1))
        RangeKind.CUSTOM -> DateRange(kind, end.plusDays(1), end.plusDays(days))
    }

    companion object {
        /** Monday-to-Sunday week containing [day]. */
        fun week(day: LocalDate): DateRange {
            val monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return DateRange(RangeKind.WEEK, monday, monday.plusDays(6))
        }

        fun month(day: LocalDate): DateRange {
            val ym = YearMonth.from(day)
            return DateRange(RangeKind.MONTH, ym.atDay(1), ym.atEndOfMonth())
        }

        fun year(day: LocalDate): DateRange =
            DateRange(RangeKind.YEAR, LocalDate.of(day.year, 1, 1), LocalDate.of(day.year, 12, 31))

        fun custom(a: LocalDate, b: LocalDate): DateRange =
            if (b.isBefore(a)) DateRange(RangeKind.CUSTOM, b, a) else DateRange(RangeKind.CUSTOM, a, b)
    }
}

/** One bar of the main chart: a day, or a month in the year view. */
data class Bucket(val label: String, val start: LocalDate, val minutes: Double)

data class SubjectShare(val subject: String, val minutes: Double, val sessions: Int)

/** Everything the Insights screen shows for one range. */
data class Report(
    val range: DateRange,
    val totalMinutes: Double,
    val sessions: Int,
    val completed: Int,
    val avgSessionMinutes: Double,
    val longestSessionMinutes: Double,
    val interruptionsPerSession: Double,
    val averageRating: Double,
    val pointsEarned: Int,
    val buckets: List<Bucket>,
    val subjects: List<SubjectShare>,
    /** Minutes per [weekday 0=Mon..6=Sun][hour 0..23]: shows when the user focuses best. */
    val heatmap: List<List<Double>>,
    /** The hour of day with most focus, or -1 when there is no data. */
    val bestHour: Int,
    /** Total minutes in the range before, for the "+12 % vs last week" note. */
    val previousTotalMinutes: Double,
    val activeDays: Int,
) {
    val completionRate: Double get() = if (sessions == 0) 0.0 else completed.toDouble() / sessions

    /** Change against the previous range in percent, or null when there is nothing to compare. */
    val changePercent: Double?
        get() = if (previousTotalMinutes <= 0.0) null else (totalMinutes - previousTotalMinutes) / previousTotalMinutes * 100.0
}

object Analytics {
    fun report(all: List<Session>, range: DateRange, zone: ZoneId): Report {
        val inRange = all.filter { day(it.startedAt, zone) in range }
        val prevRange = range.previous()
        val prevTotal = all.filter { day(it.startedAt, zone) in prevRange }.sumOf { it.focusedMinutes }

        val total = inRange.sumOf { it.focusedMinutes }
        val heat = List(7) { DoubleArray(24) }
        for (s in inRange) {
            val t = Instant.ofEpochMilli(s.startedAt).atZone(zone)
            heat[t.dayOfWeek.value - 1][t.hour] += s.focusedMinutes
        }
        val hourTotals = DoubleArray(24) { h -> heat.sumOf { it[h] } }
        val bestHour = if (total <= 0.0) -1 else hourTotals.indices.maxBy { hourTotals[it] }

        val rated = inRange.filter { it.rating in 1..5 }
        return Report(
            range = range,
            totalMinutes = total,
            sessions = inRange.size,
            completed = inRange.count { it.completed },
            avgSessionMinutes = if (inRange.isEmpty()) 0.0 else total / inRange.size,
            longestSessionMinutes = inRange.maxOfOrNull { it.focusedMinutes } ?: 0.0,
            interruptionsPerSession = if (inRange.isEmpty()) 0.0 else inRange.sumOf { it.interruptions }.toDouble() / inRange.size,
            averageRating = if (rated.isEmpty()) 0.0 else rated.sumOf { it.rating }.toDouble() / rated.size,
            pointsEarned = inRange.sumOf { it.points },
            buckets = buckets(inRange, range, zone),
            subjects = inRange.groupBy { it.subject }
                .map { (k, v) -> SubjectShare(k, v.sumOf { it.focusedMinutes }, v.size) }
                .sortedByDescending { it.minutes },
            heatmap = heat.map { it.toList() },
            bestHour = bestHour,
            previousTotalMinutes = prevTotal,
            activeDays = inRange.map { day(it.startedAt, zone) }.toSet().size,
        )
    }

    /** Days per bar: one bar per day, except the year view (one per month) and long custom ranges. */
    private fun buckets(sessions: List<Session>, range: DateRange, zone: ZoneId): List<Bucket> {
        val byDay = sessions.groupBy { day(it.startedAt, zone) }.mapValues { (_, v) -> v.sumOf { it.focusedMinutes } }
        val monthly = range.kind == RangeKind.YEAR || range.days > 62
        if (monthly) {
            val out = ArrayList<Bucket>()
            var ym = YearMonth.from(range.start)
            val last = YearMonth.from(range.end)
            while (!ym.isAfter(last)) {
                val m = byDay.filterKeys { YearMonth.from(it) == ym && it in range }.values.sum()
                out += Bucket(ym.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, ym.atDay(1), m)
                ym = ym.plusMonths(1)
            }
            return out
        }
        val out = ArrayList<Bucket>()
        var d = range.start
        while (!d.isAfter(range.end)) {
            val label = if (range.kind == RangeKind.WEEK) d.dayOfWeek.name.take(1) else d.dayOfMonth.toString()
            out += Bucket(label, d, byDay[d] ?: 0.0)
            d = d.plusDays(1)
        }
        return out
    }

    /**
     * Days in a row, ending today (or yesterday, so the streak is not lost before today's
     * session), with at least one completed candle.
     */
    fun currentStreak(all: List<Session>, today: LocalDate, zone: ZoneId): Int {
        val days = all.filter { it.completed }.map { day(it.startedAt, zone) }.toSet()
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    fun longestStreak(all: List<Session>, zone: ZoneId): Int {
        val days = all.filter { it.completed }.map { day(it.startedAt, zone).toEpochDay() }.toSortedSet()
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in days) {
            run = if (d == prev + 1) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }

    /** Focus minutes this week, for the weekly goal ring. */
    fun minutesInWeek(all: List<Session>, today: LocalDate, zone: ZoneId): Double {
        val w = DateRange.week(today)
        return all.filter { day(it.startedAt, zone) in w }.sumOf { it.focusedMinutes }
    }

    /** Recently used tasks with their tags, newest first, without repeats (for quick picks). */
    fun recentTasks(all: List<Session>, limit: Int = 6): List<Pair<String, String>> =
        all.sortedByDescending { it.startedAt }
            .map { it.task to it.tag }
            .filter { it.first.isNotBlank() }
            .distinctBy { it.first.lowercase() }
            .take(limit)

    fun day(epochMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
}
