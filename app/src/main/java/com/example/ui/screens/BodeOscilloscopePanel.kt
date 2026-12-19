package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.simulation.AcFrequencyPoint
import com.example.simulation.BodeAnalyzer
import com.example.simulation.BodeNodeSummary
import com.example.simulation.DomainSimulators
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.simulation.SimulationResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.*

private data class BodePresetRange(val label: String, val startHz: Double, val stopHz: Double, val ptsPerDec: Int)

private val BODE_PRESETS = listOf(
    BodePresetRange("0.1 Hz–10 kHz", 0.1, 10000.0, 16),
    BodePresetRange("1 Hz–100 kHz", 1.0, 100000.0, 16),
    BodePresetRange("20 Hz–20 kHz", 20.0, 20000.0, 20),
    BodePresetRange("10 Hz–1 MHz", 10.0, 1_000_000.0, 16)
)

@Composable
fun BodeSweepAnalyzerPanel(
    simulationResult: SimulationResult?,
    nodeLabels: Map<Int, String>,
    ch1Node: Int,
    ch2Node: Int,
    simConfig: SimulationConfig,
    onUpdateSimConfig: ((SimulationConfig) -> Unit)?,
    onRunMode: (SimulationMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var startHzText by remember(simConfig.acStartHz) { mutableStateOf(formatCleanFreqInput(simConfig.acStartHz)) }
    var stopHzText by remember(simConfig.acStopHz) { mutableStateOf(formatCleanFreqInput(simConfig.acStopHz)) }
    var ptsPerDecText by remember(simConfig.acPointsPerDecade) { mutableStateOf(simConfig.acPointsPerDecade.toString()) }
    var cursorFrac by remember(simulationResult?.acPoints) { mutableFloatStateOf(0.5f) }

    fun applyConfigAndRunAc(start: Double? = null, stop: Double? = null, pts: Int? = null) {
        val fStart = (start ?: startHzText.toDoubleOrNull() ?: simConfig.acStartHz).coerceIn(0.01, 1e8)
        val fStop = (stop ?: stopHzText.toDoubleOrNull() ?: simConfig.acStopHz).coerceAtLeast(fStart * 2.0)
        val ppd = (pts ?: ptsPerDecText.toIntOrNull() ?: simConfig.acPointsPerDecade).coerceIn(6, 48)
        startHzText = formatCleanFreqInput(fStart)
        stopHzText = formatCleanFreqInput(fStop)
        ptsPerDecText = ppd.toString()
        onUpdateSimConfig?.invoke(
            simConfig.copy(
                mode = SimulationMode.AC_FREQUENCY,
                acStartHz = fStart,
                acStopHz = fStop,
                acPointsPerDecade = ppd
            )
        )
        onRunMode(SimulationMode.AC_FREQUENCY)
    }

    val acPts = simulationResult?.acPoints ?: emptyList()
    val dcPts = simulationResult?.dcSweepPoints ?: emptyList()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Primary Action Buttons + Preset Sweep Ranges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = { applyConfigAndRunAc() },
                modifier = Modifier.testTag("scope_run_ac_bode")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Run AC Bode")
            }
            OutlinedButton(
                onClick = { onRunMode(SimulationMode.DC_SWEEP) },
                modifier = Modifier.testTag("scope_run_dc_sweep")
            ) {
                Text("Run DC Sweep")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BODE_PRESETS.forEach { preset ->
                val active = abs(simConfig.acStartHz - preset.startHz) < 1e-3 &&
                    abs(simConfig.acStopHz - preset.stopHz) < 1e-3
                FilterChip(
                    selected = active,
                    onClick = { applyConfigAndRunAc(preset.startHz, preset.stopHz, preset.ptsPerDec) },
                    label = { Text(preset.label, fontFamily = JetBrainsMonoFontFamily) },
                    modifier = Modifier.testTag("bode_preset_${preset.startHz.toInt()}_${preset.stopHz.toInt()}")
                )
            }
        }

        // Custom Sweep Range Inputs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = startHzText,
                onValueChange = { startHzText = it },
                label = { Text("Start Hz") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                modifier = Modifier.weight(1f).testTag("bode_start_hz_input")
            )
            OutlinedTextField(
                value = stopHzText,
                onValueChange = { stopHzText = it },
                label = { Text("Stop Hz") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                modifier = Modifier.weight(1f).testTag("bode_stop_hz_input")
            )
            OutlinedTextField(
                value = ptsPerDecText,
                onValueChange = { ptsPerDecText = it },
                label = { Text("Pts/Dec") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                modifier = Modifier.width(88.dp).testTag("bode_pts_dec_input")
            )
        }

        if (acPts.isNotEmpty()) {
            val ch1Summary = remember(acPts, ch1Node) { BodeAnalyzer.summarizeNode(acPts, ch1Node) }
            val ch2Summary = remember(acPts, ch2Node) {
                if (ch2Node > 0) BodeAnalyzer.summarizeNode(acPts, ch2Node) else null
            }
            val cursorSample = remember(acPts, cursorFrac, ch1Node, ch2Node) {
                BodeAnalyzer.sampleAtCursor(acPts, cursorFrac, ch1Node, ch2Node)
            }

            // Summary Metrics Card
            if (ch1Summary != null) {
                BodeSummaryCard(
                    ch1Summary = ch1Summary,
                    ch2Summary = ch2Summary,
                    ch1Label = nodeLabels[ch1Node] ?: "Node $ch1Node",
                    ch2Label = if (ch2Node > 0) (nodeLabels[ch2Node] ?: "Node $ch2Node") else null
                )
            }

            // Magnitude (dB) Plot
            BodeMagnitudePlotCard(
                acPts = acPts,
                ch1Node = ch1Node,
                ch2Node = ch2Node,
                ch1Label = nodeLabels[ch1Node] ?: "N$ch1Node",
                ch2Label = if (ch2Node > 0) (nodeLabels[ch2Node] ?: "N$ch2Node") else null,
                summary = ch1Summary,
                cursorFrac = cursorFrac,
                ch1Color = labColors.traceChannels[0],
                ch2Color = labColors.traceChannels[1]
            )

            // Phase (deg) Plot
            BodePhasePlotCard(
                acPts = acPts,
                ch1Node = ch1Node,
                ch2Node = ch2Node,
                ch1Label = nodeLabels[ch1Node] ?: "N$ch1Node",
                ch2Label = if (ch2Node > 0) (nodeLabels[ch2Node] ?: "N$ch2Node") else null,
                cursorFrac = cursorFrac,
                ch1Color = labColors.traceChannels[0],
                ch2Color = labColors.traceChannels[1]
            )

            // Interactive Frequency Cursor & Readout Card
            if (cursorSample != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth().testTag("bode_cursor_readout")
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Frequency Cursor: ${DomainSimulators.formatEng(cursorSample.frequencyHz, "Hz")}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.testTag("bode_cursor_freq_text")
                            )
                            Text(
                                "${acPts.size} pts",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "CH1 |H|: ${String.format("%.2f", cursorSample.ch1MagDb)} dB (${DomainSimulators.formatEng(cursorSample.ch1MagV, "V")})",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = labColors.traceChannels[0]
                            )
                            Text(
                                "∠H: ${String.format("%.1f", cursorSample.ch1PhaseDeg)}°",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = labColors.traceChannels[0]
                            )
                        }
                        if (cursorSample.ch2MagDb != null && cursorSample.ch2PhaseDeg != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "CH2 |H|: ${String.format("%.2f", cursorSample.ch2MagDb)} dB (${DomainSimulators.formatEng(cursorSample.ch2MagV ?: 0.0, "V")})",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = labColors.traceChannels[1]
                                )
                                Text(
                                    "∠H: ${String.format("%.1f", cursorSample.ch2PhaseDeg)}°",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = labColors.traceChannels[1]
                                )
                            }
                        }
                        Slider(
                            value = cursorFrac,
                            onValueChange = { cursorFrac = it },
                            valueRange = 0f..1f,
                            modifier = Modifier.fillMaxWidth().testTag("bode_cursor_slider")
                        )
                    }
                }
            }
        } else if (dcPts.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "DC Transfer Curve — ${nodeLabels[ch1Node] ?: "Node $ch1Node"} vs Vin",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(labColors.canvasBackground)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                            .testTag("scope_dc_sweep_canvas")
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val maxV = dcPts.maxOf { abs(it.nodeVoltages[ch1Node] ?: 0.0) }.coerceAtLeast(1.0)
                            for (g in 1..3) {
                                val gy = size.height * g / 4f
                                drawLine(labColors.gridMinor, Offset(0f, gy), Offset(size.width, gy), 1f)
                            }
                            val path = Path()
                            dcPts.forEachIndexed { i, pt ->
                                val x = size.width * i / (dcPts.size - 1).coerceAtLeast(1)
                                val v = pt.nodeVoltages[ch1Node] ?: 0.0
                                val y = (size.height - (v / maxV) * size.height * 0.85 - size.height * 0.08).toFloat().coerceIn(0f, size.height)
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, labColors.traceChannels[1], style = Stroke(3f, cap = StrokeCap.Round))
                        }
                    }
                    Text(
                        "Vin: ${String.format("%.2f", dcPts.first().inputVoltage)} V .. ${String.format("%.2f", dcPts.last().inputVoltage)} V",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        } else {
            BodeEmptyCard("Tap 'Run AC Bode' to sweep logarithmic frequency response (Magnitude dB & Phase °), or 'Run DC Sweep' for DC transfer analysis.")
        }
    }
}

@Composable
private fun BodeSummaryCard(
    ch1Summary: BodeNodeSummary,
    ch2Summary: BodeNodeSummary?,
    ch1Label: String,
    ch2Label: String?
) {
    val labColors = LocalLabColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().testTag("bode_summary_card")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Bode Characteristics • $ch1Label",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Peak: ${String.format("%.2f", ch1Summary.peakGainDb)} dB @ ${DomainSimulators.formatEng(ch1Summary.peakFreqHz, "Hz")}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labColors.traceChannels[0]
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val fcText = when {
                    ch1Summary.cutoffLowHz != null && ch1Summary.cutoffHighHz != null ->
                        "BW: ${DomainSimulators.formatEng(ch1Summary.bandwidthHz ?: 0.0, "Hz")}"
                    ch1Summary.cutoffHighHz != null ->
                        "fc(-3dB): ${DomainSimulators.formatEng(ch1Summary.cutoffHighHz, "Hz")}"
                    ch1Summary.cutoffLowHz != null ->
                        "fc(-3dB): ${DomainSimulators.formatEng(ch1Summary.cutoffLowHz, "Hz")}"
                    else -> "fc(-3dB): Passband"
                }
                Text(
                    fcText,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.testTag("bode_cutoff_text")
                )

                val phFc = ch1Summary.phaseAtCutoffDeg?.let { "∠@fc: ${String.format("%.1f", it)}°" }
                    ?: "∠Span: ${String.format("%.0f", ch1Summary.minPhaseDeg)}°..${String.format("%.0f", ch1Summary.maxPhaseDeg)}°"
                Text(phFc, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)

                val slopeText = ch1Summary.highFreqSlopeDbPerDec?.let { "${String.format("%.1f", it)} dB/dec" } ?: "--"
                Text(slopeText, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
            }
            if (ch1Summary.phaseMarginDeg != null) {
                Text(
                    "0 dB Unity-Gain Phase Margin: ${String.format("%.1f", ch1Summary.phaseMarginDeg)}°",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            if (ch2Summary != null && ch2Label != null) {
                val ch2Fc = ch2Summary.cutoffHighHz ?: ch2Summary.cutoffLowHz
                Text(
                    "CH2 ($ch2Label): Peak ${String.format("%.2f", ch2Summary.peakGainDb)} dB" +
                        (ch2Fc?.let { " • fc ${DomainSimulators.formatEng(it, "Hz")}" } ?: ""),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labColors.traceChannels[1]
                )
            }
        }
    }
}

@Composable
private fun BodeMagnitudePlotCard(
    acPts: List<AcFrequencyPoint>,
    ch1Node: Int,
    ch2Node: Int,
    ch1Label: String,
    ch2Label: String?,
    summary: BodeNodeSummary?,
    cursorFrac: Float,
    ch1Color: Color,
    ch2Color: Color
) {
    val allDb = remember(acPts, ch1Node, ch2Node) {
        buildList {
            acPts.forEach { pt ->
                add(pt.nodeMagnitudesDb[ch1Node] ?: -80.0)
                if (ch2Node > 0) add(pt.nodeMagnitudesDb[ch2Node] ?: -80.0)
            }
        }
    }
    val rawMax = (allDb.maxOrNull() ?: 5.0).coerceIn(-20.0, 80.0)
    val rawMin = (allDb.minOrNull() ?: -40.0).coerceIn(-120.0, rawMax - 10.0)
    val maxDb = (ceil(rawMax / 10.0) * 10.0 + 5.0).coerceAtLeast(10.0)
    val minDb = (floor(rawMin / 10.0) * 10.0 - 5.0).coerceAtMost(maxDb - 30.0).coerceAtLeast(-100.0)
    val dbSpan = (maxDb - minDb).coerceAtLeast(20.0)
    val thresholdDb = (summary?.peakGainDb ?: 0.0) - 3.0103

    val labColors = LocalLabColors.current
    val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridMajor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val gridMinor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val zeroLine = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val labelMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val cursorColor = MaterialTheme.colorScheme.onSurface
    val warnColor = labColors.warningColor

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Bode Magnitude |H(jω)| (dB)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    if (ch2Label != null) "CH1: $ch1Label  |  CH2: $ch2Label" else "CH1: $ch1Label",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelMuted
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(195.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(plotBg)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("scope_bode_mag_canvas")
                ) {
                    val w = size.width
                    val h = size.height
                    val fMinLog = log10(acPts.first().frequencyHz.coerceAtLeast(1e-3))
                    val fMaxLog = log10(acPts.last().frequencyHz.coerceAtLeast(1e-2)).coerceAtLeast(fMinLog + 0.1)
                    val logSpan = fMaxLog - fMinLog

                    fun freqToX(fHz: Double): Float =
                        ((log10(fHz.coerceAtLeast(1e-3)) - fMinLog) / logSpan * w).toFloat().coerceIn(0f, w)

                    fun dbToY(db: Double): Float =
                        ((maxDb - db) / dbSpan * h).toFloat().coerceIn(0f, h)

                    // Logarithmic vertical decade grid + sub-ticks
                    val minDec = floor(fMinLog).toInt()
                    val maxDec = ceil(fMaxLog).toInt()
                    for (dec in minDec..maxDec) {
                        val fDec = 10.0.pow(dec.toDouble())
                        val xMain = freqToX(fDec)
                        if (xMain > 1f && xMain < w - 1f) {
                            drawLine(gridMajor, Offset(xMain, 0f), Offset(xMain, h), 1.3f)
                        }
                        for (sub in listOf(2, 3, 5)) {
                            val xSub = freqToX(fDec * sub)
                            if (xSub > 1f && xSub < w - 1f) {
                                drawLine(gridMinor, Offset(xSub, 0f), Offset(xSub, h), 0.8f)
                            }
                        }
                    }

                    // Horizontal dB lines
                    val stepDb = if (dbSpan > 65.0) 20 else 10
                    var dbTick = (ceil(minDb / stepDb) * stepDb).toInt()
                    while (dbTick <= maxDb.toInt()) {
                        val y = dbToY(dbTick.toDouble())
                        val isZero = dbTick == 0
                        drawLine(
                            color = if (isZero) zeroLine else gridMinor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = if (isZero) 1.6f else 1f
                        )
                        dbTick += stepDb
                    }

                    // -3 dB threshold dashed reference line
                    if (thresholdDb in minDb..maxDb) {
                        val y3 = dbToY(thresholdDb)
                        drawLine(
                            color = warnColor.copy(alpha = 0.7f),
                            start = Offset(0f, y3),
                            end = Offset(w, y3),
                            strokeWidth = 1.4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    }

                    fun plotMagTrace(nodeId: Int, color: Color) {
                        if (nodeId <= 0) return
                        val path = Path()
                        acPts.forEachIndexed { i, pt ->
                            val x = freqToX(pt.frequencyHz)
                            val y = dbToY((pt.nodeMagnitudesDb[nodeId] ?: minDb).coerceIn(minDb, maxDb))
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                    }

                    if (ch2Node > 0) plotMagTrace(ch2Node, ch2Color)
                    plotMagTrace(ch1Node, ch1Color)

                    // -3 dB cutoff marker dots
                    summary?.cutoffLowHz?.let { fc ->
                        drawCircle(warnColor, radius = 5.5f, center = Offset(freqToX(fc), dbToY(thresholdDb)))
                    }
                    summary?.cutoffHighHz?.let { fc ->
                        drawCircle(warnColor, radius = 5.5f, center = Offset(freqToX(fc), dbToY(thresholdDb)))
                    }

                    // Synchronized frequency cursor
                    val cx = w * cursorFrac.coerceIn(0f, 1f)
                    drawLine(cursorColor.copy(alpha = 0.75f), Offset(cx, 0f), Offset(cx, h), 1.5f)
                }

                // Scale tags
                Text(
                    "${maxDb.roundToInt()} dB",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelMuted,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                if (thresholdDb in minDb..maxDb) {
                    Text(
                        "-3dB @ ${String.format("%.1f", summary?.peakGainDb ?: 0.0)}dB",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = warnColor,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
                Text(
                    "${minDb.roundToInt()} dB",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelMuted,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
    }
}

@Composable
private fun BodePhasePlotCard(
    acPts: List<AcFrequencyPoint>,
    ch1Node: Int,
    ch2Node: Int,
    ch1Label: String,
    ch2Label: String?,
    cursorFrac: Float,
    ch1Color: Color,
    ch2Color: Color
) {
    val allPhases = remember(acPts, ch1Node, ch2Node) {
        buildList {
            acPts.forEach { pt ->
                add(pt.nodePhasesDeg[ch1Node] ?: 0.0)
                if (ch2Node > 0) add(pt.nodePhasesDeg[ch2Node] ?: 0.0)
            }
        }
    }
    val rawMax = allPhases.maxOrNull() ?: 0.0
    val rawMin = allPhases.minOrNull() ?: -90.0
    val maxPh = (ceil(max(rawMax, 15.0) / 45.0) * 45.0).coerceAtMost(360.0)
    val minPh = (floor(min(rawMin, -45.0) / 45.0) * 45.0).coerceAtLeast(-360.0).coerceAtMost(maxPh - 90.0)
    val phSpan = (maxPh - minPh).coerceAtLeast(90.0)

    val labColors = LocalLabColors.current
    val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridMajor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val gridMinor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val zeroLine = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val labelMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val cursorColor = MaterialTheme.colorScheme.onSurface
    val ref180Color = labColors.traceChannels[3]

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Bode Phase ∠H(jω) (deg)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${minPh.roundToInt()}° .. +${maxPh.roundToInt()}°",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelMuted
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(plotBg)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("scope_bode_phase_canvas")
                ) {
                    val w = size.width
                    val h = size.height
                    val fMinLog = log10(acPts.first().frequencyHz.coerceAtLeast(1e-3))
                    val fMaxLog = log10(acPts.last().frequencyHz.coerceAtLeast(1e-2)).coerceAtLeast(fMinLog + 0.1)
                    val logSpan = fMaxLog - fMinLog

                    fun freqToX(fHz: Double): Float =
                        ((log10(fHz.coerceAtLeast(1e-3)) - fMinLog) / logSpan * w).toFloat().coerceIn(0f, w)

                    fun phToY(deg: Double): Float =
                        ((maxPh - deg) / phSpan * h).toFloat().coerceIn(0f, h)

                    val minDec = floor(fMinLog).toInt()
                    val maxDec = ceil(fMaxLog).toInt()
                    for (dec in minDec..maxDec) {
                        val fDec = 10.0.pow(dec.toDouble())
                        val xMain = freqToX(fDec)
                        if (xMain > 1f && xMain < w - 1f) {
                            drawLine(gridMajor, Offset(xMain, 0f), Offset(xMain, h), 1.3f)
                        }
                        for (sub in listOf(2, 3, 5)) {
                            val xSub = freqToX(fDec * sub)
                            if (xSub > 1f && xSub < w - 1f) {
                                drawLine(gridMinor, Offset(xSub, 0f), Offset(xSub, h), 0.8f)
                            }
                        }
                    }

                    // Horizontal 45° / 90° gridlines
                    val stepDeg = if (phSpan > 225.0) 90 else 45
                    var degTick = (ceil(minPh / stepDeg) * stepDeg).toInt()
                    while (degTick <= maxPh.toInt()) {
                        val y = phToY(degTick.toDouble())
                        val isZero = degTick == 0
                        val isMinus180 = degTick == -180 || degTick == 180
                        drawLine(
                            color = when {
                                isZero -> zeroLine
                                isMinus180 -> ref180Color.copy(alpha = 0.55f)
                                else -> gridMinor
                            },
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = if (isZero) 1.6f else 1f,
                            pathEffect = if (isMinus180) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
                        )
                        degTick += stepDeg
                    }

                    fun plotPhaseTrace(nodeId: Int, color: Color) {
                        if (nodeId <= 0) return
                        val path = Path()
                        acPts.forEachIndexed { i, pt ->
                            val x = freqToX(pt.frequencyHz)
                            val y = phToY((pt.nodePhasesDeg[nodeId] ?: 0.0).coerceIn(minPh, maxPh))
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color, style = Stroke(width = 3.0f, cap = StrokeCap.Round))
                    }

                    if (ch2Node > 0) plotPhaseTrace(ch2Node, ch2Color)
                    plotPhaseTrace(ch1Node, ch1Color)

                    val cx = w * cursorFrac.coerceIn(0f, 1f)
                    drawLine(cursorColor.copy(alpha = 0.75f), Offset(cx, 0f), Offset(cx, h), 1.5f)
                }

                Text(
                    "${maxPh.roundToInt()}°",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelMuted,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                Text(
                    "${minPh.roundToInt()}°",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelMuted,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
            val midFreq = sqrt(acPts.first().frequencyHz * acPts.last().frequencyHz)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    DomainSimulators.formatEng(acPts.first().frequencyHz, "Hz"),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    DomainSimulators.formatEng(midFreq, "Hz"),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    DomainSimulators.formatEng(acPts.last().frequencyHz, "Hz"),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BodeEmptyCard(msg: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Text(
            msg,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}

private fun formatCleanFreqInput(value: Double): String {
    return if (value >= 1.0 && abs(value - value.roundToLong()) < 1e-6) {
        value.roundToLong().toString()
    } else {
        String.format("%.2f", value).trimEnd('0').trimEnd('.')
    }
}
