package com.mytraker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.Period
import com.mytraker.app.domain.*
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

private enum class Span { WEEK, MONTH, YEAR }

private fun percent(p: Float?) = p?.let { "${(it * 100).roundToInt()}%" } ?: "–"

@Composable
fun ReportsScreen(ui: Ui) {
    var span by rememberSaveable { mutableStateOf(Span.YEAR) }
    var back by rememberSaveable { mutableLongStateOf(0) }
    val ws = ui.prefs.weekStart
    val (from, to) = when (span) {
        Span.WEEK -> ui.today.startOfWeek(ws).minusWeeks(back).let { it to it.plusDays(6) }
        Span.MONTH -> ui.today.withDayOfMonth(1).minusMonths(back).let { it to it.plusMonths(1).minusDays(1) }
        Span.YEAR -> LocalDate.of(ui.today.year - back.toInt(), 1, 1).let { it to it.plusYears(1).minusDays(1) }
    }
    val title = when (span) {
        Span.WEEK -> "${from.show("MMM d")} – ${to.show("MMM d")}"
        Span.MONTH -> from.show("MMMM yyyy")
        Span.YEAR -> "${from.year}"
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopBar("Reports", ui::back) },
    ) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding())) {
            Choice(listOf(Span.WEEK to "Week", Span.MONTH to "Month", Span.YEAR to "Year"), span, Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                span = it; back = 0
            }
            PeriodNav(title, back == 0L, { back++ }, { back-- })
            if (ui.active.isEmpty()) Text(
                "Your charts appear here once you add a habit.", Modifier.fillMaxWidth().padding(32.dp),
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyColumn(
                contentPadding = PaddingValues(12.dp, 0.dp, 12.dp, pad.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ui.active, { it.habit.id }) { d ->
                    val share = remember(d, from, to, ui.today, ws) { d.completion(from, to, ui.today, ws) }
                    Panel(Modifier.clickable { ui.nav.navigate("detail/${d.habit.id}") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Swatch(d.habit.color)
                            Text(
                                d.habit.name, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                d.habit.goalText(), Modifier.weight(1f).padding(horizontal = 8.dp),
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(percent(share), style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        when (span) {
                            Span.YEAR -> YearHeatmap(d, from.year, ui.today, ws, "${d.habit.name}, ${from.year}: ${percent(share)} of goal")
                            Span.MONTH -> MonthGrid(d, from, ui.today, ws, compact = true)
                            Span.WEEK -> WeekRow(d, from, ui.today)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).then(modifier).padding(12.dp),
    content = content,
)

@Composable
private fun PeriodNav(title: String, latest: Boolean, onBack: () -> Unit, onNext: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", onBack)
        Text(title, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
        IconButton(onNext, enabled = !latest) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next") }
    }

@Composable
private fun DayCell(
    d: HabitData, day: LocalDate, today: LocalDate, text: String, modifier: Modifier, onTap: ((LocalDate) -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val v = d.intensity(day, today)
    val bg = if (v == null) cs.surfaceContainer else heat(Color(d.habit.color), cs.surfaceContainerHighest, v)
    val shape = RoundedCornerShape(6.dp)
    val said = if (d.habit.type == HabitType.QUIT) (if (v == 0f) "slip" else if (v == null) "not tracked" else "clean")
    else d.habit.formatValue(d.value(day))
    Box(
        modifier.clip(shape).background(bg)
            .then(if (day == today) Modifier.border(1.5.dp, cs.onSurface, shape) else Modifier)
            .then(if (onTap != null && day <= today) Modifier.clickable { onTap(day) } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "${day.show("MMMM d")}: $said" },
        Alignment.Center,
    ) {
        Text(
            text, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            color = if (v == null) cs.onSurfaceVariant.copy(alpha = .5f) else inkOn(bg),
        )
    }
}

@Composable
private fun WeekRow(d: HabitData, first: LocalDate, today: LocalDate) =
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(7) { i ->
            val day = first.plusDays(i.toLong())
            val text = when {
                d.intensity(day, today) == null -> ""
                d.habit.type == HabitType.QUIT -> if (d.intensity(day, today) == 0f) "slip" else "✓"
                else -> shortNumber(d.value(day))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(day.show("EEE"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DayCell(d, day, today, text, Modifier.padding(top = 4.dp).fillMaxWidth().height(40.dp))
            }
        }
    }

private fun shortNumber(n: Int) = if (n < 10_000) "$n" else "${n / 1000}k"

@Composable
private fun MonthGrid(
    d: HabitData, month: LocalDate, today: LocalDate, ws: DayOfWeek, compact: Boolean, onTap: ((LocalDate) -> Unit)? = null,
) {
    val first = month.startOfWeek(ws)
    val last = month.plusMonths(1).minusDays(1)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(7) {
                Text(
                    first.plusDays(it.toLong()).show("EEEEE"), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        generateSequence(first) { it.plusWeeks(1) }.takeWhile { it <= last }.forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(7) { i ->
                    val day = week.plusDays(i.toLong())
                    val cell = Modifier.weight(1f).height(if (compact) 26.dp else 42.dp)
                    if (day.month == month.month) DayCell(d, day, today, "${day.dayOfMonth}", cell, onTap) else Spacer(cell)
                }
            }
        }
    }
}

@Composable
fun DetailScreen(ui: Ui, d: HabitData) {
    val h = d.habit
    val ws = ui.prefs.weekStart
    val quit = h.type == HabitType.QUIT
    var month by rememberSaveable { mutableLongStateOf(0) }
    var year by rememberSaveable { mutableIntStateOf(ui.today.year) }
    var tapped by remember { mutableStateOf<LocalDate?>(null) }
    var bar by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopBar(h.name, ui::back) { IconAction(Icons.Filled.Edit, "Edit habit") { ui.nav.navigate("edit?id=${h.id}") } } },
    ) { pad ->
        Column(
            Modifier.padding(top = pad.calculateTopPadding()).verticalScroll(rememberScrollState())
                .padding(12.dp, 4.dp, 12.dp, pad.calculateBottomPadding() + 16.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            if (quit) {
                val now by ui.now
                Panel {
                    Text("Time since quitting", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Text(formatElapsed(d.cleanMillis(now)), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                }
                Tiles("Longest run" to formatElapsed(d.longestCleanMillis(now), false), "Slips" to "${d.relapseCount}")
            } else {
                val streak = remember(d, ui.today, ws) { d.streak(ui.today, ws) to d.bestStreak(ui.today, ws) }
                val all = remember(d, ui.today, ws) { d.completion(d.firstDay, ui.today, ui.today, ws) }
                fun span(n: Int) = "$n ${h.period.word}${if (n == 1) "" else "s"}"
                Text(h.goalText(), Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Tiles("Current streak" to span(streak.first), "Best streak" to span(streak.second))
                Tiles("Goal completion" to percent(all), (if (h.type == HabitType.DURATION) "Total time" else if (h.unit == "times") "Times done" else "Total ${h.unit}") to h.formatValue(d.total))
            }
            Panel {
                val m = ui.today.withDayOfMonth(1).minusMonths(month)
                PeriodNav(m.show("MMMM yyyy"), month == 0L, { month++ }, { month-- })
                MonthGrid(d, m, ui.today, ws, compact = false, onTap = if (quit) null else ({ editing = it }))
                if (!quit) Text(
                    "Tap a day to change it.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Panel {
                PeriodNav("$year", year == ui.today.year, { year--; tapped = null }, { year++; tapped = null })
                YearHeatmap(
                    d, year, ui.today, ws, "${h.name}, $year: ${percent(d.completion(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), ui.today, ws))} of goal",
                    selected = tapped,
                ) { tapped = it }
                val t = tapped
                Text(
                    when {
                        t == null -> "Tap a square to see that day."
                        d.intensity(t, ui.today) == null -> "${t.show("MMM d")}: before you started"
                        quit -> "${t.show("MMM d")}: ${if (d.intensity(t, ui.today) == 0f) "slip" else "clean"}"
                        h.period == Period.DAY -> "${t.show("MMM d")}: ${h.progressText(d.value(t))}"
                        else -> "${t.show("MMM d")}: ${h.formatValue(d.value(t))}"
                    },
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!quit) Panel {
                val daily = h.period == Period.DAY
                val n = if (daily) 30 else 12
                val starts = List(n) { i ->
                    val ago = (n - 1 - i).toLong()
                    if (daily) ui.today.minusDays(ago) else ui.today.startOfWeek(ws).minusWeeks(ago)
                }
                val values = starts.map { d.periodValue(it, ws) }
                Text(if (daily) "Last 30 days" else "Last 12 weeks", style = MaterialTheme.typography.titleSmall)
                Text(
                    bar?.let { "${if (daily) "" else "Week of "}${starts[it].show("MMM d")}: ${h.progressText(values[it])}" } ?: "Tap a bar to see its value.",
                    Modifier.padding(top = 2.dp, bottom = 8.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GoalBars(
                    values, h.target, Color(h.color), { h.formatValue(it) }, starts.first().show("MMM d"), if (daily) "Today" else "This week",
                    bar, { bar = it }, "${h.name}: goal met in ${values.count { it >= h.target }} of the last $n ${h.period.word}s",
                )
            }
        }
    }
    editing?.let { LogSheet(ui, d, it) { editing = null } }
}

@Composable
private fun Tiles(vararg items: Pair<String, String>) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    items.forEach { (label, value) ->
        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}
