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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.ThreePhaseUnbalanceEngine
import com.example.domain.calculators.ThreePhaseUnbalanceEngine.BranchCircuitItem
import com.example.domain.calculators.ThreePhaseUnbalanceEngine.UnbalanceTab
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.hypot
import kotlin.math.max

private const val UNBALANCE_LAB_KEY = "three_phase_unbalance_lab"

@Composable
fun ThreePhaseUnbalanceLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(UnbalanceTab.PHASOR_NEUTRAL.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && UnbalanceTab.entries.any { it.name == hint }) {
            tabName = hint
        }
    }
    val activeTab = UnbalanceTab.entries.firstOrNull { it.name == tabName } ?: UnbalanceTab.PHASOR_NEUTRAL
    val labPresets = savedPresets.filter { it.labKey == UNBALANCE_LAB_KEY }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("three_phase_unbalance_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UnbalanceTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("unbal_tab_${tab.name.lowercase()}")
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
                UnbalanceTab.PHASOR_NEUTRAL -> PhasorNeutralSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("UNBAL|") },
                    initialPrefill = initialPrefill,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                UnbalanceTab.LOAD_BALANCER -> LoadBalancerSubPane(
                    onReportSnapshot = onReportSnapshot
                )
                UnbalanceTab.NEUTRAL_SIZING -> NeutralSizingSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("NSIZE|") },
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
private fun PhasorNeutralSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var vllText by rememberSaveable { mutableStateOf("400") }
    var kwAText by rememberSaveable { mutableStateOf("22") }
    var kwBText by rememberSaveable { mutableStateOf("14") }
    var kwCText by rememberSaveable { mutableStateOf("18") }
    var pfAText by rememberSaveable { mutableStateOf("0.88") }
    var pfBText by rememberSaveable { mutableStateOf("0.92") }
    var pfCText by rememberSaveable { mutableStateOf("0.86") }
    var thd3Text by rememberSaveable { mutableStateOf("18") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        initialPrefill["phaseKw"]?.takeIf { it.isNotBlank() }?.let { kw ->
            kwAText = kw
            kwBText = kw
            kwCText = kw
        }
    }

    val res = remember(vllText, kwAText, kwBText, kwCText, pfAText, pfBText, pfCText, thd3Text) {
        ThreePhaseUnbalanceEngine.computePhasorNeutral(
            vll = vllText.toDoubleOrNull() ?: 0.0,
            kwA = kwAText.toDoubleOrNull() ?: 0.0,
            kwB = kwBText.toDoubleOrNull() ?: 0.0,
            kwC = kwCText.toDoubleOrNull() ?: 0.0,
            pfA = pfAText.toDoubleOrNull() ?: 0.9,
            pfB = pfBText.toDoubleOrNull() ?: 0.9,
            pfC = pfCText.toDoubleOrNull() ?: 0.9,
            thd3Pct = thd3Text.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Phase Currents" to "L1=${ThreePhaseUnbalanceEngine.formatNum(res.iaRms, 1)}A • L2=${ThreePhaseUnbalanceEngine.formatNum(res.ibRms, 1)}A • L3=${ThreePhaseUnbalanceEngine.formatNum(res.icRms, 1)}A",
                    "Neutral Current" to "${ThreePhaseUnbalanceEngine.formatNum(res.inTotalRmsA, 1)} A (I_fund=${ThreePhaseUnbalanceEngine.formatNum(res.inFundamentalA, 1)}A, 3H=${ThreePhaseUnbalanceEngine.formatNum(res.inTriplen3A, 1)}A)",
                    "Unbalance" to "${ThreePhaseUnbalanceEngine.formatNum(res.unbalancePct, 1)}%",
                    "Neutral Sizing" to res.neutralSizingRecommendation
                ),
                "I_N = √(|I_A + I_B + I_C|² + (3·I_3)²)"
            )
        }
    }

    UnbalPresetHeader("Load & Harmonic Presets", "unbal_save_preset_btn") {
        saveName = "${kwAText}/${kwBText}/${kwCText}kW"
        showSaveDialog = true
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ThreePhaseUnbalanceEngine.unbalancePresets.forEach { p ->
            AssistChip(
                onClick = {
                    vllText = p.vll.toInt().toString()
                    kwAText = p.kwA.toString(); kwBText = p.kwB.toString(); kwCText = p.kwC.toString()
                    pfAText = p.pfA.toString(); pfBText = p.pfB.toString(); pfCText = p.pfC.toString()
                    thd3Text = p.thd3Pct.toInt().toString()
                },
                label = { Text(p.label, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("unbal_preset_${p.id}")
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
                            vllText = parts[1]; kwAText = parts[2]; kwBText = parts[3]; kwCText = parts[4]
                            pfAText = parts[5]; pfBText = parts[6]; pfCText = parts[7]; thd3Text = parts[8]
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnbalNumField(kwAText, { kwAText = it }, "L1 Load (kW)", Modifier.weight(1f).testTag("unbal_kwa_input"))
        UnbalNumField(kwBText, { kwBText = it }, "L2 Load (kW)", Modifier.weight(1f).testTag("unbal_kwb_input"))
        UnbalNumField(kwCText, { kwCText = it }, "L3 Load (kW)", Modifier.weight(1f).testTag("unbal_kwc_input"))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnbalNumField(pfAText, { pfAText = it }, "PF L1", Modifier.weight(1f))
        UnbalNumField(pfBText, { pfBText = it }, "PF L2", Modifier.weight(1f))
        UnbalNumField(pfCText, { pfCText = it }, "PF L3", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnbalNumField(vllText, { vllText = it }, "Line V_LL (V)", Modifier.weight(1f))
        UnbalNumField(thd3Text, { thd3Text = it }, "3rd Harm (%)", Modifier.weight(1f).testTag("unbal_thd3_input"))
    }

    if (res.isValid) {
        val maxPh = max(res.iaRms, max(res.ibRms, res.icRms))
        val accent = when {
            res.inTotalRmsA > maxPh -> labColors.faultColor
            res.unbalancePct > 15.0 -> labColors.warningColor
            else -> labColors.voltagePositive
        }
        val copyText = "3φ Unbalance @ ${vllText}V: I_A=${ThreePhaseUnbalanceEngine.formatNum(res.iaRms, 1)}A, I_B=${ThreePhaseUnbalanceEngine.formatNum(res.ibRms, 1)}A, I_C=${ThreePhaseUnbalanceEngine.formatNum(res.icRms, 1)}A -> Neutral I_N=${ThreePhaseUnbalanceEngine.formatNum(res.inTotalRmsA, 1)}A (Unbalance ${ThreePhaseUnbalanceEngine.formatNum(res.unbalancePct, 1)}%), ${res.neutralSizingRecommendation}"

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("unbal_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TOTAL TRUE-RMS NEUTRAL CURRENT (I_N)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${ThreePhaseUnbalanceEngine.formatNum(res.inTotalRmsA, 1)} A",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("unbal_neutral_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy 3-phase neutral result", "copy_unbal_btn")
                }

                // Phasor Vector Diagram Canvas
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().height(132.dp)
                ) {
                    val colA = labColors.faultColor
                    val colB = labColors.warningColor
                    val colC = labColors.voltagePositive
                    val colN = labColors.logicHigh
                    val gridCol = MaterialTheme.colorScheme.outlineVariant
                    Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val radius = (minOf(size.width, size.height) / 2f - 6f).coerceAtLeast(24f)
                        drawCircle(color = gridCol, radius = radius, center = Offset(cx, cy), style = Stroke(width = 1.5f))
                        drawCircle(color = gridCol.copy(alpha = 0.5f), radius = radius * 0.5f, center = Offset(cx, cy), style = Stroke(width = 1f))
                        drawLine(gridCol, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 1f)
                        drawLine(gridCol, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 1f)

                        val maxMag = listOf(
                            hypot(res.iaVec.first, res.iaVec.second),
                            hypot(res.ibVec.first, res.ibVec.second),
                            hypot(res.icVec.first, res.icVec.second),
                            hypot(res.inVec.first, res.inVec.second)
                        ).maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

                        fun drawPhasor(vec: Pair<Double, Double>, color: Color, dashed: Boolean = false) {
                            val ex = cx + (vec.first / maxMag).toFloat() * radius
                            val ey = cy - (vec.second / maxMag).toFloat() * radius
                            drawLine(
                                color = color,
                                start = Offset(cx, cy),
                                end = Offset(ex, ey),
                                strokeWidth = if (dashed) 3.5f else 4.5f,
                                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
                            )
                            drawCircle(color = color, radius = 4.5f, center = Offset(ex, ey))
                        }
                        drawPhasor(res.iaVec, colA)
                        drawPhasor(res.ibVec, colB)
                        drawPhasor(res.icVec, colC)
                        drawPhasor(res.inVec, colN, dashed = true)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnbalMetricTile("L1 / L2 / L3", "${res.iaRms.toInt()}/${res.ibRms.toInt()}/${res.icRms.toInt()} A", Modifier.weight(1.3f))
                    UnbalMetricTile("Unbalance", "${ThreePhaseUnbalanceEngine.formatNum(res.unbalancePct, 1)}%", Modifier.weight(0.9f))
                    UnbalMetricTile("I_3H Sum", "${ThreePhaseUnbalanceEngine.formatNum(res.inTriplen3A, 1)} A", Modifier.weight(1f))
                }
                CopyableMonoRow("Neutral Rule", "${res.neutralSizingRecommendation} • I_0 = ${ThreePhaseUnbalanceEngine.formatNum(res.zeroSeqI0A, 1)} A")
                if (res.warning.isNotBlank()) UnbalWarningBanner(res.warning, accent)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            onHandoffToLab(
                                "busbar_tray_lab",
                                mapOf("tab" to "BUSBAR", "currentA" to ThreePhaseUnbalanceEngine.formatNum(maxPh, 0))
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("handoff_unbal_to_busbar_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Size Busbar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            onHandoffToLab(
                                "motor_vfd_cable_lab",
                                mapOf("tab" to "CABLE", "currentA" to ThreePhaseUnbalanceEngine.formatNum(maxPh, 0))
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("handoff_unbal_to_cable_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Feeder Cable", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    } else {
        UnbalWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Unbalance Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "3φ ${kwAText}/${kwBText}/${kwCText}kW" }
                val summary = if (res.isValid) "I_N = ${ThreePhaseUnbalanceEngine.formatNum(res.inTotalRmsA, 1)} A • ${ThreePhaseUnbalanceEngine.formatNum(res.unbalancePct, 1)}%" else clean
                onSavePreset(UNBALANCE_LAB_KEY, clean, summary, "UNBAL|$vllText|$kwAText|$kwBText|$kwCText|$pfAText|$pfBText|$pfCText|$thd3Text")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun LoadBalancerSubPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val labColors = LocalLabColors.current
    var c1Text by rememberSaveable { mutableStateOf("9.5") }
    var c2Text by rememberSaveable { mutableStateOf("8.0") }
    var c3Text by rememberSaveable { mutableStateOf("6.5") }
    var c4Text by rememberSaveable { mutableStateOf("4.0") }
    var c5Text by rememberSaveable { mutableStateOf("5.5") }
    var c6Text by rememberSaveable { mutableStateOf("3.5") }

    val circuits = remember(c1Text, c2Text, c3Text, c4Text, c5Text, c6Text) {
        listOf(
            BranchCircuitItem("C1 HVAC", c1Text.toDoubleOrNull() ?: 0.0, 0),
            BranchCircuitItem("C2 Lighting", c2Text.toDoubleOrNull() ?: 0.0, 0),
            BranchCircuitItem("C3 Sockets", c3Text.toDoubleOrNull() ?: 0.0, 0),
            BranchCircuitItem("C4 Server", c4Text.toDoubleOrNull() ?: 0.0, 1),
            BranchCircuitItem("C5 Pantry", c5Text.toDoubleOrNull() ?: 0.0, 1),
            BranchCircuitItem("C6 Aux", c6Text.toDoubleOrNull() ?: 0.0, 2)
        )
    }
    val res = remember(circuits) { ThreePhaseUnbalanceEngine.balanceBranchCircuits(400.0, circuits) }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Before Balance" to "I_N = ${ThreePhaseUnbalanceEngine.formatNum(res.beforeNeutralA, 1)} A (${ThreePhaseUnbalanceEngine.formatNum(res.beforeUnbalancePct, 1)}%)",
                    "After Balance" to "I_N = ${ThreePhaseUnbalanceEngine.formatNum(res.afterNeutralA, 1)} A (${ThreePhaseUnbalanceEngine.formatNum(res.afterUnbalancePct, 1)}%)",
                    "Neutral Reduction" to "${ThreePhaseUnbalanceEngine.formatNum(res.reductionPct, 0)}% drop"
                ),
                "LPT Greedy 3-Phase Load Partitioning"
            )
        }
    }

    Text("Single-Phase Branch Circuits (Initial: C1-C3 on L1, C4-C5 on L2, C6 on L3)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnbalNumField(c1Text, { c1Text = it }, "C1 (L1 kW)", Modifier.weight(1f).testTag("bal_c1_input"))
        UnbalNumField(c2Text, { c2Text = it }, "C2 (L1 kW)", Modifier.weight(1f))
        UnbalNumField(c3Text, { c3Text = it }, "C3 (L1 kW)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnbalNumField(c4Text, { c4Text = it }, "C4 (L2 kW)", Modifier.weight(1f))
        UnbalNumField(c5Text, { c5Text = it }, "C5 (L2 kW)", Modifier.weight(1f))
        UnbalNumField(c6Text, { c6Text = it }, "C6 (L3 kW)", Modifier.weight(1f))
    }

    if (res.isValid) {
        val accent = labColors.voltagePositive
        val copyText = "Balanced 3φ SMDB: Before I_N=${ThreePhaseUnbalanceEngine.formatNum(res.beforeNeutralA, 1)}A -> After I_N=${ThreePhaseUnbalanceEngine.formatNum(res.afterNeutralA, 1)}A (-${ThreePhaseUnbalanceEngine.formatNum(res.reductionPct, 0)}%), L1=${ThreePhaseUnbalanceEngine.formatNum(res.afterKw.first, 1)}kW, L2=${ThreePhaseUnbalanceEngine.formatNum(res.afterKw.second, 1)}kW, L3=${ThreePhaseUnbalanceEngine.formatNum(res.afterKw.third, 1)}kW"
        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("bal_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("NEUTRAL CURRENT REDUCTION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${ThreePhaseUnbalanceEngine.formatNum(res.beforeNeutralA, 1)} A → ${ThreePhaseUnbalanceEngine.formatNum(res.afterNeutralA, 1)} A (-${res.reductionPct.toInt()}%)",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("bal_reduction_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy load balancing plan", "copy_bal_btn")
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnbalMetricTile("L1 Balanced", "${ThreePhaseUnbalanceEngine.formatNum(res.afterKw.first, 1)} kW", Modifier.weight(1f))
                    UnbalMetricTile("L2 Balanced", "${ThreePhaseUnbalanceEngine.formatNum(res.afterKw.second, 1)} kW", Modifier.weight(1f))
                    UnbalMetricTile("L3 Balanced", "${ThreePhaseUnbalanceEngine.formatNum(res.afterKw.third, 1)} kW", Modifier.weight(1f))
                }

                if (res.reassignments.isNotEmpty()) {
                    Text("Recommended Phase Moves:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    res.reassignments.forEach { move ->
                        Text("• $move", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun NeutralSizingSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val labColors = LocalLabColors.current
    var maxPhaseText by rememberSaveable { mutableStateOf("80") }
    var neutralText by rememberSaveable { mutableStateOf("92") }
    var triplenText by rememberSaveable { mutableStateOf("35") }
    var phaseMm2Text by rememberSaveable { mutableStateOf("25") }
    var lengthText by rememberSaveable { mutableStateOf("45") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        initialPrefill["currentA"]?.takeIf { it.isNotBlank() }?.let { maxPhaseText = it }
    }

    val res = remember(maxPhaseText, neutralText, triplenText, phaseMm2Text, lengthText) {
        ThreePhaseUnbalanceEngine.computeNeutralSizing(
            maxPhaseA = maxPhaseText.toDoubleOrNull() ?: 0.0,
            neutralA = neutralText.toDoubleOrNull() ?: 0.0,
            triplenPct = triplenText.toDoubleOrNull() ?: 0.0,
            phaseMm2 = phaseMm2Text.toDoubleOrNull() ?: 0.0,
            lengthM = lengthText.toDoubleOrNull() ?: 0.0
        )
    }

    LaunchedEffect(res) {
        if (res.isValid) {
            onReportSnapshot(
                listOf(
                    "Breaker Spec" to res.breakerRecommendation,
                    "Min Neutral Size" to "${res.minNeutralMm2} mm² Cu",
                    "Harmonic Derate" to "K_harm = ${ThreePhaseUnbalanceEngine.formatNum(res.harmonicDeratingFactor, 2)}",
                    "Neutral V-Drop" to "${ThreePhaseUnbalanceEngine.formatNum(res.neutralVoltageDropV, 2)} V"
                ),
                "IEC 60364-5-52 Neutral & Triplen Sizing"
            )
        }
    }

    UnbalPresetHeader("Saved Sizing Presets", "nsize_save_preset_btn") {
        saveName = "${maxPhaseText}A / N=${neutralText}A"
        showSaveDialog = true
    }

    if (savedPresets.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            savedPresets.forEach { sp ->
                SavedPresetChipRow(
                    preset = sp,
                    onApply = {
                        val parts = sp.data.split("|")
                        if (parts.size >= 6) {
                            maxPhaseText = parts[1]; neutralText = parts[2]; triplenText = parts[3]
                            phaseMm2Text = parts[4]; lengthText = parts[5]
                        }
                    },
                    onDelete = { onDeletePreset(sp.id) }
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnbalNumField(maxPhaseText, { maxPhaseText = it }, "Max Phase (A)", Modifier.weight(1f).testTag("nsize_phase_input"))
        UnbalNumField(neutralText, { neutralText = it }, "Neutral (A)", Modifier.weight(1f).testTag("nsize_neutral_input"))
        UnbalNumField(triplenText, { triplenText = it }, "3rd Harm (%)", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnbalNumField(phaseMm2Text, { phaseMm2Text = it }, "Phase (mm²)", Modifier.weight(1f))
        UnbalNumField(lengthText, { lengthText = it }, "Run Len (m)", Modifier.weight(1f))
    }

    if (res.isValid) {
        val accent = if (res.warning.isNotBlank()) labColors.warningColor else labColors.voltagePositive
        val copyText = "Neutral Sizing: ${res.breakerRecommendation}, Min Neutral=${res.minNeutralMm2} mm² Cu (K_harm=${ThreePhaseUnbalanceEngine.formatNum(res.harmonicDeratingFactor, 2)}), Neutral Drop=${ThreePhaseUnbalanceEngine.formatNum(res.neutralVoltageDropV, 2)} V"
        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(containerColor = accent.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth().testTag("nsize_result_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("RECOMMENDED NEUTRAL CONDUCTOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${res.minNeutralMm2} mm² Cu • K=${ThreePhaseUnbalanceEngine.formatNum(res.harmonicDeratingFactor, 2)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("nsize_mm2_text")
                        )
                    }
                    CopyIconButton(copyText, "Copy neutral sizing result", "copy_nsize_btn")
                }

                CopyableMonoRow("Breaker Pole Spec", res.breakerRecommendation)
                CopyableMonoRow("Neutral Voltage Drop", "${ThreePhaseUnbalanceEngine.formatNum(res.neutralVoltageDropV, 2)} V over ${lengthText} m")
                if (res.warning.isNotBlank()) UnbalWarningBanner(res.warning, accent)

                FilledTonalButton(
                    onClick = {
                        onHandoffToLab("busbar_tray_lab", mapOf("tab" to "THERMAL_DERATE", "currentA" to neutralText))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("handoff_nsize_to_therm_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Check Thermal Derating @ ${neutralText} A", maxLines = 1)
                }
            }
        }
    } else {
        UnbalWarningBanner(res.warning, labColors.faultColor)
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Neutral Sizing Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "N=${neutralText}A" }
                val summary = if (res.isValid) "${res.minNeutralMm2} mm² • ${res.breakerRecommendation.take(12)}" else clean
                onSavePreset(UNBALANCE_LAB_KEY, clean, summary, "NSIZE|$maxPhaseText|$neutralText|$triplenText|$phaseMm2Text|$lengthText")
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun UnbalPresetHeader(title: String, saveTag: String, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onSave, modifier = Modifier.minimumInteractiveComponentSize().testTag(saveTag)) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save preset")
        }
    }
}

@Composable
private fun UnbalNumField(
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
private fun UnbalMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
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
private fun UnbalWarningBanner(text: String, color: Color) {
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
