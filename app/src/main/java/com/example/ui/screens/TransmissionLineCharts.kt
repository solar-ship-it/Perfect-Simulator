package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.calculators.MatchElementKind
import com.example.domain.calculators.MatchNetworkSolution
import com.example.domain.calculators.RfComplex
import com.example.domain.calculators.StandingWaveSample
import com.example.domain.calculators.TxGeometryResult
import com.example.domain.calculators.TxGeometryType
import com.example.domain.calculators.TxLineFormatter
import com.example.domain.calculators.TxMatchTopology
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Interactive vector Smith Chart displaying constant-resistance circles,
 * constant-reactance arcs, constant-VSWR circle, and the active Γ trajectory.
 */
@Composable
internal fun SmithChartCanvas(
    trajectory: List<RfComplex>,
    startGamma: RfComplex,
    endGamma: RfComplex,
    vswrRadius: Float,
    z0Label: String,
    gridColor: Color,
    accentColor: Color,
    startColor: Color,
    endColor: Color,
    surfaceColor: Color,
    labelColor: Color,
    showVswrCircle: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val tinyStyle = TextStyle(color = labelColor, fontSize = 9.sp, fontFamily = JetBrainsMonoFontFamily)

    Canvas(modifier = modifier) {
        val margin = 20.dp.toPx()
        val radius = (min(size.width, size.height) / 2f - margin).coerceAtLeast(36f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)

        fun toPt(g: RfComplex): Offset = Offset(
            cx + g.re.toFloat().coerceIn(-1.05f, 1.05f) * radius,
            cy - g.im.toFloat().coerceIn(-1.05f, 1.05f) * radius
        )

        val unitCirclePath = Path().apply {
            addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
        }

        // Subtle chart fill + outer unit circle
        drawCircle(color = surfaceColor, radius = radius, center = center)

        // Constant resistance circles: r = 0.2, 0.5, 1.0, 2.0, 5.0
        listOf(0.2f, 0.5f, 1.0f, 2.0f, 5.0f).forEach { r ->
            val cr = radius / (1f + r)
            val centerX = cx + radius * (r / (1f + r))
            val isUnit = abs(r - 1.0f) < 0.01f
            drawCircle(
                color = if (isUnit) accentColor.copy(alpha = 0.42f) else gridColor.copy(alpha = 0.48f),
                radius = cr,
                center = Offset(centerX, cy),
                style = Stroke(width = if (isUnit) 1.5.dp.toPx() else 0.9.dp.toPx())
            )
        }

        // Constant reactance arcs clipped inside unit circle: x = ±0.5, ±1.0, ±2.0
        clipPath(unitCirclePath) {
            listOf(0.5f, 1.0f, 2.0f, -0.5f, -1.0f, -2.0f).forEach { x ->
                val ar = radius / abs(x)
                val arcCenter = Offset(cx + radius, cy - radius / x)
                drawCircle(
                    color = gridColor.copy(alpha = 0.42f),
                    radius = ar,
                    center = arcCenter,
                    style = Stroke(width = 0.9.dp.toPx())
                )
            }
            // Real axis
            drawLine(
                color = gridColor.copy(alpha = 0.85f),
                start = Offset(cx - radius, cy),
                end = Offset(cx + radius, cy),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Outer unit boundary (|Γ| = 1)
        drawCircle(
            color = labelColor.copy(alpha = 0.6f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )

        // Constant-VSWR circle
        if (showVswrCircle && vswrRadius in 0.02f..0.99f) {
            drawCircle(
                color = startColor.copy(alpha = 0.36f),
                radius = vswrRadius * radius,
                center = center,
                style = Stroke(
                    width = 1.3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
            )
        }

        // Center matched point crosshair (Z = Z0)
        drawLine(accentColor.copy(alpha = 0.55f), Offset(cx - 5.dp.toPx(), cy), Offset(cx + 5.dp.toPx(), cy), strokeWidth = 1.dp.toPx())
        drawLine(accentColor.copy(alpha = 0.55f), Offset(cx, cy - 5.dp.toPx()), Offset(cx, cy + 5.dp.toPx()), strokeWidth = 1.dp.toPx())

        // Trajectory path (rotation along line or matching path)
        if (trajectory.size >= 2) {
            val path = Path()
            trajectory.forEachIndexed { idx, g ->
                val p = toPt(g)
                if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(
                path = path,
                color = accentColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Start (ZL) marker
        val startPt = toPt(startGamma)
        drawCircle(color = startColor, radius = 6.dp.toPx(), center = startPt)
        drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = startPt)

        // End (Zin / Matched) marker
        val endPt = toPt(endGamma)
        drawCircle(color = endColor, radius = 6.dp.toPx(), center = endPt)
        drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = endPt)

        // Labels for cardinal points & normalized Z0
        val scLbl = textMeasurer.measure("0", tinyStyle)
        val ocLbl = textMeasurer.measure("∞", tinyStyle)
        val indLbl = textMeasurer.measure("+jX", tinyStyle)
        val capLbl = textMeasurer.measure("−jX", tinyStyle)
        val z0Lbl = textMeasurer.measure(z0Label, tinyStyle.copy(color = accentColor, fontWeight = FontWeight.Bold))

        drawText(scLbl, topLeft = Offset(cx - radius - scLbl.size.width - 4.dp.toPx(), cy - scLbl.size.height / 2f))
        drawText(ocLbl, topLeft = Offset(cx + radius + 4.dp.toPx(), cy - ocLbl.size.height / 2f))
        drawText(indLbl, topLeft = Offset(cx - indLbl.size.width / 2f, cy - radius - indLbl.size.height - 2.dp.toPx()))
        drawText(capLbl, topLeft = Offset(cx - capLbl.size.width / 2f, cy + radius + 2.dp.toPx()))
        drawText(z0Lbl, topLeft = Offset(cx + 6.dp.toPx(), cy + 4.dp.toPx()))
    }
}

/**
 * Standing wave |V(z)| and |I(z)| envelope along the terminated transmission line.
 */
@Composable
internal fun StandingWaveCanvas(
    samples: List<StandingWaveSample>,
    voltageColor: Color,
    currentColor: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = TextStyle(color = labelColor, fontSize = 9.5.sp, fontFamily = JetBrainsMonoFontFamily)

    Canvas(modifier = modifier) {
        val padL = 12.dp.toPx()
        val padR = 12.dp.toPx()
        val padT = 14.dp.toPx()
        val padB = 20.dp.toPx()
        val w = (size.width - padL - padR).coerceAtLeast(10f)
        val h = (size.height - padT - padB).coerceAtLeast(10f)

        val maxMag = max(
            1.5,
            samples.maxOfOrNull { max(it.vMagNorm, it.iMagNorm) } ?: 2.0
        ) * 1.1

        // Horizontal grid lines
        for (i in 0..2) {
            val y = padT + h * (i / 2f)
            drawLine(gridColor.copy(alpha = 0.4f), Offset(padL, y), Offset(padL + w, y), strokeWidth = 1f)
        }

        if (samples.size >= 2) {
            val vPath = Path()
            val iPath = Path()
            samples.forEachIndexed { idx, s ->
                // Left = Generator/Input (frac=1), Right = Load (frac=0)
                val x = padL + (1f - s.fractionFromLoad.toFloat()) * w
                val yV = padT + h * (1f - (s.vMagNorm / maxMag).toFloat().coerceIn(0f, 1f))
                val yI = padT + h * (1f - (s.iMagNorm / maxMag).toFloat().coerceIn(0f, 1f))
                if (idx == 0) {
                    vPath.moveTo(x, yV)
                    iPath.moveTo(x, yI)
                } else {
                    vPath.lineTo(x, yV)
                    iPath.lineTo(x, yI)
                }
            }
            drawPath(vPath, color = voltageColor, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
            drawPath(
                iPath,
                color = currentColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)
                )
            )
        }

        val srcLbl = textMeasurer.measure("Source (Zin)", axisStyle)
        val ldLbl = textMeasurer.measure("Load (ZL)", axisStyle)
        val peakLbl = textMeasurer.measure("${TxLineFormatter.num(maxMag / 1.1, 2)}x", axisStyle)
        drawText(srcLbl, topLeft = Offset(padL, padT + h + 3.dp.toPx()))
        drawText(ldLbl, topLeft = Offset(padL + w - ldLbl.size.width, padT + h + 3.dp.toPx()))
        drawText(peakLbl, topLeft = Offset(padL + 2.dp.toPx(), 1.dp.toPx()))
    }
}

/**
 * Schematic diagram of the synthesized matching network (L-Network, λ/4 line, or Shunt Stub).
 */
@Composable
internal fun MatchingNetworkDiagramCanvas(
    solution: MatchNetworkSolution,
    wireColor: Color,
    elementColor: Color,
    labelColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val lblStyle = TextStyle(color = labelColor, fontSize = 9.5.sp, fontFamily = JetBrainsMonoFontFamily)
    val valStyle = TextStyle(color = accentColor, fontSize = 9.5.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)

    Canvas(modifier = modifier) {
        val padX = 24.dp.toPx()
        val topY = size.height * 0.36f
        val botY = size.height * 0.80f
        val leftX = padX
        val rightX = size.width - padX
        val midX1 = leftX + (rightX - leftX) * 0.34f
        val midX2 = leftX + (rightX - leftX) * 0.66f
        val sw = 2.dp.toPx()

        // Ground rail
        drawLine(wireColor.copy(alpha = 0.65f), Offset(leftX, botY), Offset(rightX, botY), strokeWidth = sw)

        // Source & Load terminal boxes
        val boxW = 30.dp.toPx()
        val boxH = 18.dp.toPx()
        drawRoundRect(
            color = wireColor,
            topLeft = Offset(leftX - 8.dp.toPx(), topY - boxH / 2f),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawRoundRect(
            color = wireColor,
            topLeft = Offset(rightX - boxW + 8.dp.toPx(), topY - boxH / 2f),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
        val zsT = textMeasurer.measure("ZS", lblStyle)
        val zlT = textMeasurer.measure("ZL", lblStyle)
        drawText(zsT, topLeft = Offset(leftX - 8.dp.toPx() + (boxW - zsT.size.width) / 2f, topY - zsT.size.height / 2f))
        drawText(zlT, topLeft = Offset(rightX - boxW + 8.dp.toPx() + (boxW - zlT.size.width) / 2f, topY - zlT.size.height / 2f))

        val sigStart = leftX + boxW - 8.dp.toPx()
        val sigEnd = rightX - boxW + 8.dp.toPx()

        when (solution.topology) {
            TxMatchTopology.QUARTER_WAVE -> {
                drawLine(wireColor, Offset(sigStart, topY), Offset(midX1, topY), strokeWidth = sw)
                drawLine(wireColor, Offset(midX2, topY), Offset(sigEnd, topY), strokeWidth = sw)
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.16f),
                    topLeft = Offset(midX1, topY - 12.dp.toPx()),
                    size = Size(midX2 - midX1, 24.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(midX1, topY - 12.dp.toPx()),
                    size = Size(midX2 - midX1, 24.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                val qLbl = textMeasurer.measure("λ/4: ${TxLineFormatter.num(solution.sectionImpedanceOhm, 1)}Ω", valStyle)
                val lLbl = textMeasurer.measure(TxLineFormatter.lengthMm(solution.lineDistanceMm), lblStyle)
                drawText(qLbl, topLeft = Offset((midX1 + midX2 - qLbl.size.width) / 2f, topY - qLbl.size.height / 2f))
                drawText(lLbl, topLeft = Offset((midX1 + midX2 - lLbl.size.width) / 2f, topY + 16.dp.toPx()))
            }

            TxMatchTopology.SHUNT_STUB_SHORT, TxMatchTopology.SHUNT_STUB_OPEN -> {
                val stubX = leftX + (rightX - leftX) * 0.44f
                val isShort = solution.topology == TxMatchTopology.SHUNT_STUB_SHORT
                drawLine(wireColor, Offset(sigStart, topY), Offset(sigEnd, topY), strokeWidth = sw)
                // Shunt stub vertical line
                val stubBot = if (isShort) botY else botY - 12.dp.toPx()
                drawLine(accentColor, Offset(stubX, topY), Offset(stubX, stubBot), strokeWidth = 2.6.dp.toPx())
                drawCircle(accentColor, radius = 3.5.dp.toPx(), center = Offset(stubX, topY))
                if (isShort) {
                    drawCircle(accentColor, radius = 3.5.dp.toPx(), center = Offset(stubX, botY))
                } else {
                    drawCircle(accentColor, radius = 3.5.dp.toPx(), center = Offset(stubX, stubBot), style = Stroke(width = 1.5.dp.toPx()))
                }
                val dLbl = textMeasurer.measure("d = ${TxLineFormatter.num(solution.lineDistanceLambda, 3)}λ", valStyle)
                val sLbl = textMeasurer.measure("l = ${TxLineFormatter.num(solution.stubLengthLambda, 3)}λ (${if (isShort) "SC" else "OC"})", valStyle)
                drawText(dLbl, topLeft = Offset((stubX + sigEnd - dLbl.size.width) / 2f, topY - 18.dp.toPx()))
                drawText(sLbl, topLeft = Offset(stubX + 8.dp.toPx(), (topY + stubBot - sLbl.size.height) / 2f))
            }

            TxMatchTopology.L_NETWORK -> {
                // Main top rail
                drawLine(wireColor, Offset(sigStart, topY), Offset(sigEnd, topY), strokeWidth = sw)
                solution.elements.forEach { elem ->
                    val shortVal = elem.componentValueText.replace(" ", "")
                    val lbl = textMeasurer.measure(shortVal, valStyle)
                    when (elem.placement) {
                        MatchElementKind.SERIES_SOURCE, MatchElementKind.SERIES_LOAD -> {
                            val sx = if (elem.placement == MatchElementKind.SERIES_SOURCE) {
                                (sigStart + midX2) / 2f - 18.dp.toPx()
                            } else {
                                (midX1 + sigEnd) / 2f - 18.dp.toPx()
                            }
                            val boxWidth = 36.dp.toPx()
                            drawRect(color = elementColor, topLeft = Offset(sx, topY - 10.dp.toPx()), size = Size(boxWidth, 20.dp.toPx()))
                            drawRect(color = accentColor, topLeft = Offset(sx, topY - 10.dp.toPx()), size = Size(boxWidth, 20.dp.toPx()), style = Stroke(width = 1.8.dp.toPx()))
                            val sym = textMeasurer.measure(if (elem.isInductive) "L" else "C", valStyle)
                            drawText(sym, topLeft = Offset(sx + (boxWidth - sym.size.width) / 2f, topY - sym.size.height / 2f))
                            drawText(lbl, topLeft = Offset((sx + boxWidth / 2f - lbl.size.width / 2f).coerceIn(4f, size.width - lbl.size.width - 4f), topY - 26.dp.toPx()))
                        }
                        MatchElementKind.SHUNT_LOAD, MatchElementKind.SHUNT_SOURCE -> {
                            val px = if (elem.placement == MatchElementKind.SHUNT_LOAD) midX2 else midX1
                            drawLine(accentColor, Offset(px, topY), Offset(px, botY), strokeWidth = 2.dp.toPx())
                            drawCircle(accentColor, radius = 3.2.dp.toPx(), center = Offset(px, topY))
                            val midShuntY = (topY + botY) / 2f
                            val bw = 24.dp.toPx()
                            val bh = 22.dp.toPx()
                            drawRect(color = elementColor, topLeft = Offset(px - bw / 2f, midShuntY - bh / 2f), size = Size(bw, bh))
                            drawRect(color = accentColor, topLeft = Offset(px - bw / 2f, midShuntY - bh / 2f), size = Size(bw, bh), style = Stroke(width = 1.8.dp.toPx()))
                            val sym = textMeasurer.measure(if (elem.isInductive) "L" else "C", valStyle)
                            drawText(sym, topLeft = Offset(px - sym.size.width / 2f, midShuntY - sym.size.height / 2f))
                            val lx = if (elem.placement == MatchElementKind.SHUNT_LOAD) px - lbl.size.width - 14.dp.toPx() else px + 14.dp.toPx()
                            drawText(lbl, topLeft = Offset(lx.coerceIn(4f, size.width - lbl.size.width - 4f), midShuntY - lbl.size.height / 2f))
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

/**
 * Clean cross-section diagram for Coaxial Cable, Microstrip PCB trace, and Twin-Lead.
 */
@Composable
internal fun TxGeometryCrossSectionCanvas(
    geometry: TxGeometryType,
    result: TxGeometryResult,
    conductorColor: Color,
    dielectricColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val lblStyle = TextStyle(color = labelColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f

        when (geometry) {
            TxGeometryType.COAXIAL -> {
                val outerR = min(size.width, size.height) * 0.38f
                val innerR = outerR * 0.30f
                drawCircle(color = dielectricColor.copy(alpha = 0.25f), radius = outerR, center = Offset(cx, cy))
                drawCircle(color = conductorColor, radius = outerR, center = Offset(cx, cy), style = Stroke(width = 4.dp.toPx()))
                drawCircle(color = conductorColor, radius = innerR, center = Offset(cx, cy))
                val t = textMeasurer.measure("D / d  →  ${TxLineFormatter.num(result.z0Ohm, 1)} Ω", lblStyle)
                drawText(t, topLeft = Offset(cx - t.size.width / 2f, size.height - t.size.height - 2.dp.toPx()))
            }
            TxGeometryType.MICROSTRIP -> {
                val subW = size.width * 0.72f
                val subH = size.height * 0.34f
                val subLeft = cx - subW / 2f
                val subTop = cy - subH * 0.35f
                drawRect(color = dielectricColor.copy(alpha = 0.32f), topLeft = Offset(subLeft, subTop), size = Size(subW, subH))
                drawRect(color = dielectricColor, topLeft = Offset(subLeft, subTop), size = Size(subW, subH), style = Stroke(width = 1.dp.toPx()))
                // Ground plane
                drawRect(color = conductorColor, topLeft = Offset(subLeft, subTop + subH), size = Size(subW, 6.dp.toPx()))
                // Microstrip trace
                val traceW = subW * 0.28f
                drawRect(color = conductorColor, topLeft = Offset(cx - traceW / 2f, subTop - 6.dp.toPx()), size = Size(traceW, 6.dp.toPx()))
                val wLbl = textMeasurer.measure("W (trace)", lblStyle)
                val hLbl = textMeasurer.measure("H • εeff=${TxLineFormatter.num(result.effectiveEr, 2)}", lblStyle)
                drawText(wLbl, topLeft = Offset(cx - wLbl.size.width / 2f, (subTop - 22.dp.toPx()).coerceAtLeast(2f)))
                drawText(hLbl, topLeft = Offset(cx - hLbl.size.width / 2f, subTop + subH + 10.dp.toPx()))
            }
            TxGeometryType.TWIN_LEAD -> {
                val sep = size.width * 0.32f
                val wireR = min(size.width, size.height) * 0.14f
                drawRoundRect(
                    color = dielectricColor.copy(alpha = 0.22f),
                    topLeft = Offset(cx - sep / 2f - wireR * 1.6f, cy - wireR * 1.5f),
                    size = Size(sep + wireR * 3.2f, wireR * 3.0f),
                    cornerRadius = CornerRadius(wireR * 1.5f)
                )
                drawCircle(color = conductorColor, radius = wireR, center = Offset(cx - sep / 2f, cy))
                drawCircle(color = conductorColor, radius = wireR, center = Offset(cx + sep / 2f, cy))
                drawLine(labelColor, Offset(cx - sep / 2f, cy - wireR * 1.9f), Offset(cx + sep / 2f, cy - wireR * 1.9f), strokeWidth = 1.2.dp.toPx())
                val sLbl = textMeasurer.measure("S / d  →  ${TxLineFormatter.num(result.z0Ohm, 1)} Ω", lblStyle)
                drawText(sLbl, topLeft = Offset(cx - sLbl.size.width / 2f, size.height - sLbl.size.height - 2.dp.toPx()))
            }
        }
    }
}
