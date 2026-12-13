package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.simulation.MonteCarloDistType
import com.example.simulation.MonteCarloDomain
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.ui.theme.LocalLabColors
import kotlin.math.abs

private val TOLERANCE_PRESETS = listOf(1.0, 2.0, 5.0, 10.0)
private val RUN_COUNT_PRESETS = listOf(50, 100, 250)

@Composable
fun MonteCarloScopePanel(
    simulationResult: SimulationResult?,
    nodeLabels: Map<Int, String>,
    ch1Node: Int,
    simConfig: SimulationConfig,
    onUpdateSimConfig: ((SimulationConfig) -> Unit)?,
    onRunMode: (SimulationMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var selectedDomain by remember(simConfig.mcDomain) { mutableStateOf(simConfig.mcDomain) }
    var selectedTolPct by remember(simConfig.mcDefaultTolerancePct) { mutableDoubleStateOf(simConfig.mcDefaultTolerancePct) }
    var selectedRuns by remember(simConfig.mcRuns) { mutableIntStateOf(simConfig.mcRuns) }
    var selectedDist by remember(simConfig.mcDistribution) { mutableStateOf(simConfig.mcDistribution) }
    var lslText by remember(simConfig.mcSpecMin) { mutableStateOf(simConfig.mcSpecMin?.let { formatMcInput(it) } ?: "") }
    var uslText by remember(simConfig.mcSpecMax) { mutableStateOf(simConfig.mcSpecMax?.let { formatMcInput(it) } ?: "") }

    fun applyConfigAndRun(
        domain: MonteCarloDomain = selectedDomain,
        tolPct: Double = selectedTolPct,
        runs: Int = selectedRuns,
        dist: MonteCarloDistType = selectedDist,
        clearSpec: Boolean = false
    ) {
        if (clearSpec) {
            lslText = ""
            uslText = ""
        }
        val specMin = if (clearSpec) null else lslText.trim().toDoubleOrNull()
        val specMax = if (clearSpec) null else uslText.trim().toDoubleOrNull()
        onUpdateSimConfig?.invoke(
            simConfig.copy(
                mode = SimulationMode.MONTE_CARLO,
                mcDomain = domain,
                mcDefaultTolerancePct = tolPct,
                mcRuns = runs,
                mcDistribution = dist,
                mcTargetNode = ch1Node,
                mcSpecMin = specMin,
                mcSpecMax = specMax
            )
        )
        onRunMode(SimulationMode.MONTE_CARLO)
    }

    val mc = simulationResult?.monteCarloResult

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Primary Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = { applyConfigAndRun() },
                modifier = Modifier.testTag("scope_run_monte_carlo")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Run Monte Carlo")
            }
            if (lslText.isNotBlank() || uslText.isNotBlank()) {
                OutlinedButton(
                    onClick = { applyConfigAndRun(clearSpec = true) },
                    modifier = Modifier.testTag("mc_scope_reset_spec_btn")
                ) {
                    Text("Auto ±5% Spec")
                }
            }
        }

        // Domain Selector Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonteCarloDomain.entries.forEach { dom ->
                FilterChip(
                    selected = selectedDomain == dom,
                    onClick = {
                        selectedDomain = dom
                        applyConfigAndRun(domain = dom, clearSpec = true)
                    },
                    label = { Text(dom.shortName) },
                    modifier = Modifier.testTag("mc_scope_domain_${dom.name.lowercase()}")
                )
            }
        }

        // Tolerance %, Run Count, and Distribution Presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TOLERANCE_PRESETS.forEach { tol ->
                FilterChip(
                    selected = abs(selectedTolPct - tol) < 0.05,
                    onClick = {
                        selectedTolPct = tol
                        applyConfigAndRun(tolPct = tol)
                    },
                    label = { Text("±${tol.toInt()}%") },
                    modifier = Modifier.testTag("mc_scope_tol_${tol.toInt()}")
                )
            }
            RUN_COUNT_PRESETS.forEach { runs ->
                FilterChip(
                    selected = selectedRuns == runs,
                    onClick = {
                        selectedRuns = runs
                        applyConfigAndRun(runs = runs)
                    },
                    label = { Text("${runs}x") },
                    modifier = Modifier.testTag("mc_scope_runs_$runs")
                )
            }
            MonteCarloDistType.entries.forEach { dist ->
                FilterChip(
                    selected = selectedDist == dist,
                    onClick = {
                        selectedDist = dist
                        applyConfigAndRun(dist = dist)
                    },
                    label = { Text(dist.shortName) },
                    modifier = Modifier.testTag("mc_scope_dist_${dist.name.lowercase()}")
                )
            }
        }

        // Spec Limits Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = lslText,
                onValueChange = { lslText = it },
                label = { Text("LSL (${mc?.metricUnit ?: "auto"})") },
                placeholder = { Text(mc?.let { formatMcInput(it.lowerSpecLimit) } ?: "Auto -5%") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("mc_scope_lsl_input")
            )
            OutlinedTextField(
                value = uslText,
                onValueChange = { uslText = it },
                label = { Text("USL (${mc?.metricUnit ?: "auto"})") },
                placeholder = { Text(mc?.let { formatMcInput(it.upperSpecLimit) } ?: "Auto +5%") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("mc_scope_usl_input")
            )
        }

        if (mc == null) {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("mc_scope_empty_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "Tap 'Run Monte Carlo' to sweep ±${selectedTolPct.toInt()}% component tolerances across $selectedRuns MNA trials on ${nodeLabels[ch1Node] ?: "Node $ch1Node"}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            YieldCapabilityCard(mc = mc)

            HistogramPdfCard(mc = mc)

            if (mc.envelopePoints.size >= 2) {
                SpreadEnvelopeCard(mc = mc, accentColor = labColors.traceChannels[0])
            }

            SensitivityParetoCard(mc = mc)

            TrialScatterCard(mc = mc)
        }
    }
}
