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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.GeneratorAtsUpsEngine
import com.example.domain.calculators.GeneratorAtsUpsEngine.BatteryChemistry
import com.example.domain.calculators.GeneratorAtsUpsEngine.DutyRating
import com.example.domain.calculators.GeneratorAtsUpsEngine.GauTab
import com.example.domain.calculators.GeneratorAtsUpsEngine.NeutralSwitching
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val GAU_LAB_KEY = "generator_ats_ups_lab"

@Composable
fun GeneratorAtsUpsLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(GauTab.DG_FUEL.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && GauTab.entries.any { it.name == hint }) {
            tabName = hint
        }
    }
    val activeTab = GauTab.entries.firstOrNull { it.name == tabName } ?: GauTab.DG_FUEL
    val labPresets = savedPresets.filter { it.labKey == GAU_LAB_KEY }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("gau_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GauTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("gau_tab_${tab.name.lowercase()}")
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
                GauTab.DG_FUEL -> DgFuelSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("GEN|") },
                    initialPrefill = initialPrefill,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                GauTab.ATS_LOAD -> AtsSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("ATS|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                GauTab.ONLINE_UPS -> OnlineUpsSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("UPS|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun DgFuelSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var kwText by rememberSaveable { mutableStateOf("100") }
    var pfText by rememberSaveable { mutableStateOf("0.80") }
    var stepMotorText by rememberSaveable { mutableStateOf("22") }
    var inrushText by rememberSaveable { mutableStateOf("3.0") }
    var tempText by rememberSaveable { mutableStateOf("35") }
    var altText by rememberSaveable { mutableStateOf("150") }
    var tankText by rememberSaveable { mutableStateOf("400") }
    var runHrsText by rememberSaveable { mutableStateOf("6") }
    var dutyName by rememberSaveable { mutableStateOf(DutyRating.STANDBY.name) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        initialPrefill["loadKw"]?.takeIf { it.isNotBlank() }?.let { kwText = it }
        initialPrefill["stepMotorKw"]?.takeIf { it.isNotBlank() }?.let { stepMotorText = it }
        initialPrefill["pf"]?.takeIf { it.isNotBlank() }?.let { pfText = it }
    }

    val duty = DutyRating.entries.firstOrNull { it.name == dutyName } ?: DutyRating.STANDBY
    val res = remember(kwText, pfText, stepMotorText, inrushText, tempText, altText, tankText, runHrsText, duty) {
        GeneratorAtsUpsEngine.computeDieselGenerator(
            continuousKw = kwText.toDoubleOrNull() ?: 0.0,
            loadPf = pfText.toDoubleOrNull() ?: 0.0,
            stepMotorKw = stepMotorText.toDoubleOrNull() ?: 0.0,
            inrushMult = inrushText.toDoubleOrNull() ?: 0.0,
            ambientTempC = tempText.toDoubleOrNull() ?: 25.0,
            altitudeM = altText.toDoubleOrNull() ?: 0.0,
            tankLiters = tankText.toDoubleOrNull() ?: 0.0,
            runHoursPerDay = runHrsText.toDoubleOrNull() ?: 0.0,
            duty = duty
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Genset Rating" to "${res.selectedKva} kVA (${duty.label.substringBefore(' ')})",
                    "Running Load" to "${GeneratorAtsUpsEngine.formatNum(res.runningLoadPct, 1)}% (${GeneratorAtsUpsEngine.formatNum(res.continuousKva, 1)} kVA)",
                    "400V Rated FLC" to "${GeneratorAtsUpsEngine.formatNum(res.flc400vA, 0)} A",
                    "Fuel Burn & Autonomy" to "${GeneratorAtsUpsEngine.formatNum(res.fuelBurnLph, 1)} L/hr • ${GeneratorAtsUpsEngine.formatNum(res.autonomyHours, 1)} hr"
                ),
                "S_dg = max(P / (PF·DF·η_derate), Step_kVA / 1.85)"
            )
        }
    }

    GauHeaderRow("Worked Genset Presets", "gau_dg_save_preset_btn", "Save DG preset") {
        saveName = "${res.selectedKva}kVA ${kwText}kW"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GeneratorAtsUpsEngine.dgPresets.forEach { p ->
            AssistChip(
                onClick = {
                    kwText = GeneratorAtsUpsEngine.formatNum(p.continuousKw, 0)
                    pfText = GeneratorAtsUpsEngine.formatNum(p.loadPf, 2)
                    stepMotorText = GeneratorAtsUpsEngine.formatNum(p.stepMotorKw, 0)
                    inrushText = GeneratorAtsUpsEngine.formatNum(p.inrushMult, 1)
                    tempText = GeneratorAtsUpsEngine.formatNum(p.ambientTempC, 0)
                    altText = GeneratorAtsUpsEngine.formatNum(p.altitudeM, 0)
                    tankText = GeneratorAtsUpsEngine.formatNum(p.tankLiters, 0)
                    runHrsText = GeneratorAtsUpsEngine.formatNum(p.runHoursPerDay, 0)
                    dutyName = p.duty.name
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("gau_dg_preset_${p.id}")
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
                        if (parts.size >= 10) {
                            kwText = parts[1]; pfText = parts[2]; stepMotorText = parts[3]
                            inrushText = parts[4]; tempText = parts[5]; altText = parts[6]
                            tankText = parts[7]; runHrsText = parts[8]; dutyName = parts[9]
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("Load (kW)", kwText, { kwText = it }, Modifier.weight(1f), "gau_dg_kw_input")
        GauField("Load PF", pfText, { pfText = it }, Modifier.weight(1f), "gau_dg_pf_input")
        GauField("Step Motor (kW)", stepMotorText, { stepMotorText = it }, Modifier.weight(1f), "gau_dg_step_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("Inrush (x)", inrushText, { inrushText = it }, Modifier.weight(1f), "gau_dg_inrush_input")
        GauField("Temp (°C)", tempText, { tempText = it }, Modifier.weight(1f), "gau_dg_temp_input")
        GauField("Altitude (m)", altText, { altText = it }, Modifier.weight(1f), "gau_dg_alt_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("Fuel Tank (L)", tankText, { tankText = it }, Modifier.weight(1f), "gau_dg_tank_input")
        GauField("Run hrs/day", runHrsText, { runHrsText = it }, Modifier.weight(1f), "gau_dg_runhrs_input")
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DutyRating.entries.forEach { d ->
            FilterChip(
                selected = duty == d,
                onClick = { dutyName = d.name },
                label = { Text(d.label, maxLines = 1, softWrap = false) }
            )
        }
    }

    if (res.isValid) {
        val accent = when {
            res.runningLoadPct in 35.0..85.0 -> labColors.currentFlow
            else -> labColors.warningColor
        }
        val copyText = buildString {
            appendLine("Diesel Generator Sizing (${duty.label})")
            appendLine("Recommended Genset: ${res.selectedKva} kVA (Derated: ${GeneratorAtsUpsEngine.formatNum(res.deratedOutputKva, 1)} kVA)")
            appendLine("Load: ${GeneratorAtsUpsEngine.formatNum(res.continuousKva, 1)} kVA (${GeneratorAtsUpsEngine.formatNum(res.runningLoadPct, 1)}%) • 400V FLC: ${GeneratorAtsUpsEngine.formatNum(res.flc400vA, 0)} A")
            appendLine("Fuel: ${GeneratorAtsUpsEngine.formatNum(res.fuelBurnLph, 1)} L/hr • Autonomy: ${GeneratorAtsUpsEngine.formatNum(res.autonomyHours, 1)} hr • Daily: ${GeneratorAtsUpsEngine.formatNum(res.dailyFuelLiters, 0)} L")
            appendLine("Cooling Airflow: ${GeneratorAtsUpsEngine.formatNum(res.coolingAirCfm, 0)} CFM")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("gau_dg_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Recommended Diesel Genset", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${res.selectedKva} kVA",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    CopyIconButton(copyText, "Copy DG sizing result", "copy_gau_dg_btn")
                }

                GauRatioBar(
                    label = "Running Load Utilization (${GeneratorAtsUpsEngine.formatNum(res.runningLoadPct, 1)}% of Derated Output)",
                    fraction = (res.runningLoadPct / 100.0).toFloat(),
                    barColor = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GauMetricTile("Site Derated", "${GeneratorAtsUpsEngine.formatNum(res.deratedOutputKva, 1)} kVA", Modifier.weight(1f))
                    GauMetricTile("400V Rated FLC", "${GeneratorAtsUpsEngine.formatNum(res.flc400vA, 0)} A", Modifier.weight(1f))
                    GauMetricTile("Step Inrush", "${GeneratorAtsUpsEngine.formatNum(res.stepStartingKva, 0)} kVA", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GauMetricTile("Fuel Burn", "${GeneratorAtsUpsEngine.formatNum(res.fuelBurnLph, 1)} L/hr", Modifier.weight(1f))
                    GauMetricTile("Tank Autonomy", "${GeneratorAtsUpsEngine.formatNum(res.autonomyHours, 1)} hrs", Modifier.weight(1f))
                    GauMetricTile("Radiator Air", "${GeneratorAtsUpsEngine.formatNum(res.coolingAirCfm / 1000.0, 1)}k CFM", Modifier.weight(1f))
                }
                if (res.warning.isNotEmpty()) {
                    GauWarningRow(res.warning, accent)
                }
                CopyableMonoRow("Daily Fuel (${runHrsText}h)", "${GeneratorAtsUpsEngine.formatNum(res.dailyFuelLiters, 1)} L/day • Derate ${(res.siteDeratingFactor * 100).toInt()}%")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            onHandoffToLab(
                                "busbar_tray_lab",
                                mapOf("tab" to "BUSBAR", "currentA" to GeneratorAtsUpsEngine.formatNum(res.flc400vA, 0))
                            )
                        },
                        modifier = Modifier.testTag("handoff_gau_to_busbar_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Size Main Busbar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onHandoffToLab("earthing_fault_lightning_lab", mapOf("tab" to "FAULT"))
                        },
                        modifier = Modifier.testTag("handoff_gau_to_fault_btn")
                    ) {
                        Text("Check Fault kA", maxLines = 1)
                    }
                }
            }
        }
    } else {
        GauWarningRow(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Genset Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${res.selectedKva}kVA Genset" }
                val summary = "${res.selectedKva} kVA • ${GeneratorAtsUpsEngine.formatNum(res.fuelBurnLph, 1)} L/h"
                val data = "GEN|$kwText|$pfText|$stepMotorText|$inrushText|$tempText|$altText|$tankText|$runHrsText|$dutyName"
                onSavePreset(GAU_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun AtsSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var isThreePhase by rememberSaveable { mutableStateOf(true) }
    var voltText by rememberSaveable { mutableStateOf("400") }
    var kwText by rememberSaveable { mutableStateOf("85") }
    var pfText by rememberSaveable { mutableStateOf("0.85") }
    var faultKaText by rememberSaveable { mutableStateOf("25") }
    var startSecText by rememberSaveable { mutableStateOf("8") }
    var breakMsText by rememberSaveable { mutableStateOf("80") }
    var retransferMinText by rememberSaveable { mutableStateOf("5") }
    var neutralName by rememberSaveable { mutableStateOf(NeutralSwitching.FOUR_POLE.name) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val neutralMode = NeutralSwitching.entries.firstOrNull { it.name == neutralName } ?: NeutralSwitching.FOUR_POLE
    val res = remember(isThreePhase, voltText, kwText, pfText, faultKaText, startSecText, breakMsText, retransferMinText, neutralMode) {
        GeneratorAtsUpsEngine.computeAtsChangeover(
            isThreePhase = isThreePhase,
            voltageV = voltText.toDoubleOrNull() ?: 0.0,
            loadKw = kwText.toDoubleOrNull() ?: 0.0,
            loadPf = pfText.toDoubleOrNull() ?: 0.0,
            sourceFaultKa = faultKaText.toDoubleOrNull() ?: 0.0,
            gensetStartSec = startSecText.toDoubleOrNull() ?: 0.0,
            transferBreakMs = breakMsText.toDoubleOrNull() ?: 0.0,
            retransferDelayMin = retransferMinText.toDoubleOrNull() ?: 0.0,
            neutralMode = neutralMode
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "ATS Frame" to "${res.recommendedFrameA} A (${res.polesText}) • Icu ${res.breakingIcuKa} kA",
                    "Load / 125% Design" to "${GeneratorAtsUpsEngine.formatNum(res.loadCurrentA, 1)} / ${GeneratorAtsUpsEngine.formatNum(res.designCurrentA, 1)} A",
                    "Utilization Class" to res.utilizationCat,
                    "Total Outage Gap" to "${GeneratorAtsUpsEngine.formatNum(res.outageGapSec, 2)} s (${breakMsText} ms break)"
                ),
                "I_ats >= 1.25 × I_load • T_gap = T_start + T_break"
            )
        }
    }

    GauHeaderRow("Worked ATS Presets", "gau_ats_save_preset_btn", "Save ATS preset") {
        saveName = "${res.recommendedFrameA}A ${res.polesText} ATS"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GeneratorAtsUpsEngine.atsPresets.forEach { p ->
            AssistChip(
                onClick = {
                    isThreePhase = p.isThreePhase
                    voltText = GeneratorAtsUpsEngine.formatNum(p.voltageV, 0)
                    kwText = GeneratorAtsUpsEngine.formatNum(p.loadKw, 1)
                    pfText = GeneratorAtsUpsEngine.formatNum(p.loadPf, 2)
                    faultKaText = GeneratorAtsUpsEngine.formatNum(p.sourceFaultKa, 0)
                    startSecText = GeneratorAtsUpsEngine.formatNum(p.gensetStartSec, 0)
                    breakMsText = GeneratorAtsUpsEngine.formatNum(p.transferBreakMs, 0)
                    retransferMinText = GeneratorAtsUpsEngine.formatNum(p.retransferDelayMin, 0)
                    neutralName = p.neutralMode.name
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("gau_ats_preset_${p.id}")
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
                        if (parts.size >= 10) {
                            isThreePhase = parts[1] == "3PH"
                            voltText = parts[2]; kwText = parts[3]; pfText = parts[4]
                            faultKaText = parts[5]; startSecText = parts[6]; breakMsText = parts[7]
                            retransferMinText = parts[8]; neutralName = parts[9]
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = isThreePhase, onClick = { isThreePhase = true; voltText = "400" }, label = { Text("3-Phase (400V)", maxLines = 1) })
        FilterChip(selected = !isThreePhase, onClick = { isThreePhase = false; voltText = "230" }, label = { Text("1-Phase (230V)", maxLines = 1) })
        NeutralSwitching.entries.forEach { n ->
            FilterChip(
                selected = neutralMode == n,
                onClick = { neutralName = n.name },
                label = { Text(n.label, maxLines = 1, softWrap = false) }
            )
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("Voltage (V)", voltText, { voltText = it }, Modifier.weight(1f), "gau_ats_v_input")
        GauField("Load (kW)", kwText, { kwText = it }, Modifier.weight(1f), "gau_ats_kw_input")
        GauField("PF", pfText, { pfText = it }, Modifier.weight(1f), "gau_ats_pf_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("Fault Isc (kA)", faultKaText, { faultKaText = it }, Modifier.weight(1f), "gau_ats_ka_input")
        GauField("DG Start (s)", startSecText, { startSecText = it }, Modifier.weight(1f), "gau_ats_start_input")
        GauField("Break (ms)", breakMsText, { breakMsText = it }, Modifier.weight(1f), "gau_ats_break_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("Retransfer Stabilize (min)", retransferMinText, { retransferMinText = it }, Modifier.weight(1f), "gau_ats_retransfer_input")
    }

    if (res.isValid) {
        val accent = labColors.voltagePositive
        val copyText = buildString {
            appendLine("ATS Changeover Switch Sizing (IEC 60947-6-1)")
            appendLine("Recommended ATS Frame: ${res.recommendedFrameA} A (${res.polesText}) • Icu ${res.breakingIcuKa} kA")
            appendLine("Load Current: ${GeneratorAtsUpsEngine.formatNum(res.loadCurrentA, 1)} A | 125% Continuous: ${GeneratorAtsUpsEngine.formatNum(res.designCurrentA, 1)} A")
            appendLine("Category: ${res.utilizationCat} | Feeder: ${res.cableSpec}")
            appendLine("Transfer Outage Gap: ${GeneratorAtsUpsEngine.formatNum(res.outageGapSec, 2)} s | Retransfer Wait: ${retransferMinText} min")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("gau_ats_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Recommended ATS Frame", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${res.recommendedFrameA} A (${res.polesText}) • ${res.breakingIcuKa} kA",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    CopyIconButton(copyText, "Copy ATS result", "copy_gau_ats_btn")
                }

                GauRatioBar(
                    label = "Frame Loading (${GeneratorAtsUpsEngine.formatNum((res.loadCurrentA / res.recommendedFrameA) * 100.0, 1)}% of ${res.recommendedFrameA}A)",
                    fraction = (res.loadCurrentA / res.recommendedFrameA).toFloat(),
                    barColor = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GauMetricTile("Load / 125%", "${GeneratorAtsUpsEngine.formatNum(res.loadCurrentA, 0)} / ${GeneratorAtsUpsEngine.formatNum(res.designCurrentA, 0)} A", Modifier.weight(1f))
                    GauMetricTile("Duty Class", res.utilizationCat.substringBefore(' '), Modifier.weight(1f))
                    GauMetricTile("Outage Gap", "${GeneratorAtsUpsEngine.formatNum(res.outageGapSec, 1)} s", Modifier.weight(1f))
                }
                CopyableMonoRow("Recommended Feeder", "${res.cableSpec} • Retransfer ${retransferMinText}m")
                if (res.warning.isNotEmpty()) {
                    GauWarningRow(res.warning, labColors.warningColor)
                }
                FilledTonalButton(
                    onClick = {
                        onHandoffToLab(
                            "busbar_tray_lab",
                            mapOf("tab" to "BUSBAR", "currentA" to GeneratorAtsUpsEngine.formatNum(res.loadCurrentA, 0))
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("handoff_ats_to_busbar_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Size ATS Busbar @ ${GeneratorAtsUpsEngine.formatNum(res.loadCurrentA, 0)} A", maxLines = 1)
                }
            }
        }
    } else {
        GauWarningRow(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save ATS Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${res.recommendedFrameA}A ATS" }
                val summary = "${res.recommendedFrameA} A ${res.polesText} • ${res.breakingIcuKa} kA"
                val phaseTag = if (isThreePhase) "3PH" else "1PH"
                val data = "ATS|$phaseTag|$voltText|$kwText|$pfText|$faultKaText|$startSecText|$breakMsText|$retransferMinText|$neutralName"
                onSavePreset(GAU_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun OnlineUpsSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var kwText by rememberSaveable { mutableStateOf("7.5") }
    var pfText by rememberSaveable { mutableStateOf("0.90") }
    var minText by rememberSaveable { mutableStateOf("30") }
    var dcVText by rememberSaveable { mutableStateOf("192") }
    var effText by rememberSaveable { mutableStateOf("94") }
    var chemName by rememberSaveable { mutableStateOf(BatteryChemistry.VRLA_AGM.name) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val chem = BatteryChemistry.entries.firstOrNull { it.name == chemName } ?: BatteryChemistry.VRLA_AGM
    val res = remember(kwText, pfText, minText, dcVText, effText, chem) {
        GeneratorAtsUpsEngine.computeOnlineUps(
            criticalLoadKw = kwText.toDoubleOrNull() ?: 0.0,
            upsOutputPf = pfText.toDoubleOrNull() ?: 0.0,
            backupMinutes = minText.toDoubleOrNull() ?: 0.0,
            dcBusVoltageV = dcVText.toDoubleOrNull() ?: 0.0,
            inverterEffPct = effText.toDoubleOrNull() ?: 0.0,
            chemistry = chem
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Online UPS Size" to "${res.selectedUpsKva} kVA (${GeneratorAtsUpsEngine.formatNum(res.upsLoadPct, 0)}% load)",
                    "Battery Bank" to "${res.totalBatteriesCount} × 12V ${res.blockAh}Ah (${res.blocksPerString}S${res.parallelStrings}P)",
                    "DC Bus & Current" to "${dcVText}V DC • ${GeneratorAtsUpsEngine.formatNum(res.dcCurrentA, 1)} A",
                    "Heat Rejection" to "${GeneratorAtsUpsEngine.formatNum(res.heatBtuHr, 0)} BTU/hr"
                ),
                "E_bank = (P_load / η_inv) × (t_min / 60) × K_age / DoD"
            )
        }
    }

    GauHeaderRow("Worked UPS Presets", "gau_ups_save_preset_btn", "Save UPS preset") {
        saveName = "${res.selectedUpsKva}kVA ${minText}m"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GeneratorAtsUpsEngine.upsPresets.forEach { p ->
            AssistChip(
                onClick = {
                    kwText = GeneratorAtsUpsEngine.formatNum(p.criticalLoadKw, 1)
                    pfText = GeneratorAtsUpsEngine.formatNum(p.upsOutputPf, 2)
                    minText = GeneratorAtsUpsEngine.formatNum(p.backupMinutes, 0)
                    dcVText = GeneratorAtsUpsEngine.formatNum(p.dcBusVoltageV, 0)
                    effText = GeneratorAtsUpsEngine.formatNum(p.inverterEffPct, 1)
                    chemName = p.chemistry.name
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("gau_ups_preset_${p.id}")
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
                        if (parts.size >= 7) {
                            kwText = parts[1]; pfText = parts[2]; minText = parts[3]
                            dcVText = parts[4]; effText = parts[5]; chemName = parts[6]
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("Critical kW", kwText, { kwText = it }, Modifier.weight(1f), "gau_ups_kw_input")
        GauField("UPS PF", pfText, { pfText = it }, Modifier.weight(1f), "gau_ups_pf_input")
        GauField("Backup (min)", minText, { minText = it }, Modifier.weight(1f), "gau_ups_min_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GauField("DC Bus (V)", dcVText, { dcVText = it }, Modifier.weight(1f), "gau_ups_dcv_input")
        GauField("Inv Eff (%)", effText, { effText = it }, Modifier.weight(1f), "gau_ups_eff_input")
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BatteryChemistry.entries.forEach { c ->
            FilterChip(
                selected = chem == c,
                onClick = { chemName = c.name },
                label = { Text(c.label, maxLines = 1, softWrap = false) }
            )
        }
    }

    if (res.isValid) {
        val accent = labColors.logicHigh
        val copyText = buildString {
            appendLine("Online Double-Conversion UPS & Battery Sizing")
            appendLine("UPS Frame: ${res.selectedUpsKva} kVA (${GeneratorAtsUpsEngine.formatNum(res.upsLoadPct, 1)}% load)")
            appendLine("Battery String: ${res.blocksPerString}S${res.parallelStrings}P × 12V ${res.blockAh}Ah (${res.totalBatteriesCount} blocks total)")
            appendLine("DC Bus: ${dcVText}V | DC Current: ${GeneratorAtsUpsEngine.formatNum(res.dcCurrentA, 1)} A | Charger: ${GeneratorAtsUpsEngine.formatNum(res.chargerCurrentA, 1)} A")
            appendLine("Required Bank: ${GeneratorAtsUpsEngine.formatNum(res.requiredEnergyKwh, 2)} kWh (${GeneratorAtsUpsEngine.formatNum(res.requiredAh, 0)} Ah) | Heat: ${GeneratorAtsUpsEngine.formatNum(res.heatBtuHr, 0)} BTU/hr")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("gau_ups_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Recommended Online UPS & Bank", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${res.selectedUpsKva} kVA • ${res.blocksPerString}S${res.parallelStrings}P (${res.blockAh}Ah)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    CopyIconButton(copyText, "Copy UPS sizing result", "copy_gau_ups_btn")
                }

                GauRatioBar(
                    label = "UPS Capacity Utilization (${GeneratorAtsUpsEngine.formatNum(res.upsLoadPct, 1)}% of ${res.selectedUpsKva} kVA)",
                    fraction = (res.upsLoadPct / 100.0).toFloat(),
                    barColor = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GauMetricTile("Total 12V Blocks", "${res.totalBatteriesCount} pcs", Modifier.weight(1f))
                    GauMetricTile("DC Current", "${GeneratorAtsUpsEngine.formatNum(res.dcCurrentA, 1)} A", Modifier.weight(1f))
                    GauMetricTile("Req Bank Energy", "${GeneratorAtsUpsEngine.formatNum(res.requiredEnergyKwh, 1)} kWh", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GauMetricTile("Charger (0.15C)", "${GeneratorAtsUpsEngine.formatNum(res.chargerCurrentA, 1)} A", Modifier.weight(1f))
                    GauMetricTile("Heat Rejection", "${GeneratorAtsUpsEngine.formatNum(res.heatBtuHr, 0)} BTU/h", Modifier.weight(1f))
                }
                if (res.warning.isNotEmpty()) {
                    GauWarningRow(res.warning, labColors.warningColor)
                }
            }
        }
    } else {
        GauWarningRow(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save UPS Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${res.selectedUpsKva}kVA UPS" }
                val summary = "${res.selectedUpsKva} kVA • ${res.totalBatteriesCount}×${res.blockAh}Ah"
                val data = "UPS|$kwText|$pfText|$minText|$dcVText|$effText|$chemName"
                onSavePreset(GAU_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun GauHeaderRow(
    title: String,
    saveTag: String,
    saveDesc: String,
    onSaveClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        IconButton(onClick = onSaveClick, modifier = Modifier.minimumInteractiveComponentSize().testTag(saveTag)) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = saveDesc, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun GauField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
        modifier = modifier.testTag(tag)
    )
}

@Composable
private fun GauMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GauRatioBar(
    label: String,
    fraction: Float,
    barColor: Color,
    trackColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val clamped = fraction.coerceIn(0.02f, 1.0f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
            drawRoundRect(
                color = barColor,
                topLeft = Offset.Zero,
                size = Size(size.width * clamped, size.height),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
        }
    }
}

@Composable
private fun GauWarningRow(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
