package com.mytraker.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mytraker.app.backup.Backup
import com.mytraker.app.data.ThemeMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(ui: Ui) {
    val vm = ui.vm
    val p = ui.prefs
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Backup?>(null) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(vm::export) }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let { scope.launch { pending = vm.readBackup(it) } } }
    val folder = rememberLauncherForActivityResult(OpenDocumentTree()) { it?.let(vm::chooseFolder) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { TopBar("Settings", ui::back) }) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp), Arrangement.spacedBy(10.dp),
        ) {
            Heading("Theme")
            Choice(listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"), p.theme, Modifier.fillMaxWidth()) { t ->
                vm.settings.update { it.copy(theme = t) }
            }
            Heading("Week starts on")
            Choice(listOf(DayOfWeek.MONDAY to "Monday", DayOfWeek.SUNDAY to "Sunday"), p.weekStart, Modifier.fillMaxWidth()) { d ->
                vm.settings.update { it.copy(weekStart = d) }
            }

            Heading("Backup")
            Note("Your data stays on this phone. Uninstalling the app deletes it, so keep a backup file somewhere else too.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    Setting(
                        "Automatic daily backup",
                        when {
                            p.backupFolder == null -> "Off. Choose a folder to turn it on."
                            p.lastBackupAt == null -> "On"
                            else -> "Last saved " + Instant.ofEpochMilli(p.lastBackupAt).atZone(ZoneId.systemDefault())
                                .let { it.toLocalDate().show("MMM d") + ", " + clock(it.hour * 60 + it.minute) }
                        },
                    ) { folder.launch(null) }
                }
                Switch(
                    p.backupFolder != null, { on -> if (on) folder.launch(null) else vm.stopAutoBackup() },
                    Modifier.semantics { contentDescription = "Automatic daily backup" },
                )
            }
            p.backupError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (p.backupFolder != null) {
                Note("The 7 most recent backups are kept in the folder.")
                OutlinedButton({ vm.backupNow() }, Modifier.fillMaxWidth()) { Text("Back up now") }
            }
            OutlinedButton({ export.launch("mytraker-${LocalDate.now()}.json") }, Modifier.fillMaxWidth()) { Text("Save a backup file") }
            OutlinedButton({ import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, Modifier.fillMaxWidth()) {
                Text("Restore from a file")
            }

            val archived = ui.habits.filter { it.habit.archived }
            if (archived.isNotEmpty()) Heading("Archived habits")
            archived.forEach { d ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Swatch(d.habit.color)
                    Text(d.habit.name, Modifier.weight(1f).padding(start = 10.dp))
                    TextButton({ vm.save(d.habit.copy(archived = false)) }) { Text("Restore") }
                    TextButton({ ui.nav.navigate("edit?id=${d.habit.id}") }) { Text("Edit") }
                }
            }
            Heading("Quick start")
            Note("Go through the first setup again. Your current habits are kept.")
            OutlinedButton({ ui.nav.navigate("quickstart") }, Modifier.fillMaxWidth()) { Text("Open quick start") }
            Spacer(Modifier.height(24.dp))
        }
    }
    pending?.let { b -> RestoreDialog(b, ui.habits.size, { pending = null }) { vm.restore(b) } }
}

@Composable
fun RestoreDialog(b: Backup, current: Int, onClose: () -> Unit, onRestore: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(if (current == 0) "Restore this backup?" else "Replace all current data?") },
    text = {
        val date = Instant.ofEpochMilli(b.exportedAt).atZone(ZoneId.systemDefault()).toLocalDate().show("MMM d, yyyy")
        Text(
            "This backup from $date has ${b.habits.size} habits and ${b.entries.size} logged days." +
                if (current == 0) "" else " It replaces the $current habits now in the app.",
        )
    },
    confirmButton = { TextButton({ onClose(); onRestore() }) { Text(if (current == 0) "Restore" else "Replace") } },
    dismissButton = { TextButton(onClose) { Text("Cancel") } },
)

@Composable
private fun Heading(text: String) = Text(text, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleSmall)

@Composable
fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
