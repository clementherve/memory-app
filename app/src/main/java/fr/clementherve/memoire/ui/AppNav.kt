package fr.clementherve.memoire.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import fr.clementherve.memoire.MemoireApp
import fr.clementherve.memoire.R
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.ui.home.HomeScreen
import fr.clementherve.memoire.ui.packs.PackDetailScreen
import fr.clementherve.memoire.ui.packs.PacksScreen
import fr.clementherve.memoire.ui.session.SessionScreen
import fr.clementherve.memoire.ui.settings.AboutScreen
import fr.clementherve.memoire.ui.settings.SettingsScreen
import fr.clementherve.memoire.ui.stats.StatsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", R.string.nav_today, Icons.Outlined.Home),
    Tab("packs", R.string.nav_packs, Icons.Outlined.Style),
    Tab("stats", R.string.nav_progress, Icons.Outlined.Insights),
    Tab("settings", R.string.nav_settings, Icons.Outlined.Settings),
)

@Composable
fun AppNav(app: MemoireApp) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") {
                HomeScreen(app.repository, app.updater, onStart = { minutes -> nav.navigate("session/$minutes") })
            }
            composable("packs") { PacksScreen(app.repository, onOpen = { id -> nav.navigate("pack/$id") }) }
            composable("pack/{packId}") { backStack ->
                PackDetailScreen(
                    app.repository,
                    packId = backStack.arguments?.getString("packId").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable("stats") { StatsScreen(app.repository) }
            composable("settings") { SettingsScreen(app.repository, app.updater, onAbout = { nav.navigate("about") }) }
            composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
            composable(
                "session/{minutes}",
                arguments = listOf(navArgument("minutes") { type = NavType.IntType }),
            ) { backStack ->
                SessionScreen(
                    app = app,
                    minutes = backStack.arguments?.getInt("minutes") ?: 10,
                    onExit = { nav.popBackStack() },
                )
            }
        }
    }
}

/** Loads data off the main thread, again whenever the repository records a change. */
@Composable
fun <T> rememberLoaded(repository: Repository, load: () -> T): State<T?> {
    val revision by repository.changes.collectAsState()
    // Keeps the previous value while reloading, so screens do not flash empty.
    val state = remember { mutableStateOf<T?>(null) }
    LaunchedEffect(revision) {
        state.value = withContext(Dispatchers.IO) { load() }
    }
    return state
}
