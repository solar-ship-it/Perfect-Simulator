package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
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
import com.example.domain.calculators.ComponentSensitivity
import com.example.domain.calculators.MonteCarloEngine
import com.example.domain.calculators.MonteCarloResult
import com.example.domain.calculators.MonteCarloTopology
import com.example.domain.calculators.ToleranceComponentParam
import com.example.domain.calculators.ToleranceDistribution
import com.example.domain.model.CircuitProject
import com.example.domain.registry.CircuitTemplates
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private data class EditableToleranceParam(
    val id: String,
    val name: String,
    val nominalText: String,
    val displayUnit: String,
    val displayScale: Double,
    val tolText: String
)

private const val MONTE_CARLO_LAB_KEY = "monte_carlo_lab"

@Composable
fun MonteCarloAnalyzerPane(
    activeProject: CircuitProject = CircuitTemplates.rcLowPassFilter(),
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val labPresets = savedPresets.filter { it.labKey == MONTE_CARLO_LAB_KEY }

    var topologyName by rememberSaveable { mutableStateOf(MonteCarloTopology.VOLTAGE_DIVIDER.name) }
    var distributionName by rememberSaveable { mutableStateOf(ToleranceDistribution.GAUSSIAN_3SIGMA.name) }
    var sampleCount by rememberSaveable { mutableIntStateOf(1000) }
    var seed by rememberSaveable { mutableLongStateOf(42L) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var pendingPresetData by remember { mutableStateOf<String?>(null) }

    val topology = MonteCarloTopology.entries.firstOrNull { it.name == topologyName }
        ?: MonteCarloTopology.VOLTAGE_DIVIDER
    val distribution = ToleranceDistribution.entries.firstOrNull { it.name == distributionName }
        ?: ToleranceDistribution.GAUSSIAN_3SIGMA

    var editableParams by remember(topology, activeProject) {
        val initial = if (topology == MonteCarloTopology.ACTIVE_SCHEMATIC) {
            MonteCarloEngine.extractSchematicParams(activeProject)
        } else {
            MonteCarloEngine.defaultParams(topology)
        }
        mutableStateOf(
            initial.map {
                EditableToleranceParam(
                    id = it.id,
                    name = it.name,
                    nominalText = MonteCarloEngine.formatInput(it.nominalValue),
                    displayUnit = it.displayUnit,
                    displayScale = it.displayScale,
                    tolText = MonteCarloEngine.formatInput(it.tolerancePercent)
                )
            }
        )
    }

    val resolvedParams = remember(editableParams) {
        editableParams.map { p ->
            ToleranceComponentParam(
                id = p.id,
                name = p.name,
                nominalValue = (p.nominalText.toDoubleOrNull() ?: 1.0).coerceAtLeast(1e-6),
                displayUnit = p.displayUnit,
                displayScale = p.displayScale,
                tolerancePercent = (p.tolText.toDoubleOrNull() ?: 5.0).coerceIn(0.0, 50.0)
            )
        }
    }

    val baseResultForLimits = remember(topology, resolvedParams, activeProject) {
        MonteCarloEngine.runAnalysis(
            topology = topology,
            params = resolvedParams,
            runs = 50,
            distribution = distribution,
            seed = 1L,
            activeProject = activeProject
        )
    }

    var lslText by remember(topology, activeProject) {
        val (dLsl, _) = MonteCarloEngine.defaultSpecLimits(topology, baseResultForLimits.nominalValue)
        mutableStateOf(MonteCarloEngine.formatInput(dLsl))
    }
    var uslText by remember(topology, activeProject) {
        val (_, dUsl) = MonteCarloEngine.defaultSpecLimits(topology, baseResultForLimits.nominalValue)
        mutableStateOf(MonteCarloEngine.formatInput(dUsl))
    }

    LaunchedEffect(topology, pendingPresetData) {
        val raw = pendingPresetData ?: return@LaunchedEffect
        val parts = raw.split("|")
        if (parts.size >= 7 && parts[0] == topology.name) {
            distributionName = parts[1]
            sampleCount = parts[2].toIntOrNull() ?: 1000
            seed = parts[3].toLongOrNull() ?: 42L
            lslText = parts[4]
            uslText = parts[5]
            val paramOverrides = parts[6].split(",").mapNotNull { token ->
                val seg = token.split(":")
                if (seg.size == 3) seg[0] to (seg[1] to seg[2]) else null
            }.toMap()
            editableParams = editableParams.map { p ->
                val ov = paramOverrides[p.id]
                if (ov != null) p.copy(nominalText = ov.first, tolText = ov.second) else p
            }
            pendingPresetData = null
        }
    }

    val effectiveRuns = if (topology == MonteCarloTopology.ACTIVE_SCHEMATIC) {
        sampleCount.coerceAtMost(200)
    } else {
        sampleCount
    }

    val result = remember(
        topology,
        resolvedParams,
        effectiveRuns,
        distribution,
        lslText,
        uslText,
        seed,
        activeProject
    ) {
        val parsedLsl = lslText.toDoubleOrNull()
        val parsedUsl = uslText.toDoubleOrNull()
        MonteCarloEngine.runAnalysis(
            topology = topology,
            params = resolvedParams,
            runs = effectiveRuns,
            distribution = distribution,
            lowerSpecLimit = parsedLsl,
            upperSpecLimit = parsedUsl,
            seed = seed,
            activeProject = activeProject,
            binCount = 20
        )
    }

    fun applyGlobalTolerance(tolPct: Double) {
        editableParams = editableParams.map {
            it.copy(tolText = MonteCarloEngine.formatInput(tolPct))
        }
    }

    fun applySpecBandPercent(pct: Double) {
        val nom = result.nominalValue
        if (topology == MonteCarloTopology.WHEATSTONE_BRIDGE && abs(nom) < 1e-6) {
            val halfSpan = pct * 10.0 // mV band e.g. ±50 mV for 5%
            lslText = MonteCarloEngine.formatInput(-halfSpan)
            uslText = MonteCarloEngine.formatInput(halfSpan)
        } else {
            val delta = abs(nom) * (pct / 100.0)
            lslText = MonteCarloEngine.formatInput(nom - delta)
            uslText = MonteCarloEngine.formatInput(nom + delta)
        }
    }

    val yieldColor = when {
        result.yieldPercent >= 99.0 -> labColors.logicHigh
        result.yieldPercent >= 90.0 -> labColors.warningColor
        else -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("monte_carlo_analyzer_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Circuit Topology Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Circuit Model & Target Metric",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        saveName = "${topology.title} ${String.format(Locale.US, "%.0f", result.yieldPercent)}%"
                        showSaveDialog = true
                    },
                    modifier = Modifier.testTag("mc_save_preset_btn")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Monte Carlo preset")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MonteCarloTopology.entries.forEach { topo ->
                    FilterChip(
                        selected = topology == topo,
                        onClick = { topologyName = topo.name },
                        label = { Text(topo.title, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("mc_topology_${topo.name.lowercase()}")
                    )
                }
            }
            if (labPresets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    labPresets.forEach { preset ->
                        SavedPresetChipRow(
                            preset = preset,
                            onApply = {
                                val targetTopo = preset.data.substringBefore("|")
                                if (MonteCarloTopology.entries.any { it.name == targetTopo }) {
                                    pendingPresetData = preset.data
                                    topologyName = targetTopo
                                }
                            },
                            onDelete = { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
            Text(
                text = if (topology == MonteCarloTopology.ACTIVE_SCHEMATIC) {
                    "${activeProject.name} • ${editableParams.size} passive/source components sampled via MNA"
                } else {
                    topology.formulaDesc
                },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 2. Yield & Process Capability Hero Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = yieldColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, yieldColor.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().testTag("mc_yield_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "STATISTICAL YIELD (${result.metricLabel.uppercase(Locale.US)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f%% Yield", result.yieldPercent),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = yieldColor,
                            modifier = Modifier.testTag("mc_yield_percent_text")
                        )
                        Text(
                            text = "${result.passCount} / ${result.totalRuns} PASS • Cpk = ${String.format(Locale.US, "%.2f", result.cpk)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val copyText = buildString {
                            appendLine("Monte Carlo Tolerance Analysis — ${topology.title}")
                            appendLine("Metric: ${result.metricLabel} | Distribution: ${distribution.label} | Runs: ${result.totalRuns}")
                            appendLine("Yield: ${String.format(Locale.US, "%.2f", result.yieldPercent)}% (${result.passCount}/${result.totalRuns} PASS) | Cpk: ${String.format(Locale.US, "%.2f", result.cpk)}")
                            appendLine("Nominal: ${MonteCarloEngine.formatMetric(result.nominalValue, result.unit)} | Mean: ${MonteCarloEngine.formatMetric(result.mean, result.unit)} | σ: ${MonteCarloEngine.formatMetric(result.stdDev, result.unit)}")
                            appendLine("Spec Limits: [$lslText, $uslText] ${result.unit}")
                        }.trim()
                        CopyIconButton(
                            textToCopy = copyText,
                            contentDescription = "Copy Monte Carlo summary",
                            testTag = "copy_mc_result_btn"
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, yieldColor.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "NOMINAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = MonteCarloEngine.formatMetric(result.nominalValue, result.unit),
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
                    McMetricTile(
                        label = "Mean (μ)",
                        value = MonteCarloEngine.formatMetric(result.mean, result.unit),
                        modifier = Modifier.weight(1f)
                    )
                    McMetricTile(
                        label = "Std Dev (σ)",
                        value = MonteCarloEngine.formatMetric(result.stdDev, result.unit),
                        modifier = Modifier.weight(1f)
                    )
                    McMetricTile(
                        label = "WC Range",
                        value = "${MonteCarloEngine.formatInput(result.worstCaseMin)}..${MonteCarloEngine.formatInput(result.worstCaseMax)}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Distribution Histogram + Gaussian PDF + Spec Gate Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "Probability Distribution (${result.totalRuns} trials)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        distribution.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                MonteCarloHistogramCanvas(
                    result = result,
                    passColor = labColors.logicHigh,
                    failColor = labColors.warningColor,
                    curveColor = MaterialTheme.colorScheme.primary,
                    nominalColor = labColors.voltagePositive,
                    gridColor = MaterialTheme.colorScheme.outlineVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .testTag("mc_histogram_canvas")
                )

                // Percentile & Extreme Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "P1: ${MonteCarloEngine.formatMetric(result.p01, result.unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Median: ${MonteCarloEngine.formatMetric(result.median, result.unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "P99: ${MonteCarloEngine.formatMetric(result.p99, result.unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 4. Simulation Sampling Controls & Spec Gate Limits
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Sampling & Specification Limits",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FilledTonalButton(
                        onClick = { seed += 17L },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("mc_rerun_seed_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Re-run with new random seed", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Re-run #$seed", maxLines = 1)
                    }
                }

                // Distribution Selector + Sample Count
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToleranceDistribution.entries.forEach { dist ->
                        FilterChip(
                            selected = distribution == dist,
                            onClick = { distributionName = dist.name },
                            label = { Text(dist.shortLabel, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("mc_dist_${dist.name.lowercase()}")
                        )
                    }
                    listOf(250, 1000, 2500, 5000).forEach { count ->
                        FilterChip(
                            selected = sampleCount == count,
                            onClick = { sampleCount = count },
                            label = { Text("N=$count", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("mc_runs_$count")
                        )
                    }
                }

                // Spec Limit Quick Band + Editable LSL / USL
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Spec Band:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(1.0, 2.0, 5.0, 10.0).forEach { pct ->
                        AssistChip(
                            onClick = { applySpecBandPercent(pct) },
                            label = { Text("±${pct.toInt()}%", maxLines = 1) },
                            modifier = Modifier.testTag("mc_spec_band_${pct.toInt()}")
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lslText,
                        onValueChange = { lslText = it },
                        label = { Text("Lower Spec (${result.unit})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("mc_lsl_input")
                    )
                    OutlinedTextField(
                        value = uslText,
                        onValueChange = { uslText = it },
                        label = { Text("Upper Spec (${result.unit})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("mc_usl_input")
                    )
                }
            }
        }

        // 5. Component Tolerance Inputs
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "Component Tolerances",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "${editableParams.size} parts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Quick global component grade selector
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Set All:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(0.1, 1.0, 5.0, 10.0, 20.0).forEach { tol ->
                        val label = if (tol < 1.0) "±${tol}%" else "±${tol.toInt()}%"
                        AssistChip(
                            onClick = { applyGlobalTolerance(tol) },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("mc_tol_preset_${tol.toString().replace('.', '_')}")
                        )
                    }
                }

                if (editableParams.isEmpty()) {
                    Text(
                        "Active schematic contains no passive R/C or voltage sources to perturb. Switch to a schematic with resistors or capacitors, or select a circuit model above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    editableParams.forEachIndexed { idx, param ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = param.nominalText,
                                onValueChange = { newVal ->
                                    editableParams = editableParams.toMutableList().apply {
                                        this[idx] = param.copy(nominalText = newVal)
                                    }
                                },
                                label = { Text("${param.name} (${param.displayUnit})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1.35f).testTag("mc_param_val_${param.id}")
                            )
                            OutlinedTextField(
                                value = param.tolText,
                                onValueChange = { newTol ->
                                    editableParams = editableParams.toMutableList().apply {
                                        this[idx] = param.copy(tolText = newTol)
                                    }
                                },
                                label = { Text("Tol ±%") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.85f).testTag("mc_param_tol_${param.id}")
                            )
                        }
                    }
                }
            }
        }

        // 6. Sensitivity / Pareto Variance Breakdown
        if (result.sensitivities.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("mc_sensitivity_card")
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Sensitivity Pareto (Variance Contribution)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    result.sensitivities.forEach { item ->
                        SensitivityRow(item = item, accent = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Monte Carlo Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${topology.title} Preset" }
                val summary = "${String.format(Locale.US, "%.1f", result.yieldPercent)}% • $sampleCount runs"
                val paramStr = editableParams.joinToString(",") { "${it.id}:${it.nominalText}:${it.tolText}" }
                val data = "$topologyName|$distributionName|$sampleCount|$seed|$lslText|$uslText|$paramStr"
                onSavePreset(MONTE_CARLO_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun McMetricTile(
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
private fun SensitivityRow(
    item: ComponentSensitivity,
    accent: Color
) {
    val shareFraction = (item.varianceSharePercent / 100.0).toFloat().coerceIn(0f, 1f)
    val signSymbol = if (item.correlationR >= 0.0) "+" else "−"
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${item.name} (±${MonteCarloEngine.formatInput(item.tolerancePercent)}%)",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = String.format(
                    Locale.US,
                    "%.1f%% (r=%s%.2f)",
                    item.varianceSharePercent,
                    signSymbol,
                    abs(item.correlationR)
                ),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(maxOf(shareFraction, 0.02f))
                    .fillMaxHeight()
                    .background(accent, RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun MonteCarloHistogramCanvas(
    result: MonteCarloResult,
    passColor: Color,
    failColor: Color,
    curveColor: Color,
    nominalColor: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(
        color = labelColor,
        fontSize = 10.sp,
        fontFamily = JetBrainsMonoFontFamily
    )

    Canvas(modifier = modifier) {
        val bins = result.histogramBins
        if (bins.isEmpty()) return@Canvas

        val padLeft = 10.dp.toPx()
        val padRight = 10.dp.toPx()
        val padTop = 14.dp.toPx()
        val padBottom = 22.dp.toPx()
        val chartW = (size.width - padLeft - padRight).coerceAtLeast(10f)
        val chartH = (size.height - padTop - padBottom).coerceAtLeast(10f)

        val xMin = bins.first().low
        val xMax = bins.last().high
        val xSpan = (xMax - xMin).coerceAtLeast(1e-12)
        val maxCount = max(bins.maxOf { it.count }, 1)

        // Subtle horizontal grid lines
        for (i in 0..3) {
            val y = padTop + chartH * (i / 3f)
            drawLine(
                color = gridColor.copy(alpha = 0.4f),
                start = Offset(padLeft, y),
                end = Offset(padLeft + chartW, y),
                strokeWidth = 1f
            )
        }

        // Draw histogram bars
        val barSlotW = chartW / bins.size.toFloat()
        val barGap = (barSlotW * 0.14f).coerceIn(1f, 4f)
        bins.forEachIndexed { idx, bin ->
            val normH = bin.count.toFloat() / maxCount.toFloat()
            val barH = normH * chartH
            val bx = padLeft + idx * barSlotW + barGap * 0.5f
            val by = padTop + chartH - barH
            val bw = (barSlotW - barGap).coerceAtLeast(2f)
            val color = if (bin.withinSpec) passColor else failColor
            drawRoundRect(
                color = color.copy(alpha = 0.78f),
                topLeft = Offset(bx, by),
                size = Size(bw, barH),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }

        // Draw Gaussian PDF envelope scaled to peak bar height
        if (result.stdDev > 1e-12) {
            val binWidth = bins.first().high - bins.first().low
            val pdfPeak = MonteCarloEngine.gaussianPdf(result.mean, result.mean, result.stdDev) *
                result.totalRuns * binWidth
            val scaleMax = max(maxCount.toDouble(), pdfPeak)
            val path = Path()
            val steps = 64
            for (s in 0..steps) {
                val frac = s / steps.toFloat()
                val xVal = xMin + frac * xSpan
                val expectedCount = MonteCarloEngine.gaussianPdf(xVal, result.mean, result.stdDev) *
                    result.totalRuns * binWidth
                val px = padLeft + frac * chartW
                val py = (padTop + chartH - ((expectedCount / scaleMax).toFloat() * chartH))
                    .coerceIn(padTop, padTop + chartH)
                if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = curveColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        fun valueToX(v: Double): Float {
            val f = ((v - xMin) / xSpan).toFloat().coerceIn(0f, 1f)
            return padLeft + f * chartW
        }

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

        // LSL & USL dashed lines
        if (result.lowerSpecLimit in xMin..xMax) {
            val lx = valueToX(result.lowerSpecLimit)
            drawLine(
                color = failColor,
                start = Offset(lx, padTop),
                end = Offset(lx, padTop + chartH),
                strokeWidth = 2.dp.toPx(),
                pathEffect = dashEffect
            )
        }
        if (result.upperSpecLimit in xMin..xMax) {
            val ux = valueToX(result.upperSpecLimit)
            drawLine(
                color = failColor,
                start = Offset(ux, padTop),
                end = Offset(ux, padTop + chartH),
                strokeWidth = 2.dp.toPx(),
                pathEffect = dashEffect
            )
        }

        // Nominal vertical marker
        if (result.nominalValue in xMin..xMax) {
            val nx = valueToX(result.nominalValue)
            drawLine(
                color = nominalColor,
                start = Offset(nx, padTop),
                end = Offset(nx, padTop + chartH),
                strokeWidth = 1.6.dp.toPx()
            )
        }

        // Bottom X-axis labels (Min, Mean, Max)
        val minLbl = textMeasurer.measure(MonteCarloEngine.formatMetric(xMin, result.unit), axisStyle)
        val midLbl = textMeasurer.measure(MonteCarloEngine.formatMetric(result.mean, result.unit), axisStyle)
        val maxLbl = textMeasurer.measure(MonteCarloEngine.formatMetric(xMax, result.unit), axisStyle)
        val labelY = padTop + chartH + 4.dp.toPx()

        drawText(minLbl, topLeft = Offset(padLeft, labelY))
        drawText(
            midLbl,
            topLeft = Offset(
                (padLeft + chartW * 0.5f - midLbl.size.width * 0.5f)
                    .coerceIn(padLeft + minLbl.size.width + 6f, padLeft + chartW - maxLbl.size.width - midLbl.size.width - 6f),
                labelY
            )
        )
        drawText(maxLbl, topLeft = Offset(padLeft + chartW - maxLbl.size.width, labelY))
    }
}
