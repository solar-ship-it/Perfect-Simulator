package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.settings.UserSettings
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
    var showModeMenu by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Engineering Toolbar: Save, Undo, Redo, Run, Stop, Zoom, Mode, Export
        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = { viewModel.saveCurrentProject() }, modifier = Modifier.testTag("toolbar_save_btn")) {
                    Icon(Icons.Default.Save, contentDescription = "Save Project")
                }
                IconButton(onClick = { viewModel.undo() }, enabled = uiState.canUndo, modifier = Modifier.testTag("toolbar_undo_btn")) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = { viewModel.redo() }, enabled = uiState.canRedo, modifier = Modifier.testTag("toolbar_redo_btn")) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }

                // Mode Picker Chip
                Box {
                    AssistChip(
                        onClick = { showModeMenu = true },
                        label = { Text(uiState.simConfig.mode.shortName, fontFamily = JetBrainsMonoFontFamily) },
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

                FilledTonalButton(
                    onClick = { viewModel.runSimulation() },
                    enabled = !uiState.isSimulating,
                    modifier = Modifier.testTag("toolbar_run_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Run Simulation", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (uiState.isSimulating) "Solving..." else "Run")
                }

                if (uiState.isAnimating) {
                    IconButton(onClick = { viewModel.stopSimulation() }, modifier = Modifier.testTag("toolbar_stop_btn")) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop Simulation", tint = labColors.faultColor)
                    }
                }

                IconButton(onClick = { viewModel.updateZoomPan(uiState.zoomScale * 1.2f, uiState.panOffset) }) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In")
                }
                IconButton(onClick = { viewModel.updateZoomPan(uiState.zoomScale * 0.8f, uiState.panOffset) }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out")
                }
                IconButton(onClick = { viewModel.fitToScreen() }) {
                    Icon(Icons.Default.FitScreen, contentDescription = "Fit to Screen")
                }

                IconButton(onClick = onNavigateToScope, modifier = Modifier.testTag("toolbar_scope_btn")) {
                    Icon(Icons.Default.ShowChart, contentDescription = "Open Oscilloscope")
                }

                Box {
                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.testTag("toolbar_more_btn")) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More CAD Tools")
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(text = { Text("Export Report / Diagram") }, onClick = { showMoreMenu = false; showExportDialog = true })
                        DropdownMenuItem(text = { Text("Auto-Number RefDes") }, onClick = { showMoreMenu = false; viewModel.autoRenumberComponents() })
                        DropdownMenuItem(text = { Text("Add Text Annotation") }, onClick = { showMoreMenu = false; showAnnotationDialog = true })
                        DropdownMenuItem(text = { Text("Manage Sheets (${uiState.activeProject.sheets.size})") }, onClick = { showMoreMenu = false; showSheetDialog = true })
                        DropdownMenuItem(text = { Text("Copy Selection") }, onClick = { showMoreMenu = false; viewModel.copySelected() })
                        DropdownMenuItem(text = { Text("Paste Clipboard") }, onClick = { showMoreMenu = false; viewModel.pasteClipboard() })
                        DropdownMenuItem(text = { Text("Align Horizontal") }, onClick = { showMoreMenu = false; viewModel.alignSelected(true) })
                        DropdownMenuItem(text = { Text("Group Selection") }, onClick = { showMoreMenu = false; viewModel.groupSelected() })
                        DropdownMenuItem(text = { Text("Ungroup Selection") }, onClick = { showMoreMenu = false; viewModel.ungroupSelected() })
                    }
                }
            }
        }

        // Secondary Quick Tool & Sheet Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = uiState.toolMode == EditorToolMode.SELECT_MOVE,
                onClick = { viewModel.setToolMode(EditorToolMode.SELECT_MOVE) },
                label = { Text("Select/Move") },
                leadingIcon = { Icon(Icons.Default.PanToolAlt, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = uiState.toolMode == EditorToolMode.WIRE,
                onClick = { viewModel.setToolMode(EditorToolMode.WIRE) },
                label = { Text(if (uiState.pendingWireStart != null) "Tap Target Pin" else "Wire") },
                leadingIcon = { Icon(Icons.Default.Timeline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tool_wire_chip")
            )
            FilterChip(
                selected = uiState.toolMode == EditorToolMode.MULTI_SELECT,
                onClick = { viewModel.setToolMode(EditorToolMode.MULTI_SELECT) },
                label = { Text("Multi (${uiState.selectedComponentIds.size})") }
            )
            val errCount = uiState.drcIssues.count { it.severity == DrcSeverity.ERROR || it.severity == DrcSeverity.WARNING }
            AssistChip(
                onClick = { showConsoleSheet = !showConsoleSheet },
                label = {
                    Text(
                        if (errCount > 0) "DRC: $errCount" else "Console",
                        color = if (errCount > 0) labColors.warningColor else MaterialTheme.colorScheme.onSurface
                    )
                },
                modifier = Modifier.testTag("toggle_console_btn")
            )
        }

        // Adaptive Workspace (Tablet/Landscape 3-Pane vs Phone Full Canvas + Sheets)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWideTablet = maxWidth >= 840.dp

            if (isWideTablet) {
                Row(Modifier.fillMaxSize()) {
                    // Left Component Palette
                    Surface(tonalElevation = 2.dp, modifier = Modifier.width(240.dp).fillMaxHeight()) {
                        QuickComponentPalettePanel(onPlaceComponent = { viewModel.addComponentToCanvas(it) })
                    }
                    VerticalDivider()
                    // Center Canvas + Bottom Console
                    Column(Modifier.weight(1f).fillMaxHeight()) {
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
                            modifier = Modifier.weight(1f)
                        )
                        if (showConsoleSheet) {
                            HorizontalDivider()
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().height(190.dp)) {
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
                    // Right Properties Inspector
                    Surface(tonalElevation = 2.dp, modifier = Modifier.width(270.dp).fillMaxHeight()) {
                        PropertiesInspectorPanel(
                            uiState = uiState,
                            onUpdateComponent = { id, ref, lbl, rot, col, num, str -> viewModel.updateComponentProperties(id, ref, lbl, rot, col, num, str) },
                            onUpdateWire = { id, net, col -> viewModel.updateWireProperties(id, net, col) },
                            onRotate = { viewModel.rotateSelected(it) },
                            onMirror = { viewModel.mirrorSelected(it) },
                            onDuplicate = { viewModel.duplicateSelected() },
                            onDelete = { viewModel.deleteSelection() },
                            onSavePreset = { viewModel.saveCustomPresetFromSelected(it) }
                        )
                    }
                }
            } else {
                // Phone / Compact Screen Layout
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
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
                            modifier = Modifier.weight(1f)
                        )
                        if (showConsoleSheet) {
                            HorizontalDivider()
                            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth().height(190.dp)) {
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

                    // Bottom floating action chips for Add Component & Properties on phone
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (uiState.selectedComponentIds.isNotEmpty() || uiState.selectedWireId != null) {
                            ExtendedFloatingActionButton(
                                onClick = { showPropertiesSheet = true },
                                icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                                text = { Text("Properties") },
                                modifier = Modifier.testTag("fab_properties")
                            )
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
        }
    }

    if (showLibrarySheet) {
        ModalBottomSheet(onDismissRequest = { showLibrarySheet = false }) {
            QuickComponentPalettePanel(
                onPlaceComponent = { typeId ->
                    viewModel.addComponentToCanvas(typeId)
                    showLibrarySheet = false
                },
                modifier = Modifier.fillMaxWidth().height(460.dp)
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
                onUpdateWire = { id, net, col ->
                    viewModel.updateWireProperties(id, net, col)
                    showPropertiesSheet = false
                },
                onRotate = { viewModel.rotateSelected(it) },
                onMirror = { viewModel.mirrorSelected(it) },
                onDuplicate = { viewModel.duplicateSelected() },
                onDelete = { viewModel.deleteSelection(); showPropertiesSheet = false },
                onSavePreset = { viewModel.saveCustomPresetFromSelected(it) },
                modifier = Modifier.fillMaxWidth().height(480.dp)
            )
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export Engineering Report & Files") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        FilledTonalButton(
                            onClick = {
                                showExportDialog = false
                                viewModel.exportAndShare(fmt)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("export_${fmt.name.lowercase()}")
                        ) {
                            Text("Export ${fmt.label}")
                        }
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
            title = { Text("Add Schematic Annotation") },
            text = {
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Annotation Text") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = { viewModel.addAnnotation(note); showAnnotationDialog = false }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAnnotationDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSheetDialog) {
        var sheetName by remember { mutableStateOf("Sub-Sheet 2") }
        AlertDialog(
            onDismissRequest = { showSheetDialog = false },
            title = { Text("Hierarchical Schematic Sheets") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.activeProject.sheets.forEach { s ->
                        FilterChip(
                            selected = s.id == uiState.activeSheetId,
                            onClick = { viewModel.selectSheet(s.id); showSheetDialog = false },
                            label = { Text(s.name) }
                        )
                    }
                    OutlinedTextField(value = sheetName, onValueChange = { sheetName = it }, label = { Text("New Sub-Sheet Name") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.addSubSheet(sheetName); showSheetDialog = false }) { Text("Create Sheet") }
            },
            dismissButton = { TextButton(onClick = { showSheetDialog = false }) { Text("Close") } }
        )
    }
}
