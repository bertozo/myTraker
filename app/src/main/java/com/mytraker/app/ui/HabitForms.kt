package com.mytraker.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.Period
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewHabitScreen(ui: Ui) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopBar("New habit", ui::back) },
        bottomBar = {
            Button({ ui.nav.navigate("edit") }, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp)) {
                Text("Create a custom habit")
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp, 0.dp)) {
            Text("Or start from a suggestion. You can change everything.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            SuggestionGroups.forEach { (group, list) ->
                Text(group, Modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { s ->
                        val c = Color(s.argb)
                        Text(
                            s.name,
                            Modifier.clip(RoundedCornerShape(10.dp)).background(c)
                                .clickable(role = Role.Button) { ui.nav.navigate("edit?suggestion=${android.net.Uri.encode(s.name)}") }
                                .padding(16.dp, 13.dp),
                            color = inkOn(c), style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditScreen(ui: Ui, id: Long, suggestion: String?) {
    val original = remember {
        ui.habits.find { it.habit.id == id }?.habit
            ?: SuggestionGroups.flatMap { it.second }.find { it.name == suggestion }?.habit(System.currentTimeMillis())
            ?: Habit(name = "", type = HabitType.COUNT, color = Palette[1], startedAt = System.currentTimeMillis())
    }
    val isNew = original.id == 0L
    val zone = ZoneId.systemDefault()
    var name by rememberSaveable { mutableStateOf(original.name) }
    var type by rememberSaveable { mutableStateOf(original.type) }
    var color by rememberSaveable { mutableIntStateOf(original.color) }
    var target by rememberSaveable { mutableStateOf(original.target.toString()) }
    var unit by rememberSaveable { mutableStateOf(original.unit) }
    var step by rememberSaveable { mutableStateOf(original.step.toString()) }
    var period by rememberSaveable { mutableStateOf(original.period) }
    var startedAt by rememberSaveable { mutableLongStateOf(original.startedAt) }
    var reminder by rememberSaveable { mutableStateOf(original.reminderMinute) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { denied = !it }

    val quit = type == HabitType.QUIT
    val goal = target.toIntOrNull() ?: 0
    val tap = step.toIntOrNull() ?: 0
    val valid = name.isNotBlank() && (quit || (goal > 0 && tap > 0))

    fun save() {
        ui.vm.save(
            original.copy(
                name = name.trim(), type = type, color = color, target = if (quit) 1 else goal, step = if (quit) 1 else tap,
                unit = unit.trim().ifEmpty { "times" }, period = if (quit) Period.DAY else period,
                startedAt = startedAt, reminderMinute = reminder,
            ),
        )
        if (isNew) ui.nav.popBackStack("today", false) else ui.back()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopBar(if (isNew) "New habit" else "Edit habit", ui::back) },
        bottomBar = {
            Button(::save, Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(16.dp).height(52.dp), enabled = valid) {
                Text("Save habit")
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            Column {
                Choice(
                    listOf(HabitType.COUNT to "Count", HabitType.DURATION to "Duration", HabitType.QUIT to "Quit"),
                    type, Modifier.fillMaxWidth(), enabled = isNew,
                ) {
                    if (it != type && it == HabitType.DURATION) { target = "30"; step = "10" }
                    if (it != type && it == HabitType.COUNT) { target = "1"; step = "1" }
                    type = it
                }
                Text(
                    when (type) {
                        HabitType.COUNT -> "Track how many times or how much you do something."
                        HabitType.DURATION -> "Track the minutes you spend."
                        HabitType.QUIT -> "Track the time since you stopped."
                    },
                    Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!quit) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(if (type == HabitType.DURATION) "Goal (minutes)" else "Goal", target, Modifier.weight(1f)) { target = it }
                    if (type == HabitType.COUNT) OutlinedTextField(
                        unit, { unit = it.take(15) }, Modifier.weight(1f), label = { Text("Unit") }, singleLine = true,
                    )
                }
                Choice(listOf(Period.DAY to "Per day", Period.WEEK to "Per week"), period, Modifier.fillMaxWidth()) { period = it }
                NumberField(if (type == HabitType.DURATION) "Minutes added per tap" else "Amount added per tap", step, Modifier.fillMaxWidth()) { step = it }
            } else {
                val at = Instant.ofEpochMilli(startedAt).atZone(zone)
                Setting("Quit on", at.toLocalDate().show("MMM d, yyyy") + ", " + clock(at.hour * 60 + at.minute)) { pickDate = true }
            }
            Column {
                Text("Color", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 6) {
                    Palette.forEachIndexed { i, c ->
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(Color(c)).clickable(role = Role.RadioButton) { color = c }
                                .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .semantics { contentDescription = "Color ${i + 1}" },
                            Alignment.Center,
                        ) { if (c == color) Icon(Icons.Filled.Check, null, tint = inkOn(Color(c))) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    Setting("Daily reminder", reminder?.let(::clock) ?: "Off") { pickTime = "reminder" }
                }
                Switch(
                    reminder != null,
                    { on -> if (on) pickTime = "reminder" else reminder = null },
                    Modifier.semantics { contentDescription = "Daily reminder" },
                )
            }
            if (denied && reminder != null) Text(
                "Notifications are blocked for myTraker. Allow them in Android settings to get reminders.",
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
            )
            if (!isNew) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!original.archived) OutlinedButton({
                    ui.vm.archive(original); ui.nav.popBackStack("today", false)
                }) { Text("Archive") }
                TextButton({ confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Delete")
                }
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() <= LocalDate.now()
            },
        )
        DatePickerDialog(
            { pickDate = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        val t = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalTime()
                        startedAt = d.atTime(t).atZone(zone).toInstant().toEpochMilli().coerceAtMost(System.currentTimeMillis())
                    }
                    pickDate = false
                    pickTime = "start"
                }) { Text("Next") }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    pickTime?.let { which ->
        val start = Instant.ofEpochMilli(startedAt).atZone(zone)
        TimeDialog(if (which == "start") start.hour * 60 + start.minute else reminder ?: (9 * 60), { pickTime = null }) {
            if (which == "start") {
                startedAt = start.toLocalDate().atTime(LocalTime.of(it / 60, it % 60)).atZone(zone)
                    .toInstant().toEpochMilli().coerceAtMost(System.currentTimeMillis())
            } else {
                reminder = it
                if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete ${original.name}?") },
        text = { Text("Its whole history is deleted too. Archive it instead to keep the history.") },
        confirmButton = {
            TextButton({ ui.vm.delete(original.id); ui.nav.popBackStack("today", false) }) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } },
    )
}

/** Picks a time of day, in minutes after midnight. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: Int, onClose: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initial / 60, initial % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onClose,
        text = { TimePicker(state) },
        confirmButton = { TextButton({ onClose(); onPick(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

fun clock(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(it.filter(Char::isDigit).take(6)) }, modifier, label = { Text(label) }, singleLine = true,
    isError = (value.toIntOrNull() ?: 0) == 0, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
)

@Composable
fun Setting(title: String, value: String, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
