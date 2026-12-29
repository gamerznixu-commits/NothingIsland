package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.CalibrationScreen
import com.example.ui.screens.EdgeLightStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ThemesAndAppsScreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NothingRed
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SecondaryInk
import com.example.ui.theme.SignalWhite
import com.example.ui.theme.SurfaceMatte

const val ROUTE_HOME = "home"
const val ROUTE_CALIBRATION = "calibration"
const val ROUTE_STUDIO = "studio"
const val ROUTE_RULES = "rules"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopTabs = listOf(
    NavTab(ROUTE_HOME, "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavTab(ROUTE_CALIBRATION, "Calibrate", Icons.Rounded.Tune, Icons.Outlined.Tune),
    NavTab(ROUTE_STUDIO, "Glow", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTab(ROUTE_RULES, "Rules", Icons.Rounded.Widgets, Icons.Outlined.Widgets)
)

@Composable
fun NothingIslandRoot(viewModel: MainViewModel) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val runtime by viewModel.runtime.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val appsLoading by viewModel.appsLoading.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: ROUTE_HOME

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                NavigationRail(
                    containerColor = SurfaceMatte,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    TopTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = SignalWhite,
                                selectedTextColor = SignalWhite,
                                indicatorColor = NothingRed,
                                unselectedIconColor = SecondaryInk,
                                unselectedTextColor = SecondaryInk
                            ),
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AppNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        config = config,
                        runtime = runtime,
                        installedApps = installedApps,
                        appsLoading = appsLoading,
                        onNavigate = ::navigateTo
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianBlack,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = SurfaceMatte,
                        tonalElevation = 0.dp,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        TopTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalWhite,
                                    selectedTextColor = SignalWhite,
                                    indicatorColor = NothingRed,
                                    unselectedIconColor = SecondaryInk,
                                    unselectedTextColor = SecondaryInk
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AppNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        config = config,
                        runtime = runtime,
                        installedApps = installedApps,
                        appsLoading = appsLoading,
                        onNavigate = ::navigateTo
                    )
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(
    navController: androidx.navigation.NavHostController,
    viewModel: MainViewModel,
    config: com.example.data.IslandConfig,
    runtime: com.example.data.IslandRuntimeState,
    installedApps: List<com.example.data.InstalledAppInfo>,
    appsLoading: Boolean,
    onNavigate: (String) -> Unit
) {
    NavHost(navController = navController, startDestination = ROUTE_HOME) {
        composable(ROUTE_HOME) {
            HomeScreen(
                config = config,
                runtime = runtime,
                onToggleOverlay = viewModel::setOverlayEnabled,
                onTestEdgeLight = { viewModel.testEdgeLight() },
                onOpenCalibration = { onNavigate(ROUTE_CALIBRATION) },
                onOpenStudio = { onNavigate(ROUTE_STUDIO) },
                onPreviewEvent = viewModel::previewEventOnPill
            )
        }
        composable(ROUTE_CALIBRATION) {
            CalibrationScreen(
                config = config,
                runtime = runtime,
                onUpdateConfig = viewModel::updateConfig,
                onResetPreset = viewModel::resetNothingPhone3aCalibration
            )
        }
        composable(ROUTE_STUDIO) {
            EdgeLightStudioScreen(
                config = config,
                runtime = runtime,
                onUpdateConfig = viewModel::updateConfig,
                onTestEdgeLight = { viewModel.testEdgeLight() },
                onOpenAppsTab = { onNavigate(ROUTE_RULES) }
            )
        }
        composable(ROUTE_RULES) {
            ThemesAndAppsScreen(
                config = config,
                installedApps = installedApps,
                appsLoading = appsLoading,
                onUpdateConfig = viewModel::updateConfig,
                onToggleAppEnabled = viewModel::toggleAppEnabled,
                onSetAppColor = viewModel::setAppCustomColor,
                onToggleQuickLaunch = viewModel::toggleQuickLaunchApp
            )
        }
    }
}
