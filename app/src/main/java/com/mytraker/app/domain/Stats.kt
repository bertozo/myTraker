package com.mytraker.app.domain

import com.mytraker.app.data.Entry
import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.Period
import com.mytraker.app.data.Relapse
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** One habit with its whole history. All statistics are pure functions of this. */
class HabitData(
    val habit: Habit,
    entries: List<Entry>,
    relapses: List<Relapse>,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private val values: Map<Long, Int> = entries.associate { it.day to it.value }
    private val relapseTimes: List<Long> = relapses.map { it.at }.sorted()
    private val relapseDays: Set<LocalDate> = relapseTimes.mapTo(HashSet(), ::dayOf)

    private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** First tracked day. Logging an earlier day moves it back. */
    val firstDay: LocalDate = run {
        val started = dayOf(habit.startedAt)
        val logged = values.keys.minOrNull()?.let(LocalDate::ofEpochDay)
        if (logged != null && logged < started) logged else started
    }

    fun value(day: LocalDate): Int = values[day.toEpochDay()] ?: 0

    fun weekTotal(anyDay: LocalDate, weekStart: DayOfWeek): Int {
        val first = anyDay.startOfWeek(weekStart)
        return (0L..6L).sumOf { value(first.plusDays(it)) }
    }

    /** Progress counted toward the goal that is active on [day]: that day, or its whole week. */
    fun periodValue(day: LocalDate, weekStart: DayOfWeek): Int =
        if (habit.period == Period.DAY) value(day) else weekTotal(day, weekStart)

    fun progress(day: LocalDate, weekStart: DayOfWeek): Float =
        periodValue(day, weekStart).toFloat() / habit.target

    fun isDone(day: LocalDate, weekStart: DayOfWeek): Boolean = periodValue(day, weekStart) >= habit.target

    /**
     * Heatmap strength of a single day, 0..1, or null when the day is not tracked (before the
     * start or in the future). Weekly goals are spread evenly: a seventh of the goal is full.
     */
    fun intensity(day: LocalDate, today: LocalDate): Float? = when {
        day < firstDay || day > today -> null
        habit.type == HabitType.QUIT -> if (day in relapseDays) 0f else 1f
        habit.period == Period.DAY -> (value(day).toFloat() / habit.target).coerceAtMost(1f)
        else -> (value(day) * 7f / habit.target).coerceAtMost(1f)
    }

    /**
     * Average goal completion between two dates, 0..1, or null if nothing was tracked then.
     * A period still running (today, this week) or cut short by the start date counts only once
     * it is complete, so an unfinished day does not pull the number down. If there is nothing
     * else to average, it is used as it stands.
     */
    fun completion(from: LocalDate, to: LocalDate, today: LocalDate, weekStart: DayOfWeek): Float? {
        val first = maxOf(from, firstDay)
        val last = minOf(to, today)
        if (first > last) return null
        if (habit.type == HabitType.QUIT) {
            return days(first, last).map { if (it in relapseDays) 0f else 1f }.average().toFloat()
        }
        val weekly = habit.period == Period.WEEK
        val periods = if (weekly) {
            generateSequence(first.startOfWeek(weekStart)) { it.plusWeeks(1) }.takeWhile { it <= last }.toList()
        } else {
            days(first, last).toList()
        }
        val scored = periods.map { start ->
            val end = if (weekly) start.plusDays(6) else start
            val partial = end >= today || start < firstDay
            partial to progress(start, weekStart).coerceAtMost(1f)
        }
        val counted = scored.filter { (partial, p) -> !partial || p >= 1f }.ifEmpty { scored }
        return counted.map { it.second }.average().toFloat()
    }

    /** Periods in a row with the goal met. The running period adds to it but never breaks it. */
    fun streak(today: LocalDate, weekStart: DayOfWeek): Int {
        var p = periodStart(today, weekStart)
        if (!isDone(p, weekStart)) p = previous(p)
        var n = 0
        while (isDone(p, weekStart)) { n++; p = previous(p) }
        return n
    }

    fun bestStreak(today: LocalDate, weekStart: DayOfWeek): Int {
        var p = periodStart(firstDay, weekStart)
        var best = 0
        var run = 0
        while (p <= today) {
            run = if (isDone(p, weekStart)) run + 1 else 0
            best = maxOf(best, run)
            p = if (habit.period == Period.DAY) p.plusDays(1) else p.plusWeeks(1)
        }
        return best
    }

    private fun periodStart(d: LocalDate, weekStart: DayOfWeek) =
        if (habit.period == Period.DAY) d else d.startOfWeek(weekStart)

    private fun previous(d: LocalDate) = if (habit.period == Period.DAY) d.minusDays(1) else d.minusWeeks(1)

    val total: Long get() = values.values.sumOf { it.toLong() }
    val activeDays: Int get() = values.values.count { it > 0 }
    val relapseCount: Int get() = relapseTimes.size

    // --- Quitting ---

    val cleanSince: Long get() = maxOf(habit.startedAt, relapseTimes.lastOrNull() ?: Long.MIN_VALUE)

    fun cleanMillis(now: Long): Long = (now - cleanSince).coerceAtLeast(0)

    fun longestCleanMillis(now: Long): Long {
        val marks = listOf(habit.startedAt) + relapseTimes.filter { it > habit.startedAt } + now
        return marks.zipWithNext { a, b -> b - a }.max().coerceAtLeast(0)
    }

    /** How far along to the next milestone, and the milestone in days. */
    fun milestone(now: Long): Pair<Float, Int> {
        val days = cleanMillis(now) / DAY_MS.toFloat()
        val next = MILESTONES.firstOrNull { it > days } ?: ((days / 365).toInt() + 1) * 365
        return days / next to next
    }

    companion object {
        const val DAY_MS = 86_400_000L
        val MILESTONES = listOf(1, 3, 7, 14, 30, 60, 90, 180, 365)
    }
}

fun LocalDate.startOfWeek(weekStart: DayOfWeek): LocalDate = with(TemporalAdjusters.previousOrSame(weekStart))

fun days(from: LocalDate, to: LocalDate): Sequence<LocalDate> =
    generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }
