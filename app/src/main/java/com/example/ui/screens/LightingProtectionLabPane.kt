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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.LightingProtectionEngine
import com.example.domain.calculators.LightingProtectionEngine.DownstreamBreakerType
import com.example.domain.calculators.LightingProtectionEngine.LightingProtTab
import com.example.domain.calculators.LightingProtectionEngine.UpstreamBreakerType
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.log10

private const val LIGHTING_PROT_LAB_KEY = "lighting_protection_lab"

@Composable
fun LightingProtectionLabPane(
    currency: AppCurrency = AppCurrency.USD,
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(LightingProtTab.LUMEN_LAYOUT.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && LightingProtTab.entries.any { it.name == hint }) {
            tabName = hint
        }
    }
    val activeTab = LightingProtTab.entries.firstOrNull { it.name == tabName } ?: LightingProtTab.LUMEN_LAYOUT
    val labPresets = savedPresets.filter { it.labKey == LIGHTING_PROT_LAB_KEY }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("lighting_protection_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LightingProtTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("lighting_tab_${tab.name.lowercase()}")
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
                LightingProtTab.LUMEN_LAYOUT -> LumenLayoutSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("LUMEN|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                LightingProtTab.LED_DRIVER -> LedDriverSubPane(
                    currency = currency,
                    savedPresets = labPresets.filter { it.data.startsWith("LEDD|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                LightingProtTab.BREAKER_TCC -> BreakerTccSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("TCC|") },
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
private fun LumenLayoutSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var lenText by rememberSaveable { mutableStateOf("12") }
    var widText by rememberSaveable { mutableStateOf("8") }
    var mountText by rememberSaveable { mutableStateOf("3.0") }
    var workText by rememberSaveable { mutableStateOf("0.8") }
    var luxText by rememberSaveable { mutableStateOf("400") }
    var lumensText by rememberSaveable { mutableStateOf("4200") }
    var wattsText by rememberSaveable { mutableStateOf("34") }
    var ufText by rememberSaveable { mutableStateOf("0.68") }
    var mfText by rememberSaveable { mutableStateOf("0.80") }
    var threePhase by rememberSaveable { mutableStateOf(true) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(lenText, widText, mountText, workText, luxText, lumensText, wattsText, ufText, mfText, threePhase) {
        LightingProtectionEngine.computeLumenLayout(
            lengthM = lenText.toDoubleOrNull() ?: 0.0,
            widthM = widText.toDoubleOrNull() ?: 0.0,
            mountHeightM = mountText.toDoubleOrNull() ?: 0.0,
            workplaneM = workText.toDoubleOrNull() ?: 0.0,
            targetLux = luxText.toDoubleOrNull() ?: 0.0,
            fixtureLumens = lumensText.toDoubleOrNull() ?: 0.0,
            fixtureWattW = wattsText.toDoubleOrNull() ?: 0.0,
            uf = ufText.toDoubleOrNull() ?: 0.0,
            mf = mfText.toDoubleOrNull() ?: 0.0,
            threePhaseSupply = threePhase
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Room & Index" to "${LightingProtectionEngine.formatNum(res.areaM2, 0)} m² • K = ${LightingProtectionEngine.formatNum(res.roomIndexK, 2)}",
                    "Fixture Grid" to "${res.count} luminaires (${res.gridCols} × ${res.gridRows})",
                    "Illuminance & LPD" to "${res.achievedLux.toInt()} lx • ${LightingProtectionEngine.formatNum(res.lpdWPerM2, 1)} W/m²",
                    "Lighting Load" to "${LightingProtectionEngine.formatNum(res.totalLoadKw, 2)} kW (${LightingProtectionEngine.formatNum(res.phaseCurrentA, 1)} A)"
                ),
                "N = (E · L · W) / (Φ · UF · MF)"
            )
        }
    }

    LightingPresetHeader("Room Presets", "lumen_save_preset_btn") {
        saveName = "${lenText}x${widText}m ${luxText}lx"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LightingProtectionEngine.lumenPresets.forEach { p ->
            AssistChip(
                onClick = {
                    lenText = p.lengthM.toInt().toString()
                    widText = p.widthM.toInt().toString()
                    mountText = p.mountHeightM.toString()
                    workText = p.workplaneM.toString()
                    luxText = p.targetLux.toInt().toString()
                    lumensText = p.fixtureLumens.toInt().toString()
                    wattsText = p.fixtureWattW.toInt().toString()
                    ufText = p.uf.toString()
                    mfText = p.mf.toString()
                    threePhase = p.threePhase
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("lumen_preset_${p.id}")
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
                        if (parts.size >= 11) {
                            lenText = parts[1]; widText = parts[2]; mountText = parts[3]
                            workText = parts[4]; luxText = parts[5]; lumensText = parts[6]
                            wattsText = parts[7]; ufText = parts[8]; mfText = parts[9]
                            threePhase = parts[10].toBooleanStrictOrNull() ?: true
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LightingNumField(lenText, { lenText = it }, "Length (m)", Modifier.weight(1f).testTag("lumen_length_input"))
        LightingNumField(widText, { widText = it }, "Width (m)", Modifier.weight(1f).testTag("lumen_width_input"))
        LightingNumField(mountText, { mountText = it }, "Mount H (m)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LightingNumField(luxText, { luxText = it }, "Target (lx)", Modifier.weight(1f).testTag("lumen_target_input"))
        LightingNumField(lumensText, { lumensText = it }, "Fixture (lm)", Modifier.weight(1f))
        LightingNumField(wattsText, { wattsText = it }, "Fixture (W)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        LightingNumField(ufText, { ufText = it }, "UF", Modifier.weight(1f))
        LightingNumField(mfText, { mfText = it }, "MF", Modifier.weight(1f))
        FilterChip(
            selected = threePhase,
            onClick = { threePhase = !threePhase },
            label = { Text(if (threePhase) "3φ 400V" else "1φ 230V", maxLines = 1) },
            modifier = Modifier.testTag("lumen_phase_toggle")
        )
    }

    if (res.isValid) {
        val accent = if (res.warning.isNotBlank()) labColors.warningColor else labColors.voltagePositive
        val copyText = "Lumen Layout ${lenText}x${widText}m: ${res.count} fixtures (${res.gridCols}x${res.gridRows}), ${res.achievedLux.toInt()} lx, LPD=${LightingProtectionEngine.formatNum(res.lpdWPerM2, 1)} W/m², Load=${LightingProtectionEngine.formatNum(res.totalLoadKw, 2)} kW (${LightingProtectionEngine.formatNum(res.phaseCurrentA, 1)} A)"
        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("lumen_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("RECOMMENDED LUMINAIRES (${res.gridCols} × ${res.gridRows} GRID)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${res.count} Fixtures • ${res.achievedLux.toInt()} lx",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("lumen_count_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy lumen layout result", "copy_lumen_btn")
                }

                // Mini Room Luminaire Grid Canvas
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().height(92.dp)
                ) {
                    val dotColor = labColors.warningColor
                    val gridBorder = MaterialTheme.colorScheme.outline
                    Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                        drawRoundRect(
                            color = gridBorder.copy(alpha = 0.35f),
                            style = Stroke(width = 1.5f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        val cols = res.gridCols.coerceAtMost(12)
                        val rows = res.gridRows.coerceAtMost(8)
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val cx = size.width * ((c + 0.5f) / cols)
                                val cy = size.height * ((r + 0.5f) / rows)
                                drawCircle(color = dotColor.copy(alpha = 0.25f), radius = 12f, center = Offset(cx, cy))
                                drawCircle(color = dotColor, radius = 5f, center = Offset(cx, cy))
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LightingMetricTile("Room Index K", LightingProtectionEngine.formatNum(res.roomIndexK, 2), Modifier.weight(1f))
                    LightingMetricTile("LPD", "${LightingProtectionEngine.formatNum(res.lpdWPerM2, 1)} W/m²", Modifier.weight(1f))
                    LightingMetricTile("Est. UGR", LightingProtectionEngine.formatNum(res.estimatedUgr, 1), Modifier.weight(1f))
                }
                CopyableMonoRow("Load & Supply", "${LightingProtectionEngine.formatNum(res.totalLoadKw, 2)} kW • ${LightingProtectionEngine.formatNum(res.phaseCurrentA, 1)} A • SHR=${LightingProtectionEngine.formatNum(res.shrRatio, 2)}")
                if (res.warning.isNotBlank()) LightingWarningBanner(res.warning, accent)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            onHandoffToLab(
                                "three_phase_unbalance_lab",
                                mapOf(
                                    "tab" to "PHASOR_NEUTRAL",
                                    "phaseKw" to LightingProtectionEngine.formatNum(res.totalLoadKw / 3.0, 2)
                                )
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("handoff_lumen_to_unbal_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("3φ Neutral", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            onHandoffToLab(
                                "motor_vfd_cable_lab",
                                mapOf("tab" to "CABLE", "currentA" to LightingProtectionEngine.formatNum(res.phaseCurrentA, 1))
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("handoff_lumen_to_cable_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cable Size", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    } else {
        LightingWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Lumen Layout Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${lenText}x${widText}m" }
                val summary = if (res.isValid) "${res.count} fixtures • ${res.achievedLux.toInt()} lx" else clean
                onSavePreset(LIGHTING_PROT_LAB_KEY, clean, summary, "LUMEN|$lenText|$widText|$mountText|$workText|$luxText|$lumensText|$wattsText|$ufText|$mfText|$threePhase")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun LedDriverSubPane(
    currency: AppCurrency,
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var vfText by rememberSaveable { mutableStateOf("3.1") }
    var ifText by rememberSaveable { mutableStateOf("350") }
    var nsText by rememberSaveable { mutableStateOf("12") }
    var npText by rememberSaveable { mutableStateOf("3") }
    var effText by rememberSaveable { mutableStateOf("90") }
    var mainsText by rememberSaveable { mutableStateOf("230") }
    var hoursText by rememberSaveable { mutableStateOf("10") }
    var legacyWText by rememberSaveable { mutableStateOf("72") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(vfText, ifText, nsText, npText, effText, mainsText, hoursText, legacyWText, currency) {
        LightingProtectionEngine.computeLedDriver(
            vfPerLed = vfText.toDoubleOrNull() ?: 0.0,
            ifPerStringMa = ifText.toDoubleOrNull() ?: 0.0,
            seriesCount = nsText.toIntOrNull() ?: 0,
            parallelStrings = npText.toIntOrNull() ?: 0,
            efficiencyPct = effText.toDoubleOrNull() ?: 0.0,
            mainsV = mainsText.toDoubleOrNull() ?: 0.0,
            hoursPerDay = hoursText.toDoubleOrNull() ?: 0.0,
            tariffPerKwh = currency.defaultTariffPerKwh,
            legacyFixtureW = legacyWText.toDoubleOrNull() ?: 0.0,
            fixtureCost = 28.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "LED Array" to "${nsText}S × ${npText}P (${LightingProtectionEngine.formatNum(res.complianceV, 1)} V @ ${res.outputCurrentMa.toInt()} mA)",
                    "Driver Input" to "${LightingProtectionEngine.formatNum(res.acInputPowerW, 1)} W AC (${LightingProtectionEngine.formatNum(res.mainsCurrentA, 2)} A)",
                    "Annual Energy" to "${LightingProtectionEngine.formatNum(res.annualKwh, 1)} kWh/yr",
                    "Annual Savings" to "${currency.formatCompact(res.annualSavingsCost)}/yr vs ${legacyWText}W"
                ),
                "V_comp = Ns·Vf | I_out = Np·If | P_ac = (V_comp·I_out)/η"
            )
        }
    }

    LightingPresetHeader("Driver Presets", "ledd_save_preset_btn") {
        saveName = "${nsText}S${npText}P ${ifText}mA"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LightingProtectionEngine.ledDriverPresets.forEach { p ->
            AssistChip(
                onClick = {
                    vfText = p.vfPerLed.toString()
                    ifText = p.ifPerStringMa.toInt().toString()
                    nsText = p.seriesCount.toString()
                    npText = p.parallelStrings.toString()
                    effText = p.efficiencyPct.toInt().toString()
                    mainsText = p.mainsV.toInt().toString()
                    hoursText = p.hoursPerDay.toInt().toString()
                    legacyWText = p.legacyWatts.toInt().toString()
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("ledd_preset_${p.id}")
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
                        if (parts.size >= 9) {
                            vfText = parts[1]; ifText = parts[2]; nsText = parts[3]; npText = parts[4]
                            effText = parts[5]; mainsText = parts[6]; hoursText = parts[7]; legacyWText = parts[8]
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LightingNumField(vfText, { vfText = it }, "Vf / LED (V)", Modifier.weight(1f))
        LightingNumField(ifText, { ifText = it }, "If (mA)", Modifier.weight(1f).testTag("ledd_if_input"))
        LightingNumField(nsText, { nsText = it }, "Series (Ns)", Modifier.weight(1f).testTag("ledd_ns_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LightingNumField(npText, { npText = it }, "Parallel (Np)", Modifier.weight(1f))
        LightingNumField(effText, { effText = it }, "Driver η (%)", Modifier.weight(1f))
        LightingNumField(hoursText, { hoursText = it }, "Burn hrs/day", Modifier.weight(1f))
    }

    if (res.isValid) {
        val accent = labColors.logicHigh
        val copyText = "CC LED Driver ${nsText}S${npText}P: ${LightingProtectionEngine.formatNum(res.complianceV, 1)}V (max ${LightingProtectionEngine.formatNum(res.driverMaxV, 0)}V) @ ${res.outputCurrentMa.toInt()} mA, Pin=${LightingProtectionEngine.formatNum(res.acInputPowerW, 1)} W, ${LightingProtectionEngine.formatNum(res.annualKwh, 1)} kWh/yr"
        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("ledd_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DRIVER COMPLIANCE & CONSTANT CURRENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${LightingProtectionEngine.formatNum(res.complianceV, 1)} V @ ${res.outputCurrentMa.toInt()} mA",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("ledd_output_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy LED driver result", "copy_ledd_btn")
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LightingMetricTile("DC / AC Power", "${LightingProtectionEngine.formatNum(res.dcPowerW, 1)} / ${LightingProtectionEngine.formatNum(res.acInputPowerW, 1)} W", Modifier.weight(1f))
                    LightingMetricTile("Driver Max V", "${LightingProtectionEngine.formatNum(res.driverMaxV, 0)} V", Modifier.weight(1f))
                    LightingMetricTile("Energy/yr", "${LightingProtectionEngine.formatNum(res.annualKwh, 0)} kWh", Modifier.weight(1f))
                }
                CopyableMonoRow("Retrofit vs ${legacyWText}W", "Saves ${currency.formatCompact(res.annualSavingsCost)}/yr • AC Cost ${currency.formatCompact(res.annualCost)}/yr")
                if (res.warning.isNotBlank()) LightingWarningBanner(res.warning, labColors.warningColor)
            }
        }
    } else {
        LightingWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save LED Driver Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${nsText}S${npText}P" }
                val summary = if (res.isValid) "${LightingProtectionEngine.formatNum(res.acInputPowerW, 0)} W • ${res.outputCurrentMa.toInt()} mA" else clean
                onSavePreset(LIGHTING_PROT_LAB_KEY, clean, summary, "LEDD|$vfText|$ifText|$nsText|$npText|$effText|$mainsText|$hoursText|$legacyWText")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun BreakerTccSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var upTypeName by rememberSaveable { mutableStateOf(UpstreamBreakerType.MCCB_ADJ.name) }
    var upIrText by rememberSaveable { mutableStateOf("400") }
    var upIiText by rememberSaveable { mutableStateOf("10") }
    var upTsdText by rememberSaveable { mutableStateOf("120") }
    var dnTypeName by rememberSaveable { mutableStateOf(DownstreamBreakerType.MCB_C.name) }
    var dnInText by rememberSaveable { mutableStateOf("32") }
    var faultKaText by rememberSaveable { mutableStateOf("6.0") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        initialPrefill["faultKa"]?.takeIf { it.isNotBlank() }?.let { faultKaText = it }
    }

    val upType = UpstreamBreakerType.entries.firstOrNull { it.name == upTypeName } ?: UpstreamBreakerType.MCCB_ADJ
    val dnType = DownstreamBreakerType.entries.firstOrNull { it.name == dnTypeName } ?: DownstreamBreakerType.MCB_C

    val res = remember(upType, upIrText, upIiText, upTsdText, dnType, dnInText, faultKaText) {
        LightingProtectionEngine.computeBreakerTcc(
            upType = upType,
            upIrA = upIrText.toDoubleOrNull() ?: 0.0,
            upIiMult = upIiText.toDoubleOrNull() ?: 0.0,
            upTsdMs = upTsdText.toDoubleOrNull() ?: 0.0,
            dnType = dnType,
            dnInA = dnInText.toDoubleOrNull() ?: 0.0,
            faultKa = faultKaText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res, upType, dnType) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Coordination" to "${upType.label} (${upIrText}A) -> ${dnType.label} (${dnInText}A)",
                    "Selectivity" to res.selectivityStatus,
                    "Trip @ ${faultKaText}kA" to "Up ${res.upstreamTripAtIscMs.toInt()} ms vs Dn ${res.downstreamTripAtIscMs.toInt()} ms",
                    "Margin Δt" to "${res.marginMs.toInt()} ms (Limit ${LightingProtectionEngine.formatNum(res.selectivityLimitKa, 1)} kA)"
                ),
                "t_up(Isc) - t_dn(Isc) ≥ 40 ms | I_limit > I_sc_max"
            )
        }
    }

    LightingPresetHeader("TCC Presets", "tcc_save_preset_btn") {
        saveName = "${upIrText}A to ${dnInText}A"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LightingProtectionEngine.tccPresets.forEach { p ->
            AssistChip(
                onClick = {
                    upTypeName = p.upType.name
                    upIrText = p.upIrA.toInt().toString()
                    upIiText = p.upIiMult.toInt().toString()
                    upTsdText = p.upTsdMs.toInt().toString()
                    dnTypeName = p.dnType.name
                    dnInText = p.dnInA.toInt().toString()
                    faultKaText = p.faultKa.toString()
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("tcc_preset_${p.id}")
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
                            upTypeName = parts[1]; upIrText = parts[2]; upIiText = parts[3]
                            upTsdText = parts[4]; dnTypeName = parts[5]; dnInText = parts[6]; faultKaText = parts[7]
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        UpstreamBreakerType.entries.forEach { t ->
            FilterChip(selected = upType == t, onClick = { upTypeName = t.name }, label = { Text("Up: ${t.label}") })
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DownstreamBreakerType.entries.forEach { t ->
            FilterChip(selected = dnType == t, onClick = { dnTypeName = t.name }, label = { Text("Dn: ${t.label}") })
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LightingNumField(upIrText, { upIrText = it }, "Up Ir (A)", Modifier.weight(1f).testTag("tcc_up_ir_input"))
        LightingNumField(upIiText, { upIiText = it }, "Up Ii (×Ir)", Modifier.weight(1f))
        LightingNumField(upTsdText, { upTsdText = it }, "Up tsd (ms)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LightingNumField(dnInText, { dnInText = it }, "Dn In (A)", Modifier.weight(1f).testTag("tcc_dn_in_input"))
        LightingNumField(faultKaText, { faultKaText = it }, "Fault Isc (kA)", Modifier.weight(1f).testTag("tcc_fault_ka_input"))
    }

    if (res.isValid) {
        val accent = when {
            res.isSelective -> labColors.voltagePositive
            res.selectivityStatus.startsWith("PARTIAL") -> labColors.warningColor
            else -> labColors.faultColor
        }
        val copyText = "Breaker Selectivity ${upType.label} (${upIrText}A, tsd=${upTsdText}ms) -> ${dnType.label} (${dnInText}A) @ ${faultKaText}kA: ${res.selectivityStatus}, Up=${res.upstreamTripAtIscMs.toInt()}ms, Dn=${res.downstreamTripAtIscMs.toInt()}ms, Margin=${res.marginMs.toInt()}ms"
        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("tcc_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("COORDINATION STATUS @ ${faultKaText} kA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            res.selectivityStatus,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("tcc_status_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy TCC coordination result", "copy_tcc_btn")
                }

                // Log-Log Time-Current Characteristic (TCC) Canvas Plot
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                ) {
                    val upColor = labColors.warningColor
                    val dnColor = labColors.voltagePositive
                    val faultColor = labColors.faultColor
                    val gridColor = MaterialTheme.colorScheme.outlineVariant
                    Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                        val allI = (res.upstreamCurve + res.downstreamCurve).map { it.first }
                        val minLogI = log10((allI.minOrNull() ?: 10.0).coerceAtLeast(1.0))
                        val maxLogI = log10((allI.maxOrNull() ?: 10000.0).coerceAtLeast(10.0))
                        val minLogT = -2.2 // ~6 ms
                        val maxLogT = 3.2  // ~1500 s

                        fun mapPt(iA: Double, tS: Double): Offset {
                            val xN = ((log10(iA.coerceAtLeast(1.0)) - minLogI) / (maxLogI - minLogI).coerceAtLeast(0.1)).toFloat()
                            val yN = ((log10(tS.coerceIn(0.006, 1600.0)) - minLogT) / (maxLogT - minLogT)).toFloat()
                            return Offset(
                                x = xN.coerceIn(0f, 1f) * size.width,
                                y = (1f - yN.coerceIn(0f, 1f)) * size.height
                            )
                        }

                        // Subtle log grid lines
                        listOf(0.25f, 0.5f, 0.75f).forEach { f ->
                            drawLine(gridColor, Offset(size.width * f, 0f), Offset(size.width * f, size.height), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, size.height * f), Offset(size.width, size.height * f), strokeWidth = 1f)
                        }

                        val iscA = (faultKaText.toDoubleOrNull() ?: 6.0) * 1000.0
                        val fx = mapPt(iscA, 1.0).x
                        drawLine(
                            color = faultColor.copy(alpha = 0.7f),
                            start = Offset(fx, 0f),
                            end = Offset(fx, size.height),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )

                        fun drawCurve(pts: List<Pair<Double, Double>>, color: Color) {
                            if (pts.size < 2) return
                            val path = Path()
                            pts.forEachIndexed { idx, (iA, tS) ->
                                val o = mapPt(iA, tS)
                                if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                            }
                            drawPath(path = path, color = color, style = Stroke(width = 3.5f))
                        }
                        drawCurve(res.downstreamCurve, dnColor)
                        drawCurve(res.upstreamCurve, upColor)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LightingMetricTile("Downstream", "${res.downstreamTripAtIscMs.toInt()} ms", Modifier.weight(1f))
                    LightingMetricTile("Upstream", "${res.upstreamTripAtIscMs.toInt()} ms", Modifier.weight(1f))
                    LightingMetricTile("Margin Δt", "${res.marginMs.toInt()} ms", Modifier.weight(1f))
                }
                CopyableMonoRow("Curve Legend", "Green = Downstream • Amber = Upstream • Dashed Red = Isc (${faultKaText} kA)")
                if (res.warning.isNotBlank()) LightingWarningBanner(res.warning, accent)

                FilledTonalButton(
                    onClick = {
                        onHandoffToLab("earthing_fault_lightning_lab", mapOf("tab" to "FAULT"))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("handoff_tcc_to_fault_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify Transformer Isc (kA) in Fault Lab", maxLines = 1)
                }
            }
        }
    } else {
        LightingWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save TCC Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${upIrText}A/${dnInText}A" }
                val summary = if (res.isValid) "${res.selectivityStatus} • Δt=${res.marginMs.toInt()}ms" else clean
                onSavePreset(LIGHTING_PROT_LAB_KEY, clean, summary, "TCC|$upTypeName|$upIrText|$upIiText|$upTsdText|$dnTypeName|$dnInText|$faultKaText")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun LightingPresetHeader(title: String, saveTag: String, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onSave, modifier = Modifier.minimumInteractiveComponentSize().testTag(saveTag)) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save preset")
        }
    }
}

@Composable
private fun LightingNumField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> if (next.length <= 12 && next.all { it.isDigit() || it == '.' || it == '-' }) onValueChange(next) },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun LightingMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LightingWarningBanner(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
