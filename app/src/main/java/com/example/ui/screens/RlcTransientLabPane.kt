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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.RlcTransientEngine
import com.example.domain.calculators.RlcTransientEngine.RlcLabMode
import com.example.domain.calculators.RlcTransientEngine.WaveSample
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val RLC_LAB_KEY = "rlc_transient_lab"

@Composable
fun RlcTransientLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var modeName by rememberSaveable { mutableStateOf(RlcLabMode.RLC_RESONANCE.name) }
    val activeMode = RlcLabMode.entries.firstOrNull { it.name == modeName } ?: RlcLabMode.RLC_RESONANCE
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == RLC_LAB_KEY } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("rlc_transient_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RlcLabMode.entries.forEach { m ->
                FilterChip(
                    selected = activeMode == m,
                    onClick = { modeName = m.name },
                    label = { Text(m.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("rlc_tab_${m.name.lowercase()}")
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeMode) {
                RlcLabMode.RC_STEP -> RcStepSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("RC|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                RlcLabMode.RL_STEP -> RlStepSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("RL|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                RlcLabMode.RLC_RESONANCE -> RlcResonanceSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("RLC|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun RcStepSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var rText by rememberSaveable { mutableStateOf("1000") }
    var cText by rememberSaveable { mutableStateOf("10") }
    var vText by rememberSaveable { mutableStateOf("5") }
    var charging by rememberSaveable { mutableStateOf(true) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(rText, cText, vText, charging) {
        RlcTransientEngine.computeRc(
            rOhm = rText.toDoubleOrNull() ?: 0.0,
            cUf = cText.toDoubleOrNull() ?: 0.0,
            vStep = vText.toDoubleOrNull() ?: 0.0,
            charging = charging
        )
    }

    LaunchedEffect(res, charging) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "RC ${if (charging) "Charging" else "Discharging"}",
                    "R / C / V" to "${rText} Ω / ${cText} µF / ${vText} V",
                    "Time Constant (τ)" to RlcTransientEngine.formatTime(res.tauSec),
                    "Settling (5τ)" to RlcTransientEngine.formatTime(res.settle5TauSec),
                    "Cutoff (-3 dB)" to RlcTransientEngine.formatFreq(res.cutoffHz),
                    "Energy Stored" to RlcTransientEngine.formatEnergy(res.energyJ)
                ),
                "τ = R·C | vC(t) = Vs·(1 − e^(−t/τ)) | fc = 1/(2πRC)"
            )
        }
    }

    RlcPresetHeaderRow("Worked RC Presets", "rc_save_preset_btn", "Save custom RC preset") {
        saveName = "RC ${rText}Ω ${cText}µF"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RlcTransientEngine.rcPresets.forEach { p ->
            AssistChip(
                onClick = {
                    rText = RlcTransientEngine.formatNum(p.rOhm, 0)
                    cText = RlcTransientEngine.formatNum(p.cUf)
                    vText = RlcTransientEngine.formatNum(p.vStep)
                    charging = p.charging
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("rc_preset_${p.id}")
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
                            rText = parts[1]; cText = parts[2]; vText = parts[3]; charging = parts[4].toBoolean()
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = charging, onClick = { charging = true }, label = { Text("Charge") })
        FilterChip(selected = !charging, onClick = { charging = false }, label = { Text("Discharge") })
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RlcNumField(rText, { rText = it }, "R (Ω)", Modifier.weight(1f).testTag("rc_r_input"))
        RlcNumField(cText, { cText = it }, "C (µF)", Modifier.weight(1f))
        RlcNumField(vText, { vText = it }, "Vstep (V)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("rc_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TIME CONSTANT (τ = RC)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            RlcTransientEngine.formatTime(res.tauSec),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.voltagePositive,
                            modifier = Modifier.testTag("rc_tau_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "RC ${if (charging) "Charge" else "Discharge"} (${rText}Ω, ${cText}µF, ${vText}V): τ=${RlcTransientEngine.formatTime(res.tauSec)}, 5τ=${RlcTransientEngine.formatTime(res.settle5TauSec)}, fc=${RlcTransientEngine.formatFreq(res.cutoffHz)}, E=${RlcTransientEngine.formatEnergy(res.energyJ)}",
                        contentDescription = "Copy RC transient summary",
                        testTag = "copy_rc_result_btn"
                    )
                }
                StepResponseChart(
                    samples = res.samples,
                    refValue = vText.toDoubleOrNull() ?: 5.0,
                    curveColor = labColors.voltagePositive,
                    refColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Settling Time (5τ)", RlcTransientEngine.formatTime(res.settle5TauSec))
                CopyableMonoRow("Corner Freq (-3 dB)", RlcTransientEngine.formatFreq(res.cutoffHz))
                CopyableMonoRow("Peak Current (Vs/R)", "${RlcTransientEngine.formatNum(res.iPeakA * 1000.0, 2)} mA")
                CopyableMonoRow("Stored Energy (½CV²)", RlcTransientEngine.formatEnergy(res.energyJ))
            } else {
                RlcWarningBanner(res.warning)
            }
        }
    }
    RlcTipBanner("At 1τ the capacitor reaches 63.2% of its final voltage; at 5τ it reaches 99.3% (effectively settled).")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save RC Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "RC ${rText}Ω ${cText}µF" }
                val summary = if (res.isValid) "τ=${RlcTransientEngine.formatTime(res.tauSec)}" else "$rText Ω"
                onSavePreset(RLC_LAB_KEY, label, summary, "RC|$rText|$cText|$vText|$charging")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun RlStepSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var rText by rememberSaveable { mutableStateOf("10") }
    var lText by rememberSaveable { mutableStateOf("100") }
    var vText by rememberSaveable { mutableStateOf("12") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(rText, lText, vText) {
        RlcTransientEngine.computeRl(
            rOhm = rText.toDoubleOrNull() ?: 0.0,
            lMh = lText.toDoubleOrNull() ?: 0.0,
            vStep = vText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "RL Step Response",
                    "R / L / V" to "${rText} Ω / ${lText} mH / ${vText} V",
                    "Time Constant (τ)" to RlcTransientEngine.formatTime(res.tauSec),
                    "Steady Current (I_ss)" to "${RlcTransientEngine.formatNum(res.iSteadyA, 3)} A",
                    "Energy (½LI²)" to RlcTransientEngine.formatEnergy(res.energyJ)
                ),
                "τ = L/R | i(t) = (Vs/R)·(1 − e^(−t/τ))"
            )
        }
    }

    RlcPresetHeaderRow("Worked RL Presets", "rl_save_preset_btn", "Save custom RL preset") {
        saveName = "RL ${rText}Ω ${lText}mH"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RlcTransientEngine.rlPresets.forEach { p ->
            AssistChip(
                onClick = {
                    rText = RlcTransientEngine.formatNum(p.rOhm)
                    lText = RlcTransientEngine.formatNum(p.lMh)
                    vText = RlcTransientEngine.formatNum(p.vStep)
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("rl_preset_${p.id}")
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
                        if (parts.size >= 4) {
                            rText = parts[1]; lText = parts[2]; vText = parts[3]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RlcNumField(rText, { rText = it }, "R (Ω)", Modifier.weight(1f).testTag("rl_r_input"))
        RlcNumField(lText, { lText = it }, "L (mH)", Modifier.weight(1f))
        RlcNumField(vText, { vText = it }, "Vstep (V)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("rl_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TIME CONSTANT (τ = L/R)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            RlcTransientEngine.formatTime(res.tauSec),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.currentFlow,
                            modifier = Modifier.testTag("rl_tau_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "RL Step (${rText}Ω, ${lText}mH, ${vText}V): τ=${RlcTransientEngine.formatTime(res.tauSec)}, 5τ=${RlcTransientEngine.formatTime(res.settle5TauSec)}, I_ss=${RlcTransientEngine.formatNum(res.iSteadyA, 3)}A, E=${RlcTransientEngine.formatEnergy(res.energyJ)}",
                        contentDescription = "Copy RL transient summary",
                        testTag = "copy_rl_result_btn"
                    )
                }
                StepResponseChart(
                    samples = res.samples,
                    refValue = res.iSteadyA,
                    curveColor = labColors.currentFlow,
                    refColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Settling Time (5τ)", RlcTransientEngine.formatTime(res.settle5TauSec))
                CopyableMonoRow("Steady-State Current", "${RlcTransientEngine.formatNum(res.iSteadyA, 3)} A")
                CopyableMonoRow("Corner Freq (-3 dB)", RlcTransientEngine.formatFreq(res.cutoffHz))
                CopyableMonoRow("Stored Energy (½LI²)", RlcTransientEngine.formatEnergy(res.energyJ))
                if (res.warning.isNotBlank()) RlcWarningBanner(res.warning)
            } else {
                RlcWarningBanner(res.warning)
            }
        }
    }
    RlcTipBanner("Always place a flyback diode across inductive coils like relays and solenoids to clamp the V = L·di/dt turn-off spike.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save RL Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "RL ${rText}Ω ${lText}mH" }
                val summary = if (res.isValid) "τ=${RlcTransientEngine.formatTime(res.tauSec)}" else "$rText Ω"
                onSavePreset(RLC_LAB_KEY, label, summary, "RL|$rText|$lText|$vText")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun RlcResonanceSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var rText by rememberSaveable { mutableStateOf("25") }
    var lText by rememberSaveable { mutableStateOf("10") }
    var cText by rememberSaveable { mutableStateOf("4") }
    var vText by rememberSaveable { mutableStateOf("5") }
    var isParallel by rememberSaveable { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(rText, lText, cText, vText, isParallel) {
        RlcTransientEngine.computeRlc(
            rOhm = rText.toDoubleOrNull() ?: 0.0,
            lMh = lText.toDoubleOrNull() ?: 0.0,
            cUf = cText.toDoubleOrNull() ?: 0.0,
            vStep = vText.toDoubleOrNull() ?: 0.0,
            isParallel = isParallel
        )
    }

    LaunchedEffect(res, isParallel) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "${if (isParallel) "Parallel" else "Series"} RLC (${res.dampingRegime})",
                    "R / L / C" to "${rText} Ω / ${lText} mH / ${cText} µF",
                    "Resonant Freq (f₀)" to RlcTransientEngine.formatFreq(res.f0Hz),
                    "Damping (ζ) / Q" to "${RlcTransientEngine.formatNum(res.zeta, 3)} / ${RlcTransientEngine.formatNum(res.qFactor, 2)}",
                    "Bandwidth (BW)" to RlcTransientEngine.formatFreq(res.bandwidthHz),
                    "Overshoot" to "${RlcTransientEngine.formatNum(res.overshootPct, 1)}%"
                ),
                "f₀ = 1/(2π√LC) | Q = 1/(2ζ) | BW = f₀/Q"
            )
        }
    }

    RlcPresetHeaderRow("Worked RLC Presets", "rlc_save_preset_btn", "Save custom RLC preset") {
        saveName = "RLC ${RlcTransientEngine.formatFreq(res.f0Hz)} ${res.dampingRegime}"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RlcTransientEngine.rlcPresets.forEach { p ->
            AssistChip(
                onClick = {
                    rText = RlcTransientEngine.formatNum(p.rOhm, 0)
                    lText = RlcTransientEngine.formatNum(p.lMh)
                    cText = RlcTransientEngine.formatNum(p.cUf, 3)
                    vText = RlcTransientEngine.formatNum(p.vStep)
                    isParallel = p.isParallel
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("rlc_preset_${p.id}")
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
                            rText = parts[1]; lText = parts[2]; cText = parts[3]; vText = parts[4]; isParallel = parts[5].toBoolean()
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = !isParallel, onClick = { isParallel = false }, label = { Text("Series RLC") })
        FilterChip(selected = isParallel, onClick = { isParallel = true }, label = { Text("Parallel Tank") })
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RlcNumField(rText, { rText = it }, "R (Ω)", Modifier.weight(1f).testTag("rlc_r_input"))
        RlcNumField(lText, { lText = it }, "L (mH)", Modifier.weight(1f))
        RlcNumField(cText, { cText = it }, "C (µF)", Modifier.weight(1f))
        RlcNumField(vText, { vText = it }, "Vs (V)", Modifier.weight(0.8f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("rlc_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                val accent = when (res.dampingRegime) {
                    "Underdamped" -> labColors.warningColor
                    "Critically Damped" -> labColors.logicHigh
                    else -> labColors.voltagePositive
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${res.dampingRegime.uppercase()} • f₀ = ${RlcTransientEngine.formatFreq(res.f0Hz)}", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                        Text(
                            "ζ = ${RlcTransientEngine.formatNum(res.zeta, 3)}  •  Q = ${RlcTransientEngine.formatNum(res.qFactor, 2)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("rlc_summary_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "${if (isParallel) "Parallel" else "Series"} RLC (${rText}Ω, ${lText}mH, ${cText}µF): ${res.dampingRegime}, f0=${RlcTransientEngine.formatFreq(res.f0Hz)}, ζ=${RlcTransientEngine.formatNum(res.zeta, 3)}, Q=${RlcTransientEngine.formatNum(res.qFactor, 2)}, BW=${RlcTransientEngine.formatFreq(res.bandwidthHz)}, OS=${RlcTransientEngine.formatNum(res.overshootPct, 1)}%",
                        contentDescription = "Copy RLC resonance summary",
                        testTag = "copy_rlc_result_btn"
                    )
                }
                StepResponseChart(
                    samples = res.samples,
                    refValue = vText.toDoubleOrNull() ?: 5.0,
                    curveColor = accent,
                    refColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.fillMaxWidth().height(140.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Resonant Frequency (f₀)", RlcTransientEngine.formatFreq(res.f0Hz))
                CopyableMonoRow("Bandwidth (BW = f₀/Q)", RlcTransientEngine.formatFreq(res.bandwidthHz))
                CopyableMonoRow("Peak Overshoot", "${RlcTransientEngine.formatNum(res.overshootPct, 1)}%")
                CopyableMonoRow("Est. Settling Time", RlcTransientEngine.formatTime(res.settleTimeSec))
                CopyableMonoRow("Attenuation (α)", "${RlcTransientEngine.formatNum(res.alpha, 1)} Np/s")
                if (res.warning.isNotBlank()) RlcWarningBanner(res.warning)
            } else {
                RlcWarningBanner(res.warning)
            }
        }
    }
    RlcTipBanner("In a series RLC circuit, increasing R increases damping ζ and lowers Q. In a parallel tank, increasing R lowers damping and sharpens Q.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save RLC Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "RLC ${RlcTransientEngine.formatFreq(res.f0Hz)}" }
                val summary = if (res.isValid) "${res.dampingRegime} • f₀ ${RlcTransientEngine.formatFreq(res.f0Hz)}" else "$rText Ω"
                onSavePreset(RLC_LAB_KEY, label, summary, "RLC|$rText|$lText|$cText|$vText|$isParallel")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun StepResponseChart(
    samples: List<WaveSample>,
    refValue: Double,
    curveColor: Color,
    refColor: Color,
    modifier: Modifier = Modifier
) {
    if (samples.size < 2) return
    val maxVal = maxOf(samples.maxOf { it.primary }, refValue * 1.05).coerceAtLeast(1e-6)
    val minVal = minOf(samples.minOf { it.primary }, 0.0)
    val span = (maxVal - minVal).coerceAtLeast(1e-6)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Canvas(modifier = modifier) {
        val pad = 8.dp.toPx()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad

        fun yFor(v: Double): Float = (pad + h * (1.0 - (v - minVal) / span)).toFloat()

        // Horizontal grid
        for (i in 0..4) {
            val gy = pad + h * i / 4f
            drawLine(gridColor, Offset(pad, gy), Offset(pad + w, gy), strokeWidth = 1.dp.toPx())
        }

        // Steady-state dashed reference line
        val refY = yFor(refValue)
        drawLine(
            color = refColor,
            start = Offset(pad, refY),
            end = Offset(pad + w, refY),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
        )

        val path = Path()
        samples.forEachIndexed { idx, s ->
            val x = pad + w * idx / (samples.size - 1).toFloat()
            val y = yFor(s.primary)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = curveColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun RlcPresetHeaderRow(
    title: String,
    saveTag: String,
    saveDescription: String,
    onSaveClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        IconButton(
            onClick = onSaveClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag(saveTag)
        ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = saveDescription, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun RlcNumField(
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
private fun RlcTipBanner(text: String) {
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
            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = labColors.warningColor, modifier = Modifier.size(18.dp).padding(top = 1.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun RlcWarningBanner(text: String) {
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
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp).padding(top = 2.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}
