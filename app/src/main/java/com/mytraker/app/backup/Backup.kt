package com.mytraker.app.backup

import com.mytraker.app.data.Entry
import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.Relapse
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class BackupException(message: String) : Exception(message)

@Serializable
data class Backup(
    val app: String,
    val version: Int,
    val exportedAt: Long,
    val habits: List<Habit>,
    val entries: List<Entry>,
    val relapses: List<Relapse>,
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val APP = "myTraker"
        const val VERSION = 1
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        /** Checks everything before the caller replaces any data. */
        fun decode(text: String): Backup {
            val b = try {
                json.decodeFromString(serializer(), text)
            } catch (e: IllegalArgumentException) {
                throw BackupException("This file is not a myTraker backup.")
            }
            if (b.app != APP) throw BackupException("This file is not a myTraker backup.")
            if (b.version > VERSION) throw BackupException("This backup comes from a newer version of myTraker.")
            val ids = b.habits.map { it.id }.toSet()
            val sound = ids.size == b.habits.size && 0L !in ids &&
                b.habits.all { it.reminderMinute == null || it.reminderMinute in 0..1439 } &&
                b.habits.all { it.type == HabitType.QUIT || (it.target > 0 && it.step > 0) } &&
                b.entries.all { it.habitId in ids } && b.relapses.all { it.habitId in ids } &&
                b.entries.distinctBy { it.habitId to it.day }.size == b.entries.size &&
                b.relapses.distinctBy { it.id }.size == b.relapses.size
            if (!sound) throw BackupException("This backup file is damaged.")
            return b
        }
    }
}
