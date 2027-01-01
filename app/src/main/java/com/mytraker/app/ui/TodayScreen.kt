package com.mytraker.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytraker.app.R
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.Period
import com.mytraker.app.domain.*
import java.time.LocalDate
import kotlinx.coroutines.launch

private const val WEEKS_BACK = 520

@Composable
fun TodayScreen(ui: Ui) {
    // null follows today, so the screen moves on by itself at midnight.
    var picked by rememberSaveable { mutableStateOf<Long?>(null) }
    val day = picked?.let(LocalDate::ofEpochDay) ?: ui.today
    var logging by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmReset by remember { mutableStateOf<HabitData?>(null) }
    val pager = rememberPagerState(WEEKS_BACK) { WEEKS_BACK + 1 }
    val scope = rememberCoroutineScope()

    val active = ui.active
    val daily = active.filter { it.habit.type != HabitType.QUIT && it.habit.period == Period.DAY }
    val weekly = active.filter { it.habit.type != HabitType.QUIT && it.habit.period == Period.WEEK }
    val quits = active.filter { it.habit.type == HabitType.QUIT }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopBar(
                if (day == ui.today) "Today" else day.show("EEEE, MMM d"),
                start = { IconAction(vector(R.drawable.ic_chart), "Reports") { ui.nav.navigate("reports") } },
            ) {
                if (day != ui.today) TextButton({ picked = null; scope.launch { pager.animateScrollToPage(WEEKS_BACK) } }) { Text("Today") }
                IconAction(Icons.Filled.Settings, "Settings") { ui.nav.navigate("settings") }
            }
        },
        floatingActionButton = {
            FloatingActionButton({ ui.nav.navigate("new") }) { Icon(Icons.Filled.Add, "New habit") }
        },
    ) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding())) {
            HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 8.dp), pageSpacing = 8.dp) { page ->
                val first = ui.today.startOfWeek(ui.prefs.weekStart).minusWeeks((WEEKS_BACK - page).toLong())
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp)) {
                    repeat(7) { i ->
                        val d = first.plusDays(i.toLong())
                        DayChip(d, d == day, d <= ui.today, dayShare(daily, d), Modifier.weight(1f)) {
                            picked = d.toEpochDay().takeIf { d != ui.today }
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 10.dp))
            if (active.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Text("No habits yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Start with one you can do today.", Modifier.padding(top = 6.dp, bottom = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button({ ui.nav.navigate("new") }) { Text("Add a habit") }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(10.dp, 4.dp, 10.dp, pad.calculateBottomPadding() + 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val done = { list: List<HabitData> -> list.count { it.isDone(day, ui.prefs.weekStart) } }
                    section("Daily habits", daily, done(daily)) { HabitCard(ui, it, day) { logging = it.habit.id } }
                    section("Weekly habits", weekly, done(weekly)) { HabitCard(ui, it, day) { logging = it.habit.id } }
                    section("Quitting", quits, null) { QuitCard(ui, it) { confirmReset = it } }
                }
            }
        }
    }

    active.find { it.habit.id == logging }?.let { LogSheet(ui, it, day, showDetails = true) { logging = null } }
    confirmReset?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmReset = null },
            title = { Text("Restart the timer?") },
            text = { Text("This records a slip for \"${d.habit.name}\" now. Your longest run is kept.") },
            confirmButton = { TextButton({ ui.vm.relapse(d.habit); confirmReset = null }) { Text("Restart") } },
            dismissButton = { TextButton({ confirmReset = null }) { Text("Cancel") } },
        )
    }
}

/** Share of daily goals met on a day, for the small bar in the week strip. */
private fun dayShare(daily: List<HabitData>, d: LocalDate): Float {
    val tracked = daily.filter { d >= it.firstDay }
    return if (tracked.isEmpty()) 0f else tracked.count { it.value(d) >= it.habit.target } / tracked.size.toFloat()
}

@Composable
private fun DayChip(d: LocalDate, selected: Boolean, enabled: Boolean, share: Float, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.clip(shape).background(cs.surfaceContainerHigh)
            .then(if (selected) Modifier.border(2.dp, cs.onSurface, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = d.show("EEEE, MMMM d") }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val fade = if (enabled) 1f else .4f
        Text(d.show("EEE"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant.copy(alpha = fade))
        Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleLarge, color = cs.onSurface.copy(alpha = fade))
        Box(Modifier.padding(top = 3.dp).width(26.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(cs.outlineVariant)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(share).background(cs.primary))
        }
    }
}

private fun LazyListScope.section(title: String, list: List<HabitData>, done: Int?, card: @Composable (HabitData) -> Unit) {
    if (list.isEmpty()) return
    item(title) {
        Row(Modifier.fillMaxWidth().padding(6.dp, 10.dp, 6.dp, 0.dp)) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            if (done != null) Text(
                "$done of ${list.size} done", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    items(list, { it.habit.id }) { card(it) }
}

@Composable
private fun CardFrame(color: Color, fill: Float, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val width by animateFloatAsState(fill.coerceIn(0f, 1f), label = "fill")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cs.surface)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(12.dp))
            .drawBehind { drawRect(color.copy(alpha = .2f), size = Size(size.width * width, size.height)) }
            .clickable(onClick = onClick).padding(10.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically, content = content,
    )
}

@Composable
private fun RowScope.NameChip(name: String, color: Color, struck: Boolean = false) = Text(
    name,
    Modifier.weight(1f, fill = false).background(color, RoundedCornerShape(8.dp)).padding(12.dp, 8.dp),
    color = inkOn(color), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
    maxLines = 2, overflow = TextOverflow.Ellipsis, textDecoration = if (struck) TextDecoration.LineThrough else null,
)

@Composable
private fun HabitCard(ui: Ui, d: HabitData, day: LocalDate, onOpen: () -> Unit) {
    val h = d.habit
    val cs = MaterialTheme.colorScheme
    val color = Color(h.color)
    val ws = ui.prefs.weekStart
    val value = d.periodValue(day, ws)
    val done = d.isDone(day, ws)
    val streak = remember(d, ui.today, ws) { d.streak(ui.today, ws) }
    CardFrame(color, d.progress(day, ws), onOpen) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            NameChip(h.name, color, struck = done)
            if (streak > 0) Row(
                Modifier.border(1.dp, cs.outlineVariant, RoundedCornerShape(8.dp)).padding(6.dp, 4.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "$streak ${h.period.word} streak" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("$streak", style = MaterialTheme.typography.labelLarge)
                Icon(vector(R.drawable.ic_fire), null, Modifier.size(15.dp), tint = if (done) Color(0xFFF08A3C) else cs.outline)
            }
        }
        Text(h.progressText(value), Modifier.widthIn(max = 130.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
        val single = h.target <= h.step
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                .then(if (done) Modifier.background(color) else Modifier)
                .clickable(role = Role.Button) {
                    if (single && d.value(day) > 0) ui.vm.set(h.id, day, 0) else ui.vm.add(h.id, day, h.step)
                }
                .semantics {
                    contentDescription = if (single && d.value(day) > 0) "Undo ${h.name}" else "Add ${h.formatValue(h.step)} to ${h.name}"
                },
            Alignment.Center,
        ) {
            if (!done) SegmentedOutline(
                d.progress(day, ws), (h.target + h.step - 1) / h.step, color, cs.outlineVariant, Modifier.fillMaxSize(),
            )
            Icon(
                if (done || single) Icons.Filled.Check else Icons.Filled.Add, null, Modifier.size(20.dp),
                tint = if (done) inkOn(color) else cs.onSurface,
            )
        }
    }
}

@Composable
private fun QuitCard(ui: Ui, d: HabitData, onReset: () -> Unit) {
    val now by ui.now
    val color = Color(d.habit.color)
    val (share, next) = d.milestone(now)
    CardFrame(color, share, { ui.nav.navigate("detail/${d.habit.id}") }) {
        Row(Modifier.weight(1f)) { NameChip(d.habit.name, color) }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatElapsed(d.cleanMillis(now)), style = MaterialTheme.typography.bodyMedium)
            Text(
                "Next: $next ${if (next == 1) "day" else "days"}", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedIconButton(onReset, Modifier.size(44.dp), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Icon(Icons.Filled.Refresh, "Restart ${d.habit.name}", Modifier.size(20.dp))
        }
    }
}

/** Set the exact amount for one day. Changes are saved as they are made. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogSheet(ui: Ui, d: HabitData, day: LocalDate, showDetails: Boolean = false, onClose: () -> Unit) {
    val h = d.habit
    val value = d.value(day)
    var text by remember(h.id, day) { mutableStateOf(value.toString()) }
    LaunchedEffect(value) { if ((text.toIntOrNull() ?: 0) != value) text = value.toString() }
    ModalBottomSheet(onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.fillMaxWidth().padding(24.dp, 0.dp, 24.dp, 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(h.name, style = MaterialTheme.typography.titleLarge)
            Text("${day.show("EEE, MMM d")} · ${h.goalText()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.padding(vertical = 20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                FilledTonalIconButton({ ui.vm.add(h.id, day, -h.step) }, Modifier.size(56.dp), enabled = value > 0) {
                    Icon(vector(R.drawable.ic_remove), "Remove ${h.formatValue(h.step)}")
                }
                OutlinedTextField(
                    text,
                    { s ->
                        text = s.filter(Char::isDigit).take(6)
                        ui.vm.set(h.id, day, text.toIntOrNull() ?: 0)
                    },
                    Modifier.width(140.dp), singleLine = true,
                    label = { Text(if (h.type == HabitType.DURATION) "minutes" else h.unit, maxLines = 1) },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                FilledTonalIconButton({ ui.vm.add(h.id, day, h.step) }, Modifier.size(56.dp)) {
                    Icon(Icons.Filled.Add, "Add ${h.formatValue(h.step)}")
                }
            }
            if (h.period == Period.WEEK) Text("This week: ${h.progressText(d.periodValue(day, ui.prefs.weekStart))}")
            if (showDetails) TextButton({ onClose(); ui.nav.navigate("detail/${h.id}") }) { Text("History and statistics") }
        }
    }
}
