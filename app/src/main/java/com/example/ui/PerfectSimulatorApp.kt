package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.simulation.SimulationMode
import com.example.ui.screens.*
import com.example.ui.theme.PerfectSimulatorTheme
import com.example.ui.viewmodel.ExportFormat
import com.example.ui.viewmodel.SimulatorViewModel

private data class NavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PrimaryBottomNavItems = listOf(
    NavDest("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavDest("designer", "Design", Icons.Filled.DeveloperBoard, Icons.Outlined.DeveloperBoard),
    NavDest("library", "Parts", Icons.Filled.Memory, Icons.Outlined.Memory),
    NavDest("calculators", "Tools", Icons.Filled.Calculate, Icons.Outlined.Calculate),
    NavDest("projects", "Files", Icons.Filled.Folder, Icons.Outlined.Folder)
)

private val RailNavItems = PrimaryBottomNavItems + listOf(
    NavDest("converters", "Converters", Icons.Filled.SwapHoriz, Icons.Outlined.SwapHoriz),
    NavDest("instruments", "Scope", Icons.Filled.Timeline, Icons.Outlined.Timeline),
    NavDest("dictionary", "Dictionary", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    NavDest("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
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
    var projectsInitialTab by remember { mutableIntStateOf(0) }
    var pendingCalcToolId by remember { mutableStateOf<String?>(null) }
    var pendingConvToolId by remember { mutableStateOf<String?>(null) }
    var pendingDictQuery by remember { mutableStateOf<String?>(null) }
    var pendingPartQuery by remember { mutableStateOf<String?>(null) }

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
                    if (!useRail && currentRoute != "settings") {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            tonalElevation = 2.dp,
                            modifier = Modifier.testTag("bottom_nav_bar")
                        ) {
                            PrimaryBottomNavItems.forEach { dest ->
                                val selected = currentRoute == dest.route ||
                                    (dest.route == "calculators" && currentRoute == "converters")
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (dest.route == "projects") projectsInitialTab = 0
                                        navigateTo(dest.route)
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            dest.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    alwaysShowLabel = true,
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
                            RailNavItems.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (dest.route == "projects") projectsInitialTab = 0
                                        navigateTo(dest.route)
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            dest.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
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
                                favoriteToolKeys = settings.favoriteToolKeys,
                                recentTools = settings.recentTools,
                                onOpenToolKey = { key ->
                                    if (key.startsWith("conv:")) {
                                        pendingConvToolId = key.removePrefix("conv:")
                                        navigateTo("converters")
                                    } else {
                                        pendingCalcToolId = key.removePrefix("calc:")
                                        navigateTo("calculators")
                                    }
                                },
                                onOpenSearchHit = { hit ->
                                    when (hit.kind) {
                                        com.example.domain.reference.GlobalSearchKind.CALCULATOR -> {
                                            pendingCalcToolId = hit.payloadId
                                            navigateTo("calculators")
                                        }
                                        com.example.domain.reference.GlobalSearchKind.CONVERTER -> {
                                            pendingConvToolId = hit.payloadId
                                            navigateTo("converters")
                                        }
                                        com.example.domain.reference.GlobalSearchKind.TEMPLATE -> {
                                            val tpl = com.example.domain.registry.CircuitTemplates.getAllTemplates()
                                                .firstOrNull { it.id == hit.payloadId }
                                            if (tpl != null) {
                                                viewModel.loadTemplate(tpl)
                                                navigateTo("designer")
                                            }
                                        }
                                        com.example.domain.reference.GlobalSearchKind.DICTIONARY -> {
                                            pendingDictQuery = hit.payloadId
                                            navigateTo("dictionary")
                                        }
                                        com.example.domain.reference.GlobalSearchKind.COMPONENT -> {
                                            pendingPartQuery = hit.payloadId
                                            navigateTo("library")
                                        }
                                    }
                                },
                                onClearRecentTools = { viewModel.clearRecentTools() },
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
                                onOpenTemplatesGallery = {
                                    projectsInitialTab = 1
                                    navigateTo("projects")
                                },
                                onNavigateRoute = { navigateTo(it) }
                            )
                        }

                        composable("designer") {
                            DesignerScreen(
                                viewModel = viewModel,
                                uiState = uiState,
                                settings = settings,
                                onNavigateToScope = { navigateTo("instruments") },
                                onNavigateToSettings = { navigateTo("settings") }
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
                                },
                                initialQuery = pendingPartQuery,
                                onInitialQueryConsumed = { pendingPartQuery = null }
                            )
                        }

                        composable("instruments") {
                            InstrumentsScreen(
                                project = uiState.activeProject,
                                simulationResult = uiState.simulationResult,
                                onRunMode = { mode -> viewModel.runSimulation(mode) },
                                onExportWaveformCsv = { viewModel.exportAndShare(ExportFormat.CSV) },
                                onBack = {
                                    if (!navController.popBackStack()) navigateTo("designer")
                                },
                                simConfig = uiState.simConfig,
                                onUpdateSimConfig = { cfg -> viewModel.updateSimConfig(cfg) }
                            )
                        }

                        composable("calculators") {
                            CalculatorsScreen(
                                onOpenBessTemplate = { tpl ->
                                    viewModel.loadTemplate(tpl)
                                    viewModel.setSimMode(SimulationMode.TRANSIENT)
                                    navigateTo("designer")
                                },
                                onSwitchToConverters = { navigateTo("converters") },
                                activeSimResult = uiState.simulationResult,
                                activeProject = uiState.activeProject,
                                currency = settings.currency,
                                onSetCurrency = { viewModel.setCurrency(it) },
                                favoriteToolKeys = settings.favoriteToolKeys,
                                onToggleFavoriteTool = { viewModel.toggleFavoriteTool(it) },
                                favoriteIcIds = settings.favoriteIcIds,
                                onToggleFavoriteIc = { viewModel.toggleFavoriteIc(it) },
                                savedLabPresets = settings.savedLabPresets,
                                onSaveLabPreset = { k, l, s, d -> viewModel.saveLabPreset(k, l, s, d) },
                                onDeleteLabPreset = { viewModel.deleteLabPreset(it) },
                                onRecordRecentTool = { key, title -> viewModel.recordRecentTool(key, title) },
                                initialToolId = pendingCalcToolId,
                                onInitialToolConsumed = { pendingCalcToolId = null }
                            )
                        }

                        composable("converters") {
                            ConvertersScreen(
                                onSwitchToCalculators = { navigateTo("calculators") },
                                currency = settings.currency,
                                onSetCurrency = { viewModel.setCurrency(it) },
                                favoriteToolKeys = settings.favoriteToolKeys,
                                onToggleFavoriteTool = { viewModel.toggleFavoriteTool(it) },
                                onRecordRecentTool = { key, title -> viewModel.recordRecentTool(key, title) },
                                initialToolId = pendingConvToolId,
                                onInitialToolConsumed = { pendingConvToolId = null }
                            )
                        }

                        composable("dictionary") {
                            DictionaryScreen(
                                onBack = {
                                    if (!navController.popBackStack()) navigateTo("home")
                                },
                                initialQuery = pendingDictQuery,
                                onInitialQueryConsumed = { pendingDictQuery = null },
                                bookmarkedIds = settings.bookmarkedDictionaryIds,
                                onToggleBookmark = { viewModel.toggleDictionaryBookmark(it) },
                                onOpenRelatedTool = { key ->
                                    if (key.startsWith("conv:")) {
                                        pendingConvToolId = key.removePrefix("conv:")
                                        navigateTo("converters")
                                    } else {
                                        pendingCalcToolId = key.removePrefix("calc:")
                                        navigateTo("calculators")
                                    }
                                }
                            )
                        }

                        composable("projects") {
                            ProjectsScreen(
                                activeProject = uiState.activeProject,
                                projects = savedProjects,
                                history = simHistory,
                                initialTab = projectsInitialTab,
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
                                onSaveProjectExport = { viewModel.saveDiagramToDevice(it) },
                                onImportJson = { json ->
                                    viewModel.importProjectJson(json)
                                    navigateTo("designer")
                                },
                                onRenameActive = { name, folder -> viewModel.renameActiveProject(name, folder) },
                                onMoveProjectToFolder = { proj, folder -> viewModel.moveProjectToFolder(proj, folder) },
                                onOpenSettings = { navigateTo("settings") }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                settings = settings,
                                simConfig = uiState.simConfig,
                                onSetTheme = { viewModel.setThemeMode(it) },
                                onSetStandard = { viewModel.setSymbolStandard(it) },
                                onSetCurrency = { viewModel.setCurrency(it) },
                                onSetElectronFlow = { viewModel.setElectronFlow(it) },
                                onSetShowGrid = { viewModel.setShowGrid(it) },
                                onSetSnapGrid = { viewModel.setSnapToGrid(it) },
                                onSetAutosave = { viewModel.setAutosave(it) },
                                onUpdateSimConfig = { viewModel.updateSimConfig(it) },
                                onRenameLabPreset = { id, label -> viewModel.renameLabPreset(id, label) },
                                onDeleteLabPreset = { viewModel.deleteLabPreset(it) },
                                onClearLabPresets = { viewModel.clearLabPresets(it) },
                                onImportLabPresets = { list -> viewModel.importLabPresets(list) },
                                onOpenLabPreset = { labKey ->
                                    pendingCalcToolId = labKey
                                    navigateTo("calculators")
                                },
                                onBack = {
                                    if (!navController.popBackStack()) navigateTo("home")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
