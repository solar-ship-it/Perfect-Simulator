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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import com.example.domain.calculators.AnalogFilterPreset
import com.example.domain.calculators.AnalogFilterResponseType
import com.example.domain.calculators.AnalogFilterResult
import com.example.domain.calculators.AnalogFilterTopology
import com.example.domain.calculators.FilterApproximation
import com.example.domain.calculators.FilterOrderOption
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max

private const val ANALOG_FILTER_LAB_KEY = "analog_filter_lab"

@Composable
fun AnalogFilterDesignPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == ANALOG_FILTER_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("audio_sk_butter_1khz") }
    var topologyName by rememberSaveable { mutableStateOf(AnalogFilterTopology.SALLEN_KEY.name) }
    var responseName by rememberSaveable { mutableStateOf(AnalogFilterResponseType.LOW_PASS.name) }
    var approxName by rememberSaveable { mutableStateOf(FilterApproximation.BUTTERWORTH.name) }
    var orderName by rememberSaveable { mutableStateOf(FilterOrderOption.SECOND.name) }

    var cutoffHzText by rememberSaveable { mutableStateOf("1000") }
    var baseCapNfText by rememberSaveable { mutableStateOf("10") }
    var loadResText by rememberSaveable { mutableStateOf("50") }
    var rippleDbText by rememberSaveable { mutableStateOf("0.5") }

    val topology = AnalogFilterTopology.entries.firstOrNull { it.name == topologyName } ?: AnalogFilterTopology.SALLEN_KEY
    val responseType = AnalogFilterResponseType.entries.firstOrNull { it.name == responseName } ?: AnalogFilterResponseType.LOW_PASS
    val approx = FilterApproximation.entries.firstOrNull { it.name == approxName } ?: FilterApproximation.BUTTERWORTH
    val orderOpt = FilterOrderOption.entries.firstOrNull { it.name == orderName } ?: FilterOrderOption.SECOND

    val cutoffHz = (cutoffHzText.toDoubleOrNull() ?: 1000.0).coerceIn(0.1, 100_000_000.0)
    val baseCapNf = (baseCapNfText.toDoubleOrNull() ?: 10.0).coerceIn(0.001, 1_000_000.0)
    val loadResOhm = (loadResText.toDoubleOrNull() ?: 50.0).coerceIn(1.0, 1_000_000.0)
    val rippleDb = (rippleDbText.toDoubleOrNull() ?: 0.5).coerceIn(0.05, 3.0)

    val result = remember(topology, responseType, approx, orderOpt, cutoffHz, baseCapNf, loadResOhm, rippleDb) {
        AnalogFilterEngine.analyze(
            topology = topology,
            responseType = responseType,
            approximation = approx,
            orderOption = orderOpt,
            cutoffHz = cutoffHz,
            baseCapNf = baseCapNf,
            loadResistanceOhm = loadResOhm,
            rippleDb = rippleDb
        )
    }

    fun applyPreset(preset: AnalogFilterPreset) {
        selectedPresetId = preset.id
        topologyName = preset.topology.name
        responseName = preset.responseType.name
        approxName = preset.approximation.name
        orderName = preset.orderOption.name
        cutoffHzText = AnalogFilterEngine.formatInput(preset.cutoffHz)
        baseCapNfText = AnalogFilterEngine.formatInput(preset.baseCapNf)
        loadResText = AnalogFilterEngine.formatInput(preset.loadResistanceOhm)
        rippleDbText = AnalogFilterEngine.formatInput(preset.rippleDb)
    }

    val accentColor = when (result.approximation) {
        FilterApproximation.BUTTERWORTH -> labColors.logicHigh
        FilterApproximation.CHEBYSHEV -> labColors.warningColor
        FilterApproximation.BESSEL -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("analog_filter_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Presets Strip
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Filter Synthesis Presets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = "${approx.shortLabel} ${AnalogFilterEngine.formatFreq(cutoffHz)} ${responseType.shortLabel}"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("af_save_preset_btn")
                ) {
                    Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = "Save custom filter preset",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnalogFilterEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("af_preset_${preset.id}")
                    )
                }
            }
            if (customPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customPresets.forEach { preset ->
                        SavedPresetChipRow(
                            preset = preset,
                            onApply = {
                                val parts = preset.data.split('|')
                                if (parts.size >= 8) {
                                    selectedPresetId = preset.id
                                    topologyName = parts[0]
                                    responseName = parts[1]
                                    approxName = parts[2]
                                    orderName = parts[3]
                                    cutoffHzText = parts[4]
                                    baseCapNfText = parts[5]
                                    loadResText = parts[6]
                                    rippleDbText = parts[7]
                                }
                            },
                            onDelete = { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 2. Topology & Response Chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnalogFilterTopology.entries.forEach { topo ->
                FilterChip(
                    selected = topology == topo,
                    onClick = {
                        topologyName = topo.name
                        if (topo == AnalogFilterTopology.SALLEN_KEY && orderOpt == FilterOrderOption.FIRST) {
                            orderName = FilterOrderOption.SECOND.name
                        } else if (topo == AnalogFilterTopology.PASSIVE_RC) {
                            orderName = FilterOrderOption.FIRST.name
                        } else if (topo == AnalogFilterTopology.PASSIVE_RLC) {
                            orderName = FilterOrderOption.SECOND.name
                        }
                    },
                    label = { Text(topo.shortLabel, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("af_topo_${topo.name.lowercase()}")
                )
            }
            AnalogFilterResponseType.entries.forEach { resp ->
                FilterChip(
                    selected = responseType == resp,
                    onClick = { responseName = resp.name },
                    label = { Text(resp.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("af_resp_${resp.name.lowercase()}")
                )
            }
        }

        // 3. Approximation & Order Chips (when order >= 2)
        if (topology != AnalogFilterTopology.PASSIVE_RC) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterApproximation.entries.forEach { apx ->
                    FilterChip(
                        selected = approx == apx,
                        onClick = { approxName = apx.name },
                        label = { Text(apx.shortLabel, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("af_approx_${apx.name.lowercase()}")
                    )
                }
                if (topology == AnalogFilterTopology.SALLEN_KEY) {
                    listOf(FilterOrderOption.SECOND, FilterOrderOption.FOURTH).forEach { ord ->
                        FilterChip(
                            selected = orderOpt == ord,
                            onClick = { orderName = ord.name },
                            label = { Text("${ord.order}th Ord", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("af_order_${ord.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 4. Hero Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = accentColor.copy(alpha = 0.11f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("af_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${result.effectiveOrder}ST/ND-ORDER ${result.approximation.shortLabel.uppercase(Locale.US)} ${result.topology.shortLabel.uppercase(Locale.US)} ${result.responseType.shortLabel}"
                                .replace("1ST/ND-ORDER", "1ST-ORDER")
                                .replace("2ST/ND-ORDER", "2ND-ORDER")
                                .replace("4ST/ND-ORDER", "4TH-ORDER"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "fc = ${AnalogFilterEngine.formatFreq(result.targetCutoffHz)} (${AnalogFilterEngine.formatNum(result.gainAtCutoffDb, 2)} dB)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.testTag("af_primary_result_text")
                        )
                        val secondLine = if (result.approximation == FilterApproximation.CHEBYSHEV) {
                            "f(-3dB) = ${AnalogFilterEngine.formatFreq(result.actualMinus3DbHz)} • Ripple ${AnalogFilterEngine.formatNum(result.rippleDb, 2)} dB"
                        } else {
                            val stage1 = result.stages.first()
                            "Stage 1 Q = ${AnalogFilterEngine.formatNum(stage1.qFactor, 3)} • ζ = ${AnalogFilterEngine.formatNum(stage1.dampingRatio, 3)}"
                        }
                        Text(
                            text = secondLine,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "ROLL-OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${result.rollOffDbPerDecade} dB/dec",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        CopyIconButton(
                            textToCopy = "${result.effectiveOrder}-order ${result.approximation.shortLabel} ${result.topology.shortLabel} ${result.responseType.label}: fc=${AnalogFilterEngine.formatFreq(result.targetCutoffHz)}, Roll-off=${result.rollOffDbPerDecade} dB/dec, C=${baseCapNfText} nF, Q=${AnalogFilterEngine.formatNum(result.stages.first().qFactor, 3)}",
                            contentDescription = "Copy filter design summary",
                            testTag = "copy_af_result_btn"
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val stopLabel = if (result.responseType == AnalogFilterResponseType.LOW_PASS) "Gain @ 2·fc" else "Gain @ 0.5·fc"
                    AfMetricTile(
                        label = stopLabel,
                        value = "${AnalogFilterEngine.formatNum(result.attenuationAt2xOrHalfFcDb, 1)} dB",
                        modifier = Modifier.weight(1f)
                    )
                    AfMetricTile(
                        label = "Stages",
                        value = "${result.stages.size} (${result.effectiveOrder}th Ord)",
                        modifier = Modifier.weight(1f)
                    )
                    AfMetricTile(
                        label = if (result.minOpAmpGbwHz != null) "Min OpAmp GBW" else "f(-3 dB)",
                        value = if (result.minOpAmpGbwHz != null) {
                            AnalogFilterEngine.formatFreq(result.minOpAmpGbwHz)
                        } else {
                            AnalogFilterEngine.formatFreq(result.actualMinus3DbHz)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 5. Circuit Schematic Preview Card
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
                        Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "Synthesized Topology Schematic",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (result.stages.size > 1) "Stage 1 of ${result.stages.size}" else result.topology.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                FilterSchematicCanvas(
                    result = result,
                    wireColor = MaterialTheme.colorScheme.primary,
                    accentColor = accentColor,
                    secondaryColor = labColors.warningColor,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .testTag("af_schematic_canvas")
                )
            }
        }

        // 6. Bode Magnitude & Phase Plot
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
                            "Frequency Response (Gain dB & Phase °)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "0.05·fc → 20·fc",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilterBodeCanvas(
                    result = result,
                    magColor = accentColor,
                    phaseColor = MaterialTheme.colorScheme.tertiary,
                    gridColor = MaterialTheme.colorScheme.outlineVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .testTag("af_response_canvas")
                )
            }
        }

        // 7. Component BOM per Stage (Ideal + E24 Standard)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("af_stages_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "Synthesized Component Values (Ideal & E24)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                result.stages.forEach { stage ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Stage ${stage.stageIndex}  •  f₀=${AnalogFilterEngine.formatFreq(stage.naturalFreqHz)}  •  Q=${AnalogFilterEngine.formatNum(stage.qFactor, 3)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                            when (result.topology) {
                                AnalogFilterTopology.PASSIVE_RC -> {
                                    Text(
                                        text = "R1 = ${AnalogFilterEngine.formatResistance(stage.r1Ohm)} (E24: ${AnalogFilterEngine.formatResistance(stage.r1E24Ohm)})   •   C1 = ${AnalogFilterEngine.formatCapacitance(stage.c1F)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                                AnalogFilterTopology.PASSIVE_RLC -> {
                                    Text(
                                        text = "R = ${AnalogFilterEngine.formatResistance(stage.r1Ohm)}   •   L = ${AnalogFilterEngine.formatInductance(stage.lH ?: 0.0)}   •   C = ${AnalogFilterEngine.formatCapacitance(stage.c1F)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                                AnalogFilterTopology.SALLEN_KEY -> {
                                    if (result.responseType == AnalogFilterResponseType.LOW_PASS) {
                                        Text(
                                            text = "R1 = R2 = ${AnalogFilterEngine.formatResistance(stage.r1Ohm)} (E24: ${AnalogFilterEngine.formatResistance(stage.r1E24Ohm)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                        Text(
                                            text = "C1 (fb) = ${AnalogFilterEngine.formatCapacitance(stage.c1F)}   •   C2 (gnd) = ${AnalogFilterEngine.formatCapacitance(stage.c2F)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    } else {
                                        Text(
                                            text = "C1 = C2 = ${AnalogFilterEngine.formatCapacitance(stage.c1F)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                        Text(
                                            text = "R1 (fb) = ${AnalogFilterEngine.formatResistance(stage.r1Ohm)} (E24: ${AnalogFilterEngine.formatResistance(stage.r1E24Ohm)})   •   R2 (gnd) = ${AnalogFilterEngine.formatResistance(stage.r2Ohm)} (E24: ${AnalogFilterEngine.formatResistance(stage.r2E24Ohm)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Filter Parameters Input Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "Target Cutoff & Synthesis Constraints",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (topology != AnalogFilterTopology.PASSIVE_RLC) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Seed Cap:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(1.0 to "1 nF", 10.0 to "10 nF", 47.0 to "47 nF", 100.0 to "100 nF", 1000.0 to "1 µF").forEach { (nf, lbl) ->
                            FilterChip(
                                selected = abs(baseCapNf - nf) < 0.05,
                                onClick = { baseCapNfText = AnalogFilterEngine.formatInput(nf) },
                                label = { Text(lbl, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("af_cap_${nf.toInt()}nf")
                            )
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cutoffHzText,
                        onValueChange = { cutoffHzText = it },
                        label = { Text("Cutoff fc (Hz)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("af_input_fc")
                    )

                    if (topology == AnalogFilterTopology.PASSIVE_RLC) {
                        OutlinedTextField(
                            value = loadResText,
                            onValueChange = { loadResText = it },
                            label = { Text("Source / R (Ω)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("af_input_rload")
                        )
                    } else {
                        OutlinedTextField(
                            value = baseCapNfText,
                            onValueChange = { baseCapNfText = it },
                            label = { Text("Base Cap (nF)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("af_input_cap")
                        )
                    }
                }

                if (result.approximation == FilterApproximation.CHEBYSHEV && topology != AnalogFilterTopology.PASSIVE_RC) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = rippleDbText,
                            onValueChange = { rippleDbText = it },
                            label = { Text("Passband Ripple (dB)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.95f).testTag("af_input_ripple")
                        )
                        Slider(
                            value = rippleDb.toFloat().coerceIn(0.1f, 3.0f),
                            onValueChange = { rippleDbText = String.format(Locale.US, "%.2f", it) },
                            valueRange = 0.1f..3.0f,
                            modifier = Modifier.weight(1.2f).testTag("af_slider_ripple")
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Filter Design Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "${approx.shortLabel} ${AnalogFilterEngine.formatFreq(cutoffHz)}" }
                val summary = "${topology.shortLabel} • fc ${AnalogFilterEngine.formatFreq(cutoffHz)} • ${result.rollOffDbPerDecade} dB/dec"
                onSavePreset(
                    ANALOG_FILTER_LAB_KEY,
                    label,
                    summary,
                    "$topologyName|$responseName|$approxName|$orderName|$cutoffHzText|$baseCapNfText|$loadResText|$rippleDbText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun AfMetricTile(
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
private fun FilterSchematicCanvas(
    result: AnalogFilterResult,
    wireColor: Color,
    accentColor: Color,
    secondaryColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val monoStyle = TextStyle(
        color = labelColor,
        fontSize = 10.sp,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold
    )
    val stage = result.stages.firstOrNull() ?: return

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val mainY = h * 0.48f
        val gndY = h * 0.86f
        val stroke = 2.dp.toPx()

        fun drawResBox(cx: Float, cy: Float, boxW: Float = 26.dp.toPx(), boxH: Float = 10.dp.toPx()) {
            drawRect(
                color = secondaryColor.copy(alpha = 0.22f),
                topLeft = Offset(cx - boxW * 0.5f, cy - boxH * 0.5f),
                size = Size(boxW, boxH)
            )
            drawRect(
                color = secondaryColor,
                topLeft = Offset(cx - boxW * 0.5f, cy - boxH * 0.5f),
                size = Size(boxW, boxH),
                style = Stroke(stroke)
            )
        }

        fun drawCapPlatesHorizontal(cx: Float, cy: Float) {
            val gap = 4.dp.toPx()
            val plateH = 14.dp.toPx()
            drawLine(accentColor, Offset(cx - gap, cy - plateH * 0.5f), Offset(cx - gap, cy + plateH * 0.5f), strokeWidth = stroke * 1.2f)
            drawLine(accentColor, Offset(cx + gap, cy - plateH * 0.5f), Offset(cx + gap, cy + plateH * 0.5f), strokeWidth = stroke * 1.2f)
        }

        fun drawCapPlatesVertical(cx: Float, cy: Float) {
            val gap = 4.dp.toPx()
            val plateW = 14.dp.toPx()
            drawLine(accentColor, Offset(cx - plateW * 0.5f, cy - gap), Offset(cx + plateW * 0.5f, cy - gap), strokeWidth = stroke * 1.2f)
            drawLine(accentColor, Offset(cx - plateW * 0.5f, cy + gap), Offset(cx + plateW * 0.5f, cy + gap), strokeWidth = stroke * 1.2f)
        }

        fun drawGnd(cx: Float, topY: Float) {
            drawLine(wireColor, Offset(cx, topY), Offset(cx, topY + 6.dp.toPx()), strokeWidth = stroke)
            val y1 = topY + 6.dp.toPx()
            drawLine(wireColor, Offset(cx - 10.dp.toPx(), y1), Offset(cx + 10.dp.toPx(), y1), strokeWidth = stroke)
            drawLine(wireColor, Offset(cx - 6.dp.toPx(), y1 + 4.dp.toPx()), Offset(cx + 6.dp.toPx(), y1 + 4.dp.toPx()), strokeWidth = stroke)
        }

        fun drawTag(text: String, x: Float, y: Float, color: Color = labelColor) {
            val layout = textMeasurer.measure(text, monoStyle.copy(color = color))
            drawText(layout, topLeft = Offset(x.coerceIn(2f, w - layout.size.width - 2f), y.coerceIn(2f, h - layout.size.height - 2f)))
        }

        when (result.topology) {
            AnalogFilterTopology.SALLEN_KEY -> {
                val vinX = w * 0.07f
                val el1X = w * 0.23f
                val nodeX = w * 0.38f
                val el2X = w * 0.51f
                val opInX = w * 0.64f
                val opOutX = w * 0.80f
                val voutX = w * 0.92f
                val fbY = h * 0.17f

                drawTag("Vin", vinX - 10.dp.toPx(), mainY - 18.dp.toPx(), wireColor)
                drawTag("Vout", voutX - 10.dp.toPx(), mainY - 18.dp.toPx(), wireColor)

                if (result.responseType == AnalogFilterResponseType.LOW_PASS) {
                    // Vin -> R1 -> nodeX -> R2 -> OpAmp+
                    drawLine(wireColor, Offset(vinX, mainY), Offset(el1X - 13.dp.toPx(), mainY), strokeWidth = stroke)
                    drawResBox(el1X, mainY)
                    drawLine(wireColor, Offset(el1X + 13.dp.toPx(), mainY), Offset(el2X - 13.dp.toPx(), mainY), strokeWidth = stroke)
                    drawResBox(el2X, mainY)
                    drawLine(wireColor, Offset(el2X + 13.dp.toPx(), mainY), Offset(opInX, mainY), strokeWidth = stroke)

                    // C1 feedback from nodeX up to fbY and across to opOutX
                    drawLine(wireColor, Offset(nodeX, mainY), Offset(nodeX, fbY), strokeWidth = stroke)
                    drawLine(wireColor, Offset(nodeX, fbY), Offset(w * 0.57f - 4.dp.toPx(), fbY), strokeWidth = stroke)
                    drawCapPlatesHorizontal(w * 0.57f, fbY)
                    drawLine(wireColor, Offset(w * 0.57f + 4.dp.toPx(), fbY), Offset(opOutX + 10.dp.toPx(), fbY), strokeWidth = stroke)
                    drawLine(wireColor, Offset(opOutX + 10.dp.toPx(), fbY), Offset(opOutX + 10.dp.toPx(), mainY), strokeWidth = stroke)

                    // C2 shunt from opInX - 12dp to GND
                    val c2X = opInX - 10.dp.toPx()
                    val c2Y = (mainY + gndY) * 0.5f
                    drawLine(wireColor, Offset(c2X, mainY), Offset(c2X, c2Y - 4.dp.toPx()), strokeWidth = stroke)
                    drawCapPlatesVertical(c2X, c2Y)
                    drawLine(wireColor, Offset(c2X, c2Y + 4.dp.toPx()), Offset(c2X, gndY - 8.dp.toPx()), strokeWidth = stroke)
                    drawGnd(c2X, gndY - 8.dp.toPx())

                    drawTag("R1=${AnalogFilterEngine.formatResistance(stage.r1E24Ohm)}", el1X - 24.dp.toPx(), mainY + 10.dp.toPx(), secondaryColor)
                    drawTag("R2=${AnalogFilterEngine.formatResistance(stage.r2E24Ohm)}", el2X - 24.dp.toPx(), mainY - 22.dp.toPx(), secondaryColor)
                    drawTag("C1=${AnalogFilterEngine.formatCapacitance(stage.c1F)}", w * 0.44f, fbY - 14.dp.toPx(), accentColor)
                    drawTag("C2=${AnalogFilterEngine.formatCapacitance(stage.c2F)}", c2X + 10.dp.toPx(), c2Y - 6.dp.toPx(), accentColor)
                } else {
                    // HPF: Vin -> C1 -> nodeX -> C2 -> OpAmp+
                    drawLine(wireColor, Offset(vinX, mainY), Offset(el1X - 4.dp.toPx(), mainY), strokeWidth = stroke)
                    drawCapPlatesHorizontal(el1X, mainY)
                    drawLine(wireColor, Offset(el1X + 4.dp.toPx(), mainY), Offset(el2X - 4.dp.toPx(), mainY), strokeWidth = stroke)
                    drawCapPlatesHorizontal(el2X, mainY)
                    drawLine(wireColor, Offset(el2X + 4.dp.toPx(), mainY), Offset(opInX, mainY), strokeWidth = stroke)

                    // R1 feedback from nodeX up to fbY and to opOutX
                    drawLine(wireColor, Offset(nodeX, mainY), Offset(nodeX, fbY), strokeWidth = stroke)
                    drawLine(wireColor, Offset(nodeX, fbY), Offset(w * 0.57f - 13.dp.toPx(), fbY), strokeWidth = stroke)
                    drawResBox(w * 0.57f, fbY)
                    drawLine(wireColor, Offset(w * 0.57f + 13.dp.toPx(), fbY), Offset(opOutX + 10.dp.toPx(), fbY), strokeWidth = stroke)
                    drawLine(wireColor, Offset(opOutX + 10.dp.toPx(), fbY), Offset(opOutX + 10.dp.toPx(), mainY), strokeWidth = stroke)

                    // R2 shunt from opInX - 10dp to GND
                    val r2X = opInX - 10.dp.toPx()
                    val r2Y = (mainY + gndY) * 0.5f
                    drawLine(wireColor, Offset(r2X, mainY), Offset(r2X, r2Y - 10.dp.toPx()), strokeWidth = stroke)
                    drawResBox(r2X, r2Y, boxW = 10.dp.toPx(), boxH = 20.dp.toPx())
                    drawLine(wireColor, Offset(r2X, r2Y + 10.dp.toPx()), Offset(r2X, gndY - 8.dp.toPx()), strokeWidth = stroke)
                    drawGnd(r2X, gndY - 8.dp.toPx())

                    drawTag("C1=${AnalogFilterEngine.formatCapacitance(stage.c1F)}", el1X - 24.dp.toPx(), mainY + 12.dp.toPx(), accentColor)
                    drawTag("C2=${AnalogFilterEngine.formatCapacitance(stage.c2F)}", el2X - 24.dp.toPx(), mainY - 22.dp.toPx(), accentColor)
                    drawTag("R1=${AnalogFilterEngine.formatResistance(stage.r1E24Ohm)}", w * 0.44f, fbY - 15.dp.toPx(), secondaryColor)
                    drawTag("R2=${AnalogFilterEngine.formatResistance(stage.r2E24Ohm)}", r2X + 10.dp.toPx(), r2Y - 6.dp.toPx(), secondaryColor)
                }

                // Op-Amp triangle + unity feedback wire
                val triPath = Path().apply {
                    moveTo(opInX, mainY - 16.dp.toPx())
                    lineTo(opInX, mainY + 24.dp.toPx())
                    lineTo(opOutX, mainY + 4.dp.toPx())
                    close()
                }
                drawPath(triPath, color = wireColor.copy(alpha = 0.14f))
                drawPath(triPath, color = wireColor, style = Stroke(stroke, join = StrokeJoin.Round))
                drawTag("+", opInX + 3.dp.toPx(), mainY - 7.dp.toPx(), wireColor)
                drawTag("-", opInX + 3.dp.toPx(), mainY + 8.dp.toPx(), wireColor)

                // Unity buffer line from output down to '-' input
                drawLine(wireColor, Offset(opOutX, mainY + 4.dp.toPx()), Offset(voutX, mainY + 4.dp.toPx()), strokeWidth = stroke)
                val bufY = mainY + 32.dp.toPx()
                drawLine(wireColor, Offset(opOutX + 10.dp.toPx(), mainY + 4.dp.toPx()), Offset(opOutX + 10.dp.toPx(), bufY), strokeWidth = stroke)
                drawLine(wireColor, Offset(opOutX + 10.dp.toPx(), bufY), Offset(opInX - 4.dp.toPx(), bufY), strokeWidth = stroke)
                drawLine(wireColor, Offset(opInX - 4.dp.toPx(), bufY), Offset(opInX - 4.dp.toPx(), mainY + 16.dp.toPx()), strokeWidth = stroke)
                drawLine(wireColor, Offset(opInX - 4.dp.toPx(), mainY + 16.dp.toPx()), Offset(opInX, mainY + 16.dp.toPx()), strokeWidth = stroke)
            }

            AnalogFilterTopology.PASSIVE_RC -> {
                val vinX = w * 0.12f
                val elX = w * 0.36f
                val nodeX = w * 0.60f
                val voutX = w * 0.86f
                val shuntY = (mainY + gndY) * 0.5f

                drawTag("Vin", vinX - 10.dp.toPx(), mainY - 18.dp.toPx(), wireColor)
                drawTag("Vout", voutX - 10.dp.toPx(), mainY - 18.dp.toPx(), wireColor)

                if (result.responseType == AnalogFilterResponseType.LOW_PASS) {
                    drawLine(wireColor, Offset(vinX, mainY), Offset(elX - 13.dp.toPx(), mainY), strokeWidth = stroke)
                    drawResBox(elX, mainY)
                    drawLine(wireColor, Offset(elX + 13.dp.toPx(), mainY), Offset(voutX, mainY), strokeWidth = stroke)

                    drawLine(wireColor, Offset(nodeX, mainY), Offset(nodeX, shuntY - 4.dp.toPx()), strokeWidth = stroke)
                    drawCapPlatesVertical(nodeX, shuntY)
                    drawLine(wireColor, Offset(nodeX, shuntY + 4.dp.toPx()), Offset(nodeX, gndY - 8.dp.toPx()), strokeWidth = stroke)
                    drawGnd(nodeX, gndY - 8.dp.toPx())

                    drawTag("R = ${AnalogFilterEngine.formatResistance(stage.r1E24Ohm)}", elX - 28.dp.toPx(), mainY - 22.dp.toPx(), secondaryColor)
                    drawTag("C = ${AnalogFilterEngine.formatCapacitance(stage.c1F)}", nodeX + 12.dp.toPx(), shuntY - 6.dp.toPx(), accentColor)
                } else {
                    drawLine(wireColor, Offset(vinX, mainY), Offset(elX - 4.dp.toPx(), mainY), strokeWidth = stroke)
                    drawCapPlatesHorizontal(elX, mainY)
                    drawLine(wireColor, Offset(elX + 4.dp.toPx(), mainY), Offset(voutX, mainY), strokeWidth = stroke)

                    drawLine(wireColor, Offset(nodeX, mainY), Offset(nodeX, shuntY - 10.dp.toPx()), strokeWidth = stroke)
                    drawResBox(nodeX, shuntY, boxW = 10.dp.toPx(), boxH = 20.dp.toPx())
                    drawLine(wireColor, Offset(nodeX, shuntY + 10.dp.toPx()), Offset(nodeX, gndY - 8.dp.toPx()), strokeWidth = stroke)
                    drawGnd(nodeX, gndY - 8.dp.toPx())

                    drawTag("C = ${AnalogFilterEngine.formatCapacitance(stage.c1F)}", elX - 28.dp.toPx(), mainY - 22.dp.toPx(), accentColor)
                    drawTag("R = ${AnalogFilterEngine.formatResistance(stage.r1E24Ohm)}", nodeX + 12.dp.toPx(), shuntY - 6.dp.toPx(), secondaryColor)
                }
            }

            AnalogFilterTopology.PASSIVE_RLC -> {
                val vinX = w * 0.10f
                val rX = w * 0.28f
                val elX = w * 0.50f
                val nodeX = w * 0.70f
                val voutX = w * 0.88f
                val shuntY = (mainY + gndY) * 0.5f

                drawTag("Vin", vinX - 10.dp.toPx(), mainY - 18.dp.toPx(), wireColor)
                drawTag("Vout", voutX - 10.dp.toPx(), mainY - 18.dp.toPx(), wireColor)

                drawLine(wireColor, Offset(vinX, mainY), Offset(rX - 13.dp.toPx(), mainY), strokeWidth = stroke)
                drawResBox(rX, mainY)
                drawTag("R=${AnalogFilterEngine.formatResistance(stage.r1Ohm)}", rX - 24.dp.toPx(), mainY - 22.dp.toPx(), secondaryColor)

                if (result.responseType == AnalogFilterResponseType.LOW_PASS) {
                    // Series L, Shunt C
                    drawLine(wireColor, Offset(rX + 13.dp.toPx(), mainY), Offset(elX - 16.dp.toPx(), mainY), strokeWidth = stroke)
                    for (i in 0..2) {
                        val arcX = elX - 16.dp.toPx() + i * 10.6.dp.toPx()
                        drawArc(accentColor, 180f, 180f, false, Offset(arcX, mainY - 5.dp.toPx()), Size(10.6.dp.toPx(), 10.dp.toPx()), style = Stroke(stroke))
                    }
                    drawLine(wireColor, Offset(elX + 16.dp.toPx(), mainY), Offset(voutX, mainY), strokeWidth = stroke)
                    drawTag("L=${AnalogFilterEngine.formatInductance(stage.lH ?: 0.0)}", elX - 24.dp.toPx(), mainY - 22.dp.toPx(), accentColor)

                    drawLine(wireColor, Offset(nodeX, mainY), Offset(nodeX, shuntY - 4.dp.toPx()), strokeWidth = stroke)
                    drawCapPlatesVertical(nodeX, shuntY)
                    drawLine(wireColor, Offset(nodeX, shuntY + 4.dp.toPx()), Offset(nodeX, gndY - 8.dp.toPx()), strokeWidth = stroke)
                    drawGnd(nodeX, gndY - 8.dp.toPx())
                    drawTag("C=${AnalogFilterEngine.formatCapacitance(stage.c1F)}", nodeX + 10.dp.toPx(), shuntY - 6.dp.toPx(), accentColor)
                } else {
                    // Series C, Shunt L
                    drawLine(wireColor, Offset(rX + 13.dp.toPx(), mainY), Offset(elX - 4.dp.toPx(), mainY), strokeWidth = stroke)
                    drawCapPlatesHorizontal(elX, mainY)
                    drawLine(wireColor, Offset(elX + 4.dp.toPx(), mainY), Offset(voutX, mainY), strokeWidth = stroke)
                    drawTag("C=${AnalogFilterEngine.formatCapacitance(stage.c1F)}", elX - 24.dp.toPx(), mainY - 22.dp.toPx(), accentColor)

                    drawLine(wireColor, Offset(nodeX, mainY), Offset(nodeX, shuntY - 12.dp.toPx()), strokeWidth = stroke)
                    for (i in 0..2) {
                        val arcY = shuntY - 12.dp.toPx() + i * 8.dp.toPx()
                        drawArc(accentColor, -90f, 180f, false, Offset(nodeX - 4.dp.toPx(), arcY), Size(8.dp.toPx(), 8.dp.toPx()), style = Stroke(stroke))
                    }
                    drawLine(wireColor, Offset(nodeX, shuntY + 12.dp.toPx()), Offset(nodeX, gndY - 8.dp.toPx()), strokeWidth = stroke)
                    drawGnd(nodeX, gndY - 8.dp.toPx())
                    drawTag("L=${AnalogFilterEngine.formatInductance(stage.lH ?: 0.0)}", nodeX + 10.dp.toPx(), shuntY - 6.dp.toPx(), accentColor)
                }
            }
        }
    }
}

@Composable
private fun FilterBodeCanvas(
    result: AnalogFilterResult,
    magColor: Color,
    phaseColor: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(color = labelColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)

    Canvas(modifier = modifier) {
        val pts = result.sweepPoints
        if (pts.size < 2) return@Canvas

        val padL = 10.dp.toPx()
        val padR = 10.dp.toPx()
        val padT = 14.dp.toPx()
        val padB = 20.dp.toPx()
        val chartW = (size.width - padL - padR).coerceAtLeast(10f)
        val chartH = (size.height - padT - padB).coerceAtLeast(10f)

        val fMin = log10(pts.first().freqHz)
        val fMax = max(log10(pts.last().freqHz), fMin + 0.1)
        val dbMax = 6.0
        val dbMin = -60.0

        for (i in 0..3) {
            val y = padT + chartH * (i / 3f)
            drawLine(gridColor.copy(alpha = 0.45f), Offset(padL, y), Offset(padL + chartW, y), strokeWidth = 1f)
        }

        // -3 dB reference line
        val minus3Y = padT + chartH * (1f - ((-3.01 - dbMin) / (dbMax - dbMin)).toFloat().coerceIn(0f, 1f))
        drawLine(
            color = magColor.copy(alpha = 0.45f),
            start = Offset(padL, minus3Y),
            end = Offset(padL + chartW, minus3Y),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        )

        fun toMagOffset(freqHz: Double, db: Double): Offset {
            val fx = ((log10(freqHz) - fMin) / (fMax - fMin)).toFloat().coerceIn(0f, 1f)
            val fy = ((db - dbMin) / (dbMax - dbMin)).toFloat().coerceIn(0f, 1f)
            return Offset(padL + fx * chartW, padT + chartH * (1f - fy))
        }

        fun toPhaseOffset(freqHz: Double, phaseDeg: Double): Offset {
            val fx = ((log10(freqHz) - fMin) / (fMax - fMin)).toFloat().coerceIn(0f, 1f)
            val fy = ((phaseDeg + 180.0) / 360.0).toFloat().coerceIn(0f, 1f)
            return Offset(padL + fx * chartW, padT + chartH * (1f - fy))
        }

        // Phase trace (dashed)
        val phasePath = Path()
        pts.forEachIndexed { idx, p ->
            val pt = toPhaseOffset(p.freqHz, p.phaseDeg)
            if (idx == 0) phasePath.moveTo(pt.x, pt.y) else phasePath.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = phasePath,
            color = phaseColor.copy(alpha = 0.65f),
            style = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
        )

        // Magnitude trace (solid)
        val magPath = Path()
        pts.forEachIndexed { idx, p ->
            val pt = toMagOffset(p.freqHz, p.magnitudeDb)
            if (idx == 0) magPath.moveTo(pt.x, pt.y) else magPath.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = magPath,
            color = magColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Cutoff frequency crosshair + dot
        val fcPt = toMagOffset(result.targetCutoffHz, result.gainAtCutoffDb)
        drawLine(magColor.copy(alpha = 0.45f), Offset(fcPt.x, padT), Offset(fcPt.x, padT + chartH), strokeWidth = 1.2.dp.toPx())
        drawCircle(magColor, radius = 5.dp.toPx(), center = fcPt)
        drawCircle(Color.White, radius = 2.dp.toPx(), center = fcPt)

        val startLbl = textMeasurer.measure(AnalogFilterEngine.formatFreq(pts.first().freqHz), axisStyle)
        val fcLbl = textMeasurer.measure("fc=${AnalogFilterEngine.formatFreq(result.targetCutoffHz)}", axisStyle.copy(color = magColor))
        val endLbl = textMeasurer.measure(AnalogFilterEngine.formatFreq(pts.last().freqHz), axisStyle)
        val labelY = padT + chartH + 4.dp.toPx()

        drawText(startLbl, topLeft = Offset(padL, labelY))
        drawText(
            fcLbl,
            topLeft = Offset(
                (fcPt.x - fcLbl.size.width * 0.5f).coerceIn(padL + startLbl.size.width + 4f, padL + chartW - endLbl.size.width - fcLbl.size.width - 4f),
                labelY
            )
        )
        drawText(endLbl, topLeft = Offset(padL + chartW - endLbl.size.width, labelY))
    }
}
