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
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.AnalogFilterEngine
import com.example.domain.calculators.BjtBiasEngine
import com.example.domain.calculators.BjtBiasPreset
import com.example.domain.calculators.BjtBiasResult
import com.example.domain.calculators.BjtBiasTopology
import com.example.domain.calculators.BjtOperatingRegion
import com.example.domain.calculators.BjtSolveMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import kotlin.math.max

private const val BJT_LAB_KEY = "bjt_bias_lab"

@Composable
fun BjtBiasPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val myPresets = remember(savedPresets) { savedPresets.filter { it.labKey == BJT_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("div_2n2222_12v") }
    var topologyName by rememberSaveable { mutableStateOf(BjtBiasTopology.VOLTAGE_DIVIDER.name) }
    var solveModeName by rememberSaveable { mutableStateOf(BjtSolveMode.ANALYZE_Q.name) }

    var vccText by rememberSaveable { mutableStateOf("12") }
    var betaText by rememberSaveable { mutableStateOf("150") }
    var vbeText by rememberSaveable { mutableStateOf("0.7") }
    var r1Text by rememberSaveable { mutableStateOf("39000") }
    var r2Text by rememberSaveable { mutableStateOf("8200") }
    var rcText by rememberSaveable { mutableStateOf("2200") }
    var reText by rememberSaveable { mutableStateOf("680") }
    var targetIcText by rememberSaveable { mutableStateOf("2.0") }
    var targetVceText by rememberSaveable { mutableStateOf("6.0") }

    val topology = BjtBiasTopology.entries.firstOrNull { it.name == topologyName } ?: BjtBiasTopology.VOLTAGE_DIVIDER
    val solveMode = BjtSolveMode.entries.firstOrNull { it.name == solveModeName } ?: BjtSolveMode.ANALYZE_Q

    val vcc = (vccText.toDoubleOrNull() ?: 12.0).coerceIn(1.0, 200.0)
    val beta = (betaText.toDoubleOrNull() ?: 150.0).coerceIn(5.0, 1000.0)
    val vbe = (vbeText.toDoubleOrNull() ?: 0.7).coerceIn(0.2, 1.5)
    val r1 = (r1Text.toDoubleOrNull() ?: 39_000.0).coerceIn(10.0, 10_000_000.0)
    val r2 = (r2Text.toDoubleOrNull() ?: 8_200.0).coerceIn(10.0, 10_000_000.0)
    val rc = (rcText.toDoubleOrNull() ?: 2_200.0).coerceIn(1.0, 1_000_000.0)
    val re = (reText.toDoubleOrNull() ?: 680.0).coerceIn(0.0, 1_000_000.0)
    val targetIc = (targetIcText.toDoubleOrNull() ?: 2.0).coerceIn(0.01, 5000.0)
    val targetVce = (targetVceText.toDoubleOrNull() ?: 6.0).coerceIn(0.3, vcc - 0.2)

    val result = remember(topology, solveMode, vcc, beta, vbe, r1, r2, rc, re, targetIc, targetVce) {
        BjtBiasEngine.calculate(
            topology = topology,
            solveMode = solveMode,
            vccV = vcc,
            beta = beta,
            vbeV = vbe,
            r1Ohm = r1,
            r2Ohm = r2,
            rcOhm = rc,
            reOhm = re,
            targetIcMa = targetIc,
            targetVceV = targetVce
        )
    }

    fun applyPreset(preset: BjtBiasPreset) {
        selectedPresetId = preset.id
        topologyName = preset.topology.name
        solveModeName = preset.solveMode.name
        vccText = BjtBiasEngine.formatInput(preset.vccV)
        betaText = BjtBiasEngine.formatInput(preset.beta)
        vbeText = BjtBiasEngine.formatInput(preset.vbeV)
        r1Text = BjtBiasEngine.formatInput(preset.r1Ohm)
        r2Text = BjtBiasEngine.formatInput(preset.r2Ohm)
        rcText = BjtBiasEngine.formatInput(preset.rcOhm)
        reText = BjtBiasEngine.formatInput(preset.reOhm)
        targetIcText = BjtBiasEngine.formatInput(preset.targetIcMa)
        targetVceText = BjtBiasEngine.formatInput(preset.targetVceV)
    }

    val statusColor = when (result.region) {
        BjtOperatingRegion.ACTIVE -> labColors.logicHigh
        BjtOperatingRegion.SATURATION -> labColors.warningColor
        BjtOperatingRegion.CUTOFF -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("bjt_bias_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Presets Strip + Save Custom
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "BJT Biasing Presets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = "BJT ${topology.shortLabel} ${BjtBiasEngine.formatNum(result.icMa, 1)}mA"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("bjt_save_preset_btn")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save custom BJT preset", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BjtBiasEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("bjt_preset_${preset.id}")
                    )
                }
            }
            if (myPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    myPresets.forEach { p ->
                        SavedPresetChipRow(
                            preset = p,
                            onApply = {
                                val parts = p.data.split('|')
                                if (parts.size >= 11) {
                                    topologyName = parts[0]
                                    solveModeName = parts[1]
                                    vccText = parts[2]
                                    betaText = parts[3]
                                    vbeText = parts[4]
                                    r1Text = parts[5]
                                    r2Text = parts[6]
                                    rcText = parts[7]
                                    reText = parts[8]
                                    targetIcText = parts[9]
                                    targetVceText = parts[10]
                                    selectedPresetId = p.id
                                }
                            },
                            onDelete = { onDeletePreset(p.id) }
                        )
                    }
                }
            }
        }

        // 2. Solve Mode & Topology Selectors
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BjtSolveMode.entries.forEach { mode ->
                FilterChip(
                    selected = solveMode == mode,
                    onClick = { solveModeName = mode.name },
                    label = { Text(mode.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("bjt_mode_${mode.name.lowercase()}")
                )
            }
            BjtBiasTopology.entries.forEach { topo ->
                FilterChip(
                    selected = topology == topo,
                    onClick = { topologyName = topo.name },
                    label = { Text(topo.shortLabel, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("bjt_topo_${topo.name.lowercase()}")
                )
            }
        }

        // 3. Hero Q-Point Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = statusColor.copy(alpha = 0.11f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("bjt_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${result.topology.label.uppercase(Locale.US)} • ${result.region.label.uppercase(Locale.US)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Q(VCE=${BjtBiasEngine.formatNum(result.vceV, 2)}V, IC=${BjtBiasEngine.formatNum(result.icMa, 2)}mA)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.testTag("bjt_primary_result_text")
                        )
                        Text(
                            text = "IB=${BjtBiasEngine.formatNum(result.ibUa, 1)}µA • VC=${BjtBiasEngine.formatNum(result.vcV, 2)}V • VB=${BjtBiasEngine.formatNum(result.vbV, 2)}V • VE=${BjtBiasEngine.formatNum(result.veV, 2)}V",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CopyIconButton(
                            textToCopy = "BJT ${result.topology.shortLabel}: VCE=${BjtBiasEngine.formatNum(result.vceV, 2)}V, IC=${BjtBiasEngine.formatNum(result.icMa, 2)}mA, IB=${BjtBiasEngine.formatNum(result.ibUa, 1)}µA, Region=${result.region.label}",
                            contentDescription = "Copy BJT Q-point summary",
                            testTag = "copy_bjt_result_btn"
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "STABILITY S(β)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = BjtBiasEngine.formatNum(result.stabilityFactor, 1),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BjtMetricTile(
                        label = "IC(sat) / VCE(off)",
                        value = "${BjtBiasEngine.formatNum(result.icSatMa, 1)}mA / ${BjtBiasEngine.formatNum(result.vceCutoffV, 1)}V",
                        modifier = Modifier.weight(1f)
                    )
                    BjtMetricTile(
                        label = "PD / Max Swing",
                        value = "${BjtBiasEngine.formatNum(result.powerDissipationMw, 1)}mW / ${BjtBiasEngine.formatNum(result.maxUnclippedVpp, 1)}Vpp",
                        modifier = Modifier.weight(1f)
                    )
                    BjtMetricTile(
                        label = "Av (Byp / Unb)",
                        value = "${BjtBiasEngine.formatNum(result.avBypassed, 0)} / ${BjtBiasEngine.formatNum(result.avUnbypassed, 1)}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. DC Load Line & Collector Characteristic Curve Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "DC Load Line & IC–VCE Curves",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Slope = -1/(RC+RE)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                BjtLoadLineCanvas(
                    result = result,
                    loadLineColor = MaterialTheme.colorScheme.primary,
                    qPointColor = statusColor,
                    curveColor = labColors.currentFlow,
                    gridColor = MaterialTheme.colorScheme.outlineVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .testTag("bjt_load_line_canvas")
                )
            }
        }

        // 5. Synthesized Resistors & Small-Signal Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("bjt_resistors_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Bias Network & Hybrid-π Model", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = {
                            solveModeName = BjtSolveMode.SYNTHESIZE_R.name
                            val centeredVce = (vcc * 0.45).coerceAtLeast(1.0)
                            targetVceText = BjtBiasEngine.formatNum(centeredVce, 2)
                            val res = BjtBiasEngine.calculate(
                                topology = topology,
                                solveMode = BjtSolveMode.SYNTHESIZE_R,
                                vccV = vcc,
                                beta = beta,
                                vbeV = vbe,
                                targetIcMa = targetIc,
                                targetVceV = centeredVce
                            )
                            r1Text = res.r1Ohm.toInt().toString()
                            r2Text = res.r2Ohm.toInt().toString()
                            rcText = res.rcOhm.toInt().toString()
                            reText = res.reOhm.toInt().toString()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("bjt_center_q_btn")
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Center Q", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                val r1Label = if (topology == BjtBiasTopology.VOLTAGE_DIVIDER) "R1" else "RB"
                val rSummary = buildString {
                    append("$r1Label=${AnalogFilterEngine.formatResistance(result.r1Ohm)} (E24: ${AnalogFilterEngine.formatResistance(result.r1E24Ohm)})")
                    if (topology == BjtBiasTopology.VOLTAGE_DIVIDER) {
                        append("  •  R2=${AnalogFilterEngine.formatResistance(result.r2Ohm)} (E24: ${AnalogFilterEngine.formatResistance(result.r2E24Ohm)})")
                    }
                }
                Text(rSummary, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                val cSummary = buildString {
                    append("RC=${AnalogFilterEngine.formatResistance(result.rcOhm)} (E24: ${AnalogFilterEngine.formatResistance(result.rcE24Ohm)})")
                    if (result.reOhm > 0.0) {
                        append("  •  RE=${AnalogFilterEngine.formatResistance(result.reOhm)} (E24: ${AnalogFilterEngine.formatResistance(result.reE24Ohm)})")
                    }
                }
                Text(cSummary, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                Text(
                    text = "gm=${BjtBiasEngine.formatNum(result.gmMs, 1)} mS  •  rπ=${AnalogFilterEngine.formatResistance(result.rpiOhm)}  •  VTH=${BjtBiasEngine.formatNum(result.vthV, 2)} V  •  RTH=${AnalogFilterEngine.formatResistance(result.rthOhm)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 6. Parameters Input Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Supply, Transistor & Network Inputs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vccText,
                        onValueChange = { vccText = it },
                        label = { Text("VCC (V)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bjt_input_vcc")
                    )
                    OutlinedTextField(
                        value = betaText,
                        onValueChange = { betaText = it },
                        label = { Text("Gain β (hFE)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bjt_input_beta")
                    )
                    OutlinedTextField(
                        value = vbeText,
                        onValueChange = { vbeText = it },
                        label = { Text("VBE (V)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f).testTag("bjt_input_vbe")
                    )
                }

                if (solveMode == BjtSolveMode.SYNTHESIZE_R) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetIcText,
                            onValueChange = { targetIcText = it },
                            label = { Text("Target ICQ (mA)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("bjt_input_target_ic")
                        )
                        OutlinedTextField(
                            value = targetVceText,
                            onValueChange = { targetVceText = it },
                            label = { Text("Target VCEQ (V)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("bjt_input_target_vce")
                        )
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = r1Text,
                            onValueChange = { r1Text = it },
                            label = { Text(if (topology == BjtBiasTopology.VOLTAGE_DIVIDER) "R1 (Ω)" else "RB (Ω)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("bjt_input_r1")
                        )
                        if (topology == BjtBiasTopology.VOLTAGE_DIVIDER) {
                            OutlinedTextField(
                                value = r2Text,
                                onValueChange = { r2Text = it },
                                label = { Text("R2 (Ω)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("bjt_input_r2")
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rcText,
                            onValueChange = { rcText = it },
                            label = { Text("RC (Ω)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("bjt_input_rc")
                        )
                        if (topology != BjtBiasTopology.FIXED_BASE) {
                            OutlinedTextField(
                                value = reText,
                                onValueChange = { reText = it },
                                label = { Text("RE (Ω)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("bjt_input_re")
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save BJT Bias Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val trimmed = saveName.trim()
                if (trimmed.isNotEmpty()) {
                    val summary = "${topology.shortLabel} • VCE ${BjtBiasEngine.formatNum(result.vceV, 1)}V, IC ${BjtBiasEngine.formatNum(result.icMa, 1)}mA"
                    val data = "$topologyName|$solveModeName|$vccText|$betaText|$vbeText|$r1Text|$r2Text|$rcText|$reText|$targetIcText|$targetVceText"
                    onSavePreset(BJT_LAB_KEY, trimmed, summary, data)
                }
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun BjtMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BjtLoadLineCanvas(
    result: BjtBiasResult,
    loadLineColor: Color,
    qPointColor: Color,
    curveColor: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(color = labelColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)

    Canvas(modifier = modifier) {
        val padL = 12.dp.toPx()
        val padR = 12.dp.toPx()
        val padT = 16.dp.toPx()
        val padB = 22.dp.toPx()
        val chartW = (size.width - padL - padR).coerceAtLeast(10f)
        val chartH = (size.height - padT - padB).coerceAtLeast(10f)

        val maxVce = max(result.vccV, 1.0)
        val maxIc = max(result.icSatMa, result.icMa * 1.25).coerceAtLeast(0.5) * 1.15

        fun toOffset(vceV: Double, icMa: Double): Offset {
            val fx = (vceV / maxVce).toFloat().coerceIn(0f, 1f)
            val fy = (icMa / maxIc).toFloat().coerceIn(0f, 1f)
            return Offset(padL + fx * chartW, padT + chartH * (1f - fy))
        }

        // Background grid lines
        for (i in 0..3) {
            val y = padT + chartH * (i / 3f)
            drawLine(gridColor.copy(alpha = 0.45f), Offset(padL, y), Offset(padL + chartW, y), strokeWidth = 1f)
        }

        // Family of IB collector characteristic curves (0.5x, 1.0x, 1.5x, 2.0x IBQ)
        val baseIbUa = result.ibUa.coerceAtLeast(5.0)
        listOf(0.5, 1.0, 1.5, 2.0).forEach { mult ->
            val path = Path()
            val steps = 32
            for (s in 0..steps) {
                val v = (s.toDouble() / steps) * maxVce
                val ic = BjtBiasEngine.collectorCurveCurrentMa(v, baseIbUa * mult, result.beta)
                val pt = toOffset(v, ic)
                if (s == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = path,
                color = curveColor.copy(alpha = if (mult == 1.0) 0.72f else 0.30f),
                style = Stroke(width = if (mult == 1.0) 2.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // DC Load Line: (0, icSatMa) -> (vccV, 0)
        val satPt = toOffset(0.0, result.icSatMa)
        val cutPt = toOffset(result.vceCutoffV, 0.0)
        drawLine(
            color = loadLineColor,
            start = satPt,
            end = cutPt,
            strokeWidth = 2.8.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Q-Point crosshairs + glowing dot
        val qPt = toOffset(result.vceV, result.icMa)
        drawLine(
            color = qPointColor.copy(alpha = 0.55f),
            start = Offset(padL, qPt.y),
            end = qPt,
            strokeWidth = 1.3.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
        )
        drawLine(
            color = qPointColor.copy(alpha = 0.55f),
            start = Offset(qPt.x, padT + chartH),
            end = qPt,
            strokeWidth = 1.3.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
        )
        drawCircle(qPointColor, radius = 6.dp.toPx(), center = qPt)
        drawCircle(Color.White, radius = 2.3.dp.toPx(), center = qPt)

        val satLbl = textMeasurer.measure("IC(sat)=${BjtBiasEngine.formatNum(result.icSatMa, 1)}mA", axisStyle.copy(color = loadLineColor))
        val qLbl = textMeasurer.measure("Q(${BjtBiasEngine.formatNum(result.vceV, 1)}V, ${BjtBiasEngine.formatNum(result.icMa, 1)}mA)", axisStyle.copy(color = qPointColor))
        val cutLbl = textMeasurer.measure("VCC=${BjtBiasEngine.formatNum(result.vceCutoffV, 1)}V", axisStyle)

        drawText(satLbl, topLeft = Offset(padL + 2.dp.toPx(), (satPt.y - satLbl.size.height - 2.dp.toPx()).coerceAtLeast(2f)))
        drawText(
            qLbl,
            topLeft = Offset(
                (qPt.x + 8.dp.toPx()).coerceIn(padL, padL + chartW - qLbl.size.width),
                (qPt.y - qLbl.size.height - 6.dp.toPx()).coerceIn(padT, padT + chartH - qLbl.size.height)
            )
        )
        drawText(cutLbl, topLeft = Offset(padL + chartW - cutLbl.size.width, padT + chartH + 4.dp.toPx()))
    }
}
