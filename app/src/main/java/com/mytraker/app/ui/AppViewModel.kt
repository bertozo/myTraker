package com.mytraker.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mytraker.app.App
import com.mytraker.app.backup.AutoBackup
import com.mytraker.app.backup.Backup
import com.mytraker.app.backup.BackupException
import com.mytraker.app.data.Habit
import com.mytraker.app.domain.HabitData
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Message(val text: String, val undo: (() -> Unit)? = null)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val repo = app.repo
    val settings = app.settings

    /** null until the first load. */
    val habits = repo.all.stateIn(viewModelScope, SharingStarted.Eagerly, null as List<HabitData>?)

    private val outbox = Channel<Message>(Channel.BUFFERED)
    val messages = outbox.receiveAsFlow()
    private fun say(text: String, undo: (() -> Unit)? = null) { outbox.trySend(Message(text, undo)) }

    fun save(h: Habit) = viewModelScope.launch { repo.save(h) }
    /** The folder is chosen before the habits exist, so back up again once they do. */
    fun saveAll(list: List<Habit>) = viewModelScope.launch {
        list.forEach { repo.save(it) }
        AutoBackup.run(app)
    }
    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }
    fun add(id: Long, day: LocalDate, delta: Int) = viewModelScope.launch { repo.add(id, day, delta) }
    fun set(id: Long, day: LocalDate, value: Int) = viewModelScope.launch { repo.set(id, day, value) }

    fun archive(h: Habit) = viewModelScope.launch {
        repo.save(h.copy(archived = true))
        say("${h.name} archived") { save(h) }
    }

    fun relapse(h: Habit) = viewModelScope.launch {
        val id = repo.relapse(h.id, System.currentTimeMillis())
        say("${h.name}: timer restarted") { viewModelScope.launch { repo.undoRelapse(id) } }
    }

    fun export(to: Uri) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val text = repo.export().encode()
                app.contentResolver.openOutputStream(to, "wt")!!.use { it.write(text.toByteArray()) }
            }.isSuccess
        }
        say(if (ok) "Backup saved" else "Could not save the backup")
    }

    /** Reads and checks a file. Nothing is replaced until [restore]. */
    suspend fun readBackup(from: Uri): Backup? = withContext(Dispatchers.IO) {
        try {
            Backup.decode(app.contentResolver.openInputStream(from)!!.use { it.readBytes().decodeToString() })
        } catch (e: BackupException) {
            say(e.message!!); null
        } catch (e: Exception) {
            say("Could not read that file"); null
        }
    }

    fun restore(b: Backup) = viewModelScope.launch {
        val before = repo.export()
        runCatching { repo.restore(b) }
            .onSuccess { say("Backup restored") { viewModelScope.launch { repo.restore(before) } } }
            .onFailure { say("Could not restore. Your data was not changed.") }
    }

    fun chooseFolder(tree: Uri) = viewModelScope.launch {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        app.contentResolver.takePersistableUriPermission(tree, flags)
        settings.update { it.copy(backupFolder = tree.toString(), backupError = null) }
        AutoBackup.enable(app)
        // No message: both screens that offer this show the result in place.
        AutoBackup.run(app)
    }

    fun backupNow() = viewModelScope.launch { if (AutoBackup.run(app)) say("Backup saved") }

    fun stopAutoBackup() {
        AutoBackup.disable(app)
        settings.update { it.copy(backupFolder = null, backupError = null) }
    }
}
