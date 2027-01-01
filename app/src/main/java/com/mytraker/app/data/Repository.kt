package com.mytraker.app.data

import android.content.Context
import com.mytraker.app.backup.Backup
import com.mytraker.app.domain.HabitData
import com.mytraker.app.reminders.Reminders
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

class Repository(private val context: Context, private val dao: HabitDao) {
    val all: Flow<List<HabitData>> =
        combine(dao.habitsFlow(), dao.entriesFlow(), dao.relapsesFlow()) { habits, entries, relapses ->
            val e = entries.groupBy { it.habitId }
            val r = relapses.groupBy { it.habitId }
            habits.map { HabitData(it, e[it.id].orEmpty(), r[it.id].orEmpty()) }
        }.flowOn(Dispatchers.Default)

    suspend fun load(id: Long): HabitData? = dao.habit(id)?.let { HabitData(it, dao.entriesOf(id), dao.relapsesOf(id)) }

    suspend fun save(habit: Habit): Long {
        val id = if (habit.id == 0L) dao.insert(habit) else habit.id.also { dao.update(habit) }
        Reminders.schedule(context, habit.copy(id = id))
        return id
    }

    suspend fun delete(id: Long) {
        dao.delete(id)
        Reminders.cancel(context, id)
    }

    suspend fun add(id: Long, day: LocalDate, delta: Int) = dao.add(id, day.toEpochDay(), delta)
    suspend fun set(id: Long, day: LocalDate, value: Int) = dao.set(id, day.toEpochDay(), value)
    suspend fun relapse(id: Long, at: Long): Long = dao.insert(Relapse(habitId = id, at = at))
    suspend fun undoRelapse(id: Long) = dao.deleteRelapse(id)

    suspend fun export(): Backup {
        val (h, e, r) = dao.snapshot()
        return Backup(Backup.APP, Backup.VERSION, System.currentTimeMillis(), h, e, r)
    }

    suspend fun restore(b: Backup) {
        dao.habits().forEach { Reminders.cancel(context, it.id) }
        dao.replaceAll(b.habits, b.entries, b.relapses)
        rescheduleAll()
    }

    suspend fun rescheduleAll() = dao.habits().forEach { Reminders.schedule(context, it) }
}
