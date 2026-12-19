package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.simulation.ComponentThermalResult
import com.example.simulation.DomainSimulators
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.simulation.ThermalStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ThermalOscilloscopePanel(
    simulationResult: SimulationResult?,
    simConfig: SimulationConfig,
    onUpdateSimConfig: ((SimulationConfig) -> Unit)?,
    onRunMode: (SimulationMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val report = simulationResult?.thermalReport
    var showSteadyWarmup by remember { mutableStateOf(false) }

    if (report == null || report.components.isEmpty()) {
        Card(
            modifier = modifier.fillMaxWidth().testTag("thermal_empty_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Default.Thermostat,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Run a Transient simulation to estimate component power dissipation, Foster RC temperature rise ΔT(t), and steady-state junction heat for resistors, transistors, and ICs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = { onRunMode(SimulationMode.TRANSIENT) },
                    modifier = Modifier.testTag("thermal_run_transient_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run Transient Thermal")
                }
            }
        }
        return
    }

    val topPlotted = remember(report) { report.components.take(4) }
    val hasTransientTrace = remember(topPlotted) {
        topPlotted.any { it.transientTempSeries.size >= 2 }
    }
    val useWarmupCurve = showSteadyWarmup || !hasTransientTrace
    val activeAmbient = simConfig.ambientTempC.roundToInt()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Fixed top control strip outside verticalScroll
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = { onRunMode(SimulationMode.TRANSIENT) },
                modifier = Modifier.testTag("thermal_run_transient_btn")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Run Transient")
            }

            listOf(25, 40, 60, 85).forEach { ambC ->
                FilterChip(
                    selected = activeAmbient == ambC,
                    onClick = {
                        onUpdateSimConfig?.invoke(simConfig.copy(ambientTempC = ambC.toDouble()))
                        val targetMode = if (simulationResult.mode == SimulationMode.DC_OPERATING_POINT) {
                            SimulationMode.DC_OPERATING_POINT
                        } else {
                            SimulationMode.TRANSIENT
                        }
                        onRunMode(targetMode)
                    },
                    label = { Text("Tamb ${ambC}°C") },
                    modifier = Modifier.testTag("thermal_amb_$ambC")
                )
            }

            FilterChip(
                selected = useWarmupCurve,
                onClick = { showSteadyWarmup = !showSteadyWarmup },
                enabled = hasTransientTrace,
                label = { Text(if (useWarmupCurve) "Warm-Up 5τ" else "Transient ΔT(t)") },
                modifier = Modifier.testTag("thermal_curve_mode_chip")
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // System Thermal Summary KPI Card
            Card(
                modifier = Modifier.fillMaxWidth().testTag("thermal_summary_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (report.overheatCount > 0) Icons.Default.Warning else Icons.Default.Thermostat,
                                contentDescription = null,
                                tint = if (report.overheatCount > 0) labColors.faultColor else labColors.warningColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Hottest: ${report.hottestRefDes} (${String.format("%.1f", report.maxSteadyStateTempC)}°C ss)",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (report.overheatCount > 0) labColors.faultColor else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("thermal_hottest_text")
                            )
                        }
                        Text(
                            text = if (report.overheatCount > 0) "${report.overheatCount} OVERHEAT" else "Within Limits",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (report.overheatCount > 0) labColors.faultColor else labColors.logicHigh
                        )
                    }
                    Text(
                        text = "Total Heat: ${DomainSimulators.formatEng(report.totalThermalPowerW, "W")}  |  Peak Trans: ${String.format("%.2f", report.maxTransientTempC)}°C  |  Tamb: ${String.format("%.0f", report.ambientTempC)}°C",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("thermal_totals_text")
                    )
                }
            }

            // Thermal Rise Curve Canvas
            val hottestMaxLimit = topPlotted.firstOrNull()?.maxTempC ?: 125.0
            val seriesList = topPlotted.map { comp ->
                comp to (if (useWarmupCurve) comp.steadyStateCurvePoints else comp.transientTempSeries)
            }
            val minPlotT = report.ambientTempC - 2.0
            val peakPlottedT = seriesList.flatMap { it.second }.maxOfOrNull { it.second } ?: report.ambientTempC
            val maxPlotT = max(max(peakPlottedT, hottestMaxLimit) + 8.0, report.ambientTempC + 20.0)
            val maxTime = seriesList.flatMap { it.second }.maxOfOrNull { it.first }?.coerceAtLeast(1e-6) ?: 1.0

            val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
            val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            val ambColor = labColors.currentFlow
            val maxColor = labColors.faultColor
            val titleMuted = MaterialTheme.colorScheme.onSurfaceVariant

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(plotBg)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .testTag("thermal_curve_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    val w = size.width
                    val h = size.height

                    // Grid lines
                    for (i in 0..8) {
                        val x = w * i / 8f
                        drawLine(gridLine, Offset(x, 0f), Offset(x, h), 1f)
                    }
                    for (j in 0..5) {
                        val y = h * j / 5f
                        drawLine(gridLine, Offset(0f, y), Offset(w, y), 1f)
                    }

                    fun tempToY(tempC: Double): Float {
                        val frac = ((tempC - minPlotT) / (maxPlotT - minPlotT)).coerceIn(0.0, 1.0)
                        return (h - frac * h).toFloat()
                    }

                    // Ambient baseline
                    val ambY = tempToY(report.ambientTempC)
                    drawLine(
                        color = ambColor.copy(alpha = 0.65f),
                        start = Offset(0f, ambY),
                        end = Offset(w, ambY),
                        strokeWidth = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )

                    // Rated Tmax dashed line for hottest part
                    val maxY = tempToY(hottestMaxLimit)
                    drawLine(
                        color = maxColor.copy(alpha = 0.8f),
                        start = Offset(0f, maxY),
                        end = Offset(w, maxY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                    )

                    seriesList.forEachIndexed { idx, (_, pts) ->
                        if (pts.size < 2) return@forEachIndexed
                        val color = labColors.traceChannels[idx % labColors.traceChannels.size]
                        val path = Path()
                        pts.forEachIndexed { pIdx, (tSec, tempC) ->
                            val x = ((tSec / maxTime) * w).toFloat().coerceIn(0f, w)
                            val y = tempToY(tempC)
                            if (pIdx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = color, style = Stroke(width = 3f, cap = StrokeCap.Round))
                    }
                }

                // Plot overlay tags
                Text(
                    text = if (useWarmupCurve) {
                        "Projected Warm-Up 0..${DomainSimulators.formatEng(maxTime, "s")}"
                    } else {
                        "Transient ΔT(t) 0..${DomainSimulators.formatEng(maxTime, "s")}"
                    },
                    color = titleMuted,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                )
                Text(
                    text = "Tmax ${hottestMaxLimit.roundToInt()}°C",
                    color = maxColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                )
                Text(
                    text = "Tamb ${report.ambientTempC.roundToInt()}°C",
                    color = ambColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                )
            }

            // Legend Row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                topPlotted.forEachIndexed { idx, comp ->
                    val color = labColors.traceChannels[idx % labColors.traceChannels.size]
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Text(
                            "${comp.refDes}: ${String.format("%.1f", comp.steadyStateTempC)}°C",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Ranked Component Thermal Cards
            Column(
                modifier = Modifier.fillMaxWidth().testTag("thermal_components_card"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Component Dissipation & Junction Rise (${report.components.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                report.components.forEach { comp ->
                    ThermalComponentRowCard(comp = comp)
                }
            }
        }
    }
}

@Composable
private fun ThermalComponentRowCard(comp: ComponentThermalResult) {
    val labColors = LocalLabColors.current
    val statusColor = when (comp.status) {
        ThermalStatus.OVERHEAT -> labColors.faultColor
        ThermalStatus.HOT -> Color(0xFFF97316)
        ThermalStatus.WARM -> labColors.warningColor
        ThermalStatus.COOL -> labColors.logicHigh
    }
    val progress = ((comp.steadyStateTempC - comp.ambientTempC) / (comp.maxTempC - comp.ambientTempC).coerceAtLeast(1.0))
        .toFloat()
        .coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth().testTag("thermal_comp_${comp.refDes.lowercase()}")
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${comp.refDes} • ${comp.categoryLabel}",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "θJA=${comp.rThetaJa.roundToInt()}°C/W  |  Cth=${String.format("%.2f", comp.cThermalJPerC)} J/°C  |  τ=${String.format("%.1f", comp.tauSec)}s",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.18f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "${comp.status.label.uppercase()} • ${String.format("%.1f", comp.steadyStateTempC)}°C",
                        color = statusColor,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Pavg: ${DomainSimulators.formatEng(comp.avgPowerW, "W")}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    "Trans: ${String.format("%.2f", comp.transientEndTempC)}°C (+${String.format("%.2f", comp.transientRiseC)})",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    "Margin: ${String.format("%+.1f", comp.marginToMaxC)}°C (max ${comp.maxTempC.roundToInt()}°C)",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (comp.marginToMaxC < 0) labColors.faultColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
