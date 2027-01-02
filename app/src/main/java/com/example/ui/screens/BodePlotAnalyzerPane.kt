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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.example.domain.calculators.BodeAnalysisResult
import com.example.domain.calculators.BodePlotEngine
import com.example.domain.calculators.BodePreset
import com.example.domain.calculators.BodeSamplePoint
import com.example.domain.calculators.BodeTopology
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private enum class ResUnit(val label: String, val mult: Double) {
    OHM("Ω", 1.0),
    KOHM("kΩ", 1e3),
    MOHM("MΩ", 1e6)
}

private enum class IndUnit(val label: String, val mult: Double) {
    UH("µH", 1e-6),
    MH("mH", 1e-3),
    H("H", 1.0)
}

private enum class CapUnit(val label: String, val mult: Double) {
    PF("pF", 1e-12),
    NF("nF", 1e-9),
    UF("µF", 1e-6)
}

private const val BODE_PLOT_LAB_KEY = "bode_plot_lab"

@Composable
fun BodePlotAnalyzerPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == BODE_PLOT_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("rc_lpf_1k") }
    var topologyName by rememberSaveable { mutableStateOf(BodeTopology.RC_LOW_PASS.name) }

    var rText by rememberSaveable { mutableStateOf("1.5915") }
    var rUnitName by rememberSaveable { mutableStateOf(ResUnit.KOHM.name) }

    var lText by rememberSaveable { mutableStateOf("10") }
    var lUnitName by rememberSaveable { mutableStateOf(IndUnit.MH.name) }

    var cText by rememberSaveable { mutableStateOf("100") }
    var cUnitName by rememberSaveable { mutableStateOf(CapUnit.NF.name) }

    var gainDbText by rememberSaveable { mutableStateOf("0") }
    var startHzText by rememberSaveable { mutableStateOf("10") }
    var stopHzText by rememberSaveable { mutableStateOf("100000") }
    var probeFraction by rememberSaveable { mutableFloatStateOf(0.5f) }

    val topology = BodeTopology.entries.firstOrNull { it.name == topologyName } ?: BodeTopology.RC_LOW_PASS
    val rUnit = ResUnit.entries.firstOrNull { it.name == rUnitName } ?: ResUnit.OHM
    val lUnit = IndUnit.entries.firstOrNull { it.name == lUnitName } ?: IndUnit.MH
    val cUnit = CapUnit.entries.firstOrNull { it.name == cUnitName } ?: CapUnit.NF

    val rOhm = ((rText.toDoubleOrNull() ?: 1.0) * rUnit.mult).coerceAtLeast(1e-3)
    val lH = ((lText.toDoubleOrNull() ?: 10.0) * lUnit.mult).coerceAtLeast(1e-10)
    val cF = ((cText.toDoubleOrNull() ?: 100.0) * cUnit.mult).coerceAtLeast(1e-14)
    val gainDb = (gainDbText.toDoubleOrNull() ?: 0.0).coerceIn(-40.0, 60.0)
    val startHz = (startHzText.toDoubleOrNull() ?: 10.0).coerceIn(1e-3, 1e8)
    val stopHz = (stopHzText.toDoubleOrNull() ?: 100_000.0).coerceAtLeast(startHz * 10.0).coerceAtMost(1e9)

    val analysis = remember(topology, rOhm, lH, cF, gainDb, startHz, stopHz) {
        BodePlotEngine.analyze(
            topology = topology,
            resistanceOhm = rOhm,
            inductanceH = lH,
            capacitanceF = cF,
            passbandGainDb = gainDb,
            startHz = startHz,
            stopHz = stopHz
        )
    }
    val probePoint = remember(analysis, probeFraction) {
        BodePlotEngine.sampleAtLogFraction(analysis, probeFraction)
    }

    fun applyPreset(preset: BodePreset) {
        selectedPresetId = preset.id
        topologyName = preset.topology.name
        when {
            preset.resistanceOhm >= 1e6 -> {
                rUnitName = ResUnit.MOHM.name
                rText = BodePlotEngine.formatCompact(preset.resistanceOhm / 1e6, 3)
            }
            preset.resistanceOhm >= 1e3 -> {
                rUnitName = ResUnit.KOHM.name
                rText = BodePlotEngine.formatCompact(preset.resistanceOhm / 1e3, 4)
            }
            else -> {
                rUnitName = ResUnit.OHM.name
                rText = BodePlotEngine.formatCompact(preset.resistanceOhm, 2)
            }
        }
        when {
            preset.inductanceH >= 1.0 -> {
                lUnitName = IndUnit.H.name
                lText = BodePlotEngine.formatCompact(preset.inductanceH, 3)
            }
            preset.inductanceH >= 1e-3 -> {
                lUnitName = IndUnit.MH.name
                lText = BodePlotEngine.formatCompact(preset.inductanceH * 1e3, 2)
            }
            else -> {
                lUnitName = IndUnit.UH.name
                lText = BodePlotEngine.formatCompact(preset.inductanceH * 1e6, 2)
            }
        }
        when {
            preset.capacitanceF >= 1e-6 -> {
                cUnitName = CapUnit.UF.name
                cText = BodePlotEngine.formatCompact(preset.capacitanceF * 1e6, 3)
            }
            preset.capacitanceF >= 1e-9 -> {
                cUnitName = CapUnit.NF.name
                cText = BodePlotEngine.formatCompact(preset.capacitanceF * 1e9, 2)
            }
            else -> {
                cUnitName = CapUnit.PF.name
                cText = BodePlotEngine.formatCompact(preset.capacitanceF * 1e12, 2)
            }
        }
        gainDbText = BodePlotEngine.formatCompact(preset.passbandGainDb, 1)
        startHzText = BodePlotEngine.formatCompact(preset.startHz, 2)
        stopHzText = BodePlotEngine.formatCompact(preset.stopHz, 0)
        probeFraction = 0.5f
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("bode_plot_analyzer_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. AC Circuit Presets
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "AC Circuit Presets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = "${topology.shortName} ${BodePlotEngine.formatFreqHz(analysis.cutoffOrCenterHz)}"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("bode_save_preset_btn")
                ) {
                    Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = "Save custom Bode preset",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BodePlotEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("bode_preset_${preset.id}")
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
                                if (parts.size >= 10) {
                                    selectedPresetId = preset.id
                                    topologyName = parts[0]
                                    rText = parts[1]
                                    rUnitName = parts[2]
                                    lText = parts[3]
                                    lUnitName = parts[4]
                                    cText = parts[5]
                                    cUnitName = parts[6]
                                    gainDbText = parts[7]
                                    startHzText = parts[8]
                                    stopHzText = parts[9]
                                    probeFraction = 0.5f
                                }
                            },
                            onDelete = { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 2. Topology Selector & Transfer Function
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Filter / Network Topology",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = topology.transferFormula,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = labColors.voltagePositive,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BodeTopology.entries.forEach { top ->
                    FilterChip(
                        selected = topology == top,
                        onClick = {
                            topologyName = top.name
                            selectedPresetId = "custom"
                        },
                        label = { Text(top.shortName, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("bode_topology_${top.name.lowercase()}")
                    )
                }
            }
        }

        // 3. Key Frequency Response Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
            border = BorderStroke(1.dp, labColors.voltagePositive.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("bode_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (analysis.qFactor != null) "RESONANT / CORNER FREQ (f₀)" else "CUTOFF FREQUENCY (-3 dB, fc)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = BodePlotEngine.formatFreqHz(analysis.cutoffOrCenterHz),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = labColors.voltagePositive,
                            modifier = Modifier.testTag("bode_cutoff_text")
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = labColors.logicHigh.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = topology.rollOffLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = labColors.logicHigh,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        CopyIconButton(
                            textToCopy = "${topology.shortName}: fc/f0=${BodePlotEngine.formatFreqHz(analysis.cutoffOrCenterHz)}, Peak=${BodePlotEngine.formatCompact(analysis.peakGainDb, 2)} dB @ ${BodePlotEngine.formatFreqHz(analysis.peakFrequencyHz)}, Roll-off=${topology.rollOffLabel}",
                            contentDescription = "Copy Bode plot summary",
                            testTag = "copy_bode_result_btn"
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BodeMetricTile(
                        label = "Peak |H|",
                        value = "${BodePlotEngine.formatCompact(analysis.peakGainDb, 2)} dB",
                        modifier = Modifier.weight(1f).testTag("bode_peak_gain_text")
                    )
                    BodeMetricTile(
                        label = "f_peak",
                        value = BodePlotEngine.formatFreqHz(analysis.peakFrequencyHz),
                        modifier = Modifier.weight(1f)
                    )
                    if (analysis.qFactor != null) {
                        BodeMetricTile(
                            label = "Q / ζ",
                            value = "${BodePlotEngine.formatCompact(analysis.qFactor, 2)} / ${BodePlotEngine.formatCompact(analysis.dampingRatio ?: 0.0, 2)}",
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        BodeMetricTile(
                            label = "Slope",
                            value = topology.rollOffLabel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (analysis.bandwidthHz != null || analysis.phaseMarginDeg != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (analysis.bandwidthHz != null && analysis.lowerCutoffHz != null && analysis.upperCutoffHz != null) {
                            BodeMetricTile(
                                label = "Bandwidth (-3dB)",
                                value = BodePlotEngine.formatFreqHz(analysis.bandwidthHz),
                                modifier = Modifier.weight(1f)
                            )
                            BodeMetricTile(
                                label = "f_L .. f_H",
                                value = "${BodePlotEngine.formatFreqHz(analysis.lowerCutoffHz)}..${BodePlotEngine.formatFreqHz(analysis.upperCutoffHz)}",
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        if (analysis.phaseMarginDeg != null && analysis.gainCrossoverHz != null) {
                            BodeMetricTile(
                                label = "Phase Margin",
                                value = "${BodePlotEngine.formatCompact(analysis.phaseMarginDeg, 1)}° @ ${BodePlotEngine.formatFreqHz(analysis.gainCrossoverHz)}",
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
        }

        // 4. Magnitude & Phase Bode Plot Canvases + Logarithmic Probe Cursor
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
                    Text("Magnitude Response (dB)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${BodePlotEngine.formatFreqHz(startHz)} – ${BodePlotEngine.formatFreqHz(stopHz)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                BodeMagnitudeCanvas(
                    analysis = analysis,
                    probePoint = probePoint,
                    startHz = startHz,
                    stopHz = stopHz,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .testTag("bode_magnitude_canvas")
                )

                Text("Phase Response (deg)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                BodePhaseCanvas(
                    analysis = analysis,
                    probePoint = probePoint,
                    startHz = startHz,
                    stopHz = stopHz,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp)
                        .testTag("bode_phase_canvas")
                )

                // Interactive Probe Cursor Slider & Telemetry Strip
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Frequency Cursor Probe",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (probePoint != null) {
                            Text(
                                text = "f=${BodePlotEngine.formatFreqHz(probePoint.frequencyHz)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = labColors.voltagePositive
                            )
                        }
                    }
                    Slider(
                        value = probeFraction,
                        onValueChange = { probeFraction = it },
                        valueRange = 0f..1f,
                        modifier = Modifier.fillMaxWidth().testTag("bode_probe_slider")
                    )
                    if (probePoint != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "|H| = ${BodePlotEngine.formatCompact(probePoint.magnitudeDb, 2)} dB (${BodePlotEngine.formatCompact(probePoint.magnitudeLinear, 3)} V/V) • ∠H = ${BodePlotEngine.formatCompact(probePoint.phaseDeg, 1)}° • |Zin| = ${BodePlotEngine.formatCompact(probePoint.inputImpedanceOhm, 1)} Ω",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp).testTag("bode_probe_readout_text")
                            )
                        }
                    }
                }
            }
        }

        // 5. Component Parameters & Frequency Sweep Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Component Values & Sweep Span", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                // Resistance R with cyclable unit chip
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = rText,
                        onValueChange = { rText = it; selectedPresetId = "custom" },
                        label = { Text("Resistance R (${rUnit.label})", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bode_input_r")
                    )
                    FilledTonalButton(
                        onClick = {
                            val next = ResUnit.entries[(rUnit.ordinal + 1) % ResUnit.entries.size]
                            rUnitName = next.name
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(rUnit.label, fontFamily = JetBrainsMonoFontFamily, maxLines = 1)
                    }
                }

                if (topology.usesInductor) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = lText,
                            onValueChange = { lText = it; selectedPresetId = "custom" },
                            label = { Text("Inductance L (${lUnit.label})", maxLines = 1) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("bode_input_l")
                        )
                        FilledTonalButton(
                            onClick = {
                                val next = IndUnit.entries[(lUnit.ordinal + 1) % IndUnit.entries.size]
                                lUnitName = next.name
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(lUnit.label, fontFamily = JetBrainsMonoFontFamily, maxLines = 1)
                        }
                    }
                }

                if (topology.usesCapacitor) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = cText,
                            onValueChange = { cText = it; selectedPresetId = "custom" },
                            label = { Text("Capacitance C (${cUnit.label})", maxLines = 1) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("bode_input_c")
                        )
                        FilledTonalButton(
                            onClick = {
                                val next = CapUnit.entries[(cUnit.ordinal + 1) % CapUnit.entries.size]
                                cUnitName = next.name
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(cUnit.label, fontFamily = JetBrainsMonoFontFamily, maxLines = 1)
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gainDbText,
                        onValueChange = { gainDbText = it },
                        label = { Text("Passband Gain (dB)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bode_input_gain")
                    )
                    OutlinedTextField(
                        value = startHzText,
                        onValueChange = { startHzText = it },
                        label = { Text("Start (Hz)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bode_input_fstart")
                    )
                    OutlinedTextField(
                        value = stopHzText,
                        onValueChange = { stopHzText = it },
                        label = { Text("Stop (Hz)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bode_input_fstop")
                    )
                }

                FilledTonalButton(
                    onClick = {
                        val (s, e) = BodePlotEngine.suggestSweepBounds(analysis.cutoffOrCenterHz)
                        startHzText = BodePlotEngine.formatCompact(s, 3)
                        stopHzText = BodePlotEngine.formatCompact(e, 0)
                        probeFraction = 0.5f
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("bode_autofit_btn")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-Center Sweep Around fc / f₀")
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Bode Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "${topology.shortName} ${BodePlotEngine.formatFreqHz(analysis.cutoffOrCenterHz)}" }
                val summary = "${topology.shortName} • fc ${BodePlotEngine.formatFreqHz(analysis.cutoffOrCenterHz)}"
                onSavePreset(
                    BODE_PLOT_LAB_KEY,
                    label,
                    summary,
                    "$topologyName|$rText|$rUnitName|$lText|$lUnitName|$cText|$cUnitName|$gainDbText|$startHzText|$stopHzText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun BodeMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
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
private fun BodeMagnitudeCanvas(
    analysis: BodeAnalysisResult,
    probePoint: BodeSamplePoint?,
    startHz: Double,
    stopHz: Double,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cursorColor = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .background(labColors.canvasBackground, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        val padLeft = 46f
        val padRight = 14f
        val padTop = 14f
        val padBottom = 24f
        val plotW = (size.width - padLeft - padRight).coerceAtLeast(20f)
        val plotH = (size.height - padTop - padBottom).coerceAtLeast(20f)

        val logMin = log10(startHz)
        val logSpan = (log10(stopHz) - logMin).coerceAtLeast(0.5)

        val dbCeil = ceil(analysis.maxDb / 10.0) * 10.0
        val dbFloor = floor(analysis.minDb / 10.0) * 10.0
        val dbSpan = (dbCeil - dbFloor).coerceAtLeast(20.0)

        fun xForFreq(f: Double): Float {
            val frac = ((log10(f.coerceAtLeast(1e-6)) - logMin) / logSpan).toFloat().coerceIn(0f, 1f)
            return padLeft + frac * plotW
        }

        fun yForDb(db: Double): Float {
            val frac = ((db - dbFloor) / dbSpan).toFloat().coerceIn(0f, 1f)
            return padTop + plotH * (1f - frac)
        }

        // Horizontal dB grid lines (4 divisions)
        for (i in 0..4) {
            val dbVal = dbFloor + dbSpan * (i / 4.0)
            val y = padTop + plotH * (1f - i / 4f)
            drawLine(labColors.gridMinor, Offset(padLeft, y), Offset(padLeft + plotW, y), 1f)
            val lbl = "${dbVal.roundToInt()}dB"
            val layout = textMeasurer.measure(
                lbl,
                TextStyle(color = labColors.logicLow, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily),
                maxLines = 1
            )
            drawText(layout, topLeft = Offset((padLeft - layout.size.width - 4f).coerceAtLeast(0f), y - layout.size.height / 2f))
        }

        // Vertical decade grid lines
        val firstDec = ceil(logMin).toInt()
        val lastDec = floor(logMin + logSpan).toInt()
        for (exp in firstDec..lastDec) {
            val fDec = 10.0.pow(exp)
            val gx = xForFreq(fDec)
            drawLine(labColors.gridMinor, Offset(gx, padTop), Offset(gx, padTop + plotH), 1f)
            val decLabel = BodePlotEngine.formatFreqHz(fDec).replace(".00 ", " ").replace(".0 ", " ")
            val layout = textMeasurer.measure(
                decLabel,
                TextStyle(color = labColors.logicLow, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily),
                maxLines = 1
            )
            drawText(layout, topLeft = Offset((gx - layout.size.width / 2f).coerceIn(padLeft, padLeft + plotW - layout.size.width), padTop + plotH + 4f))
        }

        // 0 dB axis if inside range
        if (0.0 in dbFloor..dbCeil) {
            val yZero = yForDb(0.0)
            drawLine(labColors.gridMajor, Offset(padLeft, yZero), Offset(padLeft + plotW, yZero), 1.4f)
        }

        // -3 dB cutoff reference relative to peak gain
        val refMinus3Db = analysis.peakGainDb - 3.0
        if (refMinus3Db in dbFloor..dbCeil) {
            val yM3 = yForDb(refMinus3Db)
            drawLine(
                color = labColors.warningColor.copy(alpha = 0.65f),
                start = Offset(padLeft, yM3),
                end = Offset(padLeft + plotW, yM3),
                strokeWidth = 1.4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )
        }

        // Cutoff / center frequency vertical marker
        if (analysis.cutoffOrCenterHz in startHz..stopHz) {
            val xFc = xForFreq(analysis.cutoffOrCenterHz)
            drawLine(
                color = labColors.voltagePositive.copy(alpha = 0.75f),
                start = Offset(xFc, padTop),
                end = Offset(xFc, padTop + plotH),
                strokeWidth = 1.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
            )
        }

        // Magnitude Curve
        val path = Path()
        analysis.samples.forEachIndexed { idx, pt ->
            val x = xForFreq(pt.frequencyHz)
            val y = yForDb(pt.magnitudeDb)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = labColors.traceChannels[0],
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Interactive cursor marker
        if (probePoint != null) {
            val px = xForFreq(probePoint.frequencyHz)
            val py = yForDb(probePoint.magnitudeDb)
            drawLine(cursorColor.copy(alpha = 0.45f), Offset(px, padTop), Offset(px, padTop + plotH), 1.2f)
            drawCircle(color = cursorColor, radius = 6.5f, center = Offset(px, py))
            drawCircle(color = labColors.traceChannels[0], radius = 4f, center = Offset(px, py))
        }
    }
}

@Composable
private fun BodePhaseCanvas(
    analysis: BodeAnalysisResult,
    probePoint: BodeSamplePoint?,
    startHz: Double,
    stopHz: Double,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cursorColor = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .background(labColors.canvasBackground, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        val padLeft = 46f
        val padRight = 14f
        val padTop = 14f
        val padBottom = 24f
        val plotW = (size.width - padLeft - padRight).coerceAtLeast(20f)
        val plotH = (size.height - padTop - padBottom).coerceAtLeast(20f)

        val logMin = log10(startHz)
        val logSpan = (log10(stopHz) - logMin).coerceAtLeast(0.5)

        val phaseMin = -180.0
        val phaseMax = 90.0
        val phaseSpan = phaseMax - phaseMin

        fun xForFreq(f: Double): Float {
            val frac = ((log10(f.coerceAtLeast(1e-6)) - logMin) / logSpan).toFloat().coerceIn(0f, 1f)
            return padLeft + frac * plotW
        }

        fun yForDeg(deg: Double): Float {
            val frac = ((deg - phaseMin) / phaseSpan).toFloat().coerceIn(0f, 1f)
            return padTop + plotH * (1f - frac)
        }

        // Horizontal phase grid lines (-180, -90, 0, +90)
        listOf(-180.0, -90.0, 0.0, 90.0).forEach { deg ->
            val y = yForDeg(deg)
            val isZero = deg == 0.0
            drawLine(
                color = if (isZero) labColors.gridMajor else labColors.gridMinor,
                start = Offset(padLeft, y),
                end = Offset(padLeft + plotW, y),
                strokeWidth = if (isZero) 1.4f else 1f
            )
            val layout = textMeasurer.measure(
                "${deg.roundToInt()}°",
                TextStyle(color = labColors.logicLow, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily),
                maxLines = 1
            )
            drawText(layout, topLeft = Offset((padLeft - layout.size.width - 4f).coerceAtLeast(0f), y - layout.size.height / 2f))
        }

        // Vertical decade grid lines
        val firstDec = ceil(logMin).toInt()
        val lastDec = floor(logMin + logSpan).toInt()
        for (exp in firstDec..lastDec) {
            val fDec = 10.0.pow(exp)
            val gx = xForFreq(fDec)
            drawLine(labColors.gridMinor, Offset(gx, padTop), Offset(gx, padTop + plotH), 1f)
            val decLabel = BodePlotEngine.formatFreqHz(fDec).replace(".00 ", " ").replace(".0 ", " ")
            val layout = textMeasurer.measure(
                decLabel,
                TextStyle(color = labColors.logicLow, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily),
                maxLines = 1
            )
            drawText(layout, topLeft = Offset((gx - layout.size.width / 2f).coerceIn(padLeft, padLeft + plotW - layout.size.width), padTop + plotH + 4f))
        }

        // Cutoff / center frequency vertical marker
        if (analysis.cutoffOrCenterHz in startHz..stopHz) {
            val xFc = xForFreq(analysis.cutoffOrCenterHz)
            drawLine(
                color = labColors.voltagePositive.copy(alpha = 0.75f),
                start = Offset(xFc, padTop),
                end = Offset(xFc, padTop + plotH),
                strokeWidth = 1.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
            )
        }

        // Phase curve (break path on >160° phase step for ideal notch +/-90 jump)
        var currentPath = Path()
        var prevDeg: Double? = null
        analysis.samples.forEachIndexed { idx, pt ->
            val x = xForFreq(pt.frequencyHz)
            val y = yForDeg(pt.phaseDeg)
            val prev = prevDeg
            val jumped = prev != null && kotlin.math.abs(pt.phaseDeg - prev) > 150.0
            if (idx == 0 || jumped) {
                if (jumped) {
                    drawPath(
                        path = currentPath,
                        color = labColors.traceChannels[1],
                        style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    currentPath = Path()
                }
                currentPath.moveTo(x, y)
            } else {
                currentPath.lineTo(x, y)
            }
            prevDeg = pt.phaseDeg
        }
        drawPath(
            path = currentPath,
            color = labColors.traceChannels[1],
            style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Interactive cursor marker
        if (probePoint != null) {
            val px = xForFreq(probePoint.frequencyHz)
            val py = yForDeg(probePoint.phaseDeg)
            drawLine(cursorColor.copy(alpha = 0.45f), Offset(px, padTop), Offset(px, padTop + plotH), 1.2f)
            drawCircle(color = cursorColor, radius = 6.5f, center = Offset(px, py))
            drawCircle(color = labColors.traceChannels[1], radius = 4f, center = Offset(px, py))
        }
    }
}
