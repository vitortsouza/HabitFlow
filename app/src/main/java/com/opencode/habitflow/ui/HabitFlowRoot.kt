package com.opencode.habitflow.ui

import android.widget.Toast
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.opencode.habitflow.ui.screens.ArchivedScreen
import com.opencode.habitflow.ui.screens.BadHabitDetailScreen
import com.opencode.habitflow.ui.screens.BadHabitEditScreen
import com.opencode.habitflow.ui.screens.HabitDetailScreen
import com.opencode.habitflow.ui.screens.HabitEditScreen
import com.opencode.habitflow.ui.screens.HomeScreen
import com.opencode.habitflow.ui.screens.ProgressScreen
import com.opencode.habitflow.ui.screens.SettingsScreen
import com.opencode.habitflow.ui.theme.ThemeMode

private const val ROUTE_TODAY = "today"
private const val ROUTE_PROGRESS = "progress"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_EDIT = "edit"
private const val ROUTE_EDIT_ID = "edit/{id}"
private const val ROUTE_HABIT = "habit/{id}"
private const val ROUTE_BAD_EDIT = "badHabitEdit?badHabitId={badHabitId}"
private const val ROUTE_BAD = "badHabit/{id}"
private const val ROUTE_ARCHIVED = "archived"

@Composable
fun HabitFlowRoot(viewModel: HabitViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val appIcon by viewModel.appIcon.collectAsStateWithLifecycle()
    val lockEnabled by viewModel.lockEnabled.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val isTopLevel = route == ROUTE_TODAY || route == ROUTE_PROGRESS || route == ROUTE_SETTINGS
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isTopLevel) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == ROUTE_TODAY,
                        onClick = { navigateTopLevel(navController, ROUTE_TODAY) },
                        icon = { Icon(Icons.Rounded.Today, contentDescription = null) },
                        label = { Text("Hoje") },
                        colors = navItemColors(),
                    )
                    NavigationBarItem(
                        selected = route == ROUTE_PROGRESS,
                        onClick = { navigateTopLevel(navController, ROUTE_PROGRESS) },
                        icon = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                        label = { Text("Progresso") },
                        colors = navItemColors(),
                    )
                    NavigationBarItem(
                        selected = route == ROUTE_SETTINGS,
                        onClick = { navigateTopLevel(navController, ROUTE_SETTINGS) },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        label = { Text("Ajustes") },
                        colors = navItemColors(),
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_TODAY,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(ROUTE_TODAY) {
                HomeScreen(
                    state = state,
                    appEmoji = appIcon.emoji,
                    onToggle = viewModel::toggleHabit,
                    onAddHabit = { navController.navigate(ROUTE_EDIT) },
                    onOpenHabit = { navController.navigate("habit/$it") },
                    onOpenBadHabit = { navController.navigate("badHabit/$it") },
                    onAddBadHabit = { navController.navigate(ROUTE_BAD_EDIT) },
                    onMoveHabitUp = viewModel::moveHabitUp,
                    onMoveHabitDown = viewModel::moveHabitDown,
                    onMoveHabitToTop = viewModel::moveHabitToTop,
                    onMoveHabitToBottom = viewModel::moveHabitToBottom,
                )
            }
            composable(ROUTE_PROGRESS) {
                ProgressScreen(
                    state = state,
                    onHabitClick = { navController.navigate("habit/$it") },
                    onBadHabitClick = { navController.navigate("badHabit/$it") },
                    onAddHabit = { navController.navigate(ROUTE_EDIT) },
                )
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeMode = viewModel::setThemeMode,
                    onExport = { uri ->
                        viewModel.exportBackup(uri) { message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    },
                    onImport = { uri ->
                        viewModel.importBackup(uri) { message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    },
                    onDeleteAll = {
                        viewModel.deleteAllData {
                            Toast.makeText(context, "Todos os dados foram apagados", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenArchived = { navController.navigate(ROUTE_ARCHIVED) },
                    archivedCount = state.archivedHabits.size + state.archivedBadHabits().size,
                    appEmoji = appIcon.emoji,
                    appIcon = appIcon,
                    onAppIcon = viewModel::setAppIcon,
                    lockEnabled = lockEnabled == true,
                    onLockChange = viewModel::setLockEnabled,
                )
            }
            composable(ROUTE_EDIT) {
                HabitEditScreen(
                    habitId = null,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onSave = { habit, times ->
                        viewModel.saveHabit(habit, times) { navController.popBackStack() }
                    },
                    onAddIcon = viewModel::addIcon,
                    onRenameIcon = { icon, newEmoji, result ->
                        viewModel.renameIcon(icon.id, newEmoji, result)
                    },
                    onDeleteIcon = viewModel::deleteIcon,
                )
            }
            composable(
                route = ROUTE_EDIT_ID,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                HabitEditScreen(
                    habitId = id,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onSave = { habit, times ->
                        viewModel.saveHabit(habit, times) { navController.popBackStack() }
                    },
                    onAddIcon = viewModel::addIcon,
                    onRenameIcon = { icon, newEmoji, result ->
                        viewModel.renameIcon(icon.id, newEmoji, result)
                    },
                    onDeleteIcon = viewModel::deleteIcon,
                )
            }
            composable(
                route = ROUTE_HABIT,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                HabitDetailScreen(
                    habitId = id,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("edit/$it") },
                    onToggle = viewModel::toggleHabit,
                    onSetCount = { habitId, count -> viewModel.setCount(habitId, count) },
                    onSaveJournal = { habitId, note, mood ->
                        viewModel.saveJournal(habitId, note, mood)
                    },
                    onDelete = { habitId ->
                        viewModel.deleteHabit(habitId) { navController.popBackStack() }
                    },
                    onArchive = { habitId, archived ->
                        viewModel.archiveHabit(habitId, archived) { navController.popBackStack() }
                    },
                )
            }
            composable(
                route = ROUTE_BAD_EDIT,
                arguments = listOf(navArgument("badHabitId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }),
            ) { entry ->
                val rawId = entry.arguments?.getLong("badHabitId") ?: -1L
                val badHabitId = rawId.takeIf { it > 0 }
                BadHabitEditScreen(
                    badHabitId = badHabitId,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onSave = { badHabit ->
                        viewModel.saveBadHabit(badHabit) { savedId ->
                            navController.popBackStack()
                            if (badHabit.id == 0L) navController.navigate("badHabit/$savedId")
                        }
                    },
                    onAddIcon = viewModel::addIcon,
                    onRenameIcon = { icon, newEmoji, result ->
                        viewModel.renameIcon(icon.id, newEmoji, result)
                    },
                    onDeleteIcon = viewModel::deleteIcon,
                )
            }
            composable(
                route = ROUTE_BAD,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                BadHabitDetailScreen(
                    badHabitId = id,
                    state = state,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("badHabitEdit?badHabitId=$it") },
                    onDelete = { badHabitId ->
                        viewModel.deleteBadHabit(badHabitId) { navController.popBackStack() }
                    },
                    onArchive = { badHabitId, archived ->
                        viewModel.archiveBadHabit(badHabitId, archived) { navController.popBackStack() }
                    },
                    onRelapse = viewModel::registerRelapse,
                    onUpdateRelapse = { viewModel.updateRelapse(it) },
                    onDeleteRelapse = viewModel::deleteRelapse,
                    onRegisterUrge = viewModel::registerUrge,
                    onDeleteUrge = viewModel::deleteUrge,
                )
            }
            composable(ROUTE_ARCHIVED) {
                ArchivedScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onRestoreHabit = { viewModel.restoreHabit(it) {} },
                    onDeleteHabit = { viewModel.deleteHabit(it) {} },
                    onRestoreBadHabit = { viewModel.archiveBadHabit(it, false) {} },
                    onDeleteBadHabit = { viewModel.deleteBadHabit(it) {} },
                )
            }
        }
    }
}

private fun navigateTopLevel(
    navController: NavHostController,
    route: String,
) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.primary,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)
