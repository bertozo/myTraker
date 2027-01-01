package com.mytraker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.mytraker.app.domain.HabitData
import com.mytraker.app.domain.startOfWeek
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** One hue, four steps: the closer to the goal, the stronger the colour. */
fun heat(color: Color, empty: Color, v: Float): Color = when {
    v <= 0f -> empty
    v < .34f -> lerp(empty, color, .35f)
    v < .67f -> lerp(empty, color, .55f)
    v < 1f -> lerp(empty, color, .78f)
    else -> color
}

/** A year as weeks (columns) by weekdays (rows). */
@Composable
fun YearHeatmap(
    data: HabitData, year: Int, today: LocalDate, weekStart: DayOfWeek, description: String,
    modifier: Modifier = Modifier, selected: LocalDate? = null, onTap: ((LocalDate) -> Unit)? = null,
) {
    val color = Color(data.habit.color)
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val outside = MaterialTheme.colorScheme.surfaceContainer
    val ink = MaterialTheme.colorScheme.onSurface
    val label = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val jan1 = LocalDate.of(year, 1, 1)
    val origin = jan1.startOfWeek(weekStart)
    val dayCount = jan1.lengthOfYear()
    val columns = (ChronoUnit.DAYS.between(origin, jan1.plusDays(dayCount - 1L)) / 7).toInt() + 1
    val cells = remember(data, year, today) { List(dayCount) { data.intensity(jan1.plusDays(it.toLong()), today) } }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val pitch = maxWidth / columns
        Canvas(
            Modifier.fillMaxWidth().height(pitch * 7 + 18.dp)
                .semantics { contentDescription = description }
                .then(
                    if (onTap == null) Modifier else Modifier.pointerInput(year, weekStart, today) {
                        detectTapGestures { p ->
                            val px = size.width / columns.toFloat()
                            val row = ((p.y - 18.dp.toPx()) / px).toInt().coerceIn(0, 6)
                            val day = origin.plusDays((p.x / px).toInt() * 7L + row)
                            if (day.year == year && day <= today) onTap(day)
                        }
                    },
                ),
        ) {
            val px = size.width / columns
            val gap = 1.dp.toPx()
            val top = 18.dp.toPx()
            val side = Size(px - gap, px - gap)
            val round = CornerRadius(px * .22f)
            val offset = ChronoUnit.DAYS.between(origin, jan1).toInt()
            for (m in 1..12) {
                val col = (offset + LocalDate.of(year, m, 1).dayOfYear - 1) / 7
                val name = LocalDate.of(year, m, 1).month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                val text = measurer.measure(name, label)
                drawText(text, topLeft = Offset((col * px).coerceAtMost(size.width - text.size.width), 0f))
            }
            cells.forEachIndexed { i, v ->
                val n = i + offset
                val at = Offset((n / 7) * px, top + (n % 7) * px)
                drawRoundRect(if (v == null) outside else heat(color, empty, v), at, side, round)
                if (selected != null && selected.year == year && selected.dayOfYear == i + 1) {
                    drawRoundRect(ink, at, side, round, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }
}

/** Columns with the goal as a dashed line. Tap a column to select it. */
@Composable
fun GoalBars(
    values: List<Int>, goal: Int, color: Color, format: (Int) -> String, startLabel: String, endLabel: String,
    selected: Int?, onSelect: (Int) -> Unit, description: String, modifier: Modifier = Modifier,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val ref = MaterialTheme.colorScheme.onSurfaceVariant
    val label = MaterialTheme.typography.labelSmall.copy(color = ref)
    val measurer = rememberTextMeasurer()
    Canvas(
        modifier.fillMaxWidth().height(150.dp)
            .semantics { contentDescription = description }
            .pointerInput(values.size) {
                detectTapGestures { onSelect((it.x / (size.width / values.size)).toInt().coerceIn(values.indices)) }
            },
    ) {
        val head = 20.dp.toPx()
        val foot = 20.dp.toPx()
        val base = size.height - foot
        val max = maxOf(values.max(), goal).toFloat()
        fun y(v: Int) = base - (base - head) * (v / max)
        val band = size.width / values.size
        val w = (band - 2.dp.toPx()).coerceAtMost(24.dp.toPx())
        val r = CornerRadius(4.dp.toPx().coerceAtMost(w / 2))
        drawLine(grid, Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
        values.forEachIndexed { i, v ->
            if (v <= 0) return@forEachIndexed
            val x = i * band + (band - w) / 2
            val bar = Path().apply {
                addRoundRect(RoundRect(Rect(x, minOf(y(v), base - 2.dp.toPx()), x + w, base), topLeft = r, topRight = r))
            }
            drawPath(bar, color, alpha = if (selected == null || selected == i) 1f else .45f)
        }
        drawLine(
            ref, Offset(0f, y(goal)), Offset(size.width, y(goal)), 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
        )
        // The goal is named in the strip above the plot, so it never sits on a bar.
        val name = measurer.measure("Goal ${format(goal)}", label)
        drawText(name, topLeft = Offset(size.width - name.size.width, 0f))
        drawText(measurer.measure(startLabel, label), topLeft = Offset(0f, base + 4.dp.toPx()))
        val end = measurer.measure(endLabel, label)
        drawText(end, topLeft = Offset(size.width - end.size.width, base + 4.dp.toPx()))
    }
}

/** Rounded-square outline cut into one piece per step; finished pieces are coloured. */
@Composable
fun SegmentedOutline(progress: Float, segments: Int, color: Color, track: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2
        val r = 8.dp.toPx()
        // Clockwise from the top centre.
        val path = Path().apply {
            val l = inset; val t = inset; val rt = size.width - inset; val b = size.height - inset
            moveTo(size.width / 2, t)
            lineTo(rt - r, t); arcTo(Rect(rt - 2 * r, t, rt, t + 2 * r), -90f, 90f, false)
            lineTo(rt, b - r); arcTo(Rect(rt - 2 * r, b - 2 * r, rt, b), 0f, 90f, false)
            lineTo(l + r, b); arcTo(Rect(l, b - 2 * r, l + 2 * r, b), 90f, 90f, false)
            lineTo(l, t + r); arcTo(Rect(l, t, l + 2 * r, t + 2 * r), 180f, 90f, false)
            close()
        }
        val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
        val n = if (segments in 2..12) segments else 1
        val len = measure.length / n
        val gap = if (n == 1) 0f else 4.dp.toPx()
        fun piece(from: Float, to: Float, c: Color) {
            if (to <= from) return
            val p = Path()
            measure.getSegment(from, to, p, true)
            drawPath(p, c, style = Stroke(stroke))
        }
        val done = progress.coerceIn(0f, 1f) * measure.length
        repeat(n) { i ->
            val a = i * len + gap / 2
            val b = (i + 1) * len - gap / 2
            val cut = done.coerceIn(a, b)
            piece(cut, b, track)
            piece(a, cut, color)
        }
    }
}
