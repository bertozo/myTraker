package com.mytraker.app.domain

import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.Period
import java.util.Locale

fun formatNumber(n: Number): String = String.format(Locale.ENGLISH, "%,d", n.toLong())

fun formatMinutes(min: Long): String {
    val h = min / 60
    val m = min % 60
    return when {
        h == 0L -> "$m min"
        m == 0L -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

fun Habit.formatValue(v: Number): String =
    if (type == HabitType.DURATION) formatMinutes(v.toLong()) else formatNumber(v)

/** "6 / 8 cups", "35 / 30 min", "1h 7m / 1h 30m" */
fun Habit.progressText(v: Int): String = when {
    type != HabitType.DURATION -> "${formatNumber(v)} / ${formatNumber(target)} $goalUnit"
    v < 60 && target < 60 -> "$v / $target min"
    else -> "${formatMinutes(v.toLong())} / ${formatMinutes(target.toLong())}"
}

private val Habit.goalUnit get() = if (target == 1 && unit == "times") "time" else unit

fun Habit.goalText(): String = when {
    type == HabitType.QUIT -> "Time since quitting"
    type == HabitType.DURATION -> "${formatMinutes(target.toLong())} per ${period.word}"
    target == 1 && period == Period.DAY -> "Every day"
    else -> "${formatNumber(target)} $goalUnit per ${period.word}"
}

val Period.word get() = if (this == Period.DAY) "day" else "week"

fun formatElapsed(ms: Long, seconds: Boolean = true): String {
    val s = ms / 1000
    val d = s / 86400
    val h = s / 3600 % 24
    val m = s / 60 % 60
    return buildList {
        if (d > 0) add("${d}d")
        if (d > 0 || h > 0) add("${h}h")
        add("${m}min")
        if (seconds) add("${s % 60}s")
    }.joinToString(" ")
}
