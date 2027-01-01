package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.EvChargerEngine
import com.example.domain.calculators.EvChargerEngine.ChargerStandard
import com.example.domain.calculators.EvChargerEngine.EvTab
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.max

private const val EV_LAB_KEY = "ev_charger_lab"

@Composable
fun EvChargerLabPane(
    currency: AppCurrency = AppCurrency.BDT,
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(EvTab.CHARGER_SIZING.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && EvTab.entries.any { it.name == hint }) tabName = hint
    }
    val activeTab = EvTab.entries.firstOrNull { it.name == tabName } ?: EvTab.CHARGER_SIZING
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == EV_LAB_KEY } }

    Column(modifier = modifier.fillMaxSize().testTag("ev_charger_lab_pane"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EvTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("ev_tab_${tab.name.lowercase()}")
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                EvTab.CHARGER_SIZING -> EvSizingSubPane(currency, labPresets.filter { it.data.startsWith("EV_SZ|") }, onSavePreset, onDeletePreset, onReportSnapshot, onHandoffToLab)
                EvTab.LOAD_MGMT -> EvDlmSubPane(onReportSnapshot, onHandoffToLab)
                EvTab.CHARGE_CURVE -> EvCurveSubPane(onReportSnapshot)
            }
        }
    }
}

@Composable
private fun EvSizingSubPane(
    currency: AppCurrency,
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    val context = LocalContext.current
    var stdName by rememberSaveable { mutableStateOf(ChargerStandard.AC_L2_3PH_22.name) }
    var kwText by rememberSaveable { mutableStateOf("22") }
    var batKwh by rememberSaveable { mutableStateOf("75") }
    var startSoc by rememberSaveable { mutableStateOf("20") }
    var endSoc by rememberSaveable { mutableStateOf("80") }
    var lengthM by rememberSaveable { mutableStateOf("25") }
    var pf by rememberSaveable { mutableStateOf("0.98") }
    var tariff by rememberSaveable { mutableStateOf(currency.defaultTariffPerKwh.toString()) }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val std = ChargerStandard.entries.firstOrNull { it.name == stdName } ?: ChargerStandard.AC_L2_3PH_22
    val result = remember(std, kwText, batKwh, startSoc, endSoc, lengthM, pf, tariff) {
        EvChargerEngine.computeChargerSizing(
            standard = std,
            chargerKw = kwText.toDoubleOrNull() ?: 0.0,
            batteryKwh = batKwh.toDoubleOrNull() ?: 0.0,
            startSocPct = startSoc.toDoubleOrNull() ?: 20.0,
            targetSocPct = endSoc.toDoubleOrNull() ?: 80.0,
            cableLengthM = lengthM.toDoubleOrNull() ?: 25.0,
            pf = pf.toDoubleOrNull() ?: 0.98,
            tariffPerKwh = tariff.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "Standard" to std.label,
                    "Design / 125%" to "${fmt(result.designCurrentA, 1)} / ${fmt(result.continuous125CurrentA, 1)} A",
                    "Breaker / Cable" to "${result.recommendedBreakerA} A · ${fmt(result.recommendedCableMm2, 1)} mm²",
                    "Charge Time" to "${fmt(result.estimatedTimeHr, 2)} hr (+${fmt(result.energyAddedKwh, 1)} kWh)",
                    "RCD" to result.rcdRequirement
                ),
                "I = P / (√3·V·PF) | I_cont = 1.25 × I | ΔV% = (I·R_loop / V) × 100"
            )
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ChargerStandard.entries.forEach { item ->
            FilterChip(
                selected = std == item,
                onClick = { stdName = item.name; kwText = fmt(item.defaultKw, if (item.defaultKw % 1.0 == 0.0) 0 else 1) },
                label = { Text(item.label, maxLines = 1) },
                modifier = Modifier.testTag("ev_std_${item.name.lowercase()}")
            )
        }
    }

    if (savedPresets.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            savedPresets.forEach { p ->
                InputChip(
                    selected = false,
                    onClick = {
                        val parts = p.data.split("|")
                        if (parts.size >= 6) {
                            stdName = parts[1]; kwText = parts[2]; batKwh = parts[3]; lengthM = parts[4]; endSoc = parts[5]
                        }
                    },
                    label = { Text(p.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        IconButton(onClick = { onDeletePreset(p.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(16.dp))
                        }
                    }
                )
            }
        }
    }

    if (!result.isValid) {
        EvWarningBanner(result.warning)
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, if (result.voltageDropPct <= 3.0) lab.logicHigh.copy(alpha = 0.5f) else lab.warningColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("ev_sizing_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Feeder, Protection & Session Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (result.voltageDropPct <= 3.0) "ΔV OK" else "ΔV HIGH",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (result.voltageDropPct <= 3.0) lab.logicHigh else lab.warningColor
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EvMetric("Breaker (125%)", "${result.recommendedBreakerA} A", "I=${fmt(result.designCurrentA, 1)} A", Modifier.weight(1f))
                    EvMetric("Cu Cable", "${fmt(result.recommendedCableMm2, 1)} mm²", "ΔV ${fmt(result.voltageDropPct, 2)}%", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EvMetric("Charge Time", "${fmt(result.estimatedTimeHr, 2)} h", "${fmt(result.kmPerHourAdded, 0)} km/h", Modifier.weight(1f), accent = lab.logicHigh)
                    EvMetric("Grid Energy", "${fmt(result.energyFromGridKwh, 1)} kWh", "Cost ${currency.formatAmount(result.sessionCost)}", Modifier.weight(1f))
                }
                Text(
                    "RCD Protection: ${result.rcdRequirement} · Xfmr share ${fmt(result.transformerShareKva, 1)} kVA · Loss ${fmt(result.powerLossKw, 2)} kW",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("EV Sizing", "${std.label} | ${result.recommendedBreakerA}A | ${fmt(result.recommendedCableMm2, 1)}mm² | ${fmt(result.estimatedTimeHr, 2)}h"))
                },
                modifier = Modifier.weight(1f).testTag("ev_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy", maxLines = 1)
            }
            FilledTonalButton(onClick = { showSave = true }, modifier = Modifier.weight(1f).testTag("ev_save_preset_btn")) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Preset", maxLines = 1)
            }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onHandoffToLab("busbar_tray_lab", mapOf("currentA" to fmt(result.continuous125CurrentA, 1))) },
                modifier = Modifier.testTag("ev_handoff_busbar")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Busbar / Tray Check", maxLines = 1)
            }
            OutlinedButton(
                onClick = { onHandoffToLab("three_phase_unbalance_lab", emptyMap()) },
                modifier = Modifier.testTag("ev_handoff_unbalance")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("3φ Unbalance", maxLines = 1)
            }
        }
    }

    EvCard("Charger & Battery Inputs") {
        EvTwoCol("Charger kW", kwText, { kwText = it }, "Battery kWh", batKwh, { batKwh = it })
        EvTwoCol("Start SoC (%)", startSoc, { startSoc = it }, "Target SoC (%)", endSoc, { endSoc = it })
        EvTwoCol("Cable Len (m)", lengthM, { lengthM = it }, "Power Factor", pf, { pf = it })
        OutlinedTextField(
            value = tariff, onValueChange = { tariff = it }, label = { Text("Electricity Tariff (${currency.unitSymbol}/kWh)") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
        )
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save EV Charger Preset", name = saveName, onNameChange = { saveName = it }, onDismiss = { showSave = false },
            onConfirm = {
                val lbl = saveName.trim().ifBlank { "${kwText}kW EV" }
                onSavePreset(EV_LAB_KEY, lbl, "${result.recommendedBreakerA}A · ${fmt(result.recommendedCableMm2, 1)}mm²", "EV_SZ|${std.name}|$kwText|$batKwh|$lengthM|$endSoc")
                saveName = ""; showSave = false
            }
        )
    }
}

@Composable
private fun EvDlmSubPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    var siteKw by rememberSaveable { mutableStateOf("100") }
    var baseKw by rememberSaveable { mutableStateOf("42") }
    var pvKw by rememberSaveable { mutableStateOf("18") }
    var bessKw by rememberSaveable { mutableStateOf("10") }
    var bays by rememberSaveable { mutableStateOf("6") }
    var perBayKw by rememberSaveable { mutableStateOf("22") }
    var priorityMode by rememberSaveable { mutableStateOf(false) }

    val result = remember(siteKw, baseKw, pvKw, bessKw, bays, perBayKw, priorityMode) {
        EvChargerEngine.computeDlm(
            siteLimitKw = siteKw.toDoubleOrNull() ?: 0.0,
            buildingBaseKw = baseKw.toDoubleOrNull() ?: 0.0,
            pvSurplusKw = pvKw.toDoubleOrNull() ?: 0.0,
            bessDischargeKw = bessKw.toDoubleOrNull() ?: 0.0,
            bayCount = bays.toIntOrNull() ?: 1,
            perBayKw = perBayKw.toDoubleOrNull() ?: 22.0,
            priorityMode = priorityMode
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "EV Available" to "${fmt(result.availableForEvKw, 1)} kW",
                    "Requested / Alloc" to "${fmt(result.totalRequestedKw, 0)} / ${fmt(result.totalAllocatedKw, 1)} kW",
                    "Curtailment" to "${fmt(result.curtailmentPct, 1)}%",
                    "Feeder Util" to "${fmt(result.feederUtilizationPct, 1)}%",
                    "DLM Mode" to result.modeLabel
                ),
                "P_avail = P_site - P_base + P_PV + P_BESS"
            )
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !priorityMode, onClick = { priorityMode = false }, label = { Text("Equal Share") }, modifier = Modifier.testTag("ev_dlm_equal"))
        FilterChip(selected = priorityMode, onClick = { priorityMode = true }, label = { Text("Priority FIFO") }, modifier = Modifier.testTag("ev_dlm_fifo"))
    }

    if (!result.isValid) {
        EvWarningBanner(result.warning)
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("ev_dlm_chart")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Per-Bay DLM Power Allocation (${result.modeLabel})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                result.bays.forEach { bay ->
                    val frac = (bay.allocatedKw / max(bay.requestedKw, 1.0)).toFloat().coerceIn(0f, 1f)
                    val col = if (bay.curtailed) lab.warningColor else lab.logicHigh
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${bay.label} (${fmt(bay.allocatedCurrentA, 1)} A)", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
                            Text("${fmt(bay.allocatedKw, 1)} / ${fmt(bay.requestedKw, 0)} kW", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = col, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { frac }, color = col, trackColor = cs.surfaceContainerHighest, modifier = Modifier.fillMaxWidth().height(7.dp))
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("ev_dlm_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EvMetric("EV Budget", "${fmt(result.availableForEvKw, 1)} kW", "+${fmt(result.pvAndBessSupportKw, 0)} kW PV/BESS", Modifier.weight(1f))
                    EvMetric("Curtailment", "${fmt(result.curtailmentPct, 1)}%", "Feeder ${fmt(result.feederUtilizationPct, 0)}%", Modifier.weight(1f))
                }
                Text(result.advice, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }

        OutlinedButton(
            onClick = { onHandoffToLab("mppt_lab", mapOf("tab" to "CLIPPING_LOSS", "arrayKw" to pvKw)) },
            modifier = Modifier.testTag("ev_dlm_handoff_mppt")
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Check Solar PV in MPPT Lab", maxLines = 1)
        }
    }

    EvCard("Site Transformer & Charger Fleet") {
        EvTwoCol("Site Limit (kW)", siteKw, { siteKw = it }, "Base Load (kW)", baseKw, { baseKw = it })
        EvTwoCol("PV Surplus (kW)", pvKw, { pvKw = it }, "BESS Boost (kW)", bessKw, { bessKw = it })
        EvTwoCol("Charger Bays", bays, { bays = it }, "Per-Bay (kW)", perBayKw, { perBayKw = it })
    }
}

@Composable
private fun EvCurveSubPane(onReportSnapshot: (List<Pair<String, String>>, String) -> Unit) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    var batKwh by rememberSaveable { mutableStateOf("82") }
    var chgKw by rememberSaveable { mutableStateOf("150") }
    var carKw by rememberSaveable { mutableStateOf("135") }
    var startSoc by rememberSaveable { mutableStateOf("10") }
    var endSoc by rememberSaveable { mutableStateOf("100") }

    val result = remember(batKwh, chgKw, carKw, startSoc, endSoc) {
        EvChargerEngine.computeChargeCurve(
            batteryKwh = batKwh.toDoubleOrNull() ?: 82.0,
            chargerMaxKw = chgKw.toDoubleOrNull() ?: 150.0,
            vehicleMaxKw = carKw.toDoubleOrNull() ?: 135.0,
            startSocPct = startSoc.toDoubleOrNull() ?: 10.0,
            targetSocPct = endSoc.toDoubleOrNull() ?: 100.0
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "10% → 80%" to "${fmt(result.time10To80Min, 1)} min",
                    "80% → 100%" to "${fmt(result.time80To100Min, 1)} min",
                    "Avg / Peak kW" to "${fmt(result.avgPowerKw, 1)} / ${fmt(result.peakPowerKw, 0)} kW"
                ),
                "CC-CV taper: flat plateau 15–55% SoC, tapered CV above 55–80% SoC"
            )
        }
    }

    if (!result.isValid) {
        EvWarningBanner(result.warning)
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("ev_curve_chart")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DC Fast Charging Taper Curve (Power vs SoC%)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                val maxP = max(result.peakPowerKw * 1.15, 1.0)
                Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    val pad = 10f
                    val w = (size.width - pad * 2).coerceAtLeast(1f)
                    val h = (size.height - pad * 2).coerceAtLeast(1f)
                    fun xOf(soc: Double) = (pad + (soc / 100.0) * w).toFloat()
                    fun yOf(p: Double) = (pad + h - (p / maxP) * h).toFloat()
                    val x80 = xOf(80.0)
                    drawLine(lab.warningColor.copy(alpha = 0.7f), Offset(x80, pad), Offset(x80, pad + h), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                    if (result.points.size > 1) {
                        val fill = Path().apply {
                            moveTo(xOf(result.points.first().socPct), pad + h)
                            result.points.forEach { lineTo(xOf(it.socPct), yOf(it.powerKw)) }
                            lineTo(xOf(result.points.last().socPct), pad + h)
                            close()
                        }
                        drawPath(fill, color = cs.primary.copy(alpha = 0.22f))
                        val line = Path().apply {
                            moveTo(xOf(result.points.first().socPct), yOf(result.points.first().powerKw))
                            result.points.drop(1).forEach { lineTo(xOf(it.socPct), yOf(it.powerKw)) }
                        }
                        drawPath(line, color = cs.primary, style = Stroke(width = 4f))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("10–80%: ${fmt(result.time10To80Min, 0)} min", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = lab.logicHigh)
                    Text("80–100%: ${fmt(result.time80To100Min, 0)} min", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = lab.warningColor)
                }
            }
        }
    }

    EvCard("Vehicle & DCFC Profile") {
        EvTwoCol("Battery (kWh)", batKwh, { batKwh = it }, "Peak kW", chgKw, { chgKw = it })
        EvTwoCol("EV Max kW", carKw, { carKw = it }, "Start SoC (%)", startSoc, { startSoc = it })
        OutlinedTextField(value = endSoc, onValueChange = { endSoc = it }, label = { Text("Target SoC (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun EvCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun EvTwoCol(lA: String, vA: String, oA: (String) -> Unit, lB: String, vB: String, oB: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = vA, onValueChange = oA, label = { Text(lA, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        OutlinedTextField(value = vB, onValueChange = oB, label = { Text(lB, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EvMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), modifier = modifier) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EvWarningBanner(message: String) {
    val lab = LocalLabColors.current
    Surface(shape = RoundedCornerShape(12.dp), color = lab.warningColor.copy(alpha = 0.12f), border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = "Input warning", tint = lab.warningColor)
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}
