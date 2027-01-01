package com.mytraker.app.data

import android.content.Context
import androidx.core.content.edit
import java.time.DayOfWeek
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Prefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val backupFolder: String? = null,
    val lastBackupAt: Long? = null,
    val backupError: String? = null,
    /** The quick start was finished or skipped. */
    val onboarded: Boolean = false,
)

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val prefs = state.asStateFlow()

    private fun read() = Prefs(
        theme = ThemeMode.entries.find { it.name == sp.getString("theme", null) } ?: ThemeMode.SYSTEM,
        weekStart = DayOfWeek.of(sp.getInt("weekStart", 1)),
        backupFolder = sp.getString("backupFolder", null),
        lastBackupAt = sp.getLong("lastBackupAt", 0).takeIf { it > 0 },
        backupError = sp.getString("backupError", null),
        onboarded = sp.getBoolean("onboarded", false),
    )

    @Synchronized
    fun update(change: (Prefs) -> Prefs) {
        val p = change(state.value)
        sp.edit {
            putString("theme", p.theme.name)
            putInt("weekStart", p.weekStart.value)
            putString("backupFolder", p.backupFolder)
            putLong("lastBackupAt", p.lastBackupAt ?: 0)
            putString("backupError", p.backupError)
            putBoolean("onboarded", p.onboarded)
        }
        state.value = p
    }
}
