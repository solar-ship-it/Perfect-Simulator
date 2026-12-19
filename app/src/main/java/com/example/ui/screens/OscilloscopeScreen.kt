package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CircuitProject
import com.example.simulation.DomainSimulators
import com.example.simulation.FftDistortionAnalyzer
import com.example.simulation.FftWindowType
import com.example.simulation.LinearAlgebra
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.abs

enum class InstrumentTab(val label: String) {
    OSCILLOSCOPE("Scope"),
    FFT_SPECTRUM("FFT / THD"),
    PARAM_SWEEP("Sweep"),
    BODE_SWEEP("Bode / DC"),
    MONTE_CARLO("Monte Carlo"),
    THERMAL("Thermal"),
    METERS("Meters")
}

private enum class ScopeMathMode(val shortLabel: String, val unit: String) {
    OFF("OFF", ""),
    DIFF("CH1−CH2", "V"),
    SUM("CH1+CH2", "V"),
    POWER("V×I", "W"),
    ABS_CH1("|CH1|", "V")
}

@Composable
fun InstrumentsScreen(
    project: CircuitProject,
    simulationResult: SimulationResult?,
    onRunMode: (SimulationMode) -> Unit,
    onExportWaveformCsv: () -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    simConfig: SimulationConfig = SimulationConfig(),
    onUpdateSimConfig: ((SimulationConfig) -> Unit)? = null
) {
    val labColors = LocalLabColors.current
    var activeTab by remember {
        mutableStateOf(
            when (simulationResult?.mode) {
                SimulationMode.AC_FREQUENCY, SimulationMode.DC_SWEEP -> InstrumentTab.BODE_SWEEP
                SimulationMode.MONTE_CARLO -> InstrumentTab.MONTE_CARLO
                else -> InstrumentTab.OSCILLOSCOPE
            }
        )
    }
    LaunchedEffect(simulationResult?.mode) {
        when (simulationResult?.mode) {
            SimulationMode.AC_FREQUENCY, SimulationMode.DC_SWEEP -> activeTab = InstrumentTab.BODE_SWEEP
            SimulationMode.MONTE_CARLO -> activeTab = InstrumentTab.MONTE_CARLO
            SimulationMode.TRANSIENT, SimulationMode.DIGITAL_LOGIC -> {
                if (activeTab == InstrumentTab.BODE_SWEEP || activeTab == InstrumentTab.MONTE_CARLO) {
                    activeTab = InstrumentTab.OSCILLOSCOPE
                }
            }
            else -> Unit
        }
    }

    var acCoupling by remember { mutableStateOf(false) }
    var freezeWave by remember { mutableStateOf(false) }
    var voltsPerDiv by remember { mutableFloatStateOf(5f) }
    var timeZoom by remember { mutableFloatStateOf(1f) }
    var triggerLevelV by remember { mutableFloatStateOf(0f) }
    var cursorAPos by remember { mutableFloatStateOf(0.25f) }
    var cursorBPos by remember { mutableFloatStateOf(0.75f) }
    var mathMode by remember { mutableStateOf(ScopeMathMode.OFF) }

    val availableNodes = remember(simulationResult) {
        val count = simulationResult?.netlist?.nodeCount ?: 0
        (1..count).toList()
    }

    val nodeLabels = remember(project, simulationResult) {
        buildMap {
            val nl = simulationResult?.netlist
            if (nl != null) {
                for (node in 1..nl.nodeCount) {
                    val namedWire = nl.wireToNode.entries.firstOrNull { it.value == node }
                        ?.let { e -> project.wires.firstOrNull { it.id == e.key && it.netName.isNotBlank() }?.netName }
                    val pinTag = project.components.firstNotNullOfOrNull { c ->
                        val pins = nl.componentPins[c.instanceId] ?: emptyMap()
                        val match = pins.entries.firstOrNull { it.value == node && !c.typeId.startsWith("oscilloscope") }
                        match?.let { "${c.refDes}·${it.key}" }
                    }
                    put(node, namedWire?.let { "N$node ($it)" } ?: pinTag?.let { "N$node ($it)" } ?: "Node $node")
                }
            }
        }
    }

    val defaultChannels = remember(project, simulationResult) {
        val nl = simulationResult?.netlist
        val scopeComp = project.components.firstOrNull { it.typeId in setOf("oscilloscope_2ch", "oscilloscope_4ch") }
        val scopePins = scopeComp?.let { nl?.componentPins?.get(it.instanceId) }
        val scopeCh1 = scopePins?.get("ch1")?.takeIf { it > 0 }
        val scopeCh2 = scopePins?.get("ch2")?.takeIf { it > 0 }
        val sourceNodes = buildSet {
            project.components.forEach { c ->
                if (c.typeId in setOf("ac_voltage", "sine_source", "function_generator", "dc_voltage", "grid_connection", "oscillator")) {
                    nl?.componentPins?.get(c.instanceId)?.get("pos")?.let { add(it) }
                    nl?.componentPins?.get(c.instanceId)?.get("out")?.let { add(it) }
                }
            }
        }
        val firstOutputNode = availableNodes.firstOrNull { it !in sourceNodes }
        val ch1Default = scopeCh2 ?: firstOutputNode ?: scopeCh1 ?: availableNodes.firstOrNull() ?: 1
        val ch2Default = when {
            scopeCh1 != null && scopeCh1 != ch1Default -> scopeCh1
            availableNodes.size > 1 -> availableNodes.firstOrNull { it != ch1Default } ?: 0
            else -> 0
        }
        ch1Default to ch2Default
    }

    var ch1Node by remember(availableNodes) { mutableIntStateOf(defaultChannels.first) }
    var ch2Node by remember(availableNodes) { mutableIntStateOf(defaultChannels.second) }
    var ch3CompId by remember(project.components) { mutableStateOf(project.components.firstOrNull()?.instanceId ?: "") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    val statusSubtitle = when {
                        simulationResult == null -> "Tap Capture or Bode to run MNA"
                        simulationResult.mode == SimulationMode.MONTE_CARLO -> {
                            val mc = simulationResult.monteCarloResult
                            if (mc != null) "${mc.domain.shortName} • ${String.format("%.1f", mc.yieldPercent)}% Yield (${mc.convergedRuns}/${mc.totalRuns})"
                            else "${simulationResult.mode.shortName} • 0 trials"
                        }
                        simulationResult.mode == SimulationMode.AC_FREQUENCY ->
                            "${simulationResult.mode.shortName} • ${simulationResult.acPoints.size} freq pts"
                        simulationResult.mode == SimulationMode.DC_SWEEP ->
                            "${simulationResult.mode.shortName} • ${simulationResult.dcSweepPoints.size} pts"
                        else -> "${simulationResult.mode.shortName} • ${simulationResult.timeSeries.size} samples"
                    }
                    Text(
                        statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("scope_status_subtitle")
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

        // Shared Channel Node Selector bar for Scope / FFT / Bode / Monte Carlo
        if (activeTab != InstrumentTab.METERS && activeTab != InstrumentTab.THERMAL) {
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
                    label = {
                        Text(
                            "CH1: ${nodeLabels[ch1Node] ?: "Node $ch1Node"}",
                            color = labColors.traceChannels[0]
                        )
                    },
                    modifier = Modifier.testTag("scope_ch1_chip")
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
                            if (ch2Node == 0) "CH2: OFF" else "CH2: ${nodeLabels[ch2Node] ?: "Node $ch2Node"}",
                            color = labColors.traceChannels[1]
                        )
                    },
                    modifier = Modifier.testTag("scope_ch2_chip")
                )
                if (activeTab == InstrumentTab.OSCILLOSCOPE) {
                    AssistChip(
                        onClick = {
                            val entries = ScopeMathMode.entries
                            mathMode = entries[(entries.indexOf(mathMode) + 1) % entries.size]
                        },
                        label = {
                            Text(
                                "MATH: ${mathMode.shortLabel}",
                                color = if (mathMode != ScopeMathMode.OFF) labColors.warningColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.testTag("scope_math_chip")
                    )
                    if (mathMode == ScopeMathMode.POWER && project.components.isNotEmpty()) {
                        val compLabel = project.components.firstOrNull { it.instanceId == ch3CompId }?.refDes ?: "Comp"
                        AssistChip(
                            onClick = {
                                val list = project.components
                                val idx = list.indexOfFirst { it.instanceId == ch3CompId }
                                ch3CompId = list[(idx + 1) % list.size].instanceId
                            },
                            label = { Text("I: $compLabel") },
                            modifier = Modifier.testTag("scope_power_comp_chip")
                        )
                    }
                    FilterChip(
                        selected = acCoupling,
                        onClick = { acCoupling = !acCoupling },
                        label = { Text(if (acCoupling) "AC Coupled" else "DC Coupled") }
                    )
                    val liveThdPct = remember(simulationResult?.timeSeries, ch1Node) {
                        val pts = simulationResult?.timeSeries ?: emptyList()
                        if (pts.size < 8) null
                        else {
                            val dt = (pts.last().timeSec - pts.first().timeSec) / (pts.size - 1).coerceAtLeast(1)
                            if (dt <= 1e-12) null
                            else FftDistortionAnalyzer.analyze(
                                samples = pts.map { it.nodeVoltages[ch1Node] ?: 0.0 },
                                sampleRateHz = 1.0 / dt,
                                windowType = FftWindowType.HANN
                            )?.thdFPercent
                        }
                    }
                    AssistChip(
                        onClick = { activeTab = InstrumentTab.FFT_SPECTRUM },
                        label = {
                            Text(
                                if (liveThdPct != null) "FFT • THD ${String.format("%.1f", liveThdPct)}%"
                                else "FFT / THD",
                                color = labColors.traceChannels[0]
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = labColors.traceChannels[0]
                            )
                        },
                        modifier = Modifier.testTag("scope_open_fft_chip")
                    )
                    FilterChip(
                        selected = freezeWave,
                        onClick = { freezeWave = !freezeWave },
                        label = { Text(if (freezeWave) "Frozen" else "Live") }
                    )
                }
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
                val mathSeries = remember(samples, ch1Series, ch2Series, ch3CompId, mathMode, freezeWave) {
                    when (mathMode) {
                        ScopeMathMode.OFF -> emptyList()
                        ScopeMathMode.DIFF -> samples.indices.map { i ->
                            ch1Series.getOrElse(i) { 0.0 } - ch2Series.getOrElse(i) { 0.0 }
                        }
                        ScopeMathMode.SUM -> samples.indices.map { i ->
                            ch1Series.getOrElse(i) { 0.0 } + ch2Series.getOrElse(i) { 0.0 }
                        }
                        ScopeMathMode.ABS_CH1 -> ch1Series.map { abs(it) }
                        ScopeMathMode.POWER -> samples.mapIndexed { i, s ->
                            val v = ch1Series.getOrElse(i) { 0.0 } - (if (ch2Node != 0) ch2Series.getOrElse(i) { 0.0 } else 0.0)
                            val curr = s.branchCurrents[ch3CompId] ?: 0.0
                            v * curr
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Theme-matched Oscilloscope Graticule Canvas with touch-drag cursors
                    val scopeBg = MaterialTheme.colorScheme.surfaceContainerLowest
                    val graticuleColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    val axisColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                    val cursorAColor = MaterialTheme.colorScheme.onSurface
                    val cursorBColor = labColors.traceChannels[3]
                    val triggerColor = labColors.warningColor
                    val latestCursorA by rememberUpdatedState(cursorAPos)
                    val latestCursorB by rememberUpdatedState(cursorBPos)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(scopeBg)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .testTag("oscilloscope_display")
                            .pointerInput(samples.isNotEmpty()) {
                                if (samples.isEmpty()) return@pointerInput
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val norm = (offset.x / w).coerceIn(0f, 1f)
                                    if (abs(norm - latestCursorA) <= abs(norm - latestCursorB)) {
                                        cursorAPos = norm.coerceAtMost(latestCursorB - 0.02f).coerceAtLeast(0f)
                                    } else {
                                        cursorBPos = norm.coerceAtLeast(latestCursorA + 0.02f).coerceAtMost(1f)
                                    }
                                }
                            }
                            .pointerInput(samples.isNotEmpty()) {
                                if (samples.isEmpty()) return@pointerInput
                                var activeCursor = 0 // 0 = none, 1 = A, 2 = B
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val norm = (start.x / w).coerceIn(0f, 1f)
                                        activeCursor = if (abs(norm - latestCursorA) <= abs(norm - latestCursorB)) 1 else 2
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val norm = (change.position.x / w).coerceIn(0f, 1f)
                                        if (activeCursor == 1) {
                                            cursorAPos = norm.coerceAtMost(latestCursorB - 0.02f).coerceAtLeast(0f)
                                        } else if (activeCursor == 2) {
                                            cursorBPos = norm.coerceAtLeast(latestCursorA + 0.02f).coerceAtMost(1f)
                                        }
                                    },
                                    onDragEnd = { activeCursor = 0 },
                                    onDragCancel = { activeCursor = 0 }
                                )
                            }
                    ) {
                        if (samples.isEmpty()) {
                            Text(
                                "No transient waveform captured yet.\nTap 'Capture' above to run Time-Domain MNA.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    drawLine(graticuleColor, Offset(x, 0f), Offset(x, h), 1f)
                                }
                                for (j in 0..8) {
                                    val y = h * j / 8f
                                    drawLine(
                                        if (j == 4) axisColor else graticuleColor,
                                        Offset(0f, y), Offset(w, y), if (j == 4) 1.5f else 1f
                                    )
                                }

                                val totalRangeV = voltsPerDiv * 8f
                                fun vToY(v: Double): Float = (midY - (v / totalRangeV) * h).toFloat().coerceIn(0f, h)

                                // Trigger line
                                val trigY = vToY(triggerLevelV.toDouble())
                                drawLine(
                                    triggerColor.copy(alpha = 0.55f),
                                    Offset(0f, trigY),
                                    Offset(w, trigY),
                                    1.5f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                                )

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
                                if (mathSeries.size >= 2) {
                                    if (mathMode == ScopeMathMode.POWER) {
                                        val maxAbsP = (mathSeries.maxOfOrNull { abs(it) } ?: 1.0).coerceAtLeast(1e-9)
                                        val visibleCount = (mathSeries.size / timeZoom).toInt().coerceIn(2, mathSeries.size)
                                        val path = Path()
                                        for (i in 0 until visibleCount) {
                                            val x = w * i / (visibleCount - 1).toFloat()
                                            val y = (midY - (mathSeries[i] / (maxAbsP * 1.15)) * (h * 0.45)).toFloat().coerceIn(0f, h)
                                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        drawPath(path, triggerColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                                    } else {
                                        plotTrace(mathSeries, triggerColor)
                                    }
                                }

                                // Interactive Cursors A and B with handle markers
                                val ax = w * cursorAPos
                                val bx = w * cursorBPos
                                val cursorDash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                                drawLine(cursorAColor.copy(alpha = 0.85f), Offset(ax, 0f), Offset(ax, h), 2f, pathEffect = cursorDash)
                                drawLine(cursorBColor.copy(alpha = 0.90f), Offset(bx, 0f), Offset(bx, h), 2f, pathEffect = cursorDash)
                                drawCircle(cursorAColor, radius = 6f, center = Offset(ax, 8f))
                                drawCircle(cursorBColor, radius = 6f, center = Offset(bx, 8f))
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                            ) {
                                Text(
                                    "Drag A / B cursors",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Scale & Cursor Controls + Dual-Channel Delta Readout Card
                    if (samples.isNotEmpty()) {
                        val visibleCount = (samples.size / timeZoom).toInt().coerceIn(2, samples.size)
                        val idxA = (cursorAPos * (visibleCount - 1)).toInt().coerceIn(0, visibleCount - 1)
                        val idxB = (cursorBPos * (visibleCount - 1)).toInt().coerceIn(0, visibleCount - 1)
                        val tA = samples[idxA].timeSec
                        val tB = samples[idxB].timeSec
                        val dtCursor = abs(tB - tA)
                        val freqCursor = if (dtCursor > 1e-12) 1.0 / dtCursor else 0.0
                        val v1A = ch1Series.getOrElse(idxA) { 0.0 }
                        val v1B = ch1Series.getOrElse(idxB) { 0.0 }
                        val dv1 = v1B - v1A
                        val slew1 = if (dtCursor > 1e-12) abs(dv1) / dtCursor else 0.0
                        val vMax = ch1Series.take(visibleCount).maxOrNull() ?: 0.0
                        val vMin = ch1Series.take(visibleCount).minOrNull() ?: 0.0
                        val v2A = ch2Series.getOrElse(idxA) { 0.0 }
                        val v2B = ch2Series.getOrElse(idxB) { 0.0 }

                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Time & Frequency Delta Strip
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ScopeMetricPill("ΔT", DomainSimulators.formatEng(dtCursor, "s"), MaterialTheme.colorScheme.primary)
                                    ScopeMetricPill("1/ΔT", DomainSimulators.formatEng(freqCursor, "Hz"), MaterialTheme.colorScheme.primary)
                                    ScopeMetricPill("Vpp", "${String.format("%.2f", vMax - vMin)} V", labColors.traceChannels[0])
                                    ScopeMetricPill("dV/dt", "${DomainSimulators.formatEng(slew1, "V/s")}", labColors.warningColor)
                                }
                                // CH1 Cursor A/B/Delta Row
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "CH1  A=${String.format("%.2f", v1A)}V  B=${String.format("%.2f", v1B)}V  ΔV1=${String.format("%+.2f", dv1)}V",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = labColors.traceChannels[0],
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("scope_ch1_delta_readout")
                                    )
                                }
                                if (ch2Node != 0 && ch2Series.isNotEmpty()) {
                                    Text(
                                        "CH2  A=${String.format("%.2f", v2A)}V  B=${String.format("%.2f", v2B)}V  ΔV2=${String.format("%+.2f", v2B - v2A)}V",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = labColors.traceChannels[1],
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("scope_ch2_delta_readout")
                                    )
                                }
                                if (mathMode != ScopeMathMode.OFF && mathSeries.isNotEmpty()) {
                                    val mA = mathSeries.getOrElse(idxA) { 0.0 }
                                    val mB = mathSeries.getOrElse(idxB) { 0.0 }
                                    val avgM = mathSeries.take(visibleCount).average()
                                    val pkM = mathSeries.take(visibleCount).maxOfOrNull { abs(it) } ?: 0.0
                                    val extra = if (mathMode == ScopeMathMode.POWER) {
                                        "  Avg=${DomainSimulators.formatEng(avgM, "W")}  Pk=${DomainSimulators.formatEng(pkM, "W")}"
                                    } else {
                                        "  ΔM=${DomainSimulators.formatEng(mB - mA, mathMode.unit)}"
                                    }
                                    Text(
                                        "MATH(${mathMode.shortLabel})  A=${DomainSimulators.formatEng(mA, mathMode.unit)}  B=${DomainSimulators.formatEng(mB, mathMode.unit)}$extra",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = labColors.warningColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("scope_math_readout")
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    "V/Div: ${String.format("%.1f", voltsPerDiv)} V   |   Time Zoom: ${String.format("%.1f", timeZoom)}x   |   Trig: ${String.format("%.1f", triggerLevelV)} V",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                                        Text("Cursor A (${String.format("%.0f%%", cursorAPos * 100f)})", style = MaterialTheme.typography.labelSmall)
                                        Slider(value = cursorAPos, onValueChange = { cursorAPos = it.coerceAtMost(cursorBPos - 0.02f) }, valueRange = 0f..0.95f)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text("Cursor B (${String.format("%.0f%%", cursorBPos * 100f)})", style = MaterialTheme.typography.labelSmall)
                                        Slider(value = cursorBPos, onValueChange = { cursorBPos = it.coerceAtLeast(cursorAPos + 0.02f) }, valueRange = 0.05f..1f)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            InstrumentTab.FFT_SPECTRUM -> {
                FftThdOscilloscopePanel(
                    samples = simulationResult?.timeSeries ?: emptyList(),
                    nodeLabels = nodeLabels,
                    ch1Node = ch1Node,
                    ch2Node = ch2Node,
                    onRunMode = onRunMode,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            InstrumentTab.BODE_SWEEP -> {
                BodeSweepAnalyzerPanel(
                    simulationResult = simulationResult,
                    nodeLabels = nodeLabels,
                    ch1Node = ch1Node,
                    ch2Node = ch2Node,
                    simConfig = simConfig,
                    onUpdateSimConfig = onUpdateSimConfig,
                    onRunMode = onRunMode,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            InstrumentTab.MONTE_CARLO -> {
                MonteCarloScopePanel(
                    simulationResult = simulationResult,
                    nodeLabels = nodeLabels,
                    ch1Node = ch1Node,
                    simConfig = simConfig,
                    onUpdateSimConfig = onUpdateSimConfig,
                    onRunMode = onRunMode,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            InstrumentTab.THERMAL -> {
                ThermalOscilloscopePanel(
                    simulationResult = simulationResult,
                    simConfig = simConfig,
                    onUpdateSimConfig = onUpdateSimConfig,
                    onRunMode = onRunMode,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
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
                                        val tempSuffix = if (t.steadyStateTempC > simConfig.ambientTempC + 0.5) {
                                            "  |  ${String.format("%.1f", t.steadyStateTempC)}°C"
                                        } else ""
                                        Text(
                                            "ΔV=${String.format("%.3f", t.voltageDropV)}V  |  P=${DomainSimulators.formatEng(t.powerWatts, "W")}$tempSuffix",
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

            InstrumentTab.PARAM_SWEEP -> {
                ParametricSweepPanel(
                    project = project,
                    nodeLabels = nodeLabels,
                    availableNodes = availableNodes,
                    defaultTargetNode = ch1Node,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ScopeMetricPill(label: String, value: String, accentColor: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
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
