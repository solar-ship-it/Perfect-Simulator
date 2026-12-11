package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import com.example.data.settings.UserSettings
import com.example.data.storage.DiagramExportStyle
import com.example.domain.model.DiagramSwitchHelper
import com.example.simulation.DrcSeverity
import com.example.simulation.SimulationMode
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
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var showConsoleSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showAnnotationDialog by remember { mutableStateOf(false) }
    var showSheetDialog by remember { mutableStateOf(false) }
    var showWireBrushDialog by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var exportStyle by remember { mutableStateOf(DiagramExportStyle.PRINT_LIGHT) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var lastAutoFittedKey by remember { mutableStateOf("") }
    val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()
    val baseCellPx = with(LocalDensity.current) { 18.dp.toPx() }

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
                    IconButton(onClick = { viewModel.undo() }, enabled = uiState.canUndo, modifier = Modifier.testTag("toolbar_undo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { viewModel.redo() }, enabled = uiState.canRedo, modifier = Modifier.testTag("toolbar_redo_btn")) {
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
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Export PNG / PDF / CSV") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                onClick = { showMoreMenu = false; showExportDialog = true }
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
                    Surface(tonalElevation = 2.dp, modifier = Modifier.width(272.dp).fillMaxHeight()) {
                        QuickComponentPalettePanel(
                            onPlaceComponent = { viewModel.addComponentToCanvas(it) },
                            customPresets = customPresets,
                            onPlacePreset = { preset ->
                                viewModel.addComponentToCanvas(preset.baseTypeId, preset = preset)
                            }
                        )
                    }
                    VerticalDivider()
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
                                modifier = Modifier.fillMaxSize()
                            )
                            CanvasTopOverlayRow(
                                titleText = when {
                                    uiState.pendingWireStart != null -> "Tap target pin to connect"
                                    uiState.toolMode == EditorToolMode.WIRE -> "Wire mode: tap two pins"
                                    else -> uiState.activeProject.name
                                },
                                isWireHint = uiState.toolMode == EditorToolMode.WIRE,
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
                            FloatingCanvasDock(
                                toolMode = uiState.toolMode,
                                errCount = errCount,
                                showConsole = showConsoleSheet,
                                onSetToolMode = { viewModel.setToolMode(it) },
                                onNavigateToScope = onNavigateToScope,
                                onToggleConsole = { showConsoleSheet = !showConsoleSheet },
                                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                            )
                            if (uiState.toolMode == EditorToolMode.WIRE || uiState.activeWireColorArgb != null || uiState.activeWireLabel.isNotBlank()) {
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
                                    onSelectComponent = { viewModel.selectComponent(it, false) }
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
                            modifier = Modifier.fillMaxSize()
                        )

                        // Non-overlapping Top Canvas HUD: Project Pill (Left) + Zoom Controls Pill (Right)
                        CanvasTopOverlayRow(
                            titleText = when {
                                uiState.pendingWireStart != null -> "Tap target pin to connect"
                                uiState.toolMode == EditorToolMode.WIRE -> "Wire mode: tap two pins"
                                else -> uiState.activeProject.name
                            },
                            isWireHint = uiState.toolMode == EditorToolMode.WIRE,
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

                        // Active Multi-Rail Wire Brush Pill above Bottom Dock
                        if (uiState.toolMode == EditorToolMode.WIRE || uiState.activeWireColorArgb != null || uiState.activeWireLabel.isNotBlank()) {
                            ActiveWireBrushPill(
                                label = uiState.activeWireLabel,
                                colorArgb = uiState.activeWireColorArgb,
                                onClick = { showWireBrushDialog = true },
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 10.dp, bottom = 72.dp)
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
                                onSetToolMode = { viewModel.setToolMode(it) },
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
                                onSelectComponent = { viewModel.selectComponent(it, false) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLibrarySheet) {
        ModalBottomSheet(onDismissRequest = { showLibrarySheet = false }) {
            QuickComponentPalettePanel(
                onPlaceComponent = { typeId ->
                    viewModel.addComponentToCanvas(typeId)
                    showLibrarySheet = false
                },
                customPresets = customPresets,
                onPlacePreset = { preset ->
                    viewModel.addComponentToCanvas(preset.baseTypeId, preset = preset)
                    showLibrarySheet = false
                },
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.78f)
            )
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
                onDelete = { viewModel.deleteSelection(); showPropertiesSheet = false },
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
                        ) { Text("CSV Data") }
                        OutlinedButton(
                            onClick = { showExportDialog = false; viewModel.exportAndShare(ExportFormat.PROJECT_JSON, exportStyle) },
                            modifier = Modifier.weight(1f).testTag("export_project_json")
                        ) { Text(".psim File") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showExportDialog = false }) { Text("Close") } }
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
}

@Composable
private fun FloatingCanvasDock(
    toolMode: EditorToolMode,
    errCount: Int,
    showConsole: Boolean,
    onSetToolMode: (EditorToolMode) -> Unit,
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
