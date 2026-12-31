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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.BuckBoostBatteryEngine
import com.example.domain.calculators.BuckBoostBatteryEngine.PowerConvTab
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val CONV_LAB_KEY = "buck_boost_battery_lab"

@Composable
fun BuckBoostBatteryLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(PowerConvTab.BUCK.name) }
    val activeTab = PowerConvTab.entries.firstOrNull { it.name == tabName } ?: PowerConvTab.BUCK
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == CONV_LAB_KEY } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("buck_boost_battery_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PowerConvTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("conv_tab_${tab.name.lowercase()}")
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
                PowerConvTab.BUCK -> ConverterSubPane(
                    isBuck = true,
                    savedPresets = labPresets.filter { it.data.startsWith("BUCK|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                PowerConvTab.BOOST -> ConverterSubPane(
                    isBuck = false,
                    savedPresets = labPresets.filter { it.data.startsWith("BOOST|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
                PowerConvTab.BATTERY -> BatteryRuntimeSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("BAT|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun ConverterSubPane(
    isBuck: Boolean,
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    val prefix = if (isBuck) "BUCK" else "BOOST"
    val tagPrefix = if (isBuck) "buck" else "boost"

    var vInText by rememberSaveable(isBuck) { mutableStateOf(if (isBuck) "12" else "3.7") }
    var vOutText by rememberSaveable(isBuck) { mutableStateOf(if (isBuck) "5" else "5") }
    var iOutText by rememberSaveable(isBuck) { mutableStateOf(if (isBuck) "2" else "1") }
    var freqText by rememberSaveable(isBuck) { mutableStateOf(if (isBuck) "500" else "600") }
    var ripplePctText by rememberSaveable(isBuck) { mutableStateOf("30") }
    var vRippleMvText by rememberSaveable(isBuck) { mutableStateOf("50") }
    var effText by rememberSaveable(isBuck) { mutableStateOf(if (isBuck) "90" else "88") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(isBuck, vInText, vOutText, iOutText, freqText, ripplePctText, vRippleMvText, effText) {
        val vIn = vInText.toDoubleOrNull() ?: 0.0
        val vOut = vOutText.toDoubleOrNull() ?: 0.0
        val iOut = iOutText.toDoubleOrNull() ?: 0.0
        val freq = freqText.toDoubleOrNull() ?: 0.0
        val rPct = ripplePctText.toDoubleOrNull() ?: 30.0
        val rMv = vRippleMvText.toDoubleOrNull() ?: 50.0
        val eff = effText.toDoubleOrNull() ?: if (isBuck) 90.0 else 88.0
        if (isBuck) BuckBoostBatteryEngine.computeBuck(vIn, vOut, iOut, freq, rPct, rMv, eff)
        else BuckBoostBatteryEngine.computeBoost(vIn, vOut, iOut, freq, rPct, rMv, eff)
    }

    LaunchedEffect(res, isBuck) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to if (isBuck) "Buck (Step-Down)" else "Boost (Step-Up)",
                    "Rail" to "${vInText} V → ${vOutText} V @ ${iOutText} A",
                    "Duty Cycle (D)" to "${BuckBoostBatteryEngine.formatNum(res.dutyPct, 1)}%",
                    "L min / Rec" to "${BuckBoostBatteryEngine.formatInductance(res.minInductanceUh)} / ${BuckBoostBatteryEngine.formatInductance(res.recommendedInductanceUh)}",
                    "I_peak / I_rms" to "${BuckBoostBatteryEngine.formatNum(res.peakInductorA, 2)} A / ${BuckBoostBatteryEngine.formatNum(res.rmsInductorA, 2)} A",
                    "Cout min" to BuckBoostBatteryEngine.formatCapacitance(res.minCapUf),
                    "P_out / P_loss" to "${BuckBoostBatteryEngine.formatNum(res.pOutW, 2)} W / ${BuckBoostBatteryEngine.formatNum(res.pLossW, 2)} W"
                ),
                if (isBuck) "D = Vout/(Vin·η) | L = Vout(Vin−Vout)/(ΔIL·fsw·Vin)" else "D = 1 − (Vin·η)/Vout | L = Vin·D/(ΔIL·fsw)"
            )
        }
    }

    ConvPresetHeaderRow(
        title = "Worked Design Presets",
        saveTag = "${tagPrefix}_save_preset_btn",
        saveDescription = "Save custom ${if (isBuck) "buck" else "boost"} preset"
    ) {
        saveName = "${if (isBuck) "Buck" else "Boost"} ${vInText}V→${vOutText}V"
        showSaveDialog = true
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isBuck) {
            BuckBoostBatteryEngine.buckPresets.forEach { p ->
                AssistChip(
                    onClick = {
                        vInText = BuckBoostBatteryEngine.formatNum(p.vIn)
                        vOutText = BuckBoostBatteryEngine.formatNum(p.vOut)
                        iOutText = BuckBoostBatteryEngine.formatNum(p.iOutA)
                        freqText = BuckBoostBatteryEngine.formatNum(p.freqKhz, 0)
                        ripplePctText = BuckBoostBatteryEngine.formatNum(p.rippleRatioPct, 0)
                        vRippleMvText = BuckBoostBatteryEngine.formatNum(p.vRippleMv, 0)
                        effText = BuckBoostBatteryEngine.formatNum(p.efficiencyPct, 0)
                    },
                    label = { Text(p.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("buck_preset_${p.id}")
                )
            }
        } else {
            BuckBoostBatteryEngine.boostPresets.forEach { p ->
                AssistChip(
                    onClick = {
                        vInText = BuckBoostBatteryEngine.formatNum(p.vIn)
                        vOutText = BuckBoostBatteryEngine.formatNum(p.vOut)
                        iOutText = BuckBoostBatteryEngine.formatNum(p.iOutA)
                        freqText = BuckBoostBatteryEngine.formatNum(p.freqKhz, 0)
                        ripplePctText = BuckBoostBatteryEngine.formatNum(p.rippleRatioPct, 0)
                        vRippleMvText = BuckBoostBatteryEngine.formatNum(p.vRippleMv, 0)
                        effText = BuckBoostBatteryEngine.formatNum(p.efficiencyPct, 0)
                    },
                    label = { Text(p.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("boost_preset_${p.id}")
                )
            }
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
                            vInText = parts[1]
                            vOutText = parts[2]
                            iOutText = parts[3]
                            freqText = parts[4]
                            ripplePctText = parts[5]
                            vRippleMvText = parts[6]
                            effText = parts[7]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ConvNumField(vInText, { vInText = it }, "Vin (V)", Modifier.weight(1f).testTag("${tagPrefix}_vin_input"))
        ConvNumField(vOutText, { vOutText = it }, "Vout (V)", Modifier.weight(1f).testTag("${tagPrefix}_vout_input"))
        ConvNumField(iOutText, { iOutText = it }, "Iout (A)", Modifier.weight(1f).testTag("${tagPrefix}_iout_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ConvNumField(freqText, { freqText = it }, "fsw (kHz)", Modifier.weight(1f))
        ConvNumField(ripplePctText, { ripplePctText = it }, "ΔIL (%)", Modifier.weight(1f))
        ConvNumField(vRippleMvText, { vRippleMvText = it }, "Vrip (mV)", Modifier.weight(1f))
        ConvNumField(effText, { effText = it }, "η (%)", Modifier.weight(1f))
    }

    val accent = if (isBuck) labColors.voltagePositive else labColors.currentFlow
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("${tagPrefix}_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (isBuck) "RECOMMENDED BUCK INDUCTOR" else "RECOMMENDED BOOST INDUCTOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            BuckBoostBatteryEngine.formatInductance(res.recommendedInductanceUh),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("${tagPrefix}_inductor_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "${if (isBuck) "Buck" else "Boost"} ${vInText}V→${vOutText}V ${iOutText}A @ ${freqText}kHz: D=${BuckBoostBatteryEngine.formatNum(res.dutyPct, 1)}%, L=${BuckBoostBatteryEngine.formatInductance(res.recommendedInductanceUh)} (min ${BuckBoostBatteryEngine.formatInductance(res.minInductanceUh)}), Ipk=${BuckBoostBatteryEngine.formatNum(res.peakInductorA, 2)}A, Cout≥${BuckBoostBatteryEngine.formatCapacitance(res.minCapUf)}, Ploss=${BuckBoostBatteryEngine.formatNum(res.pLossW, 2)}W",
                        contentDescription = "Copy ${if (isBuck) "buck" else "boost"} converter summary",
                        testTag = "copy_${tagPrefix}_result_btn"
                    )
                }

                // Duty cycle visual bar
                DutyCycleBar(
                    dutyCycle = res.dutyCycle,
                    accentColor = accent,
                    offColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "ON  D = ${BuckBoostBatteryEngine.formatNum(res.dutyPct, 1)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = accent
                    )
                    Text(
                        "OFF  1−D = ${BuckBoostBatteryEngine.formatNum(100.0 - res.dutyPct, 1)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Min Inductance (L)", BuckBoostBatteryEngine.formatInductance(res.minInductanceUh))
                CopyableMonoRow("Ripple Current (ΔIL)", "${BuckBoostBatteryEngine.formatNum(res.deltaILa, 2)} A")
                CopyableMonoRow("Inductor Avg / Peak", "${BuckBoostBatteryEngine.formatNum(res.avgInductorA, 2)} A / ${BuckBoostBatteryEngine.formatNum(res.peakInductorA, 2)} A")
                CopyableMonoRow("Inductor RMS (Irms)", "${BuckBoostBatteryEngine.formatNum(res.rmsInductorA, 2)} A")
                CopyableMonoRow("Input Current (Iin)", "${BuckBoostBatteryEngine.formatNum(res.iInAvgA, 2)} A")
                CopyableMonoRow("Min Output Cap (Cout)", BuckBoostBatteryEngine.formatCapacitance(res.minCapUf))
                CopyableMonoRow("Max Cap ESR", "${BuckBoostBatteryEngine.formatNum(res.maxEsrMohm, 1)} mΩ")
                CopyableMonoRow("Pout / Pin / Loss", "${BuckBoostBatteryEngine.formatNum(res.pOutW, 2)} W / ${BuckBoostBatteryEngine.formatNum(res.pInW, 2)} W / ${BuckBoostBatteryEngine.formatNum(res.pLossW, 2)} W")
                if (res.warning.isNotBlank()) ConvWarningBanner(res.warning)
            } else {
                ConvWarningBanner(res.warning)
            }
        }
    }

    ConvTipBanner(
        if (isBuck) "Size the inductor saturation current Isat at least 20–30% above I_peak to avoid saturation at load transients."
        else "Boost inductors carry the full input current (higher than Iout). Use a Schottky or synchronous MOSFET rated above Vout."
    )

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save ${if (isBuck) "Buck" else "Boost"} Converter Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "${if (isBuck) "Buck" else "Boost"} ${vInText}→${vOutText}V" }
                val summary = if (res.isValid) "${vInText}→${vOutText}V • ${BuckBoostBatteryEngine.formatInductance(res.recommendedInductanceUh)}" else "${vInText}→${vOutText}V"
                onSavePreset(
                    CONV_LAB_KEY,
                    label,
                    summary,
                    "$prefix|$vInText|$vOutText|$iOutText|$freqText|$ripplePctText|$vRippleMvText|$effText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun BatteryRuntimeSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var capacityText by rememberSaveable { mutableStateOf("3000") }
    var nominalVText by rememberSaveable { mutableStateOf("3.7") }
    var loadMaText by rememberSaveable { mutableStateOf("100") }
    var effText by rememberSaveable { mutableStateOf("85") }
    var dodText by rememberSaveable { mutableStateOf("80") }
    var chgMaText by rememberSaveable { mutableStateOf("1000") }
    var chgEffText by rememberSaveable { mutableStateOf("85") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val res = remember(capacityText, nominalVText, loadMaText, effText, dodText, chgMaText, chgEffText) {
        BuckBoostBatteryEngine.computeBattery(
            capacityMah = capacityText.toDoubleOrNull() ?: 0.0,
            nominalV = nominalVText.toDoubleOrNull() ?: 0.0,
            loadCurrentMa = loadMaText.toDoubleOrNull() ?: 0.0,
            effPct = effText.toDoubleOrNull() ?: 85.0,
            usableDodPct = dodText.toDoubleOrNull() ?: 80.0,
            chargeCurrentMa = chgMaText.toDoubleOrNull() ?: 0.0,
            chargeEffPct = chgEffText.toDoubleOrNull() ?: 85.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Topology" to "Battery Runtime & Charge",
                    "Pack" to "${capacityText} mAh @ ${nominalVText} V",
                    "Load" to "${loadMaText} mA (${BuckBoostBatteryEngine.formatNum(res.loadPowerW, 2)} W)",
                    "Est. Runtime" to "${BuckBoostBatteryEngine.formatDuration(res.runtimeHours)} (${BuckBoostBatteryEngine.formatNum(res.runtimeHours, 2)} h)",
                    "Energy (Total / Usable)" to "${BuckBoostBatteryEngine.formatNum(res.totalWh, 2)} Wh / ${BuckBoostBatteryEngine.formatNum(res.usableWh, 2)} Wh",
                    "Discharge / Charge C-Rate" to "${BuckBoostBatteryEngine.formatNum(res.dischargeCRate, 2)}C / ${BuckBoostBatteryEngine.formatNum(res.chargeCRate, 2)}C",
                    "Est. Charge Time" to BuckBoostBatteryEngine.formatDuration(res.chargeTimeHours)
                ),
                "t = (Capacity · DoD · η) / I_load | E = Ah · V"
            )
        }
    }

    ConvPresetHeaderRow("Worked Battery Presets", "battery_save_preset_btn", "Save custom battery preset") {
        saveName = "Battery ${capacityText}mAh ${loadMaText}mA"
        showSaveDialog = true
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BuckBoostBatteryEngine.batteryPresets.forEach { p ->
            AssistChip(
                onClick = {
                    capacityText = BuckBoostBatteryEngine.formatNum(p.capacityMah, 0)
                    nominalVText = BuckBoostBatteryEngine.formatNum(p.nominalV)
                    loadMaText = BuckBoostBatteryEngine.formatNum(p.loadCurrentMa, 0)
                    effText = BuckBoostBatteryEngine.formatNum(p.effPct, 0)
                    dodText = BuckBoostBatteryEngine.formatNum(p.usableDodPct, 0)
                    chgMaText = BuckBoostBatteryEngine.formatNum(p.chargeCurrentMa, 0)
                    chgEffText = BuckBoostBatteryEngine.formatNum(p.chargeEffPct, 0)
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("battery_preset_${p.id}")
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
                            capacityText = parts[1]
                            nominalVText = parts[2]
                            loadMaText = parts[3]
                            effText = parts[4]
                            dodText = parts[5]
                            chgMaText = parts[6]
                            chgEffText = parts[7]
                        }
                    },
                    onDelete = { onDeletePreset(p.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ConvNumField(capacityText, { capacityText = it }, "Capacity (mAh)", Modifier.weight(1.2f).testTag("battery_cap_input"))
        ConvNumField(nominalVText, { nominalVText = it }, "Nom V", Modifier.weight(0.8f))
        ConvNumField(loadMaText, { loadMaText = it }, "Load (mA)", Modifier.weight(1f).testTag("battery_load_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ConvNumField(effText, { effText = it }, "Disch η (%)", Modifier.weight(1f))
        ConvNumField(dodText, { dodText = it }, "DoD (%)", Modifier.weight(1f))
        ConvNumField(chgMaText, { chgMaText = it }, "Chg (mA)", Modifier.weight(1f))
        ConvNumField(chgEffText, { chgEffText = it }, "Chg η (%)", Modifier.weight(1f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("battery_result_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (res.isValid) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("ESTIMATED RUNTIME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            BuckBoostBatteryEngine.formatDuration(res.runtimeHours),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.logicHigh,
                            modifier = Modifier.testTag("battery_runtime_text")
                        )
                    }
                    CopyIconButton(
                        textToCopy = "Battery ${capacityText}mAh ${nominalVText}V @ ${loadMaText}mA: Runtime=${BuckBoostBatteryEngine.formatDuration(res.runtimeHours)} (${BuckBoostBatteryEngine.formatNum(res.runtimeHours, 2)}h), Usable=${BuckBoostBatteryEngine.formatNum(res.usableWh, 2)}Wh, C-rate=${BuckBoostBatteryEngine.formatNum(res.dischargeCRate, 2)}C, Charge≈${BuckBoostBatteryEngine.formatDuration(res.chargeTimeHours)}",
                        contentDescription = "Copy battery runtime summary",
                        testTag = "copy_battery_result_btn"
                    )
                }

                // Usable DoD capacity bar
                val dodFrac = ((dodText.toDoubleOrNull() ?: 80.0) / 100.0).coerceIn(0.05, 1.0)
                val effFrac = (dodFrac * ((effText.toDoubleOrNull() ?: 85.0) / 100.0)).coerceIn(0.02, 1.0)
                val barBg = MaterialTheme.colorScheme.surfaceContainerHighest
                val dodColor = labColors.warningColor.copy(alpha = 0.55f)
                val usableColor = labColors.logicHigh
                Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                    drawRoundRect(barBg, Offset.Zero, size, CornerRadius(8f, 8f))
                    drawRoundRect(dodColor, Offset.Zero, Size(size.width * dodFrac.toFloat(), size.height), CornerRadius(8f, 8f))
                    drawRoundRect(usableColor, Offset.Zero, Size(size.width * effFrac.toFloat(), size.height), CornerRadius(8f, 8f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Delivered (${BuckBoostBatteryEngine.formatNum(effFrac * 100.0, 0)}%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = usableColor
                    )
                    Text(
                        "Reserve (${BuckBoostBatteryEngine.formatNum((1.0 - dodFrac) * 100.0, 0)}%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CopyableMonoRow("Exact Runtime (hrs)", "${BuckBoostBatteryEngine.formatNum(res.runtimeHours, 2)} h")
                CopyableMonoRow("Total / Usable Energy", "${BuckBoostBatteryEngine.formatNum(res.totalWh, 2)} Wh / ${BuckBoostBatteryEngine.formatNum(res.usableWh, 2)} Wh")
                CopyableMonoRow("Usable Capacity", "${BuckBoostBatteryEngine.formatNum(res.usableAh, 2)} Ah")
                CopyableMonoRow("Load Power", "${BuckBoostBatteryEngine.formatNum(res.loadPowerW, 2)} W")
                CopyableMonoRow("Discharge C-Rate", "${BuckBoostBatteryEngine.formatNum(res.dischargeCRate, 2)} C")
                CopyableMonoRow("Est. Charge Time", "${BuckBoostBatteryEngine.formatDuration(res.chargeTimeHours)} (${BuckBoostBatteryEngine.formatNum(res.chargeCRate, 2)} C)")
                if (res.warning.isNotBlank()) ConvWarningBanner(res.warning)
            } else {
                ConvWarningBanner(res.warning)
            }
        }
    }

    ConvTipBanner("Keep Li-Ion depth-of-discharge around 75–85% and charge around 0.5C to maximize cycle life. Account for DC-DC efficiency when powering lower-voltage MCUs.")

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Battery Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "Battery ${capacityText}mAh" }
                val summary = if (res.isValid) "${capacityText}mAh • ${BuckBoostBatteryEngine.formatDuration(res.runtimeHours)}" else "${capacityText}mAh"
                onSavePreset(
                    CONV_LAB_KEY,
                    label,
                    summary,
                    "BAT|$capacityText|$nominalVText|$loadMaText|$effText|$dodText|$chgMaText|$chgEffText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun DutyCycleBar(
    dutyCycle: Double,
    accentColor: androidx.compose.ui.graphics.Color,
    offColor: androidx.compose.ui.graphics.Color
) {
    val frac = dutyCycle.toFloat().coerceIn(0.02f, 0.98f)
    Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
        drawRoundRect(offColor, Offset.Zero, size, CornerRadius(8f, 8f))
        drawRoundRect(accentColor, Offset.Zero, Size(size.width * frac, size.height), CornerRadius(8f, 8f))
    }
}

@Composable
private fun ConvPresetHeaderRow(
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
private fun ConvNumField(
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
private fun ConvTipBanner(text: String) {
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
private fun ConvWarningBanner(text: String) {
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
