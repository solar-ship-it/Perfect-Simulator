package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import com.example.ui.viewmodel.SimulatorUiState

@Composable
fun QuickComponentPalettePanel(
    onPlaceComponent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ComponentCategory?>(null) }
    val comps = remember(query, selectedCategory) { ComponentLibraryRegistry.search(query, selectedCategory) }

    Column(modifier = modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Component Palette", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search components...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All") })
            ComponentCategory.entries.forEach { cat ->
                FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text("${cat.code}. ${cat.displayName}") })
            }
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(comps, key = { it.typeId }) { spec ->
                Card(
                    onClick = { onPlaceComponent(spec.typeId) },
                    modifier = Modifier.fillMaxWidth().testTag("palette_place_${spec.typeId}")
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(spec.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("${spec.refPrefix} • ${spec.supportLevel.badge}", style = MaterialTheme.typography.labelSmall)
                        }
                        Icon(Icons.Default.Add, contentDescription = "Place ${spec.name}", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun PropertiesInspectorPanel(
    uiState: SimulatorUiState,
    onUpdateComponent: (String, String, String, Float, Long?, Map<String, Double>, Map<String, String>) -> Unit,
    onUpdateWire: (String, String, Long?) -> Unit,
    onRotate: (Float) -> Unit,
    onMirror: (Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onSavePreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedComp = remember(uiState.activeProject, uiState.selectedComponentIds) {
        val id = uiState.selectedComponentIds.firstOrNull()
        uiState.activeProject.components.firstOrNull { it.instanceId == id }
    }
    val selectedWire = remember(uiState.activeProject, uiState.selectedWireId) {
        uiState.activeProject.wires.firstOrNull { it.id == uiState.selectedWireId }
    }

    Column(modifier = modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Properties Inspector", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        if (selectedComp != null) {
            val spec = ComponentLibraryRegistry.findByTypeId(selectedComp.typeId)
            var refDes by remember(selectedComp.instanceId) { mutableStateOf(selectedComp.refDes) }
            var label by remember(selectedComp.instanceId) { mutableStateOf(selectedComp.customLabel) }
            var rotDeg by remember(selectedComp.instanceId, selectedComp.rotationDeg) { mutableFloatStateOf(selectedComp.rotationDeg) }
            val numInputs = remember(selectedComp.instanceId) {
                mutableStateMapOf<String, String>().apply {
                    spec?.parameters?.filter { it.options.isEmpty() }?.forEach { p ->
                        put(p.key, (selectedComp.numericParams[p.key] ?: p.defaultValue).toString())
                    }
                }
            }
            val strInputs = remember(selectedComp.instanceId) {
                mutableStateMapOf<String, String>().apply {
                    spec?.parameters?.filter { it.options.isNotEmpty() }?.forEach { p ->
                        put(p.key, selectedComp.stringParams[p.key] ?: p.defaultOption)
                    }
                }
            }
            var presetName by remember { mutableStateOf("") }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("${spec?.name ?: selectedComp.typeId} (${spec?.supportLevel?.badge ?: ""})", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    if (spec != null) {
                        Text(spec.datasheetSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = refDes, onValueChange = { refDes = it }, label = { Text("RefDes") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = { onRotate(90f) }) { Text("Rot 90°") }
                        FilledTonalButton(onClick = { onMirror(true) }) { Text("Flip H") }
                        FilledTonalButton(onClick = { onMirror(false) }) { Text("Flip V") }
                        FilledTonalButton(onClick = onDuplicate) { Text("Dup") }
                        OutlinedButton(onClick = onDelete) { Text("Delete") }
                    }
                }
                item {
                    Text("Angle: ${rotDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                    Slider(value = rotDeg, onValueChange = { rotDeg = it }, valueRange = 0f..360f)
                }

                if (spec != null) {
                    items(spec.parameters) { param ->
                        if (param.options.isEmpty()) {
                            OutlinedTextField(
                                value = numInputs[param.key] ?: param.defaultValue.toString(),
                                onValueChange = { numInputs[param.key] = it },
                                label = { Text("${param.label}${if (param.unit.isNotEmpty()) " (${param.unit})" else ""}") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth().testTag("prop_input_${param.key}")
                            )
                        } else {
                            Column {
                                Text(param.label, style = MaterialTheme.typography.labelSmall)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    param.options.forEach { opt ->
                                        FilterChip(
                                            selected = (strInputs[param.key] ?: param.defaultOption) == opt,
                                            onClick = { strInputs[param.key] = opt },
                                            label = { Text(opt) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            val parsedNum = numInputs.mapValues { (k, v) ->
                                v.toDoubleOrNull() ?: spec?.parameters?.firstOrNull { it.key == k }?.defaultValue ?: 0.0
                            }
                            onUpdateComponent(
                                selectedComp.instanceId, refDes, label, rotDeg,
                                selectedComp.customColorArgb, parsedNum, strInputs.toMap()
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("apply_properties_btn")
                    ) {
                        Text("Apply Parameters")
                    }
                }

                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = presetName,
                            onValueChange = { presetName = it },
                            placeholder = { Text("Custom preset name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { onSavePreset(presetName); presetName = "" }) {
                            Text("Save")
                        }
                    }
                }
            }
        } else if (selectedWire != null) {
            var netName by remember(selectedWire.id) { mutableStateOf(selectedWire.netName) }
            var selectedColor by remember(selectedWire.id) { mutableStateOf(selectedWire.colorArgb) }
            val palette = listOf<Long?>(null, 0xFF00D4FF, 0xFFFF9F1C, 0xFF34D399, 0xFFFF4D6D, 0xFFA78BFA)
            OutlinedTextField(value = netName, onValueChange = { netName = it }, label = { Text("Wire Net Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                palette.forEach { c ->
                    FilterChip(
                        selected = selectedColor == c,
                        onClick = { selectedColor = c },
                        label = { Text(if (c == null) "Auto" else "Color") }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onUpdateWire(selectedWire.id, netName, selectedColor) }, modifier = Modifier.weight(1f)) { Text("Update Wire") }
                OutlinedButton(onClick = onDelete) { Text("Delete") }
            }
        } else {
            Text(
                "Tap any component or wire on the canvas to edit electrical parameters, rotation, mirroring, net labels, or custom presets.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SimulationConsolePanel(
    uiState: SimulatorUiState,
    electronFlowMode: Boolean,
    onToggleElectronFlow: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStep: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSelectComponent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val result = uiState.simulationResult

    Column(modifier = modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Animation Playback & Flow Controls
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onStep(-1) }) { Icon(Icons.Default.SkipPrevious, contentDescription = "Step Back") }
            FilledTonalIconButton(onClick = onTogglePlayPause) {
                Icon(if (uiState.isAnimating) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause Animation")
            }
            IconButton(onClick = { onStep(1) }) { Icon(Icons.Default.SkipNext, contentDescription = "Step Forward") }
            Text("${String.format("%.2f", uiState.animationSpeed)}x", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
            Slider(value = uiState.animationSpeed, onValueChange = onSpeedChange, valueRange = 0.25f..3f, modifier = Modifier.width(100.dp))
            FilterChip(
                selected = electronFlowMode,
                onClick = { onToggleElectronFlow(!electronFlowMode) },
                label = { Text(if (electronFlowMode) "Electron Flow (-→+)" else "Conventional (+→-)") }
            )
        }

        if (result != null) {
            Text(
                "${result.mode.displayName}: ${if (result.converged) "CONVERGED" else "FAILED"} • ${result.iterationsUsed} iter • ${result.elapsedMs}ms • Pin=${DomainSimulators.formatEng(result.totalInputPowerW, "W")}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = if (result.converged) labColors.logicHigh else labColors.faultColor
            )
        }

        // DRC & Solver Logs
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(uiState.drcIssues) { issue ->
                val c = when (issue.severity) {
                    DrcSeverity.ERROR -> labColors.faultColor
                    DrcSeverity.WARNING -> labColors.warningColor
                    DrcSeverity.INFO -> labColors.voltagePositive
                }
                Card(
                    onClick = { issue.componentId?.let(onSelectComponent) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(8.dp)) {
                        Text("[${issue.severity}] ${issue.title}", color = c, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        Text("${issue.description} Fix: ${issue.resolution}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (result != null) {
                items(result.solverLogs) { log ->
                    Text("• $log", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        }
    }
}
