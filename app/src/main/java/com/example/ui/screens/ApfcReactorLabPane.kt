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
import androidx.compose.material.icons.filled.CheckCircle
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
import com.example.domain.calculators.ApfcReactorEngine
import com.example.domain.calculators.ApfcReactorEngine.ApfcLabTab
import com.example.domain.calculators.ApfcReactorEngine.ResonancePoint
import com.example.domain.calculators.ApfcReactorEngine.ResonanceRisk
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val APFC_LAB_KEY = "apfc_reactor_lab"

@Composable
fun ApfcReactorLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(ApfcLabTab.BANK.name) }
    val activeTab = ApfcLabTab.entries.firstOrNull { it.name == tabName } ?: ApfcLabTab.BANK
    val labPresets = savedPresets.filter { it.labKey == APFC_LAB_KEY }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("apfc_reactor_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ApfcLabTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("apfc_tab_${tab.name.lowercase()}")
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
                ApfcLabTab.BANK -> ApfcBankSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("BANK|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                ApfcLabTab.REACTOR -> DetunedReactorSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("REACTOR|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                ApfcLabTab.RESONANCE -> HarmonicResonanceSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("RES|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun ApfcBankSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var powerText by rememberSaveable { mutableStateOf("100") }
    var pf1Text by rememberSaveable { mutableStateOf("0.72") }
    var pf2Text by rememberSaveable { mutableStateOf("0.96") }
    var voltText by rememberSaveable { mutableStateOf("400") }
    var freqHz by rememberSaveable { mutableStateOf(50.0) }
    var stepCount by rememberSaveable { mutableStateOf(6) }
    var isDelta by rememberSaveable { mutableStateOf(true) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(powerText, pf1Text, pf2Text, voltText, freqHz, stepCount, isDelta) {
        ApfcReactorEngine.computeBank(
            activePowerKw = powerText.toDoubleOrNull() ?: 0.0,
            currentPf = pf1Text.toDoubleOrNull() ?: 0.0,
            targetPf = pf2Text.toDoubleOrNull() ?: 0.0,
            voltageV = voltText.toDoubleOrNull() ?: 0.0,
            freqHz = freqHz,
            stepCount = stepCount,
            isDelta = isDelta
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Active Load" to "$powerText kW @ $voltText V / ${ApfcReactorEngine.formatNum(freqHz, 0)} Hz",
                    "PF Improvement" to "$pf1Text → ${ApfcReactorEngine.formatNum(res.achievedPf, 3)}",
                    "Required Qc" to "${ApfcReactorEngine.formatNum(res.qcRequiredKvar, 1)} kVAR",
                    "Installed Bank" to "${ApfcReactorEngine.formatNum(res.installedKvar, 1)} kVAR (${res.stepCount} × ${ApfcReactorEngine.formatNum(res.stepSizeKvar, 1)})",
                    "Current Saved" to "${ApfcReactorEngine.formatNum(res.currentSavedA, 1)} A",
                    "MCCB / Contactor" to "${ApfcReactorEngine.formatNum(res.recommendedMccbA, 0)} A / ${ApfcReactorEngine.formatNum(res.recommendedContactorA, 0)} A"
                ),
                res.formulaText
            )
        }
    }

    ApfcPresetHeaderRow("Worked Bank Presets", "apfc_bank_save_preset_btn", "Save custom APFC bank preset") {
        saveName = "${powerText}kW ${pf1Text}→${pf2Text}"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ApfcReactorEngine.bankPresets.forEach { p ->
            AssistChip(
                onClick = {
                    powerText = ApfcReactorEngine.formatNum(p.activePowerKw, 0)
                    pf1Text = ApfcReactorEngine.formatNum(p.currentPf, 2)
                    pf2Text = ApfcReactorEngine.formatNum(p.targetPf, 2)
                    voltText = ApfcReactorEngine.formatNum(p.voltageV, 0)
                    freqHz = p.freqHz
                    stepCount = p.stepCount
                    isDelta = p.isDelta
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) }
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            savedPresets.forEach { preset ->
                SavedPresetChipRow(
                    preset = preset,
                    onApply = {
                        val parts = preset.data.split("|")
                        if (parts.size >= 8) {
                            powerText = parts[1]
                            pf1Text = parts[2]
                            pf2Text = parts[3]
                            voltText = parts[4]
                            freqHz = parts[5].toDoubleOrNull() ?: 50.0
                            stepCount = parts[6].toIntOrNull() ?: 6
                            isDelta = parts[7].toBooleanStrictOrNull() ?: true
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApfcField("Load (kW)", powerText, { powerText = it }, Modifier.weight(1f), "apfc_power_input")
        ApfcField("Voltage (V)", voltText, { voltText = it }, Modifier.weight(1f), "apfc_voltage_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApfcField("Current PF", pf1Text, { pf1Text = it }, Modifier.weight(1f), "apfc_pf1_input")
        ApfcField("Target PF", pf2Text, { pf2Text = it }, Modifier.weight(1f), "apfc_pf2_input")
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Steps:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOf(4, 6, 8, 12).forEach { n ->
            FilterChip(
                selected = stepCount == n,
                onClick = { stepCount = n },
                label = { Text("$n", maxLines = 1, softWrap = false) }
            )
        }
        Spacer(Modifier.width(4.dp))
        listOf(50.0, 60.0).forEach { f ->
            FilterChip(
                selected = freqHz == f,
                onClick = { freqHz = f },
                label = { Text("${f.toInt()} Hz", maxLines = 1, softWrap = false) }
            )
        }
        FilterChip(
            selected = isDelta,
            onClick = { isDelta = !isDelta },
            label = { Text(if (isDelta) "Delta (Δ)" else "Star (Y)", maxLines = 1, softWrap = false) }
        )
    }

    if (res.isValid) {
        val copyText = buildString {
            appendLine("APFC Capacitor Bank Sizing")
            appendLine("Load: $powerText kW @ $voltText V, ${ApfcReactorEngine.formatNum(freqHz, 0)} Hz")
            appendLine("PF: $pf1Text → ${ApfcReactorEngine.formatNum(res.achievedPf, 3)}")
            appendLine("Required Qc: ${ApfcReactorEngine.formatNum(res.qcRequiredKvar, 1)} kVAR")
            appendLine("Installed: ${res.stepCount} × ${ApfcReactorEngine.formatNum(res.stepSizeKvar, 1)} kVAR = ${ApfcReactorEngine.formatNum(res.installedKvar, 1)} kVAR")
            appendLine("Cap/phase/step (${if (isDelta) "Δ" else "Y"}): ${ApfcReactorEngine.formatNum(res.capUfPerPhasePerStep, 1)} µF")
            appendLine("Main MCCB: ${ApfcReactorEngine.formatNum(res.recommendedMccbA, 0)} A | Step Contactor: ${ApfcReactorEngine.formatNum(res.recommendedContactorA, 0)} A")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("apfc_bank_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Required Bank Size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "${ApfcReactorEngine.formatNum(res.qcRequiredKvar, 1)} kVAR",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    CopyIconButton(
                        textToCopy = copyText,
                        contentDescription = "Copy APFC bank result",
                        testTag = "copy_apfc_bank_btn"
                    )
                }

                PowerComparisonBar(
                    kvaBefore = res.kvaBefore,
                    kvaAfter = res.kvaAfter,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    beforeColor = labColors.warningColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("Step Layout", "${res.stepCount} × ${ApfcReactorEngine.formatNum(res.stepSizeKvar, 1)} kVAR", Modifier.weight(1f))
                    ApfcMetricBox("Installed", "${ApfcReactorEngine.formatNum(res.installedKvar, 1)} kVAR", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("kVA Saved", "${ApfcReactorEngine.formatNum(res.kvaSaved, 1)} kVA", Modifier.weight(1f))
                    ApfcMetricBox("Amps Saved", "${ApfcReactorEngine.formatNum(res.currentSavedA, 1)} A", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("I before → after", "${ApfcReactorEngine.formatNum(res.currentBeforeA, 1)}→${ApfcReactorEngine.formatNum(res.currentAfterA, 1)} A", Modifier.weight(1f))
                    ApfcMetricBox("C/ph/step (${if (isDelta) "Δ" else "Y"})", "${ApfcReactorEngine.formatNum(res.capUfPerPhasePerStep, 1)} µF", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("Main MCCB", "${ApfcReactorEngine.formatNum(res.recommendedMccbA, 0)} A", Modifier.weight(1f))
                    ApfcMetricBox("AC-6b Contactor", "${ApfcReactorEngine.formatNum(res.recommendedContactorA, 0)} A", Modifier.weight(1f))
                }

                Text(
                    res.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CopyableMonoRow("Formula", res.formulaText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            onHandoffToLab(
                                "busbar_tray_lab",
                                mapOf("tab" to "BUSBAR", "currentA" to ApfcReactorEngine.formatNum(res.recommendedMccbA, 0))
                            )
                        },
                        modifier = Modifier.testTag("handoff_apfc_to_busbar_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Size Feeder Busbar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onHandoffToLab(
                                "generator_ats_ups_lab",
                                mapOf(
                                    "tab" to "DG_FUEL",
                                    "loadKw" to powerText,
                                    "pf" to ApfcReactorEngine.formatNum(res.achievedPf, 2)
                                )
                            )
                        },
                        modifier = Modifier.testTag("handoff_apfc_to_gau_btn")
                    ) {
                        Text("Size Backup Genset", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save APFC Bank Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${powerText}kW Bank" }
                val summary = "${ApfcReactorEngine.formatNum(res.qcRequiredKvar, 1)} kVAR • ${res.stepCount} steps"
                val data = "BANK|$powerText|$pf1Text|$pf2Text|$voltText|$freqHz|$stepCount|$isDelta"
                onSavePreset(APFC_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun DetunedReactorSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var bankText by rememberSaveable { mutableStateOf("50") }
    var voltText by rememberSaveable { mutableStateOf("400") }
    var freqHz by rememberSaveable { mutableStateOf(50.0) }
    var detuningText by rememberSaveable { mutableStateOf("7") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(bankText, voltText, freqHz, detuningText) {
        ApfcReactorEngine.computeReactor(
            bankKvar = bankText.toDoubleOrNull() ?: 0.0,
            sysVoltageV = voltText.toDoubleOrNull() ?: 0.0,
            freqHz = freqHz,
            detuningPct = detuningText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Net Bank" to "$bankText kVAR @ $voltText V (${ApfcReactorEngine.formatNum(freqHz, 0)} Hz)",
                    "Detuning Factor" to "${ApfcReactorEngine.formatNum(res.detuningPct, 2)}% (n=${ApfcReactorEngine.formatNum(res.tuningOrder, 2)})",
                    "Tuning Frequency" to "${ApfcReactorEngine.formatNum(res.tuningFreqHz, 1)} Hz",
                    "Cap Voltage Rise" to "${ApfcReactorEngine.formatNum(res.capVoltageRiseV, 1)} V → Rate ${ApfcReactorEngine.formatNum(res.recommendedCapRatedV, 0)} V",
                    "Inductance / Phase" to "${ApfcReactorEngine.formatNum(res.reactorInductanceMh, 3)} mH"
                ),
                res.formulaText
            )
        }
    }

    ApfcPresetHeaderRow("Worked Reactor Presets", "apfc_reactor_save_preset_btn", "Save custom reactor preset") {
        saveName = "${bankText}kVAR ${detuningText}%"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ApfcReactorEngine.reactorPresets.forEach { p ->
            AssistChip(
                onClick = {
                    bankText = ApfcReactorEngine.formatNum(p.bankKvar, 0)
                    voltText = ApfcReactorEngine.formatNum(p.sysVoltageV, 0)
                    freqHz = p.freqHz
                    detuningText = ApfcReactorEngine.formatNum(p.detuningPct, 2)
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) }
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            savedPresets.forEach { preset ->
                SavedPresetChipRow(
                    preset = preset,
                    onApply = {
                        val parts = preset.data.split("|")
                        if (parts.size >= 5) {
                            bankText = parts[1]
                            voltText = parts[2]
                            freqHz = parts[3].toDoubleOrNull() ?: 50.0
                            detuningText = parts[4]
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApfcField("Effective kVAR", bankText, { bankText = it }, Modifier.weight(1f), "apfc_rx_kvar_input")
        ApfcField("System V (L-L)", voltText, { voltText = it }, Modifier.weight(1f), "apfc_rx_volt_input")
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("p (%):", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOf("5.67", "7", "14").forEach { d ->
            FilterChip(
                selected = (detuningText.toDoubleOrNull() ?: -1.0) == d.toDouble(),
                onClick = { detuningText = d },
                label = { Text("$d%", maxLines = 1, softWrap = false) }
            )
        }
        Spacer(Modifier.width(4.dp))
        listOf(50.0, 60.0).forEach { f ->
            FilterChip(
                selected = freqHz == f,
                onClick = { freqHz = f },
                label = { Text("${f.toInt()} Hz", maxLines = 1, softWrap = false) }
            )
        }
    }

    if (res.isValid) {
        val copyText = buildString {
            appendLine("Detuned Reactor Sizing")
            appendLine("Net Bank: $bankText kVAR @ $voltText V, ${ApfcReactorEngine.formatNum(freqHz, 0)} Hz, p=${ApfcReactorEngine.formatNum(res.detuningPct, 2)}%")
            appendLine("Tuning Freq: ${ApfcReactorEngine.formatNum(res.tuningFreqHz, 1)} Hz (n = ${ApfcReactorEngine.formatNum(res.tuningOrder, 2)})")
            appendLine("Cap Terminal Voltage: ${ApfcReactorEngine.formatNum(res.capVoltageRiseV, 1)} V → Use ${ApfcReactorEngine.formatNum(res.recommendedCapRatedV, 0)} V caps")
            appendLine("Cap Nameplate: ${ApfcReactorEngine.formatNum(res.capNameplateKvar, 1)} kVAR @ ${ApfcReactorEngine.formatNum(res.recommendedCapRatedV, 0)} V")
            appendLine("Reactor: ${ApfcReactorEngine.formatNum(res.reactorInductanceMh, 3)} mH/ph, XL=${ApfcReactorEngine.formatNum(res.reactorReactanceOhm, 3)} Ω, ${ApfcReactorEngine.formatNum(res.reactorKvar, 2)} kVAR")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("apfc_reactor_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Tuning Frequency", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            "${ApfcReactorEngine.formatNum(res.tuningFreqHz, 1)} Hz (H${ApfcReactorEngine.formatNum(res.tuningOrder, 2)})",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    CopyIconButton(
                        textToCopy = copyText,
                        contentDescription = "Copy detuned reactor result",
                        testTag = "copy_apfc_reactor_btn"
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("Cap Voltage Rise", "${ApfcReactorEngine.formatNum(res.capVoltageRiseV, 1)} V", Modifier.weight(1f))
                    ApfcMetricBox("Rated Cap Class", "${ApfcReactorEngine.formatNum(res.recommendedCapRatedV, 0)} V", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("L / phase", "${ApfcReactorEngine.formatNum(res.reactorInductanceMh, 3)} mH", Modifier.weight(1f))
                    ApfcMetricBox("XL / XC (star)", "${ApfcReactorEngine.formatNum(res.reactorReactanceOhm, 3)} / ${ApfcReactorEngine.formatNum(res.capReactanceStarOhm, 2)} Ω", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("Cap Nameplate", "${ApfcReactorEngine.formatNum(res.capNameplateKvar, 1)} kVAR", Modifier.weight(1f))
                    ApfcMetricBox("Reactor kVAR / Loss", "${ApfcReactorEngine.formatNum(res.reactorKvar, 2)} / ~${ApfcReactorEngine.formatNum(res.estLossW, 0)} W", Modifier.weight(1f))
                }

                res.nearHarmonicWarning?.let { warn ->
                    Surface(
                        color = labColors.warningColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = "Harmonic warning", tint = labColors.warningColor, modifier = Modifier.size(18.dp))
                            Text(warn, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                CopyableMonoRow("Formula", res.formulaText)
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Detuned Reactor Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${bankText}kVAR ${detuningText}%" }
                val summary = "${ApfcReactorEngine.formatNum(res.tuningFreqHz, 0)} Hz • ${ApfcReactorEngine.formatNum(res.reactorInductanceMh, 2)} mH"
                val data = "REACTOR|$bankText|$voltText|$freqHz|$detuningText"
                onSavePreset(APFC_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun HarmonicResonanceSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var xfmrText by rememberSaveable { mutableStateOf("1000") }
    var zPctText by rememberSaveable { mutableStateOf("5") }
    var bankText by rememberSaveable { mutableStateOf("200") }
    var freqHz by rememberSaveable { mutableStateOf(50.0) }
    var detuningPct by rememberSaveable { mutableStateOf(0.0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(xfmrText, zPctText, bankText, freqHz, detuningPct) {
        ApfcReactorEngine.computeResonance(
            xfmrKva = xfmrText.toDoubleOrNull() ?: 0.0,
            xfmrZpct = zPctText.toDoubleOrNull() ?: 0.0,
            bankKvar = bankText.toDoubleOrNull() ?: 0.0,
            freqHz = freqHz,
            detuningPct = detuningPct
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Transformer" to "$xfmrText kVA ($zPctText% Z)",
                    "Short-Circuit Ssc" to "${ApfcReactorEngine.formatNum(res.shortCircuitKva, 0)} kVA",
                    "Capacitor Bank" to "$bankText kVAR (p=${ApfcReactorEngine.formatNum(detuningPct, 1)}%)",
                    "Resonance Order" to "H${ApfcReactorEngine.formatNum(res.effectiveOrder, 2)} (${ApfcReactorEngine.formatNum(res.effectiveFreqHz, 0)} Hz)",
                    "Risk Status" to res.risk.label
                ),
                res.formulaText
            )
        }
    }

    ApfcPresetHeaderRow("Worked Resonance Presets", "apfc_res_save_preset_btn", "Save custom resonance preset") {
        saveName = "${xfmrText}kVA/${bankText}kVAR"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ApfcReactorEngine.resonancePresets.forEach { p ->
            AssistChip(
                onClick = {
                    xfmrText = ApfcReactorEngine.formatNum(p.xfmrKva, 0)
                    zPctText = ApfcReactorEngine.formatNum(p.xfmrZpct, 1)
                    bankText = ApfcReactorEngine.formatNum(p.bankKvar, 0)
                    freqHz = p.freqHz
                    detuningPct = p.detuningPct
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) }
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            savedPresets.forEach { preset ->
                SavedPresetChipRow(
                    preset = preset,
                    onApply = {
                        val parts = preset.data.split("|")
                        if (parts.size >= 6) {
                            xfmrText = parts[1]
                            zPctText = parts[2]
                            bankText = parts[3]
                            freqHz = parts[4].toDoubleOrNull() ?: 50.0
                            detuningPct = parts[5].toDoubleOrNull() ?: 0.0
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApfcField("Xfmr (kVA)", xfmrText, { xfmrText = it }, Modifier.weight(1f), "apfc_res_xfmr_input")
        ApfcField("Xfmr %Z", zPctText, { zPctText = it }, Modifier.weight(1f), "apfc_res_z_input")
        ApfcField("Bank (kVAR)", bankText, { bankText = it }, Modifier.weight(1f), "apfc_res_kvar_input")
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Reactor:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOf(0.0 to "None", 5.67 to "5.67%", 7.0 to "7%", 14.0 to "14%").forEach { (pVal, lbl) ->
            FilterChip(
                selected = detuningPct == pVal,
                onClick = { detuningPct = pVal },
                label = { Text(lbl, maxLines = 1, softWrap = false) }
            )
        }
        listOf(50.0, 60.0).forEach { f ->
            FilterChip(
                selected = freqHz == f,
                onClick = { freqHz = f },
                label = { Text("${f.toInt()} Hz", maxLines = 1, softWrap = false) }
            )
        }
    }

    if (res.isValid) {
        val statusColor = when (res.risk) {
            ResonanceRisk.SAFE -> labColors.currentFlow
            ResonanceRisk.CAUTION -> labColors.warningColor
            ResonanceRisk.DANGER -> MaterialTheme.colorScheme.error
        }
        val copyText = buildString {
            appendLine("APFC Harmonic Resonance Check")
            appendLine("Xfmr: $xfmrText kVA, $zPctText% Z (Ssc = ${ApfcReactorEngine.formatNum(res.shortCircuitKva, 0)} kVA)")
            appendLine("Bank: $bankText kVAR, Reactor p=${ApfcReactorEngine.formatNum(detuningPct, 2)}%")
            appendLine("Resonance: H${ApfcReactorEngine.formatNum(res.effectiveOrder, 2)} (${ApfcReactorEngine.formatNum(res.effectiveFreqHz, 0)} Hz) — ${res.risk.label}")
            appendLine(res.recommendedAction)
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = statusColor.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("apfc_res_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (res.risk == ResonanceRisk.SAFE) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = res.risk.label,
                            tint = statusColor
                        )
                        Column {
                            Text(res.risk.label, style = MaterialTheme.typography.labelLarge, color = statusColor, fontWeight = FontWeight.Bold)
                            Text(
                                "H${ApfcReactorEngine.formatNum(res.effectiveOrder, 2)} (${ApfcReactorEngine.formatNum(res.effectiveFreqHz, 0)} Hz)",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    CopyIconButton(
                        textToCopy = copyText,
                        contentDescription = "Copy resonance check result",
                        testTag = "copy_apfc_resonance_btn"
                    )
                }

                ResonanceSpectrumCanvas(
                    curve = res.curve,
                    effectiveOrder = res.effectiveOrder,
                    lineColor = statusColor,
                    markerColor = labColors.warningColor,
                    axisColor = MaterialTheme.colorScheme.outlineVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApfcMetricBox("Ssc (Xfmr)", "${ApfcReactorEngine.formatNum(res.shortCircuitKva, 0)} kVA", Modifier.weight(1f))
                    ApfcMetricBox("Undetuned h0", "H${ApfcReactorEngine.formatNum(res.undetunedOrder, 2)}", Modifier.weight(1f))
                    ApfcMetricBox("Nearest Odd", "H${res.nearestOddHarmonic}", Modifier.weight(1f))
                }

                Text(res.warningText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(res.recommendedAction, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                CopyableMonoRow("Formula", res.formulaText)
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Resonance Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${xfmrText}kVA/${bankText}kVAR" }
                val summary = "H${ApfcReactorEngine.formatNum(res.effectiveOrder, 2)} • ${res.risk.label}"
                val data = "RES|$xfmrText|$zPctText|$bankText|$freqHz|$detuningPct"
                onSavePreset(APFC_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun PowerComparisonBar(
    kvaBefore: Double,
    kvaAfter: Double,
    primaryColor: Color,
    beforeColor: Color,
    trackColor: Color
) {
    val maxVal = maxOf(kvaBefore, kvaAfter, 1.0)
    val beforeFrac = (kvaBefore / maxVal).toFloat().coerceIn(0f, 1f)
    val afterFrac = (kvaAfter / maxVal).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Apparent kVA Before vs After", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${ApfcReactorEngine.formatNum(kvaBefore, 0)} → ${ApfcReactorEngine.formatNum(kvaAfter, 0)} kVA",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            val barH = size.height * 0.36f
            val r = CornerRadius(6f, 6f)
            drawRoundRect(color = trackColor, topLeft = Offset(0f, 0f), size = Size(size.width, barH), cornerRadius = r)
            drawRoundRect(color = beforeColor, topLeft = Offset(0f, 0f), size = Size(size.width * beforeFrac, barH), cornerRadius = r)
            val y2 = size.height - barH
            drawRoundRect(color = trackColor, topLeft = Offset(0f, y2), size = Size(size.width, barH), cornerRadius = r)
            drawRoundRect(color = primaryColor, topLeft = Offset(0f, y2), size = Size(size.width * afterFrac, barH), cornerRadius = r)
        }
    }
}

@Composable
private fun ResonanceSpectrumCanvas(
    curve: List<ResonancePoint>,
    effectiveOrder: Double,
    lineColor: Color,
    markerColor: Color,
    axisColor: Color
) {
    if (curve.size < 2) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Impedance Peak vs Odd Harmonics (H3, H5, H7, H11, H13)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, axisColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(124.dp).padding(horizontal = 10.dp, vertical = 10.dp)) {
                val w = size.width
                val h = size.height
                val minO = 1.0
                val maxO = 15.0
                fun xOf(order: Double) = (((order - minO) / (maxO - minO)).toFloat().coerceIn(0f, 1f)) * w

                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(3, 5, 7, 11, 13).forEach { odd ->
                    val x = xOf(odd.toDouble())
                    drawLine(
                        color = markerColor.copy(alpha = 0.55f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 2f,
                        pathEffect = dash
                    )
                }

                // Baseline
                drawLine(color = axisColor, start = Offset(0f, h), end = Offset(w, h), strokeWidth = 2f)

                val path = Path()
                curve.forEachIndexed { idx, pt ->
                    val x = xOf(pt.order)
                    val y = h - (pt.relImpedancePu.toFloat().coerceIn(0f, 1f) * (h - 6f))
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val resX = xOf(effectiveOrder)
                drawCircle(color = lineColor, radius = 7f, center = Offset(resX, 10f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("H1", "H3", "H5", "H7", "H11", "H13", "H15").forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ApfcPresetHeaderRow(
    title: String,
    saveTestTag: String,
    saveContentDesc: String,
    onSaveClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onSaveClick, modifier = Modifier.testTag(saveTestTag)) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = saveContentDesc)
        }
    }
}

@Composable
private fun ApfcField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.testTag(testTag)
    )
}

@Composable
private fun ApfcMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
