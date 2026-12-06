package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.*
import com.example.ui.theme.PerfectSimulatorTheme
import com.example.ui.viewmodel.SimulatorViewModel

private data class NavDest(val route: String, val label: String, val icon: ImageVector)

private val TopNavItems = listOf(
    NavDest("home", "Home", Icons.Default.Home),
    NavDest("designer", "Designer", Icons.Default.DeveloperBoard),
    NavDest("library", "Library", Icons.Default.Memory),
    NavDest("instruments", "Scope", Icons.Default.ShowChart),
    NavDest("calculators", "Calc", Icons.Default.Calculate),
    NavDest("projects", "Projects", Icons.Default.Folder),
    NavDest("settings", "Settings", Icons.Default.Settings)
)

@Composable
fun PerfectSimulatorApp(viewModel: SimulatorViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
    val simHistory by viewModel.simHistory.collectAsStateWithLifecycle()
    val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.dismissBanner()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    PerfectSimulatorTheme(themeMode = settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            modifier = Modifier.testTag("bottom_nav_bar")
                        ) {
                            TopNavItems.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateTo(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1) },
                                    alwaysShowLabel = false,
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail) {
                        NavigationRail(modifier = Modifier.testTag("side_nav_rail")) {
                            Spacer(Modifier.height(8.dp))
                            TopNavItems.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateTo(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        composable("home") {
                            HomeScreen(
                                activeProject = uiState.activeProject,
                                recentProjects = savedProjects,
                                onNewBlankProject = { name ->
                                    viewModel.createNewBlankProject(name)
                                    navigateTo("designer")
                                },
                                onOpenDesigner = { navigateTo("designer") },
                                onOpenTemplate = { tpl, mode ->
                                    viewModel.loadTemplate(tpl)
                                    viewModel.setSimMode(mode)
                                    navigateTo("designer")
                                },
                                onOpenProject = { proj ->
                                    viewModel.loadProject(proj)
                                    navigateTo("designer")
                                },
                                onNavigateRoute = { navigateTo(it) }
                            )
                        }

                        composable("designer") {
                            DesignerScreen(
                                viewModel = viewModel,
                                uiState = uiState,
                                settings = settings,
                                onNavigateToScope = { navigateTo("instruments") }
                            )
                        }

                        composable("library") {
                            ComponentLibraryScreen(
                                customPresets = customPresets,
                                onPlaceComponent = { typeId, preset ->
                                    viewModel.addComponentToCanvas(typeId, preset = preset)
                                    navigateTo("designer")
                                },
                                onCreateCustomPlugin = { name, prefix, cat, pins, res ->
                                    viewModel.registerCustomPlugin(name, prefix, cat, pins, res)
                                }
                            )
                        }

                        composable("instruments") {
                            InstrumentsScreen(
                                project = uiState.activeProject,
                                simulationResult = uiState.simulationResult,
                                onRunMode = { mode -> viewModel.runSimulation(mode) },
                                onExportWaveformCsv = { viewModel.exportAndShare(com.example.ui.viewmodel.ExportFormat.CSV) }
                            )
                        }

                        composable("calculators") {
                            CalculatorsScreen()
                        }

                        composable("projects") {
                            ProjectsScreen(
                                activeProject = uiState.activeProject,
                                projects = savedProjects,
                                history = simHistory,
                                onOpenProject = { proj ->
                                    viewModel.loadProject(proj)
                                    navigateTo("designer")
                                },
                                onLoadTemplate = { tpl ->
                                    viewModel.loadTemplate(tpl)
                                    navigateTo("designer")
                                },
                                onCreateNew = { name, folder ->
                                    viewModel.createNewBlankProject(name, folder)
                                    navigateTo("designer")
                                },
                                onDuplicate = { viewModel.duplicateProject(it) },
                                onDelete = { viewModel.deleteProject(it) },
                                onExportProject = { viewModel.exportAndShare(it) },
                                onImportJson = { json ->
                                    viewModel.importProjectJson(json)
                                    navigateTo("designer")
                                },
                                onRenameActive = { name, folder -> viewModel.renameActiveProject(name, folder) }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                settings = settings,
                                simConfig = uiState.simConfig,
                                onSetTheme = { viewModel.setThemeMode(it) },
                                onSetStandard = { viewModel.setSymbolStandard(it) },
                                onSetElectronFlow = { viewModel.setElectronFlow(it) },
                                onSetShowGrid = { viewModel.setShowGrid(it) },
                                onSetSnapGrid = { viewModel.setSnapToGrid(it) },
                                onSetAutosave = { viewModel.setAutosave(it) },
                                onUpdateSimConfig = { viewModel.updateSimConfig(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
