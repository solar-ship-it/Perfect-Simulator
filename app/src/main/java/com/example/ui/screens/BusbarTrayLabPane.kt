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
import com.example.domain.calculators.BusbarTrayEngine
import com.example.domain.calculators.BusbarTrayEngine.BusbarEnclosure
import com.example.domain.calculators.BusbarTrayEngine.BusbarMaterial
import com.example.domain.calculators.BusbarTrayEngine.BusbarTab
import com.example.domain.calculators.BusbarTrayEngine.CableInsulation
import com.example.domain.calculators.BusbarTrayEngine.InstallMethod
import com.example.domain.calculators.BusbarTrayEngine.TrayType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val BUSBAR_LAB_KEY = "busbar_tray_lab"

@Composable
fun BusbarTrayLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(BusbarTab.BUSBAR.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && BusbarTab.entries.any { it.name == hint }) {
            tabName = hint
        }
    }
    val activeTab = BusbarTab.entries.firstOrNull { it.name == tabName } ?: BusbarTab.BUSBAR
    val labPresets = savedPresets.filter { it.labKey == BUSBAR_LAB_KEY }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("busbar_tray_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BusbarTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("busbar_tab_${tab.name.lowercase()}")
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
                BusbarTab.BUSBAR -> BusbarSizingSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("BUS|") },
                    initialPrefill = initialPrefill,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                BusbarTab.CABLE_TRAY -> CableTraySubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("TRAY|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                BusbarTab.THERMAL_DERATE -> ThermalDerateSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("THERM|") },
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
private fun BusbarSizingSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var materialName by rememberSaveable { mutableStateOf(BusbarMaterial.COPPER.name) }
    var widthText by rememberSaveable { mutableStateOf("80") }
    var thickText by rememberSaveable { mutableStateOf("10") }
    var barsPerPhase by rememberSaveable { mutableIntStateOf(2) }
    var ambientText by rememberSaveable { mutableStateOf("40") }
    var maxTempText by rememberSaveable { mutableStateOf("90") }
    var encName by rememberSaveable { mutableStateOf(BusbarEnclosure.IP31_PANEL.name) }
    var tinPlated by rememberSaveable { mutableStateOf(true) }
    var loadText by rememberSaveable { mutableStateOf("1450") }
    var iscText by rememberSaveable { mutableStateOf("50") }
    var iscTimeText by rememberSaveable { mutableStateOf("1.0") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        initialPrefill["currentA"]?.takeIf { it.isNotBlank() }?.let { loadText = it }
    }

    val material = BusbarMaterial.entries.firstOrNull { it.name == materialName } ?: BusbarMaterial.COPPER
    val enclosure = BusbarEnclosure.entries.firstOrNull { it.name == encName } ?: BusbarEnclosure.IP31_PANEL

    val res = remember(material, widthText, thickText, barsPerPhase, ambientText, maxTempText, enclosure, tinPlated, loadText, iscText, iscTimeText) {
        BusbarTrayEngine.computeBusbar(
            material = material,
            widthMm = widthText.toDoubleOrNull() ?: 0.0,
            thicknessMm = thickText.toDoubleOrNull() ?: 0.0,
            barsPerPhase = barsPerPhase,
            ambientTempC = ambientText.toDoubleOrNull() ?: 35.0,
            maxBusTempC = maxTempText.toDoubleOrNull() ?: 90.0,
            enclosure = enclosure,
            isTinPlated = tinPlated,
            loadCurrentA = loadText.toDoubleOrNull() ?: 0.0,
            faultIscKa = iscText.toDoubleOrNull() ?: 0.0,
            faultTimeSec = iscTimeText.toDoubleOrNull() ?: 1.0
        )
    }

    LaunchedEffect(res, material, widthText, thickText, barsPerPhase) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Busbar Section" to "${barsPerPhase}× ${widthText}×${thickText} mm ${material.label}",
                    "Rated Ampacity" to "${BusbarTrayEngine.formatNum(res.ratedAmpacityA, 0)} A (${BusbarTrayEngine.formatNum(res.utilizationPct, 1)}% load)",
                    "Current Density" to "${BusbarTrayEngine.formatNum(res.currentDensityAPerMm2, 2)} A/mm²",
                    "Loss / Phase" to "${BusbarTrayEngine.formatNum(res.powerLossWPerMPerPhase, 1)} W/m",
                    "Adiabatic Min Area" to "${BusbarTrayEngine.formatNum(res.minFaultAreaMm2, 0)} mm² (${if (res.faultPass) "PASS" else "FAIL"})"
                ),
                "I_rated = 21.2·k_mat·W^0.72·t^0.42·k_bar·(ΔT/35)^0.54 | A_min = I_sc·√t / k"
            )
        }
    }

    BusbarPresetHeader("Busbar Presets", "busbar_save_preset_btn") {
        saveName = "${barsPerPhase}x${widthText}x${thickText} ${material.name.take(2)}"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BusbarTrayEngine.busbarPresets.forEach { p ->
            AssistChip(
                onClick = {
                    materialName = p.material.name
                    widthText = p.widthMm.toInt().toString()
                    thickText = p.thicknessMm.toInt().toString()
                    barsPerPhase = p.barsPerPhase
                    ambientText = p.ambientC.toInt().toString()
                    maxTempText = p.maxTempC.toInt().toString()
                    encName = p.enclosure.name
                    tinPlated = p.tinPlated
                    loadText = p.loadA.toInt().toString()
                    iscText = p.faultKa.toInt().toString()
                    iscTimeText = p.faultSec.toString()
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("busbar_preset_${p.id}")
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            savedPresets.forEach { sp ->
                SavedPresetChipRow(
                    preset = sp,
                    onApply = {
                        val parts = sp.data.split("|")
                        if (parts.size >= 12) {
                            materialName = parts[1]
                            widthText = parts[2]
                            thickText = parts[3]
                            barsPerPhase = parts[4].toIntOrNull() ?: 1
                            ambientText = parts[5]
                            maxTempText = parts[6]
                            encName = parts[7]
                            tinPlated = parts[8].toBooleanStrictOrNull() ?: true
                            loadText = parts[9]
                            iscText = parts[10]
                            iscTimeText = parts[11]
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BusbarMaterial.entries.forEach { m ->
            FilterChip(selected = material == m, onClick = { materialName = m.name }, label = { Text(m.label) })
        }
        listOf(1, 2, 3, 4).forEach { n ->
            FilterChip(selected = barsPerPhase == n, onClick = { barsPerPhase = n }, label = { Text("${n}× bar") })
        }
        FilterChip(selected = tinPlated, onClick = { tinPlated = !tinPlated }, label = { Text(if (tinPlated) "Tin-Plated" else "Bare") })
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BusbarEnclosure.entries.forEach { e ->
            FilterChip(selected = enclosure == e, onClick = { encName = e.name }, label = { Text(e.label) })
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BusbarNumField(widthText, { widthText = it }, "Width (mm)", Modifier.weight(1f).testTag("busbar_width_input"))
        BusbarNumField(thickText, { thickText = it }, "Thick (mm)", Modifier.weight(1f).testTag("busbar_thick_input"))
        BusbarNumField(loadText, { loadText = it }, "Load (A)", Modifier.weight(1f).testTag("busbar_load_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BusbarNumField(ambientText, { ambientText = it }, "Ambient (°C)", Modifier.weight(1f))
        BusbarNumField(maxTempText, { maxTempText = it }, "Max T (°C)", Modifier.weight(1f))
        BusbarNumField(iscText, { iscText = it }, "Fault (kA)", Modifier.weight(1f))
    }

    if (res.isValid) {
        val accent = when {
            res.utilizationPct > 100.0 || !res.faultPass -> labColors.faultColor
            res.utilizationPct > 85.0 -> labColors.warningColor
            else -> labColors.logicHigh
        }
        val copyText = "Busbar ${barsPerPhase}x${widthText}x${thickText}mm ${material.label} (${enclosure.label}): Rated=${BusbarTrayEngine.formatNum(res.ratedAmpacityA, 0)}A, Load=${loadText}A (${BusbarTrayEngine.formatNum(res.utilizationPct, 1)}%), Loss=${BusbarTrayEngine.formatNum(res.powerLossWPerMPerPhase, 1)}W/m/ph, Adiabatic min=${BusbarTrayEngine.formatNum(res.minFaultAreaMm2, 0)}mm²"

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("busbar_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("RATED CONTINUOUS AMPACITY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${BusbarTrayEngine.formatNum(res.ratedAmpacityA, 0)} A",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("busbar_ampacity_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy busbar sizing result", "copy_busbar_btn")
                }

                BusbarRatioBar(
                    label = "Thermal Utilization (${BusbarTrayEngine.formatNum(res.utilizationPct, 1)}%)",
                    fraction = (res.utilizationPct / 100.0).toFloat(),
                    barColor = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BusbarMetricTile("Area / Phase", "${BusbarTrayEngine.formatNum(res.totalAreaMm2, 0)} mm²", Modifier.weight(1f))
                    BusbarMetricTile("Density J", "${BusbarTrayEngine.formatNum(res.currentDensityAPerMm2, 2)} A/mm²", Modifier.weight(1f))
                    BusbarMetricTile("Loss / Ph", "${BusbarTrayEngine.formatNum(res.powerLossWPerMPerPhase, 1)} W/m", Modifier.weight(1f))
                }
                CopyableMonoRow("Adiabatic Min Area (${iscText}kA/${iscTimeText}s)", "${BusbarTrayEngine.formatNum(res.minFaultAreaMm2, 0)} mm² (${if (res.faultPass) "PASS" else "FAIL"})")
                CopyableMonoRow("3-Phase Bus Weight", "${BusbarTrayEngine.formatNum(res.weightKgPerM3Ph, 2)} kg/m • R_hot=${BusbarTrayEngine.formatNum(res.hotResistanceMOhmPerM, 3)} mΩ/m")
                if (res.warning.isNotBlank()) BusbarWarningBanner(res.warning, accent)

                // Cross-Lab Handoff Actions
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            onHandoffToLab(
                                "motor_vfd_cable_lab",
                                mapOf("tab" to "CABLE", "currentA" to loadText)
                            )
                        },
                        modifier = Modifier.testTag("handoff_busbar_to_cable_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Check Feeder Cable V-Drop", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onHandoffToLab(
                                "earthing_fault_lightning_lab",
                                mapOf("tab" to "FAULT")
                            )
                        },
                        modifier = Modifier.testTag("handoff_busbar_to_fault_btn")
                    ) {
                        Text("Verify Fault kA", maxLines = 1)
                    }
                }
            }
        }
    } else {
        BusbarWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Busbar Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${barsPerPhase}x${widthText}x${thickText} Bus" }
                val summary = if (res.isValid) "${BusbarTrayEngine.formatNum(res.ratedAmpacityA, 0)} A • ${material.label}" else clean
                onSavePreset(BUSBAR_LAB_KEY, clean, summary, "BUS|$materialName|$widthText|$thickText|$barsPerPhase|$ambientText|$maxTempText|$encName|$tinPlated|$loadText|$iscText|$iscTimeText")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun CableTraySubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var widthText by rememberSaveable { mutableStateOf("300") }
    var heightText by rememberSaveable { mutableStateOf("60") }
    var trayTypeName by rememberSaveable { mutableStateOf(TrayType.PERFORATED.name) }
    var countText by rememberSaveable { mutableStateOf("4") }
    var odText by rememberSaveable { mutableStateOf("38") }
    var ampText by rememberSaveable { mutableStateOf("235") }
    var spacedOneDiam by rememberSaveable { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val trayType = TrayType.entries.firstOrNull { it.name == trayTypeName } ?: TrayType.PERFORATED
    val res = remember(widthText, heightText, trayType, countText, odText, ampText, spacedOneDiam) {
        BusbarTrayEngine.computeCableTray(
            trayWidthMm = widthText.toDoubleOrNull() ?: 0.0,
            trayHeightMm = heightText.toDoubleOrNull() ?: 0.0,
            trayType = trayType,
            cableCount = countText.toIntOrNull() ?: 0,
            cableOdMm = odText.toDoubleOrNull() ?: 0.0,
            singleCableAmpacityA = ampText.toDoubleOrNull() ?: 0.0,
            spacedOneDiameter = spacedOneDiam
        )
    }

    LaunchedEffect(res, trayType, widthText, heightText, countText) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Tray Spec" to "${widthText}×${heightText} mm ${trayType.label}",
                    "Fill Ratio" to "${BusbarTrayEngine.formatNum(res.fillPercent, 1)}% (max ${res.maxAllowedFillPercent.toInt()}%)",
                    "Recommended Width" to "${res.recommendedWidthMm} mm (${res.layersNeeded} layer)",
                    "Effective Ampacity" to "${BusbarTrayEngine.formatNum(res.effectiveAmpacityPerCableA, 1)} A / cable (Kg=${BusbarTrayEngine.formatNum(res.groupingFactor, 2)})"
                ),
                "Fill% = N·π·(OD/2)² / (W·H) × 100 | I_eff = I_free · K_group · K_tray"
            )
        }
    }

    BusbarPresetHeader("Cable Tray Presets", "tray_save_preset_btn") {
        saveName = "${countText}x ${odText}mm on ${widthText}mm"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BusbarTrayEngine.trayPresets.forEach { p ->
            AssistChip(
                onClick = {
                    widthText = p.trayWidthMm.toInt().toString()
                    heightText = p.trayHeightMm.toInt().toString()
                    trayTypeName = p.trayType.name
                    countText = p.cableCount.toString()
                    odText = p.cableOdMm.toString()
                    ampText = p.singleCableAmpA.toInt().toString()
                    spacedOneDiam = p.spacedOneDiam
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("tray_preset_${p.id}")
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            savedPresets.forEach { sp ->
                SavedPresetChipRow(
                    preset = sp,
                    onApply = {
                        val parts = sp.data.split("|")
                        if (parts.size >= 8) {
                            widthText = parts[1]
                            heightText = parts[2]
                            trayTypeName = parts[3]
                            countText = parts[4]
                            odText = parts[5]
                            ampText = parts[6]
                            spacedOneDiam = parts[7].toBooleanStrictOrNull() ?: false
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TrayType.entries.forEach { t ->
            FilterChip(selected = trayType == t, onClick = { trayTypeName = t.name }, label = { Text(t.label) })
        }
        FilterChip(
            selected = spacedOneDiam,
            onClick = { spacedOneDiam = !spacedOneDiam },
            label = { Text(if (spacedOneDiam) "Spaced 1×OD" else "Touching") }
        )
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BusbarNumField(widthText, { widthText = it }, "Tray W (mm)", Modifier.weight(1f).testTag("tray_width_input"))
        BusbarNumField(heightText, { heightText = it }, "Side H (mm)", Modifier.weight(1f))
        BusbarNumField(countText, { countText = it }, "Cables (N)", Modifier.weight(1f).testTag("tray_count_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BusbarNumField(odText, { odText = it }, "Cable OD (mm)", Modifier.weight(1f))
        BusbarNumField(ampText, { ampText = it }, "1-Cable Amp (A)", Modifier.weight(1f))
    }

    if (res.isValid) {
        val fillOver = res.fillPercent > res.maxAllowedFillPercent
        val accent = if (fillOver) labColors.faultColor else if (res.fillPercent > res.maxAllowedFillPercent * 0.8) labColors.warningColor else labColors.voltagePositive
        val copyText = "Cable Tray ${widthText}x${heightText}mm ${trayType.label}: ${countText}x OD=${odText}mm -> Fill=${BusbarTrayEngine.formatNum(res.fillPercent, 1)}% (limit ${res.maxAllowedFillPercent.toInt()}%), Rec Width=${res.recommendedWidthMm}mm, Eff Amp=${BusbarTrayEngine.formatNum(res.effectiveAmpacityPerCableA, 1)}A"

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("tray_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TRAY FILL RATIO (LIMIT ${res.maxAllowedFillPercent.toInt()}%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${BusbarTrayEngine.formatNum(res.fillPercent, 1)}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("tray_fill_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy cable tray result", "copy_tray_btn")
                }

                BusbarRatioBar(
                    label = "Fill vs ${res.maxAllowedFillPercent.toInt()}% Code Limit",
                    fraction = (res.fillPercent / res.maxAllowedFillPercent).toFloat(),
                    barColor = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BusbarMetricTile("Rec. Width", "${res.recommendedWidthMm} mm", Modifier.weight(1f))
                    BusbarMetricTile("Layers", "${res.layersNeeded}×", Modifier.weight(1f))
                    BusbarMetricTile("Eff. Ampacity", "${BusbarTrayEngine.formatNum(res.effectiveAmpacityPerCableA, 0)} A", Modifier.weight(1f))
                }
                CopyableMonoRow("Tray Grouping Factor", "Kg = ${BusbarTrayEngine.formatNum(res.groupingFactor, 2)} • Est. Load ${BusbarTrayEngine.formatNum(res.estWeightKgPerM, 1)} kg/m")
                if (res.warning.isNotBlank()) BusbarWarningBanner(res.warning, accent)

                FilledTonalButton(
                    onClick = {
                        onHandoffToLab(
                            "motor_vfd_cable_lab",
                            mapOf("tab" to "CABLE", "currentA" to BusbarTrayEngine.formatNum(res.effectiveAmpacityPerCableA, 0))
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("handoff_tray_to_cable_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Check Cable V-Drop @ ${BusbarTrayEngine.formatNum(res.effectiveAmpacityPerCableA, 0)} A", maxLines = 1)
                }
            }
        }
    } else {
        BusbarWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Cable Tray Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${widthText}mm Tray" }
                val summary = if (res.isValid) "${BusbarTrayEngine.formatNum(res.fillPercent, 1)}% fill • ${res.recommendedWidthMm} mm" else clean
                onSavePreset(BUSBAR_LAB_KEY, clean, summary, "TRAY|$widthText|$heightText|$trayTypeName|$countText|$odText|$ampText|$spacedOneDiam")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun ThermalDerateSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var insulName by rememberSaveable { mutableStateOf(CableInsulation.XLPE_90.name) }
    var nominalText by rememberSaveable { mutableStateOf("180") }
    var ambientText by rememberSaveable { mutableStateOf("40") }
    var circuitsText by rememberSaveable { mutableStateOf("6") }
    var methodName by rememberSaveable { mutableStateOf(InstallMethod.TRAY_TOUCHING.name) }
    var soilText by rememberSaveable { mutableStateOf("2.5") }
    var loadText by rememberSaveable { mutableStateOf("85") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        initialPrefill["currentA"]?.takeIf { it.isNotBlank() }?.let { loadText = it }
    }

    val insulation = CableInsulation.entries.firstOrNull { it.name == insulName } ?: CableInsulation.XLPE_90
    val method = InstallMethod.entries.firstOrNull { it.name == methodName } ?: InstallMethod.TRAY_TOUCHING

    val res = remember(insulation, nominalText, ambientText, circuitsText, method, soilText, loadText) {
        BusbarTrayEngine.computeThermalDerating(
            insulation = insulation,
            nominalAmpacityA = nominalText.toDoubleOrNull() ?: 0.0,
            ambientTempC = ambientText.toDoubleOrNull() ?: 30.0,
            groupedCircuits = circuitsText.toIntOrNull() ?: 1,
            installMethod = method,
            soilThermalResistivityKmPerW = soilText.toDoubleOrNull() ?: 2.5,
            designLoadA = loadText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res, insulation, method) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Conductor" to "${insulation.label} • ${method.label}",
                    "Overall K_total" to BusbarTrayEngine.formatNum(res.combinedFactorK, 3),
                    "Derated Ampacity" to "${BusbarTrayEngine.formatNum(res.deratedAmpacityA, 1)} A (from $nominalText A)",
                    "Load Margin" to "${BusbarTrayEngine.formatNum(res.utilizationPct, 1)}% utilized"
                ),
                "I_derated = I_nom · K_t · K_g · K_method · K_soil"
            )
        }
    }

    BusbarPresetHeader("Derating Presets", "therm_save_preset_btn") {
        saveName = "${circuitsText}c ${insulation.name.take(4)} ${ambientText}C"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BusbarTrayEngine.thermalPresets.forEach { p ->
            AssistChip(
                onClick = {
                    insulName = p.insulation.name
                    nominalText = p.nominalAmpA.toInt().toString()
                    ambientText = p.ambientC.toInt().toString()
                    circuitsText = p.circuits.toString()
                    methodName = p.method.name
                    soilText = p.soilResistivity.toString()
                    loadText = p.designLoadA.toInt().toString()
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("therm_preset_${p.id}")
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            savedPresets.forEach { sp ->
                SavedPresetChipRow(
                    preset = sp,
                    onApply = {
                        val parts = sp.data.split("|")
                        if (parts.size >= 8) {
                            insulName = parts[1]
                            nominalText = parts[2]
                            ambientText = parts[3]
                            circuitsText = parts[4]
                            methodName = parts[5]
                            soilText = parts[6]
                            loadText = parts[7]
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CableInsulation.entries.forEach { ins ->
            FilterChip(selected = insulation == ins, onClick = { insulName = ins.name }, label = { Text(ins.label) })
        }
        InstallMethod.entries.forEach { m ->
            FilterChip(selected = method == m, onClick = { methodName = m.name }, label = { Text(m.label) })
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BusbarNumField(nominalText, { nominalText = it }, "Nominal (A)", Modifier.weight(1f).testTag("therm_nominal_input"))
        BusbarNumField(ambientText, { ambientText = it }, "Ambient (°C)", Modifier.weight(1f))
        BusbarNumField(circuitsText, { circuitsText = it }, "Circuits (N)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BusbarNumField(loadText, { loadText = it }, "Design Load (A)", Modifier.weight(1f).testTag("therm_load_input"))
        if (method == InstallMethod.BURIED_DUCT) {
            BusbarNumField(soilText, { soilText = it }, "Soil K·m/W", Modifier.weight(1f))
        }
    }

    if (res.isValid) {
        val accent = when {
            res.utilizationPct > 100.0 -> labColors.faultColor
            res.utilizationPct > 85.0 -> labColors.warningColor
            else -> labColors.currentFlow
        }
        val copyText = "Thermal Derating (${insulation.label}, ${method.label}): K_total=${BusbarTrayEngine.formatNum(res.combinedFactorK, 3)} (Kt=${BusbarTrayEngine.formatNum(res.tempFactorKt, 2)}, Kg=${BusbarTrayEngine.formatNum(res.groupingFactorKg, 2)}), Derated=${BusbarTrayEngine.formatNum(res.deratedAmpacityA, 1)}A vs Load=${loadText}A (${BusbarTrayEngine.formatNum(res.utilizationPct, 1)}%)"

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("therm_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DERATED CABLE AMPACITY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${BusbarTrayEngine.formatNum(res.deratedAmpacityA, 1)} A",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("therm_derated_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy thermal derating result", "copy_therm_btn")
                }

                BusbarRatioBar(
                    label = "Design Load vs Derated (${BusbarTrayEngine.formatNum(res.utilizationPct, 1)}%)",
                    fraction = (res.utilizationPct / 100.0).toFloat(),
                    barColor = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BusbarMetricTile("Temp Kt", BusbarTrayEngine.formatNum(res.tempFactorKt, 2), Modifier.weight(1f))
                    BusbarMetricTile("Group Kg", BusbarTrayEngine.formatNum(res.groupingFactorKg, 2), Modifier.weight(1f))
                    BusbarMetricTile("Total K", BusbarTrayEngine.formatNum(res.combinedFactorK, 3), Modifier.weight(1f))
                }
                if (res.warning.isNotBlank()) BusbarWarningBanner(res.warning, accent)

                FilledTonalButton(
                    onClick = {
                        onHandoffToLab(
                            "motor_vfd_cable_lab",
                            mapOf("tab" to "CABLE", "currentA" to loadText)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("handoff_therm_to_cable_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Check Cable Voltage Drop @ ${loadText} A", maxLines = 1)
                }
            }
        }
    } else {
        BusbarWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Thermal Derating Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${circuitsText}c Derate" }
                val summary = if (res.isValid) "${BusbarTrayEngine.formatNum(res.deratedAmpacityA, 0)} A • K=${BusbarTrayEngine.formatNum(res.combinedFactorK, 2)}" else clean
                onSavePreset(BUSBAR_LAB_KEY, clean, summary, "THERM|$insulName|$nominalText|$ambientText|$circuitsText|$methodName|$soilText|$loadText")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun BusbarPresetHeader(title: String, saveTag: String, onSave: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        IconButton(onClick = onSave, modifier = Modifier.minimumInteractiveComponentSize().testTag(saveTag)) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save custom preset", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun BusbarNumField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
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
private fun BusbarMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun BusbarRatioBar(label: String, fraction: Float, barColor: Color, trackColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
            drawRoundRect(color = trackColor, size = size, cornerRadius = CornerRadius(8f, 8f))
            val clamped = fraction.coerceIn(0.02f, 1f)
            drawRoundRect(
                color = barColor,
                topLeft = Offset.Zero,
                size = Size(size.width * clamped, size.height),
                cornerRadius = CornerRadius(8f, 8f)
            )
        }
    }
}

@Composable
private fun BusbarWarningBanner(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp).padding(top = 2.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
