package com.mytraker.app.ui

import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.HabitType.COUNT
import com.mytraker.app.data.HabitType.DURATION
import com.mytraker.app.data.HabitType.QUIT
import com.mytraker.app.data.Period
import com.mytraker.app.data.Period.DAY
import com.mytraker.app.data.Period.WEEK

class Suggestion(
    val name: String, private val color: Int, private val type: HabitType = COUNT, private val target: Int = 1,
    private val unit: String = "times", private val step: Int = 1, private val period: Period = DAY,
) {
    val argb get() = Palette[color]
    fun habit(now: Long) = Habit(
        name = name, type = type, color = argb, target = target, unit = unit, step = step, period = period, startedAt = now,
    )
}

val SuggestionGroups: List<Pair<String, List<Suggestion>>> = listOf(
    "Exercise" to listOf(
        Suggestion("Work out", 5, target = 3, period = WEEK),
        Suggestion("Run", 8, target = 15, unit = "km", period = WEEK),
        Suggestion("Walk", 2, DURATION, 30, step = 10),
        Suggestion("Stretch", 7, DURATION, 10, step = 5),
        Suggestion("Yoga", 4, DURATION, 60, step = 20, period = WEEK),
    ),
    "Health" to listOf(
        Suggestion("Drink water", 0, target = 8, unit = "cups"),
        Suggestion("Wake up early", 3),
        Suggestion("Sleep early", 7),
        Suggestion("Eat fruit", 2, target = 2, unit = "servings"),
        Suggestion("Cook at home", 1, target = 4, period = WEEK),
        Suggestion("Take vitamins", 4),
    ),
    "Mind" to listOf(
        Suggestion("Read", 5, target = 20, unit = "pages", step = 5),
        Suggestion("Study", 8, DURATION, 60, step = 15),
        Suggestion("Meditate", 9, DURATION, 10, step = 5),
        Suggestion("Practice a language", 2, DURATION, 15, step = 5),
        Suggestion("Practice an instrument", 7, DURATION, 30, step = 10),
    ),
    "Home" to listOf(
        Suggestion("Make the bed", 6),
        Suggestion("Wash the dishes", 11),
        Suggestion("Do laundry", 0, target = 2, period = WEEK),
        Suggestion("Vacuum", 10, period = WEEK),
    ),
    "Quit" to listOf(
        Suggestion("Quit smoking", 11, QUIT),
        Suggestion("Quit alcohol", 6, QUIT),
        Suggestion("Quit social media", 0, QUIT),
        Suggestion("Stop biting nails", 4, QUIT),
        Suggestion("Quit sugar", 10, QUIT),
    ),
)
