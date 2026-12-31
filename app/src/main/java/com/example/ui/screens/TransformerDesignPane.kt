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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.domain.calculators.TransformerDesignEngine
import com.example.domain.calculators.TransformerDesignResult
import com.example.domain.calculators.TransformerModelMode
import com.example.domain.calculators.TransformerPolarity
import com.example.domain.calculators.TransformerPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TRANSFORMER_LAB_KEY = "transformer_design_lab"

private enum class TrFreqUnit(val label: String, val mult: Double) {
    HZ("Hz", 1.0),
    KHZ("kHz", 1e3),
    MHZ("MHz", 1e6)
}

private enum class TrIndUnit(val label: String, val mult: Double) {
    UH("µH", 1e-6),
    MH("mH", 1e-3),
    H("H", 1.0)
}

@Composable
fun TransformerDesignPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val myPresets = remember(savedPresets) { savedPresets.filter { it.labKey == TRANSFORMER_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("audio_match") }
    var modeName by rememberSaveable { mutableStateOf(TransformerModelMode.IDEAL.name) }
    var polarityName by rememberSaveable { mutableStateOf(TransformerPolarity.IN_PHASE.name) }

    var vpText by rememberSaveable { mutableStateOf("100") }
    var freqText by rememberSaveable { mutableStateOf("1") }
    var freqUnitName by rememberSaveable { mutableStateOf(TrFreqUnit.KHZ.name) }
    var npText by rememberSaveable { mutableStateOf("1768") }
    var nsText by rememberSaveable { mutableStateOf("100") }

    var l1Text by rememberSaveable { mutableStateOf("1.2") }
    var l1UnitName by rememberSaveable { mutableStateOf(TrIndUnit.H.name) }
    var l2Text by rememberSaveable { mutableStateOf("3.84") }
    var l2UnitName by rememberSaveable { mutableStateOf(TrIndUnit.MH.name) }
    var kText by rememberSaveable { mutableStateOf("0.996") }
    var rw1Text by rememberSaveable { mutableStateOf("45") }
    var rw2Text by rememberSaveable { mutableStateOf("0.25") }

    var rsText by rememberSaveable { mutableStateOf("2500") }
    var rlText by rememberSaveable { mutableStateOf("8") }
    var xlText by rememberSaveable { mutableStateOf("0") }
    var areaCm2Text by rememberSaveable { mutableStateOf("6.5") }

    val mode = TransformerModelMode.entries.firstOrNull { it.name == modeName } ?: TransformerModelMode.IDEAL
    val polarity = TransformerPolarity.entries.firstOrNull { it.name == polarityName } ?: TransformerPolarity.IN_PHASE
    val freqUnit = TrFreqUnit.entries.firstOrNull { it.name == freqUnitName } ?: TrFreqUnit.HZ
    val l1Unit = TrIndUnit.entries.firstOrNull { it.name == l1UnitName } ?: TrIndUnit.MH
    val l2Unit = TrIndUnit.entries.firstOrNull { it.name == l2UnitName } ?: TrIndUnit.MH

    val vp = (vpText.toDoubleOrNull() ?: 100.0).coerceAtLeast(0.01)
    val freqHz = ((freqText.toDoubleOrNull() ?: 1.0) * freqUnit.mult).coerceIn(0.1, 1e9)
    val np = (npText.toDoubleOrNull() ?: 100.0).coerceAtLeast(0.1)
    val ns = (nsText.toDoubleOrNull() ?: 10.0).coerceAtLeast(0.1)
    val l1H = ((l1Text.toDoubleOrNull() ?: 1.0) * l1Unit.mult).coerceIn(1e-9, 1000.0)
    val l2H = ((l2Text.toDoubleOrNull() ?: 1.0) * l2Unit.mult).coerceIn(1e-9, 1000.0)
    val kVal = (kText.toDoubleOrNull() ?: 0.99).coerceIn(0.05, 0.9999)
    val rw1 = (rw1Text.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val rw2 = (rw2Text.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val rs = (rsText.toDoubleOrNull() ?: 50.0).coerceAtLeast(0.0)
    val rl = (rlText.toDoubleOrNull() ?: 8.0).coerceAtLeast(1e-4)
    val xl = xlText.toDoubleOrNull() ?: 0.0
    val areaCm2 = (areaCm2Text.toDoubleOrNull() ?: 4.0).coerceAtLeast(0.05)

    val result = remember(
        mode, polarity, vp, freqHz, np, ns, l1H, l2H, kVal, rw1, rw2, rs, rl, xl, areaCm2
    ) {
        TransformerDesignEngine.analyze(
            mode = mode,
            primaryV = vp,
            freqHz = freqHz,
            primaryTurns = np,
            secondaryTurns = ns,
            primaryInductanceH = l1H,
            secondaryInductanceH = l2H,
            couplingK = kVal,
            primaryDcrOhm = rw1,
            secondaryDcrOhm = rw2,
            sourceZOhm = rs,
            loadROhm = rl,
            loadXOhm = xl,
            coreAreaCm2 = areaCm2,
            polarity = polarity
        )
    }

    fun setInductanceField(h: Double, onText: (String) -> Unit, onUnit: (String) -> Unit) {
        when {
            h >= 1.0 -> {
                onUnit(TrIndUnit.H.name)
                onText(TransformerDesignEngine.formatInput(h))
            }
            h >= 1e-3 -> {
                onUnit(TrIndUnit.MH.name)
                onText(TransformerDesignEngine.formatInput(h * 1e3))
            }
            else -> {
                onUnit(TrIndUnit.UH.name)
                onText(TransformerDesignEngine.formatInput(h * 1e6))
            }
        }
    }

    fun applyPreset(preset: TransformerPreset) {
        selectedPresetId = preset.id
        modeName = preset.mode.name
        polarityName = preset.polarity.name
        vpText = TransformerDesignEngine.formatInput(preset.primaryV)
        when {
            preset.freqHz >= 1e6 -> {
                freqUnitName = TrFreqUnit.MHZ.name
                freqText = TransformerDesignEngine.formatInput(preset.freqHz / 1e6)
            }
            preset.freqHz >= 1e3 -> {
                freqUnitName = TrFreqUnit.KHZ.name
                freqText = TransformerDesignEngine.formatInput(preset.freqHz / 1e3)
            }
            else -> {
                freqUnitName = TrFreqUnit.HZ.name
                freqText = TransformerDesignEngine.formatInput(preset.freqHz)
            }
        }
        npText = TransformerDesignEngine.formatInput(preset.primaryTurns)
        nsText = TransformerDesignEngine.formatInput(preset.secondaryTurns)
        setInductanceField(preset.primaryInductanceH, { l1Text = it }, { l1UnitName = it })
        setInductanceField(preset.secondaryInductanceH, { l2Text = it }, { l2UnitName = it })
        kText = TransformerDesignEngine.formatInput(preset.couplingK)
        rw1Text = TransformerDesignEngine.formatInput(preset.primaryDcrOhm)
        rw2Text = TransformerDesignEngine.formatInput(preset.secondaryDcrOhm)
        rsText = TransformerDesignEngine.formatInput(preset.sourceZOhm)
        rlText = TransformerDesignEngine.formatInput(preset.loadROhm)
        xlText = TransformerDesignEngine.formatInput(preset.loadXOhm)
        areaCm2Text = TransformerDesignEngine.formatInput(preset.coreAreaCm2)
    }

    fun applyOptimalImpedanceMatch() {
        val optN = result.optimalMatchRatio
        if (mode == TransformerModelMode.IDEAL) {
            val newNp = (ns * optN * 100.0).roundToInt() / 100.0
            npText = TransformerDesignEngine.formatInput(newNp.coerceAtLeast(0.1))
        } else {
            // Adjust L2 so sqrt(L1 / L2) = optN => L2 = L1 / optN^2, and sync Np
            val newL2 = (l1H / (optN * optN).coerceAtLeast(1e-6)).coerceIn(1e-9, 1000.0)
            setInductanceField(newL2, { l2Text = it }, { l2UnitName = it })
            val newNp = (ns * optN * 100.0).roundToInt() / 100.0
            npText = TransformerDesignEngine.formatInput(newNp.coerceAtLeast(0.1))
        }
    }

    val matchColor = when {
        result.powerTransferPercent >= 95.0 -> labColors.logicHigh
        result.powerTransferPercent >= 75.0 -> labColors.warningColor
        else -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("transformer_design_pane"),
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
                    "Transformer Presets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = "Xfmr ${String.format(Locale.US, "%.2f", result.effectiveTurnsRatio)}:1 ${vpText}V"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("tr_save_preset_btn")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save custom transformer preset", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransformerDesignEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("tr_preset_${preset.id}")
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
                                if (parts.size >= 11) {
                                    modeName = parts[0]
                                    polarityName = parts[1]
                                    vpText = parts[2]
                                    freqText = parts[3]
                                    freqUnitName = parts[4]
                                    npText = parts[5]
                                    nsText = parts[6]
                                    rsText = parts[7]
                                    rlText = parts[8]
                                    xlText = parts[9]
                                    areaCm2Text = parts[10]
                                    selectedPresetId = p.id
                                }
                            },
                            onDelete = { onDeletePreset(p.id) }
                        )
                    }
                }
            }
        }

        // 2. Model & Dot Polarity Selector
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TransformerModelMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { modeName = m.name },
                    label = { Text(m.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("tr_mode_${m.name.lowercase()}")
                )
            }
            TransformerPolarity.entries.forEach { p ->
                FilterChip(
                    selected = polarity == p,
                    onClick = { polarityName = p.name },
                    label = { Text(p.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("tr_pol_${p.name.lowercase()}")
                )
            }
        }

        // 3. Hero Summary Card: Turns Ratio, Impedance Match & Secondary Output
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = matchColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, matchColor.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().testTag("tr_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (mode == TransformerModelMode.IDEAL) {
                                "IDEAL RATIO & IMPEDANCE MATCH"
                            } else {
                                "COUPLED MUTUAL NETWORK (k = ${String.format(Locale.US, "%.3f", kVal)})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "a = ${String.format(Locale.US, "%.3f", result.effectiveTurnsRatio)} : 1  •  Vs = ${TransformerDesignEngine.formatEng(result.secondaryVoltageV, "V")}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = matchColor,
                            modifier = Modifier.testTag("tr_ratio_text")
                        )
                        Text(
                            text = "Ip=${TransformerDesignEngine.formatEng(result.primaryCurrentA, "A")}  Is=${TransformerDesignEngine.formatEng(result.secondaryCurrentA, "A")}  ∠${String.format(Locale.US, "%.1f°", result.secondaryPhaseDeg)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CopyIconButton(
                            textToCopy = "Transformer a=${String.format(Locale.US, "%.3f", result.effectiveTurnsRatio)}:1, Vs=${TransformerDesignEngine.formatEng(result.secondaryVoltageV, "V")}, Zin=${TransformerDesignEngine.formatEng(result.inputImpedanceMagOhm, "Ω")}, Match=${String.format(Locale.US, "%.1f%%", result.powerTransferPercent)}",
                            contentDescription = "Copy transformer summary",
                            testTag = "copy_tr_result_btn"
                        )
                        if (rs > 1e-4) {
                            FilledTonalButton(
                                onClick = { applyOptimalImpedanceMatch() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("tr_apply_opt_match_btn")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Match ${String.format(Locale.US, "%.2f", result.optimalMatchRatio)}:1", maxLines = 1)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrMetricTile(
                        label = "|Zin| Reflected",
                        value = TransformerDesignEngine.formatEng(result.inputImpedanceMagOhm, "Ω"),
                        modifier = Modifier.weight(1f)
                    )
                    TrMetricTile(
                        label = "Power Match",
                        value = "${String.format(Locale.US, "%.1f%%", result.powerTransferPercent)} (VSWR ${String.format(Locale.US, "%.2f", result.vswr.coerceAtMost(99.9))})",
                        modifier = Modifier.weight(1f)
                    )
                    TrMetricTile(
                        label = "Load / Eff",
                        value = "${TransformerDesignEngine.formatEng(result.loadPowerW, "W")} (${String.format(Locale.US, "%.1f%%", result.efficiencyPercent)})",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Interactive Winding & Core Flux Canvas Diagram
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
                        Icon(Icons.Default.ElectricalServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "Winding & Reflected Impedance Diagram",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (result.returnLossDb >= 59.0) "RL: ∞ dB" else "RL: ${String.format(Locale.US, "%.1f", result.returnLossDb)} dB",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = matchColor
                    )
                }

                TransformerSchematicCanvas(
                    result = result,
                    primaryColor = labColors.voltagePositive,
                    secondaryColor = labColors.logicHigh,
                    coreColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .testTag("tr_diagram_canvas")
                )
            }
        }

        // 5. Frequency Response & Impedance Match Curve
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
                            "Passband & Power Transfer Curve",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (mode == TransformerModelMode.IDEAL) {
                            "Ideal Broadband"
                        } else {
                            "${TransformerDesignEngine.formatEng(result.lowCutoffHz, "Hz")}..${TransformerDesignEngine.formatEng(result.highCutoffHz, "Hz")}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TransformerFrequencyCanvas(
                    result = result,
                    operatingFreqHz = freqHz,
                    powerColor = labColors.logicHigh,
                    gainColor = MaterialTheme.colorScheme.primary,
                    gridColor = MaterialTheme.colorScheme.outlineVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .testTag("tr_freq_canvas")
                )
            }
        }

        // 6. Winding, Coupling & Impedance Parameters
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "Transformer & Circuit Parameters",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Source Voltage & Frequency Row
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vpText,
                        onValueChange = { vpText = it },
                        label = { Text("Source Vp (V)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("tr_input_vp")
                    )
                    OutlinedTextField(
                        value = freqText,
                        onValueChange = { freqText = it },
                        label = { Text("Freq (${freqUnit.label})") },
                        trailingIcon = {
                            TextButton(
                                onClick = {
                                    val next = (freqUnit.ordinal + 1) % TrFreqUnit.entries.size
                                    freqUnitName = TrFreqUnit.entries[next].name
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text(freqUnit.label, fontWeight = FontWeight.Bold)
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.1f).testTag("tr_input_freq")
                    )
                }

                // Turns Np / Ns Row
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = npText,
                        onValueChange = { npText = it },
                        label = { Text("Primary Turns Np") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("tr_input_np")
                    )
                    OutlinedTextField(
                        value = nsText,
                        onValueChange = { nsText = it },
                        label = { Text("Secondary Turns Ns") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("tr_input_ns")
                    )
                }

                // Source Rs & Load RL / XL
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rsText,
                        onValueChange = { rsText = it },
                        label = { Text("Source Zs (Ω)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("tr_input_rs")
                    )
                    OutlinedTextField(
                        value = rlText,
                        onValueChange = { rlText = it },
                        label = { Text("Load RL (Ω)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("tr_input_rl")
                    )
                    OutlinedTextField(
                        value = xlText,
                        onValueChange = { xlText = it },
                        label = { Text("React XL (Ω)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("tr_input_xl")
                    )
                }

                if (mode == TransformerModelMode.COUPLED) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = l1Text,
                            onValueChange = { l1Text = it },
                            label = { Text("L1 (${l1Unit.label})") },
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        val next = (l1Unit.ordinal + 1) % TrIndUnit.entries.size
                                        l1UnitName = TrIndUnit.entries[next].name
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(l1Unit.label, fontWeight = FontWeight.Bold)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("tr_input_l1")
                        )
                        OutlinedTextField(
                            value = l2Text,
                            onValueChange = { l2Text = it },
                            label = { Text("L2 (${l2Unit.label})") },
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        val next = (l2Unit.ordinal + 1) % TrIndUnit.entries.size
                                        l2UnitName = TrIndUnit.entries[next].name
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(l2Unit.label, fontWeight = FontWeight.Bold)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("tr_input_l2")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = kText,
                            onValueChange = { kText = it },
                            label = { Text("Coupling k") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.9f).testTag("tr_input_k")
                        )
                        Slider(
                            value = kVal.toFloat().coerceIn(0.1f, 0.9999f),
                            onValueChange = {
                                kText = String.format(Locale.US, "%.3f", it)
                            },
                            valueRange = 0.1f..0.999f,
                            modifier = Modifier.weight(1.3f).testTag("tr_slider_k")
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rw1Text,
                            onValueChange = { rw1Text = it },
                            label = { Text("Pri DCR (Ω)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rw2Text,
                            onValueChange = { rw2Text = it },
                            label = { Text("Sec DCR (Ω)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = areaCm2Text,
                            onValueChange = { areaCm2Text = it },
                            label = { Text("Core Ac (cm²)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = areaCm2Text,
                        onValueChange = { areaCm2Text = it },
                        label = { Text("Core Cross-Section Ac (cm²)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 7. Magnetic & Two-Port Engineering Telemetry
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("tr_details_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Mutual Coupling, Core Flux & Matching Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                TrDetailRow(
                    "Mutual Inductance M = k√(L1·L2)",
                    TransformerDesignEngine.formatEng(result.mutualInductanceH, "H")
                )
                TrDetailRow(
                    "Series Aiding / Opposing L",
                    "${TransformerDesignEngine.formatEng(result.seriesAidingLH, "H")} / ${TransformerDesignEngine.formatEng(result.seriesOpposingLH, "H")}"
                )
                if (mode == TransformerModelMode.COUPLED) {
                    TrDetailRow(
                        "Leakage Inductance (Lℓ1 / Lℓ2)",
                        "${TransformerDesignEngine.formatEng(result.leakageL1H, "H")} / ${TransformerDesignEngine.formatEng(result.leakageL2H, "H")}"
                    )
                    TrDetailRow(
                        "Magnetizing Inductance Lm",
                        TransformerDesignEngine.formatEng(result.magnetizingLmH, "H")
                    )
                    TrDetailRow(
                        "Complex Zin (Re + jIm)",
                        "${String.format(Locale.US, "%.2f", result.inputImpedanceRealOhm)} ${if (result.inputImpedanceImagOhm >= 0) "+" else "−"} j${String.format(Locale.US, "%.2f", abs(result.inputImpedanceImagOhm))} Ω"
                    )
                    TrDetailRow(
                        "Copper Winding Losses",
                        TransformerDesignEngine.formatEng(result.windingLossW, "W")
                    )
                }
                TrDetailRow(
                    "Peak Core Flux Bmax",
                    "${String.format(Locale.US, "%.3f", result.peakFluxDensityT)} T" +
                        if (result.peakFluxDensityT > 1.5) " (SATURATION RISK!)" else ""
                )
                TrDetailRow(
                    "Reflection Coefficient |Γ|",
                    String.format(Locale.US, "%.3f", result.reflectionCoeffMag)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Transformer Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = "a=${String.format(Locale.US, "%.2f", result.effectiveTurnsRatio)}:1 • ${vpText}V→${TransformerDesignEngine.formatEng(result.secondaryVoltageV, "V")}"
                    val data = "$modeName|$polarityName|$vpText|$freqText|$freqUnitName|$npText|$nsText|$rsText|$rlText|$xlText|$areaCm2Text"
                    onSavePreset(TRANSFORMER_LAB_KEY, trimmed, summary, data)
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun TrMetricTile(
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
private fun TrDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TransformerSchematicCanvas(
    result: TransformerDesignResult,
    primaryColor: Color,
    secondaryColor: Color,
    coreColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val monoStyle = TextStyle(
        color = labelColor,
        fontSize = 10.sp,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val coilH = size.height * 0.54f
        val topY = cy - coilH * 0.5f
        val botY = cy + coilH * 0.5f

        val ratio = result.effectiveTurnsRatio.coerceIn(0.25, 4.0)
        val priBumps = (3 + (ratio - 1.0)).roundToInt().coerceIn(3, 6)
        val secBumps = (3 + (1.0 / ratio - 1.0)).roundToInt().coerceIn(3, 6)

        val gapFromCore = 18.dp.toPx()
        val coilWidth = 14.dp.toPx()

        // Core laminated bars (dashed if coupled with leakage k < 0.995)
        val isLeaky = result.mode == TransformerModelMode.COUPLED
        val corePathEffect = if (isLeaky) PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f) else null
        drawLine(
            color = coreColor,
            start = Offset(cx - 4.dp.toPx(), topY - 4.dp.toPx()),
            end = Offset(cx - 4.dp.toPx(), botY + 4.dp.toPx()),
            strokeWidth = 2.6.dp.toPx(),
            pathEffect = corePathEffect
        )
        drawLine(
            color = coreColor,
            start = Offset(cx + 4.dp.toPx(), topY - 4.dp.toPx()),
            end = Offset(cx + 4.dp.toPx(), botY + 4.dp.toPx()),
            strokeWidth = 2.6.dp.toPx(),
            pathEffect = corePathEffect
        )

        // Primary winding arcs + leads
        val priX = cx - gapFromCore
        drawLine(primaryColor, Offset(priX - 38.dp.toPx(), topY), Offset(priX, topY), strokeWidth = 2.2.dp.toPx())
        drawLine(primaryColor, Offset(priX - 38.dp.toPx(), botY), Offset(priX, botY), strokeWidth = 2.2.dp.toPx())
        val priBumpH = coilH / priBumps
        for (i in 0 until priBumps) {
            val y0 = topY + i * priBumpH
            drawArc(
                color = primaryColor,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(priX - coilWidth * 0.5f, y0),
                size = Size(coilWidth, priBumpH),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Secondary winding arcs + leads
        val secX = cx + gapFromCore
        drawLine(secondaryColor, Offset(secX, topY), Offset(secX + 38.dp.toPx(), topY), strokeWidth = 2.2.dp.toPx())
        drawLine(secondaryColor, Offset(secX, botY), Offset(secX + 38.dp.toPx(), botY), strokeWidth = 2.2.dp.toPx())
        val secBumpH = coilH / secBumps
        for (i in 0 until secBumps) {
            val y0 = topY + i * secBumpH
            drawArc(
                color = secondaryColor,
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(secX - coilWidth * 0.5f, y0),
                size = Size(coilWidth, secBumpH),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Dot polarity markers
        drawCircle(primaryColor, radius = 3.8.dp.toPx(), center = Offset(priX - 10.dp.toPx(), topY + 6.dp.toPx()))
        val secDotY = if (result.polarity == TransformerPolarity.IN_PHASE) topY + 6.dp.toPx() else botY - 6.dp.toPx()
        drawCircle(secondaryColor, radius = 3.8.dp.toPx(), center = Offset(secX + 10.dp.toPx(), secDotY))

        // Labels on left (Primary) and right (Secondary)
        val priLbl = textMeasurer.measure(
            "Vp=${TransformerDesignEngine.formatEng(result.primaryVoltageV, "V")}\nZin=${TransformerDesignEngine.formatEng(result.inputImpedanceMagOhm, "Ω")}",
            monoStyle.copy(color = primaryColor)
        )
        val secLbl = textMeasurer.measure(
            "Vs=${TransformerDesignEngine.formatEng(result.secondaryVoltageV, "V")}\nIs=${TransformerDesignEngine.formatEng(result.secondaryCurrentA, "A")}",
            monoStyle.copy(color = secondaryColor)
        )
        val ratioLbl = textMeasurer.measure(
            "a=${String.format(Locale.US, "%.2f", result.effectiveTurnsRatio)}:1",
            monoStyle
        )

        drawText(priLbl, topLeft = Offset(6.dp.toPx(), cy - priLbl.size.height * 0.5f))
        drawText(secLbl, topLeft = Offset(size.width - secLbl.size.width - 6.dp.toPx(), cy - secLbl.size.height * 0.5f))
        drawText(ratioLbl, topLeft = Offset(cx - ratioLbl.size.width * 0.5f, 4.dp.toPx()))
    }
}

@Composable
private fun TransformerFrequencyCanvas(
    result: TransformerDesignResult,
    operatingFreqHz: Double,
    powerColor: Color,
    gainColor: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(color = labelColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)

    Canvas(modifier = modifier) {
        val pts = result.sweepPoints
        if (pts.size < 2) return@Canvas

        val padL = 10.dp.toPx()
        val padR = 10.dp.toPx()
        val padT = 12.dp.toPx()
        val padB = 20.dp.toPx()
        val chartW = (size.width - padL - padR).coerceAtLeast(10f)
        val chartH = (size.height - padT - padB).coerceAtLeast(10f)

        for (i in 0..3) {
            val y = padT + chartH * (i / 3f)
            drawLine(gridColor.copy(alpha = 0.45f), Offset(padL, y), Offset(padL + chartW, y), strokeWidth = 1f)
        }

        // Power Transfer curve (0..100%)
        val pwrPath = Path()
        pts.forEachIndexed { idx, p ->
            val x = padL + (idx.toFloat() / (pts.size - 1)) * chartW
            val y = padT + chartH * (1f - (p.powerTransferPercent.toFloat() / 100f).coerceIn(0f, 1f))
            if (idx == 0) pwrPath.moveTo(x, y) else pwrPath.lineTo(x, y)
        }
        drawPath(
            path = pwrPath,
            color = powerColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Gain dB curve normalized to observed [minDb, maxDb]
        val minDb = pts.minOf { it.gainDb }
        val maxDb = max(pts.maxOf { it.gainDb }, minDb + 3.0)
        val gainPath = Path()
        pts.forEachIndexed { idx, p ->
            val x = padL + (idx.toFloat() / (pts.size - 1)) * chartW
            val norm = ((p.gainDb - minDb) / (maxDb - minDb)).toFloat().coerceIn(0f, 1f)
            val y = padT + chartH * (1f - norm)
            if (idx == 0) gainPath.moveTo(x, y) else gainPath.lineTo(x, y)
        }
        drawPath(
            path = gainPath,
            color = gainColor.copy(alpha = 0.72f),
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
            )
        )

        // Operating frequency center cursor
        val cx = padL + chartW * 0.5f
        drawLine(
            color = gainColor,
            start = Offset(cx, padT),
            end = Offset(cx, padT + chartH),
            strokeWidth = 1.5.dp.toPx()
        )

        val fStartLbl = textMeasurer.measure(TransformerDesignEngine.formatEng(pts.first().freqHz, "Hz"), axisStyle)
        val fCenterLbl = textMeasurer.measure("f0=" + TransformerDesignEngine.formatEng(operatingFreqHz, "Hz"), axisStyle)
        val fEndLbl = textMeasurer.measure(TransformerDesignEngine.formatEng(pts.last().freqHz, "Hz"), axisStyle)
        val labelY = padT + chartH + 4.dp.toPx()

        drawText(fStartLbl, topLeft = Offset(padL, labelY))
        drawText(fCenterLbl, topLeft = Offset((cx - fCenterLbl.size.width * 0.5f).coerceIn(padL, padL + chartW - fCenterLbl.size.width), labelY))
        drawText(fEndLbl, topLeft = Offset(padL + chartW - fEndLbl.size.width, labelY))
    }
}
