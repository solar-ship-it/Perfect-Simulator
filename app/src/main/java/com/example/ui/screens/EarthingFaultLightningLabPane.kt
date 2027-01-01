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
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.EarthingFaultLightningEngine
import com.example.domain.calculators.EarthingFaultLightningEngine.BreakerStatus
import com.example.domain.calculators.EarthingFaultLightningEngine.EarthConductorMaterial
import com.example.domain.calculators.EarthingFaultLightningEngine.EflTab
import com.example.domain.calculators.EarthingFaultLightningEngine.LplLevel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val EFL_LAB_KEY = "earthing_fault_lightning_lab"

@Composable
fun EarthingFaultLightningLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(EflTab.EARTHING.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && EflTab.entries.any { it.name == hint }) {
            tabName = hint
        }
    }
    val activeTab = EflTab.entries.firstOrNull { it.name == tabName } ?: EflTab.EARTHING
    val labPresets = savedPresets.filter { it.labKey == EFL_LAB_KEY }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("efl_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EflTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("efl_tab_${tab.name.lowercase()}")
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
                EflTab.EARTHING -> EarthingSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("EARTH|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                EflTab.FAULT -> FaultSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("FAULT|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                EflTab.LIGHTNING -> LightningSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("LTN|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun EarthingSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var rhoText by rememberSaveable { mutableStateOf("100") }
    var rodLenText by rememberSaveable { mutableStateOf("3") }
    var rodDiamText by rememberSaveable { mutableStateOf("20") }
    var rodCountText by rememberSaveable { mutableStateOf("8") }
    var areaText by rememberSaveable { mutableStateOf("400") }
    var buriedText by rememberSaveable { mutableStateOf("220") }
    var depthText by rememberSaveable { mutableStateOf("0.8") }
    var faultKaText by rememberSaveable { mutableStateOf("25") }
    var faultTimeText by rememberSaveable { mutableStateOf("0.5") }
    var materialName by rememberSaveable { mutableStateOf(EarthConductorMaterial.COPPER.name) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val material = EarthConductorMaterial.entries.firstOrNull { it.name == materialName } ?: EarthConductorMaterial.COPPER

    val res = remember(rhoText, rodLenText, rodDiamText, rodCountText, areaText, buriedText, depthText, faultKaText, faultTimeText, material) {
        EarthingFaultLightningEngine.computeEarthing(
            rhoOhmM = rhoText.toDoubleOrNull() ?: 0.0,
            rodLengthM = rodLenText.toDoubleOrNull() ?: 0.0,
            rodDiamMm = rodDiamText.toDoubleOrNull() ?: 0.0,
            rodCount = rodCountText.toIntOrNull() ?: 0,
            gridAreaM2 = areaText.toDoubleOrNull() ?: 0.0,
            totalBuriedM = buriedText.toDoubleOrNull() ?: 0.0,
            burialDepthM = depthText.toDoubleOrNull() ?: 0.0,
            faultCurrentKa = faultKaText.toDoubleOrNull() ?: 0.0,
            faultTimeSec = faultTimeText.toDoubleOrNull() ?: 0.0,
            material = material
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Combined Grid R" to "${EarthingFaultLightningEngine.formatNum(res.combinedOhm, 2)} Ω",
                    "Single / Array Rods" to "${EarthingFaultLightningEngine.formatNum(res.singleRodOhm, 2)} / ${EarthingFaultLightningEngine.formatNum(res.rodArrayOhm, 2)} Ω",
                    "Mat Resistance" to "${EarthingFaultLightningEngine.formatNum(res.matGridOhm, 2)} Ω",
                    "Min Conductor (${material.label})" to "${EarthingFaultLightningEngine.formatNum(res.minConductorMm2, 1)} mm²",
                    "Touch / Limit" to "${EarthingFaultLightningEngine.formatNum(res.estTouchV, 0)} / ${EarthingFaultLightningEngine.formatNum(res.allowTouch50kgV, 0)} V"
                ),
                res.formulaText
            )
        }
    }

    EflHeaderRow("Worked Earthing Presets", "efl_earth_save_preset_btn", "Save earthing preset") {
        saveName = "Grid ${rhoText}Ω·m ${rodCountText}rods"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        EarthingFaultLightningEngine.earthingPresets.forEach { p ->
            AssistChip(
                onClick = {
                    rhoText = EarthingFaultLightningEngine.formatNum(p.rhoOhmM, 0)
                    rodLenText = EarthingFaultLightningEngine.formatNum(p.rodLengthM, 1)
                    rodDiamText = EarthingFaultLightningEngine.formatNum(p.rodDiamMm, 0)
                    rodCountText = p.rodCount.toString()
                    areaText = EarthingFaultLightningEngine.formatNum(p.gridAreaM2, 0)
                    buriedText = EarthingFaultLightningEngine.formatNum(p.totalBuriedM, 0)
                    depthText = EarthingFaultLightningEngine.formatNum(p.burialDepthM, 1)
                    faultKaText = EarthingFaultLightningEngine.formatNum(p.faultCurrentKa, 1)
                    faultTimeText = EarthingFaultLightningEngine.formatNum(p.faultTimeSec, 2)
                    materialName = p.material.name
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
                        if (parts.size >= 11) {
                            rhoText = parts[1]; rodLenText = parts[2]; rodDiamText = parts[3]
                            rodCountText = parts[4]; areaText = parts[5]; buriedText = parts[6]
                            depthText = parts[7]; faultKaText = parts[8]; faultTimeText = parts[9]
                            materialName = parts[10]
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EflField("Soil ρ (Ω·m)", rhoText, { rhoText = it }, Modifier.weight(1f), "efl_rho_input")
        EflField("Rod Len (m)", rodLenText, { rodLenText = it }, Modifier.weight(1f), "efl_rod_len_input")
        EflField("Rod Count", rodCountText, { rodCountText = it }, Modifier.weight(1f), "efl_rod_cnt_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EflField("Grid Area (m²)", areaText, { areaText = it }, Modifier.weight(1f), "efl_area_input")
        EflField("Buried Lt (m)", buriedText, { buriedText = it }, Modifier.weight(1f), "efl_buried_input")
        EflField("Depth (m)", depthText, { depthText = it }, Modifier.weight(1f), "efl_depth_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EflField("Fault If (kA)", faultKaText, { faultKaText = it }, Modifier.weight(1f), "efl_if_input")
        EflField("Time (s)", faultTimeText, { faultTimeText = it }, Modifier.weight(1f), "efl_t_input")
        EflField("Rod Ø (mm)", rodDiamText, { rodDiamText = it }, Modifier.weight(1f), "efl_diam_input")
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        EarthConductorMaterial.entries.forEach { m ->
            FilterChip(
                selected = material == m,
                onClick = { materialName = m.name },
                label = { Text(m.label, maxLines = 1, softWrap = false) }
            )
        }
    }

    if (res.isValid) {
        val statusColor = if (res.targetMet) labColors.currentFlow else labColors.warningColor
        val copyText = buildString {
            appendLine("Earthing Grid & Rod Sizing (IEEE 80)")
            appendLine("Combined Resistance: ${EarthingFaultLightningEngine.formatNum(res.combinedOhm, 2)} Ω")
            appendLine("Single Rod: ${EarthingFaultLightningEngine.formatNum(res.singleRodOhm, 2)} Ω | Rod Array: ${EarthingFaultLightningEngine.formatNum(res.rodArrayOhm, 2)} Ω | Mat: ${EarthingFaultLightningEngine.formatNum(res.matGridOhm, 2)} Ω")
            appendLine("Min Conductor (${material.label}): ${EarthingFaultLightningEngine.formatNum(res.minConductorMm2, 1)} mm²")
            appendLine("Touch: ${EarthingFaultLightningEngine.formatNum(res.estTouchV, 0)} V (limit ${EarthingFaultLightningEngine.formatNum(res.allowTouch50kgV, 0)} V)")
            appendLine("Step: ${EarthingFaultLightningEngine.formatNum(res.estStepV, 0)} V (limit ${EarthingFaultLightningEngine.formatNum(res.allowStep50kgV, 0)} V)")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = statusColor.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("efl_earth_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Combined Grid Resistance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${EarthingFaultLightningEngine.formatNum(res.combinedOhm, 2)} Ω",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                    CopyIconButton(copyText, "Copy earthing result", "copy_efl_earth_btn")
                }

                EflRatioBar(
                    label = "Resistance vs 1.0 Ω Substation Target",
                    value = res.combinedOhm,
                    maxValue = maxOf(res.combinedOhm, 5.0),
                    barColor = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("Single Rod", "${EarthingFaultLightningEngine.formatNum(res.singleRodOhm, 2)} Ω", Modifier.weight(1f))
                    EflMetricTile("Rod Array", "${EarthingFaultLightningEngine.formatNum(res.rodArrayOhm, 2)} Ω", Modifier.weight(1f))
                    EflMetricTile("Grid Mat", "${EarthingFaultLightningEngine.formatNum(res.matGridOhm, 2)} Ω", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("Min Conductor", "${EarthingFaultLightningEngine.formatNum(res.minConductorMm2, 1)} mm²", Modifier.weight(1f))
                    EflMetricTile("Touch / Limit", "${EarthingFaultLightningEngine.formatNum(res.estTouchV, 0)}/${EarthingFaultLightningEngine.formatNum(res.allowTouch50kgV, 0)}V", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("Step / Limit (50kg)", "${EarthingFaultLightningEngine.formatNum(res.estStepV, 0)}/${EarthingFaultLightningEngine.formatNum(res.allowStep50kgV, 0)}V", Modifier.weight(1f))
                    EflMetricTile("Material K-Factor", "K = ${EarthingFaultLightningEngine.formatNum(material.kFactor, 0)}", Modifier.weight(1f))
                }
                Text(res.guidance, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CopyableMonoRow("Formula", res.formulaText)
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Earthing Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "Grid ${rhoText}Ω·m" }
                val summary = "${EarthingFaultLightningEngine.formatNum(res.combinedOhm, 2)} Ω • ${rodCountText} rods"
                val data = "EARTH|$rhoText|$rodLenText|$rodDiamText|$rodCountText|$areaText|$buriedText|$depthText|$faultKaText|$faultTimeText|$materialName"
                onSavePreset(EFL_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun FaultSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var xfmrText by rememberSaveable { mutableStateOf("1000") }
    var zPctText by rememberSaveable { mutableStateOf("5") }
    var vLineText by rememberSaveable { mutableStateOf("400") }
    var rxText by rememberSaveable { mutableStateOf("5") }
    var cableLenText by rememberSaveable { mutableStateOf("25") }
    var cableMm2Text by rememberSaveable { mutableStateOf("185") }
    var breakerKaText by rememberSaveable { mutableStateOf("36") }
    var isCopper by rememberSaveable { mutableStateOf(true) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(xfmrText, zPctText, vLineText, rxText, cableLenText, cableMm2Text, isCopper, breakerKaText) {
        EarthingFaultLightningEngine.computeFault(
            xfmrKva = xfmrText.toDoubleOrNull() ?: 0.0,
            xfmrZpct = zPctText.toDoubleOrNull() ?: 0.0,
            vLineV = vLineText.toDoubleOrNull() ?: 0.0,
            rxRatio = rxText.toDoubleOrNull() ?: 0.0,
            cableLenM = cableLenText.toDoubleOrNull() ?: 0.0,
            cableMm2 = cableMm2Text.toDoubleOrNull() ?: 0.0,
            isCopper = isCopper,
            breakerKa = breakerKaText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Xfmr / %Z / V" to "$xfmrText kVA / $zPctText% / $vLineText V",
                    "Bus Fault Isc (3φ)" to "${EarthingFaultLightningEngine.formatNum(res.busIsc3PhKa, 2)} kA",
                    "Peak Making Ip" to "${EarthingFaultLightningEngine.formatNum(res.busPeakIpKa, 1)} kA",
                    "Cable-End Fault" to "${EarthingFaultLightningEngine.formatNum(res.endIsc3PhKa, 2)} kA",
                    "Breaker Check" to "${res.status.label} (${breakerKaText} kA Icu)"
                ),
                res.formulaText
            )
        }
    }

    EflHeaderRow("Worked Fault Presets", "efl_fault_save_preset_btn", "Save fault current preset") {
        saveName = "${xfmrText}kVA ${zPctText}%Z"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        EarthingFaultLightningEngine.faultPresets.forEach { p ->
            AssistChip(
                onClick = {
                    xfmrText = EarthingFaultLightningEngine.formatNum(p.xfmrKva, 0)
                    zPctText = EarthingFaultLightningEngine.formatNum(p.xfmrZpct, 2)
                    vLineText = EarthingFaultLightningEngine.formatNum(p.vLineV, 0)
                    rxText = EarthingFaultLightningEngine.formatNum(p.rxRatio, 1)
                    cableLenText = EarthingFaultLightningEngine.formatNum(p.cableLenM, 0)
                    cableMm2Text = EarthingFaultLightningEngine.formatNum(p.cableMm2, 0)
                    isCopper = p.isCopper
                    breakerKaText = EarthingFaultLightningEngine.formatNum(p.breakerKa, 0)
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
                        if (parts.size >= 9) {
                            xfmrText = parts[1]; zPctText = parts[2]; vLineText = parts[3]
                            rxText = parts[4]; cableLenText = parts[5]; cableMm2Text = parts[6]
                            isCopper = parts[7].toBooleanStrictOrNull() ?: true
                            breakerKaText = parts[8]
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EflField("Xfmr (kVA)", xfmrText, { xfmrText = it }, Modifier.weight(1f), "efl_xfmr_input")
        EflField("%Z", zPctText, { zPctText = it }, Modifier.weight(1f), "efl_z_input")
        EflField("V (L-L)", vLineText, { vLineText = it }, Modifier.weight(1f), "efl_vl_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EflField("X/R Ratio", rxText, { rxText = it }, Modifier.weight(1f), "efl_rx_input")
        EflField("Breaker (kA)", breakerKaText, { breakerKaText = it }, Modifier.weight(1f), "efl_br_ka_input")
        EflField("Cable (m)", cableLenText, { cableLenText = it }, Modifier.weight(1f), "efl_cbl_len_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        EflField("Cable (mm²)", cableMm2Text, { cableMm2Text = it }, Modifier.weight(1f), "efl_cbl_mm_input")
        FilterChip(selected = isCopper, onClick = { isCopper = true }, label = { Text("Cu", maxLines = 1) })
        FilterChip(selected = !isCopper, onClick = { isCopper = false }, label = { Text("Al", maxLines = 1) })
    }

    if (res.isValid) {
        val statusColor = when (res.status) {
            BreakerStatus.PASS -> labColors.currentFlow
            BreakerStatus.MARGINAL -> labColors.warningColor
            BreakerStatus.UPGRADE -> MaterialTheme.colorScheme.error
        }
        val copyText = buildString {
            appendLine("Short-Circuit Fault Current Study (IEC 60909)")
            appendLine("Transformer: $xfmrText kVA, $zPctText% Z, $vLineText V (FLC = ${EarthingFaultLightningEngine.formatNum(res.xfmrFlcA, 0)} A)")
            appendLine("Bus 3φ Isc: ${EarthingFaultLightningEngine.formatNum(res.busIsc3PhKa, 2)} kA | Peak Ip: ${EarthingFaultLightningEngine.formatNum(res.busPeakIpKa, 1)} kA")
            appendLine("Cable-End Isc (${cableLenText}m ${cableMm2Text}mm²): ${EarthingFaultLightningEngine.formatNum(res.endIsc3PhKa, 2)} kA")
            appendLine("Breaker ${breakerKaText} kA: ${res.status.label} (${EarthingFaultLightningEngine.formatNum(res.utilizationPct, 0)}% used)")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = statusColor.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("efl_fault_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(
                            if (res.status == BreakerStatus.PASS) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = res.status.label,
                            tint = statusColor
                        )
                        Column {
                            Text(res.status.label, style = MaterialTheme.typography.labelLarge, color = statusColor, fontWeight = FontWeight.Bold)
                            Text(
                                "${EarthingFaultLightningEngine.formatNum(res.busIsc3PhKa, 2)} kA (Bus 3φ)",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    CopyIconButton(copyText, "Copy fault current result", "copy_efl_fault_btn")
                }

                EflRatioBar(
                    label = "Breaker Icu Utilization (${EarthingFaultLightningEngine.formatNum(res.utilizationPct, 0)}%)",
                    value = res.busIsc3PhKa,
                    maxValue = breakerKaText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0,
                    barColor = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("Peak Making Ip", "${EarthingFaultLightningEngine.formatNum(res.busPeakIpKa, 1)} kA", Modifier.weight(1f))
                    EflMetricTile("Fault MVA", "${EarthingFaultLightningEngine.formatNum(res.faultMva, 1)} MVA", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("Cable-End Isc", "${EarthingFaultLightningEngine.formatNum(res.endIsc3PhKa, 2)} kA", Modifier.weight(1f))
                    EflMetricTile("Est. SLG Fault", "${EarthingFaultLightningEngine.formatNum(res.slgEstKa, 2)} kA", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("Xfmr FLC", "${EarthingFaultLightningEngine.formatNum(res.xfmrFlcA, 0)} A", Modifier.weight(1f))
                    EflMetricTile("Min Rec. Icu", "${EarthingFaultLightningEngine.formatNum(res.recommendedBreakerKa, 0)} kA", Modifier.weight(1f))
                }
                Text(res.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CopyableMonoRow("Formula", res.formulaText)
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Fault Current Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${xfmrText}kVA Fault" }
                val summary = "${EarthingFaultLightningEngine.formatNum(res.busIsc3PhKa, 1)} kA • ${res.status.label}"
                val data = "FAULT|$xfmrText|$zPctText|$vLineText|$rxText|$cableLenText|$cableMm2Text|$isCopper|$breakerKaText"
                onSavePreset(EFL_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun LightningSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var lplName by rememberSaveable { mutableStateOf(LplLevel.LPL_I.name) }
    var rodHeightText by rememberSaveable { mutableStateOf("12") }
    var widthText by rememberSaveable { mutableStateOf("14") }
    var lengthText by rememberSaveable { mutableStateOf("20") }
    var bldgHeightText by rememberSaveable { mutableStateOf("6") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val lpl = LplLevel.entries.firstOrNull { it.name == lplName } ?: LplLevel.LPL_I

    val res = remember(lpl, rodHeightText, widthText, lengthText, bldgHeightText) {
        EarthingFaultLightningEngine.computeLightning(
            lpl = lpl,
            rodHeightM = rodHeightText.toDoubleOrNull() ?: 0.0,
            buildingWidthM = widthText.toDoubleOrNull() ?: 0.0,
            buildingLengthM = lengthText.toDoubleOrNull() ?: 0.0,
            buildingHeightM = bldgHeightText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Protection Level" to lpl.label,
                    "Protective Angle α" to "${EarthingFaultLightningEngine.formatNum(res.protectionAngleDeg, 1)}°",
                    "Protected Radius" to "${EarthingFaultLightningEngine.formatNum(res.protectedRadiusM, 1)} m",
                    "Down Conductors" to "${res.downConductorCount} runs (≤ ${EarthingFaultLightningEngine.formatNum(res.minSpacingM, 0)} m)",
                    "SPD Class" to "${res.spdClassText} — ${res.spdIimpKa}"
                ),
                res.formulaText
            )
        }
    }

    EflHeaderRow("Worked Lightning Presets", "efl_ltn_save_preset_btn", "Save lightning preset") {
        saveName = "${lpl.name} ${rodHeightText}m Rod"
        showSaveDialog = true
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        EarthingFaultLightningEngine.lightningPresets.forEach { p ->
            AssistChip(
                onClick = {
                    lplName = p.lpl.name
                    rodHeightText = EarthingFaultLightningEngine.formatNum(p.rodHeightM, 1)
                    widthText = EarthingFaultLightningEngine.formatNum(p.buildingWidthM, 1)
                    lengthText = EarthingFaultLightningEngine.formatNum(p.buildingLengthM, 1)
                    bldgHeightText = EarthingFaultLightningEngine.formatNum(p.buildingHeightM, 1)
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
                            lplName = parts[1]; rodHeightText = parts[2]
                            widthText = parts[3]; lengthText = parts[4]; bldgHeightText = parts[5]
                        }
                    },
                    onDelete = { onDeletePreset(preset.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LplLevel.entries.forEach { level ->
            FilterChip(
                selected = lpl == level,
                onClick = { lplName = level.name },
                label = { Text(level.label, maxLines = 1, softWrap = false) }
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EflField("Rod H (m)", rodHeightText, { rodHeightText = it }, Modifier.weight(1f), "efl_ltn_rod_h_input")
        EflField("Bldg H (m)", bldgHeightText, { bldgHeightText = it }, Modifier.weight(1f), "efl_ltn_bldg_h_input")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EflField("Width (m)", widthText, { widthText = it }, Modifier.weight(1f), "efl_ltn_w_input")
        EflField("Length (m)", lengthText, { lengthText = it }, Modifier.weight(1f), "efl_ltn_l_input")
    }

    if (res.isValid) {
        val accent = if (res.coversBuilding) labColors.currentFlow else labColors.warningColor
        val copyText = buildString {
            appendLine("Lightning Protection Sizing (IEC 62305)")
            appendLine("Class: ${lpl.label} | Angle α = ${EarthingFaultLightningEngine.formatNum(res.protectionAngleDeg, 1)}°")
            appendLine("Protected Radius: ${EarthingFaultLightningEngine.formatNum(res.protectedRadiusM, 1)} m")
            appendLine("Full Roof Coverage: ${if (res.coversBuilding) "Yes" else "Add extra air terminals"}")
            appendLine("Down Conductors: ${res.downConductorCount} runs (spacing ≤ ${EarthingFaultLightningEngine.formatNum(res.minSpacingM, 0)} m)")
            appendLine("SPD: ${res.spdClassText} — ${res.spdIimpKa}")
        }.trim()

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("efl_ltn_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (res.coversBuilding) "Full Cone Coverage" else "Partial Coverage",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "r = ${EarthingFaultLightningEngine.formatNum(res.protectedRadiusM, 1)} m (α = ${EarthingFaultLightningEngine.formatNum(res.protectionAngleDeg, 1)}°)",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    CopyIconButton(copyText, "Copy lightning result", "copy_efl_ltn_btn")
                }

                LightningConeCanvas(
                    buildingWidthM = widthText.toDoubleOrNull() ?: 14.0,
                    buildingHeightM = bldgHeightText.toDoubleOrNull() ?: 6.0,
                    rodHeightM = rodHeightText.toDoubleOrNull() ?: 12.0,
                    protectedRadiusM = res.protectedRadiusM,
                    coneColor = accent,
                    buildingColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    rodColor = MaterialTheme.colorScheme.primary
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("Sphere Radius", "${EarthingFaultLightningEngine.formatNum(res.sphereRadiusM, 0)} m", Modifier.weight(1f))
                    EflMetricTile("Down Conductors", "${res.downConductorCount} runs", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EflMetricTile("SPD Class", res.spdClassText, Modifier.weight(1f))
                    EflMetricTile("SPD Impulse", res.spdIimpKa, Modifier.weight(1f))
                }
                CopyableMonoRow("Formula", res.formulaText)
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Lightning Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${lpl.name} Rod" }
                val summary = "r=${EarthingFaultLightningEngine.formatNum(res.protectedRadiusM, 1)}m • ${res.downConductorCount} downs"
                val data = "LTN|$lplName|$rodHeightText|$widthText|$lengthText|$bldgHeightText"
                onSavePreset(EFL_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun LightningConeCanvas(
    buildingWidthM: Double,
    buildingHeightM: Double,
    rodHeightM: Double,
    protectedRadiusM: Double,
    coneColor: Color,
    buildingColor: Color,
    rodColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(118.dp).padding(10.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val groundY = h - 6f
            val totalH = (buildingHeightM + rodHeightM).coerceAtLeast(1.0)
            val spanX = maxOf(buildingWidthM * 1.4, protectedRadiusM * 2.3, 10.0)
            val scaleY = (h - 14f) / totalH.toFloat()
            val scaleX = (w - 20f) / spanX.toFloat()
            val roofY = groundY - (buildingHeightM.toFloat() * scaleY)
            val tipY = roofY - (rodHeightM.toFloat() * scaleY)
            val bldgHalfW = (buildingWidthM.toFloat() / 2f) * scaleX
            val coneHalfW = (protectedRadiusM.toFloat()) * scaleX

            val conePath = Path().apply {
                moveTo(cx, tipY)
                lineTo((cx - coneHalfW).coerceAtLeast(0f), roofY)
                lineTo((cx + coneHalfW).coerceAtMost(w), roofY)
                close()
            }
            drawPath(conePath, color = coneColor.copy(alpha = 0.22f))
            drawLine(coneColor, Offset(cx, tipY), Offset((cx - coneHalfW).coerceAtLeast(0f), roofY), strokeWidth = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
            drawLine(coneColor, Offset(cx, tipY), Offset((cx + coneHalfW).coerceAtMost(w), roofY), strokeWidth = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))

            drawRect(buildingColor.copy(alpha = 0.28f), topLeft = Offset(cx - bldgHalfW, roofY), size = Size(bldgHalfW * 2f, groundY - roofY))
            drawLine(rodColor, Offset(cx, roofY), Offset(cx, tipY), strokeWidth = 4f)
            drawCircle(rodColor, radius = 5f, center = Offset(cx, tipY))
            drawLine(buildingColor.copy(alpha = 0.6f), Offset(0f, groundY), Offset(w, groundY), strokeWidth = 2f)
        }
    }
}

@Composable
private fun EflRatioBar(label: String, value: Double, maxValue: Double, barColor: Color, trackColor: Color) {
    val frac = (value / maxValue.coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val r = CornerRadius(5f, 5f)
            drawRoundRect(trackColor, Offset.Zero, size, r)
            drawRoundRect(barColor, Offset.Zero, Size(size.width * frac, size.height), r)
        }
    }
}

@Composable
private fun EflHeaderRow(title: String, saveTag: String, saveDesc: String, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onSave, modifier = Modifier.testTag(saveTag)) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = saveDesc)
        }
    }
}

@Composable
private fun EflField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier, testTag: String) {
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
private fun EflMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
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
