package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.MpptLabEngine.ClippingLossResult
import com.example.domain.calculators.MpptLabEngine.IvPvCurveResult
import com.example.domain.calculators.MpptLabEngine.StringWindowResult
import com.example.domain.calculators.MpptLabEngine.TrackingSimResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import kotlin.math.max

@Composable
internal fun MpptVoltageWindowChart(
    result: StringWindowResult,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val maxScale = max(result.invMaxDcV * 1.12, result.vocColdV * 1.08).coerceAtLeast(100.0)
    val vocColor = when (result.vocStatus) {
        "FAIL" -> lab.faultColor
        "WARN" -> lab.warningColor
        else -> lab.logicHigh
    }
    val vmpColor = if (result.vmpWindowStatus == "OK") cs.primary else lab.warningColor

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("mppt_window_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Inverter MPPT Window vs String Voltages", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                val padX = 12f
                val w = (size.width - padX * 2).coerceAtLeast(1f)
                fun xOf(v: Double): Float = (padX + (v / maxScale).coerceIn(0.0, 1.0) * w).toFloat()

                val barTop = size.height * 0.34f
                val barH = size.height * 0.30f

                // Full track 0 -> maxScale
                drawRect(color = cs.surfaceContainerHighest, topLeft = Offset(padX, barTop), size = Size(w, barH))

                // MPPT window green/primary band
                val xMin = xOf(result.invMpptMinV)
                val xMax = xOf(result.invMpptMaxV)
                drawRect(
                    color = lab.logicHigh.copy(alpha = 0.25f),
                    topLeft = Offset(xMin, barTop),
                    size = Size((xMax - xMin).coerceAtLeast(2f), barH)
                )
                drawRect(
                    color = lab.logicHigh,
                    topLeft = Offset(xMin, barTop),
                    size = Size((xMax - xMin).coerceAtLeast(2f), barH),
                    style = Stroke(width = 2f)
                )

                // Start voltage marker
                val xStart = xOf(result.invStartV)
                drawLine(lab.warningColor, Offset(xStart, barTop - 8f), Offset(xStart, barTop + barH + 8f), strokeWidth = 2f)

                // Abs max DC voltage limit line
                val xAbs = xOf(result.invMaxDcV)
                drawLine(
                    lab.faultColor,
                    Offset(xAbs, barTop - 16f),
                    Offset(xAbs, barTop + barH + 16f),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f))
                )

                // Array Vmp hot -> Vmp cold operating span
                val xvHot = xOf(result.vmpHotV)
                val xvCold = xOf(result.vmpColdV)
                drawLine(vmpColor, Offset(xvHot, barTop + barH / 2f), Offset(xvCold, barTop + barH / 2f), strokeWidth = 7f)
                drawCircle(vmpColor, radius = 6f, center = Offset(xvHot, barTop + barH / 2f))
                drawCircle(vmpColor, radius = 6f, center = Offset(xvCold, barTop + barH / 2f))

                // Voc cold critical marker
                val xVocCold = xOf(result.vocColdV)
                drawLine(vocColor, Offset(xVocCold, barTop - 12f), Offset(xVocCold, barTop + barH + 12f), strokeWidth = 4f)
                drawCircle(vocColor, radius = 7f, center = Offset(xVocCold, barTop - 12f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(vmpColor, "Vmp ${fmt(result.vmpHotV, 0)}–${fmt(result.vmpColdV, 0)} V")
                ChartLegendDot(lab.logicHigh, "MPPT ${fmt(result.invMpptMinV, 0)}–${fmt(result.invMpptMaxV, 0)} V")
                ChartLegendDot(vocColor, "Voc(min°C) ${fmt(result.vocColdV, 0)} V")
            }
        }
    }
}

@Composable
internal fun IvPvShadingChart(
    result: IvPvCurveResult,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val maxV = max(result.vocV * 1.04, 1.0)
    val maxP = max(result.unshadedPmaxW * 1.15, result.gmppP * 1.15).coerceAtLeast(1.0)
    val maxI = max(result.iscA * 1.15, 0.5)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("mppt_iv_pv_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("I-V & P-V Curves (GMPP vs Local Peak)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Canvas(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                val padL = 10f
                val padR = 10f
                val padT = 12f
                val padB = 18f
                val w = (size.width - padL - padR).coerceAtLeast(1f)
                val h = (size.height - padT - padB).coerceAtLeast(1f)

                fun xOf(v: Double) = (padL + (v / maxV) * w).toFloat()
                fun yOfP(p: Double) = (padT + h - (p / maxP) * h).toFloat()
                fun yOfI(i: Double) = (padT + h - (i / maxI) * h).toFloat()

                // Grid lines
                for (k in 0..4) {
                    val y = padT + (h * k / 4f)
                    drawLine(cs.outlineVariant.copy(alpha = 0.5f), Offset(padL, y), Offset(padL + w, y), strokeWidth = 1f)
                }

                // Ideal unshaded P-V curve (faded dashed)
                if (result.idealCurve.size > 1) {
                    val pIdeal = Path().apply {
                        moveTo(xOf(result.idealCurve.first().v), yOfP(result.idealCurve.first().p))
                        result.idealCurve.drop(1).forEach { lineTo(xOf(it.v), yOfP(it.p)) }
                    }
                    drawPath(
                        pIdeal,
                        color = cs.onSurfaceVariant.copy(alpha = 0.45f),
                        style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                    )
                }

                // Shaded I-V curve (current axis)
                if (result.shadedCurve.size > 1) {
                    val iPath = Path().apply {
                        moveTo(xOf(result.shadedCurve.first().v), yOfI(result.shadedCurve.first().i))
                        result.shadedCurve.drop(1).forEach { lineTo(xOf(it.v), yOfI(it.i)) }
                    }
                    drawPath(
                        iPath,
                        color = lab.currentFlow,
                        style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
                    )

                    // Shaded P-V curve (primary thick)
                    val pPath = Path().apply {
                        moveTo(xOf(result.shadedCurve.first().v), yOfP(result.shadedCurve.first().p))
                        result.shadedCurve.drop(1).forEach { lineTo(xOf(it.v), yOfP(it.p)) }
                    }
                    drawPath(pPath, color = cs.primary, style = Stroke(width = 4f))
                }

                // GMPP dot
                drawCircle(lab.logicHigh, radius = 8f, center = Offset(xOf(result.gmppV), yOfP(result.gmppP)))
                // Local peak (LMPP) dot if multi-peak
                if (result.hasMultiplePeaks) {
                    drawCircle(lab.warningColor, radius = 7f, center = Offset(xOf(result.localPeakV), yOfP(result.localPeakP)))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(cs.primary, "P-V Shaded")
                ChartLegendDot(lab.currentFlow, "I-V (Isc ${fmt(result.iscA, 1)}A)")
                ChartLegendDot(lab.logicHigh, "GMPP ${fmt(result.gmppP, 0)}W")
                if (result.hasMultiplePeaks) {
                    ChartLegendDot(lab.warningColor, "LMPP ${fmt(result.localPeakP, 0)}W")
                }
            }
        }
    }
}

@Composable
internal fun TrackingAlgoChart(
    result: TrackingSimResult,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val traces = result.traces
    val maxP = max(traces.maxOfOrNull { max(it.pTrueMax, it.pOp) } ?: 1.0, 1.0) * 1.12

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("mppt_tracking_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${result.algorithm.shortLabel} Power Harvest vs True GMPP (60 Steps)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(156.dp)) {
                val pad = 10f
                val w = (size.width - pad * 2).coerceAtLeast(1f)
                val h = (size.height - pad * 2).coerceAtLeast(1f)
                val count = (traces.size - 1).coerceAtLeast(1)

                fun xOf(step: Int) = pad + (step.toFloat() / count) * w
                fun yOf(p: Double) = (pad + h - (p / maxP) * h).toFloat()

                // Phase markers: cloud drop at step 20, partial shade at step 40
                val xCloud = xOf(20)
                val xShade = xOf(40)
                drawLine(lab.warningColor.copy(alpha = 0.65f), Offset(xCloud, pad), Offset(xCloud, pad + h), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                drawLine(lab.faultColor.copy(alpha = 0.65f), Offset(xShade, pad), Offset(xShade, pad + h), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))

                if (traces.size > 1) {
                    val idealPath = Path().apply {
                        moveTo(xOf(traces.first().step), yOf(traces.first().pTrueMax))
                        traces.drop(1).forEach { lineTo(xOf(it.step), yOf(it.pTrueMax)) }
                    }
                    drawPath(
                        idealPath,
                        color = lab.logicHigh.copy(alpha = 0.8f),
                        style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f)))
                    )

                    val opPath = Path().apply {
                        moveTo(xOf(traces.first().step), yOf(traces.first().pOp))
                        traces.drop(1).forEach { lineTo(xOf(it.step), yOf(it.pOp)) }
                    }
                    drawPath(opPath, color = cs.primary, style = Stroke(width = 3.5f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(lab.logicHigh, "True GMPP")
                ChartLegendDot(cs.primary, "${result.algorithm.shortLabel} Tracked")
                Text("S20 Cloud · S40 Shade", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, fontFamily = JetBrainsMonoFontFamily)
            }
        }
    }
}

@Composable
internal fun DiurnalClippingChart(
    result: ClippingLossResult,
    inverterAcKw: Double,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val pts = result.diurnalCurve
    val maxKw = max(pts.maxOfOrNull { it.dcAvailableKw } ?: 1.0, inverterAcKw) * 1.15

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("mppt_clipping_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Hourly DC Available vs Inverter AC Cap", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Canvas(modifier = Modifier.fillMaxWidth().height(152.dp)) {
                val pad = 10f
                val w = (size.width - pad * 2).coerceAtLeast(1f)
                val h = (size.height - pad * 2).coerceAtLeast(1f)
                val n = (pts.size - 1).coerceAtLeast(1)

                fun xOf(idx: Int) = pad + (idx.toFloat() / n) * w
                fun yOf(kw: Double) = (pad + h - (kw / maxKw) * h).toFloat()

                if (pts.size > 1) {
                    // Shaded clipped area
                    val clipFill = Path().apply {
                        moveTo(xOf(0), yOf(pts.first().acExportKw))
                        pts.forEachIndexed { idx, p -> lineTo(xOf(idx), yOf(p.dcAvailableKw)) }
                        for (idx in pts.indices.reversed()) {
                            lineTo(xOf(idx), yOf(pts[idx].acExportKw))
                        }
                        close()
                    }
                    drawPath(clipFill, color = lab.faultColor.copy(alpha = 0.30f))

                    // AC export curve fill
                    val acFill = Path().apply {
                        moveTo(xOf(0), pad + h)
                        pts.forEachIndexed { idx, p -> lineTo(xOf(idx), yOf(p.acExportKw)) }
                        lineTo(xOf(n), pad + h)
                        close()
                    }
                    drawPath(acFill, color = cs.primary.copy(alpha = 0.22f))

                    val dcLine = Path().apply {
                        moveTo(xOf(0), yOf(pts.first().dcAvailableKw))
                        pts.drop(1).forEachIndexed { i, p -> lineTo(xOf(i + 1), yOf(p.dcAvailableKw)) }
                    }
                    drawPath(dcLine, color = lab.warningColor, style = Stroke(width = 2.5f))

                    val acLine = Path().apply {
                        moveTo(xOf(0), yOf(pts.first().acExportKw))
                        pts.drop(1).forEachIndexed { i, p -> lineTo(xOf(i + 1), yOf(p.acExportKw)) }
                    }
                    drawPath(acLine, color = cs.primary, style = Stroke(width = 3.5f))
                }

                // Inverter AC ceiling line
                val yCap = yOf(inverterAcKw)
                drawLine(
                    lab.faultColor,
                    Offset(pad, yCap),
                    Offset(pad + w, yCap),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f))
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(lab.warningColor, "DC Avail")
                ChartLegendDot(cs.primary, "AC Export")
                ChartLegendDot(lab.faultColor, "Clip ${fmt(result.clippingLossPct, 1)}%")
            }
        }
    }
}

@Composable
internal fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.size(8.dp)) { drawCircle(color) }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = JetBrainsMonoFontFamily,
            maxLines = 1
        )
    }
}

internal fun fmt(v: Double, digits: Int = 1): String = String.format(Locale.US, "%.${digits}f", v)
