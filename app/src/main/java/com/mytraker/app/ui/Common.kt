package com.mytraker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun LocalDate.show(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(
    title: String, onBack: (() -> Unit)? = null, start: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) = CenterAlignedTopAppBar(
    title = {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    },
    navigationIcon = { if (onBack != null) IconAction(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) else start() },
    actions = actions,
    colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background,
    ),
)

@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit) =
    IconButton(onClick) { Icon(icon, label) }

@Composable
fun <T> Choice(options: List<Pair<T, String>>, value: T, modifier: Modifier = Modifier, enabled: Boolean = true, onChange: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier) {
        options.forEachIndexed { i, (v, text) ->
            SegmentedButton(
                selected = v == value, onClick = { onChange(v) }, enabled = enabled || v == value, icon = {},
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(text, maxLines = 1) }
        }
    }
}

@Composable
fun Swatch(color: Int, size: Dp = 12.dp) = Box(Modifier.size(size).background(Color(color), RoundedCornerShape(3.dp)))

@Composable
fun vector(id: Int): ImageVector = ImageVector.vectorResource(id)
