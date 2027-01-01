package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
fun PropertiesInspectorPanel(
    uiState: SimulatorUiState,
    onUpdateComponent: (String, String, String, Float, Long?, Map<String, Double>, Map<String, String>) -> Unit,
    onUpdateWire: (String, String, Long?, Boolean) -> Unit,
    onSetWireBrush: (String, Long?) -> Unit = { _, _ -> },
    onRotate: (Float) -> Unit,
    onMirror: (Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onSavePreset: (String) -> Unit,
    onTogglePowerState: (String) -> Unit = {},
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
            val controlDesc = DiagramSwitchHelper.descriptorFor(selectedComp.typeId)
            val numInputs = remember(selectedComp.instanceId, selectedComp.numericParams) {
                mutableStateMapOf<String, String>().apply {
                    spec?.parameters?.filter { it.options.isEmpty() }?.forEach { p ->
                        put(p.key, (selectedComp.numericParams[p.key] ?: p.defaultValue).toString())
                    }
                }
            }
            val strInputs = remember(selectedComp.instanceId, selectedComp.stringParams) {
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
                if (controlDesc != null) {
                    item {
                        val labColors = LocalLabColors.current
                        val isOn = DiagramSwitchHelper.isOnOrActive(selectedComp)
                        val stateLabel = DiagramSwitchHelper.stateBadgeText(selectedComp)
                        val isChangeover = selectedComp.typeId == "switch_spdt" || selectedComp.typeId == "ats_changeover"
                        val stateAccent = when {
                            isChangeover -> labColors.voltagePositive
                            isOn -> labColors.logicHigh
                            else -> labColors.faultColor
                        }
                        Surface(
                            color = stateAccent.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "${controlDesc.categoryTag} Power / State",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${selectedComp.refDes}: $stateLabel",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = stateAccent
                                    )
                                }
                                if (isChangeover) {
                                    val highSelected = selectedComp.getParam(controlDesc.paramKey, controlDesc.defaultValue) >= 0.5
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = !highSelected,
                                            onClick = { if (highSelected) onTogglePowerState(selectedComp.instanceId) },
                                            label = { Text(controlDesc.lowLabel) },
                                            modifier = Modifier.testTag("prop_switch_${controlDesc.paramKey}_low")
                                        )
                                        FilterChip(
                                            selected = highSelected,
                                            onClick = { if (!highSelected) onTogglePowerState(selectedComp.instanceId) },
                                            label = { Text(controlDesc.highLabel) },
                                            modifier = Modifier.testTag("prop_switch_${controlDesc.paramKey}")
                                        )
                                    }
                                } else {
                                    Switch(
                                        checked = isOn,
                                        onCheckedChange = { onTogglePowerState(selectedComp.instanceId) },
                                        modifier = Modifier.testTag("prop_switch_${controlDesc.paramKey}")
                                    )
                                }
                            }
                        }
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
                    val editableParams = spec.parameters.filter { it.key != controlDesc?.paramKey }
                    items(editableParams) { param ->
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
            var netName by remember(selectedWire.id, selectedWire.netName) { mutableStateOf(selectedWire.netName) }
            var selectedColor by remember(selectedWire.id, selectedWire.colorArgb) { mutableStateOf(selectedWire.colorArgb) }
            var applyToNet by remember(selectedWire.id) { mutableStateOf(false) }

            val startRef = uiState.activeProject.components.firstOrNull { it.instanceId == selectedWire.startComponentId }?.refDes
                ?: selectedWire.startComponentId
            val endRef = uiState.activeProject.components.firstOrNull { it.instanceId == selectedWire.endComponentId }?.refDes
                ?: selectedWire.endComponentId

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(selectedColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "$startRef.${selectedWire.startPinId} → $endRef.${selectedWire.endPinId}",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Color: ${WireStyleRegistry.swatchNameFor(selectedColor)}${if (netName.isNotBlank()) " • Rail: $netName" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                WireStyleCustomizerSection(
                    netName = netName,
                    selectedColor = selectedColor,
                    onNetNameChange = { netName = it },
                    onColorSelected = { selectedColor = it },
                    onPresetSelected = { preset ->
                        netName = if (preset.id == "auto") "" else preset.label
                        selectedColor = preset.colorArgb
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Apply to Entire Connected Net",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Styles all linked wire segments on this rail",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = applyToNet,
                        onCheckedChange = { applyToNet = it },
                        modifier = Modifier.testTag("wire_apply_net_switch")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onUpdateWire(selectedWire.id, netName, selectedColor, applyToNet) },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("wire_update_btn")
                    ) {
                        Text("Apply Wire")
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("wire_delete_btn")
                    ) {
                        Text("Delete")
                    }
                }

                FilledTonalButton(
                    onClick = { onSetWireBrush(netName, selectedColor) },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("wire_set_brush_btn")
                ) {
                    Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use as Active Wiring Rail Style")
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Tap any component or wire on the canvas to edit electrical parameters, rotation, mirroring, rail colors, or custom wire labels.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                var brushLabel by remember(uiState.activeWireLabel) { mutableStateOf(uiState.activeWireLabel) }
                var brushColor by remember(uiState.activeWireColorArgb) { mutableStateOf(uiState.activeWireColorArgb) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "New Wire Rail Style (Multi-Rail Brush)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    WireStyleCustomizerSection(
                        netName = brushLabel,
                        selectedColor = brushColor,
                        onNetNameChange = { brushLabel = it },
                        onColorSelected = { brushColor = it },
                        onPresetSelected = { preset ->
                            brushLabel = if (preset.id == "auto") "" else preset.label
                            brushColor = preset.colorArgb
                        }
                    )
                    Button(
                        onClick = { onSetWireBrush(brushLabel, brushColor) },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("wire_apply_brush_btn")
                    ) {
                        Text("Set Default Rail Style")
                    }
                }
            }
        }
    }
}

@Composable
fun WireStyleCustomizerSection(
    netName: String,
    selectedColor: Long?,
    onNetNameChange: (String) -> Unit,
    onColorSelected: (Long?) -> Unit,
    onPresetSelected: (WireRailPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = netName,
            onValueChange = onNetNameChange,
            label = { Text("Custom Wire / Rail Label") },
            placeholder = { Text("e.g. +12V, L1, L2, GND, PWM") },
            trailingIcon = {
                if (netName.isNotEmpty()) {
                    IconButton(onClick = { onNetNameChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear wire label")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("wire_label_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Quick Multi-Rail Presets",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WireStyleRegistry.railPresets.forEach { preset ->
                    val isSelected = selectedColor == preset.colorArgb &&
                        netName.equals(if (preset.id == "auto") "" else preset.label, ignoreCase = true)
                    FilterChip(
                        selected = isSelected,
                        onClick = { onPresetSelected(preset) },
                        leadingIcon = {
                            if (preset.colorArgb != null) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.colorArgb))
                                )
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        },
                        label = { Text(preset.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("wire_rail_preset_${preset.id}")
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Wire Color (${WireStyleRegistry.swatchNameFor(selectedColor)})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WireStyleRegistry.colorSwatches.forEach { swatch ->
                    val isSelected = selectedColor == swatch.colorArgb
                    if (swatch.colorArgb == null) {
                        FilterChip(
                            selected = isSelected,
                            onClick = { onColorSelected(null) },
                            label = { Text("Auto", maxLines = 1) },
                            modifier = Modifier.testTag("wire_color_swatch_${swatch.id}")
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.colorArgb))
                                .clickable { onColorSelected(swatch.colorArgb) }
                                .semantics { contentDescription = "Wire color ${swatch.name}" }
                                .testTag("wire_color_swatch_${swatch.id}")
                        ) {
                            if (isSelected) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.35f),
                                    border = BorderStroke(2.dp, Color.White),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Selected ${swatch.name}",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
    onAutoFixDrc: (DrcIssue) -> Unit = {},
    onAutoFixAllDrc: () -> Unit = {},
    onOpenNetlist: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val result = uiState.simulationResult
    val fixableCount = remember(uiState.drcIssues) { uiState.drcIssues.count { it.fixActionId != null } }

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
            AssistChip(
                onClick = onOpenNetlist,
                leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Netlist") },
                modifier = Modifier.testTag("console_netlist_btn")
            )
            if (fixableCount > 0) {
                AssistChip(
                    onClick = onAutoFixAllDrc,
                    leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp), tint = labColors.logicHigh) },
                    label = { Text("Fix All ($fixableCount)") },
                    modifier = Modifier.testTag("drc_fix_all_btn")
                )
            }
        }

        if (result != null) {
            Text(
                "${result.mode.displayName}: ${if (result.converged) "CONVERGED" else "FAILED"} • ${result.iterationsUsed} iter • ${result.elapsedMs}ms • Pin=${DomainSimulators.formatEng(result.totalInputPowerW, "W")}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = if (result.converged) labColors.logicHigh else labColors.faultColor
            )
            result.monteCarloResult?.let { mc ->
                Text(
                    "MC ${mc.domain.shortName}: Yield=${String.format("%.1f", mc.yieldPercent)}% (${mc.passCount}/${mc.convergedRuns}) • Cpk=${String.format("%.2f", mc.cpk)} • σ=${String.format("%.3f", mc.stdDev)} ${mc.metricUnit}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labColors.voltagePositive
                )
            }
            result.thermalReport?.takeIf { it.hottestComponentId != null }?.let { tr ->
                val warnNote = if (tr.overheatCount > 0) " • ${tr.overheatCount} OVERHEAT" else ""
                Text(
                    "Thermal: ${tr.hottestRefDes} ${String.format("%.1f", tr.maxSteadyStateTempC)}°C ss • Total=${DomainSimulators.formatEng(tr.totalThermalPowerW, "W")}$warnNote",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (tr.overheatCount > 0) labColors.faultColor else labColors.warningColor,
                    modifier = Modifier.testTag("console_thermal_summary")
                )
            }
        }

        // DRC & Solver Logs
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(uiState.drcIssues, key = { it.id }) { issue ->
                val c = when (issue.severity) {
                    DrcSeverity.ERROR -> labColors.faultColor
                    DrcSeverity.WARNING -> labColors.warningColor
                    DrcSeverity.INFO -> labColors.voltagePositive
                }
                Card(
                    onClick = { issue.componentId?.let(onSelectComponent) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.testTag("drc_issue_card_${issue.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("[${issue.severity}] ${issue.title}", color = c, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Text("${issue.description} Fix: ${issue.resolution}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (issue.fixActionId != null) {
                            FilledTonalButton(
                                onClick = { onAutoFixDrc(issue) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("drc_autofix_${issue.id}")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(issue.fixLabel ?: "Auto-Fix", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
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
