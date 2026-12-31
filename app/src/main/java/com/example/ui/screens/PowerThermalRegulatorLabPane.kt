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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.Analog555LedOpAmpEngine
import com.example.domain.calculators.PowerThermalRegulatorEngine
import com.example.domain.calculators.PowerThermalRegulatorEngine.HeatsinkResult
import com.example.domain.calculators.PowerThermalRegulatorEngine.ThermalLabMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val THERMAL_LAB_KEY = "power_ldo_thermal_lab"

@Composable
fun PowerThermalRegulatorLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var modeName by rememberSaveable { mutableStateOf(ThermalLabMode.ZENER.name) }
    val mode = ThermalLabMode.entries.firstOrNull { it.name == modeName } ?: ThermalLabMode.ZENER
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == THERMAL_LAB_KEY } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("power_ldo_thermal_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThermalLabMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { modeName = m.name },
                    label = { Text(m.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("thermal_tab_${m.name.lowercase()}")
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
            when (mode) {
                ThermalLabMode.ZENER -> ZenerSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("ZENER|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                ThermalLabMode.LDO -> LdoSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("LDO|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                ThermalLabMode.HEATSINK -> HeatsinkSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("HS|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun ZenerSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var vInMinText by rememberSaveable { mutableStateOf("11") }
    var vInMaxText by rememberSaveable { mutableStateOf("13") }
    var vZText by rememberSaveable { mutableStateOf("5.1") }
    var iLoadMinText by rememberSaveable { mutableStateOf("5") }
    var iLoadMaxText by rememberSaveable { mutableStateOf("25") }
    var iZMinText by rememberSaveable { mutableStateOf("5") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(vInMinText, vInMaxText, vZText, iLoadMinText, iLoadMaxText, iZMinText) {
        PowerThermalRegulatorEngine.computeZener(
            vInMin = vInMinText.toDoubleOrNull() ?: 0.0,
            vInMax = vInMaxText.toDoubleOrNull() ?: 0.0,
            vZener = vZText.toDoubleOrNull() ?: 0.0,
            iLoadMinMa = iLoadMinText.toDoubleOrNull() ?: 0.0,
            iLoadMaxMa = iLoadMaxText.toDoubleOrNull() ?: 0.0,
            iZMinMa = iZMinText.toDoubleOrNull() ?: 5.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "Zener Shunt Regulator",
                    "Input / Vz" to "${vInMinText}–${vInMaxText} V → ${vZText} V",
                    "Rs (Max / E12 / E24)" to "${Analog555LedOpAmpEngine.formatOhm(res.rsMaxOhm)} / ${Analog555LedOpAmpEngine.formatOhm(res.recommendedE12Ohm)} / ${Analog555LedOpAmpEngine.formatOhm(res.recommendedE24Ohm)}",
                    "Iz Range" to "${PowerThermalRegulatorEngine.formatNum(res.iZMinActualMa)}–${PowerThermalRegulatorEngine.formatNum(res.iZMaxActualMa)} mA",
                    "Rs Power" to "${PowerThermalRegulatorEngine.formatPower(res.pRsMaxMw)} (≥${res.recommendedRsWattW} W)",
                    "Zener Power" to "${PowerThermalRegulatorEngine.formatPower(res.pZenerMaxMw)} (≥${res.recommendedZenerWattW} W)"
                ),
                "Rs ≤ (VinMin − Vz) / (ILoadMax + IzMin) | Pz = Vz · IzMax"
            )
        }
    }

    PresetHeaderRow("Worked Design Presets", "thermal_save_preset_btn", "Save custom Zener preset") {
        saveName = "Zener ${vInMaxText}V→${vZText}V"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PowerThermalRegulatorEngine.zenerPresets.forEach { p ->
            AssistChip(
                onClick = {
                    vInMinText = PowerThermalRegulatorEngine.formatNum(p.vInMin)
                    vInMaxText = PowerThermalRegulatorEngine.formatNum(p.vInMax)
                    vZText = PowerThermalRegulatorEngine.formatNum(p.vZener)
                    iLoadMinText = PowerThermalRegulatorEngine.formatNum(p.iLoadMinMa)
                    iLoadMaxText = PowerThermalRegulatorEngine.formatNum(p.iLoadMaxMa)
                    iZMinText = PowerThermalRegulatorEngine.formatNum(p.iZMinMa)
                },
                label = { Text(p.label) },
                modifier = Modifier.testTag("zener_preset_${p.id}")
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
                        if (parts.size >= 7) {
                            vInMinText = parts[1]
                            vInMaxText = parts[2]
                            vZText = parts[3]
                            iLoadMinText = parts[4]
                            iLoadMaxText = parts[5]
                            iZMinText = parts[6]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThermalNumField(vInMinText, { vInMinText = it }, "Vin Min (V)", Modifier.weight(1f).testTag("zener_vin_min_input"))
        ThermalNumField(vInMaxText, { vInMaxText = it }, "Vin Max (V)", Modifier.weight(1f).testTag("zener_vin_max_input"))
        ThermalNumField(vZText, { vZText = it }, "Vz (V)", Modifier.weight(1f).testTag("zener_vz_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThermalNumField(iLoadMinText, { iLoadMinText = it }, "IL Min (mA)", Modifier.weight(1f))
        ThermalNumField(iLoadMaxText, { iLoadMaxText = it }, "IL Max (mA)", Modifier.weight(1f))
        ThermalNumField(iZMinText, { iZMinText = it }, "Iz Min (mA)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("zener_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("RECOMMENDED E12 SERIES RESISTOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Analog555LedOpAmpEngine.formatOhm(res.recommendedE12Ohm),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.voltagePositive
                        )
                    }
                    CopyIconButton(
                        textToCopy = "Zener ${vInMinText}–${vInMaxText}V→${vZText}V: Rs=${Analog555LedOpAmpEngine.formatOhm(res.recommendedE12Ohm)} (E24 ${Analog555LedOpAmpEngine.formatOhm(res.recommendedE24Ohm)}), P_Rs=${PowerThermalRegulatorEngine.formatPower(res.pRsMaxMw)} (≥${res.recommendedRsWattW}W), P_Z=${PowerThermalRegulatorEngine.formatPower(res.pZenerMaxMw)} (≥${res.recommendedZenerWattW}W)",
                        contentDescription = "Copy Zener regulator summary",
                        testTag = "copy_zener_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Exact Rs Max", Analog555LedOpAmpEngine.formatOhm(res.rsMaxOhm))
                CopyableMonoRow("Nearest Safe E24", Analog555LedOpAmpEngine.formatOhm(res.recommendedE24Ohm))
                CopyableMonoRow("Zener Current (Iz)", "${PowerThermalRegulatorEngine.formatNum(res.iZMinActualMa)}–${PowerThermalRegulatorEngine.formatNum(res.iZMaxActualMa)} mA")
                CopyableMonoRow("Rs Power (Max)", "${PowerThermalRegulatorEngine.formatPower(res.pRsMaxMw)} (use ≥ ${res.recommendedRsWattW} W)")
                CopyableMonoRow("Zener Power (Max)", "${PowerThermalRegulatorEngine.formatPower(res.pZenerMaxMw)} (use ≥ ${res.recommendedZenerWattW} W)")
                CopyableMonoRow("Worst-Case Efficiency", "${PowerThermalRegulatorEngine.formatNum(res.efficiencyWorstPct)}%")
                if (res.warning.isNotBlank()) ThermalWarningBanner(res.warning)
            } else {
                ThermalWarningBanner(res.warning)
            }
        }
    }

    ThermalTipBanner("Always pick Rs ≤ Rs(max) so Iz stays above the knee current at minimum Vin and maximum load.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Zener Regulator Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = if (res.isValid) {
                        "${vInMaxText}V→${vZText}V • E12 ${Analog555LedOpAmpEngine.formatOhm(res.recommendedE12Ohm)}"
                    } else "${vInMaxText}V→${vZText}V"
                    onSavePreset(THERMAL_LAB_KEY, trimmed, summary, "ZENER|$vInMinText|$vInMaxText|$vZText|$iLoadMinText|$iLoadMaxText|$iZMinText")
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun LdoSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var vInText by rememberSaveable { mutableStateOf("5") }
    var vOutText by rememberSaveable { mutableStateOf("3.3") }
    var iLoadText by rememberSaveable { mutableStateOf("500") }
    var iQText by rememberSaveable { mutableStateOf("5") }
    var vDropText by rememberSaveable { mutableStateOf("1.1") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(vInText, vOutText, iLoadText, iQText, vDropText) {
        PowerThermalRegulatorEngine.computeLdo(
            vIn = vInText.toDoubleOrNull() ?: 0.0,
            vOut = vOutText.toDoubleOrNull() ?: 0.0,
            iLoadMa = iLoadText.toDoubleOrNull() ?: 0.0,
            iQuiescentMa = iQText.toDoubleOrNull() ?: 0.0,
            vDropout = vDropText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "LDO Linear Regulator",
                    "Rails" to "${vInText} V → ${vOutText} V @ ${iLoadText} mA",
                    "Headroom" to "${PowerThermalRegulatorEngine.formatNum(res.headroomV)} V (Vdo ${vDropText} V)",
                    "Total Heat Loss" to PowerThermalRegulatorEngine.formatPower(res.pTotalLossMw),
                    "Efficiency" to "${PowerThermalRegulatorEngine.formatNum(res.efficiencyPct)}%",
                    "LM317 R2 (R1=240Ω)" to Analog555LedOpAmpEngine.formatOhm(res.suggestedR2ForR1_240Ohm)
                ),
                "Pd = (Vin − Vout)·Iload + Vin·Iq | η = Pout / Pin"
            )
        }
    }

    PresetHeaderRow("Worked Design Presets", "thermal_save_preset_btn", "Save custom LDO preset") {
        saveName = "LDO ${vInText}V→${vOutText}V"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PowerThermalRegulatorEngine.ldoPresets.forEach { p ->
            AssistChip(
                onClick = {
                    vInText = PowerThermalRegulatorEngine.formatNum(p.vIn)
                    vOutText = PowerThermalRegulatorEngine.formatNum(p.vOut)
                    iLoadText = PowerThermalRegulatorEngine.formatNum(p.iLoadMa)
                    iQText = PowerThermalRegulatorEngine.formatNum(p.iQuiescentMa)
                    vDropText = PowerThermalRegulatorEngine.formatNum(p.vDropout)
                },
                label = { Text(p.label) },
                modifier = Modifier.testTag("ldo_preset_${p.id}")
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
                            vInText = parts[1]
                            vOutText = parts[2]
                            iLoadText = parts[3]
                            iQText = parts[4]
                            vDropText = parts[5]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThermalNumField(vInText, { vInText = it }, "Vin (V)", Modifier.weight(1f).testTag("ldo_vin_input"))
        ThermalNumField(vOutText, { vOutText = it }, "Vout (V)", Modifier.weight(1f).testTag("ldo_vout_input"))
        ThermalNumField(iLoadText, { iLoadText = it }, "Iload (mA)", Modifier.weight(1f).testTag("ldo_iload_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThermalNumField(iQText, { iQText = it }, "Iq (mA)", Modifier.weight(1f))
        ThermalNumField(vDropText, { vDropText = it }, "Vdropout (V)", Modifier.weight(1f))
    }

    val accentColor = when {
        !res.isValid || res.isInDropout || res.pTotalLossMw >= 2000.0 -> MaterialTheme.colorScheme.error
        res.pTotalLossMw >= 800.0 -> labColors.warningColor
        else -> labColors.logicHigh
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (res.isInDropout) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("ldo_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(
                            if (res.isInDropout) "POWER LOSS (DROPOUT FAULT)" else "TOTAL HEAT DISSIPATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (res.isInDropout) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            PowerThermalRegulatorEngine.formatPower(res.pTotalLossMw),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                    CopyIconButton(
                        textToCopy = "LDO ${vInText}V→${vOutText}V @ ${iLoadText}mA: Pd=${PowerThermalRegulatorEngine.formatPower(res.pTotalLossMw)}, η=${PowerThermalRegulatorEngine.formatNum(res.efficiencyPct)}%, Headroom=${PowerThermalRegulatorEngine.formatNum(res.headroomV)}V",
                        contentDescription = "Copy LDO summary",
                        testTag = "copy_ldo_result_btn"
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Efficiency (η)", "${PowerThermalRegulatorEngine.formatNum(res.efficiencyPct)}%")
                CopyableMonoRow("Voltage Headroom", "${PowerThermalRegulatorEngine.formatNum(res.headroomV)} V")
                CopyableMonoRow("Load Power (Pout)", PowerThermalRegulatorEngine.formatPower(res.pLoadMw))
                CopyableMonoRow("Quiescent Loss (Vin·Iq)", PowerThermalRegulatorEngine.formatPower(res.pQuiescentMw))
                CopyableMonoRow("Adj R2 (LM317, R1=240Ω)", Analog555LedOpAmpEngine.formatOhm(res.suggestedR2ForR1_240Ohm))
                if (res.warning.isNotBlank()) ThermalWarningBanner(res.warning)
            } else {
                ThermalWarningBanner(res.warning)
            }
        }
    }

    ThermalTipBanner("Plug the total heat dissipation (Pd) into the Heatsink Thermal tab to verify your package stays under TjMax.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save LDO Regulator Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = if (res.isValid) {
                        "${vInText}V→${vOutText}V @ ${iLoadText}mA • ${PowerThermalRegulatorEngine.formatPower(res.pTotalLossMw)}"
                    } else "${vInText}V→${vOutText}V"
                    onSavePreset(THERMAL_LAB_KEY, trimmed, summary, "LDO|$vInText|$vOutText|$iLoadText|$iQText|$vDropText")
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun HeatsinkSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var powerText by rememberSaveable { mutableStateOf("8") }
    var taText by rememberSaveable { mutableStateOf("40") }
    var tjMaxText by rememberSaveable { mutableStateOf("150") }
    var rthJcText by rememberSaveable { mutableStateOf("2.5") }
    var rthCsText by rememberSaveable { mutableStateOf("0.5") }
    var rthSaText by rememberSaveable { mutableStateOf("4") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(powerText, taText, tjMaxText, rthJcText, rthCsText, rthSaText) {
        PowerThermalRegulatorEngine.computeHeatsink(
            powerW = powerText.toDoubleOrNull() ?: 0.0,
            ambientC = taText.toDoubleOrNull() ?: 25.0,
            tjMaxC = tjMaxText.toDoubleOrNull() ?: 125.0,
            rthJc = rthJcText.toDoubleOrNull() ?: 0.0,
            rthCs = rthCsText.toDoubleOrNull() ?: 0.0,
            rthSa = rthSaText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "Heatsink Thermal Stack",
                    "Dissipation / Ambient" to "${powerText} W @ ${taText} °C",
                    "Junction Temp (Tj)" to "${PowerThermalRegulatorEngine.formatNum(res.tjC)} °C (Max ${tjMaxText} °C)",
                    "Case / Sink (Tc / Ts)" to "${PowerThermalRegulatorEngine.formatNum(res.tcC)} °C / ${PowerThermalRegulatorEngine.formatNum(res.tsC)} °C",
                    "Total RθJA" to "${PowerThermalRegulatorEngine.formatNum(res.totalRth)} °C/W",
                    "Max Allowed RθSA" to "${PowerThermalRegulatorEngine.formatNum(res.requiredRthSaMax)} °C/W"
                ),
                "Tj = Ta + Pd · (RθJC + RθCS + RθSA)"
            )
        }
    }

    PresetHeaderRow("Worked Design Presets", "thermal_save_preset_btn", "Save custom thermal preset") {
        saveName = "Thermal ${powerText}W (${rthSaText}°C/W)"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PowerThermalRegulatorEngine.heatsinkPresets.forEach { p ->
            AssistChip(
                onClick = {
                    powerText = PowerThermalRegulatorEngine.formatNum(p.powerW)
                    taText = PowerThermalRegulatorEngine.formatNum(p.ambientC)
                    tjMaxText = PowerThermalRegulatorEngine.formatNum(p.tjMaxC)
                    rthJcText = PowerThermalRegulatorEngine.formatNum(p.rthJc)
                    rthCsText = PowerThermalRegulatorEngine.formatNum(p.rthCs)
                    rthSaText = PowerThermalRegulatorEngine.formatNum(p.rthSa)
                },
                label = { Text(p.label) },
                modifier = Modifier.testTag("hs_preset_${p.id}")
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
                        if (parts.size >= 7) {
                            powerText = parts[1]
                            taText = parts[2]
                            tjMaxText = parts[3]
                            rthJcText = parts[4]
                            rthCsText = parts[5]
                            rthSaText = parts[6]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThermalNumField(powerText, { powerText = it }, "Pd (W)", Modifier.weight(1f).testTag("hs_power_input"))
        ThermalNumField(taText, { taText = it }, "Ta (°C)", Modifier.weight(1f).testTag("hs_ta_input"))
        ThermalNumField(tjMaxText, { tjMaxText = it }, "TjMax (°C)", Modifier.weight(1f).testTag("hs_tjmax_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThermalNumField(rthJcText, { rthJcText = it }, "RθJC (°C/W)", Modifier.weight(1f))
        ThermalNumField(rthCsText, { rthCsText = it }, "RθCS (°C/W)", Modifier.weight(1f))
        ThermalNumField(rthSaText, { rthSaText = it }, "RθSA (°C/W)", Modifier.weight(1f))
    }

    val statusColor = when {
        !res.isValid || res.isOverTemp -> MaterialTheme.colorScheme.error
        res.isWarm -> labColors.warningColor
        else -> labColors.logicHigh
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (res.isOverTemp) 1.5.dp else 1.dp, if (res.isOverTemp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("heatsink_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(
                            if (res.isOverTemp) "JUNCTION TEMP (OVER-TEMP!)" else "JUNCTION TEMP (Tj)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (res.isOverTemp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${PowerThermalRegulatorEngine.formatNum(res.tjC)} °C",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                    CopyIconButton(
                        textToCopy = "Thermal: Pd=${powerText}W, Ta=${taText}°C → Tj=${PowerThermalRegulatorEngine.formatNum(res.tjC)}°C (Tc=${PowerThermalRegulatorEngine.formatNum(res.tcC)}°C, Ts=${PowerThermalRegulatorEngine.formatNum(res.tsC)}°C), Req RθSA≤${PowerThermalRegulatorEngine.formatNum(res.requiredRthSaMax)}°C/W",
                        contentDescription = "Copy heatsink thermal summary",
                        testTag = "copy_heatsink_result_btn"
                    )
                }

                ThermalStackBar(result = res, statusColor = statusColor, sinkColor = labColors.voltagePositive, caseColor = labColors.warningColor)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Case Temp (Tc)", "${PowerThermalRegulatorEngine.formatNum(res.tcC)} °C")
                CopyableMonoRow("Heatsink Temp (Ts)", "${PowerThermalRegulatorEngine.formatNum(res.tsC)} °C")
                CopyableMonoRow("Max Allowed RθSA", if (res.requiredRthSaMax >= 0.0) "${PowerThermalRegulatorEngine.formatNum(res.requiredRthSaMax)} °C/W" else "Impossible (< 0)")
                CopyableMonoRow("Thermal Margin", "${PowerThermalRegulatorEngine.formatNum(res.thermalMarginC)} °C")
                CopyableMonoRow("Total RθJA", "${PowerThermalRegulatorEngine.formatNum(res.totalRth)} °C/W")
                if (res.warning.isNotBlank()) ThermalWarningBanner(res.warning)
            } else {
                ThermalWarningBanner(res.warning)
            }
        }
    }

    ThermalTipBanner("Silicone pads run 0.8–1.5 °C/W (RθCS); thin thermal paste with mica/aluminum oxide runs 0.3–0.6 °C/W. Aim for ≥ 20 °C margin.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Thermal Stack Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = if (res.isValid) {
                        "${powerText}W @ ${taText}°C → Tj ${PowerThermalRegulatorEngine.formatNum(res.tjC)}°C"
                    } else "${powerText}W • RθSA ${rthSaText}"
                    onSavePreset(THERMAL_LAB_KEY, trimmed, summary, "HS|$powerText|$taText|$tjMaxText|$rthJcText|$rthCsText|$rthSaText")
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun ThermalStackBar(
    result: HeatsinkResult,
    statusColor: Color,
    sinkColor: Color,
    caseColor: Color
) {
    val maxScale = maxOf(result.tjMaxC, result.tjC, 100.0) * 1.05
    val bgColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val limitColor = MaterialTheme.colorScheme.error

    Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
        val w = size.width
        val h = size.height
        val barH = 14.dp.toPx()
        val top = (h - barH) / 2f

        drawRoundRect(bgColor, Offset(0f, top), Size(w, barH), CornerRadius(7f, 7f))

        fun frac(temp: Double): Float = (temp / maxScale).toFloat().coerceIn(0f, 1f)
        val tjW = w * frac(result.tjC)
        val tcW = w * frac(result.tcC)
        val tsW = w * frac(result.tsC)

        drawRoundRect(statusColor, Offset(0f, top), Size(tjW, barH), CornerRadius(7f, 7f))
        drawRoundRect(caseColor, Offset(0f, top), Size(tcW, barH), CornerRadius(7f, 7f))
        drawRoundRect(sinkColor, Offset(0f, top), Size(tsW, barH), CornerRadius(7f, 7f))

        val maxLineX = w * frac(result.tjMaxC)
        drawLine(limitColor, Offset(maxLineX, 0f), Offset(maxLineX, h), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun PresetHeaderRow(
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
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(
            onClick = onSaveClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag(saveTag)
        ) {
            Icon(
                Icons.Default.BookmarkAdd,
                contentDescription = saveDescription,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ThermalNumField(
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
private fun ThermalTipBanner(text: String) {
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
private fun ThermalWarningBanner(text: String) {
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
