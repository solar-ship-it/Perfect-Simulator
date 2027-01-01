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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.SolarPumpEngine
import com.example.domain.calculators.SolarPumpEngine.PipeMaterial
import com.example.domain.calculators.SolarPumpEngine.PumpTab
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.max

private const val PUMP_LAB_KEY = "solar_pump_lab"

@Composable
fun SolarPumpLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(PumpTab.HEAD_FLOW.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && PumpTab.entries.any { it.name == hint }) tabName = hint
    }
    val activeTab = PumpTab.entries.firstOrNull { it.name == tabName } ?: PumpTab.HEAD_FLOW
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == PUMP_LAB_KEY } }

    Column(modifier = modifier.fillMaxSize().testTag("solar_pump_lab_pane"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PumpTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("pump_tab_${tab.name.lowercase()}")
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                PumpTab.HEAD_FLOW -> HeadFlowSubPane(labPresets.filter { it.data.startsWith("PUMP_HF|") }, onSavePreset, onDeletePreset, onReportSnapshot, onHandoffToLab)
                PumpTab.PV_VFD -> PvVfdSubPane(onReportSnapshot, onHandoffToLab)
                PumpTab.AFFINITY -> AffinitySubPane(onReportSnapshot)
            }
        }
    }
}

@Composable
private fun HeadFlowSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    val context = LocalContext.current
    var dailyM3 by rememberSaveable { mutableStateOf("120") }
    var pumpHrs by rememberSaveable { mutableStateOf("5.5") }
    var staticLift by rememberSaveable { mutableStateOf("28") }
    var drawdown by rememberSaveable { mutableStateOf("6") }
    var tankH by rememberSaveable { mutableStateOf("8") }
    var pipeLen by rememberSaveable { mutableStateOf("180") }
    var pipeDia by rememberSaveable { mutableStateOf("63") }
    var pipeMatName by rememberSaveable { mutableStateOf(PipeMaterial.PVC_HDPE.name) }
    var fittingsPct by rememberSaveable { mutableStateOf("12") }
    var pumpEff by rememberSaveable { mutableStateOf("62") }
    var motorEff by rememberSaveable { mutableStateOf("84") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val mat = PipeMaterial.entries.firstOrNull { it.name == pipeMatName } ?: PipeMaterial.PVC_HDPE
    val result = remember(dailyM3, pumpHrs, staticLift, drawdown, tankH, pipeLen, pipeDia, mat, fittingsPct, pumpEff, motorEff) {
        SolarPumpEngine.computeHeadFlow(
            dailyVolumeM3 = dailyM3.toDoubleOrNull() ?: 0.0,
            effectivePumpHours = pumpHrs.toDoubleOrNull() ?: 0.0,
            staticLiftM = staticLift.toDoubleOrNull() ?: 0.0,
            drawdownM = drawdown.toDoubleOrNull() ?: 0.0,
            deliveryTankHeightM = tankH.toDoubleOrNull() ?: 0.0,
            pipeLengthM = pipeLen.toDoubleOrNull() ?: 0.0,
            pipeInnerDiaMm = pipeDia.toDoubleOrNull() ?: 0.0,
            pipeMaterial = mat,
            fittingsPct = fittingsPct.toDoubleOrNull() ?: 12.0,
            pumpEffPct = pumpEff.toDoubleOrNull() ?: 62.0,
            motorEffPct = motorEff.toDoubleOrNull() ?: 84.0
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "TDH" to "${fmt(result.totalDynamicHeadM, 1)} m (Static ${fmt(result.staticHeadM, 1)} m)",
                    "Flow Rate" to "${fmt(result.flowM3PerHr, 1)} m³/h (${fmt(result.flowLpm, 0)} L/min)",
                    "Pump Motor" to "${fmt(result.recommendedMotorHp, 1)} HP (${fmt(result.recommendedMotorKw, 2)} kW)",
                    "Recommended PV" to "${fmt(result.recommendedPvKw, 2)} kWp"
                ),
                "TDH = H_stat + hf + h_fit | P_hyd = ρ·g·Q·TDH / 1000"
            )
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AssistChip(onClick = { dailyM3 = "60"; staticLift = "18"; pipeLen = "90"; pipeDia = "50" }, label = { Text("Farm 60 m³/d") })
        AssistChip(onClick = { dailyM3 = "120"; staticLift = "28"; pipeLen = "180"; pipeDia = "63" }, label = { Text("Irrig 120 m³/d") })
        AssistChip(onClick = { dailyM3 = "240"; staticLift = "45"; pipeLen = "300"; pipeDia = "90" }, label = { Text("Deep Well 240 m³/d") })
    }

    if (savedPresets.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            savedPresets.forEach { p ->
                InputChip(
                    selected = false,
                    onClick = {
                        val parts = p.data.split("|")
                        if (parts.size >= 6) {
                            dailyM3 = parts[1]; staticLift = parts[2]; pipeLen = parts[3]; pipeDia = parts[4]; pipeMatName = parts[5]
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
        PumpWarning(result.warning)
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, lab.logicHigh.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("pump_hf_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TDH, Hydraulic & Solar Pump Sizing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("Total Head (TDH)", "${fmt(result.totalDynamicHeadM, 1)} m", "Fric +${fmt(result.frictionLossM + result.fittingsLossM, 1)} m", Modifier.weight(1f))
                    PumpMetric("Design Flow", "${fmt(result.flowM3PerHr, 1)} m³/h", "${fmt(result.flowLpm, 0)} L/min · ${fmt(result.flowVelocityMs, 2)} m/s", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("Pump Motor", "${fmt(result.recommendedMotorHp, 1)} HP", "${fmt(result.recommendedMotorKw, 2)} kW · ${fmt(result.recommendedCableMm2, 0)} mm²", Modifier.weight(1f), accent = lab.logicHigh)
                    PumpMetric("Solar PV Array", "${fmt(result.recommendedPvKw, 2)} kWp", "P_in ${fmt(result.motorInputKw, 2)} kW", Modifier.weight(1f))
                }
                Text(result.velocityAdvice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Solar Pump", "TDH=${fmt(result.totalDynamicHeadM, 1)}m | Q=${fmt(result.flowM3PerHr, 1)}m³/h | ${fmt(result.recommendedMotorHp, 1)}HP | PV=${fmt(result.recommendedPvKw, 2)}kWp"))
                },
                modifier = Modifier.weight(1f).testTag("pump_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy", maxLines = 1)
            }
            FilledTonalButton(onClick = { showSave = true }, modifier = Modifier.weight(1f).testTag("pump_save_preset_btn")) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Preset", maxLines = 1)
            }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onHandoffToLab("mppt_lab", mapOf("tab" to "STRING_WINDOW", "arrayKw" to fmt(result.recommendedPvKw, 2))) },
                modifier = Modifier.testTag("pump_handoff_mppt")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("MPPT String Lab", maxLines = 1)
            }
            OutlinedButton(
                onClick = { onHandoffToLab("motor_vfd_cable_lab", emptyMap()) },
                modifier = Modifier.testTag("pump_handoff_motor")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Motor / VFD Lab", maxLines = 1)
            }
        }
    }

    PumpCard("Well, Tank & Pipe Parameters") {
        PumpTwoCol("Daily Vol (m³)", dailyM3, { dailyM3 = it }, "Pump Hours/d", pumpHrs, { pumpHrs = it })
        PumpTwoCol("Static Lift (m)", staticLift, { staticLift = it }, "Drawdown (m)", drawdown, { drawdown = it })
        PumpTwoCol("Tank Height (m)", tankH, { tankH = it }, "Pipe Len (m)", pipeLen, { pipeLen = it })
        PumpTwoCol("Pipe ID (mm)", pipeDia, { pipeDia = it }, "Fittings (%)", fittingsPct, { fittingsPct = it })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PipeMaterial.entries.forEach { m ->
                FilterChip(selected = mat == m, onClick = { pipeMatName = m.name }, label = { Text(m.label, maxLines = 1) })
            }
        }
        PumpTwoCol("Pump Eff (%)", pumpEff, { pumpEff = it }, "Motor Eff (%)", motorEff, { motorEff = it })
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save Solar Pump Preset", name = saveName, onNameChange = { saveName = it }, onDismiss = { showSave = false },
            onConfirm = {
                val lbl = saveName.trim().ifBlank { "${dailyM3}m3 Pump" }
                onSavePreset(PUMP_LAB_KEY, lbl, "${fmt(result.recommendedMotorHp, 1)}HP · ${fmt(result.totalDynamicHeadM, 0)}m", "PUMP_HF|$dailyM3|$staticLift|$pipeLen|$pipeDia|${mat.name}")
                saveName = ""; showSave = false
            }
        )
    }
}

@Composable
private fun PvVfdSubPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    var motorKw by rememberSaveable { mutableStateOf("5.5") }
    var motorV by rememberSaveable { mutableStateOf("400") }
    var is3ph by rememberSaveable { mutableStateOf(true) }
    var panelWp by rememberSaveable { mutableStateOf("550") }
    var panelVmp by rememberSaveable { mutableStateOf("41.6") }
    var panelVoc by rememberSaveable { mutableStateOf("49.8") }
    var dcAc by rememberSaveable { mutableStateOf("1.35") }
    var minAmb by rememberSaveable { mutableStateOf("5") }

    val result = remember(motorKw, motorV, is3ph, panelWp, panelVmp, panelVoc, dcAc, minAmb) {
        SolarPumpEngine.computePvVfdSizing(
            motorKw = motorKw.toDoubleOrNull() ?: 5.5,
            motorVoltageV = motorV.toDoubleOrNull() ?: 400.0,
            isThreePhase = is3ph,
            panelWp = panelWp.toDoubleOrNull() ?: 550.0,
            panelVmpV = panelVmp.toDoubleOrNull() ?: 41.6,
            panelVocV = panelVoc.toDoubleOrNull() ?: 49.8,
            dcAcRatio = dcAc.toDoubleOrNull() ?: 1.35,
            minAmbientC = minAmb.toDoubleOrNull() ?: 5.0,
            expectedDailyM3 = 120.0
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "PV Array" to "${result.seriesCount}s${result.parallelStrings}p (${fmt(result.recommendedPvKw, 2)} kWp)",
                    "VFD Rating" to "${fmt(result.vfdRatedKw, 1)} kW (FLA ${fmt(result.motorFlaA, 1)} A)",
                    "String Vmp/Voc" to "${fmt(result.stringVmpV, 0)} / ${fmt(result.stringVocColdV, 0)} V"
                ),
                "VFD DC Bus target ≈ √2 × V_ac ≈ 560 V (3φ 400V) / 320 V (1φ 230V)"
            )
        }
    }

    if (!result.isValid) {
        PumpWarning(result.warning)
    } else {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().testTag("pump_vfd_result_card")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("PV Configuration", "${result.seriesCount}s${result.parallelStrings}p", "${result.moduleCount} mods · ${fmt(result.recommendedPvKw, 2)} kWp", Modifier.weight(1f), accent = lab.logicHigh)
                    PumpMetric("Solar Pump VFD", "${fmt(result.vfdRatedKw, 1)} kW", "FLA ${fmt(result.motorFlaA, 1)} A · DC/AC ${fmt(result.dcAcOversizeRatio, 2)}", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("String Vmp", "${fmt(result.stringVmpV, 0)} V", "Start ≥ ${fmt(result.minStartFreqHz, 0)} Hz", Modifier.weight(1f))
                    PumpMetric("Cold Voc", "${fmt(result.stringVocColdV, 0)} V", "Check VFD max DC", Modifier.weight(1f))
                }
                Text(result.advice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedButton(onClick = { onHandoffToLab("mppt_lab", mapOf("tab" to "STRING_WINDOW")) }) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Verify Voc Window in MPPT Lab", maxLines = 1)
        }
    }

    PumpCard("Pump Motor & PV Module") {
        PumpTwoCol("Motor (kW)", motorKw, { motorKw = it }, "Voltage (V)", motorV, { motorV = it })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("3-Phase Submersible Motor", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = is3ph, onCheckedChange = { is3ph = it; motorV = if (it) "400" else "230" })
        }
        PumpTwoCol("Panel Wp (W)", panelWp, { panelWp = it }, "DC/AC Ratio", dcAc, { dcAc = it })
        PumpTwoCol("Panel Vmp (V)", panelVmp, { panelVmp = it }, "Panel Voc (V)", panelVoc, { panelVoc = it })
        OutlinedTextField(value = minAmb, onValueChange = { minAmb = it }, label = { Text("Min Ambient (°C)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun AffinitySubPane(onReportSnapshot: (List<Pair<String, String>>, String) -> Unit) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    var qRated by rememberSaveable { mutableStateOf("22") }
    var hRated by rememberSaveable { mutableStateOf("45") }
    var pRated by rememberSaveable { mutableStateOf("5.5") }
    var freq by rememberSaveable { mutableStateOf(40f) }

    val result = remember(qRated, hRated, pRated, freq) {
        SolarPumpEngine.computeAffinityCurve(
            ratedFlowM3Hr = qRated.toDoubleOrNull() ?: 22.0,
            ratedHeadM = hRated.toDoubleOrNull() ?: 45.0,
            ratedPowerKw = pRated.toDoubleOrNull() ?: 5.5,
            ratedFreqHz = 50.0,
            activeFreqHz = freq.toDouble()
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "VFD Freq" to "${fmt(result.activeFreqHz, 0)} Hz",
                    "Flow / Head" to "${fmt(result.flowAtFreqM3Hr, 1)} m³/h · ${fmt(result.headAtFreqM, 1)} m",
                    "Power / Saving" to "${fmt(result.powerAtFreqKw, 2)} kW (−${fmt(result.powerSavingPct, 0)}%)"
                ),
                "Affinity Laws: Q ∝ f | H ∝ f² | P ∝ f³"
            )
        }
    }

    if (!result.isValid) {
        PumpWarning(result.warning)
    } else {
        Surface(shape = RoundedCornerShape(12.dp), color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant), modifier = Modifier.fillMaxWidth().testTag("pump_affinity_chart")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pump Affinity Laws vs VFD Frequency (Q ∝ f, H ∝ f², P ∝ f³)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    val pad = 10f
                    val w = (size.width - pad * 2).coerceAtLeast(1f)
                    val h = (size.height - pad * 2).coerceAtLeast(1f)
                    fun xOf(f: Double) = (pad + ((f - 20.0) / 40.0) * w).toFloat()
                    fun yOf(pct: Double) = (pad + h - (pct / 180.0).coerceIn(0.0, 1.0) * h).toFloat()
                    val pts = result.curve
                    if (pts.size > 1) {
                        val qPath = Path().apply { moveTo(xOf(pts.first().freqHz), yOf(pts.first().flowPct)); pts.drop(1).forEach { lineTo(xOf(it.freqHz), yOf(it.flowPct)) } }
                        val hPath = Path().apply { moveTo(xOf(pts.first().freqHz), yOf(pts.first().headPct)); pts.drop(1).forEach { lineTo(xOf(it.freqHz), yOf(it.headPct)) } }
                        val pPath = Path().apply { moveTo(xOf(pts.first().freqHz), yOf(pts.first().powerPct)); pts.drop(1).forEach { lineTo(xOf(it.freqHz), yOf(it.powerPct)) } }
                        drawPath(qPath, lab.logicHigh, style = Stroke(3.5f))
                        drawPath(hPath, lab.warningColor, style = Stroke(3.5f))
                        drawPath(pPath, cs.primary, style = Stroke(3.5f))
                    }
                    val xCur = xOf(freq.toDouble())
                    drawLine(cs.onSurfaceVariant, Offset(xCur, pad), Offset(xCur, pad + h), strokeWidth = 2f)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ChartLegendDot(lab.logicHigh, "Flow ${fmt(result.flowAtFreqM3Hr, 1)} m³/h")
                    ChartLegendDot(lab.warningColor, "Head ${fmt(result.headAtFreqM, 1)} m")
                    ChartLegendDot(cs.primary, "P ${fmt(result.powerAtFreqKw, 2)} kW (−${fmt(result.powerSavingPct, 0)}%)")
                }
                Slider(value = freq, onValueChange = { freq = it }, valueRange = 20f..60f, modifier = Modifier.fillMaxWidth().testTag("pump_freq_slider"))
            }
        }
    }

    PumpCard("Rated Pump Point (at 50 Hz)") {
        PumpTwoCol("Flow (m³/h)", qRated, { qRated = it }, "Head (m)", hRated, { hRated = it })
        OutlinedTextField(value = pRated, onValueChange = { pRated = it }, label = { Text("Rated Power (kW)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun PumpCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun PumpTwoCol(lA: String, vA: String, oA: (String) -> Unit, lB: String, vB: String, oB: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = vA, onValueChange = oA, label = { Text(lA, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        OutlinedTextField(value = vB, onValueChange = oB, label = { Text(lB, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PumpMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), modifier = modifier) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PumpWarning(msg: String) {
    val lab = LocalLabColors.current
    Surface(shape = RoundedCornerShape(12.dp), color = lab.warningColor.copy(alpha = 0.12f), border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = "Input warning", tint = lab.warningColor)
            Text(msg, style = MaterialTheme.typography.bodySmall)
        }
    }
}
