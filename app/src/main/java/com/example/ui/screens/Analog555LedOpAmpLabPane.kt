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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.Analog555LedOpAmpEngine
import com.example.domain.calculators.Analog555LedOpAmpEngine.OpAmpTopology
import com.example.domain.calculators.Analog555LedOpAmpEngine.TimerMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val ANALOG_LAB_KEY = "analog_555_led_opamp_lab"

@Composable
fun Analog555LedOpAmpLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 555 Timer, 1 = LED, 2 = Op-Amp
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == ANALOG_LAB_KEY } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("analog_555_led_opamp_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Pinned mode selector above scroll container
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                label = { Text("555 Timer", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("analog_tab_555")
            )
            FilterChip(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                label = { Text("LED Resistor", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("analog_tab_led")
            )
            FilterChip(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                label = { Text("Op-Amp Gain", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("analog_tab_opamp")
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> Timer555SubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("555|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                1 -> LedResistorSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("LED|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                else -> OpAmpGainSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("OPAMP|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun Timer555SubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var modeName by rememberSaveable { mutableStateOf(TimerMode.ASTABLE.name) }
    var r1Text by rememberSaveable { mutableStateOf("1000") }
    var r2Text by rememberSaveable { mutableStateOf("6800") }
    var cText by rememberSaveable { mutableStateOf("0.1") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val mode = TimerMode.valueOf(modeName)
    val r1 = r1Text.toDoubleOrNull() ?: 0.0
    val r2 = r2Text.toDoubleOrNull() ?: 0.0
    val cUf = cText.toDoubleOrNull() ?: 0.0

    val astable = remember(r1, r2, cUf) { Analog555LedOpAmpEngine.computeAstable(r1, r2, cUf) }
    val monostable = remember(r1, cUf) { Analog555LedOpAmpEngine.computeMonostable(r1, cUf) }

    LaunchedEffect(mode, astable, monostable) {
        if (mode == TimerMode.ASTABLE && astable.isValid) {
            onReportSnapshot(
                listOf(
                    "Mode" to "555 Astable Oscillator",
                    "R1 / R2 / C" to "${Analog555LedOpAmpEngine.formatOhm(r1)} / ${Analog555LedOpAmpEngine.formatOhm(r2)} / $cUf µF",
                    "Frequency" to Analog555LedOpAmpEngine.formatFreq(astable.frequencyHz),
                    "Duty Cycle" to "${Analog555LedOpAmpEngine.formatNum(astable.dutyCyclePct)}%",
                    "High Time (tH)" to Analog555LedOpAmpEngine.formatDuration(astable.tHighSec),
                    "Low Time (tL)" to Analog555LedOpAmpEngine.formatDuration(astable.tLowSec),
                    "Period (T)" to Analog555LedOpAmpEngine.formatDuration(astable.periodSec)
                ),
                "f = 1.44 / ((R1 + 2·R2)·C) | D = (R1 + R2) / (R1 + 2·R2)"
            )
        } else if (mode == TimerMode.MONOSTABLE && monostable.isValid) {
            onReportSnapshot(
                listOf(
                    "Mode" to "555 Monostable One-Shot",
                    "R / C" to "${Analog555LedOpAmpEngine.formatOhm(r1)} / $cUf µF",
                    "Pulse Width (tW)" to Analog555LedOpAmpEngine.formatDuration(monostable.pulseWidthSec),
                    "Max Trigger Rate" to Analog555LedOpAmpEngine.formatFreq(monostable.maxTriggerHz)
                ),
                "tW = 1.1 · R · C"
            )
        }
    }

    // Mode toggle + save current preset
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TimerMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { modeName = m.name },
                    label = { Text(m.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("timer_mode_${m.name.lowercase()}")
                )
            }
        }
        IconButton(
            onClick = {
                saveName = if (mode == TimerMode.ASTABLE && astable.isValid) {
                    "555 ${Analog555LedOpAmpEngine.formatFreq(astable.frequencyHz)}"
                } else if (monostable.isValid) {
                    "555 ${Analog555LedOpAmpEngine.formatDuration(monostable.pulseWidthSec)}"
                } else {
                    "555 Custom"
                }
                showSaveDialog = true
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("analog_save_preset_btn")
        ) {
            Icon(
                Icons.Default.BookmarkAdd,
                contentDescription = "Save custom 555 preset",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }

    // Worked presets
    Text(
        "Worked Design Presets",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Analog555LedOpAmpEngine.timerPresets.forEach { preset ->
            AssistChip(
                onClick = {
                    modeName = preset.mode.name
                    r1Text = Analog555LedOpAmpEngine.formatNum(preset.r1Ohm)
                    if (preset.mode == TimerMode.ASTABLE) {
                        r2Text = Analog555LedOpAmpEngine.formatNum(preset.r2Ohm)
                    }
                    cText = Analog555LedOpAmpEngine.formatNum(preset.cMicroF)
                },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("timer_preset_${preset.id}")
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            savedPresets.forEach { p ->
                SavedPresetChipRow(
                    preset = p,
                    onApply = {
                        val parts = p.data.split('|')
                        if (parts.size >= 5) {
                            modeName = parts[1]
                            r1Text = parts[2]
                            r2Text = parts[3]
                            cText = parts[4]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    // Inputs
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumericField(
            value = r1Text,
            onValueChange = { r1Text = it },
            label = if (mode == TimerMode.ASTABLE) "R1 (Ω)" else "R (Ω)",
            modifier = Modifier.weight(1f).testTag("timer_r1_input")
        )
        if (mode == TimerMode.ASTABLE) {
            NumericField(
                value = r2Text,
                onValueChange = { r2Text = it },
                label = "R2 (Ω)",
                modifier = Modifier.weight(1f).testTag("timer_r2_input")
            )
        }
        NumericField(
            value = cText,
            onValueChange = { cText = it },
            label = "C (µF)",
            modifier = Modifier.weight(1f).testTag("timer_c_input")
        )
    }

    // Results card
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("timer_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mode == TimerMode.ASTABLE && astable.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("OUTPUT FREQUENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Analog555LedOpAmpEngine.formatFreq(astable.frequencyHz),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.logicHigh
                        )
                    }
                    CopyIconButton(
                        textToCopy = "555 Astable: f=${Analog555LedOpAmpEngine.formatFreq(astable.frequencyHz)}, Duty=${Analog555LedOpAmpEngine.formatNum(astable.dutyCyclePct)}%, tH=${Analog555LedOpAmpEngine.formatDuration(astable.tHighSec)}, tL=${Analog555LedOpAmpEngine.formatDuration(astable.tLowSec)}",
                        contentDescription = "Copy 555 timing summary",
                        testTag = "copy_555_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Duty Cycle", "${Analog555LedOpAmpEngine.formatNum(astable.dutyCyclePct)}%")
                CopyableMonoRow("High Time (tH)", Analog555LedOpAmpEngine.formatDuration(astable.tHighSec))
                CopyableMonoRow("Low Time (tL)", Analog555LedOpAmpEngine.formatDuration(astable.tLowSec))
                CopyableMonoRow("Period (T)", Analog555LedOpAmpEngine.formatDuration(astable.periodSec))

                SquareWavePreview(
                    dutyFraction = (astable.dutyCyclePct / 100.0).toFloat().coerceIn(0.05f, 0.95f),
                    isMonostable = false
                )
            } else if (mode == TimerMode.MONOSTABLE && monostable.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PULSE WIDTH (tW)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Analog555LedOpAmpEngine.formatDuration(monostable.pulseWidthSec),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.logicHigh
                        )
                    }
                    CopyIconButton(
                        textToCopy = "555 Monostable: tW=${Analog555LedOpAmpEngine.formatDuration(monostable.pulseWidthSec)} (R=${Analog555LedOpAmpEngine.formatOhm(r1)}, C=$cUf µF)",
                        contentDescription = "Copy 555 pulse summary",
                        testTag = "copy_555_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Max Trigger Rate", Analog555LedOpAmpEngine.formatFreq(monostable.maxTriggerHz))
                SquareWavePreview(dutyFraction = 0.5f, isMonostable = true)
            } else {
                Text("Enter positive R and C values to calculate timing.", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    TipBanner("Bypass Pin 5 (CTRL) to GND with a 10 nF capacitor and add 100 nF across VCC–GND for jitter-free output.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save 555 Timer Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = if (mode == TimerMode.ASTABLE && astable.isValid) {
                        "Astable ${Analog555LedOpAmpEngine.formatFreq(astable.frequencyHz)} (${Analog555LedOpAmpEngine.formatNum(astable.dutyCyclePct)}%)"
                    } else if (monostable.isValid) {
                        "One-Shot ${Analog555LedOpAmpEngine.formatDuration(monostable.pulseWidthSec)}"
                    } else {
                        "R1=$r1Text Ω, C=$cText µF"
                    }
                    onSavePreset(ANALOG_LAB_KEY, trimmed, summary, "555|${mode.name}|$r1Text|$r2Text|$cText")
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun SquareWavePreview(dutyFraction: Float, isMonostable: Boolean) {
    val traceColor = LocalLabColors.current.logicHigh
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, gridColor),
        modifier = Modifier.fillMaxWidth().height(76.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 14.dp)) {
            val w = size.width
            val h = size.height
            drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f)

            val path = Path()
            if (isMonostable) {
                path.moveTo(0f, h)
                path.lineTo(w * 0.2f, h)
                path.lineTo(w * 0.2f, 0f)
                path.lineTo(w * 0.72f, 0f)
                path.lineTo(w * 0.72f, h)
                path.lineTo(w, h)
            } else {
                val cycles = 3
                val cycleW = w / cycles
                path.moveTo(0f, h)
                for (i in 0 until cycles) {
                    val x0 = i * cycleW
                    val xDrop = x0 + cycleW * dutyFraction
                    val xEnd = x0 + cycleW
                    path.lineTo(x0, 0f)
                    path.lineTo(xDrop, 0f)
                    path.lineTo(xDrop, h)
                    path.lineTo(xEnd, h)
                }
            }
            drawPath(path, color = traceColor, style = Stroke(width = 4f))
        }
    }
}

@Composable
private fun LedResistorSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var vSupplyText by rememberSaveable { mutableStateOf("5") }
    var vfText by rememberSaveable { mutableStateOf("2.0") }
    var ifMaText by rememberSaveable { mutableStateOf("15") }
    var seriesText by rememberSaveable { mutableStateOf("1") }
    var stringsText by rememberSaveable { mutableStateOf("1") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val supplyV = vSupplyText.toDoubleOrNull() ?: 0.0
    val vf = vfText.toDoubleOrNull() ?: 0.0
    val ifMa = ifMaText.toDoubleOrNull() ?: 0.0
    val series = seriesText.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val strings = stringsText.toIntOrNull()?.coerceAtLeast(1) ?: 1

    val res = remember(supplyV, vf, ifMa, series, strings) {
        Analog555LedOpAmpEngine.computeLedResistor(supplyV, vf, ifMa, series, strings)
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Supply Voltage" to "${Analog555LedOpAmpEngine.formatNum(supplyV)} V",
                    "LED Chain Vf" to "${Analog555LedOpAmpEngine.formatNum(res.totalVf)} V ($series series × $strings parallel)",
                    "Exact Resistor" to Analog555LedOpAmpEngine.formatOhm(res.exactResistorOhm),
                    "Nearest E12 (Safe)" to Analog555LedOpAmpEngine.formatOhm(res.nearestE12Ohm),
                    "Nearest E24 (Safe)" to Analog555LedOpAmpEngine.formatOhm(res.nearestE24Ohm),
                    "Actual If (E12)" to "${Analog555LedOpAmpEngine.formatNum(res.actualIfMaWithE12)} mA / string",
                    "Resistor Power" to "${Analog555LedOpAmpEngine.formatNum(res.resistorPowerMw)} mW (use ≥ ${res.recommendedWattageW} W)",
                    "Efficiency" to "${Analog555LedOpAmpEngine.formatNum(res.efficiencyPct)}%"
                ),
                "R = (Vs − N·Vf) / Itotal | P = (Vs − N·Vf)² / R"
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Worked Design Presets",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(
            onClick = {
                saveName = if (res.isValid) {
                    "LED ${Analog555LedOpAmpEngine.formatNum(supplyV)}V → ${Analog555LedOpAmpEngine.formatOhm(res.nearestE12Ohm)}"
                } else {
                    "LED Custom"
                }
                showSaveDialog = true
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("analog_save_preset_btn")
        ) {
            Icon(
                Icons.Default.BookmarkAdd,
                contentDescription = "Save custom LED preset",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Analog555LedOpAmpEngine.ledPresets.forEach { preset ->
            AssistChip(
                onClick = {
                    vSupplyText = Analog555LedOpAmpEngine.formatNum(preset.supplyV)
                    vfText = Analog555LedOpAmpEngine.formatNum(preset.ledVf)
                    ifMaText = Analog555LedOpAmpEngine.formatNum(preset.ledIfMa)
                    seriesText = preset.ledsInSeries.toString()
                    stringsText = preset.parallelStrings.toString()
                },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("led_preset_${preset.id}")
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            savedPresets.forEach { p ->
                SavedPresetChipRow(
                    preset = p,
                    onApply = {
                        val parts = p.data.split('|')
                        if (parts.size >= 6) {
                            vSupplyText = parts[1]
                            vfText = parts[2]
                            ifMaText = parts[3]
                            seriesText = parts[4]
                            stringsText = parts[5]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumericField(vSupplyText, { vSupplyText = it }, "Vs (V)", Modifier.weight(1f).testTag("led_vs_input"))
        NumericField(vfText, { vfText = it }, "LED Vf (V)", Modifier.weight(1f).testTag("led_vf_input"))
        NumericField(ifMaText, { ifMaText = it }, "If (mA)", Modifier.weight(1f).testTag("led_if_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumericField(seriesText, { seriesText = it }, "LEDs in Series", Modifier.weight(1f))
        NumericField(stringsText, { stringsText = it }, "Parallel Strings", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("led_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("NEAREST E12 RESISTOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Analog555LedOpAmpEngine.formatOhm(res.nearestE12Ohm),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.voltagePositive
                        )
                    }
                    CopyIconButton(
                        textToCopy = "LED R=${Analog555LedOpAmpEngine.formatOhm(res.exactResistorOhm)} (E12: ${Analog555LedOpAmpEngine.formatOhm(res.nearestE12Ohm)}, E24: ${Analog555LedOpAmpEngine.formatOhm(res.nearestE24Ohm)}), P=${Analog555LedOpAmpEngine.formatNum(res.resistorPowerMw)} mW (≥${res.recommendedWattageW} W)",
                        contentDescription = "Copy LED resistor result",
                        testTag = "copy_led_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Exact Value", Analog555LedOpAmpEngine.formatOhm(res.exactResistorOhm))
                CopyableMonoRow("Nearest E24 (Safe)", Analog555LedOpAmpEngine.formatOhm(res.nearestE24Ohm))
                CopyableMonoRow("Actual If w/ E12", "${Analog555LedOpAmpEngine.formatNum(res.actualIfMaWithE12)} mA / string")
                CopyableMonoRow("Resistor Power", "${Analog555LedOpAmpEngine.formatNum(res.resistorPowerMw)} mW (use ≥ ${res.recommendedWattageW} W)")
                CopyableMonoRow("LED Efficiency", "${Analog555LedOpAmpEngine.formatNum(res.efficiencyPct)}%")
                if (res.warning.isNotBlank()) {
                    WarningBanner(res.warning)
                }
            } else {
                WarningBanner(res.warning)
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save LED Resistor Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = if (res.isValid) {
                        "${vSupplyText}V / ${series}S${strings}P → E12 ${Analog555LedOpAmpEngine.formatOhm(res.nearestE12Ohm)}"
                    } else {
                        "Vs=${vSupplyText}V, Vf=${vfText}V"
                    }
                    onSavePreset(ANALOG_LAB_KEY, trimmed, summary, "LED|$vSupplyText|$vfText|$ifMaText|$seriesText|$stringsText")
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun OpAmpGainSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var topologyName by rememberSaveable { mutableStateOf(OpAmpTopology.NON_INVERTING.name) }
    var rInText by rememberSaveable { mutableStateOf("1000") }
    var rFbText by rememberSaveable { mutableStateOf("10000") }
    var vIn1Text by rememberSaveable { mutableStateOf("0.5") }
    var vIn2Text by rememberSaveable { mutableStateOf("1.25") }
    var vPosText by rememberSaveable { mutableStateOf("12") }
    var vNegText by rememberSaveable { mutableStateOf("-12") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val topology = OpAmpTopology.valueOf(topologyName)
    val rIn = rInText.toDoubleOrNull() ?: 0.0
    val rFb = rFbText.toDoubleOrNull() ?: 0.0
    val vIn1 = vIn1Text.toDoubleOrNull() ?: 0.0
    val vIn2 = vIn2Text.toDoubleOrNull() ?: 0.0
    val vPos = vPosText.toDoubleOrNull() ?: 12.0
    val vNeg = vNegText.toDoubleOrNull() ?: -12.0

    val res = remember(topology, rIn, rFb, vIn1, vIn2, vPos, vNeg) {
        Analog555LedOpAmpEngine.computeOpAmp(topology, rIn, rFb, vIn1, vIn2, vPos, vNeg)
    }

    LaunchedEffect(topology, res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to topology.label,
                    "Gain (Av)" to "${Analog555LedOpAmpEngine.formatNum(res.gainLinear)} V/V (${Analog555LedOpAmpEngine.formatNum(res.gainDb)} dB)",
                    "Ideal Vout" to "${Analog555LedOpAmpEngine.formatNum(res.vOutIdeal)} V",
                    "Clamped Vout" to "${Analog555LedOpAmpEngine.formatNum(res.vOutClamped)} V${if (res.isClipped) " (CLIPPED)" else ""}",
                    "Rails" to "${Analog555LedOpAmpEngine.formatNum(vNeg)} V to +${Analog555LedOpAmpEngine.formatNum(vPos)} V",
                    "Phase Shift" to "${res.phaseShiftDeg}°"
                ),
                topology.formula
            )
        }
    }

    // Topology chips
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OpAmpTopology.entries.forEach { topo ->
            FilterChip(
                selected = topology == topo,
                onClick = { topologyName = topo.name },
                label = { Text(topo.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("opamp_topo_${topo.name.lowercase()}")
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Worked Design Presets",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(
            onClick = {
                saveName = if (res.isValid) {
                    "${topology.label} ${Analog555LedOpAmpEngine.formatNum(res.gainLinear)}×"
                } else {
                    "Op-Amp Custom"
                }
                showSaveDialog = true
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("analog_save_preset_btn")
        ) {
            Icon(
                Icons.Default.BookmarkAdd,
                contentDescription = "Save custom Op-Amp preset",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Analog555LedOpAmpEngine.opAmpPresets.forEach { preset ->
            AssistChip(
                onClick = {
                    topologyName = preset.topology.name
                    rInText = Analog555LedOpAmpEngine.formatNum(preset.rInOhm)
                    rFbText = Analog555LedOpAmpEngine.formatNum(preset.rFbOhm)
                    vIn1Text = Analog555LedOpAmpEngine.formatNum(preset.vIn1)
                    vIn2Text = Analog555LedOpAmpEngine.formatNum(preset.vIn2)
                    vPosText = Analog555LedOpAmpEngine.formatNum(preset.vRailPos)
                    vNegText = Analog555LedOpAmpEngine.formatNum(preset.vRailNeg)
                },
                label = { Text(preset.label) },
                modifier = Modifier.testTag("opamp_preset_${preset.id}")
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            savedPresets.forEach { p ->
                SavedPresetChipRow(
                    preset = p,
                    onApply = {
                        val parts = p.data.split('|')
                        if (parts.size >= 8) {
                            topologyName = parts[1]
                            rInText = parts[2]
                            rFbText = parts[3]
                            vIn1Text = parts[4]
                            vIn2Text = parts[5]
                            vPosText = parts[6]
                            vNegText = parts[7]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    if (topology != OpAmpTopology.FOLLOWER) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumericField(rInText, { rInText = it }, "Rin (Ω)", Modifier.weight(1f).testTag("opamp_rin_input"))
            NumericField(rFbText, { rFbText = it }, "Rf (Ω)", Modifier.weight(1f).testTag("opamp_rf_input"))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumericField(
            value = vIn1Text,
            onValueChange = { vIn1Text = it },
            label = if (topology == OpAmpTopology.DIFFERENTIAL) "V1 (−) (V)" else "Vin (V)",
            modifier = Modifier.weight(1f).testTag("opamp_vin_input")
        )
        if (topology == OpAmpTopology.DIFFERENTIAL) {
            NumericField(vIn2Text, { vIn2Text = it }, "V2 (+) (V)", Modifier.weight(1f))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumericField(vNegText, { vNegText = it }, "V− Rail (V)", Modifier.weight(1f))
        NumericField(vPosText, { vPosText = it }, "V+ Rail (V)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (res.isClipped) 1.5.dp else 1.dp,
            color = if (res.isClipped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth().testTag("opamp_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(
                            if (res.isClipped) "OUTPUT (CLIPPED AT RAIL)" else "CLAMPED OUTPUT (Vout)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (res.isClipped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${Analog555LedOpAmpEngine.formatNum(res.vOutClamped)} V",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (res.isClipped) MaterialTheme.colorScheme.error else labColors.currentFlow
                        )
                    }
                    CopyIconButton(
                        textToCopy = "Op-Amp ${topology.label}: Av=${Analog555LedOpAmpEngine.formatNum(res.gainLinear)} (${Analog555LedOpAmpEngine.formatNum(res.gainDb)} dB), Vout=${Analog555LedOpAmpEngine.formatNum(res.vOutClamped)} V${if (res.isClipped) " [CLIPPED]" else ""}",
                        contentDescription = "Copy Op-Amp result",
                        testTag = "copy_opamp_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Voltage Gain (Av)", "${Analog555LedOpAmpEngine.formatNum(res.gainLinear)} V/V")
                CopyableMonoRow("Gain (dB)", "${Analog555LedOpAmpEngine.formatNum(res.gainDb)} dB")
                CopyableMonoRow("Ideal Unclipped Vout", "${Analog555LedOpAmpEngine.formatNum(res.vOutIdeal)} V")
                CopyableMonoRow(
                    "Input Impedance",
                    res.inputImpedanceOhm?.let { Analog555LedOpAmpEngine.formatOhm(it) } ?: "Very High (~MΩ–GΩ)"
                )
                CopyableMonoRow("Phase Shift", "${res.phaseShiftDeg}°")
                if (res.isClipped) {
                    WarningBanner("Output exceeds supply rails (${Analog555LedOpAmpEngine.formatNum(vNeg)} V to +${Analog555LedOpAmpEngine.formatNum(vPos)} V). Reduce gain or Vin.")
                }
            } else {
                WarningBanner("Check that V+ rail > V− rail and resistor values are valid.")
            }
        }
    }

    TipBanner("Formula: ${topology.formula}. Non-rail-to-rail op-amps (LM358/LM741) swing 1.2–2 V shy of the supply rails.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Op-Amp Gain Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = if (res.isValid) {
                        "${topology.label} Av=${Analog555LedOpAmpEngine.formatNum(res.gainLinear)} (${Analog555LedOpAmpEngine.formatNum(res.gainDb)} dB)"
                    } else {
                        "${topology.label} Rf=$rFbText Ω"
                    }
                    onSavePreset(ANALOG_LAB_KEY, trimmed, summary, "OPAMP|${topology.name}|$rInText|$rFbText|$vIn1Text|$vIn2Text|$vPosText|$vNegText")
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun NumericField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
private fun TipBanner(text: String) {
    val labColors = LocalLabColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Lightbulb,
                contentDescription = null,
                tint = labColors.warningColor,
                modifier = Modifier.size(18.dp).padding(top = 1.dp)
            )
            Text(text = text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun WarningBanner(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp).padding(top = 2.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}
