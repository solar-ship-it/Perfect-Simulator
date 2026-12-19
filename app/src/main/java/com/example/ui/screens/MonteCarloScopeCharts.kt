package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.simulation.DomainSimulators
import com.example.simulation.MonteCarloSensitivity
import com.example.simulation.MonteCarloSweepResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

@Composable
internal fun YieldCapabilityCard(mc: MonteCarloSweepResult) {
    val labColors = LocalLabColors.current
    val yieldColor = when {
        mc.yieldPercent >= 95.0 -> labColors.logicHigh
        mc.yieldPercent >= 80.0 -> labColors.warningColor
        else -> labColors.faultColor
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("mc_scope_yield_card"),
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
                        "${mc.metricLabel} • ${mc.targetNodeLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        mc.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "${String.format("%.1f", mc.yieldPercent)}% Yield",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = yieldColor,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("mc_scope_yield_text")
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Nominal: ${formatMcMetric(mc.nominalValue, mc.metricUnit)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    "Mean: ${formatMcMetric(mc.mean, mc.metricUnit)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    "σ: ${formatMcMetric(mc.stdDev, mc.metricUnit)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Pass/Fail: ${mc.passCount}/${mc.convergedRuns}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.testTag("mc_scope_passfail_text")
                )
                Text(
                    "Cpk: ${String.format("%.2f", mc.cpk)} (Cp ${String.format("%.2f", mc.cp)})",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (mc.cpk >= 1.0) labColors.logicHigh else labColors.warningColor,
                    modifier = Modifier.testTag("mc_scope_cpk_text")
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "P05..P95: ${formatMcMetric(mc.p05, mc.metricUnit)} .. ${formatMcMetric(mc.p95, mc.metricUnit)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Spec: [${formatMcInput(mc.lowerSpecLimit)} .. ${formatMcInput(mc.upperSpecLimit)}] ${mc.metricUnit}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun HistogramPdfCard(mc: MonteCarloSweepResult) {
    val labColors = LocalLabColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Distribution Histogram & Gaussian PDF",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Min ${formatMcInput(mc.minSample)} .. Max ${formatMcInput(mc.maxSample)} ${mc.metricUnit}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
        val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        val passColor = labColors.logicHigh
        val failColor = labColors.faultColor
        val pdfColor = labColors.currentFlow
        val nomColor = labColors.warningColor

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(plotBg)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .testTag("mc_scope_histogram_canvas")
        ) {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val w = size.width
                val h = size.height
                val bins = mc.histogramBins
                if (bins.isEmpty()) return@Canvas

                val xMin = minOf(bins.first().low, mc.lowerSpecLimit)
                val xMax = maxOf(bins.last().high, mc.upperSpecLimit)
                val xSpan = (xMax - xMin).coerceAtLeast(1e-9)
                fun xOf(v: Double): Float = (((v - xMin) / xSpan) * w).toFloat().coerceIn(0f, w)

                for (i in 0..4) {
                    val y = h * i / 4f
                    drawLine(gridLine, Offset(0f, y), Offset(w, y), 1f)
                }

                val maxCount = (bins.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                bins.forEach { bin ->
                    val bx0 = xOf(bin.low)
                    val bx1 = xOf(bin.high)
                    val barW = max(2f, bx1 - bx0 - 2f)
                    val barH = ((bin.count.toDouble() / maxCount.toDouble()) * h * 0.85).toFloat()
                    val barColor = if (bin.withinSpec) passColor else failColor
                    drawRect(
                        color = barColor.copy(alpha = 0.78f),
                        topLeft = Offset(bx0 + 1f, h - barH),
                        size = Size(barW, barH)
                    )
                }

                if (mc.stdDev > 1e-12) {
                    val pdfPath = Path()
                    val binW = (bins.last().high - bins.first().low) / bins.size.coerceAtLeast(1)
                    val expectedPeak = (mc.convergedRuns * binW) / (mc.stdDev * sqrt(2.0 * PI))
                    val scalePeak = max(expectedPeak, maxCount.toDouble())
                    val steps = 60
                    for (s in 0..steps) {
                        val xv = xMin + xSpan * s / steps.toDouble()
                        val z = (xv - mc.mean) / mc.stdDev
                        val pdfCount = ((mc.convergedRuns * binW) / (mc.stdDev * sqrt(2.0 * PI))) * exp(-0.5 * z * z)
                        val py = h - ((pdfCount / scalePeak) * h * 0.85).toFloat()
                        val px = xOf(xv)
                        if (s == 0) pdfPath.moveTo(px, py) else pdfPath.lineTo(px, py)
                    }
                    drawPath(pdfPath, pdfColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
                }

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                val lslX = xOf(mc.lowerSpecLimit)
                val uslX = xOf(mc.upperSpecLimit)
                drawLine(failColor, Offset(lslX, 0f), Offset(lslX, h), 2f, pathEffect = dashEffect)
                drawLine(failColor, Offset(uslX, 0f), Offset(uslX, h), 2f, pathEffect = dashEffect)

                val nomX = xOf(mc.nominalValue)
                drawLine(nomColor, Offset(nomX, 0f), Offset(nomX, h), 2.5f)
            }
        }
    }
}

@Composable
internal fun SpreadEnvelopeCard(mc: MonteCarloSweepResult, accentColor: Color) {
    val isLogX = mc.envelopeAxisLabel.contains("Freq", ignoreCase = true)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Worst-Case Tolerance Envelope",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "${mc.envelopeAxisLabel} vs ${mc.envelopeValueLabel}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val labColors = LocalLabColors.current
        val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
        val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        val nomColor = labColors.warningColor

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(plotBg)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .testTag("mc_scope_envelope_canvas")
        ) {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val pts = mc.envelopePoints
                if (pts.size < 2) return@Canvas
                val w = size.width
                val h = size.height

                val xRaw = pts.map { pt -> if (isLogX) log10(pt.axisValue.coerceAtLeast(1e-3)) else pt.axisValue }
                val xMin = xRaw.minOrNull() ?: 0.0
                val xSpan = ((xRaw.maxOrNull() ?: 1.0) - xMin).coerceAtLeast(1e-9)

                val yMin = pts.minOf { it.minValue }
                val yMax = pts.maxOf { it.maxValue }
                val yPad = ((yMax - yMin) * 0.1).coerceAtLeast(0.5)
                val yLo = yMin - yPad
                val yHi = yMax + yPad
                val ySpan = (yHi - yLo).coerceAtLeast(1e-6)

                fun px(idx: Int): Float = (((xRaw[idx] - xMin) / xSpan) * w).toFloat()
                fun py(v: Double): Float = (h - ((v - yLo) / ySpan) * h).toFloat().coerceIn(0f, h)

                for (j in 0..4) {
                    val y = h * j / 4f
                    drawLine(gridLine, Offset(0f, y), Offset(w, y), 1f)
                }

                val bandPath = Path()
                for (i in pts.indices) {
                    val x = px(i)
                    val y = py(pts[i].maxValue)
                    if (i == 0) bandPath.moveTo(x, y) else bandPath.lineTo(x, y)
                }
                for (i in pts.indices.reversed()) {
                    bandPath.lineTo(px(i), py(pts[i].minValue))
                }
                bandPath.close()
                drawPath(bandPath, accentColor.copy(alpha = 0.22f))

                val minPath = Path()
                val maxPath = Path()
                val nomPath = Path()
                pts.forEachIndexed { i, pt ->
                    val x = px(i)
                    if (i == 0) {
                        minPath.moveTo(x, py(pt.minValue))
                        maxPath.moveTo(x, py(pt.maxValue))
                        nomPath.moveTo(x, py(pt.nominalValue))
                    } else {
                        minPath.lineTo(x, py(pt.minValue))
                        maxPath.lineTo(x, py(pt.maxValue))
                        nomPath.lineTo(x, py(pt.nominalValue))
                    }
                }
                drawPath(minPath, accentColor.copy(alpha = 0.6f), style = Stroke(width = 1.5f))
                drawPath(maxPath, accentColor.copy(alpha = 0.6f), style = Stroke(width = 1.5f))
                drawPath(nomPath, nomColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
internal fun SensitivityParetoCard(mc: MonteCarloSweepResult) {
    val labColors = LocalLabColors.current
    Card(
        modifier = Modifier.fillMaxWidth().testTag("mc_scope_sensitivity_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Component Sensitivity (Pearson r & Variance Share)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${mc.parameterCount} params",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (mc.sensitivities.isEmpty()) {
                Text(
                    "No varying component tolerances detected on active sheet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                mc.sensitivities.take(8).forEach { sens ->
                    SensitivityBarRow(sens = sens, posColor = labColors.logicHigh, negColor = labColors.faultColor)
                }
            }
        }
    }
}

@Composable
private fun SensitivityBarRow(
    sens: MonteCarloSensitivity,
    posColor: Color,
    negColor: Color
) {
    val barColor = if (sens.correlationR >= 0.0) posColor else negColor
    val mag = abs(sens.correlationR).toFloat().coerceIn(0.03f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "${sens.refDes} · ${sens.paramLabel} (±${formatMcInput(sens.tolerancePercent)}%)",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "r=${String.format("%+.2f", sens.correlationR)} • ${String.format("%.0f", sens.varianceSharePercent)}% var",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = barColor
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(mag)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
internal fun TrialScatterCard(mc: MonteCarloSweepResult) {
    if (mc.trials.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Trial-by-Trial Spread (${mc.trials.size} Runs)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        val labColors = LocalLabColors.current
        val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
        val passColor = labColors.logicHigh
        val failColor = labColors.faultColor
        val nomColor = labColors.warningColor

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(plotBg)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .testTag("mc_scope_scatter_canvas")
        ) {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val w = size.width
                val h = size.height
                val yLo = minOf(mc.minSample, mc.lowerSpecLimit) - max(1e-4, abs(mc.nominalValue) * 0.01)
                val yHi = maxOf(mc.maxSample, mc.upperSpecLimit) + max(1e-4, abs(mc.nominalValue) * 0.01)
                val ySpan = (yHi - yLo).coerceAtLeast(1e-9)
                fun yOf(v: Double): Float = (h - ((v - yLo) / ySpan) * h).toFloat().coerceIn(0f, h)

                val lslY = yOf(mc.lowerSpecLimit)
                val uslY = yOf(mc.upperSpecLimit)
                drawRect(
                    color = passColor.copy(alpha = 0.14f),
                    topLeft = Offset(0f, uslY),
                    size = Size(w, (lslY - uslY).coerceAtLeast(1f))
                )
                val nomY = yOf(mc.nominalValue)
                drawLine(nomColor.copy(alpha = 0.75f), Offset(0f, nomY), Offset(w, nomY), 1.5f)

                val n = mc.trials.size.coerceAtLeast(2)
                mc.trials.forEachIndexed { idx, trial ->
                    val cx = (idx.toFloat() / (n - 1).toFloat()) * w
                    val cy = yOf(trial.metricValue)
                    drawCircle(
                        color = if (trial.passed) passColor else failColor,
                        radius = if (n > 150) 3f else 4.5f,
                        center = Offset(cx, cy)
                    )
                }
            }
        }
    }
}

internal fun formatMcInput(v: Double): String {
    val absV = abs(v)
    return when {
        absV >= 1000.0 -> String.format("%.1f", v)
        absV >= 10.0 -> String.format("%.2f", v)
        else -> String.format("%.3f", v)
    }
}

private fun formatMcMetric(v: Double, unit: String): String = when (unit) {
    "Hz" -> DomainSimulators.formatEng(v, "Hz")
    "dB" -> "${String.format("%.2f", v)} dB"
    else -> "${String.format("%.3f", v)} $unit".trim()
}
