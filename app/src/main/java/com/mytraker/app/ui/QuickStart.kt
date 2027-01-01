package com.mytraker.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mytraker.app.R
import com.mytraker.app.backup.Backup
import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.ThemeMode
import com.mytraker.app.domain.formatValue
import com.mytraker.app.domain.goalText
import java.time.DayOfWeek
import kotlinx.coroutines.launch

private enum class Step { WELCOME, LOOK, HABITS, GOALS, REMINDERS, BACKUP }

/** First-run setup. Habits are only created on the last step, so leaving early adds nothing. */
@Composable
fun QuickStartScreen(ui: Ui) {
    val vm = ui.vm
    val p = ui.prefs
    val scope = rememberCoroutineScope()
    // Saved state: the folder picker is another app, and Android may close this one meanwhile.
    var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
    var chosen by rememberSaveable { mutableStateOf(listOf<String>()) }
    var targets by rememberSaveable { mutableStateOf(mapOf<String, Int>()) }
    var reminders by rememberSaveable { mutableStateOf(mapOf<String, Int>()) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var timeFor by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Backup?>(null) }

    val folder = rememberLauncherForActivityResult(OpenDocumentTree()) { it?.let(vm::chooseFolder) }
    val askNotify = rememberLauncherForActivityResult(RequestPermission()) { denied = !it }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let { scope.launch { pending = vm.readBackup(it) } } }

    val now = remember { System.currentTimeMillis() }
    val groups = remember {
        val taken = ui.habits.map { it.habit.name }.toSet()
        SuggestionGroups.map { (g, list) -> g to list.filter { it.name !in taken } }.filter { it.second.isNotEmpty() }
    }
    val habits: List<Habit> = groups.flatMap { it.second }.filter { it.name in chosen }.map { s ->
        s.habit(now).let { it.copy(target = targets[it.name] ?: it.target, reminderMinute = reminders[it.name]) }
    }
    // With nothing chosen there are no goals or reminders to set.
    val steps = Step.entries.filter { habits.isNotEmpty() || (it != Step.GOALS && it != Step.REMINDERS) }

    fun leave() {
        vm.settings.update { it.copy(onboarded = true) }
        ui.nav.navigate("today") { popUpTo(ui.nav.graph.id) { inclusive = true } }
    }
    fun next() {
        val i = steps.indexOf(step)
        if (i < steps.lastIndex) step = steps[i + 1] else {
            vm.saveAll(habits)
            leave()
        }
    }
    BackHandler(step != Step.WELCOME) { step = steps[steps.indexOf(step) - 1] }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(Modifier.navigationBarsPadding().padding(20.dp, 8.dp, 20.dp, 16.dp)) {
                Button(::next, Modifier.fillMaxWidth().height(52.dp)) {
                    Text(
                        when {
                            step == Step.WELCOME -> "Get started"
                            step == Step.BACKUP -> "Start tracking"
                            step == Step.HABITS && habits.isEmpty() -> "Continue without habits"
                            else -> "Continue"
                        },
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween) {
                    if (step == Step.WELCOME) {
                        TextButton({ import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text("Restore a backup") }
                    } else {
                        TextButton({ step = steps[steps.indexOf(step) - 1] }) { Text("Back") }
                    }
                    if (step != Step.BACKUP) TextButton(::leave) { Text("Skip setup") }
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 20.dp)) {
            val at = steps.indexOf(step)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { contentDescription = "Step ${at + 1} of ${steps.size}" },
                Arrangement.spacedBy(6.dp),
            ) {
                steps.indices.forEach { i ->
                    Box(
                        Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(
                            if (i <= at) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                }
            }
            // A fresh scroll position for each step.
            key(step) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                    when (step) {
                        Step.WELCOME -> {
                            Title("Welcome to myTraker", "Set up your habits in a few short steps. You can change everything later.")
                            WelcomeGrid()
                        }
                        Step.LOOK -> {
                            Title("Make it yours", "Choose how the app looks and when your week begins.")
                            Label("Theme")
                            Choice(listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"), p.theme, Modifier.fillMaxWidth()) { t ->
                                vm.settings.update { it.copy(theme = t) }
                            }
                            Label("Week starts on")
                            Choice(listOf(DayOfWeek.MONDAY to "Monday", DayOfWeek.SUNDAY to "Sunday"), p.weekStart, Modifier.fillMaxWidth()) { d ->
                                vm.settings.update { it.copy(weekStart = d) }
                            }
                        }
                        Step.HABITS -> {
                            Title("Choose your habits", "Two or three are a good start. You can create your own later.")
                            groups.forEach { (group, list) ->
                                Label(group)
                                HabitChips(list, chosen) { name, on -> chosen = if (on) chosen + name else chosen - name }
                            }
                        }
                        Step.GOALS -> {
                            Title("Set your goals", "Start small. A goal you can reach every time is easier to keep.")
                            habits.forEach { h ->
                                HabitRow(h, if (h.type == HabitType.QUIT) "The timer starts now. To use an earlier date, edit the habit later." else h.goalText()) {
                                    if (h.type != HabitType.QUIT) {
                                        FilledTonalIconButton({ targets = targets + (h.name to h.target - h.step) }, enabled = h.target > h.step) {
                                            Icon(vector(R.drawable.ic_remove), "Lower ${h.name} by ${h.formatValue(h.step)}")
                                        }
                                        FilledTonalIconButton({ targets = targets + (h.name to h.target + h.step) }) {
                                            Icon(Icons.Filled.Add, "Raise ${h.name} by ${h.formatValue(h.step)}")
                                        }
                                    }
                                }
                            }
                        }
                        Step.REMINDERS -> {
                            Title("Add reminders", "Get one notification a day for the habits you choose.")
                            habits.forEach { h ->
                                HabitRow(h, h.reminderMinute?.let { "Every day at ${clock(it)}" } ?: "No reminder") {
                                    if (h.reminderMinute != null) TextButton({ timeFor = h.name }) { Text("Change") }
                                    Switch(
                                        h.reminderMinute != null, { on -> if (on) timeFor = h.name else reminders = reminders - h.name },
                                        Modifier.semantics { contentDescription = "Reminder for ${h.name}" },
                                    )
                                }
                            }
                            if (denied && reminders.isNotEmpty()) Text(
                                "Notifications are blocked for myTraker. Allow them in Android settings to get reminders.",
                                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Step.BACKUP -> {
                            Title("Keep your history safe", "Your data stays on this phone. Choose a folder, and myTraker saves a backup file there every day.")
                            if (p.backupFolder == null) {
                                OutlinedButton({ folder.launch(null) }, Modifier.fillMaxWidth().height(52.dp)) { Text("Choose a backup folder") }
                                Note("This is optional. You can turn it on later in Settings.")
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Automatic daily backup is on", Modifier.weight(1f).padding(start = 10.dp))
                                    TextButton({ folder.launch(null) }) { Text("Change folder") }
                                }
                            }
                            p.backupError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    timeFor?.let { name ->
        // Offer the last time picked, since reminders often share one.
        TimeDialog(reminders[name] ?: reminders.values.lastOrNull() ?: (9 * 60), { timeFor = null }) {
            reminders = reminders + (name to it)
            if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    pending?.let { b -> RestoreDialog(b, ui.habits.size, { pending = null }) { vm.restore(b); leave() } }
}

@Composable
private fun Title(title: String, text: String) = Column(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
    Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Label(text: String) = Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitChips(list: List<Suggestion>, chosen: List<String>, onChange: (String, Boolean) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { s ->
            val on = s.name in chosen
            val color = Color(s.argb)
            val shape = RoundedCornerShape(10.dp)
            val ink = if (on) inkOn(color) else MaterialTheme.colorScheme.onSurface
            Row(
                Modifier.clip(shape).background(if (on) color else MaterialTheme.colorScheme.surface).border(2.dp, color, shape)
                    .toggleable(on, role = Role.Checkbox) { onChange(s.name, it) }.padding(14.dp, 12.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                if (on) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = ink)
                Text(s.name, color = ink, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }

@Composable
private fun HabitRow(h: Habit, detail: String, controls: @Composable RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp, 10.dp),
    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
) {
    Swatch(h.color, 14.dp)
    Column(Modifier.weight(1f).padding(start = 6.dp)) {
        Text(h.name, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    controls()
}

/** Decoration in the app's own language: a grid that fills in from left to right. */
@Composable
private fun WelcomeGrid() = Column(Modifier.fillMaxWidth().padding(top = 24.dp), Arrangement.spacedBy(6.dp)) {
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    listOf(0, 1, 3, 5, 7).forEachIndexed { row, c ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(12) { col ->
                val v = (col - 1 + (row * 7 + col * 5) % 6) / 11f
                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(5.dp)).background(heat(Color(Palette[c]), empty, v)))
            }
        }
    }
}
