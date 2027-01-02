package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Warning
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
import com.example.domain.calculators.*
import com.example.simulation.SimulationResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val THD_SPECTRUM_LAB_KEY = "thd_spectrum_lab"

@Composable
fun ThdSpectrumAnalyzerPane(
    activeSimResult: SimulationResult? = null,
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == THD_SPECTRUM_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("smps_1ph") }
    var fundamentalHzText by rememberSaveable { mutableStateOf("50") }
    var fundamentalRmsText by rememberSaveable { mutableStateOf("10") }
    var displacementPfText by rememberSaveable { mutableStateOf("0.99") }
    var inputModeName by rememberSaveable { mutableStateOf(ThdInputMode.PERCENT_OF_H1.name) }
    var scaleModeName by rememberSaveable { mutableStateOf(SpectrumScaleMode.PERCENT_H1.name) }

    val harmonicTexts = remember {
        mutableStateMapOf<Int, String>().apply {
            val initPreset = ThdSpectrumEngine.presets.first { it.id == "smps_1ph" }
            ThdSpectrumEngine.harmonicOrders.forEach { order ->
                val v = initPreset.harmonicPercentMap[order] ?: 0.0
                put(order, if (v == 0.0) "0" else ThdSpectrumEngine.formatCompact(v, 1))
            }
        }
    }

    val inputMode = ThdInputMode.entries.firstOrNull { it.name == inputModeName } ?: ThdInputMode.PERCENT_OF_H1
    val scaleMode = SpectrumScaleMode.entries.firstOrNull { it.name == scaleModeName } ?: SpectrumScaleMode.PERCENT_H1

    val fundamentalHz = (fundamentalHzText.toDoubleOrNull() ?: 50.0).coerceIn(0.1, 1e6)
    val fundamentalRms = (fundamentalRmsText.toDoubleOrNull() ?: 10.0).coerceAtLeast(1e-3)
    val displacementPf = (displacementPfText.toDoubleOrNull() ?: 0.98).coerceIn(0.05, 1.0)
    val numericHarmonics = ThdSpectrumEngine.harmonicOrders.associateWith { order ->
        (harmonicTexts[order]?.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    }

    val analysis = remember(fundamentalHz, fundamentalRms, displacementPf, inputMode, numericHarmonics) {
        ThdSpectrumEngine.analyze(
            fundamentalHz = fundamentalHz,
            fundamentalRms = fundamentalRms,
            harmonicInputs = numericHarmonics,
            inputMode = inputMode,
            displacementPf = displacementPf
        )
    }

    val transientNodes = remember(activeSimResult) {
        val ts = activeSimResult?.timeSeries ?: return@remember emptyList<Pair<Int, String>>()
        if (ts.size < 16) return@remember emptyList<Pair<Int, String>>()
        (1..activeSimResult.netlist.nodeCount).map { nodeId ->
            nodeId to "Node $nodeId"
        }
    }
    var selectedCaptureNode by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(transientNodes) {
        if (selectedCaptureNode == null && transientNodes.isNotEmpty()) {
            selectedCaptureNode = transientNodes.first().first
        }
    }

    fun applyPreset(preset: ThdSpectrumPreset) {
        selectedPresetId = preset.id
        inputModeName = ThdInputMode.PERCENT_OF_H1.name
        fundamentalHzText = ThdSpectrumEngine.formatCompact(preset.fundamentalHz, if (preset.fundamentalHz >= 100) 0 else 1)
        fundamentalRmsText = ThdSpectrumEngine.formatCompact(preset.fundamentalRms, 1)
        displacementPfText = ThdSpectrumEngine.formatCompact(preset.displacementPf, 2)
        ThdSpectrumEngine.harmonicOrders.forEach { order ->
            val v = preset.harmonicPercentMap[order] ?: 0.0
            harmonicTexts[order] = if (v == 0.0) "0" else ThdSpectrumEngine.formatCompact(v, 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("thd_spectrum_analyzer_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Circuit Transient Capture Card (shown when a transient simulation exists)
        if (transientNodes.isNotEmpty() && activeSimResult != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                border = BorderStroke(1.dp, labColors.voltagePositive.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Sensors, contentDescription = null, tint = labColors.voltagePositive)
                        Text(
                            "Capture from Active Circuit Simulation",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        transientNodes.take(8).forEach { (nodeId, nodeName) ->
                            FilterChip(
                                selected = selectedCaptureNode == nodeId,
                                onClick = { selectedCaptureNode = nodeId },
                                label = { Text(nodeName, fontFamily = JetBrainsMonoFontFamily, maxLines = 1) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val ts = activeSimResult.timeSeries
                            val nid = selectedCaptureNode ?: transientNodes.first().first
                            val dt = (ts.last().timeSec - ts.first().timeSec) / (ts.size - 1).coerceAtLeast(1)
                            val fs = if (dt > 0.0) 1.0 / dt else 1000.0
                            val samples = ts.map { it.nodeVoltages[nid] ?: 0.0 }
                            val (f1, r1, hMap) = ThdSpectrumEngine.extractHarmonicsFromTransient(samples, fs)
                            selectedPresetId = "captured"
                            inputModeName = ThdInputMode.PERCENT_OF_H1.name
                            fundamentalHzText = ThdSpectrumEngine.formatCompact(f1, 1)
                            fundamentalRmsText = ThdSpectrumEngine.formatCompact(r1, 2)
                            ThdSpectrumEngine.harmonicOrders.forEach { order ->
                                val pct = hMap[order] ?: 0.0
                                harmonicTexts[order] = if (pct == 0.0) "0" else ThdSpectrumEngine.formatCompact(pct, 1)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("thd_capture_circuit_btn")
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Analyze Selected Node Spectrum")
                    }
                }
            }
        }

        // 2. Presets Strip
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Waveform & Load Presets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = "THD ${ThdSpectrumEngine.formatCompact(analysis.thdFPercent, 1)}% (${fundamentalHzText}Hz)"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("thd_save_preset_btn")
                ) {
                    Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = "Save custom THD preset",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ThdSpectrumEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("thd_preset_${preset.id}")
                    )
                }
            }
            if (customPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customPresets.forEach { preset ->
                        SavedPresetChipRow(
                            preset = preset,
                            onApply = {
                                val parts = preset.data.split('|')
                                if (parts.size >= 5) {
                                    selectedPresetId = preset.id
                                    fundamentalHzText = parts[0]
                                    fundamentalRmsText = parts[1]
                                    displacementPfText = parts[2]
                                    inputModeName = parts[3]
                                    parts[4].split(',').forEach { pair ->
                                        val kv = pair.split(':')
                                        val order = kv.getOrNull(0)?.toIntOrNull()
                                        val value = kv.getOrNull(1)
                                        if (order != null && value != null) {
                                            harmonicTexts[order] = value
                                        }
                                    }
                                }
                            },
                            onDelete = { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 3. Key Results Summary & IEEE 519 Compliance Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
            border = BorderStroke(
                width = 1.dp,
                color = if (analysis.ieee519VoltageCompliant) labColors.logicHigh.copy(alpha = 0.6f) else labColors.warningColor.copy(alpha = 0.7f)
            ),
            modifier = Modifier.fillMaxWidth().testTag("thd_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "TOTAL HARMONIC DISTORTION (THD-F)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${ThdSpectrumEngine.formatCompact(analysis.thdFPercent, 2)}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (analysis.ieee519VoltageCompliant) labColors.logicHigh else labColors.warningColor,
                            modifier = Modifier.testTag("thd_result_percent_text")
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (analysis.ieee519VoltageCompliant) {
                                labColors.logicHigh.copy(alpha = 0.16f)
                            } else {
                                labColors.warningColor.copy(alpha = 0.18f)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (analysis.ieee519VoltageCompliant) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (analysis.ieee519VoltageCompliant) labColors.logicHigh else labColors.warningColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (analysis.ieee519VoltageCompliant) "IEEE 519 PASS (<=5%)" else "IEEE 519 EXCEED (>5%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (analysis.ieee519VoltageCompliant) labColors.logicHigh else labColors.warningColor
                                )
                            }
                        }
                        CopyIconButton(
                            textToCopy = "THD Analysis (${fundamentalHzText}Hz, H1=${fundamentalRmsText}): THD-F=${ThdSpectrumEngine.formatCompact(analysis.thdFPercent, 2)}%, THD-R=${ThdSpectrumEngine.formatCompact(analysis.thdRPercent, 2)}%, True RMS=${ThdSpectrumEngine.formatCompact(analysis.totalRms, 2)}, IEEE 519=${if (analysis.ieee519VoltageCompliant) "PASS" else "EXCEED"}",
                            contentDescription = "Copy THD spectrum summary",
                            testTag = "copy_thd_result_btn"
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThdMetricTile("THD-R (RMS)", "${ThdSpectrumEngine.formatCompact(analysis.thdRPercent, 2)}%", Modifier.weight(1f))
                    ThdMetricTile("True RMS", ThdSpectrumEngine.formatCompact(analysis.totalRms, 2), Modifier.weight(1f))
                    ThdMetricTile("True PF", ThdSpectrumEngine.formatCompact(analysis.truePowerFactor, 3), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThdMetricTile("Crest Factor", ThdSpectrumEngine.formatCompact(analysis.crestFactor, 2), Modifier.weight(1f))
                    ThdMetricTile("K-Factor", ThdSpectrumEngine.formatCompact(analysis.kFactor, 2), Modifier.weight(1f))
                    ThdMetricTile("Peak Value", ThdSpectrumEngine.formatCompact(analysis.peakValue, 2), Modifier.weight(1f))
                }
            }
        }

        // 4. FFT Spectrum Analyzer Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("FFT Spectrum Analyzer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Peak f₁ = ${ThdSpectrumEngine.formatCompact(analysis.fftDominantHz, 1)} Hz • Span 0–${ThdSpectrumEngine.formatCompact(analysis.fundamentalHz * 12.0, 0)} Hz",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SpectrumScaleMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = scaleMode == mode,
                            onClick = { scaleModeName = mode.name },
                            shape = SegmentedButtonDefaults.itemShape(idx, SpectrumScaleMode.entries.size),
                            modifier = Modifier.testTag("thd_scale_${mode.name.lowercase()}")
                        ) {
                            Text(mode.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                SpectrumAnalyzerCanvas(
                    analysis = analysis,
                    scaleMode = scaleMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .testTag("thd_spectrum_canvas")
                )
            }
        }

        // 5. Time-Domain Distorted vs Fundamental Waveform
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Waveform Distortion (2 Cycles)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendTag("Composite", labColors.traceChannels[1])
                        LegendTag("Fund H1", labColors.traceChannels[0])
                    }
                }
                DistortedWaveformCanvas(
                    analysis = analysis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .testTag("thd_waveform_canvas")
                )
            }
        }

        // 6. Fundamental & Harmonic Order Inputs (H2 .. H11)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Fundamental & Harmonic Components (H2–H11)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(50.0 to "50 Hz", 60.0 to "60 Hz", 400.0 to "400 Hz", 1000.0 to "1 kHz").forEach { (f, lbl) ->
                        FilterChip(
                            selected = abs(fundamentalHz - f) < 0.1,
                            onClick = { fundamentalHzText = f.toInt().toString() },
                            label = { Text(lbl, maxLines = 1) }
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fundamentalHzText,
                        onValueChange = { fundamentalHzText = it },
                        label = { Text("f₁ (Hz)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("thd_input_f1")
                    )
                    OutlinedTextField(
                        value = fundamentalRmsText,
                        onValueChange = { fundamentalRmsText = it },
                        label = { Text("H₁ RMS", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("thd_input_h1")
                    )
                    OutlinedTextField(
                        value = displacementPfText,
                        onValueChange = { displacementPfText = it },
                        label = { Text("cos φ₁", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f).testTag("thd_input_dpf")
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThdInputMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = inputMode == mode,
                            onClick = {
                                if (inputMode != mode) {
                                    // Convert current harmonic values cleanly between % and Abs RMS
                                    val h1 = fundamentalRms
                                    ThdSpectrumEngine.harmonicOrders.forEach { order ->
                                        val cur = harmonicTexts[order]?.toDoubleOrNull() ?: 0.0
                                        val converted = if (mode == ThdInputMode.ABSOLUTE_RMS) {
                                            h1 * (cur / 100.0)
                                        } else {
                                            (cur / h1) * 100.0
                                        }
                                        harmonicTexts[order] = if (converted == 0.0) "0" else ThdSpectrumEngine.formatCompact(converted, 2)
                                    }
                                    inputModeName = mode.name
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, ThdInputMode.entries.size),
                            modifier = Modifier.testTag("thd_mode_${mode.name.lowercase()}")
                        ) {
                            Text("Input in ${mode.label}", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                analysis.harmonics.forEach { h ->
                    val rawVal = (harmonicTexts[h.order]?.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val sliderMax = if (inputMode == ThdInputMode.PERCENT_OF_H1) 100f else fundamentalRms.toFloat().coerceAtLeast(1f)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.width(74.dp)) {
                                Text(
                                    "H${h.order} (${if (h.order % 2 == 1) "Odd" else "Even"})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                                Text(
                                    "${ThdSpectrumEngine.formatCompact(h.frequencyHz, 0)} Hz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }

                            Slider(
                                value = rawVal.toFloat().coerceIn(0f, sliderMax),
                                onValueChange = {
                                    harmonicTexts[h.order] = ThdSpectrumEngine.formatCompact(it.toDouble(), 1)
                                },
                                valueRange = 0f..sliderMax,
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = harmonicTexts[h.order] ?: "0",
                                onValueChange = { harmonicTexts[h.order] = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                suffix = { Text(if (inputMode == ThdInputMode.PERCENT_OF_H1) "%" else "rms", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.width(104.dp).testTag("thd_input_h${h.order}")
                            )
                        }
                        Text(
                            text = "Mag=${ThdSpectrumEngine.formatCompact(h.rmsMagnitude, 3)} (${ThdSpectrumEngine.formatCompact(h.percentOfH1, 1)}% of H1 • ${ThdSpectrumEngine.formatCompact(h.dbRelative, 1)} dBc)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save THD Spectrum Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "THD ${ThdSpectrumEngine.formatCompact(analysis.thdFPercent, 1)}%" }
                val summary = "THD-F ${ThdSpectrumEngine.formatCompact(analysis.thdFPercent, 2)}% • ${fundamentalHzText}Hz"
                val harmonicsEncoded = ThdSpectrumEngine.harmonicOrders.joinToString(",") { o -> "$o:${harmonicTexts[o] ?: "0"}" }
                onSavePreset(
                    THD_SPECTRUM_LAB_KEY,
                    label,
                    summary,
                    "$fundamentalHzText|$fundamentalRmsText|$displacementPfText|$inputModeName|$harmonicsEncoded"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun ThdMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendTag(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(3.dp))
        )
        Text(text, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
    }
}

@Composable
private fun SpectrumAnalyzerCanvas(
    analysis: ThdAnalysisResult,
    scaleMode: SpectrumScaleMode,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val valueLabelColor = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .background(labColors.canvasBackground, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        val padLeft = 40f
        val padRight = 12f
        val padTop = 18f
        val padBottom = 26f
        val plotW = (size.width - padLeft - padRight).coerceAtLeast(20f)
        val plotH = (size.height - padTop - padBottom).coerceAtLeast(20f)
        val f1 = analysis.fundamentalHz
        val fMaxSpan = f1 * 12.0

        // Background grid lines
        for (i in 0..4) {
            val y = padTop + plotH * i / 4f
            drawLine(labColors.gridMinor, Offset(padLeft, y), Offset(padLeft + plotW, y), 1f)
            val yLabel = when (scaleMode) {
                SpectrumScaleMode.PERCENT_H1 -> "${100 - i * 25}%"
                SpectrumScaleMode.MAGNITUDE_RMS -> ThdSpectrumEngine.formatCompact(analysis.fundamentalRms * (4 - i) / 4.0, 1)
                SpectrumScaleMode.DECIBELS -> "${-i * 20}"
            }
            val layout = textMeasurer.measure(
                yLabel,
                TextStyle(color = labColors.logicLow, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily),
                maxLines = 1
            )
            drawText(layout, topLeft = Offset((padLeft - layout.size.width - 4f).coerceAtLeast(0f), y - layout.size.height / 2f))
        }

        // IEEE 5% individual limit line when in % mode
        if (scaleMode == SpectrumScaleMode.PERCENT_H1) {
            val yLimit = padTop + plotH * (1f - 0.05f)
            drawLine(
                color = labColors.warningColor.copy(alpha = 0.75f),
                start = Offset(padLeft, yLimit),
                end = Offset(padLeft + plotW, yLimit),
                strokeWidth = 1.4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )
        }

        // Continuous FFT curve trace up to 12*f1
        val fftPath = Path()
        var started = false
        val fundRms = analysis.fundamentalRms.coerceAtLeast(1e-6)
        analysis.fftFrequenciesHz.forEachIndexed { idx, freq ->
            if (freq <= fMaxSpan) {
                val mag = analysis.fftMagnitudesRms.getOrElse(idx) { 0.0 }
                val frac = when (scaleMode) {
                    SpectrumScaleMode.PERCENT_H1 -> ((mag / fundRms)).toFloat().coerceIn(0f, 1.05f)
                    SpectrumScaleMode.MAGNITUDE_RMS -> (mag / fundRms).toFloat().coerceIn(0f, 1.05f)
                    SpectrumScaleMode.DECIBELS -> {
                        val db = if (mag > 1e-12) 20.0 * kotlin.math.log10(mag / fundRms) else -80.0
                        ((db + 80.0) / 80.0).toFloat().coerceIn(0f, 1f)
                    }
                }
                val x = padLeft + (freq / fMaxSpan).toFloat().coerceIn(0f, 1f) * plotW
                val y = padTop + plotH * (1f - frac)
                if (!started) {
                    fftPath.moveTo(x, y)
                    started = true
                } else {
                    fftPath.lineTo(x, y)
                }
            }
        }
        drawPath(fftPath, labColors.traceChannels[0].copy(alpha = 0.45f), style = Stroke(width = 2f))

        // Crisp Harmonic Bars H1..H11 with order labels
        val slotW = plotW / 12f
        val barW = (slotW * 0.42f).coerceIn(8f, 22f)
        for (order in 1..11) {
            val mag = if (order == 1) fundRms else analysis.harmonics.firstOrNull { it.order == order }?.rmsMagnitude ?: 0.0
            val pct = (mag / fundRms) * 100.0
            val frac = when (scaleMode) {
                SpectrumScaleMode.PERCENT_H1 -> (pct / 100.0).toFloat().coerceIn(0f, 1f)
                SpectrumScaleMode.MAGNITUDE_RMS -> (mag / fundRms).toFloat().coerceIn(0f, 1f)
                SpectrumScaleMode.DECIBELS -> {
                    val db = if (mag > 1e-12) 20.0 * kotlin.math.log10(mag / fundRms) else -80.0
                    ((db + 80.0) / 80.0).toFloat().coerceIn(0f, 1f)
                }
            }
            val cx = padLeft + (order / 12f) * plotW
            val topY = padTop + plotH * (1f - frac)
            val barH = (padTop + plotH - topY).coerceAtLeast(2f)
            val barColor = when {
                order == 1 -> labColors.traceChannels[0]
                order % 2 == 1 -> labColors.traceChannels[1]
                else -> labColors.traceChannels[3]
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(cx - barW / 2f, topY),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(4f, 4f)
            )
            val orderLayout = textMeasurer.measure(
                "H$order",
                TextStyle(color = barColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily),
                maxLines = 1
            )
            drawText(orderLayout, topLeft = Offset(cx - orderLayout.size.width / 2f, padTop + plotH + 4f))

            if (order > 1 && pct >= 1.0) {
                val valText = when (scaleMode) {
                    SpectrumScaleMode.PERCENT_H1 -> "${pct.roundToInt()}%"
                    SpectrumScaleMode.MAGNITUDE_RMS -> ThdSpectrumEngine.formatCompact(mag, 1)
                    SpectrumScaleMode.DECIBELS -> {
                        val db = if (mag > 1e-12) 20.0 * kotlin.math.log10(mag / fundRms) else -80.0
                        "${db.roundToInt()}"
                    }
                }
                val valLayout = textMeasurer.measure(
                    valText,
                    TextStyle(color = valueLabelColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily),
                    maxLines = 1
                )
                drawText(
                    valLayout,
                    topLeft = Offset(cx - valLayout.size.width / 2f, (topY - valLayout.size.height - 2f).coerceAtLeast(2f))
                )
            }
        }
    }
}

@Composable
private fun DistortedWaveformCanvas(
    analysis: ThdAnalysisResult,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current

    Canvas(
        modifier = modifier
            .background(labColors.canvasBackground, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        val pts = analysis.waveformCyclePoints
        val fPts = analysis.fundamentalCyclePoints
        if (pts.size < 2) return@Canvas

        val padX = 10f
        val padY = 12f
        val w = (size.width - padX * 2).coerceAtLeast(20f)
        val h = (size.height - padY * 2).coerceAtLeast(20f)
        val midY = padY + h / 2f

        // Grid + zero axis
        for (i in 0..4) {
            val gx = padX + w * i / 4f
            drawLine(labColors.gridMinor, Offset(gx, padY), Offset(gx, padY + h), 1f)
        }
        drawLine(labColors.gridMajor, Offset(padX, midY), Offset(padX + w, midY), 1.5f)

        val maxAbs = max(
            pts.maxOf { abs(it.second) },
            fPts.maxOf { abs(it.second) }
        ).coerceAtLeast(1e-6)
        val tMin = pts.first().first
        val tSpan = (pts.last().first - tMin).coerceAtLeast(1e-6)

        fun buildWavePath(points: List<Pair<Double, Double>>): Path = Path().apply {
            points.forEachIndexed { idx, (t, v) ->
                val x = padX + ((t - tMin) / tSpan).toFloat() * w
                val y = midY - (v / maxAbs).toFloat() * (h * 0.44f)
                if (idx == 0) moveTo(x, y) else lineTo(x, y)
            }
        }

        // Pure fundamental reference
        drawPath(
            path = buildWavePath(fPts),
            color = labColors.traceChannels[0].copy(alpha = 0.55f),
            style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
        )

        // Distorted composite waveform
        drawPath(
            path = buildWavePath(pts),
            color = labColors.traceChannels[1],
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
