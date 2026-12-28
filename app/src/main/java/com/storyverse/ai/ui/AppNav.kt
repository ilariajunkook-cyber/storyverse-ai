package com.storyverse.ai.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.storyverse.ai.ui.screens.AboutScreen
import com.storyverse.ai.ui.screens.DashboardScreen
import com.storyverse.ai.ui.screens.MediaLibraryScreen
import com.storyverse.ai.ui.screens.ProjectDetailScreen
import com.storyverse.ai.ui.screens.SettingsScreen
import com.storyverse.ai.ui.strings.LocalStrings
import com.storyverse.ai.ui.strings.stringsFor
import com.storyverse.ai.ui.theme.StoryVerseTheme

@Composable
fun StoryVerseApp(vm: AppViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val strings = stringsFor(settings.language)
    val dark = when (settings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val direction = if (settings.language.startsWith("en")) LayoutDirection.Ltr else LayoutDirection.Rtl

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides direction
    ) {
        StoryVerseTheme(darkTheme = dark) {
            val nav = rememberNavController()
            val backStack by nav.currentBackStackEntryAsState()
            val route = backStack?.destination?.route ?: "projects"

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = route == "projects" || route.startsWith("project/"),
                            onClick = {
                                nav.navigate("projects") {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.Home, contentDescription = null) },
                            label = { Text(strings.tabProjects) }
                        )
                        NavigationBarItem(
                            selected = route == "media",
                            onClick = {
                                nav.navigate("media") {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.List, contentDescription = null) },
                            label = { Text(strings.tabMedia) }
                        )
                        NavigationBarItem(
                            selected = route == "settings",
                            onClick = {
                                nav.navigate("settings") {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            label = { Text(strings.tabSettings) }
                        )
                        NavigationBarItem(
                            selected = route == "about",
                            onClick = {
                                nav.navigate("about") {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.Info, contentDescription = null) },
                            label = { Text(strings.tabAbout) }
                        )
                    }
                }
            ) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = "projects",
                    modifier = Modifier.padding(padding)
                ) {
                    composable("projects") {
                        DashboardScreen(vm = vm, onOpenProject = { id -> nav.navigate("project/$id") })
                    }
                    composable(
                        route = "project/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.LongType })
                    ) { entry ->
                        val id = entry.arguments?.getLong("id") ?: 0L
                        ProjectDetailScreen(vm = vm, projectId = id, onBack = { nav.popBackStack() })
                    }
                    composable("media") {
                        MediaLibraryScreen(vm = vm)
                    }
                    composable("settings") {
                        SettingsScreen(vm = vm)
                    }
                    composable("about") {
                        AboutScreen()
                    }
                }
            }
        }
    }
}
