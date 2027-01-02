package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

private enum class RooftopViewMode(val label: String) {
    ISOMETRIC_3D("3D Isometric"),
    TOP_DOWN_HEATMAP("2D Heatmap")
}

private data class RowShadingMetric(
    val rowNumber: Int,
    val panelsInRow: Int,
    val shadeLossPct: Double,
    val efficiencyPct: Double,
    val status: String
)

@Composable
fun Solar3dRooftopHeatmapPane(
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var tiltAngle by rememberSaveable { mutableStateOf("12.0") }
    var azimuthAngle by rememberSaveable { mutableStateOf("180.0") }
    var rowPitchM by rememberSaveable { mutableStateOf("2.4") }
    var roofAreaM2 by rememberSaveable { mutableStateOf("2500.0") }
    var moduleWattStr by rememberSaveable { mutableStateOf("585") }
    var sunHour by remember { mutableFloatStateOf(9.5f) }
    var viewModeName by rememberSaveable { mutableStateOf(RooftopViewMode.ISOMETRIC_3D.name) }
    var includeParapet by rememberSaveable { mutableStateOf(true) }
    var orbitYawDeg by remember { mutableFloatStateOf(32f) }
    var orbitPitchDeg by remember { mutableFloatStateOf(28f) }

    val viewMode = RooftopViewMode.entries.firstOrNull { it.name == viewModeName } ?: RooftopViewMode.ISOMETRIC_3D

    val tilt = tiltAngle.toDoubleOrNull()?.coerceIn(0.0, 55.0) ?: 12.0
    val azimuth = azimuthAngle.toDoubleOrNull()?.coerceIn(0.0, 360.0) ?: 180.0
    val pitch = rowPitchM.toDoubleOrNull()?.coerceIn(0.8, 12.0) ?: 2.4
    val area = roofAreaM2.toDoubleOrNull()?.coerceIn(40.0, 500_000.0) ?: 2500.0
    val moduleWp = moduleWattStr.toDoubleOrNull()?.coerceIn(300.0, 800.0) ?: 585.0

    // Physical Bangladesh rooftop geometry (approx. 23.8°N latitude solar altitude)
    val panelChordM = 1.134
    val panelLengthM = 2.278
    val panelHeightM = panelChordM * sin(Math.toRadians(tilt))
    val panelHorizProjM = panelChordM * cos(Math.toRadians(tilt))
    val clearGapM = (pitch - panelHorizProjM).coerceAtLeast(0.05)

    // Solar altitude & azimuth estimate across daytime hours (06:00–18:00)
    val hourFromNoon = (sunHour - 12.0).toDouble()
    val maxSolarElevDeg = 66.2
    val solarElevDeg = (maxSolarElevDeg * cos((hourFromNoon / 6.0) * (PI / 2.0))).coerceIn(4.0, 82.0)
    val solarElevRad = Math.toRadians(solarElevDeg)
    val interRowShadowLenM = (panelHeightM / tan(solarElevRad)).coerceIn(0.0, 12.0)
    val rowOverlapFraction = ((interRowShadowLenM - clearGapM) / panelHorizProjM.coerceAtLeast(0.1)).coerceIn(0.0, 1.0)

    val roofAspect = 1.55
    val roofWidthM = kotlin.math.sqrt(area * roofAspect)
    val roofDepthM = area / roofWidthM
    val usableWidthM = (roofWidthM - if (includeParapet) 1.6 else 0.6).coerceAtLeast(3.0)
    val usableDepthM = (roofDepthM - if (includeParapet) 1.6 else 0.6).coerceAtLeast(3.0)
    val cols = floor(usableWidthM / (panelLengthM + 0.04)).toInt().coerceIn(2, 24)
    val rows = floor(usableDepthM / pitch).toInt().coerceIn(2, 16)
    val displayCols = cols.coerceAtMost(10)
    val displayRows = rows.coerceAtMost(8)

    val totalModules = cols * rows
    val estCapacityKwp = (totalModules * moduleWp) / 1000.0
    val gcr = (panelHorizProjM / pitch).coerceIn(0.1, 0.98)

    // Per-row shading heatmap metrics (front row unaffected by preceding row, parapet shadows outer/east/west edge)
    val rowMetrics = remember(displayRows, cols, rowOverlapFraction, includeParapet, sunHour) {
        val edgePenalty = if (includeParapet && (sunHour < 8.5f || sunHour > 15.5f)) 9.5 else if (includeParapet) 2.2 else 0.0
        (0 until displayRows).map { rIdx ->
            val interRowPct = if (rIdx == 0) 0.0 else rowOverlapFraction * 32.0
            val parapetPct = if (rIdx == 0 || rIdx == displayRows - 1) edgePenalty else 0.0
            val totalRowShade = (interRowPct + parapetPct + 0.6).coerceIn(0.2, 65.0)
            val status = when {
                totalRowShade >= 18.0 -> "HEAVY"
                totalRowShade >= 7.0 -> "MOD"
                else -> "LOW"
            }
            RowShadingMetric(
                rowNumber = rIdx + 1,
                panelsInRow = cols,
                shadeLossPct = totalRowShade,
                efficiencyPct = (100.0 - totalRowShade).coerceIn(30.0, 99.8),
                status = status
            )
        }
    }

    val shadeLossPct = rowMetrics.map { it.shadeLossPct }.average().coerceIn(0.2, 55.0)
    val azimuthPenaltyPct = (abs(azimuth - 180.0) / 180.0) * 12.0
    val prPct = (86.5 - shadeLossPct * 0.45 - azimuthPenaltyPct).coerceIn(42.0, 90.0)

    val sunTimeText = remember(sunHour) {
        val h = floor(sunHour.toDouble()).toInt()
        val m = (((sunHour - h) * 60).toInt() / 15) * 15
        String.format(Locale.US, "%02d:%02d", h, m)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("solar_3d_rooftop_heatmap_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.ViewInAr, contentDescription = null, tint = labColors.warningColor)
                Column(Modifier.weight(1f)) {
                    Text("Interactive 2D/3D Rooftop Layout & Heatmap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Drag 3D view to orbit · Slide sun time to inspect inter-row shadows", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }

        // View mode + Parapet toggle
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RooftopViewMode.entries.forEach { mode ->
                FilterChip(
                    selected = viewMode == mode,
                    onClick = { viewModeName = mode.name },
                    label = { Text(mode.label, maxLines = 1) },
                    modifier = Modifier.testTag("roof_mode_${mode.name.lowercase()}")
                )
            }
            FilterChip(
                selected = includeParapet,
                onClick = { includeParapet = !includeParapet },
                label = { Text("Parapet Wall", maxLines = 1) },
                modifier = Modifier.testTag("roof_parapet_toggle")
            )
        }

        // Interactive Rooftop Canvas
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = labColors.canvasBackground,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .testTag("roof_interactive_canvas")
        ) {
            Box(Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(viewMode) {
                            if (viewMode == RooftopViewMode.ISOMETRIC_3D) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    orbitYawDeg = (orbitYawDeg + dragAmount.x * 0.35f).coerceIn(-65f, 65f)
                                    orbitPitchDeg = (orbitPitchDeg - dragAmount.y * 0.25f).coerceIn(14f, 68f)
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height

                    if (viewMode == RooftopViewMode.TOP_DOWN_HEATMAP) {
                        val pad = 28f
                        val roofLeft = pad
                        val roofTop = pad
                        val roofDrawW = w - pad * 2f
                        val roofDrawH = h - pad * 2f

                        // Concrete slab
                        drawRect(
                            color = Color(0xFF1F2937),
                            topLeft = Offset(roofLeft, roofTop),
                            size = Size(roofDrawW, roofDrawH)
                        )
                        drawRect(
                            color = if (includeParapet) Color(0xFF94A3B8) else Color(0xFF475569),
                            topLeft = Offset(roofLeft, roofTop),
                            size = Size(roofDrawW, roofDrawH),
                            style = Stroke(width = if (includeParapet) 6f else 2f)
                        )

                        val innerPad = if (includeParapet) 18f else 8f
                        val cellW = (roofDrawW - innerPad * 2f) / displayCols
                        val rowStepH = (roofDrawH - innerPad * 2f) / displayRows
                        val panelH = (rowStepH * gcr.toFloat()).coerceIn(rowStepH * 0.36f, rowStepH * 0.85f)

                        for (r in 0 until displayRows) {
                            val rowMetric = rowMetrics[r]
                            val rowTopY = roofTop + innerPad + r * rowStepH
                            val heatColor = shadeHeatmapColor(rowMetric.shadeLossPct, labColors.logicHigh, labColors.warningColor, labColors.faultColor)

                            // Cast shadow rectangle behind row
                            if (rowOverlapFraction > 0.02 && r < displayRows - 1) {
                                val shadowH = (rowStepH * rowOverlapFraction.toFloat() * 0.72f).coerceAtMost(rowStepH - panelH + 10f)
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.42f),
                                    topLeft = Offset(roofLeft + innerPad, rowTopY + panelH),
                                    size = Size(roofDrawW - innerPad * 2f, shadowH)
                                )
                            }

                            for (c in 0 until displayCols) {
                                val colLeftX = roofLeft + innerPad + c * cellW + 2f
                                val pw = (cellW - 4f).coerceAtLeast(4f)
                                drawRect(
                                    color = heatColor.copy(alpha = 0.88f),
                                    topLeft = Offset(colLeftX, rowTopY),
                                    size = Size(pw, panelH)
                                )
                                drawRect(
                                    color = Color.White.copy(alpha = 0.25f),
                                    topLeft = Offset(colLeftX, rowTopY),
                                    size = Size(pw, panelH),
                                    style = Stroke(width = 1f)
                                )
                            }
                        }
                    } else {
                        // Isometric 3D projection with drag-to-orbit yaw/pitch
                        val yawRad = Math.toRadians(orbitYawDeg.toDouble())
                        val pitchRad = Math.toRadians(orbitPitchDeg.toDouble())
                        val cx = w * 0.5f
                        val cy = h * 0.56f
                        val span = min(w, h) * 0.52f

                        fun project(nx: Float, ny: Float, nz: Float): Offset {
                            val rx = nx * cos(yawRad) - nz * sin(yawRad)
                            val rz = nx * sin(yawRad) + nz * cos(yawRad)
                            val py = rz * sin(pitchRad) - ny * cos(pitchRad)
                            return Offset((cx + rx * span).toFloat(), (cy + py * span).toFloat())
                        }

                        // Roof deck quad
                        val p0 = project(-0.92f, 0f, -0.78f)
                        val p1 = project(0.92f, 0f, -0.78f)
                        val p2 = project(0.92f, 0f, 0.78f)
                        val p3 = project(-0.92f, 0f, 0.78f)
                        val roofPath = Path().apply {
                            moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
                        }
                        drawPath(roofPath, color = Color(0xFF1E293B))
                        drawPath(roofPath, color = Color(0xFF64748B), style = Stroke(width = 2f))

                        // Parapet walls
                        if (includeParapet) {
                            val wallH = 0.10f
                            val q0 = project(-0.92f, wallH, -0.78f)
                            val q1 = project(0.92f, wallH, -0.78f)
                            val q2 = project(0.92f, wallH, 0.78f)
                            val q3 = project(-0.92f, wallH, 0.78f)
                            val parapetColor = Color(0xFF475569).copy(alpha = 0.55f)
                            val backWall = Path().apply {
                                moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(q1.x, q1.y); lineTo(q0.x, q0.y); close()
                            }
                            drawPath(backWall, color = parapetColor)
                            drawPath(backWall, color = Color(0xFF94A3B8), style = Stroke(width = 1.2f))
                            val leftWall = Path().apply {
                                moveTo(p0.x, p0.y); lineTo(p3.x, p3.y); lineTo(q3.x, q3.y); lineTo(q0.x, q0.y); close()
                            }
                            drawPath(leftWall, color = parapetColor)
                            drawPath(leftWall, color = Color(0xFF94A3B8), style = Stroke(width = 1.2f))
                        }

                        // Tilted PV rows with heatmap color & cast ground shadows
                        val tiltRise = ((tilt / 55.0) * 0.20 + 0.04).toFloat()
                        val shadowShiftZ = ((interRowShadowLenM / pitch) * 0.14).coerceIn(0.02, 0.28).toFloat()
                        val shadowShiftX = (hourFromNoon / 6.0 * -0.14).toFloat()

                        for (r in 0 until displayRows) {
                            val zFrac = -0.60f + (r.toFloat() / max(1, displayRows - 1)) * 1.18f
                            val rowMetric = rowMetrics[r]
                            val rowColor = shadeHeatmapColor(rowMetric.shadeLossPct, labColors.logicHigh, labColors.warningColor, labColors.faultColor)

                            // Ground shadow polygon behind row
                            val s0 = project(-0.78f + shadowShiftX, 0.002f, zFrac - 0.05f - shadowShiftZ)
                            val s1 = project(0.78f + shadowShiftX, 0.002f, zFrac - 0.05f - shadowShiftZ)
                            val s2 = project(0.78f, 0.002f, zFrac + 0.04f)
                            val s3 = project(-0.78f, 0.002f, zFrac + 0.04f)
                            drawPath(
                                Path().apply {
                                    moveTo(s0.x, s0.y); lineTo(s1.x, s1.y); lineTo(s2.x, s2.y); lineTo(s3.x, s3.y); close()
                                },
                                color = Color.Black.copy(alpha = 0.34f)
                            )

                            val colStep = 1.56f / displayCols
                            for (c in 0 until displayCols) {
                                val xL = -0.78f + c * colStep + 0.01f
                                val xR = xL + colStep - 0.02f
                                val bL = project(xL, 0.02f, zFrac + 0.05f)
                                val bR = project(xR, 0.02f, zFrac + 0.05f)
                                val tR = project(xR, 0.02f + tiltRise, zFrac - 0.05f)
                                val tL = project(xL, 0.02f + tiltRise, zFrac - 0.05f)
                                val modPath = Path().apply {
                                    moveTo(bL.x, bL.y); lineTo(bR.x, bR.y); lineTo(tR.x, tR.y); lineTo(tL.x, tL.y); close()
                                }
                                drawPath(modPath, color = rowColor.copy(alpha = 0.90f))
                                drawPath(modPath, color = Color(0xFFE2E8F0).copy(alpha = 0.45f), style = Stroke(width = 1f))
                            }
                        }
                    }
                }

                // Compact overlay badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        "$sunTimeText · Elev ${fmtRoof(solarElevDeg, 0)}° · Tilt ${fmtRoof(tilt, 0)}°",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Heatmap legend
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeatLegendDot(labColors.logicHigh, "Low")
                        HeatLegendDot(labColors.warningColor, "Mod")
                        HeatLegendDot(labColors.faultColor, "Heavy")
                    }
                }
            }
        }

        // Sun Hour Slider
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.WbSunny, contentDescription = null, tint = labColors.warningColor, modifier = Modifier.size(18.dp))
                        Text("Sun Time Simulation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "$sunTimeText (Shadow ${fmtRoof(interRowShadowLenM, 2)} m)",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = cs.primary
                    )
                }
                Slider(
                    value = sunHour,
                    onValueChange = { sunHour = it },
                    valueRange = 6f..18f,
                    modifier = Modifier.fillMaxWidth().testTag("roof_sun_hour_slider")
                )
            }
        }

        // Geometry Inputs
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Rooftop Geometry & Tilt Parameters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tiltAngle,
                        onValueChange = { tiltAngle = it },
                        label = { Text("Tilt Angle (°)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("roof_tilt_input")
                    )
                    OutlinedTextField(
                        value = azimuthAngle,
                        onValueChange = { azimuthAngle = it },
                        label = { Text("Azimuth (°)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("roof_azimuth_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rowPitchM,
                        onValueChange = { rowPitchM = it },
                        label = { Text("Row Pitch (m)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = roofAreaM2,
                        onValueChange = { roofAreaM2 = it },
                        label = { Text("Roof Area (m²)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = moduleWattStr,
                    onValueChange = { moduleWattStr = it },
                    label = { Text("Module Rating (Wp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Heatmap Results KPI Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("roof_heatmap_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Shading Heatmap & Yield Analysis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.warningColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Est. Capacity", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${fmtRoof(estCapacityKwp, 1)} kWp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Shade Loss", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(
                            "${fmtRoof(shadeLossPct, 1)}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = shadeHeatmapColor(shadeLossPct, labColors.logicHigh, labColors.warningColor, labColors.faultColor),
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Column {
                        Text("Perf. Ratio", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${fmtRoof(prPct, 1)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Modules: $totalModules ($cols × $rows)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text("GCR: ${fmtRoof(gcr * 100.0, 0)}%", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant)
                    Text("Clear Gap: ${fmtRoof(clearGapM, 2)} m", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant)
                }
            }
        }

        // Row-by-Row Shading Loss Table
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("roof_row_shading_table")
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(cs.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Row", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.2f))
                    Text("Panels", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.2f))
                    Text("Shade Loss", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.25f))
                    Text("Yield", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.2f))
                    Text("Band", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.15f))
                }
                HorizontalDivider(color = cs.outlineVariant)
                rowMetrics.forEachIndexed { i, r ->
                    val bg = if (i % 2 == 0) cs.surface else cs.surfaceContainerLow
                    val badgeColor = shadeHeatmapColor(r.shadeLossPct, labColors.logicHigh, labColors.warningColor, labColors.faultColor)
                    Row(
                        Modifier.fillMaxWidth().background(bg).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("R${r.rowNumber}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, modifier = Modifier.weight(0.2f))
                        Text("${r.panelsInRow}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, textAlign = TextAlign.Center, modifier = Modifier.weight(0.2f))
                        Text("${fmtRoof(r.shadeLossPct, 1)}%", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, color = badgeColor, textAlign = TextAlign.End, modifier = Modifier.weight(0.25f))
                        Text("${fmtRoof(r.efficiencyPct, 1)}%", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, textAlign = TextAlign.End, modifier = Modifier.weight(0.2f))
                        Text(r.status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = badgeColor, textAlign = TextAlign.End, modifier = Modifier.weight(0.15f))
                    }
                    if (i < rowMetrics.lastIndex) HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun HeatLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(4.dp)))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

private fun shadeHeatmapColor(lossPct: Double, low: Color, med: Color, high: Color): Color = when {
    lossPct >= 18.0 -> high
    lossPct >= 7.0 -> med
    else -> low
}

private fun fmtRoof(v: Double, digits: Int): String = String.format(Locale.US, "%.${digits}f", v)
