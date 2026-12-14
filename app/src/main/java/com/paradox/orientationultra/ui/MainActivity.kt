package com.paradox.orientationultra.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.paradox.orientationultra.AppContainer
import com.paradox.orientationultra.appContainer
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.ui.apps.AppsScreen
import com.paradox.orientationultra.ui.diagnostics.DiagnosticsScreen
import com.paradox.orientationultra.ui.home.HomeScreen
import com.paradox.orientationultra.ui.onboarding.OnboardingScreen
import com.paradox.orientationultra.ui.settings.SettingsScreen
import com.paradox.orientationultra.ui.theme.OrientationUltraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = appContainer
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = settings
            if (s == null) {
                Box(Modifier.fillMaxSize())
            } else {
                OrientationUltraTheme(themeMode = s.themeMode) {
                    AppRoot(container, s)
                }
            }
        }
    }

    companion object {
        const val EXTRA_FROM_TILE = "from_tile"
    }
}

private enum class Dest(val route: String, val label: String) {
    Home("home", "Control"),
    Apps("apps", "App rules"),
    Settings("settings", "Settings"),
}

@Composable
private fun AppRoot(container: AppContainer, settings: UserSettings) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { container.permissions.refresh() }

    if (!settings.onboardingDone) {
        OnboardingScreen(container)
        return
    }

    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (route != "diagnostics") {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Dest.entries.forEach { dest ->
                        NavigationBarItem(
                            selected = route == dest.route,
                            onClick = {
                                nav.navigate(dest.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    when (dest) {
                                        Dest.Home -> Icons.Rounded.Home
                                        Dest.Apps -> Icons.Rounded.Apps
                                        Dest.Settings -> Icons.Rounded.Settings
                                    },
                                    contentDescription = null,
                                )
                            },
                            label = { Text(dest.label) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Dest.Home.route, modifier = Modifier.padding(padding)) {
            composable(Dest.Home.route) { HomeScreen(container, settings, onOpenApps = { nav.navigate(Dest.Apps.route) }) }
            composable(Dest.Apps.route) { AppsScreen(container, settings) }
            composable(Dest.Settings.route) { SettingsScreen(container, settings, onOpenDiagnostics = { nav.navigate("diagnostics") }) }
            composable("diagnostics") { DiagnosticsScreen(container, settings, onBack = { nav.popBackStack() }) }
        }
    }
}
