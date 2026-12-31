package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.Ipc2221Preset
import com.example.domain.calculators.Ipc2221Result
import com.example.domain.calculators.Ipc2221TraceEngine
import com.example.domain.calculators.IpcBoardLayer
import com.example.domain.calculators.IpcTraceSolveMode
import com.example.domain.calculators.TraceWidthUnit
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import kotlin.math.max

private const val IPC_LAB_KEY = "ipc_2221_trace_lab"

@Composable
fun Ipc2221TracePane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val myPresets = remember(savedPresets) { savedPresets.filter { it.labKey == IPC_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("usb_5v_2a") }
    var solveModeName by rememberSaveable { mutableStateOf(IpcTraceSolveMode.SOLVE_WIDTH.name) }
    var layerName by rememberSaveable { mutableStateOf(IpcBoardLayer.EXTERNAL.name) }
    var widthUnitName by rememberSaveable { mutableStateOf(TraceWidthUnit.MM.name) }

    var currentText by rememberSaveable { mutableStateOf("2") }
    var widthText by rememberSaveable { mutableStateOf("0.8") }
    var copperOzText by rememberSaveable { mutableStateOf("1") }
    var tempRiseText by rememberSaveable { mutableStateOf("10") }
    var ambientText by rememberSaveable { mutableStateOf("25") }
    var lengthText by rememberSaveable { mutableStateOf("50") }
    var railVoltText by rememberSaveable { mutableStateOf("5") }

    val solveMode = IpcTraceSolveMode.entries.firstOrNull { it.name == solveModeName } ?: IpcTraceSolveMode.SOLVE_WIDTH
    val layer = IpcBoardLayer.entries.firstOrNull { it.name == layerName } ?: IpcBoardLayer.EXTERNAL
    val widthUnit = TraceWidthUnit.entries.firstOrNull { it.name == widthUnitName } ?: TraceWidthUnit.MM

    val currentA = (currentText.toDoubleOrNull() ?: 2.0).coerceIn(0.01, 500.0)
    val rawWidth = (widthText.toDoubleOrNull() ?: 0.8).coerceIn(0.05, 5000.0)
    val traceWidthMm = if (widthUnit == TraceWidthUnit.MM) rawWidth else rawWidth * 0.0254
    val copperOz = (copperOzText.toDoubleOrNull() ?: 1.0).coerceIn(0.25, 12.0)
    val tempRiseC = (tempRiseText.toDoubleOrNull() ?: 10.0).coerceIn(1.0, 120.0)
    val ambientC = (ambientText.toDoubleOrNull() ?: 25.0).coerceIn(-40.0, 125.0)
    val lengthMm = (lengthText.toDoubleOrNull() ?: 50.0).coerceIn(0.5, 5000.0)
    val railVoltageV = (railVoltText.toDoubleOrNull() ?: 5.0).coerceIn(0.5, 1000.0)

    val result = remember(
        solveMode, layer, currentA, traceWidthMm, copperOz, tempRiseC, ambientC, lengthMm, railVoltageV
    ) {
        Ipc2221TraceEngine.analyze(
            solveMode = solveMode,
            layer = layer,
            currentA = currentA,
            traceWidthMm = traceWidthMm,
            copperOz = copperOz,
            tempRiseC = tempRiseC,
            ambientC = ambientC,
            lengthMm = lengthMm,
            railVoltageV = railVoltageV
        )
    }

    fun applyPreset(preset: Ipc2221Preset) {
        selectedPresetId = preset.id
        solveModeName = preset.solveMode.name
        layerName = preset.layer.name
        currentText = Ipc2221TraceEngine.formatInput(preset.currentA)
        widthUnitName = TraceWidthUnit.MM.name
        widthText = Ipc2221TraceEngine.formatInput(preset.traceWidthMm)
        copperOzText = Ipc2221TraceEngine.formatInput(preset.copperOz)
        tempRiseText = Ipc2221TraceEngine.formatInput(preset.tempRiseC)
        ambientText = Ipc2221TraceEngine.formatInput(preset.ambientC)
        lengthText = Ipc2221TraceEngine.formatInput(preset.lengthMm)
        railVoltText = Ipc2221TraceEngine.formatInput(preset.railVoltageV)
    }

    val statusColor = when {
        result.operatingTempC >= 105.0 -> MaterialTheme.colorScheme.error
        result.tempRiseC >= 25.0 || result.voltageDropPercent >= 3.0 -> labColors.warningColor
        else -> labColors.logicHigh
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("ipc_2221_trace_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Engineering Presets + Save Custom
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "PCB Trace Presets (IPC-2221)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = "PCB ${Ipc2221TraceEngine.formatInput(currentA)}A ${Ipc2221TraceEngine.formatInput(copperOz)}oz"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ipc_save_preset_btn")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save custom PCB trace preset", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Ipc2221TraceEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("ipc_preset_${preset.id}")
                    )
                }
            }
            if (myPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    myPresets.forEach { p ->
                        SavedPresetChipRow(
                            preset = p,
                            onApply = {
                                val parts = p.data.split('|')
                                if (parts.size >= 10) {
                                    solveModeName = parts[0]
                                    layerName = parts[1]
                                    widthUnitName = parts[2]
                                    currentText = parts[3]
                                    widthText = parts[4]
                                    copperOzText = parts[5]
                                    tempRiseText = parts[6]
                                    ambientText = parts[7]
                                    lengthText = parts[8]
                                    railVoltText = parts[9]
                                    selectedPresetId = p.id
                                }
                            },
                            onDelete = { onDeletePreset(p.id) }
                        )
                    }
                }
            }
        }

        // 2. Solve Mode & Layer Stackup Selector
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IpcTraceSolveMode.entries.forEach { mode ->
                FilterChip(
                    selected = solveMode == mode,
                    onClick = { solveModeName = mode.name },
                    label = { Text(mode.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("ipc_mode_${mode.name.lowercase()}")
                )
            }
            IpcBoardLayer.entries.forEach { lyr ->
                FilterChip(
                    selected = layer == lyr,
                    onClick = { layerName = lyr.name },
                    label = { Text(lyr.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("ipc_layer_${lyr.name.lowercase()}")
                )
            }
        }

        // 3. Hero Result Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = statusColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().testTag("ipc_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (solveMode == IpcTraceSolveMode.SOLVE_WIDTH) {
                                "MINIMUM TRACE WIDTH (${layer.label.uppercase(Locale.US)})"
                            } else {
                                "MAX SAFE CURRENT (${layer.label.uppercase(Locale.US)})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (solveMode == IpcTraceSolveMode.SOLVE_WIDTH) {
                                "${Ipc2221TraceEngine.formatNum(result.widthMm, 2)} mm (${Ipc2221TraceEngine.formatNum(result.widthMil, 1)} mil)"
                            } else {
                                "${Ipc2221TraceEngine.formatNum(result.currentA, 2)} A max @ ΔT=${Ipc2221TraceEngine.formatInput(result.tempRiseC)}°C"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.testTag("ipc_primary_result_text")
                        )
                        Text(
                            text = if (solveMode == IpcTraceSolveMode.SOLVE_WIDTH) {
                                "Ext: ${Ipc2221TraceEngine.formatNum(result.externalWidthMm, 2)} mm  •  Int: ${Ipc2221TraceEngine.formatNum(result.internalWidthMm, 2)} mm  •  Top=${result.operatingTempC.toInt()}°C"
                            } else {
                                "Width: ${Ipc2221TraceEngine.formatNum(result.widthMm, 2)} mm (${Ipc2221TraceEngine.formatNum(result.widthMil, 1)} mil)  •  Top=${result.operatingTempC.toInt()}°C"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CopyIconButton(
                            textToCopy = "IPC-2221 ${layer.label}: ${Ipc2221TraceEngine.formatNum(result.widthMm, 2)}mm (${Ipc2221TraceEngine.formatNum(result.widthMil, 1)}mil) @ ${Ipc2221TraceEngine.formatNum(result.currentA, 2)}A, ΔT=${Ipc2221TraceEngine.formatInput(result.tempRiseC)}°C, R=${Ipc2221TraceEngine.formatNum(result.resistanceMilliohm, 1)}mΩ",
                            contentDescription = "Copy IPC-2221 trace summary",
                            testTag = "copy_ipc_result_btn"
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "COPPER AREA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${Ipc2221TraceEngine.formatNum(result.requiredAreaMil2, 1)} mil²",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IpcMetricTile(
                        label = "Resistance",
                        value = "${Ipc2221TraceEngine.formatNum(result.resistanceMilliohm, 1)} mΩ",
                        modifier = Modifier.weight(1f)
                    )
                    IpcMetricTile(
                        label = "Voltage Drop",
                        value = "${Ipc2221TraceEngine.formatNum(result.voltageDropMv, 1)} mV (${Ipc2221TraceEngine.formatNum(result.voltageDropPercent, 2)}%)",
                        modifier = Modifier.weight(1f)
                    )
                    IpcMetricTile(
                        label = "I²R / Vias",
                        value = "${Ipc2221TraceEngine.formatNum(result.powerLossMw, 1)} mW / ${result.recommendedStandardVias}v",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. PCB Copper Cross-Section Visualizer
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "Trace Cross-Section & Thermal Geometry",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${Ipc2221TraceEngine.formatInput(result.copperOz)} oz (${result.thicknessUm.toInt()} µm)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TraceCrossSectionCanvas(
                    result = result,
                    copperColor = labColors.warningColor,
                    fr4Color = labColors.logicHigh,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(125.dp)
                        .testTag("ipc_cross_section_canvas")
                )
            }
        }

        // 5. Ampacity vs Trace Width Curve
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "Current Capacity vs. Width (ΔT Contours)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "k=${layer.ipcK}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IpcAmpacityCurveCanvas(
                    result = result,
                    selectedColor = statusColor,
                    contour10Color = labColors.logicHigh,
                    contour20Color = MaterialTheme.colorScheme.primary,
                    gridColor = MaterialTheme.colorScheme.outlineVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .testTag("ipc_curve_canvas")
                )
            }
        }

        // 6. Electrical, Copper & Thermal Parameters
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "Trace & Operating Inputs",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Quick Copper Weight Selector
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Copper:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(0.5, 1.0, 2.0, 3.0, 4.0).forEach { oz ->
                        val ozStr = Ipc2221TraceEngine.formatInput(oz)
                        FilterChip(
                            selected = kotlin.math.abs(copperOz - oz) < 0.05,
                            onClick = { copperOzText = ozStr },
                            label = { Text("$ozStr oz", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("ipc_oz_${ozStr.replace('.', '_')}")
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (solveMode == IpcTraceSolveMode.SOLVE_WIDTH) {
                        OutlinedTextField(
                            value = currentText,
                            onValueChange = { currentText = it },
                            label = { Text("Current I (A)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("ipc_input_current")
                        )
                    } else {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { widthText = it },
                            label = { Text("Trace Width (${widthUnit.label})") },
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        val nextUnit = if (widthUnit == TraceWidthUnit.MM) TraceWidthUnit.MIL else TraceWidthUnit.MM
                                        val converted = if (nextUnit == TraceWidthUnit.MIL) traceWidthMm / 0.0254 else traceWidthMm
                                        widthUnitName = nextUnit.name
                                        widthText = Ipc2221TraceEngine.formatInput(converted)
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(widthUnit.label, fontWeight = FontWeight.Bold)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("ipc_input_width")
                        )
                    }

                    OutlinedTextField(
                        value = copperOzText,
                        onValueChange = { copperOzText = it },
                        label = { Text("Copper (oz/ft²)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f).testTag("ipc_input_oz")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = tempRiseText,
                        onValueChange = { tempRiseText = it },
                        label = { Text("Temp Rise ΔT (°C)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f).testTag("ipc_input_rise")
                    )
                    Slider(
                        value = tempRiseC.toFloat().coerceIn(2f, 60f),
                        onValueChange = { tempRiseText = it.toInt().toString() },
                        valueRange = 2f..60f,
                        modifier = Modifier.weight(1.2f).testTag("ipc_slider_rise")
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lengthText,
                        onValueChange = { lengthText = it },
                        label = { Text("Length (mm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("ipc_input_length")
                    )
                    OutlinedTextField(
                        value = ambientText,
                        onValueChange = { ambientText = it },
                        label = { Text("Ambient (°C)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("ipc_input_ambient")
                    )
                    OutlinedTextField(
                        value = railVoltText,
                        onValueChange = { railVoltText = it },
                        label = { Text("Rail (V)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f).testTag("ipc_input_rail_v")
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save PCB Trace Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = "${Ipc2221TraceEngine.formatNum(result.currentA, 1)}A • ${Ipc2221TraceEngine.formatNum(result.widthMm, 2)}mm (${Ipc2221TraceEngine.formatInput(copperOz)}oz)"
                    val data = "$solveModeName|$layerName|$widthUnitName|$currentText|$widthText|$copperOzText|$tempRiseText|$ambientText|$lengthText|$railVoltText"
                    onSavePreset(IPC_LAB_KEY, trimmed, summary, data)
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun IpcMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TraceCrossSectionCanvas(
    result: Ipc2221Result,
    copperColor: Color,
    fr4Color: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val monoStyle = TextStyle(color = labelColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)

    Canvas(modifier = modifier) {
        val padH = 20.dp.toPx()
        val boardW = (size.width - padH * 2f).coerceAtLeast(40f)
        val centerX = size.width * 0.5f

        val tracePixelW = ((result.widthMm / 10.0).toFloat().coerceIn(0.18f, 0.72f)) * boardW
        val tracePixelH = (result.copperOz.toFloat().coerceIn(0.5f, 4.0f) * 5.dp.toPx()).coerceIn(6.dp.toPx(), 24.dp.toPx())
        val traceLeft = centerX - tracePixelW * 0.5f

        if (result.layer == IpcBoardLayer.EXTERNAL) {
            val fr4Top = size.height * 0.52f
            val fr4H = size.height * 0.34f
            // FR4 Core
            drawRoundRect(
                color = fr4Color.copy(alpha = 0.25f),
                topLeft = Offset(padH, fr4Top),
                size = Size(boardW, fr4H),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = fr4Color.copy(alpha = 0.65f),
                topLeft = Offset(padH, fr4Top),
                size = Size(boardW, fr4H),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 1.4.dp.toPx())
            )
            // Copper trace sitting atop FR4
            val cuTop = fr4Top - tracePixelH
            drawRect(
                color = copperColor.copy(alpha = 0.85f),
                topLeft = Offset(traceLeft, cuTop),
                size = Size(tracePixelW, tracePixelH)
            )
            val widthLbl = textMeasurer.measure(
                "W = ${Ipc2221TraceEngine.formatNum(result.widthMm, 2)} mm (${Ipc2221TraceEngine.formatNum(result.widthMil, 1)} mil)",
                monoStyle.copy(color = copperColor)
            )
            drawText(widthLbl, topLeft = Offset((centerX - widthLbl.size.width * 0.5f).coerceIn(4f, size.width - widthLbl.size.width - 4f), 6.dp.toPx()))
            val fr4Lbl = textMeasurer.measure("FR4 Dielectric • External Air Cooled", monoStyle)
            drawText(fr4Lbl, topLeft = Offset((centerX - fr4Lbl.size.width * 0.5f).coerceIn(4f, size.width - fr4Lbl.size.width - 4f), fr4Top + fr4H * 0.5f - fr4Lbl.size.height * 0.5f))
        } else {
            // Internal layer sandwiched in FR4 prepreg
            val fr4Top = size.height * 0.24f
            val fr4H = size.height * 0.60f
            drawRoundRect(
                color = fr4Color.copy(alpha = 0.28f),
                topLeft = Offset(padH, fr4Top),
                size = Size(boardW, fr4H),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = fr4Color.copy(alpha = 0.65f),
                topLeft = Offset(padH, fr4Top),
                size = Size(boardW, fr4H),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 1.4.dp.toPx())
            )
            val cuTop = fr4Top + (fr4H - tracePixelH) * 0.5f
            drawRect(
                color = copperColor.copy(alpha = 0.90f),
                topLeft = Offset(traceLeft, cuTop),
                size = Size(tracePixelW, tracePixelH)
            )
            val widthLbl = textMeasurer.measure(
                "W = ${Ipc2221TraceEngine.formatNum(result.widthMm, 2)} mm (${Ipc2221TraceEngine.formatNum(result.widthMil, 1)} mil)",
                monoStyle.copy(color = copperColor)
            )
            drawText(widthLbl, topLeft = Offset((centerX - widthLbl.size.width * 0.5f).coerceIn(4f, size.width - widthLbl.size.width - 4f), 4.dp.toPx()))
            val fr4Lbl = textMeasurer.measure("Embedded Internal FR4 Prepreg", monoStyle)
            drawText(fr4Lbl, topLeft = Offset((centerX - fr4Lbl.size.width * 0.5f).coerceIn(4f, size.width - fr4Lbl.size.width - 4f), fr4Top + fr4H - fr4Lbl.size.height - 4.dp.toPx()))
        }
    }
}

@Composable
private fun IpcAmpacityCurveCanvas(
    result: Ipc2221Result,
    selectedColor: Color,
    contour10Color: Color,
    contour20Color: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(color = labelColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)

    Canvas(modifier = modifier) {
        val pts = result.curvePoints
        if (pts.size < 2) return@Canvas

        val padL = 10.dp.toPx()
        val padR = 10.dp.toPx()
        val padT = 14.dp.toPx()
        val padB = 20.dp.toPx()
        val chartW = (size.width - padL - padR).coerceAtLeast(10f)
        val chartH = (size.height - padT - padB).coerceAtLeast(10f)

        for (i in 0..3) {
            val y = padT + chartH * (i / 3f)
            drawLine(gridColor.copy(alpha = 0.45f), Offset(padL, y), Offset(padL + chartW, y), strokeWidth = 1f)
        }

        val minW = pts.first().widthMm
        val maxW = max(pts.last().widthMm, minW + 0.1)
        val maxI = max(
            max(pts.maxOf { it.currentAtSelectedRise }, pts.maxOf { it.currentAt20C }),
            result.currentA * 1.1
        ).coerceAtLeast(0.5)

        fun toOffset(wMm: Double, iA: Double): Offset {
            val fx = ((wMm - minW) / (maxW - minW)).toFloat().coerceIn(0f, 1f)
            val fy = (iA / maxI).toFloat().coerceIn(0f, 1f)
            return Offset(padL + fx * chartW, padT + chartH * (1f - fy))
        }

        fun drawContour(selector: (com.example.domain.calculators.IpcCurvePoint) -> Double, color: Color, dashed: Boolean) {
            val path = Path()
            pts.forEachIndexed { idx, p ->
                val pt = toOffset(p.widthMm, selector(p))
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = if (dashed) 1.6.dp.toPx() else 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) else null
                )
            )
        }

        drawContour({ it.currentAt10C }, contour10Color.copy(alpha = 0.6f), dashed = true)
        drawContour({ it.currentAt20C }, contour20Color.copy(alpha = 0.6f), dashed = true)
        drawContour({ it.currentAtSelectedRise }, selectedColor, dashed = false)

        // Operating point dot + dashed crosshair
        val opPt = toOffset(result.widthMm, result.currentA)
        drawLine(selectedColor.copy(alpha = 0.45f), Offset(opPt.x, padT), Offset(opPt.x, padT + chartH), strokeWidth = 1.2.dp.toPx())
        drawCircle(selectedColor, radius = 5.dp.toPx(), center = opPt)
        drawCircle(Color.White, radius = 2.dp.toPx(), center = opPt)

        val wStartLbl = textMeasurer.measure("${Ipc2221TraceEngine.formatNum(minW, 1)}mm", axisStyle)
        val opLbl = textMeasurer.measure("${Ipc2221TraceEngine.formatNum(result.widthMm, 2)}mm → ${Ipc2221TraceEngine.formatNum(result.currentA, 1)}A", axisStyle.copy(color = selectedColor))
        val wEndLbl = textMeasurer.measure("${Ipc2221TraceEngine.formatNum(maxW, 1)}mm", axisStyle)
        val labelY = padT + chartH + 4.dp.toPx()

        drawText(wStartLbl, topLeft = Offset(padL, labelY))
        drawText(opLbl, topLeft = Offset((opPt.x - opLbl.size.width * 0.5f).coerceIn(padL + wStartLbl.size.width + 4f, padL + chartW - wEndLbl.size.width - opLbl.size.width - 4f), labelY))
        drawText(wEndLbl, topLeft = Offset(padL + chartW - wEndLbl.size.width, labelY))
    }
}
