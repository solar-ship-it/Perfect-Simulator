package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.domain.calculators.BangladeshSolarEngine
import com.example.domain.calculators.BangladeshSolarEngine.MonthCalendarRow
import com.example.domain.calculators.BangladeshSolarEngine.ShadowAnalysisResult
import com.example.domain.calculators.BangladeshSolarEngine.SolarPosition
import com.example.domain.reference.OpenMeteoWeatherClient.HourlySolarPoint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun SunPathShadowCanvas(
    result: ShadowAnalysisResult,
    obstacleHeightM: Double,
    obstacleDistanceM: Double,
    obstacleBearingDeg: Double,
    obstacleWidthDeg: Double,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val obsElDeg = if (obstacleHeightM > 0.0 && obstacleDistanceM > 0.1) {
        Math.toDegrees(atan(obstacleHeightM / obstacleDistanceM)).coerceIn(0.0, 88.0)
    } else 0.0

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("bd_sun_path_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${result.city.name} Sun-Path & Obstacle Mask (${result.city.lat}°N)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                val padL = 10f
                val padR = 10f
                val padT = 10f
                val padB = 18f
                val w = (size.width - padL - padR).coerceAtLeast(1f)
                val h = (size.height - padT - padB).coerceAtLeast(1f)

                fun xOf(az: Double): Float {
                    // Display full sky azimuth 50° (ENE) to 310° (WNW)
                    val norm = ((az - 50.0) / 260.0).coerceIn(0.0, 1.0)
                    return (padL + norm * w).toFloat()
                }
                fun yOf(el: Double): Float {
                    val norm = (el / 90.0).coerceIn(0.0, 1.0)
                    return (padT + h - norm * h).toFloat()
                }

                // Horizon & grid lines (30°, 60°, 90°)
                listOf(0.0, 30.0, 60.0, 90.0).forEach { el ->
                    val y = yOf(el)
                    drawLine(cs.outlineVariant.copy(alpha = 0.55f), Offset(padL, y), Offset(padL + w, y), strokeWidth = 1f)
                }
                // South 180° meridian line
                val xSouth = xOf(180.0)
                drawLine(cs.outlineVariant.copy(alpha = 0.65f), Offset(xSouth, padT), Offset(xSouth, padT + h), strokeWidth = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))

                // Obstacle silhouette block
                if (obsElDeg > 0.5) {
                    val half = obstacleWidthDeg / 2.0
                    val x0 = xOf(obstacleBearingDeg - half)
                    val x1 = xOf(obstacleBearingDeg + half)
                    val yTop = yOf(obsElDeg)
                    val yBot = yOf(0.0)
                    if (x1 > x0) {
                        drawRect(
                            color = lab.faultColor.copy(alpha = 0.30f),
                            topLeft = Offset(x0, yTop),
                            size = Size((x1 - x0).coerceAtLeast(3f), (yBot - yTop).coerceAtLeast(2f))
                        )
                        drawRect(
                            color = lab.faultColor,
                            topLeft = Offset(x0, yTop),
                            size = Size((x1 - x0).coerceAtLeast(3f), (yBot - yTop).coerceAtLeast(2f)),
                            style = Stroke(width = 2f)
                        )
                    }
                }

                fun drawArc(arc: List<SolarPosition>, color: Color, width: Float, dashed: Boolean = false) {
                    if (arc.size < 2) return
                    val path = Path().apply {
                        moveTo(xOf(arc.first().azimuthDeg), yOf(arc.first().elevationDeg.coerceAtLeast(0.0)))
                        arc.drop(1).forEach {
                            lineTo(xOf(it.azimuthDeg), yOf(it.elevationDeg.coerceAtLeast(0.0)))
                        }
                    }
                    drawPath(
                        path,
                        color = color,
                        style = Stroke(
                            width = width,
                            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 5f)) else null
                        )
                    )
                }

                drawArc(result.jun21Arc, lab.warningColor.copy(alpha = 0.7f), 2.2f, dashed = true)
                drawArc(result.equinoxArc, lab.logicHigh.copy(alpha = 0.7f), 2.2f, dashed = true)
                drawArc(result.dec21Arc, lab.currentFlow.copy(alpha = 0.8f), 2.2f, dashed = true)
                drawArc(result.selectedArc, cs.primary, 4.0f, dashed = false)

                // Current sun position marker
                if (result.currentPos.isDaylight) {
                    val sunCenter = Offset(xOf(result.currentPos.azimuthDeg), yOf(result.currentPos.elevationDeg))
                    drawCircle(
                        color = if (result.hitsArrayNow) lab.faultColor else lab.warningColor,
                        radius = 12f,
                        center = sunCenter
                    )
                    drawCircle(color = cs.surface, radius = 5f, center = sunCenter)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(lab.warningColor, "Jun 21")
                ChartLegendDot(lab.logicHigh, "Equinox")
                ChartLegendDot(lab.currentFlow, "Dec 21")
                ChartLegendDot(lab.faultColor, "Obstacle ${fmt(obsElDeg, 0)}°")
            }
        }
    }
}

@Composable
internal fun ShadowFootprintCanvas(
    result: ShadowAnalysisResult,
    obstacleDistanceM: Double,
    obstacleBearingDeg: Double,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val maxReach = max(
        obstacleDistanceM * 1.4,
        max(result.currentShadowLengthM * 1.15, 10.0)
    ).coerceAtLeast(10.0)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("bd_shadow_compass_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Top-Down Shadow Direction Plan (N↑ E→ S↓ W←)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Canvas(modifier = Modifier.fillMaxWidth().height(164.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rMax = (min(size.width, size.height) * 0.42f).coerceAtLeast(10f)
                val scale = rMax / maxReach.toFloat()

                // Range rings
                drawCircle(cs.outlineVariant.copy(alpha = 0.5f), rMax, Offset(cx, cy), style = Stroke(1.5f))
                drawCircle(cs.outlineVariant.copy(alpha = 0.35f), rMax * 0.5f, Offset(cx, cy), style = Stroke(1f))
                drawLine(cs.outlineVariant.copy(alpha = 0.45f), Offset(cx - rMax, cy), Offset(cx + rMax, cy), 1f)
                drawLine(cs.outlineVariant.copy(alpha = 0.45f), Offset(cx, cy - rMax), Offset(cx, cy + rMax), 1f)

                fun ptAt(bearingDeg: Double, distM: Double): Offset {
                    val rad = Math.toRadians(bearingDeg)
                    val d = (distM.toFloat() * scale).coerceAtMost(rMax)
                    return Offset(cx + d * sin(rad).toFloat(), cy - d * cos(rad).toFloat())
                }

                // Obstacle dot at (bearing, distance)
                val obsPt = ptAt(obstacleBearingDeg, obstacleDistanceM)
                drawCircle(lab.faultColor, radius = 9f, center = obsPt)

                // Shadow vector cast FROM obstacle along shadowBearingDeg
                if (result.currentPos.isDaylight && result.currentShadowLengthM > 0.2) {
                    val rad = Math.toRadians(result.currentShadowBearingDeg)
                    val lenPx = (result.currentShadowLengthM.toFloat() * scale).coerceAtMost(rMax * 1.4f)
                    val shadowTip = Offset(
                        (obsPt.x + lenPx * sin(rad).toFloat()).coerceIn(6f, size.width - 6f),
                        (obsPt.y - lenPx * cos(rad).toFloat()).coerceIn(6f, size.height - 6f)
                    )
                    drawLine(
                        color = if (result.hitsArrayNow) lab.faultColor else cs.onSurfaceVariant,
                        start = obsPt,
                        end = shadowTip,
                        strokeWidth = 6f
                    )
                    drawCircle(color = if (result.hitsArrayNow) lab.faultColor else cs.onSurfaceVariant, radius = 5f, center = shadowTip)
                }

                // PV array center node
                drawRect(
                    color = cs.primary,
                    topLeft = Offset(cx - 8f, cy - 5f),
                    size = Size(16f, 10f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(cs.primary, "PV Array")
                ChartLegendDot(lab.faultColor, "Obstacle ${fmt(obstacleDistanceM, 0)}m @ ${BangladeshSolarEngine.bearingToCompass(obstacleBearingDeg)}")
                Text(
                    "Cast ${fmt(result.currentShadowLengthM, 1)}m ${BangladeshSolarEngine.bearingToCompass(result.currentShadowBearingDeg)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun MonthlySolarCalendarChart(
    rows: List<MonthCalendarRow>,
    selectedMonth: Int,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val maxPsh = max(rows.maxOfOrNull { it.pshKwhM2Day } ?: 6.5, 6.5)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("bd_calendar_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bangladesh Monthly PSH (kWh/m²/day)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Canvas(modifier = Modifier.fillMaxWidth().height(132.dp)) {
                val pad = 8f
                val w = (size.width - pad * 2).coerceAtLeast(1f)
                val h = (size.height - pad * 2).coerceAtLeast(1f)
                val slotW = w / 12f
                val barW = slotW * 0.66f
                rows.forEachIndexed { idx, row ->
                    val frac = (row.pshKwhM2Day / maxPsh).coerceIn(0.0, 1.0).toFloat()
                    val bh = frac * h
                    val color = when {
                        row.monthIndex == selectedMonth -> cs.primary
                        row.rainMm >= 350.0 -> lab.currentFlow
                        row.pshKwhM2Day >= 5.5 -> lab.warningColor
                        else -> lab.logicHigh
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(pad + idx * slotW + (slotW - barW) / 2f, pad + h - bh),
                        size = Size(barW, bh.coerceAtLeast(2f))
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                rows.forEach { r ->
                    Text(
                        r.monthName.take(1),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (r.monthIndex == selectedMonth) FontWeight.Bold else FontWeight.Normal,
                        color = if (r.monthIndex == selectedMonth) cs.primary else cs.onSurfaceVariant
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(lab.warningColor, "Peak ≥5.5")
                ChartLegendDot(lab.currentFlow, "Monsoon")
                ChartLegendDot(lab.logicHigh, "Dry/Moderate")
            }
        }
    }
}

@Composable
internal fun LiveIrradianceForecastChart(
    hourly: List<HourlySolarPoint>,
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val maxG = max(hourly.maxOfOrNull { max(it.shortwaveWm2, it.dniWm2) } ?: 900.0, 400.0) * 1.12

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("bd_live_irradiance_chart")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Today's Live Hourly Solar Radiation (W/m²)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Canvas(modifier = Modifier.fillMaxWidth().height(138.dp)) {
                val pad = 8f
                val w = (size.width - pad * 2).coerceAtLeast(1f)
                val h = (size.height - pad * 2).coerceAtLeast(1f)
                val n = (hourly.size - 1).coerceAtLeast(1)
                fun xOf(i: Int) = pad + (i.toFloat() / n) * w
                fun yOf(g: Double) = (pad + h - (g / maxG).coerceIn(0.0, 1.0) * h).toFloat()

                if (hourly.size > 1) {
                    val ghiFill = Path().apply {
                        moveTo(xOf(0), pad + h)
                        hourly.forEachIndexed { i, p -> lineTo(xOf(i), yOf(p.shortwaveWm2)) }
                        lineTo(xOf(n), pad + h)
                        close()
                    }
                    drawPath(ghiFill, color = lab.warningColor.copy(alpha = 0.25f))
                    val ghiLine = Path().apply {
                        moveTo(xOf(0), yOf(hourly.first().shortwaveWm2))
                        hourly.drop(1).forEachIndexed { i, p -> lineTo(xOf(i + 1), yOf(p.shortwaveWm2)) }
                    }
                    drawPath(ghiLine, color = lab.warningColor, style = Stroke(3.5f))

                    val dniLine = Path().apply {
                        moveTo(xOf(0), yOf(hourly.first().dniWm2))
                        hourly.drop(1).forEachIndexed { i, p -> lineTo(xOf(i + 1), yOf(p.dniWm2)) }
                    }
                    drawPath(dniLine, color = cs.primary, style = Stroke(2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))

                    val difLine = Path().apply {
                        moveTo(xOf(0), yOf(hourly.first().diffuseWm2))
                        hourly.drop(1).forEachIndexed { i, p -> lineTo(xOf(i + 1), yOf(p.diffuseWm2)) }
                    }
                    drawPath(difLine, color = lab.currentFlow, style = Stroke(2.0f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChartLegendDot(lab.warningColor, "GHI")
                ChartLegendDot(cs.primary, "DNI")
                ChartLegendDot(lab.currentFlow, "DHI")
                Text("Peak ${fmt(hourly.maxOfOrNull { it.shortwaveWm2 } ?: 0.0, 0)} W/m²", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
            }
        }
    }
}
