package com.mytraker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mytraker.app.data.Prefs
import com.mytraker.app.domain.HabitData
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

/** What every screen needs. [now] ticks each second, so read it only where it is drawn. */
class Ui(
    val vm: AppViewModel, val nav: NavController, val prefs: Prefs,
    val today: LocalDate, val now: State<Long>, val habits: List<HabitData>,
) {
    val active get() = habits.filter { !it.habit.archived }
    fun back() { nav.popBackStack() }
}

@Composable
fun Root(vm: AppViewModel, prefs: Prefs) {
    val owner = LocalLifecycleOwner.current
    val now = produceState(System.currentTimeMillis()) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                delay(1000 - value % 1000)
            }
        }
    }
    val today by remember { derivedStateOf { Instant.ofEpochMilli(now.value).atZone(ZoneId.systemDefault()).toLocalDate() } }
    val habits by vm.habits.collectAsState()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { m ->
            val r = snackbar.showSnackbar(m.text, if (m.undo != null) "Undo" else null, duration = if (m.undo != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.undo?.invoke()
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val loaded = habits ?: return@Surface
        val ui = Ui(vm, nav, prefs, today, now, loaded)
        Box {
            // People who already have habits go straight to them.
            val start = remember { if (!prefs.onboarded && loaded.isEmpty()) "quickstart" else "today" }
            NavHost(nav, start) {
                composable("quickstart") { QuickStartScreen(ui) }
                composable("today") { TodayScreen(ui) }
                composable("new") { NewHabitScreen(ui) }
                composable(
                    "edit?id={id}&suggestion={suggestion}",
                    listOf(
                        navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("suggestion") { type = NavType.StringType; nullable = true },
                    ),
                ) { EditScreen(ui, it.arguments!!.getLong("id"), it.arguments!!.getString("suggestion")) }
                composable("detail/{id}", listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    ui.habits.find { it.habit.id == e.arguments!!.getLong("id") }?.let { DetailScreen(ui, it) }
                }
                composable("reports") { ReportsScreen(ui) }
                composable("settings") { SettingsScreen(ui) }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
        }
    }
}
