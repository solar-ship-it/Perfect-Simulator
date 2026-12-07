package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.CircuitProject
import com.example.simulation.DomainSimulators
import com.example.simulation.LinearAlgebra
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.abs
import kotlin.math.log10

enum class InstrumentTab(val label: String) {
    OSCILLOSCOPE("Scope"),
    FFT_SPECTRUM("FFT"),
    BODE_SWEEP("Bode / DC"),
    METERS("Meters")
}

@Composable
fun InstrumentsScreen(
    project: CircuitProject,
    simulationResult: SimulationResult?,
    onRunMode: (SimulationMode) -> Unit,
    onExportWaveformCsv: () -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var activeTab by remember { mutableStateOf(InstrumentTab.OSCILLOSCOPE) }
    var acCoupling by remember { mutableStateOf(false) }
    var freezeWave by remember { mutableStateOf(false) }
    var voltsPerDiv by remember { mutableFloatStateOf(5f) }
    var timeZoom by remember { mutableFloatStateOf(1f) }
    var triggerLevelV by remember { mutableFloatStateOf(0f) }
    var cursorAPos by remember { mutableFloatStateOf(0.25f) }
    var cursorBPos by remember { mutableFloatStateOf(0.75f) }

    val availableNodes = remember(simulationResult) {
        val count = simulationResult?.netlist?.nodeCount ?: 0
        (1..count).toList()
    }
    var ch1Node by remember(availableNodes) { mutableIntStateOf(availableNodes.firstOrNull() ?: 1) }
    var ch2Node by remember(availableNodes) { mutableIntStateOf(availableNodes.getOrElse(1) { 0 }) }
    var ch3CompId by remember(project.components) { mutableStateOf(project.components.firstOrNull()?.instanceId ?: "") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimal Header + Back + Capture Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("scope_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Oscilloscope & Analyzers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (simulationResult == null) "Tap Capture to run MNA"
                        else "${simulationResult.mode.shortName} • ${simulationResult.timeSeries.size} samples",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { onRunMode(SimulationMode.TRANSIENT) },
                    modifier = Modifier.testTag("scope_run_transient")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Capture")
                }
                IconButton(onClick = onExportWaveformCsv, modifier = Modifier.testTag("export_csv_button")) {
                    Icon(Icons.Default.Download, contentDescription = "Export CSV")
                }
            }
        }

        // Sub-tab selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InstrumentTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("instrument_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeTab) {
            InstrumentTab.OSCILLOSCOPE -> {
                val samples = simulationResult?.timeSeries ?: emptyList()
                val ch1Series = remember(samples, ch1Node, acCoupling, freezeWave) {
                    val raw = samples.map { it.nodeVoltages[ch1Node] ?: 0.0 }
                    val mean = if (acCoupling && raw.isNotEmpty()) raw.average() else 0.0
                    raw.map { it - mean }
                }
                val ch2Series = remember(samples, ch2Node, acCoupling, freezeWave) {
                    if (ch2Node == 0) emptyList()
                    else {
                        val raw = samples.map { it.nodeVoltages[ch2Node] ?: 0.0 }
                        val mean = if (acCoupling && raw.isNotEmpty()) raw.average() else 0.0
                        raw.map { it - mean }
                    }
                }
                val ch3Series = remember(samples, ch3CompId, freezeWave) {
                    if (ch3CompId.isBlank()) emptyList()
                    else samples.map { (it.branchCurrents[ch3CompId] ?: 0.0) * 10.0 } // scaled x10 for visibility
                }

                // Channel selector bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = {
                            if (availableNodes.isNotEmpty()) {
                                val nextIdx = (availableNodes.indexOf(ch1Node) + 1) % availableNodes.size
                                ch1Node = availableNodes[nextIdx]
                            }
                        },
                        label = { Text("CH1: Node $ch1Node (V)", color = labColors.traceChannels[0]) }
                    )
                    AssistChip(
                        onClick = {
                            if (availableNodes.size > 1) {
                                val nextIdx = (availableNodes.indexOf(ch2Node) + 1) % (availableNodes.size + 1)
                                ch2Node = if (nextIdx == availableNodes.size) 0 else availableNodes[nextIdx]
                            }
                        },
                        label = {
                            Text(
                                if (ch2Node == 0) "CH2: OFF" else "CH2: Node $ch2Node (V)",
                                color = labColors.traceChannels[1]
                            )
                        }
                    )
                    FilterChip(
                        selected = acCoupling,
                        onClick = { acCoupling = !acCoupling },
                        label = { Text(if (acCoupling) "AC Coupled" else "DC Coupled") }
                    )
                    FilterChip(
                        selected = freezeWave,
                        onClick = { freezeWave = !freezeWave },
                        label = { Text(if (freezeWave) "Frozen" else "Live") }
                    )
                }

                // Oscilloscope Graticule Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF040810))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .testTag("oscilloscope_display")
                ) {
                    if (samples.isEmpty()) {
                        Text(
                            "No transient waveform captured yet.\nTap 'Capture' above to run Time-Domain MNA.",
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            val w = size.width
                            val h = size.height
                            val midY = h / 2f
                            // Graticule 10x8
                            for (i in 0..10) {
                                val x = w * i / 10f
                                drawLine(Color(0xFF17253B), Offset(x, 0f), Offset(x, h), 1f)
                            }
                            for (j in 0..8) {
                                val y = h * j / 8f
                                drawLine(
                                    if (j == 4) Color(0xFF2B4166) else Color(0xFF17253B),
                                    Offset(0f, y), Offset(w, y), if (j == 4) 1.5f else 1f
                                )
                            }

                            val totalRangeV = voltsPerDiv * 8f
                            fun vToY(v: Double): Float = (midY - (v / totalRangeV) * h).toFloat().coerceIn(0f, h)

                            // Trigger line
                            val trigY = vToY(triggerLevelV.toDouble())
                            drawLine(Color(0xFFFBBF24).copy(alpha = 0.5f), Offset(0f, trigY), Offset(w, trigY), 1.5f)

                            // Plot traces
                            fun plotTrace(series: List<Double>, color: Color) {
                                if (series.size < 2) return
                                val visibleCount = (series.size / timeZoom).toInt().coerceIn(2, series.size)
                                val path = Path()
                                for (i in 0 until visibleCount) {
                                    val x = w * i / (visibleCount - 1).toFloat()
                                    val y = vToY(series[i])
                                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawPath(path, color, style = Stroke(width = 3f, cap = StrokeCap.Round))
                            }

                            plotTrace(ch1Series, labColors.traceChannels[0])
                            plotTrace(ch2Series, labColors.traceChannels[1])
                            plotTrace(ch3Series, labColors.traceChannels[2])

                            // Cursors A and B
                            val ax = w * cursorAPos
                            val bx = w * cursorBPos
                            drawLine(Color.White.copy(alpha = 0.7f), Offset(ax, 0f), Offset(ax, h), 1.5f)
                            drawLine(Color(0xFFF472B6).copy(alpha = 0.7f), Offset(bx, 0f), Offset(bx, h), 1.5f)
                        }
                    }
                }

                // Scale & Cursor Controls + Readout Card
                if (samples.isNotEmpty()) {
                    val idxA = (cursorAPos * (samples.size - 1)).toInt().coerceIn(0, samples.lastIndex)
                    val idxB = (cursorBPos * (samples.size - 1)).toInt().coerceIn(0, samples.lastIndex)
                    val tA = samples[idxA].timeSec
                    val tB = samples[idxB].timeSec
                    val dtCursor = abs(tB - tA)
                    val freqCursor = if (dtCursor > 1e-9) 1.0 / dtCursor else 0.0
                    val vA = ch1Series.getOrElse(idxA) { 0.0 }
                    val vB = ch1Series.getOrElse(idxB) { 0.0 }
                    val vMax = ch1Series.maxOrNull() ?: 0.0
                    val vMin = ch1Series.minOrNull() ?: 0.0

                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Vpp: ${String.format("%.2f", vMax - vMin)} V", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
                                Text("ΔT: ${DomainSimulators.formatEng(dtCursor, "s")}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
                                Text("1/ΔT: ${String.format("%.1f", freqCursor)} Hz", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
                                Text("ΔV: ${String.format("%.2f", vB - vA)} V", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
                            }
                            Text("V/Div: ${String.format("%.1f", voltsPerDiv)} V   |   Time Zoom: ${String.format("%.1f", timeZoom)}x", style = MaterialTheme.typography.labelSmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("V/Div", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = voltsPerDiv, onValueChange = { voltsPerDiv = it }, valueRange = 0.5f..50f)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Time Zoom", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = timeZoom, onValueChange = { timeZoom = it }, valueRange = 1f..8f)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("Cursor A", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = cursorAPos, onValueChange = { cursorAPos = it.coerceAtMost(cursorBPos - 0.02f) }, valueRange = 0f..0.95f)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Cursor B", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = cursorBPos, onValueChange = { cursorBPos = it.coerceAtLeast(cursorAPos + 0.02f) }, valueRange = 0.05f..1f)
                                }
                            }
                        }
                    }
                }
            }

            InstrumentTab.FFT_SPECTRUM -> {
                val samples = simulationResult?.timeSeries ?: emptyList()
                val fft = remember(samples, ch1Node) {
                    if (samples.size < 8) null
                    else {
                        val dt = (samples.last().timeSec - samples.first().timeSec) / (samples.size - 1).coerceAtLeast(1)
                        val fs = if (dt > 0) 1.0 / dt else 1000.0
                        LinearAlgebra.computeFft(samples.map { it.nodeVoltages[ch1Node] ?: 0.0 }, fs)
                    }
                }
                if (fft == null || fft.magnitudes.isEmpty()) {
                    EmptyInstrumentCard("Run a Transient simulation first to compute the FFT Harmonic Spectrum.")
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Node $ch1Node FFT Spectrum", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "f₀ = ${String.format("%.1f", fft.fundamentalHz)} Hz  |  THD = ${String.format("%.2f", fft.thdPercent)}%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = labColors.voltagePositive,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF040810))
                                    .padding(8.dp)
                            ) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val maxMag = (fft.magnitudes.maxOrNull() ?: 1.0).coerceAtLeast(0.1)
                                    val bars = fft.magnitudes.take(40)
                                    val barW = size.width / bars.size.coerceAtLeast(1)
                                    bars.forEachIndexed { idx, mag ->
                                        val bh = ((mag / maxMag) * size.height * 0.9f).toFloat()
                                        drawRect(
                                            color = if (idx == 0) labColors.currentFlow else labColors.traceChannels[0],
                                            topLeft = Offset(idx * barW + 2f, size.height - bh),
                                            size = androidx.compose.ui.geometry.Size((barW - 4f).coerceAtLeast(2f), bh)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            InstrumentTab.BODE_SWEEP -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { onRunMode(SimulationMode.AC_FREQUENCY) }) {
                        Text("Run AC Bode")
                    }
                    FilledTonalButton(onClick = { onRunMode(SimulationMode.DC_SWEEP) }) {
                        Text("Run DC Sweep")
                    }
                }
                val acPts = simulationResult?.acPoints ?: emptyList()
                val dcPts = simulationResult?.dcSweepPoints ?: emptyList()
                if (acPts.isNotEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("AC Magnitude (dB) — Node $ch1Node", style = MaterialTheme.typography.titleMedium)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF040810))
                                    .padding(10.dp)
                            ) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val fMin = log10(acPts.first().frequencyHz.coerceAtLeast(0.1))
                                    val fMax = log10(acPts.last().frequencyHz.coerceAtLeast(1.0)).coerceAtLeast(fMin + 0.1)
                                    val path = Path()
                                    acPts.forEachIndexed { i, pt ->
                                        val x = ((log10(pt.frequencyHz) - fMin) / (fMax - fMin) * size.width).toFloat()
                                        val db = (pt.nodeMagnitudesDb[ch1Node] ?: -60.0).coerceIn(-60.0, 20.0)
                                        val y = ((20.0 - db) / 80.0 * size.height).toFloat()
                                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(path, labColors.traceChannels[0], style = Stroke(3f))
                                }
                            }
                            Text(
                                "Range: ${DomainSimulators.formatEng(acPts.first().frequencyHz, "Hz")} .. ${DomainSimulators.formatEng(acPts.last().frequencyHz, "Hz")}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                } else if (dcPts.isNotEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("DC Transfer Curve — Node $ch1Node vs Vin", style = MaterialTheme.typography.titleMedium)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF040810))
                                    .padding(10.dp)
                            ) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val maxV = dcPts.maxOf { abs(it.nodeVoltages[ch1Node] ?: 0.0) }.coerceAtLeast(1.0)
                                    val path = Path()
                                    dcPts.forEachIndexed { i, pt ->
                                        val x = size.width * i / (dcPts.size - 1).coerceAtLeast(1)
                                        val v = pt.nodeVoltages[ch1Node] ?: 0.0
                                        val y = (size.height - (v / maxV) * size.height * 0.85 - size.height * 0.08).toFloat().coerceIn(0f, size.height)
                                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(path, labColors.traceChannels[1], style = Stroke(3f))
                                }
                            }
                        }
                    }
                } else {
                    EmptyInstrumentCard("Tap 'Run AC Bode' or 'Run DC Sweep' above to plot frequency or transfer responses.")
                }
            }

            InstrumentTab.METERS -> {
                if (simulationResult == null) {
                    EmptyInstrumentCard("Run any simulation to populate live multimeter, wattmeter, PF, and node readouts.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("System Power & Convergence", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Status: ${if (simulationResult.converged) "CONVERGED" else "FAILED"} (${simulationResult.iterationsUsed} iter, ${simulationResult.elapsedMs} ms)",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = if (simulationResult.converged) labColors.logicHigh else labColors.faultColor,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        "Input: ${DomainSimulators.formatEng(simulationResult.totalInputPowerW, "W")}  |  Load: ${DomainSimulators.formatEng(simulationResult.totalDissipatedPowerW, "W")}  |  η: ${String.format("%.1f", simulationResult.efficiencyPercent)}%",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        if (simulationResult.instrumentReadings.isNotEmpty()) {
                            items(simulationResult.instrumentReadings) { r ->
                                Card {
                                    Row(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("${r.refDes} • ${r.instrumentName}", fontWeight = FontWeight.SemiBold)
                                            if (r.secondaryValue.isNotBlank()) {
                                                Text(r.secondaryValue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text(
                                            r.primaryValue,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = labColors.voltagePositive
                                        )
                                    }
                                }
                            }
                        }
                        items(simulationResult.telemetry.values.toList()) { t ->
                            Card {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(t.refDes, fontWeight = FontWeight.SemiBold, fontFamily = JetBrainsMonoFontFamily)
                                        Text(
                                            "ΔV=${String.format("%.3f", t.voltageDropV)}V  |  P=${DomainSimulators.formatEng(t.powerWatts, "W")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    }
                                    Text(
                                        t.extraMetricLabel,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = if (t.isTrippedOrFault) labColors.faultColor else labColors.currentFlow
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyInstrumentCard(msg: String) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Insights, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
