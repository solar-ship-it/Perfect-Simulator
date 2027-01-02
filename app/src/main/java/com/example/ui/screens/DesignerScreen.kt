package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlin.math.ln
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt
import com.example.data.settings.UserSettings
import com.example.data.storage.BomExporter
import com.example.data.storage.DiagramExportStyle
import com.example.data.storage.SpiceNetlistCodec
import com.example.domain.model.DiagramSwitchHelper
import com.example.domain.model.PlacedComponent
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.DomainSimulators
import com.example.simulation.DrcSeverity
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.ui.canvas.EditorToolMode
import com.example.ui.canvas.SchematicCanvas
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import com.example.ui.viewmodel.ExportFormat
import com.example.ui.viewmodel.SimulatorUiState
import com.example.ui.viewmodel.SimulatorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignerScreen(
    viewModel: SimulatorViewModel,
    uiState: SimulatorUiState,
    settings: UserSettings,
    onNavigateToScope: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var showLibrarySheet by remember { mutableStateOf(false) }
    var tabletSidebarVisible by remember { mutableStateOf(true) }
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var showConsoleSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showAnnotationDialog by remember { mutableStateOf(false) }
    var showSheetDialog by remember { mutableStateOf(false) }
    var showWireBrushDialog by remember { mutableStateOf(false) }
    var showSpiceImportDialog by remember { mutableStateOf(false) }
    var showBomDialog by remember { mutableStateOf(false) }
    var showNetlistDialog by remember { mutableStateOf(false) }
    var showTemplatePickerDialog by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var exportStyle by remember { mutableStateOf(DiagramExportStyle.PRINT_LIGHT) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var lastAutoFittedKey by remember { mutableStateOf("") }
    val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()
    val baseCellPx = with(LocalDensity.current) { 18.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()

    fun showActionToast(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    fun triggerUndoWithToast() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.undo()
        showActionToast("Undid last change", "Redo") {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.redo()
        }
    }

    fun triggerRedoWithToast() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.redo()
        showActionToast("Redid change", "Undo") {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.undo()
        }
    }

    fun triggerAutoRoute() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val count = viewModel.autoRouteWiresManhattan()
        if (count > 0) {
            showActionToast("Auto-routed $count wires (Manhattan)", "Undo") {
                triggerUndoWithToast()
            }
        } else {
            showActionToast("No wires to route on this sheet")
        }
    }

    LaunchedEffect(uiState.activeProject.id, uiState.activeSheetId, canvasSize) {
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            val fitKey = "${uiState.activeProject.id}_${uiState.activeSheetId}"
            if (lastAutoFittedKey != fitKey) {
                lastAutoFittedKey = fitKey
                viewModel.fitToScreen(
                    viewportWidthPx = canvasSize.width.toFloat(),
                    viewportHeightPx = canvasSize.height.toFloat(),
                    baseCellPx = baseCellPx
                )
            }
        }
    }

    val saveAsPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        if (uri != null) viewModel.writeDiagramToUri(uri, ExportFormat.PNG, exportStyle)
    }
    val saveAsPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) viewModel.writeDiagramToUri(uri, ExportFormat.PDF, exportStyle)
    }

    val errCount = uiState.drcIssues.count { it.severity == DrcSeverity.ERROR || it.severity == DrcSeverity.WARNING }
    val singleSelectedComp = remember(uiState.activeProject, uiState.selectedComponentIds) {
        if (uiState.selectedComponentIds.size == 1) {
            val id = uiState.selectedComponentIds.first()
            uiState.activeProject.components.firstOrNull { it.instanceId == id }
        } else null
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Single Minimal Top Studio Bar
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Undo / Redo + Mode Pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            showLibrarySheet = !showLibrarySheet
                            tabletSidebarVisible = !tabletSidebarVisible
                        },
                        modifier = Modifier.testTag("toolbar_library_sidebar_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ViewSidebar,
                            contentDescription = "Toggle Component Library Sidebar",
                            tint = if (showLibrarySheet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { triggerUndoWithToast() }, enabled = uiState.canUndo, modifier = Modifier.testTag("toolbar_undo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { triggerRedoWithToast() }, enabled = uiState.canRedo, modifier = Modifier.testTag("toolbar_redo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    Box {
                        AssistChip(
                            onClick = { showModeMenu = true },
                            label = { Text(uiState.simConfig.mode.shortName, fontFamily = JetBrainsMonoFontFamily, maxLines = 1) },
                            modifier = Modifier.testTag("toolbar_sim_mode_chip")
                        )
                        DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }) {
                            SimulationMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.displayName) },
                                    onClick = {
                                        viewModel.setSimMode(mode)
                                        showModeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Right: Run / Stop + Save + Export + More
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (uiState.isAnimating) {
                        FilledTonalIconButton(
                            onClick = { viewModel.stopSimulation() },
                            modifier = Modifier.testTag("toolbar_stop_btn")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop Simulation", tint = labColors.faultColor)
                        }
                    }
                    FilledTonalButton(
                        onClick = { viewModel.runSimulation() },
                        enabled = !uiState.isSimulating,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("toolbar_run_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (uiState.isSimulating) "..." else "Run", maxLines = 1)
                    }

                    IconButton(onClick = { viewModel.saveCurrentProject() }, modifier = Modifier.testTag("toolbar_save_btn")) {
                        Icon(Icons.Default.Save, contentDescription = "Save Project")
                    }
                    IconButton(onClick = { showExportDialog = true }, modifier = Modifier.testTag("toolbar_export_btn")) {
                        Icon(Icons.Default.Share, contentDescription = "Save & Share PNG / PDF")
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.testTag("toolbar_more_btn")) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Canvas Tools")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Fit to Screen") },
                                leadingIcon = { Icon(Icons.Default.FitScreen, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.fitToScreen(
                                        viewportWidthPx = canvasSize.width.toFloat(),
                                        viewportHeightPx = canvasSize.height.toFloat(),
                                        baseCellPx = baseCellPx
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Zoom In") },
                                leadingIcon = { Icon(Icons.Default.ZoomIn, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.zoomBy(1.25f, canvasSize.width.toFloat(), canvasSize.height.toFloat())
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Zoom Out") },
                                leadingIcon = { Icon(Icons.Default.ZoomOut, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.zoomBy(0.8f, canvasSize.width.toFloat(), canvasSize.height.toFloat())
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Auto-Route Wires (Manhattan)") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.AltRoute, contentDescription = null) },
                                onClick = { showMoreMenu = false; triggerAutoRoute() },
                                modifier = Modifier.testTag("menu_auto_route_btn")
                            )
                            DropdownMenuItem(
                                text = { Text("Load Circuit Template") },
                                leadingIcon = { Icon(Icons.Default.DashboardCustomize, contentDescription = null) },
                                onClick = { showMoreMenu = false; showTemplatePickerDialog = true },
                                modifier = Modifier.testTag("menu_templates_btn")
                            )
                            DropdownMenuItem(
                                text = { Text("Bill of Materials (BOM)") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null) },
                                onClick = { showMoreMenu = false; showBomDialog = true },
                                modifier = Modifier.testTag("menu_bom_btn")
                            )
                            DropdownMenuItem(
                                text = { Text("Netlist & DRC Inspector") },
                                leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null) },
                                onClick = { showMoreMenu = false; showNetlistDialog = true },
                                modifier = Modifier.testTag("menu_netlist_btn")
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Export PNG / PDF / CSV / SPICE") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                onClick = { showMoreMenu = false; showExportDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Import SPICE Netlist (.cir)") },
                                leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null) },
                                onClick = { showMoreMenu = false; showSpiceImportDialog = true },
                                modifier = Modifier.testTag("menu_import_spice_btn")
                            )
                            DropdownMenuItem(
                                text = { Text("Add Text Note") },
                                onClick = { showMoreMenu = false; showAnnotationDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Wire Color & Rail Style") },
                                leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null) },
                                onClick = { showMoreMenu = false; showWireBrushDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Sheets (${uiState.activeProject.sheets.size})") },
                                onClick = { showMoreMenu = false; showSheetDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Auto-Number RefDes") },
                                onClick = { showMoreMenu = false; viewModel.autoRenumberComponents() }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Copy Selection") }, onClick = { showMoreMenu = false; viewModel.copySelected() })
                            DropdownMenuItem(text = { Text("Paste Clipboard") }, onClick = { showMoreMenu = false; viewModel.pasteClipboard() })
                            DropdownMenuItem(text = { Text("Align Horizontal") }, onClick = { showMoreMenu = false; viewModel.alignSelected(true) })
                            DropdownMenuItem(text = { Text("Group Selection") }, onClick = { showMoreMenu = false; viewModel.groupSelected() })
                            DropdownMenuItem(text = { Text("Ungroup Selection") }, onClick = { showMoreMenu = false; viewModel.ungroupSelected() })
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Studio Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = { showMoreMenu = false; onNavigateToSettings() }
                            )
                        }
                    }
                }
            }
        }

        // Workspace Area
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWideTablet = maxWidth >= 840.dp

            if (isWideTablet) {
                Row(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = tabletSidebarVisible,
                        enter = slideInHorizontally { -it } + fadeIn(),
                        exit = slideOutHorizontally { -it } + fadeOut()
                    ) {
                        Row(Modifier.fillMaxHeight()) {
                            Surface(
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .width(280.dp)
                                    .fillMaxHeight()
                                    .testTag("designer_library_sidebar")
                            ) {
                                QuickComponentPalettePanel(
                                    onPlaceComponent = { viewModel.addComponentToCanvas(it) },
                                    customPresets = customPresets,
                                    onPlacePreset = { preset ->
                                        viewModel.addComponentToCanvas(preset.baseTypeId, preset = preset)
                                    },
                                    onClose = { tabletSidebarVisible = false }
                                )
                            }
                            VerticalDivider()
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .onSizeChanged { canvasSize = it }
                        ) {
                            SchematicCanvas(
                                project = uiState.activeProject,
                                activeSheetId = uiState.activeSheetId,
                                toolMode = uiState.toolMode,
                                selectedComponentIds = uiState.selectedComponentIds,
                                selectedWireId = uiState.selectedWireId,
                                pendingWireStart = uiState.pendingWireStart,
                                simulationResult = uiState.simulationResult,
                                animationFrameIndex = uiState.animationFrameIndex,
                                animationPhase = uiState.animationPhase,
                                electronFlowMode = settings.electronFlowMode,
                                showGrid = settings.showGrid,
                                snapToGrid = settings.snapToGrid,
                                zoomScale = uiState.zoomScale,
                                panOffset = uiState.panOffset,
                                onZoomPanChange = { z, p -> viewModel.updateZoomPan(z, p) },
                                onSelectComponent = { id, multi -> viewModel.selectComponent(id, multi) },
                                onSelectWire = { id -> viewModel.selectWire(id) },
                                onPinTapped = { cid, pid -> viewModel.onPinTapped(cid, pid) },
                                onMoveComponent = { id, x, y -> viewModel.moveComponent(id, x, y) },
                                onCanvasTapEmpty = { _, _ -> viewModel.selectComponent(null, false) },
                                onToggleComponentPower = { id -> viewModel.toggleComponentPowerState(id) },
                                onSelectComponentsInRect = { x1, y1, x2, y2, add ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectComponentsInRect(x1, y1, x2, y2, add)
                                },
                                onMoveSelectedBy = { dx, dy -> viewModel.moveSelectedBy(dx, dy) },
                                onBeginMoveGesture = { viewModel.recordUndoSnapshot() },
                                showLiveNodeLabels = uiState.showLiveNodeLabels,
                                modifier = Modifier.fillMaxSize()
                            )
                            CanvasTopOverlayRow(
                                titleText = when {
                                    uiState.pendingWireStart != null -> "Tap target pin to connect"
                                    uiState.toolMode == EditorToolMode.WIRE -> "Wire mode: tap two pins"
                                    uiState.toolMode == EditorToolMode.PROBE -> "Probe mode: tap any wire"
                                    uiState.toolMode == EditorToolMode.MULTI_SELECT -> "Marquee: drag box to select group"
                                    else -> uiState.activeProject.name
                                },
                                isWireHint = uiState.toolMode == EditorToolMode.WIRE || uiState.toolMode == EditorToolMode.PROBE || uiState.toolMode == EditorToolMode.MULTI_SELECT,
                                zoomScale = uiState.zoomScale,
                                onZoomIn = { viewModel.zoomBy(1.25f, canvasSize.width.toFloat(), canvasSize.height.toFloat()) },
                                onZoomOut = { viewModel.zoomBy(0.8f, canvasSize.width.toFloat(), canvasSize.height.toFloat()) },
                                onFitToScreen = {
                                    viewModel.fitToScreen(
                                        viewportWidthPx = canvasSize.width.toFloat(),
                                        viewportHeightPx = canvasSize.height.toFloat(),
                                        baseCellPx = baseCellPx
                                    )
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            )
                            val probedWire = uiState.selectedWireId?.let { id ->
                                uiState.activeProject.wires.firstOrNull { it.id == id }
                            }
                            if (probedWire != null && (uiState.toolMode == EditorToolMode.PROBE || uiState.simulationResult != null)) {
                                WireProbeReadoutPill(
                                    wire = probedWire,
                                    simulationResult = uiState.simulationResult,
                                    animationFrameIndex = uiState.animationFrameIndex,
                                    onDismiss = { viewModel.selectWire(null) },
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 10.dp, top = 58.dp)
                                )
                            }
                            if (uiState.selectedComponentIds.isNotEmpty() || (uiState.toolMode == EditorToolMode.MULTI_SELECT && uiState.clipboardComponents.isNotEmpty())) {
                                SelectionActionBar(
                                    selectedCount = uiState.selectedComponentIds.size,
                                    canPaste = uiState.clipboardComponents.isNotEmpty(),
                                    onCopy = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.copySelected()
                                        showActionToast("Copied ${uiState.selectedComponentIds.size} part(s)")
                                    },
                                    onPaste = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.pasteClipboard()
                                        showActionToast("Pasted selection", "Undo") { triggerUndoWithToast() }
                                    },
                                    onDuplicate = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.duplicateSelected()
                                        showActionToast("Duplicated selection", "Undo") { triggerUndoWithToast() }
                                    },
                                    onRotate = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.rotateSelected()
                                    },
                                    onDelete = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.deleteSelection()
                                        showActionToast("Deleted selection", "Undo") { triggerUndoWithToast() }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = 10.dp, top = 58.dp)
                                )
                            }
                            FloatingCanvasDock(
                                toolMode = uiState.toolMode,
                                errCount = errCount,
                                showConsole = showConsoleSheet,
                                showLiveNodeLabels = uiState.showLiveNodeLabels,
                                onSetToolMode = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setToolMode(it)
                                },
                                onToggleLiveNodeLabels = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleLiveNodeLabels()
                                },
                                onAutoRoute = { triggerAutoRoute() },
                                onNavigateToScope = onNavigateToScope,
                                onToggleConsole = { showConsoleSheet = !showConsoleSheet },
                                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                            )
                            if (singleSelectedComp != null) {
                                LiveTuneSliderPill(
                                    comp = singleSelectedComp,
                                    onValueChange = { key, value ->
                                        viewModel.updateComponentParamLive(singleSelectedComp.instanceId, key, value)
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 12.dp, vertical = 70.dp)
                                )
                            } else if (uiState.toolMode == EditorToolMode.WIRE || uiState.activeWireColorArgb != null || uiState.activeWireLabel.isNotBlank()) {
                                ActiveWireBrushPill(
                                    label = uiState.activeWireLabel,
                                    colorArgb = uiState.activeWireColorArgb,
                                    onClick = { showWireBrushDialog = true },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(12.dp)
                                )
                            }
                            if (singleSelectedComp != null && DiagramSwitchHelper.isControllable(singleSelectedComp)) {
                                DiagramPowerToggleButton(
                                    comp = singleSelectedComp,
                                    onToggle = { viewModel.toggleComponentPowerState(singleSelectedComp.instanceId) },
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                                )
                            }
                        }
                        if (showConsoleSheet) {
                            HorizontalDivider()
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().height(185.dp)) {
                                SimulationConsolePanel(
                                    uiState = uiState,
                                    electronFlowMode = settings.electronFlowMode,
                                    onToggleElectronFlow = { viewModel.setElectronFlow(it) },
                                    onTogglePlayPause = { viewModel.togglePlayPause() },
                                    onStep = { viewModel.stepAnimation(it) },
                                    onSpeedChange = { viewModel.setAnimationSpeed(it) },
                                    onSelectComponent = { viewModel.selectComponent(it, false) },
                                    onAutoFixDrc = { issue ->
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val msg = viewModel.applyDrcAutoFix(issue)
                                        if (msg != null) showActionToast(msg, "Undo") { triggerUndoWithToast() }
                                    },
                                    onAutoFixAllDrc = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val n = viewModel.autoFixAllDrc()
                                        if (n > 0) showActionToast("Auto-fixed $n DRC issue(s)", "Undo") { triggerUndoWithToast() }
                                    },
                                    onOpenNetlist = { showNetlistDialog = true }
                                )
                            }
                        }
                    }
                    VerticalDivider()
                    Surface(tonalElevation = 2.dp, modifier = Modifier.width(270.dp).fillMaxHeight()) {
                        PropertiesInspectorPanel(
                            uiState = uiState,
                            onUpdateComponent = { id, ref, lbl, rot, col, num, str -> viewModel.updateComponentProperties(id, ref, lbl, rot, col, num, str) },
                            onUpdateWire = { id, net, col, applyNet -> viewModel.updateWireProperties(id, net, col, applyNet) },
                            onSetWireBrush = { lbl, col -> viewModel.setActiveWireStyle(lbl, col) },
                            onRotate = { viewModel.rotateSelected(it) },
                            onMirror = { viewModel.mirrorSelected(it) },
                            onDuplicate = { viewModel.duplicateSelected() },
                            onDelete = { viewModel.deleteSelection() },
                            onSavePreset = { viewModel.saveCustomPresetFromSelected(it) },
                            onTogglePowerState = { viewModel.toggleComponentPowerState(it) }
                        )
                    }
                }
            } else {
                // Phone / Compact Screen Layout
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onSizeChanged { canvasSize = it }
                    ) {
                        SchematicCanvas(
                            project = uiState.activeProject,
                            activeSheetId = uiState.activeSheetId,
                            toolMode = uiState.toolMode,
                            selectedComponentIds = uiState.selectedComponentIds,
                            selectedWireId = uiState.selectedWireId,
                            pendingWireStart = uiState.pendingWireStart,
                            simulationResult = uiState.simulationResult,
                            animationFrameIndex = uiState.animationFrameIndex,
                            animationPhase = uiState.animationPhase,
                            electronFlowMode = settings.electronFlowMode,
                            showGrid = settings.showGrid,
                            snapToGrid = settings.snapToGrid,
                            zoomScale = uiState.zoomScale,
                            panOffset = uiState.panOffset,
                            onZoomPanChange = { z, p -> viewModel.updateZoomPan(z, p) },
                            onSelectComponent = { id, multi -> viewModel.selectComponent(id, multi) },
                            onSelectWire = { id -> viewModel.selectWire(id) },
                            onPinTapped = { cid, pid -> viewModel.onPinTapped(cid, pid) },
                            onMoveComponent = { id, x, y -> viewModel.moveComponent(id, x, y) },
                            onCanvasTapEmpty = { _, _ -> viewModel.selectComponent(null, false) },
                            onToggleComponentPower = { id -> viewModel.toggleComponentPowerState(id) },
                            onSelectComponentsInRect = { x1, y1, x2, y2, add ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectComponentsInRect(x1, y1, x2, y2, add)
                            },
                            onMoveSelectedBy = { dx, dy -> viewModel.moveSelectedBy(dx, dy) },
                            onBeginMoveGesture = { viewModel.recordUndoSnapshot() },
                            showLiveNodeLabels = uiState.showLiveNodeLabels,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Non-overlapping Top Canvas HUD: Project Pill (Left) + Zoom Controls Pill (Right)
                        CanvasTopOverlayRow(
                            titleText = when {
                                uiState.pendingWireStart != null -> "Tap target pin to connect"
                                uiState.toolMode == EditorToolMode.WIRE -> "Wire mode: tap two pins"
                                uiState.toolMode == EditorToolMode.PROBE -> "Probe mode: tap any wire"
                                uiState.toolMode == EditorToolMode.MULTI_SELECT -> "Marquee: drag box to select group"
                                else -> uiState.activeProject.name
                            },
                            isWireHint = uiState.toolMode == EditorToolMode.WIRE || uiState.toolMode == EditorToolMode.PROBE || uiState.toolMode == EditorToolMode.MULTI_SELECT,
                            zoomScale = uiState.zoomScale,
                            onZoomIn = { viewModel.zoomBy(1.25f, canvasSize.width.toFloat(), canvasSize.height.toFloat()) },
                            onZoomOut = { viewModel.zoomBy(0.8f, canvasSize.width.toFloat(), canvasSize.height.toFloat()) },
                            onFitToScreen = {
                                viewModel.fitToScreen(
                                    viewportWidthPx = canvasSize.width.toFloat(),
                                    viewportHeightPx = canvasSize.height.toFloat(),
                                    baseCellPx = baseCellPx
                                )
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(10.dp)
                        )

                        // Floating Wire Probe Readout Pill (appears when tapping wires in Probe mode or after simulation)
                        val probedWireCompact = uiState.selectedWireId?.let { id ->
                            uiState.activeProject.wires.firstOrNull { it.id == id }
                        }
                        if (probedWireCompact != null && (uiState.toolMode == EditorToolMode.PROBE || uiState.simulationResult != null)) {
                            WireProbeReadoutPill(
                                wire = probedWireCompact,
                                simulationResult = uiState.simulationResult,
                                animationFrameIndex = uiState.animationFrameIndex,
                                onDismiss = { viewModel.selectWire(null) },
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 10.dp, top = 58.dp)
                            )
                        }

                        // Live Parameter Slider Pill (or Wire Brush Pill) above Bottom Dock
                        if (singleSelectedComp != null) {
                            LiveTuneSliderPill(
                                comp = singleSelectedComp,
                                onValueChange = { key, value ->
                                    viewModel.updateComponentParamLive(singleSelectedComp.instanceId, key, value)
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 74.dp)
                            )
                        } else if (uiState.toolMode == EditorToolMode.WIRE || uiState.activeWireColorArgb != null || uiState.activeWireLabel.isNotBlank()) {
                            ActiveWireBrushPill(
                                label = uiState.activeWireLabel,
                                colorArgb = uiState.activeWireColorArgb,
                                onClick = { showWireBrushDialog = true },
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 10.dp, bottom = 72.dp)
                            )
                        }

                        if (uiState.selectedComponentIds.isNotEmpty() || (uiState.toolMode == EditorToolMode.MULTI_SELECT && uiState.clipboardComponents.isNotEmpty())) {
                            SelectionActionBar(
                                selectedCount = uiState.selectedComponentIds.size,
                                canPaste = uiState.clipboardComponents.isNotEmpty(),
                                onCopy = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.copySelected()
                                    showActionToast("Copied ${uiState.selectedComponentIds.size} part(s)")
                                },
                                onPaste = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.pasteClipboard()
                                    showActionToast("Pasted selection", "Undo") { triggerUndoWithToast() }
                                },
                                onDuplicate = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.duplicateSelected()
                                    showActionToast("Duplicated selection", "Undo") { triggerUndoWithToast() }
                                },
                                onRotate = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.rotateSelected()
                                },
                                onDelete = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.deleteSelection()
                                    showActionToast("Deleted selection", "Undo") { triggerUndoWithToast() }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 10.dp, top = 58.dp)
                            )
                        }

                        // Compact Floating Bottom Dock (Left) + Contextual Add/Edit (Right)
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FloatingCanvasDock(
                                toolMode = uiState.toolMode,
                                errCount = errCount,
                                showConsole = showConsoleSheet,
                                showLiveNodeLabels = uiState.showLiveNodeLabels,
                                onSetToolMode = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setToolMode(it)
                                },
                                onToggleLiveNodeLabels = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleLiveNodeLabels()
                                },
                                onAutoRoute = { triggerAutoRoute() },
                                onNavigateToScope = onNavigateToScope,
                                onToggleConsole = { showConsoleSheet = !showConsoleSheet },
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Spacer(Modifier.width(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (singleSelectedComp != null && DiagramSwitchHelper.isControllable(singleSelectedComp)) {
                                    DiagramPowerToggleButton(
                                        comp = singleSelectedComp,
                                        onToggle = { viewModel.toggleComponentPowerState(singleSelectedComp.instanceId) }
                                    )
                                }
                                if (uiState.selectedComponentIds.isNotEmpty() || uiState.selectedWireId != null) {
                                    SmallFloatingActionButton(
                                        onClick = { showPropertiesSheet = true },
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.testTag("fab_properties")
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = "Edit Properties")
                                    }
                                }
                                FloatingActionButton(
                                    onClick = { showLibrarySheet = true },
                                    modifier = Modifier.testTag("fab_add_component")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Component")
                                }
                            }
                        }
                        // Compact Slide-in Component Library Sidebar Drawer over canvas
                        if (showLibrarySheet) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { showLibrarySheet = false }
                                    )
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showLibrarySheet,
                            enter = slideInHorizontally { -it } + fadeIn(),
                            exit = slideOutHorizontally { -it } + fadeOut(),
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Surface(
                                tonalElevation = 6.dp,
                                shadowElevation = 8.dp,
                                shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .widthIn(min = 248.dp, max = 304.dp)
                                    .fillMaxWidth(0.82f)
                                    .fillMaxHeight()
                                    .testTag("designer_library_sidebar")
                            ) {
                                QuickComponentPalettePanel(
                                    onPlaceComponent = { typeId ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.addComponentToCanvas(typeId)
                                        showLibrarySheet = false
                                        showActionToast("Placed component", "Undo") { triggerUndoWithToast() }
                                    },
                                    customPresets = customPresets,
                                    onPlacePreset = { preset ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.addComponentToCanvas(preset.baseTypeId, preset = preset)
                                        showLibrarySheet = false
                                        showActionToast("Placed ${preset.name}", "Undo") { triggerUndoWithToast() }
                                    },
                                    onClose = { showLibrarySheet = false },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 72.dp)
                                .testTag("designer_snackbar_host")
                        )
                    }

                    if (showConsoleSheet) {
                        HorizontalDivider()
                        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth().height(185.dp)) {
                            SimulationConsolePanel(
                                uiState = uiState,
                                electronFlowMode = settings.electronFlowMode,
                                onToggleElectronFlow = { viewModel.setElectronFlow(it) },
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onStep = { viewModel.stepAnimation(it) },
                                onSpeedChange = { viewModel.setAnimationSpeed(it) },
                                onSelectComponent = { viewModel.selectComponent(it, false) },
                                onAutoFixDrc = { issue ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val msg = viewModel.applyDrcAutoFix(issue)
                                    if (msg != null) showActionToast(msg, "Undo") { triggerUndoWithToast() }
                                },
                                onAutoFixAllDrc = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val n = viewModel.autoFixAllDrc()
                                    if (n > 0) showActionToast("Auto-fixed $n DRC issue(s)", "Undo") { triggerUndoWithToast() }
                                },
                                onOpenNetlist = { showNetlistDialog = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPropertiesSheet) {
        ModalBottomSheet(onDismissRequest = { showPropertiesSheet = false }) {
            PropertiesInspectorPanel(
                uiState = uiState,
                onUpdateComponent = { id, ref, lbl, rot, col, num, str ->
                    viewModel.updateComponentProperties(id, ref, lbl, rot, col, num, str)
                    showPropertiesSheet = false
                },
                onUpdateWire = { id, net, col, applyNet ->
                    viewModel.updateWireProperties(id, net, col, applyNet)
                    showPropertiesSheet = false
                },
                onSetWireBrush = { lbl, col ->
                    viewModel.setActiveWireStyle(lbl, col)
                    showPropertiesSheet = false
                },
                onRotate = { viewModel.rotateSelected(it) },
                onMirror = { viewModel.mirrorSelected(it) },
                onDuplicate = { viewModel.duplicateSelected() },
                onDelete = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.deleteSelection()
                    showPropertiesSheet = false
                    showActionToast("Deleted selection", "Undo") { triggerUndoWithToast() }
                },
                onSavePreset = { viewModel.saveCustomPresetFromSelected(it) },
                onTogglePowerState = { viewModel.toggleComponentPowerState(it) },
                modifier = Modifier.fillMaxWidth().height(480.dp)
            )
        }
    }

    if (showWireBrushDialog) {
        var draftLabel by remember(showWireBrushDialog) { mutableStateOf(uiState.activeWireLabel) }
        var draftColor by remember(showWireBrushDialog) { mutableStateOf(uiState.activeWireColorArgb) }
        AlertDialog(
            onDismissRequest = { showWireBrushDialog = false },
            title = { Text("Multi-Rail Wire Brush") },
            text = {
                WireStyleCustomizerSection(
                    netName = draftLabel,
                    selectedColor = draftColor,
                    onNetNameChange = { draftLabel = it },
                    onColorSelected = { draftColor = it },
                    onPresetSelected = { preset ->
                        draftLabel = if (preset.id == "auto") "" else preset.label
                        draftColor = preset.colorArgb
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setActiveWireStyle(draftLabel, draftColor)
                        showWireBrushDialog = false
                    },
                    modifier = Modifier.testTag("wire_brush_dialog_apply")
                ) {
                    Text("Apply Rail Brush")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWireBrushDialog = false }) {
                    Text("Cancel")
                }
            },
            modifier = Modifier.testTag("wire_brush_dialog")
        )
    }

    if (showExportDialog) {
        val safeBase = uiState.activeProject.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "circuit" }
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Save & Share Diagram") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Includes schematic symbols, parameters, node voltages, BOM & telemetry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DiagramExportStyle.entries.forEach { st ->
                            FilterChip(
                                selected = exportStyle == st,
                                onClick = { exportStyle = st },
                                label = { Text(st.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Surface(tonalElevation = 2.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PNG Circuit Sheet (2400×1720)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FilledTonalButton(
                                    onClick = { showExportDialog = false; viewModel.saveDiagramToDevice(ExportFormat.PNG, exportStyle) },
                                    modifier = Modifier.weight(1f).testTag("save_png_btn")
                                ) { Text("Save") }
                                Button(
                                    onClick = { showExportDialog = false; viewModel.exportAndShare(ExportFormat.PNG, exportStyle) },
                                    modifier = Modifier.weight(1f).testTag("export_png")
                                ) { Text("Share") }
                                OutlinedIconButton(
                                    onClick = { showExportDialog = false; saveAsPngLauncher.launch("${safeBase}_diagram.png") },
                                    modifier = Modifier.testTag("save_as_png_btn")
                                ) { Icon(Icons.Default.FolderOpen, contentDescription = "Save PNG As") }
                            }
                        }
                    }

                    Surface(tonalElevation = 2.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PDF Report (Vector + BOM + Data)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FilledTonalButton(
                                    onClick = { showExportDialog = false; viewModel.saveDiagramToDevice(ExportFormat.PDF, exportStyle) },
                                    modifier = Modifier.weight(1f).testTag("save_pdf_btn")
                                ) { Text("Save") }
                                Button(
                                    onClick = { showExportDialog = false; viewModel.exportAndShare(ExportFormat.PDF, exportStyle) },
                                    modifier = Modifier.weight(1f).testTag("export_pdf")
                                ) { Text("Share") }
                                OutlinedIconButton(
                                    onClick = { showExportDialog = false; saveAsPdfLauncher.launch("${safeBase}_report.pdf") },
                                    modifier = Modifier.testTag("save_as_pdf_btn")
                                ) { Icon(Icons.Default.FolderOpen, contentDescription = "Save PDF As") }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showExportDialog = false; viewModel.exportAndShare(ExportFormat.CSV, exportStyle) },
                            modifier = Modifier.weight(1f).testTag("export_csv")
                        ) { Text("CSV Data", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = { showExportDialog = false; viewModel.exportAndShare(ExportFormat.PROJECT_JSON, exportStyle) },
                            modifier = Modifier.weight(1f).testTag("export_project_json")
                        ) { Text(".psim File", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { showExportDialog = false; viewModel.exportSpiceNetlist() },
                            modifier = Modifier.weight(1f).testTag("export_spice_cir_btn")
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export .cir", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { showExportDialog = false; showSpiceImportDialog = true },
                            modifier = Modifier.weight(1f).testTag("dialog_import_spice_btn")
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import .cir", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = { showExportDialog = false; showBomDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("export_bom_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Bill of Materials (BOM CSV / PDF)", maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showExportDialog = false }) { Text("Close") } }
        )
    }

    if (showBomDialog) {
        DesignerBomDialog(
            project = uiState.activeProject,
            currency = settings.currency,
            onDismiss = { showBomDialog = false },
            onSelectComponent = { compId ->
                viewModel.selectComponent(compId, multiSelect = false)
            },
            onShareCsv = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.exportBomCsv()
            },
            onSharePdf = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.exportBomPdf()
            },
            onCopiedToast = { msg ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showActionToast(msg)
            }
        )
    }

    if (showTemplatePickerDialog) {
        var tplSearch by remember { mutableStateOf("") }
        val allTemplates = remember { com.example.domain.registry.CircuitTemplates.getAllTemplates() }
        val filteredTemplates = remember(tplSearch, allTemplates) {
            val q = tplSearch.trim()
            if (q.isEmpty()) allTemplates
            else allTemplates.filter {
                it.name.contains(q, true) || it.folder.contains(q, true) || it.description.contains(q, true)
            }
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showTemplatePickerDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.widthIn(min = 280.dp, max = 460.dp).padding(16.dp).testTag("designer_templates_dialog")
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Load Circuit Template (${allTemplates.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = tplSearch,
                        onValueChange = { tplSearch = it },
                        placeholder = { Text("Search solar, combiner, ATS, UPS...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("designer_template_search_input")
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredTemplates, key = { it.id }) { tpl ->
                            Surface(
                                onClick = {
                                    viewModel.loadTemplate(tpl)
                                    lastAutoFittedKey = ""
                                    showTemplatePickerDialog = false
                                    showActionToast("Loaded ${tpl.name}")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().testTag("designer_tpl_${tpl.id}")
                            ) {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tpl.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${tpl.folder} • ${tpl.components.size} parts • ${tpl.wires.size} wires", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showTemplatePickerDialog = false }) { Text("Close") }
                    }
                }
            }
        }
    }

    if (showSpiceImportDialog) {
        var netlistDraft by remember { mutableStateOf(SpiceNetlistCodec.SAMPLE_RC_NETLIST) }
        var importError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showSpiceImportDialog = false },
            title = { Text("Import SPICE Netlist (.cir)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Supports R, C, L, V (DC/SIN), I, D, Q (NPN/PNP), M (NMOS/PMOS) and .model cards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = { netlistDraft = SpiceNetlistCodec.SAMPLE_RC_NETLIST; importError = null },
                            label = { Text("RC Sample") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { netlistDraft = SpiceNetlistCodec.SAMPLE_BJT_AMP_NETLIST; importError = null },
                            label = { Text("BJT Sample") }
                        )
                    }
                    OutlinedTextField(
                        value = netlistDraft,
                        onValueChange = { netlistDraft = it; importError = null },
                        label = { Text("SPICE Netlist") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth().testTag("spice_import_textfield")
                    )
                    importError?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.importSpiceNetlist(netlistDraft)) {
                            showSpiceImportDialog = false
                        } else {
                            importError = "Could not parse netlist. Check syntax and include valid elements."
                        }
                    },
                    modifier = Modifier.testTag("spice_import_confirm_btn")
                ) { Text("Import Circuit") }
            },
            dismissButton = {
                TextButton(onClick = { showSpiceImportDialog = false }) { Text("Cancel") }
            },
            modifier = Modifier.testTag("spice_import_dialog")
        )
    }

    if (showAnnotationDialog) {
        var note by remember { mutableStateOf("Test Note") }
        AlertDialog(
            onDismissRequest = { showAnnotationDialog = false },
            title = { Text("Add Annotation") },
            text = { OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note Text") }, singleLine = true) },
            confirmButton = { Button(onClick = { viewModel.addAnnotation(note); showAnnotationDialog = false }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showAnnotationDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSheetDialog) {
        var sheetName by remember { mutableStateOf("Sub-Sheet 2") }
        AlertDialog(
            onDismissRequest = { showSheetDialog = false },
            title = { Text("Schematic Sheets") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.activeProject.sheets.forEach { s ->
                        FilterChip(selected = s.id == uiState.activeSheetId, onClick = { viewModel.selectSheet(s.id); showSheetDialog = false }, label = { Text(s.name) })
                    }
                    OutlinedTextField(value = sheetName, onValueChange = { sheetName = it }, label = { Text("New Sheet Name") }, singleLine = true)
                }
            },
            confirmButton = { Button(onClick = { viewModel.addSubSheet(sheetName); showSheetDialog = false }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showSheetDialog = false }) { Text("Close") } }
        )
    }

    if (showNetlistDialog) {
        DesignerNetlistDialog(
            uiState = uiState,
            onDismiss = { showNetlistDialog = false },
            onSelectComponent = { viewModel.selectComponent(it, false) },
            onAutoRouteWires = { triggerAutoRoute() },
            onAutoRenumber = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.autoRenumberComponents()
                showActionToast("Auto-numbered RefDes", "Undo") { triggerUndoWithToast() }
            },
            onAutoFixAllDrc = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val n = viewModel.autoFixAllDrc()
                if (n > 0) showActionToast("Auto-fixed $n DRC issue(s)", "Undo") { triggerUndoWithToast() }
                else showActionToast("No auto-fixable DRC issues")
            },
            onShareSpice = {
                showNetlistDialog = false
                viewModel.exportSpiceNetlist()
            },
            onCopiedSpice = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showActionToast("Copied SPICE .cir netlist")
            }
        )
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    canPaste: Boolean,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onDuplicate: () -> Unit,
    onRotate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag("selection_action_bar")
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (selectedCount > 0) {
                Text(
                    text = "$selectedCount sel",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onCopy, modifier = Modifier.testTag("sel_copy_btn")) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Selection", modifier = Modifier.size(18.dp))
                }
            }
            if (canPaste) {
                IconButton(onClick = onPaste, modifier = Modifier.testTag("sel_paste_btn")) {
                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste Clipboard", modifier = Modifier.size(18.dp))
                }
            }
            if (selectedCount > 0) {
                IconButton(onClick = onDuplicate, modifier = Modifier.testTag("sel_dup_btn")) {
                    Icon(Icons.Default.ControlPointDuplicate, contentDescription = "Duplicate Selection", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRotate, modifier = Modifier.testTag("sel_rotate_btn")) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate Selection", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("sel_delete_btn")) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete Selection",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingCanvasDock(
    toolMode: EditorToolMode,
    errCount: Int,
    showConsole: Boolean,
    showLiveNodeLabels: Boolean,
    onSetToolMode: (EditorToolMode) -> Unit,
    onToggleLiveNodeLabels: () -> Unit,
    onAutoRoute: () -> Unit,
    onNavigateToScope: () -> Unit,
    onToggleConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = { onSetToolMode(EditorToolMode.SELECT_MOVE) },
                modifier = Modifier.testTag("tool_move_btn")
            ) {
                Icon(
                    Icons.Default.PanToolAlt,
                    contentDescription = "Select & Move",
                    tint = if (toolMode == EditorToolMode.SELECT_MOVE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onSetToolMode(EditorToolMode.MULTI_SELECT) },
                modifier = Modifier.testTag("tool_marquee_btn")
            ) {
                Icon(
                    Icons.Default.SelectAll,
                    contentDescription = "Marquee Multi-Select",
                    tint = if (toolMode == EditorToolMode.MULTI_SELECT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onSetToolMode(EditorToolMode.WIRE) },
                modifier = Modifier.testTag("tool_wire_chip")
            ) {
                Icon(
                    Icons.Default.EditRoad,
                    contentDescription = "Draw Wire",
                    tint = if (toolMode == EditorToolMode.WIRE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onSetToolMode(EditorToolMode.PROBE) },
                modifier = Modifier.testTag("tool_probe_btn")
            ) {
                Icon(
                    Icons.Default.Colorize,
                    contentDescription = "Voltage Probe",
                    tint = if (toolMode == EditorToolMode.PROBE) labColors.warningColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleLiveNodeLabels,
                modifier = Modifier.testTag("toggle_node_labels_btn")
            ) {
                Icon(
                    imageVector = if (showLiveNodeLabels) Icons.Default.Bolt else Icons.Default.FlashOff,
                    contentDescription = if (showLiveNodeLabels) "Hide Live Node Labels" else "Show Live Node Labels",
                    tint = if (showLiveNodeLabels) labColors.voltagePositive else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onAutoRoute,
                modifier = Modifier.testTag("dock_auto_route_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.AltRoute,
                    contentDescription = "Auto-Route Wires (Manhattan)",
                    tint = labColors.logicHigh
                )
            }
            IconButton(
                onClick = onNavigateToScope,
                modifier = Modifier.testTag("toolbar_scope_btn")
            ) {
                Icon(
                    Icons.Default.Timeline,
                    contentDescription = "Open Oscilloscope",
                    tint = labColors.traceChannels[0]
                )
            }
            IconButton(
                onClick = onToggleConsole,
                modifier = Modifier.testTag("toggle_console_btn")
            ) {
                BadgedBox(
                    badge = {
                        if (errCount > 0) {
                            Badge { Text(errCount.toString()) }
                        }
                    }
                ) {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = "Simulation Console",
                        tint = if (showConsole) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CanvasTopOverlayRow(
    titleText: String,
    isWireHint: Boolean,
    zoomScale: Float,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onFitToScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isWireHint) labColors.voltagePositive else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        Spacer(Modifier.width(8.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                IconButton(
                    onClick = onZoomOut,
                    enabled = zoomScale > 0.36f,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("canvas_zoom_out_btn")
                ) {
                    Icon(
                        Icons.Default.ZoomOut,
                        contentDescription = "Zoom Out",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(
                    onClick = onFitToScreen,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("canvas_zoom_fit_btn")
                ) {
                    Text(
                        "${(zoomScale * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onZoomIn,
                    enabled = zoomScale < 3.45f,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("canvas_zoom_in_btn")
                ) {
                    Icon(
                        Icons.Default.ZoomIn,
                        contentDescription = "Zoom In",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagramPowerToggleButton(
    comp: com.example.domain.model.PlacedComponent,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val isOn = DiagramSwitchHelper.isOnOrActive(comp)
    val isChangeover = comp.typeId == "switch_spdt" || comp.typeId == "ats_changeover"
    val accent = when {
        isChangeover -> labColors.voltagePositive
        isOn -> labColors.logicHigh
        else -> labColors.faultColor
    }
    FilledTonalButton(
        onClick = onToggle,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = accent.copy(alpha = 0.20f),
            contentColor = accent
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("diagram_toggle_power_btn")
    ) {
        Icon(
            imageVector = Icons.Default.PowerSettingsNew,
            contentDescription = "Toggle ${comp.refDes} ON or OFF",
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = DiagramSwitchHelper.actionChipText(comp),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
private fun ActiveWireBrushPill(
    label: String,
    colorArgb: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = colorArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: MaterialTheme.colorScheme.primary
    val colorName = com.example.domain.model.WireStyleRegistry.swatchNameFor(colorArgb)
    val text = if (label.isNotBlank()) "Rail: $label ($colorName)" else "Wire: $colorName"
    FilledTonalButton(
        onClick = onClick,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.65f)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("wire_brush_pill")
    ) {
        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = dotColor,
            modifier = Modifier.size(10.dp)
        ) {}
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
private fun WireProbeReadoutPill(
    wire: com.example.domain.model.WireSegment,
    simulationResult: SimulationResult?,
    animationFrameIndex: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val nodeId = simulationResult?.netlist?.wireToNode?.get(wire.id)
    val label = wire.netName.ifBlank { if (nodeId != null) "Node $nodeId" else "Unresolved Net" }

    val statsText = remember(simulationResult, nodeId, animationFrameIndex) {
        if (simulationResult == null || nodeId == null) {
            "Run sim to probe voltage"
        } else if (nodeId == 0) {
            "GND  0.000 V"
        } else {
            val ts = simulationResult.timeSeries
            if (ts.isNotEmpty()) {
                val frame = ts[animationFrameIndex.coerceIn(0, ts.lastIndex)]
                val vNow = frame.nodeVoltages[nodeId] ?: 0.0
                val vals = ts.map { it.nodeVoltages[nodeId] ?: 0.0 }
                val vMin = vals.minOrNull() ?: 0.0
                val vMax = vals.maxOrNull() ?: 0.0
                val vRms = sqrt(vals.sumOf { it * it } / vals.size.coerceAtLeast(1))
                "${String.format("%.2f", vNow)}V  •  RMS ${String.format("%.2f", vRms)}V (${String.format("%.1f", vMin)}..${String.format("%.1f", vMax)}V)"
            } else {
                val vDc = simulationResult.nodeVoltages[nodeId] ?: 0.0
                "DC  ${String.format("%.3f", vDc)} V"
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        border = BorderStroke(1.2.dp, labColors.warningColor.copy(alpha = 0.7f)),
        modifier = modifier.testTag("wire_probe_readout_pill")
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Colorize,
                contentDescription = "Voltage probe active",
                tint = labColors.warningColor,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    text = "PROBE • $label",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = labColors.warningColor,
                    maxLines = 1
                )
                Text(
                    text = statsText,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close probe readout", modifier = Modifier.size(16.dp))
            }
        }
    }
}

private data class LiveTuneTarget(
    val key: String,
    val label: String,
    val unit: String,
    val min: Double,
    val max: Double,
    val isLog: Boolean
)

private fun liveTuneTargetFor(comp: PlacedComponent): LiveTuneTarget? {
    val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return null
    val key = when (comp.typeId) {
        "resistor", "var_resistor", "potentiometer" -> "resistance"
        "capacitor", "capacitor_pol" -> "capacitance"
        "inductor" -> "inductance"
        "dc_voltage", "battery" -> "voltage"
        "ac_voltage", "sine_source" -> "amplitude"
        else -> return null
    }
    val def = spec.parameters.firstOrNull { it.key == key } ?: return null
    val isLog = key in setOf("resistance", "capacitance", "inductance")
    val safeMin = if (isLog) def.min.coerceAtLeast(1e-12) else def.min.coerceAtLeast(0.0)
    val safeMax = when (key) {
        "resistance" -> 1_000_000.0
        "capacitance" -> 1e-2
        "inductance" -> 10.0
        else -> def.max.coerceAtMost(240.0)
    }.coerceAtLeast(safeMin * 10.0)
    return LiveTuneTarget(key, def.label, def.unit, safeMin, safeMax, isLog)
}

@Composable
private fun LiveTuneSliderPill(
    comp: PlacedComponent,
    onValueChange: (String, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val target = remember(comp.instanceId, comp.typeId) { liveTuneTargetFor(comp) } ?: return
    val currentVal = (comp.numericParams[target.key] ?: target.min).coerceIn(target.min, target.max)
    val sliderFraction = if (target.isLog) {
        ((ln(currentVal) - ln(target.min)) / (ln(target.max) - ln(target.min))).toFloat().coerceIn(0f, 1f)
    } else {
        ((currentVal - target.min) / (target.max - target.min)).toFloat().coerceIn(0f, 1f)
    }

    var collapsed by remember(comp.instanceId) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        tonalElevation = 5.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier.widthIn(max = 360.dp).testTag("live_tune_slider_pill")
    ) {
        if (collapsed) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${comp.refDes}: ${DomainSimulators.formatEng(currentVal, target.unit)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = { collapsed = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Expand live slider", modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${comp.refDes} ${target.label}: ${DomainSimulators.formatEng(currentVal, target.unit)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { collapsed = true },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Hide", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Slider(
                    value = sliderFraction,
                    onValueChange = { f ->
                        val nextVal = if (target.isLog) {
                            exp(ln(target.min) + f * (ln(target.max) - ln(target.min)))
                        } else {
                            target.min + f * (target.max - target.min)
                        }
                        onValueChange(target.key, nextVal)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("live_tune_slider_input")
                )
            }
        }
    }
}
