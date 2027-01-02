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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.MotorVfdCableEngine
import com.example.domain.calculators.MotorVfdCableEngine.MotorLabTab
import com.example.domain.calculators.MotorVfdCableEngine.StarterType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val MOTOR_LAB_KEY = "motor_vfd_cable_lab"

@Composable
fun MotorVfdCableLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(MotorLabTab.MOTOR.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && MotorLabTab.entries.any { it.name == hint }) {
            tabName = hint
        }
    }
    val activeTab = MotorLabTab.entries.firstOrNull { it.name == tabName } ?: MotorLabTab.MOTOR
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == MOTOR_LAB_KEY } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("motor_vfd_cable_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MotorLabTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("motor_tab_${tab.name.lowercase()}")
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
            when (activeTab) {
                MotorLabTab.MOTOR -> MotorSizingSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("MOT|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                MotorLabTab.VFD -> VfdTorqueSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("VFD|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                MotorLabTab.CABLE -> CableDropSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("CBL|") },
                    initialPrefill = initialPrefill,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
            }
        }
    }
}

@Composable
private fun MotorSizingSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var isThreePhase by rememberSaveable { mutableStateOf(true) }
    var isHp by rememberSaveable { mutableStateOf(false) }
    var powerText by rememberSaveable { mutableStateOf("5.5") }
    var voltageText by rememberSaveable { mutableStateOf("400") }
    var pfText by rememberSaveable { mutableStateOf("0.85") }
    var effText by rememberSaveable { mutableStateOf("88") }
    var starterName by rememberSaveable { mutableStateOf(StarterType.DOL.name) }
    var lengthText by rememberSaveable { mutableStateOf("25") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val starter = StarterType.entries.firstOrNull { it.name == starterName } ?: StarterType.DOL

    val res = remember(isThreePhase, isHp, powerText, voltageText, pfText, effText, starter, lengthText) {
        MotorVfdCableEngine.computeMotor(
            isThreePhase = isThreePhase,
            isHp = isHp,
            powerValue = powerText.toDoubleOrNull() ?: 0.0,
            voltageV = voltageText.toDoubleOrNull() ?: 0.0,
            pf = pfText.toDoubleOrNull() ?: 0.85,
            efficiencyPct = effText.toDoubleOrNull() ?: 88.0,
            starter = starter,
            cableLengthM = lengthText.toDoubleOrNull() ?: 25.0
        )
    }

    LaunchedEffect(res, isThreePhase, starter) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "System" to "${if (isThreePhase) "3-Phase" else "1-Phase"} ${starter.label}",
                    "Motor Power" to "${MotorVfdCableEngine.formatNum(res.powerKw, 2)} kW @ ${voltageText} V",
                    "Full-Load Current (FLA)" to "${MotorVfdCableEngine.formatNum(res.flaA, 2)} A",
                    "Starting Current" to "${MotorVfdCableEngine.formatNum(res.startingCurrentA, 1)} A",
                    "Breaker / Contactor" to "${res.recommendedBreakerA} A / ${res.recommendedContactorA} A AC-3",
                    "Thermal Overload" to "${MotorVfdCableEngine.formatNum(res.overloadSettingA, 1)} A",
                    "Cu XLPE Cable" to "${MotorVfdCableEngine.formatNum(res.cableSizeMm2, 1)} mm² (${MotorVfdCableEngine.formatNum(res.cableDropPct, 2)}% drop)"
                ),
                "I_FLA = P / (√3 · V · η · cosφ) | Starting = ${starter.inrushMult}×FLA"
            )
        }
    }

    MotorPresetHeaderRow("Worked Motor Presets", "motor_save_preset_btn", "Save custom motor preset") {
        saveName = "${powerText}${if (isHp) "HP" else "kW"} ${voltageText}V ${starter.label}"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MotorVfdCableEngine.motorPresets.forEach { p ->
            AssistChip(
                onClick = {
                    isThreePhase = p.isThreePhase
                    isHp = p.isHp
                    powerText = MotorVfdCableEngine.formatNum(p.powerValue)
                    voltageText = MotorVfdCableEngine.formatNum(p.voltageV, 0)
                    pfText = MotorVfdCableEngine.formatNum(p.pf)
                    effText = MotorVfdCableEngine.formatNum(p.efficiencyPct, 0)
                    starterName = p.starter.name
                    lengthText = MotorVfdCableEngine.formatNum(p.cableLengthM, 0)
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("motor_preset_${p.id}")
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
                        if (parts.size >= 9) {
                            isThreePhase = parts[1].toBoolean()
                            isHp = parts[2].toBoolean()
                            powerText = parts[3]
                            voltageText = parts[4]
                            pfText = parts[5]
                            effText = parts[6]
                            starterName = parts[7]
                            lengthText = parts[8]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = isThreePhase, onClick = { isThreePhase = true; if (voltageText == "230") voltageText = "400" }, label = { Text("3-Phase") })
        FilterChip(selected = !isThreePhase, onClick = { isThreePhase = false; if (voltageText == "400") voltageText = "230" }, label = { Text("1-Phase") })
        FilterChip(selected = !isHp, onClick = { isHp = false }, label = { Text("kW") })
        FilterChip(selected = isHp, onClick = { isHp = true }, label = { Text("HP") })
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StarterType.entries.forEach { st ->
            FilterChip(
                selected = starter == st,
                onClick = { starterName = st.name },
                label = { Text(st.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("motor_starter_${st.name.lowercase()}")
            )
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MotorNumField(powerText, { powerText = it }, if (isHp) "Power (HP)" else "Power (kW)", Modifier.weight(1f).testTag("motor_power_input"))
        MotorNumField(voltageText, { voltageText = it }, "Voltage (V)", Modifier.weight(1f))
        MotorNumField(lengthText, { lengthText = it }, "Run (m)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MotorNumField(pfText, { pfText = it }, "PF (cosφ)", Modifier.weight(1f))
        MotorNumField(effText, { effText = it }, "Eff η (%)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("motor_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("FULL-LOAD CURRENT (FLA)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${MotorVfdCableEngine.formatNum(res.flaA, 2)} A",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.currentFlow,
                            modifier = Modifier.testTag("motor_fla_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "Motor ${MotorVfdCableEngine.formatNum(res.powerKw, 2)}kW ${voltageText}V ${if (isThreePhase) "3φ" else "1φ"} (${starter.label}): FLA=${MotorVfdCableEngine.formatNum(res.flaA, 2)}A, Start≈${MotorVfdCableEngine.formatNum(res.startingCurrentA, 0)}A, Breaker=${res.recommendedBreakerA}A, Contactor=${res.recommendedContactorA}A AC-3, Cable=${MotorVfdCableEngine.formatNum(res.cableSizeMm2, 1)}mm² Cu XLPE (${MotorVfdCableEngine.formatNum(res.cableDropPct, 2)}% drop)",
                        contentDescription = "Copy motor sizing summary",
                        testTag = "copy_motor_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Recommended Breaker", "${res.recommendedBreakerA} A (${if (starter == StarterType.DOL) "Curve D / MCCB" else "MCCB"})")
                CopyableMonoRow("Contactor (AC-3)", "${res.recommendedContactorA} A")
                CopyableMonoRow("Overload Relay Setting", "${MotorVfdCableEngine.formatNum(res.overloadSettingA, 1)} A")
                CopyableMonoRow("Est. Starting Current", "${MotorVfdCableEngine.formatNum(res.startingCurrentA, 1)} A (${starter.inrushMult}× FLA)")
                CopyableMonoRow("Cable (Cu XLPE, 1.25×I)", "${MotorVfdCableEngine.formatNum(res.cableSizeMm2, 1)} mm² (${MotorVfdCableEngine.formatNum(res.cableDropPct, 2)}% drop)")
                if (res.warning.isNotBlank()) MotorWarningBanner(res.warning)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            onHandoffToLab(
                                "busbar_tray_lab",
                                mapOf("tab" to "BUSBAR", "currentA" to MotorVfdCableEngine.formatNum(res.flaA, 0))
                            )
                        },
                        modifier = Modifier.testTag("handoff_motor_to_busbar_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Size Busbar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onHandoffToLab(
                                "generator_ats_ups_lab",
                                mapOf(
                                    "tab" to "DG_FUEL",
                                    "loadKw" to MotorVfdCableEngine.formatNum(res.powerKw, 1),
                                    "stepMotorKw" to MotorVfdCableEngine.formatNum(res.powerKw, 1),
                                    "pf" to pfText
                                )
                            )
                        },
                        modifier = Modifier.testTag("handoff_motor_to_gau_btn")
                    ) {
                        Text("Size Genset / ATS", maxLines = 1)
                    }
                }
            } else {
                MotorWarningBanner(res.warning)
            }
        }
    }

    MotorTipBanner("Always cross-check breaker magnetic trip curve and thermal overload class against the motor nameplate locked-rotor code and ambient temperature.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Motor Sizing Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "Motor ${powerText}${if (isHp) "HP" else "kW"}" }
                val summary = if (res.isValid) "${MotorVfdCableEngine.formatNum(res.flaA, 1)} A • ${res.recommendedBreakerA} A CB" else "$powerText"
                onSavePreset(
                    MOTOR_LAB_KEY,
                    label,
                    summary,
                    "MOT|$isThreePhase|$isHp|$powerText|$voltageText|$pfText|$effText|$starterName|$lengthText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun VfdTorqueSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var polesText by rememberSaveable { mutableStateOf("4") }
    var baseFreqText by rememberSaveable { mutableStateOf("50") }
    var runFreqText by rememberSaveable { mutableStateOf("35") }
    var ratedKwText by rememberSaveable { mutableStateOf("7.5") }
    var slipPctText by rememberSaveable { mutableStateOf("3") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val poles = (polesText.toIntOrNull() ?: 4).coerceIn(2, 12)
    val baseFreq = baseFreqText.toDoubleOrNull() ?: 50.0
    val runFreq = runFreqText.toDoubleOrNull() ?: 35.0
    val res = remember(poles, baseFreq, runFreq, ratedKwText, slipPctText) {
        MotorVfdCableEngine.computeVfd(
            poles = poles,
            baseFreqHz = baseFreq,
            runFreqHz = runFreq,
            ratedKw = ratedKwText.toDoubleOrNull() ?: 0.0,
            slipPct = slipPctText.toDoubleOrNull() ?: 3.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "VFD Speed & Torque ($poles-pole)",
                    "Frequency" to "${runFreqText} Hz / ${baseFreqText} Hz base",
                    "Speed (Actual / Sync)" to "${MotorVfdCableEngine.formatNum(res.actualRpmRun, 0)} / ${MotorVfdCableEngine.formatNum(res.syncRpmRun, 0)} RPM",
                    "Available Torque" to "${MotorVfdCableEngine.formatNum(res.availableTorqueNm, 1)} N·m (${MotorVfdCableEngine.formatNum(res.availableTorquePct, 0)}%)",
                    "Fan Affinity Power" to "${MotorVfdCableEngine.formatNum(res.fanAffinityPowerKw, 2)} kW (${MotorVfdCableEngine.formatNum(res.fanEnergySavingPct, 0)}% saved)"
                ),
                "N_sync = 120·f / P | T = 9550·kW / RPM | P_fan ∝ (f/f_base)³"
            )
        }
    }

    MotorPresetHeaderRow("Worked VFD Presets", "vfd_save_preset_btn", "Save custom VFD preset") {
        saveName = "VFD ${ratedKwText}kW ${runFreqText}Hz"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MotorVfdCableEngine.vfdPresets.forEach { p ->
            AssistChip(
                onClick = {
                    polesText = p.poles.toString()
                    baseFreqText = MotorVfdCableEngine.formatNum(p.baseFreqHz, 0)
                    runFreqText = MotorVfdCableEngine.formatNum(p.runFreqHz, 0)
                    ratedKwText = MotorVfdCableEngine.formatNum(p.ratedKw)
                    slipPctText = MotorVfdCableEngine.formatNum(p.slipPct)
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("vfd_preset_${p.id}")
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
                            polesText = parts[1]
                            baseFreqText = parts[2]
                            runFreqText = parts[3]
                            ratedKwText = parts[4]
                            slipPctText = parts[5]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(2, 4, 6, 8).forEach { p ->
            FilterChip(
                selected = poles == p,
                onClick = { polesText = p.toString() },
                label = { Text("$p-Pole") }
            )
        }
        FilterChip(selected = baseFreq == 50.0, onClick = { baseFreqText = "50" }, label = { Text("50 Hz") })
        FilterChip(selected = baseFreq == 60.0, onClick = { baseFreqText = "60" }, label = { Text("60 Hz") })
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MotorNumField(runFreqText, { runFreqText = it }, "Run (Hz)", Modifier.weight(1f).testTag("vfd_run_freq_input"))
        MotorNumField(ratedKwText, { ratedKwText = it }, "Rated kW", Modifier.weight(1f))
        MotorNumField(slipPctText, { slipPctText = it }, "Slip (%)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("vfd_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (res.inFieldWeakening) "FIELD-WEAKENING SPEED" else "ESTIMATED SHAFT SPEED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${MotorVfdCableEngine.formatNum(res.actualRpmRun, 0)} RPM",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.logicHigh,
                            modifier = Modifier.testTag("vfd_rpm_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "VFD ${ratedKwText}kW $poles-pole ${runFreqText}/${baseFreqText}Hz: ${MotorVfdCableEngine.formatNum(res.actualRpmRun, 0)} RPM, Torque=${MotorVfdCableEngine.formatNum(res.availableTorqueNm, 1)} N·m (${MotorVfdCableEngine.formatNum(res.availableTorquePct, 0)}%), Fan Power=${MotorVfdCableEngine.formatNum(res.fanAffinityPowerKw, 2)}kW (${MotorVfdCableEngine.formatNum(res.fanEnergySavingPct, 0)}% saved)",
                        contentDescription = "Copy VFD speed and torque summary",
                        testTag = "copy_vfd_result_btn"
                    )
                }

                // Visual torque vs fan power bar
                val torqueFrac = (res.availableTorquePct / 100.0).toFloat().coerceIn(0.05f, 1.0f)
                val barBg = MaterialTheme.colorScheme.surfaceContainerHighest
                val tColor = if (res.inFieldWeakening) labColors.warningColor else labColors.voltagePositive
                Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
                    drawRoundRect(barBg, Offset.Zero, size, CornerRadius(7f, 7f))
                    drawRoundRect(tColor, Offset.Zero, Size(size.width * torqueFrac, size.height), CornerRadius(7f, 7f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Torque ${MotorVfdCableEngine.formatNum(res.availableTorquePct, 0)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = tColor
                    )
                    Text(
                        "Fan Power ${MotorVfdCableEngine.formatNum(res.fanAffinityPowerKw, 2)} kW",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Sync Speed (Run / Base)", "${MotorVfdCableEngine.formatNum(res.syncRpmRun, 0)} / ${MotorVfdCableEngine.formatNum(res.syncRpmBase, 0)} RPM")
                CopyableMonoRow("Available Torque", "${MotorVfdCableEngine.formatNum(res.availableTorqueNm, 1)} N·m (Rated ${MotorVfdCableEngine.formatNum(res.ratedTorqueNm, 1)})")
                CopyableMonoRow("Shaft Power (Const. T)", "${MotorVfdCableEngine.formatNum(res.shaftPowerKw, 2)} kW")
                CopyableMonoRow("Fan/Pump Power (Cubic)", "${MotorVfdCableEngine.formatNum(res.fanAffinityPowerKw, 2)} kW (${MotorVfdCableEngine.formatNum(res.fanEnergySavingPct, 0)}% savings)")
                CopyableMonoRow("Flow / Head Ratio", "${MotorVfdCableEngine.formatNum(res.flowPct, 0)}% / ${MotorVfdCableEngine.formatNum(res.headPct, 0)}%")
                if (res.warning.isNotBlank()) MotorWarningBanner(res.warning)
            } else {
                MotorWarningBanner(res.warning)
            }
        }
    }

    MotorTipBanner("Dropping a centrifugal fan or pump from 50 Hz to 35 Hz lowers flow by 30% while cutting shaft power by roughly 66% (cube law).")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save VFD Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "VFD ${ratedKwText}kW ${runFreqText}Hz" }
                val summary = if (res.isValid) "${MotorVfdCableEngine.formatNum(res.actualRpmRun, 0)} RPM • ${MotorVfdCableEngine.formatNum(res.fanEnergySavingPct, 0)}% saved" else "$runFreqText Hz"
                onSavePreset(
                    MOTOR_LAB_KEY,
                    label,
                    summary,
                    "VFD|$polesText|$baseFreqText|$runFreqText|$ratedKwText|$slipPctText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun CableDropSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var isThreePhase by rememberSaveable { mutableStateOf(true) }
    var isCopper by rememberSaveable { mutableStateOf(true) }
    var isXlpe by rememberSaveable { mutableStateOf(true) }
    var invKwText by rememberSaveable { mutableStateOf("") }
    var currentText by rememberSaveable { mutableStateOf("45") }
    var voltageText by rememberSaveable { mutableStateOf("400") }
    var lengthText by rememberSaveable { mutableStateOf("40") }
    var pfText by rememberSaveable { mutableStateOf("0.85") }
    var maxDropText by rememberSaveable { mutableStateOf("3") }
    var handoffBanner by rememberSaveable { mutableStateOf("") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    fun applyInverterKw(kwStr: String, threePhase: Boolean, voltStr: String, pfStr: String) {
        val kw = kwStr.toDoubleOrNull() ?: return
        if (kw <= 0.0) return
        val v = (voltStr.toDoubleOrNull() ?: if (threePhase) 400.0 else 230.0).coerceAtLeast(100.0)
        val pfVal = (pfStr.toDoubleOrNull() ?: 0.99).coerceIn(0.5, 1.0)
        val calcA = if (threePhase) {
            (kw * 1000.0) / (kotlin.math.sqrt(3.0) * v * pfVal)
        } else {
            (kw * 1000.0) / (v * pfVal)
        }
        currentText = MotorVfdCableEngine.formatNum(calcA, 1)
    }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isEmpty()) return@LaunchedEffect
        val phaseHint = initialPrefill["isThreePhase"]?.toBooleanStrictOrNull()
        if (phaseHint != null) {
            isThreePhase = phaseHint
        }
        val voltHint = initialPrefill["voltageV"]?.takeIf { it.isNotBlank() }
        if (voltHint != null) {
            voltageText = voltHint
        } else if (phaseHint != null) {
            voltageText = if (phaseHint) "400" else "230"
        }
        val pfHint = initialPrefill["pf"]?.takeIf { it.isNotBlank() }
        if (pfHint != null) {
            pfText = pfHint
        } else if (initialPrefill["invKw"] != null || initialPrefill["totalAcKw"] != null) {
            pfText = "0.99"
        }
        initialPrefill["lengthM"]?.takeIf { it.isNotBlank() }?.let { lengthText = it }
        val kwHint = initialPrefill["totalAcKw"]?.takeIf { it.isNotBlank() }
            ?: initialPrefill["invKw"]?.takeIf { it.isNotBlank() }
        val curHint = initialPrefill["currentA"]?.takeIf { it.isNotBlank() }
        if (kwHint != null) {
            invKwText = kwHint
            if (curHint != null) {
                currentText = curHint
            } else {
                applyInverterKw(kwHint, isThreePhase, voltageText, pfText)
            }
        } else if (curHint != null) {
            currentText = curHint
        }
        val src = initialPrefill["source"]?.takeIf { it.isNotBlank() }
            ?: initialPrefill["clientName"]?.takeIf { it.isNotBlank() }
        val invModel = initialPrefill["invModel"]?.takeIf { it.isNotBlank() }
        if (src != null || kwHint != null || curHint != null) {
            handoffBanner = listOfNotNull(
                src?.let { "From $it" },
                kwHint?.let { "$it kW AC" },
                invModel?.take(26),
                "I = $currentText A @ ${voltageText}V"
            ).joinToString(" • ")
        }
    }

    val currentVal = currentText.toDoubleOrNull() ?: 0.0
    val breakerRec = remember(currentVal, isThreePhase) {
        if (currentVal > 0.0) MotorVfdCableEngine.recommendBreakerForCurrent(currentVal, isThreePhase) else null
    }

    val res = remember(isThreePhase, isCopper, isXlpe, currentText, voltageText, lengthText, pfText, maxDropText) {
        MotorVfdCableEngine.computeCable(
            isThreePhase = isThreePhase,
            currentA = currentText.toDoubleOrNull() ?: 0.0,
            voltageV = voltageText.toDoubleOrNull() ?: 0.0,
            lengthM = lengthText.toDoubleOrNull() ?: 0.0,
            pf = pfText.toDoubleOrNull() ?: 0.85,
            maxDropPct = maxDropText.toDoubleOrNull() ?: 3.0,
            isCopper = isCopper,
            isXlpe = isXlpe
        )
    }

    LaunchedEffect(res, breakerRec, isCopper, isXlpe) {
        if (res.isValid) {
            val mat = "${if (isCopper) "Cu" else "Al"} ${if (isXlpe) "XLPE" else "PVC"}"
            val brkText = breakerRec?.let { "${it.breakerType} ${it.ratingA} A ${it.polesLabel}" } ?: "—"
            onReportSnapshot(
                listOf(
                    "Cable Type" to "$mat (${if (isThreePhase) "3φ" else "1φ"})",
                    "Load / Run" to "${currentText} A @ ${voltageText} V, ${lengthText} m",
                    "Recommended AC Breaker" to brkText,
                    "Recommended Size" to "${if (res.parallelRuns > 1) "${res.parallelRuns}× " else ""}${MotorVfdCableEngine.formatNum(res.recommendedMm2, 1)} mm²",
                    "Voltage Drop" to "${MotorVfdCableEngine.formatNum(res.voltageDropV, 2)} V (${MotorVfdCableEngine.formatNum(res.voltageDropPct, 2)}%)",
                    "Cable Loss" to "${MotorVfdCableEngine.formatNum(res.powerLossW, 1)} W",
                    "Limiting Factor" to res.limitingFactor
                ),
                "ΔV = k·I·L·(R·cosφ + X·sinφ) | Breaker ≥ 1.25×I_rated"
            )
        }
    }

    MotorPresetHeaderRow("Worked Cable Presets", "cable_save_preset_btn", "Save custom cable preset") {
        saveName = "${if (isCopper) "Cu" else "Al"} ${currentText}A ${lengthText}m"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MotorVfdCableEngine.cablePresets.forEach { p ->
            AssistChip(
                onClick = {
                    isThreePhase = p.isThreePhase
                    currentText = MotorVfdCableEngine.formatNum(p.currentA, 0)
                    voltageText = MotorVfdCableEngine.formatNum(p.voltageV, 0)
                    lengthText = MotorVfdCableEngine.formatNum(p.lengthM, 0)
                    pfText = MotorVfdCableEngine.formatNum(p.pf)
                    maxDropText = MotorVfdCableEngine.formatNum(p.maxDropPct)
                    isCopper = p.isCopper
                    isXlpe = p.isXlpe
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("cable_preset_${p.id}")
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
                        if (parts.size >= 9) {
                            isThreePhase = parts[1].toBoolean()
                            isCopper = parts[2].toBoolean()
                            isXlpe = parts[3].toBoolean()
                            currentText = parts[4]
                            voltageText = parts[5]
                            lengthText = parts[6]
                            pfText = parts[7]
                            maxDropText = parts[8]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    if (handoffBanner.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("cable_handoff_banner")
        ) {
            Text(
                text = handoffBanner,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = isThreePhase,
            onClick = {
                isThreePhase = true
                if (voltageText == "230") voltageText = "400"
                applyInverterKw(invKwText, true, voltageText, pfText)
            },
            label = { Text("3-Phase") }
        )
        FilterChip(
            selected = !isThreePhase,
            onClick = {
                isThreePhase = false
                if (voltageText == "400") voltageText = "230"
                applyInverterKw(invKwText, false, voltageText, pfText)
            },
            label = { Text("1-Phase") }
        )
        FilterChip(selected = isCopper, onClick = { isCopper = true }, label = { Text("Copper") })
        FilterChip(selected = !isCopper, onClick = { isCopper = false }, label = { Text("Aluminum") })
        FilterChip(selected = isXlpe, onClick = { isXlpe = true }, label = { Text("XLPE 90°C") })
        FilterChip(selected = !isXlpe, onClick = { isXlpe = false }, label = { Text("PVC 70°C") })
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MotorNumField(
            value = invKwText,
            onValueChange = {
                invKwText = it
                applyInverterKw(it, isThreePhase, voltageText, pfText)
            },
            label = "Inv / Load (kW)",
            modifier = Modifier.weight(1f).testTag("cable_inv_kw_input")
        )
        MotorNumField(currentText, { currentText = it }, "Current (A)", Modifier.weight(1f).testTag("cable_current_input"))
        MotorNumField(voltageText, { voltageText = it }, "Voltage (V)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MotorNumField(lengthText, { lengthText = it }, "Length (m)", Modifier.weight(1f))
        MotorNumField(pfText, { pfText = it }, "PF (cosφ)", Modifier.weight(1f))
        MotorNumField(maxDropText, { maxDropText = it }, "Max Drop (%)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("cable_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                val sizeLabel = "${if (res.parallelRuns > 1) "${res.parallelRuns}× " else ""}${MotorVfdCableEngine.formatNum(res.recommendedMm2, 1)} mm²"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("RECOMMENDED ${if (isCopper) "CU" else "AL"} ${if (isXlpe) "XLPE" else "PVC"} CABLE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            sizeLabel,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.voltagePositive,
                            modifier = Modifier.testTag("cable_size_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "Cable ${if (isCopper) "Cu" else "Al"} ${if (isXlpe) "XLPE" else "PVC"} ${if (isThreePhase) "3φ" else "1φ"} ${currentText}A ${voltageText}V ${lengthText}m: $sizeLabel (Amp=${MotorVfdCableEngine.formatNum(res.ampacityA, 0)}A, ΔV=${MotorVfdCableEngine.formatNum(res.voltageDropV, 2)}V / ${MotorVfdCableEngine.formatNum(res.voltageDropPct, 2)}%, Loss=${MotorVfdCableEngine.formatNum(res.powerLossW, 0)}W)",
                        contentDescription = "Copy cable sizing summary",
                        testTag = "copy_cable_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                breakerRec?.let { brk ->
                    Box(modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("cable_ac_breaker_row")) {
                        CopyableMonoRow(
                            "Recommended AC Breaker",
                            "${brk.breakerType} ${brk.ratingA} A ${brk.polesLabel} (1.25× In = ${MotorVfdCableEngine.formatNum(brk.designCurrentA, 1)} A)"
                        )
                    }
                }
                CopyableMonoRow("Cable Ampacity", "${MotorVfdCableEngine.formatNum(res.ampacityA, 0)} A")
                CopyableMonoRow("Voltage Drop", "${MotorVfdCableEngine.formatNum(res.voltageDropV, 2)} V (${MotorVfdCableEngine.formatNum(res.voltageDropPct, 2)}%)")
                CopyableMonoRow("Receiving End Voltage", "${MotorVfdCableEngine.formatNum(res.endVoltageV, 1)} V")
                CopyableMonoRow("I²R Power Loss", "${MotorVfdCableEngine.formatNum(res.powerLossW, 1)} W")
                CopyableMonoRow("Governing Factor", res.limitingFactor)
                if (res.warning.isNotBlank()) MotorWarningBanner(res.warning)
                FilledTonalButton(
                    onClick = {
                        onHandoffToLab(
                            "busbar_tray_lab",
                            mapOf("tab" to "THERMAL_DERATE", "currentA" to currentText)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("handoff_cable_to_therm_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Check Tray & Thermal Derating", maxLines = 1)
                }
            } else {
                MotorWarningBanner(res.warning)
            }
        }
    }

    MotorTipBanner("Apply derating factors for ambient temperature above 30°C, bundled conduits, or buried ducts when finalizing feeder sizes.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Cable Sizing Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "${if (isCopper) "Cu" else "Al"} ${currentText}A ${lengthText}m" }
                val summary = if (res.isValid) "${MotorVfdCableEngine.formatNum(res.recommendedMm2, 1)} mm² • ${MotorVfdCableEngine.formatNum(res.voltageDropPct, 2)}% drop" else "$currentText A"
                onSavePreset(
                    MOTOR_LAB_KEY,
                    label,
                    summary,
                    "CBL|$isThreePhase|$isCopper|$isXlpe|$currentText|$voltageText|$lengthText|$pfText|$maxDropText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun MotorPresetHeaderRow(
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
private fun MotorNumField(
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
private fun MotorTipBanner(text: String) {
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
private fun MotorWarningBanner(text: String) {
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
