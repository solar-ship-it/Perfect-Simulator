package com.example.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PictureAsPdf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.storage.LabChartSeries
import com.example.data.storage.LabReportExporter
import com.example.data.storage.LabReportPayload
import com.example.simulation.DomainSimulators
import com.example.simulation.FftDisplayScale
import com.example.simulation.FftDistortionAnalyzer
import com.example.simulation.FftDistortionResult
import com.example.simulation.FftHarmonicBin
import com.example.simulation.FftWindowType
import com.example.simulation.SimulationMode
import com.example.simulation.TimeStepSample
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun FftThdOscilloscopePanel(
    samples: List<TimeStepSample>,
    nodeLabels: Map<Int, String>,
    ch1Node: Int,
    ch2Node: Int,
    onRunMode: (SimulationMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val context = LocalContext.current
    var windowType by remember { mutableStateOf(FftWindowType.HANN) }
    var displayScale by remember { mutableStateOf(FftDisplayScale.DECIBELS_DBC) }
    var includeDc by remember { mutableStateOf(false) }
    var harmonicZoom by remember { mutableStateOf(true) }
    var logFreqAxis by remember { mutableStateOf(false) }
    var compareCh2 by remember { mutableStateOf(false) }
    var cursorFrac by remember(ch1Node, samples.size) { mutableFloatStateOf(0.2f) }

    val dt = remember(samples) {
        if (samples.size < 2) 0.0
        else (samples.last().timeSec - samples.first().timeSec) / (samples.size - 1).coerceAtLeast(1)
    }
    val fs = remember(dt) { if (dt > 1e-12) 1.0 / dt else 0.0 }

    val ch1Fft = remember(samples, ch1Node, fs, windowType, includeDc) {
        if (samples.size < 8 || fs <= 0.0) null
        else FftDistortionAnalyzer.analyze(
            samples = samples.map { it.nodeVoltages[ch1Node] ?: 0.0 },
            sampleRateHz = fs,
            windowType = windowType,
            includeDc = includeDc
        )
    }

    val ch2Fft = remember(samples, ch2Node, fs, windowType, includeDc, compareCh2) {
        if (!compareCh2 || ch2Node <= 0 || samples.size < 8 || fs <= 0.0) null
        else FftDistortionAnalyzer.analyze(
            samples = samples.map { it.nodeVoltages[ch2Node] ?: 0.0 },
            sampleRateHz = fs,
            windowType = windowType,
            includeDc = includeDc
        )
    }

    if (ch1Fft == null || ch1Fft.frequenciesHz.isEmpty()) {
        Card(
            modifier = modifier.fillMaxWidth().testTag("fft_empty_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Default.GraphicEq,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Capture a transient waveform to analyze its FFT harmonic spectrum, THD, SINAD, SFDR, and signal purity.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = { onRunMode(SimulationMode.TRANSIENT) },
                    modifier = Modifier.testTag("fft_run_capture_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Capture Waveform")
                }
            }
        }
        return
    }

    val ch1Label = nodeLabels[ch1Node] ?: "Node $ch1Node"
    val maxFreqHz = remember(ch1Fft, harmonicZoom) {
        if (!harmonicZoom || ch1Fft.fundamentalHz <= 0.0) ch1Fft.nyquistHz
        else (ch1Fft.fundamentalHz * 14.0).coerceIn(400.0, ch1Fft.nyquistHz)
    }

    fun exportFftPdf() {
        val visibleEnd = ch1Fft.frequenciesHz.indexOfLast { it <= maxFreqHz }.coerceAtLeast(2)
        val stride = max(1, (visibleEnd + 1) / 140)
        val chartPts = (0..visibleEnd step stride).map { idx ->
            val f = ch1Fft.frequenciesHz[idx]
            val y = when (displayScale) {
                FftDisplayScale.DECIBELS_DBC -> ch1Fft.magnitudesDbc.getOrElse(idx) { -100.0 }.coerceIn(-100.0, 10.0)
                FftDisplayScale.LINEAR_RMS -> ch1Fft.magnitudesRmsV.getOrElse(idx) { 0.0 }
                FftDisplayScale.PERCENT_H1 -> ch1Fft.magnitudesPctH1.getOrElse(idx) { 0.0 }
            }
            f to y
        }
        val rows = buildList {
            add("Channel" to ch1Label)
            add("Window / FFT" to "${ch1Fft.windowType.label} (${ch1Fft.fftSize}-pt, fs=${DomainSimulators.formatEng(ch1Fft.sampleRateHz, "Hz")})")
            add("Fundamental f0" to "${String.format("%.2f", ch1Fft.fundamentalHz)} Hz (${String.format("%.3f", ch1Fft.fundamentalRmsV)} Vrms)")
            add("THD-F / THD-R" to "${String.format("%.2f", ch1Fft.thdFPercent)}% / ${String.format("%.2f", ch1Fft.thdRPercent)}%")
            add("THD+N" to "${String.format("%.2f", ch1Fft.thdPlusNPercent)}%")
            add("SINAD / SFDR / ENOB" to "${String.format("%.1f", ch1Fft.sinadDb)} dB / ${String.format("%.1f", ch1Fft.sfdrDb)} dBc / ${String.format("%.1f", ch1Fft.enobBits)} bits")
            add("Purity / IEEE 519" to "${String.format("%.1f", ch1Fft.purityScorePercent)}% (${if (ch1Fft.ieee519Compliant) "PASS" else ch1Fft.purityGrade})")
            ch1Fft.harmonics.take(7).forEach { h ->
                add("H${h.order} (${String.format("%.0f", h.frequencyHz)} Hz)" to "${String.format("%.3f", h.rmsV)} V • ${String.format("%.2f", h.percentOfH1)}% (${String.format("%.1f", h.dbcRelative)} dBc)")
            }
        }
        val payload = LabReportPayload(
            id = "fft_thd_ch$ch1Node",
            title = "FFT & THD Spectrum Report",
            category = "Virtual Oscilloscope",
            subtitle = "$ch1Label • ${ch1Fft.windowType.label} Window",
            formula = "THD-F = sqrt(sum(Vn^2, n>=2)) / V1 * 100%",
            keyValues = rows,
            chartTitle = "Harmonic Spectrum (${displayScale.label})",
            chartXLabel = "Frequency (Hz)",
            chartYUnit = displayScale.label,
            chartSeries = listOf(
                LabChartSeries(
                    label = "CH1 (${ch1Label.take(14)})",
                    colorRgb = AndroidColor.rgb(37, 99, 235),
                    points = chartPts
                )
            )
        )
        LabReportExporter.shareLabPdf(context, payload)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Window Selector Strip (fixed above verticalScroll)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FftWindowType.entries.forEach { win ->
                FilterChip(
                    selected = windowType == win,
                    onClick = { windowType = win },
                    label = { Text(win.shortLabel) },
                    modifier = Modifier.testTag("fft_win_${win.name.lowercase()}")
                )
            }
        }

        // Display Scale + Span + Log Axis + DC + CH2 Overlay Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FftDisplayScale.entries.forEach { scale ->
                FilterChip(
                    selected = displayScale == scale,
                    onClick = { displayScale = scale },
                    label = { Text(scale.label) },
                    modifier = Modifier.testTag("fft_scale_${scale.name.lowercase()}")
                )
            }
            FilterChip(
                selected = harmonicZoom,
                onClick = { harmonicZoom = !harmonicZoom },
                label = { Text(if (harmonicZoom) "Harmonic Zoom" else "Full Nyquist") },
                modifier = Modifier.testTag("fft_span_chip")
            )
            FilterChip(
                selected = logFreqAxis,
                onClick = { logFreqAxis = !logFreqAxis },
                label = { Text(if (logFreqAxis) "Log Hz" else "Lin Hz") },
                modifier = Modifier.testTag("fft_log_axis_chip")
            )
            FilterChip(
                selected = includeDc,
                onClick = { includeDc = !includeDc },
                label = { Text(if (includeDc) "DC+AC" else "AC Only") },
                modifier = Modifier.testTag("fft_dc_chip")
            )
            if (ch2Node > 0) {
                FilterChip(
                    selected = compareCh2,
                    onClick = { compareCh2 = !compareCh2 },
                    label = { Text("Compare CH2") },
                    modifier = Modifier.testTag("fft_compare_ch2_chip")
                )
            }
        }

        // Scrollable Analytical Cards & Spectrum Canvas
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PuritySummaryCard(
                result = ch1Fft,
                nodeLabel = ch1Label,
                onSharePdf = ::exportFftPdf
            )

            SpectrumAnalyzerCanvasCard(
                ch1Fft = ch1Fft,
                ch2Fft = ch2Fft,
                displayScale = displayScale,
                maxFreqHz = maxFreqHz,
                logFreqAxis = logFreqAxis,
                cursorFrac = cursorFrac,
                onCursorChange = { cursorFrac = it },
                ch1Color = labColors.traceChannels[0],
                ch2Color = labColors.traceChannels[1]
            )

            HarmonicsBreakdownCard(result = ch1Fft)
        }
    }
}

@Composable
private fun PuritySummaryCard(
    result: FftDistortionResult,
    nodeLabel: String,
    onSharePdf: () -> Unit
) {
    val labColors = LocalLabColors.current
    val gradeColor = when {
        result.thdFPercent < 3.0 -> labColors.logicHigh
        result.ieee519Compliant -> labColors.voltagePositive
        result.thdFPercent <= 15.0 -> labColors.warningColor
        else -> labColors.faultColor
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("fft_thd_summary_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "$nodeLabel • ${result.windowType.label} (${result.fftSize}-pt)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "fs=${DomainSimulators.formatEng(result.sampleRateHz, "Hz")} • Δf=${String.format("%.1f", result.binResolutionHz)} Hz • ${result.sampleCount} samples",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = gradeColor.copy(alpha = 0.18f),
                        modifier = Modifier.testTag("fft_purity_badge")
                    ) {
                        Text(
                            if (result.ieee519Compliant) "IEEE 519 PASS" else result.purityGrade,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = gradeColor
                        )
                    }
                    IconButton(
                        onClick = onSharePdf,
                        modifier = Modifier.testTag("fft_share_pdf_btn")
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = "Share FFT & THD PDF Report",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Text(
                "f₀=${String.format("%.1f", result.fundamentalHz)} Hz • H₁=${String.format("%.3f", result.fundamentalRmsV)} Vrms • DC=${String.format("%+.3f", result.dcOffsetV)} V",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = labColors.voltagePositive,
                modifier = Modifier.testTag("fft_fundamental_text")
            )

            Text(
                "THD-F: ${String.format("%.2f", result.thdFPercent)}% • THD-R: ${String.format("%.2f", result.thdRPercent)}% • THD+N: ${String.format("%.2f", result.thdPlusNPercent)}%",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = gradeColor,
                modifier = Modifier.testTag("fft_thd_text")
            )

            Text(
                "SINAD: ${String.format("%.1f", result.sinadDb)} dB • SFDR: ${String.format("%.1f", result.sfdrDb)} dBc • ENOB: ${String.format("%.1f", result.enobBits)} bits",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.testTag("fft_purity_metrics_text")
            )

            Text(
                "Purity: ${String.format("%.1f", result.purityScorePercent)}% • CF=${String.format("%.2f", result.crestFactor)} • Odd=${String.format("%.3f", result.oddHarmonicRmsV)}V / Even=${String.format("%.3f", result.evenHarmonicRmsV)}V",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("fft_odd_even_text")
            )
        }
    }
}

@Composable
private fun SpectrumAnalyzerCanvasCard(
    ch1Fft: FftDistortionResult,
    ch2Fft: FftDistortionResult?,
    displayScale: FftDisplayScale,
    maxFreqHz: Double,
    logFreqAxis: Boolean,
    cursorFrac: Float,
    onCursorChange: (Float) -> Unit,
    ch1Color: Color,
    ch2Color: Color
) {
    val visibleEndIdx = remember(ch1Fft, maxFreqHz) {
        val idx = ch1Fft.frequenciesHz.indexOfLast { it <= maxFreqHz }
        if (idx >= 4) idx else ch1Fft.frequenciesHz.lastIndex
    }

    val minLogFreq = remember(ch1Fft) {
        (ch1Fft.binResolutionHz.coerceAtLeast(1.0)).coerceAtMost(maxFreqHz * 0.1)
    }

    val cursorBin = remember(cursorFrac, visibleEndIdx, ch1Fft, maxFreqHz, logFreqAxis, minLogFreq) {
        if (visibleEndIdx <= 0) 0
        else if (!logFreqAxis) {
            ((cursorFrac * visibleEndIdx).roundToInt()).coerceIn(0, visibleEndIdx)
        } else {
            val lo = log10(minLogFreq.coerceAtLeast(1e-3))
            val hi = log10(maxFreqHz.coerceAtLeast(minLogFreq * 2.0))
            val targetF = 10.0.pow(lo + cursorFrac * (hi - lo))
            ((targetF / ch1Fft.binResolutionHz.coerceAtLeast(1e-6)).roundToInt()).coerceIn(0, visibleEndIdx)
        }
    }
    val cursorFreq = ch1Fft.frequenciesHz.getOrElse(cursorBin) { 0.0 }
    val cursorRms = ch1Fft.magnitudesRmsV.getOrElse(cursorBin) { 0.0 }
    val cursorDbc = ch1Fft.magnitudesDbc.getOrElse(cursorBin) { -120.0 }
    val cursorPct = ch1Fft.magnitudesPctH1.getOrElse(cursorBin) { 0.0 }
    val latestOnCursorChange by rememberUpdatedState(onCursorChange)

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Harmonic Spectrum (${displayScale.label})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${if (logFreqAxis) "Log" else "Lin"} • 0 .. ${DomainSimulators.formatEng(maxFreqHz, "Hz")}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val labColors = LocalLabColors.current
            val textMeasurer = rememberTextMeasurer()
            val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
            val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            val guideMuted = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            val fundColor = labColors.warningColor
            val faultColor = labColors.faultColor
            val oddColor = labColors.currentFlow
            val evenColor = labColors.traceChannels[3]
            val cursorColor = MaterialTheme.colorScheme.onSurface

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(plotBg)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .testTag("fft_spectrum_canvas")
                    .pointerInput(maxFreqHz, logFreqAxis) {
                        val padLeftPx = 42.dp.toPx()
                        val padRightPx = 10.dp.toPx()
                        fun updateFromX(x: Float) {
                            val plotW = (size.width - padLeftPx - padRightPx).coerceAtLeast(1f)
                            val frac = ((x - padLeftPx) / plotW).coerceIn(0f, 1f)
                            latestOnCursorChange(frac)
                        }
                        detectTapGestures { offset -> updateFromX(offset.x) }
                    }
                    .pointerInput(maxFreqHz, logFreqAxis) {
                        val padLeftPx = 42.dp.toPx()
                        val padRightPx = 10.dp.toPx()
                        fun updateFromX(x: Float) {
                            val plotW = (size.width - padLeftPx - padRightPx).coerceAtLeast(1f)
                            val frac = ((x - padLeftPx) / plotW).coerceIn(0f, 1f)
                            latestOnCursorChange(frac)
                        }
                        detectDragGestures { change, _ ->
                            change.consume()
                            updateFromX(change.position.x)
                        }
                    }
            ) {
                Canvas(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
                    val padLeft = 42.dp.toPx()
                    val padRight = 10.dp.toPx()
                    val padTop = 14.dp.toPx()
                    val padBottom = 18.dp.toPx()
                    val w = (size.width - padLeft - padRight).coerceAtLeast(1f)
                    val h = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val count = (visibleEndIdx + 1).coerceAtLeast(2)
                    val freqs = ch1Fft.frequenciesHz
                    val loLog = log10(minLogFreq.coerceAtLeast(1e-3))
                    val hiLog = log10(maxFreqHz.coerceAtLeast(minLogFreq * 2.0))
                    val logSpan = (hiLog - loLog).coerceAtLeast(0.1)

                    fun xOfFreq(f: Double): Float {
                        val norm = if (!logFreqAxis) {
                            (f / maxFreqHz.coerceAtLeast(1.0))
                        } else {
                            if (f <= 1e-6) 0.0 else ((log10(f.coerceAtLeast(minLogFreq)) - loLog) / logSpan)
                        }
                        return padLeft + (norm * w).toFloat().coerceIn(0f, w)
                    }

                    val maxLinearRms = max(
                        ch1Fft.magnitudesRmsV.take(count).maxOrNull() ?: 1.0,
                        ch2Fft?.magnitudesRmsV?.take(count)?.maxOrNull() ?: 0.0
                    ).coerceAtLeast(1e-6)
                    val maxPctH1 = max(
                        100.0,
                        ch1Fft.magnitudesPctH1.take(count).maxOrNull() ?: 100.0
                    )

                    fun yOfNorm(norm: Float): Float = padTop + h - norm.coerceIn(0f, 1f) * h

                    fun yOfBin(res: FftDistortionResult, idx: Int): Float {
                        val norm = when (displayScale) {
                            FftDisplayScale.DECIBELS_DBC -> {
                                val db = res.magnitudesDbc.getOrElse(idx) { -100.0 }.coerceIn(-100.0, 5.0)
                                ((db + 100.0) / 105.0).toFloat().coerceIn(0f, 1f)
                            }
                            FftDisplayScale.LINEAR_RMS -> {
                                (res.magnitudesRmsV.getOrElse(idx) { 0.0 } / maxLinearRms).toFloat().coerceIn(0f, 1f)
                            }
                            FftDisplayScale.PERCENT_H1 -> {
                                (res.magnitudesPctH1.getOrElse(idx) { 0.0 } / maxPctH1).toFloat().coerceIn(0f, 1f)
                            }
                        }
                        return yOfNorm(norm)
                    }

                    val axisStyle = TextStyle(
                        color = axisTextColor,
                        fontSize = 8.5.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )

                    // Horizontal grid (5 divisions) + Y-axis numeric labels
                    for (j in 0..4) {
                        val fracTop = j / 4f
                        val y = padTop + h * fracTop
                        drawLine(gridLine, Offset(padLeft, y), Offset(padLeft + w, y), 1f)
                        val lbl = when (displayScale) {
                            FftDisplayScale.DECIBELS_DBC -> "${(5 - j * 26.25).roundToInt()}"
                            FftDisplayScale.LINEAR_RMS -> String.format("%.2f", maxLinearRms * (1f - fracTop))
                            FftDisplayScale.PERCENT_H1 -> "${(maxPctH1 * (1f - fracTop)).roundToInt()}%"
                        }
                        val layout = textMeasurer.measure(lbl, axisStyle, maxLines = 1)
                        drawText(
                            layout,
                            topLeft = Offset((padLeft - layout.size.width - 4.dp.toPx()).coerceAtLeast(2f), y - layout.size.height / 2f)
                        )
                    }

                    // X-axis frequency tick labels
                    val tickCount = 4
                    for (t in 0..tickCount) {
                        val frac = t.toFloat() / tickCount
                        val fTick = if (!logFreqAxis) {
                            maxFreqHz * frac
                        } else {
                            10.0.pow(loLog + frac * logSpan)
                        }
                        val tx = padLeft + w * frac
                        val lbl = DomainSimulators.formatEng(fTick, "Hz").replace(".00 ", " ").replace(".0 ", " ")
                        val layout = textMeasurer.measure(lbl, axisStyle, maxLines = 1)
                        val textX = (tx - layout.size.width / 2f).coerceIn(padLeft, padLeft + w - layout.size.width)
                        drawText(layout, topLeft = Offset(textX, padTop + h + 3.dp.toPx()))
                    }

                    // IEEE 519 3% individual harmonic limit reference in % H1 mode
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    if (displayScale == FftDisplayScale.PERCENT_H1) {
                        val limitY = yOfNorm((3.0 / maxPctH1).toFloat())
                        drawLine(
                            color = faultColor.copy(alpha = 0.65f),
                            start = Offset(padLeft, limitY),
                            end = Offset(padLeft + w, limitY),
                            strokeWidth = 1.2f,
                            pathEffect = dash
                        )
                    }

                    // Harmonic frequency vertical guide lines
                    ch1Fft.harmonics.forEach { harm ->
                        if (harm.frequencyHz in 1e-3..maxFreqHz) {
                            val hx = xOfFreq(harm.frequencyHz)
                            val guideColor = if (harm.order == 1) fundColor.copy(alpha = 0.5f) else guideMuted
                            drawLine(guideColor, Offset(hx, padTop), Offset(hx, padTop + h), 1f, pathEffect = dash)
                        }
                    }

                    // Shaded CH1 spectrum polygon + stroke
                    val fillPath = Path()
                    val strokePath = Path()
                    for (i in 0 until count) {
                        val x = xOfFreq(freqs[i])
                        val y = yOfBin(ch1Fft, i)
                        if (i == 0) {
                            fillPath.moveTo(x, padTop + h)
                            fillPath.lineTo(x, y)
                            strokePath.moveTo(x, y)
                        } else {
                            fillPath.lineTo(x, y)
                            strokePath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(xOfFreq(freqs[count - 1]), padTop + h)
                    fillPath.close()
                    drawPath(fillPath, ch1Color.copy(alpha = 0.20f))
                    drawPath(strokePath, ch1Color, style = Stroke(width = 2.5f, cap = StrokeCap.Round))

                    // Highlight detected harmonic peaks H1..H12 + peak labels
                    var lastLabelX = -100f
                    ch1Fft.harmonics.take(12).forEach { harm ->
                        if (harm.frequencyHz in 1e-3..maxFreqHz) {
                            val nearestIdx = ((harm.frequencyHz / ch1Fft.binResolutionHz).roundToInt()).coerceIn(0, count - 1)
                            val cx = xOfFreq(harm.frequencyHz)
                            val cy = yOfBin(ch1Fft, nearestIdx)
                            val dotColor = when {
                                harm.order == 1 -> fundColor
                                harm.exceedsIeeeIndivLimit -> faultColor
                                harm.isOdd -> oddColor
                                else -> evenColor
                            }
                            drawCircle(dotColor, radius = if (harm.order == 1) 6f else 4.5f, center = Offset(cx, cy))
                            if (harm.order == 1 || harm.percentOfH1 >= 1.5 || harm.exceedsIeeeIndivLimit) {
                                val peakTag = textMeasurer.measure(
                                    "H${harm.order}",
                                    TextStyle(
                                        color = dotColor,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    maxLines = 1
                                )
                                val lx = (cx - peakTag.size.width / 2f).coerceIn(padLeft, padLeft + w - peakTag.size.width)
                                if (lx > lastLabelX + 4f) {
                                    drawText(peakTag, topLeft = Offset(lx, (cy - peakTag.size.height - 3.dp.toPx()).coerceAtLeast(1f)))
                                    lastLabelX = lx + peakTag.size.width
                                }
                            }
                        }
                    }

                    // Optional CH2 overlay curve
                    if (ch2Fft != null && ch2Fft.frequenciesHz.size >= count) {
                        val ch2Path = Path()
                        for (i in 0 until count) {
                            val x = xOfFreq(ch2Fft.frequenciesHz[i])
                            val y = yOfBin(ch2Fft, i)
                            if (i == 0) ch2Path.moveTo(x, y) else ch2Path.lineTo(x, y)
                        }
                        drawPath(ch2Path, ch2Color.copy(alpha = 0.85f), style = Stroke(width = 2f, pathEffect = dash))
                    }

                    // Interactive frequency cursor crosshair
                    val curX = xOfFreq(cursorFreq)
                    val curY = yOfBin(ch1Fft, cursorBin)
                    drawLine(cursorColor.copy(alpha = 0.75f), Offset(curX, padTop), Offset(curX, padTop + h), 1.5f)
                    drawCircle(cursorColor, radius = 5f, center = Offset(curX, curY))
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Cursor: ${String.format("%.1f", cursorFreq)} Hz",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.testTag("fft_cursor_readout")
                )
                Text(
                    "${String.format("%.3f", cursorRms)} Vrms • ${String.format("%.1f", cursorDbc)} dBc (${String.format("%.1f", cursorPct)}%)",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Slider(
                value = cursorFrac,
                onValueChange = onCursorChange,
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth().testTag("fft_cursor_slider")
            )
        }
    }
}

@Composable
private fun HarmonicsBreakdownCard(result: FftDistortionResult) {
    val labColors = LocalLabColors.current
    Card(
        modifier = Modifier.fillMaxWidth().testTag("fft_harmonics_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Harmonic Order Breakdown (H₁..H${result.harmonics.lastOrNull()?.order ?: 1})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "IEEE 519 Limit: ≤3% indiv.",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            result.harmonics.take(12).forEach { harm ->
                HarmonicRow(
                    harm = harm,
                    fundColor = labColors.warningColor,
                    passColor = labColors.logicHigh,
                    warnColor = labColors.faultColor
                )
            }
        }
    }
}

@Composable
private fun HarmonicRow(
    harm: FftHarmonicBin,
    fundColor: Color,
    passColor: Color,
    warnColor: Color
) {
    val barColor = when {
        harm.order == 1 -> fundColor
        harm.exceedsIeeeIndivLimit -> warnColor
        else -> passColor
    }
    val frac = (harm.percentOfH1 / 100.0).toFloat().coerceIn(0.02f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "H${harm.order} (${String.format("%.1f", harm.frequencyHz)} Hz)${if (harm.order > 1) if (harm.isOdd) " Odd" else " Even" else " Fund"}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (harm.order == 1) FontWeight.Bold else FontWeight.Medium
            )
            Text(
                "${String.format("%.3f", harm.rmsV)}V • ${String.format("%.2f", harm.percentOfH1)}% (${String.format("%.1f", harm.dbcRelative)} dBc)",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = barColor
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor)
            )
        }
    }
}
