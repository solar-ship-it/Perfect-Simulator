package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.ComponentSimTelemetry
import com.example.simulation.DomainSimulators
import com.example.simulation.SimulationResult
import com.example.ui.canvas.SchematicSymbolRenderer.drawComponentSymbol
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class EditorToolMode {
    SELECT_MOVE,
    WIRE,
    PAN_ZOOM,
    MULTI_SELECT
}

@Composable
fun SchematicCanvas(
    project: CircuitProject,
    activeSheetId: String,
    toolMode: EditorToolMode,
    selectedComponentIds: Set<String>,
    selectedWireId: String?,
    pendingWireStart: Pair<String, String>?,
    simulationResult: SimulationResult?,
    animationFrameIndex: Int,
    animationPhase: Float,
    electronFlowMode: Boolean,
    showGrid: Boolean,
    snapToGrid: Boolean,
    zoomScale: Float,
    panOffset: Offset,
    onZoomPanChange: (Float, Offset) -> Unit,
    onSelectComponent: (String?, Boolean) -> Unit,
    onSelectWire: (String?) -> Unit,
    onPinTapped: (String, String) -> Unit,
    onMoveComponent: (String, Float, Float) -> Unit,
    onCanvasTapEmpty: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val textMeasurer = rememberTextMeasurer()
    val baseGridPx = 28f * zoomScale

    val comps = remember(project.components, activeSheetId) {
        project.components.filter { it.sheetId == activeSheetId }
    }
    val wires = remember(project.wires, activeSheetId) {
        project.wires.filter { it.sheetId == activeSheetId }
    }
    val annotations = remember(project.annotations, activeSheetId) {
        project.annotations.filter { it.sheetId == activeSheetId }
    }

    // Active time sample if transient/digital simulation exists
    val currentSample = remember(simulationResult, animationFrameIndex) {
        val ts = simulationResult?.timeSeries
        if (!ts.isNullOrEmpty()) ts[animationFrameIndex.coerceIn(0, ts.lastIndex)] else null
    }

    val activeNodeVoltages = currentSample?.nodeVoltages ?: simulationResult?.nodeVoltages ?: emptyMap()
    val activeTelemetry = currentSample?.componentStates ?: simulationResult?.telemetry ?: emptyMap()
    val activeBranchCurrents = currentSample?.branchCurrents ?: simulationResult?.branchCurrents ?: emptyMap()

    // Keep latest callbacks/state for pointerInput
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestPan by rememberUpdatedState(panOffset)
    val latestComps by rememberUpdatedState(comps)
    val latestWires by rememberUpdatedState(wires)
    val latestSelected by rememberUpdatedState(selectedComponentIds)
    val latestMode by rememberUpdatedState(toolMode)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(labColors.canvasBackground)
            .testTag("schematic_canvas")
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val newZoom = (latestZoom * zoom).coerceIn(0.45f, 3.0f)
                    val newPan = latestPan + pan
                    onZoomPanChange(newZoom, newPan)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val gPx = 28f * latestZoom
                    val wx = (offset.x - latestPan.x) / gPx
                    val wy = (offset.y - latestPan.y) / gPx

                    // 1. Check pin hit first (always allow quick wiring or pin tap in WIRE/SELECT mode)
                    var hitPin: Pair<String, String>? = null
                    var bestPinDist = 0.85f
                    latestComps.forEach { comp ->
                        val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
                        spec.pins.forEach { pin ->
                            val pos = comp.getPinWorldPosition(pin)
                            val d = hypot(wx - pos.x, wy - pos.y)
                            if (d < bestPinDist) {
                                bestPinDist = d
                                hitPin = comp.instanceId to pin.id
                            }
                        }
                    }

                    if (hitPin != null && (latestMode == EditorToolMode.WIRE || pendingWireStart != null)) {
                        onPinTapped(hitPin!!.first, hitPin!!.second)
                        return@detectTapGestures
                    }

                    // 2. Check component body hit
                    val hitComp = latestComps.lastOrNull { comp ->
                        abs(wx - comp.x) < 1.55f && abs(wy - comp.y) < 1.45f
                    }
                    if (hitComp != null) {
                        if (latestMode == EditorToolMode.WIRE && hitPin != null) {
                            onPinTapped(hitPin!!.first, hitPin!!.second)
                        } else {
                            onSelectComponent(hitComp.instanceId, latestMode == EditorToolMode.MULTI_SELECT)
                        }
                        return@detectTapGestures
                    }

                    // 3. Check wire hit
                    val hitWire = latestWires.firstOrNull { w ->
                        val poly = buildWirePolyline(w, latestComps)
                        isNearPolyline(GridPoint(wx, wy), poly, 0.55f)
                    }
                    if (hitWire != null) {
                        onSelectWire(hitWire.id)
                        return@detectTapGestures
                    }

                    // 4. Empty tap
                    onCanvasTapEmpty(wx, wy)
                }
            }
            .pointerInput(Unit) {
                var draggingId: String? = null
                var dragAccumX = 0f
                var dragAccumY = 0f
                var startCompX = 0f
                var startCompY = 0f

                detectDragGestures(
                    onDragStart = { offset ->
                        val gPx = 28f * latestZoom
                        val wx = (offset.x - latestPan.x) / gPx
                        val wy = (offset.y - latestPan.y) / gPx
                        val hit = latestComps.lastOrNull { comp ->
                            abs(wx - comp.x) < 1.6f && abs(wy - comp.y) < 1.5f
                        }
                        if (hit != null && latestMode != EditorToolMode.PAN_ZOOM) {
                            draggingId = hit.instanceId
                            startCompX = hit.x
                            startCompY = hit.y
                            dragAccumX = 0f
                            dragAccumY = 0f
                            if (hit.instanceId !in latestSelected) {
                                onSelectComponent(hit.instanceId, false)
                            }
                        } else {
                            draggingId = null
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val gPx = 28f * latestZoom
                        val id = draggingId
                        if (id != null) {
                            dragAccumX += dragAmount.x / gPx
                            dragAccumY += dragAmount.y / gPx
                            val rawX = startCompX + dragAccumX
                            val rawY = startCompY + dragAccumY
                            val finalX = if (snapToGrid) rawX.roundToInt().toFloat() else rawX
                            val finalY = if (snapToGrid) rawY.roundToInt().toFloat() else rawY
                            onMoveComponent(id, finalX, finalY)
                        } else {
                            onZoomPanChange(latestZoom, latestPan + dragAmount)
                        }
                    },
                    onDragEnd = { draggingId = null },
                    onDragCancel = { draggingId = null }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Draw Engineering Grid
            if (showGrid) {
                drawEngineeringGrid(baseGridPx, panOffset, labColors.gridMinor, labColors.gridMajor)
            }

            // 2. Draw Wires with Orthogonal Routing, Crossing Bridges, Junction Dots, and Live Current Animation
            val netlist = simulationResult?.netlist
            val wireNodes = netlist?.wireToNode ?: emptyMap()

            wires.forEach { wire ->
                val poly = buildWirePolyline(wire, comps)
                if (poly.size < 2) return@forEach

                val nodeId = wireNodes[wire.id]
                val nodeV = if (nodeId != null) activeNodeVoltages[nodeId] else null
                val startCompCurrent = activeBranchCurrents[wire.startComponentId] ?: 0.0
                val endCompCurrent = activeBranchCurrents[wire.endComponentId] ?: 0.0
                val wireCurrent = if (abs(startCompCurrent) >= abs(endCompCurrent)) startCompCurrent else endCompCurrent

                val wireColor = when {
                    wire.id == selectedWireId -> Color(0xFFFFFFFF)
                    wire.colorArgb != null -> Color(wire.colorArgb)
                    nodeV != null && nodeId == 0 -> labColors.groundColor
                    nodeV != null && nodeV > 0.5 -> labColors.voltagePositive
                    nodeV != null && nodeV < -0.5 -> labColors.voltageNegative
                    else -> Color(0xFF64748B)
                }

                val path = Path().apply {
                    val p0 = toScreen(poly.first(), baseGridPx, panOffset)
                    moveTo(p0.x, p0.y)
                    for (i in 1 until poly.size) {
                        val pi = toScreen(poly[i], baseGridPx, panOffset)
                        lineTo(pi.x, pi.y)
                    }
                }
                drawPath(
                    path = path,
                    color = wireColor,
                    style = Stroke(
                        width = if (wire.id == selectedWireId) 4.5f else 2.8f,
                        cap = StrokeCap.Round
                    )
                )

                // Live Simulation-Driven Current Particles (direction + speed proportional to I)
                if (simulationResult != null && simulationResult.converged && abs(wireCurrent) > 1e-5) {
                    val dirSign = if (wireCurrent >= 0) 1f else -1f
                    val flowDir = if (electronFlowMode) -dirSign else dirSign
                    val speedScale = (abs(wireCurrent).toFloat() * 0.45f).coerceIn(0.4f, 3.0f)
                    val phase = ((animationPhase * speedScale * flowDir) % 1f + 1f) % 1f
                    val particleColor = if (electronFlowMode) labColors.voltagePositive else labColors.currentFlow
                    drawAnimatedFlowDots(poly, baseGridPx, panOffset, phase, particleColor)
                }

                // Net name badge on wire midpoint
                if (wire.netName.isNotBlank()) {
                    val mid = toScreen(poly[poly.size / 2], baseGridPx, panOffset)
                    val layout = textMeasurer.measure(
                        wire.netName,
                        TextStyle(color = wireColor, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)
                    )
                    drawText(layout, topLeft = Offset(mid.x + 4f, mid.y - layout.size.height - 2f))
                }
            }

            // Draw automatic junction dots where 3+ wire endpoints meet
            val pointCounts = mutableMapOf<Pair<Int, Int>, Int>()
            wires.forEach { w ->
                val poly = buildWirePolyline(w, comps)
                poly.forEach { pt ->
                    val key = (pt.x * 4).roundToInt() to (pt.y * 4).roundToInt()
                    pointCounts[key] = (pointCounts[key] ?: 0) + 1
                }
            }
            pointCounts.forEach { (k, count) ->
                if (count >= 3) {
                    val sx = (k.first / 4f) * baseGridPx + panOffset.x
                    val sy = (k.second / 4f) * baseGridPx + panOffset.y
                    drawCircle(labColors.voltagePositive, radius = 5.5f, center = Offset(sx, sy))
                }
            }

            // 3. Draw Placed Components + Pins + Live Telemetry Badges
            comps.forEach { comp ->
                val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
                val cx = comp.x * baseGridPx + panOffset.x
                val cy = comp.y * baseGridPx + panOffset.y
                val isSelected = comp.instanceId in selectedComponentIds
                val tel = activeTelemetry[comp.instanceId]

                if (isSelected) {
                    drawCircle(
                        color = labColors.voltagePositive.copy(alpha = 0.14f),
                        radius = 1.65f * baseGridPx,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = labColors.voltagePositive,
                        radius = 1.65f * baseGridPx,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
                    )
                }

                val isSwitchClosed = comp.getParam("closed", 1.0) >= 0.5
                val rotorAngle = if ((tel?.motorRpm ?: 0.0) > 0.1) {
                    ((animationPhase * 360f * ((tel?.motorRpm ?: 0.0).toFloat() / 600f).coerceIn(0.5f, 6f)) % 360f)
                } else 0f

                val symbolState = SymbolRenderState(
                    isConducting = tel?.isConducting ?: false,
                    isTrippedOrFault = tel?.isTrippedOrFault ?: false,
                    isSwitchClosed = isSwitchClosed,
                    ledIntensity = tel?.ledBrightness ?: 0f,
                    rotorAngleDeg = rotorAngle,
                    logicStateHigh = tel?.logicHigh
                )

                // Translate to component center and draw symbol
                drawContext.canvas.save()
                drawContext.canvas.translate(cx, cy)
                drawComponentSymbol(
                    spec = spec,
                    placed = comp,
                    gridPx = baseGridPx,
                    standard = project.symbolStandard,
                    strokeColor = Color(0xFFE2E8F0).takeIf { labColors.canvasBackground.red < 0.5f } ?: Color(0xFF0F172A),
                    accentColor = labColors.currentFlow,
                    faultColor = labColors.faultColor,
                    activeColor = labColors.logicHigh,
                    renderState = symbolState,
                    textMeasurer = textMeasurer
                )
                drawContext.canvas.restore()

                // Draw Pins
                spec.pins.forEach { pin ->
                    val worldPt = comp.getPinWorldPosition(pin)
                    val px = worldPt.x * baseGridPx + panOffset.x
                    val py = worldPt.y * baseGridPx + panOffset.y
                    val isPending = pendingWireStart?.first == comp.instanceId && pendingWireStart.second == pin.id
                    val pinColor = when {
                        isPending -> labColors.currentFlow
                        toolMode == EditorToolMode.WIRE -> labColors.voltagePositive
                        else -> Color(0xFF94A3B8)
                    }
                    drawCircle(
                        color = pinColor,
                        radius = if (isPending) 8f else if (toolMode == EditorToolMode.WIRE) 6f else 4f,
                        center = Offset(px, py)
                    )
                }

                // RefDes + Primary Parameter + Live Simulation Readout
                val labelText = comp.customLabel.ifBlank { comp.refDes }
                val valueSummary = getPrimaryValueLabel(comp, spec)
                val labelLayout = textMeasurer.measure(
                    text = if (valueSummary.isNotEmpty()) "$labelText • $valueSummary" else labelText,
                    style = TextStyle(
                        color = if (isSelected) labColors.voltagePositive else Color(0xFFCBD5E1).takeIf { labColors.canvasBackground.red < 0.5f } ?: Color(0xFF1E293B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                )
                drawText(
                    labelLayout,
                    topLeft = Offset(cx - labelLayout.size.width / 2f, cy - 1.35f * baseGridPx - labelLayout.size.height)
                )

                if (tel != null && (simulationResult?.converged == true)) {
                    val liveText = when {
                        tel.faultMessage != null -> "FAULT!"
                        tel.logicHigh != null -> if (tel.logicHigh) "1 (HI)" else "0 (LO)"
                        tel.motorRpm > 1.0 -> "${tel.motorRpm.roundToInt()} RPM"
                        else -> "${String.format("%.2f", tel.voltageDropV)}V | ${DomainSimulators.formatEng(tel.currentA, "A")}"
                    }
                    val liveColor = when {
                        tel.isTrippedOrFault -> labColors.faultColor
                        tel.logicHigh == true -> labColors.logicHigh
                        else -> labColors.currentFlow
                    }
                    val liveLayout = textMeasurer.measure(
                        text = liveText,
                        style = TextStyle(color = liveColor, fontSize = 9.sp, fontFamily = JetBrainsMonoFontFamily)
                    )
                    drawText(
                        liveLayout,
                        topLeft = Offset(cx - liveLayout.size.width / 2f, cy + 1.15f * baseGridPx)
                    )
                }
            }

            // 4. Draw Text Annotations
            annotations.forEach { ann ->
                val ax = ann.x * baseGridPx + panOffset.x
                val ay = ann.y * baseGridPx + panOffset.y
                val layout = textMeasurer.measure(
                    text = ann.text,
                    style = TextStyle(
                        color = ann.colorArgb?.let { Color(it) } ?: labColors.warningColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                drawText(layout, topLeft = Offset(ax, ay))
            }
        }
    }
}

private fun DrawScope.drawEngineeringGrid(gridPx: Float, panOffset: Offset, minorColor: Color, majorColor: Color) {
    val startX = ((panOffset.x % gridPx) + gridPx) % gridPx
    val startY = ((panOffset.y % gridPx) + gridPx) % gridPx
    var x = startX
    while (x < size.width) {
        val gridIndex = ((x - panOffset.x) / gridPx).roundToInt()
        val isMajor = gridIndex % 5 == 0
        drawLine(
            color = if (isMajor) majorColor else minorColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = if (isMajor) 1.4f else 0.8f
        )
        x += gridPx
    }
    var y = startY
    while (y < size.height) {
        val gridIndex = ((y - panOffset.y) / gridPx).roundToInt()
        val isMajor = gridIndex % 5 == 0
        drawLine(
            color = if (isMajor) majorColor else minorColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = if (isMajor) 1.4f else 0.8f
        )
        y += gridPx
    }
}

private fun DrawScope.drawAnimatedFlowDots(
    poly: List<GridPoint>,
    gridPx: Float,
    panOffset: Offset,
    phase: Float,
    color: Color
) {
    val segLens = mutableListOf<Float>()
    var totalLen = 0f
    for (i in 0 until poly.size - 1) {
        val len = hypot(poly[i + 1].x - poly[i].x, poly[i + 1].y - poly[i].y)
        segLens.add(len)
        totalLen += len
    }
    if (totalLen < 0.1f) return
    val spacing = 2.0f
    val count = (totalLen / spacing).toInt().coerceIn(1, 12)
    for (k in 0 until count) {
        val targetDist = ((k.toFloat() / count + phase) % 1f) * totalLen
        var acc = 0f
        for (i in segLens.indices) {
            val sl = segLens[i]
            if (acc + sl >= targetDist && sl > 0.001f) {
                val t = (targetDist - acc) / sl
                val gx = poly[i].x + (poly[i + 1].x - poly[i].x) * t
                val gy = poly[i].y + (poly[i + 1].y - poly[i].y) * t
                drawCircle(color = color, radius = 4.5f, center = Offset(gx * gridPx + panOffset.x, gy * gridPx + panOffset.y))
                break
            }
            acc += sl
        }
    }
}

private fun buildWirePolyline(wire: WireSegment, comps: List<PlacedComponent>): List<GridPoint> {
    val c1 = comps.firstOrNull { it.instanceId == wire.startComponentId } ?: return emptyList()
    val c2 = comps.firstOrNull { it.instanceId == wire.endComponentId } ?: return emptyList()
    val s1 = ComponentLibraryRegistry.findByTypeId(c1.typeId) ?: return emptyList()
    val s2 = ComponentLibraryRegistry.findByTypeId(c2.typeId) ?: return emptyList()
    val p1 = s1.pins.firstOrNull { it.id == wire.startPinId } ?: return emptyList()
    val p2 = s2.pins.firstOrNull { it.id == wire.endPinId } ?: return emptyList()
    val start = c1.getPinWorldPosition(p1)
    val end = c2.getPinWorldPosition(p2)
    if (wire.waypoints.isNotEmpty()) {
        return listOf(start) + wire.waypoints + listOf(end)
    }
    // Automatic orthogonal L-bend routing
    return if (abs(start.x - end.x) < 0.05f || abs(start.y - end.y) < 0.05f) {
        listOf(start, end)
    } else {
        val midX = ((start.x + end.x) / 2f).roundToInt().toFloat()
        listOf(start, GridPoint(midX, start.y), GridPoint(midX, end.y), end)
    }
}

private fun toScreen(pt: GridPoint, gridPx: Float, panOffset: Offset): Offset =
    Offset(pt.x * gridPx + panOffset.x, pt.y * gridPx + panOffset.y)

private fun isNearPolyline(pt: GridPoint, poly: List<GridPoint>, tol: Float): Boolean {
    for (i in 0 until poly.size - 1) {
        val a = poly[i]; val b = poly[i + 1]
        val minX = minOf(a.x, b.x) - tol; val maxX = maxOf(a.x, b.x) + tol
        val minY = minOf(a.y, b.y) - tol; val maxY = maxOf(a.y, b.y) + tol
        if (pt.x in minX..maxX && pt.y in minY..maxY) {
            val dx = b.x - a.x; val dy = b.y - a.y
            val len = hypot(dx, dy)
            val dist = if (len < 1e-3f) hypot(pt.x - a.x, pt.y - a.y) else abs((pt.y - a.y) * dx - (pt.x - a.x) * dy) / len
            if (dist <= tol) return true
        }
    }
    return false
}

private fun getPrimaryValueLabel(comp: PlacedComponent, spec: ComponentSpec): String {
    val firstParam = spec.parameters.firstOrNull { it.options.isEmpty() } ?: return ""
    val v = comp.getParam(firstParam.key, firstParam.defaultValue)
    return if (firstParam.unit.isNotEmpty()) DomainSimulators.formatEng(v, firstParam.unit) else ""
}
