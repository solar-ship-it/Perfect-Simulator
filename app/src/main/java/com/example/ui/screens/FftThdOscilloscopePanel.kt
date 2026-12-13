package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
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
import androidx.compose.ui.unit.dp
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
import kotlin.math.max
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
    var windowType by remember { mutableStateOf(FftWindowType.HANN) }
    var displayScale by remember { mutableStateOf(FftDisplayScale.DECIBELS_DBC) }
    var includeDc by remember { mutableStateOf(false) }
    var harmonicZoom by remember { mutableStateOf(true) }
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

        // Display Scale + Span + DC + CH2 Overlay Strip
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
                nodeLabel = nodeLabels[ch1Node] ?: "Node $ch1Node"
            )

            SpectrumAnalyzerCanvasCard(
                ch1Fft = ch1Fft,
                ch2Fft = ch2Fft,
                displayScale = displayScale,
                harmonicZoom = harmonicZoom,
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
    nodeLabel: String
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
    harmonicZoom: Boolean,
    cursorFrac: Float,
    onCursorChange: (Float) -> Unit,
    ch1Color: Color,
    ch2Color: Color
) {
    val maxFreqHz = remember(ch1Fft, harmonicZoom) {
        if (!harmonicZoom || ch1Fft.fundamentalHz <= 0.0) ch1Fft.nyquistHz
        else (ch1Fft.fundamentalHz * 14.0).coerceIn(400.0, ch1Fft.nyquistHz)
    }

    val visibleEndIdx = remember(ch1Fft, maxFreqHz) {
        val idx = ch1Fft.frequenciesHz.indexOfLast { it <= maxFreqHz }
        if (idx >= 4) idx else ch1Fft.frequenciesHz.lastIndex
    }

    val cursorBin = ((cursorFrac * visibleEndIdx).roundToInt()).coerceIn(0, visibleEndIdx.coerceAtLeast(0))
    val cursorFreq = ch1Fft.frequenciesHz.getOrElse(cursorBin) { 0.0 }
    val cursorRms = ch1Fft.magnitudesRmsV.getOrElse(cursorBin) { 0.0 }
    val cursorDbc = ch1Fft.magnitudesDbc.getOrElse(cursorBin) { -120.0 }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Harmonic Spectrum (${displayScale.label})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "0 .. ${DomainSimulators.formatEng(maxFreqHz, "Hz")}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF040810))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .testTag("fft_spectrum_canvas")
            ) {
                Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                    val w = size.width
                    val h = size.height
                    val count = (visibleEndIdx + 1).coerceAtLeast(2)
                    val freqs = ch1Fft.frequenciesHz

                    fun xOfFreq(f: Double): Float =
                        ((f / maxFreqHz.coerceAtLeast(1.0)) * w).toFloat().coerceIn(0f, w)

                    val maxLinearRms = max(
                        ch1Fft.magnitudesRmsV.take(count).maxOrNull() ?: 1.0,
                        ch2Fft?.magnitudesRmsV?.take(count)?.maxOrNull() ?: 0.0
                    ).coerceAtLeast(1e-6)
                    val maxPctH1 = max(
                        100.0,
                        ch1Fft.magnitudesPctH1.take(count).maxOrNull() ?: 100.0
                    )

                    fun yOfBin(res: FftDistortionResult, idx: Int): Float {
                        val norm = when (displayScale) {
                            FftDisplayScale.DECIBELS_DBC -> {
                                val db = res.magnitudesDbc.getOrElse(idx) { -100.0 }.coerceIn(-100.0, 10.0)
                                ((db + 100.0) / 105.0).toFloat().coerceIn(0f, 1f)
                            }
                            FftDisplayScale.LINEAR_RMS -> {
                                (res.magnitudesRmsV.getOrElse(idx) { 0.0 } / maxLinearRms).toFloat().coerceIn(0f, 1f)
                            }
                            FftDisplayScale.PERCENT_H1 -> {
                                (res.magnitudesPctH1.getOrElse(idx) { 0.0 } / maxPctH1).toFloat().coerceIn(0f, 1f)
                            }
                        }
                        return h - norm * (h * 0.92f)
                    }

                    // Horizontal grid (5 divisions)
                    for (j in 0..4) {
                        val y = h * j / 4f
                        drawLine(Color(0xFF17253B), Offset(0f, y), Offset(w, y), 1f)
                    }

                    // Harmonic frequency markers H1..H12
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    ch1Fft.harmonics.forEach { harm ->
                        if (harm.frequencyHz in 1e-3..maxFreqHz) {
                            val hx = xOfFreq(harm.frequencyHz)
                            val guideColor = if (harm.order == 1) Color(0xFFFBBF24).copy(alpha = 0.45f)
                            else Color(0xFF334155).copy(alpha = 0.7f)
                            drawLine(guideColor, Offset(hx, 0f), Offset(hx, h), 1f, pathEffect = dash)
                        }
                    }

                    // Shaded CH1 spectrum polygon + stroke
                    val fillPath = Path()
                    val strokePath = Path()
                    for (i in 0 until count) {
                        val x = xOfFreq(freqs[i])
                        val y = yOfBin(ch1Fft, i)
                        if (i == 0) {
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                            strokePath.moveTo(x, y)
                        } else {
                            fillPath.lineTo(x, y)
                            strokePath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(xOfFreq(freqs[count - 1]), h)
                    fillPath.close()
                    drawPath(fillPath, ch1Color.copy(alpha = 0.20f))
                    drawPath(strokePath, ch1Color, style = Stroke(width = 2.5f, cap = StrokeCap.Round))

                    // Highlight detected harmonic peaks H1..H12
                    ch1Fft.harmonics.forEach { harm ->
                        if (harm.frequencyHz in 1e-3..maxFreqHz) {
                            val nearestIdx = ((harm.frequencyHz / ch1Fft.binResolutionHz).roundToInt()).coerceIn(0, count - 1)
                            val cx = xOfFreq(harm.frequencyHz)
                            val cy = yOfBin(ch1Fft, nearestIdx)
                            val dotColor = when {
                                harm.order == 1 -> Color(0xFFFBBF24)
                                harm.exceedsIeeeIndivLimit -> Color(0xFFF87171)
                                harm.isOdd -> Color(0xFF38BDF8)
                                else -> Color(0xFFF472B6)
                            }
                            drawCircle(dotColor, radius = if (harm.order == 1) 6f else 4.5f, center = Offset(cx, cy))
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
                    drawLine(Color.White.copy(alpha = 0.75f), Offset(curX, 0f), Offset(curX, h), 1.5f)
                    drawCircle(Color.White, radius = 5f, center = Offset(curX, curY))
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
                    "${String.format("%.3f", cursorRms)} Vrms (${String.format("%.1f", cursorDbc)} dBc)",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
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
                    fundColor = Color(0xFFFBBF24),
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
