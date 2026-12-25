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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.ConnectivityEngine
import com.example.simulation.DomainSimulators
import com.example.simulation.SimulationResult
import com.example.ui.canvas.SchematicSymbolRenderer.drawComponentSymbol
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class EditorToolMode {
    SELECT_MOVE,
    WIRE,
    PROBE,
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
    onToggleComponentPower: (String) -> Unit = {},
    onSelectComponentsInRect: (Float, Float, Float, Float, Boolean) -> Unit = { _, _, _, _, _ -> },
    onMoveSelectedBy: (Float, Float) -> Unit = { _, _ -> },
    onBeginMoveGesture: () -> Unit = {},
    showLiveNodeLabels: Boolean = true,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val baseCellPx = with(density) { 18.dp.toPx() }
    val baseGridPx = baseCellPx * zoomScale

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
    val latestCellPx by rememberUpdatedState(baseCellPx)
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestPan by rememberUpdatedState(panOffset)
    val latestComps by rememberUpdatedState(comps)
    val latestWires by rememberUpdatedState(wires)
    val latestSelected by rememberUpdatedState(selectedComponentIds)
    val latestMode by rememberUpdatedState(toolMode)
    val latestPendingPin by rememberUpdatedState(pendingWireStart)
    val latestOnTogglePower by rememberUpdatedState(onToggleComponentPower)
    val latestOnSelectRect by rememberUpdatedState(onSelectComponentsInRect)
    val latestOnMoveSelectedBy by rememberUpdatedState(onMoveSelectedBy)
    val latestOnBeginMove by rememberUpdatedState(onBeginMoveGesture)
    val latestSnapToGrid by rememberUpdatedState(snapToGrid)
    val toggleBadgeScreenRects = remember { mutableMapOf<String, Rect>() }
    var marqueeStartWorld by remember { mutableStateOf<Offset?>(null) }
    var marqueeCurrentWorld by remember { mutableStateOf<Offset?>(null) }

    val netlist = simulationResult?.netlist
    val wireNodes = remember(wires, comps, activeSheetId, netlist) {
        netlist?.wireToNode ?: ConnectivityEngine.compile(project, activeSheetId).wireToNode
    }
    val crossoverBridges = remember(wires, comps, wireNodes) {
        WireCrossoverHelper.detectCrossoverBridges(wires, comps, wireNodes)
    }
    val bridgesByWireSeg = remember(crossoverBridges) {
        crossoverBridges.groupBy { it.horizontalWireId to it.horizontalSegmentIndex }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(labColors.canvasBackground)
            .testTag("schematic_canvas")
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val oldZoom = latestZoom
                    val newZoom = (oldZoom * zoom).coerceIn(0.35f, 3.5f)
                    val scaleChange = newZoom / oldZoom
                    val newPan = centroid - (centroid - latestPan) * scaleChange + pan
                    onZoomPanChange(newZoom, newPan)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val gPx = latestCellPx * latestZoom
                    val wx = (offset.x - latestPan.x) / gPx
                    val wy = (offset.y - latestPan.y) / gPx

                    // 0. Direct tap on ON/OFF / changeover badge on diagram
                    if (latestMode != EditorToolMode.WIRE && latestMode != EditorToolMode.PROBE && latestPendingPin == null) {
                        val hitBadge = toggleBadgeScreenRects.entries.lastOrNull { (_, r) ->
                            offset.x in (r.left - 14f)..(r.right + 14f) &&
                                offset.y in (r.top - 14f)..(r.bottom + 14f)
                        }
                        if (hitBadge != null) {
                            latestOnTogglePower(hitBadge.key)
                            return@detectTapGestures
                        }
                    }

                    // 0b. In PROBE mode, prioritize wire hits immediately for instant voltage readout
                    if (latestMode == EditorToolMode.PROBE) {
                        val probedWire = latestWires.firstOrNull { w ->
                            val poly = WireCrossoverHelper.buildWirePolyline(w, latestComps)
                            isNearPolyline(GridPoint(wx, wy), poly, 0.75f)
                        }
                        if (probedWire != null) {
                            onSelectWire(probedWire.id)
                            return@detectTapGestures
                        }
                    }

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

                    val tappedPin = hitPin
                    if (tappedPin != null && (latestMode == EditorToolMode.WIRE || latestPendingPin != null)) {
                        onPinTapped(tappedPin.first, tappedPin.second)
                        return@detectTapGestures
                    }

                    // 2. Check component body hit
                    val hitComp = latestComps.lastOrNull { comp ->
                        abs(wx - comp.x) < 1.55f && abs(wy - comp.y) < 1.45f
                    }
                    if (hitComp != null) {
                        if (latestMode == EditorToolMode.WIRE && tappedPin != null) {
                            onPinTapped(tappedPin.first, tappedPin.second)
                        } else {
                            onSelectComponent(hitComp.instanceId, latestMode == EditorToolMode.MULTI_SELECT)
                        }
                        return@detectTapGestures
                    }

                    // 3. Check wire hit
                    val hitWire = latestWires.firstOrNull { w ->
                        val poly = WireCrossoverHelper.buildWirePolyline(w, latestComps)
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
                var draggingGroup = false
                var isMarqueeDragging = false
                var dragAccumX = 0f
                var dragAccumY = 0f
                var appliedDeltaX = 0f
                var appliedDeltaY = 0f
                var startCompX = 0f
                var startCompY = 0f

                detectDragGestures(
                    onDragStart = { offset ->
                        val gPx = latestCellPx * latestZoom
                        val wx = (offset.x - latestPan.x) / gPx
                        val wy = (offset.y - latestPan.y) / gPx
                        val hit = latestComps.lastOrNull { comp ->
                            abs(wx - comp.x) < 1.6f && abs(wy - comp.y) < 1.5f
                        }
                        if (hit != null && latestMode != EditorToolMode.PAN_ZOOM && latestMode != EditorToolMode.PROBE) {
                            isMarqueeDragging = false
                            marqueeStartWorld = null
                            marqueeCurrentWorld = null
                            draggingId = hit.instanceId
                            draggingGroup = hit.instanceId in latestSelected && latestSelected.size > 1
                            startCompX = hit.x
                            startCompY = hit.y
                            dragAccumX = 0f
                            dragAccumY = 0f
                            appliedDeltaX = 0f
                            appliedDeltaY = 0f
                            latestOnBeginMove()
                            if (hit.instanceId !in latestSelected) {
                                onSelectComponent(hit.instanceId, false)
                            }
                        } else if (latestMode == EditorToolMode.MULTI_SELECT) {
                            draggingId = null
                            draggingGroup = false
                            isMarqueeDragging = true
                            val startPt = Offset(wx, wy)
                            marqueeStartWorld = startPt
                            marqueeCurrentWorld = startPt
                        } else {
                            draggingId = null
                            draggingGroup = false
                            isMarqueeDragging = false
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val gPx = latestCellPx * latestZoom
                        val id = draggingId
                        if (isMarqueeDragging) {
                            val cur = marqueeCurrentWorld ?: return@detectDragGestures
                            marqueeCurrentWorld = Offset(cur.x + dragAmount.x / gPx, cur.y + dragAmount.y / gPx)
                        } else if (id != null) {
                            dragAccumX += dragAmount.x / gPx
                            dragAccumY += dragAmount.y / gPx
                            if (draggingGroup) {
                                val targetDx = if (latestSnapToGrid) dragAccumX.roundToInt().toFloat() else dragAccumX
                                val targetDy = if (latestSnapToGrid) dragAccumY.roundToInt().toFloat() else dragAccumY
                                val stepDx = targetDx - appliedDeltaX
                                val stepDy = targetDy - appliedDeltaY
                                if (stepDx != 0f || stepDy != 0f) {
                                    latestOnMoveSelectedBy(stepDx, stepDy)
                                    appliedDeltaX = targetDx
                                    appliedDeltaY = targetDy
                                }
                            } else {
                                val rawX = startCompX + dragAccumX
                                val rawY = startCompY + dragAccumY
                                val finalX = if (latestSnapToGrid) rawX.roundToInt().toFloat() else rawX
                                val finalY = if (latestSnapToGrid) rawY.roundToInt().toFloat() else rawY
                                onMoveComponent(id, finalX, finalY)
                            }
                        } else {
                            onZoomPanChange(latestZoom, latestPan + dragAmount)
                        }
                    },
                    onDragEnd = {
                        if (isMarqueeDragging) {
                            val start = marqueeStartWorld
                            val end = marqueeCurrentWorld
                            if (start != null && end != null) {
                                latestOnSelectRect(start.x, start.y, end.x, end.y, false)
                            }
                        }
                        draggingId = null
                        draggingGroup = false
                        isMarqueeDragging = false
                        marqueeStartWorld = null
                        marqueeCurrentWorld = null
                    },
                    onDragCancel = {
                        draggingId = null
                        draggingGroup = false
                        isMarqueeDragging = false
                        marqueeStartWorld = null
                        marqueeCurrentWorld = null
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            toggleBadgeScreenRects.clear()
            // 1. Draw Engineering Grid
            if (showGrid) {
                drawEngineeringGrid(baseGridPx, panOffset, labColors.gridMinor, labColors.gridMajor)
            }

            // Track occupied bounding rects (symbols, pins, annotations, placed labels) to avoid text overlaps
            val occupiedRects = mutableListOf<Rect>()
            val pillBg = labColors.canvasBackground.copy(alpha = 0.90f)
            val labelPadX = (baseGridPx * 0.14f).coerceIn(4f, 9f)
            val labelPadY = (baseGridPx * 0.08f).coerceIn(2f, 5f)
            val labelGap = (baseGridPx * 0.24f).coerceIn(6f, 14f)

            val labelFontSp = (baseGridPx * 0.31f).coerceIn(15f, 34f).toSp()
            val telFontSp = (baseGridPx * 0.26f).coerceIn(13f, 28f).toSp()
            val netFontSp = (baseGridPx * 0.26f).coerceIn(12f, 24f).toSp()
            val annFontSp = (baseGridPx * 0.40f).coerceIn(16f, 38f).toSp()

            // Pre-reserve all component bodies and pin positions so labels never sit on symbols/pins
            comps.forEach { comp ->
                val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
                val cx = comp.x * baseGridPx + panOffset.x
                val cy = comp.y * baseGridPx + panOffset.y
                occupiedRects += Rect(
                    left = cx - 0.96f * baseGridPx,
                    top = cy - 0.88f * baseGridPx,
                    right = cx + 0.96f * baseGridPx,
                    bottom = cy + 0.88f * baseGridPx
                )
                spec.pins.forEach { pin ->
                    val wp = comp.getPinWorldPosition(pin)
                    val px = wp.x * baseGridPx + panOffset.x
                    val py = wp.y * baseGridPx + panOffset.y
                    val pr = 0.26f * baseGridPx
                    occupiedRects += Rect(px - pr, py - pr, px + pr, py + pr)
                }
            }

            // 2. Draw Wires + Crossover Bridge Hops + Junction Dots
            val wireRenderMeta = mutableMapOf<String, Pair<Color, Boolean>>()
            val pendingNetLabels = mutableListOf<Triple<Offset, String, Color>>()

            // 2a. Draw flat wire segments (leaving clean gaps where bridge arcs hop over perpendicular wires)
            wires.forEach { wire ->
                val poly = WireCrossoverHelper.buildWirePolyline(wire, comps)
                if (poly.size < 2) return@forEach

                val nodeId = wireNodes[wire.id]
                val nodeV = if (nodeId != null) activeNodeVoltages[nodeId] else null
                val startCompCurrent = activeBranchCurrents[wire.startComponentId] ?: 0.0
                val endCompCurrent = activeBranchCurrents[wire.endComponentId] ?: 0.0
                val wireCurrent = if (abs(startCompCurrent) >= abs(endCompCurrent)) startCompCurrent else endCompCurrent

                val isSelectedWire = wire.id == selectedWireId
                val baseWireColor = when {
                    wire.colorArgb != null -> Color(wire.colorArgb)
                    nodeV != null && nodeId == 0 -> labColors.groundColor
                    nodeV != null && nodeV > 0.5 -> labColors.voltagePositive
                    nodeV != null && nodeV < -0.5 -> labColors.voltageNegative
                    else -> Color(0xFF64748B)
                }
                wireRenderMeta[wire.id] = baseWireColor to isSelectedWire

                val path = Path().apply {
                    val p0 = toScreen(poly.first(), baseGridPx, panOffset)
                    moveTo(p0.x, p0.y)
                    for (i in 0 until poly.size - 1) {
                        val a = poly[i]
                        val b = poly[i + 1]
                        val segBridges = bridgesByWireSeg[wire.id to i]
                        if (segBridges.isNullOrEmpty() || abs(a.y - b.y) >= 0.05f) {
                            val pb = toScreen(b, baseGridPx, panOffset)
                            lineTo(pb.x, pb.y)
                        } else {
                            val leftToRight = b.x >= a.x
                            val ordered = if (leftToRight) segBridges.sortedBy { it.centerX } else segBridges.sortedByDescending { it.centerX }
                            for (br in ordered) {
                                val enterX = if (leftToRight) br.centerX - br.radiusGrid else br.centerX + br.radiusGrid
                                val exitX = if (leftToRight) br.centerX + br.radiusGrid else br.centerX - br.radiusGrid
                                val enterScreen = toScreen(GridPoint(enterX, a.y), baseGridPx, panOffset)
                                val exitScreen = toScreen(GridPoint(exitX, a.y), baseGridPx, panOffset)
                                lineTo(enterScreen.x, enterScreen.y)
                                moveTo(exitScreen.x, exitScreen.y)
                            }
                            val pb = toScreen(b, baseGridPx, panOffset)
                            lineTo(pb.x, pb.y)
                        }
                    }
                }
                if (isSelectedWire) {
                    drawPath(
                        path = path,
                        color = labColors.voltagePositive.copy(alpha = 0.36f),
                        style = Stroke(width = 9.5f, cap = StrokeCap.Round)
                    )
                }
                drawPath(
                    path = path,
                    color = baseWireColor,
                    style = Stroke(
                        width = if (isSelectedWire) 4.4f else 2.8f,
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

                if (wire.netName.isNotBlank() && baseGridPx >= 11f) {
                    val midGrid = WireStyleRegistry.longestSegmentMidpoint(poly) ?: poly[poly.size / 2]
                    val mid = toScreen(midGrid, baseGridPx, panOffset)
                    pendingNetLabels += Triple(mid, wire.netName, baseWireColor)
                }
            }

            // 2b. Draw semi-circular IEEE/IEC Crossover Bridge Signs over underlying perpendicular wires
            crossoverBridges.forEach { br ->
                val (baseWireColor, isSelectedWire) = wireRenderMeta[br.horizontalWireId] ?: (Color(0xFF64748B) to false)
                val center = toScreen(GridPoint(br.centerX, br.centerY), baseGridPx, panOffset)
                val rPx = (br.radiusGrid * baseGridPx).coerceAtLeast(3.5f)

                // Clean visual break over the lower perpendicular cable directly beneath the arch
                drawLine(
                    color = labColors.canvasBackground,
                    start = Offset(center.x - rPx * 0.96f, center.y),
                    end = Offset(center.x + rPx * 0.96f, center.y),
                    strokeWidth = if (isSelectedWire) 8.5f else 6.0f
                )

                val bridgePath = Path().apply {
                    moveTo(center.x - rPx, center.y)
                    arcTo(
                        rect = Rect(center.x - rPx, center.y - rPx, center.x + rPx, center.y + rPx),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false
                    )
                }
                drawPath(
                    path = bridgePath,
                    color = labColors.canvasBackground,
                    style = Stroke(width = if (isSelectedWire) 10.5f else 6.5f, cap = StrokeCap.Round)
                )
                if (isSelectedWire) {
                    drawPath(
                        path = bridgePath,
                        color = labColors.voltagePositive.copy(alpha = 0.36f),
                        style = Stroke(width = 9.5f, cap = StrokeCap.Round)
                    )
                }
                drawPath(
                    path = bridgePath,
                    color = baseWireColor,
                    style = Stroke(width = if (isSelectedWire) 4.4f else 2.8f, cap = StrokeCap.Round)
                )
            }

            // 2c. Draw automatic junction dots where 3+ wire endpoints meet
            val pointCounts = mutableMapOf<Pair<Int, Int>, Int>()
            wires.forEach { w ->
                val poly = WireCrossoverHelper.buildWirePolyline(w, comps)
                poly.forEach { pt ->
                    val key = (pt.x * 4).roundToInt() to (pt.y * 4).roundToInt()
                    pointCounts[key] = (pointCounts[key] ?: 0) + 1
                }
            }
            pointCounts.forEach { (k, count) ->
                if (count >= 3) {
                    val sx = (k.first / 4f) * baseGridPx + panOffset.x
                    val sy = (k.second / 4f) * baseGridPx + panOffset.y
                    drawCircle(labColors.voltagePositive, radius = (baseGridPx * 0.14f).coerceIn(4f, 7f), center = Offset(sx, sy))
                }
            }

            // 3. Draw Placed Components + Pins (symbols first, then clean non-overlapping text labels)
            val isDarkCanvas = labColors.canvasBackground.red < 0.5f
            val defaultStrokeColor = if (isDarkCanvas) Color(0xFFE2E8F0) else Color(0xFF0F172A)
            val defaultLabelColor = if (isDarkCanvas) Color(0xFFCBD5E1) else Color(0xFF1E293B)

            comps.forEach { comp ->
                val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
                val cx = comp.x * baseGridPx + panOffset.x
                val cy = comp.y * baseGridPx + panOffset.y
                val isSelected = comp.instanceId in selectedComponentIds
                val tel = activeTelemetry[comp.instanceId]

                if (tel != null && simulationResult?.converged == true && tel.steadyStateTempC >= 55.0) {
                    val heatColor = when {
                        tel.steadyStateTempC >= 120.0 -> labColors.faultColor
                        tel.steadyStateTempC >= 85.0 -> Color(0xFFF97316)
                        else -> labColors.warningColor
                    }
                    drawCircle(
                        color = heatColor.copy(alpha = 0.22f),
                        radius = 1.42f * baseGridPx,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = heatColor.copy(alpha = 0.55f),
                        radius = 1.42f * baseGridPx,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.6f)
                    )
                }

                if (isSelected) {
                    drawCircle(
                        color = labColors.voltagePositive.copy(alpha = 0.14f),
                        radius = 1.55f * baseGridPx,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = labColors.voltagePositive,
                        radius = 1.55f * baseGridPx,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
                    )
                }

                val isSwitchClosed = DiagramSwitchHelper.isElectricallyClosed(comp)
                val isSourceEnabled = DiagramSwitchHelper.isSourceEnabled(comp)
                val rotorAngle = if ((tel?.motorRpm ?: 0.0) > 0.1) {
                    ((animationPhase * 360f * ((tel?.motorRpm ?: 0.0).toFloat() / 600f).coerceIn(0.5f, 6f)) % 360f)
                } else 0f

                val symbolState = SymbolRenderState(
                    isConducting = tel?.isConducting ?: false,
                    isTrippedOrFault = tel?.isTrippedOrFault ?: false,
                    isSwitchClosed = isSwitchClosed,
                    ledIntensity = tel?.ledBrightness ?: 0f,
                    rotorAngleDeg = rotorAngle,
                    logicStateHigh = tel?.logicHigh,
                    isSourceEnabled = isSourceEnabled
                )

                drawContext.canvas.save()
                drawContext.canvas.translate(cx, cy)
                drawComponentSymbol(
                    spec = spec,
                    placed = comp,
                    gridPx = baseGridPx,
                    standard = project.symbolStandard,
                    strokeColor = defaultStrokeColor,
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
                    val pinR = when {
                        isPending -> (baseGridPx * 0.20f).coerceIn(6f, 10f)
                        toolMode == EditorToolMode.WIRE -> (baseGridPx * 0.16f).coerceIn(5f, 8f)
                        else -> (baseGridPx * 0.10f).coerceIn(3.5f, 5.5f)
                    }
                    drawCircle(color = pinColor, radius = pinR, center = Offset(px, py))
                }
            }

            // 3b. Draw Terminal Markings (L1, L2, L3, N, L on power sources + multi-pin terminals when zoomed in)
            val pinFontSp = (baseGridPx * 0.25f).coerceIn(10.5f, 22f).toSp()
            val pinPadX = (baseGridPx * 0.08f).coerceIn(2.5f, 5.5f)
            val pinPadY = (baseGridPx * 0.04f).coerceIn(1.5f, 3.5f)
            val pinOffsetSmall = (baseGridPx * 0.14f).coerceIn(4f, 10f)

            comps.forEach { comp ->
                val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
                val cx = comp.x * baseGridPx + panOffset.x
                val cy = comp.y * baseGridPx + panOffset.y
                val isSourceMarked = TerminalMarkings.isPowerSourceForMarking(comp)

                spec.pins.forEach { pin ->
                    val pinText = TerminalMarkings.resolveDisplayPinLabel(comp, spec, pin, baseGridPx) ?: return@forEach
                    val worldPt = comp.getPinWorldPosition(pin)
                    val px = worldPt.x * baseGridPx + panOffset.x
                    val py = worldPt.y * baseGridPx + panOffset.y
                    val dx = px - cx
                    val dy = py - cy

                    val badgeColor = when (TerminalMarkings.classifyPhase(pinText)) {
                        TerminalPhaseKind.L1 -> if (isDarkCanvas) Color(0xFFF87171) else Color(0xFFDC2626)
                        TerminalPhaseKind.L2 -> if (isDarkCanvas) Color(0xFFFBBF24) else Color(0xFFD97706)
                        TerminalPhaseKind.L3 -> if (isDarkCanvas) Color(0xFF38BDF8) else Color(0xFF0284C7)
                        TerminalPhaseKind.NEUTRAL -> if (isDarkCanvas) Color(0xFFCBD5E1) else Color(0xFF334155)
                        TerminalPhaseKind.OTHER -> defaultLabelColor
                    }
                    val pinLayout = textMeasurer.measure(
                        text = pinText,
                        style = TextStyle(
                            color = badgeColor,
                            fontSize = pinFontSp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        maxLines = 1
                    )
                    val tw = pinLayout.size.width.toFloat()
                    val th = pinLayout.size.height.toFloat()

                    val (left, top) = when {
                        dx > 0.5f * baseGridPx && abs(dx) >= abs(dy) -> {
                            (px - pinOffsetSmall - tw - pinPadX) to (py - th / 2f)
                        }
                        dx < -0.5f * baseGridPx && abs(dx) >= abs(dy) -> {
                            (px + pinOffsetSmall + pinPadX) to (py - th / 2f)
                        }
                        dy < -0.5f * baseGridPx -> {
                            (px + pinOffsetSmall + pinPadX) to (py - th - pinPadY - (baseGridPx * 0.06f).coerceIn(2f, 5f))
                        }
                        dy > 0.5f * baseGridPx -> {
                            (px + pinOffsetSmall + pinPadX) to (py + (baseGridPx * 0.08f).coerceIn(2.5f, 6f) + pinPadY)
                        }
                        else -> {
                            (px + pinOffsetSmall) to (py - th - pinPadY)
                        }
                    }

                    val badgeRect = Rect(
                        left - pinPadX,
                        top - pinPadY,
                        left + tw + pinPadX,
                        top + th + pinPadY
                    )
                    drawRoundRect(
                        color = pillBg,
                        topLeft = Offset(badgeRect.left, badgeRect.top),
                        size = Size(badgeRect.width, badgeRect.height),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    if (isSourceMarked) {
                        drawRoundRect(
                            color = badgeColor.copy(alpha = 0.42f),
                            topLeft = Offset(badgeRect.left, badgeRect.top),
                            size = Size(badgeRect.width, badgeRect.height),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = 1.2f)
                        )
                    }
                    drawText(pinLayout, topLeft = Offset(left, top))
                    occupiedRects += badgeRect
                }
            }

            // 4. Draw Annotations first so component labels steer clear of them
            annotations.forEach { ann ->
                val ax = ann.x * baseGridPx + panOffset.x
                val ay = ann.y * baseGridPx + panOffset.y
                val layout = textMeasurer.measure(
                    text = ann.text,
                    style = TextStyle(
                        color = ann.colorArgb?.let { Color(it) } ?: labColors.warningColor,
                        fontSize = annFontSp,
                        fontWeight = FontWeight.Medium
                    )
                )
                val w = layout.size.width.toFloat()
                val h = layout.size.height.toFloat()
                drawRoundRect(
                    color = pillBg,
                    topLeft = Offset(ax - labelPadX, ay - labelPadY),
                    size = Size(w + labelPadX * 2f, h + labelPadY * 2f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawText(layout, topLeft = Offset(ax, ay))
                occupiedRects += Rect(ax - labelPadX, ay - labelPadY, ax + w + labelPadX, ay + h + labelPadY)
            }

            // 4b. Draw Interactive ON/OFF & Changeover Badges for controllable components
            if (baseGridPx >= 12f) {
                val stateFontSp = (baseGridPx * 0.23f).coerceIn(10f, 20f).toSp()
                val statePadX = (baseGridPx * 0.11f).coerceIn(4f, 8f)
                val statePadY = (baseGridPx * 0.05f).coerceIn(2f, 4f)
                comps.forEach { comp ->
                    if (!DiagramSwitchHelper.isControllable(comp)) return@forEach
                    val cx = comp.x * baseGridPx + panOffset.x
                    val cy = comp.y * baseGridPx + panOffset.y
                    val badgeText = DiagramSwitchHelper.stateBadgeText(comp)
                    val isOn = DiagramSwitchHelper.isOnOrActive(comp)
                    val isChangeover = comp.typeId == "switch_spdt" || comp.typeId == "ats_changeover"
                    val badgeAccent = when {
                        isChangeover && !isOn -> labColors.warningColor
                        isChangeover -> labColors.voltagePositive
                        isOn -> if (isDarkCanvas) Color(0xFF34D399) else Color(0xFF059669)
                        else -> labColors.faultColor
                    }
                    val badgeLayout = textMeasurer.measure(
                        text = badgeText,
                        style = TextStyle(
                            color = badgeAccent,
                            fontSize = stateFontSp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        maxLines = 1
                    )
                    val bw = badgeLayout.size.width.toFloat()
                    val bh = badgeLayout.size.height.toFloat()
                    val halfBX = 0.96f * baseGridPx
                    val halfBY = 0.88f * baseGridPx
                    val badgeCandidates = listOf(
                        Offset(cx + halfBX + 4f, cy - halfBY - bh * 0.45f),
                        Offset(cx + halfBX + 4f, cy + halfBY - bh * 0.55f),
                        Offset(cx - halfBX - bw - 4f, cy - halfBY - bh * 0.45f),
                        Offset(cx - bw / 2f, cy - halfBY - bh - statePadY * 2f - 4f),
                        Offset(cx - bw / 2f, cy + halfBY + statePadY + 4f)
                    )
                    val topLeft = pickNonOverlappingTopLeft(
                        candidates = badgeCandidates,
                        w = bw,
                        h = bh,
                        padX = statePadX,
                        padY = statePadY,
                        occupied = occupiedRects,
                        margin = 2f
                    )
                    val badgeRect = Rect(
                        topLeft.x - statePadX,
                        topLeft.y - statePadY,
                        topLeft.x + bw + statePadX,
                        topLeft.y + bh + statePadY
                    )
                    drawRoundRect(
                        color = badgeAccent.copy(alpha = if (isDarkCanvas) 0.22f else 0.14f),
                        topLeft = Offset(badgeRect.left, badgeRect.top),
                        size = Size(badgeRect.width, badgeRect.height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = badgeAccent.copy(alpha = 0.80f),
                        topLeft = Offset(badgeRect.left, badgeRect.top),
                        size = Size(badgeRect.width, badgeRect.height),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 1.4f)
                    )
                    drawText(badgeLayout, topLeft = topLeft)
                    occupiedRects += badgeRect
                    toggleBadgeScreenRects[comp.instanceId] = badgeRect
                }
            }

            // 5. Draw Component Labels & Live Readouts with Collision-Free Orientation-Aware Placement
            comps.forEach { comp ->
                val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
                val cx = comp.x * baseGridPx + panOffset.x
                val cy = comp.y * baseGridPx + panOffset.y
                val isSelected = comp.instanceId in selectedComponentIds
                val tel = activeTelemetry[comp.instanceId]

                val rawTitle = comp.customLabel.ifBlank { comp.refDes }
                val shortTitle = if (rawTitle.length > 14) rawTitle.take(13) + "…" else rawTitle
                val valueSummary = if (baseGridPx >= 24f) getPrimaryValueLabel(comp, spec) else ""
                val displayLabel = if (valueSummary.isNotEmpty() && (shortTitle.length + valueSummary.length <= 20)) {
                    "$shortTitle • $valueSummary"
                } else {
                    shortTitle
                }

                val labelLayout = textMeasurer.measure(
                    text = displayLabel,
                    style = TextStyle(
                        color = if (isSelected) labColors.voltagePositive else defaultLabelColor,
                        fontSize = labelFontSp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    maxLines = 1
                )
                val lw = labelLayout.size.width.toFloat()
                val lh = labelLayout.size.height.toFloat()

                val rotNorm = ((comp.rotationDeg % 360f) + 360f) % 360f
                val isVertical = rotNorm in 45f..135f || rotNorm in 225f..315f
                val isGround = spec.symbolShape in setOf(SymbolShape.GROUND, SymbolShape.EARTH, SymbolShape.NEUTRAL)
                val halfBodyX = 0.98f * baseGridPx
                val halfBodyY = 0.92f * baseGridPx

                val labelCandidates = when {
                    isGround -> listOf(
                        Offset(cx - lw / 2f, cy + 0.72f * baseGridPx),
                        Offset(cx + 0.78f * baseGridPx, cy - lh / 2f),
                        Offset(cx - 0.78f * baseGridPx - lw, cy - lh / 2f)
                    )
                    isVertical -> listOf(
                        Offset(cx + halfBodyX + labelGap, cy - lh * 0.65f),
                        Offset(cx - halfBodyX - labelGap - lw, cy - lh * 0.65f),
                        Offset(cx + labelGap, cy - 1.45f * baseGridPx - lh),
                        Offset(cx - labelGap - lw, cy - 1.45f * baseGridPx - lh),
                        Offset(cx + labelGap, cy + 1.25f * baseGridPx),
                        Offset(cx - lw / 2f, cy - 1.65f * baseGridPx - lh)
                    )
                    else -> listOf(
                        Offset(cx - lw / 2f, cy - halfBodyY - labelGap - lh),
                        Offset(cx - lw / 2f, cy + halfBodyY + labelGap),
                        Offset(cx - lw * 0.85f, cy - halfBodyY - labelGap - lh),
                        Offset(cx - lw * 0.15f, cy - halfBodyY - labelGap - lh),
                        Offset(cx + halfBodyX + labelGap, cy - lh / 2f),
                        Offset(cx - halfBodyX - labelGap - lw, cy - lh / 2f),
                        Offset(cx - lw / 2f, cy - halfBodyY - labelGap * 2.2f - lh * 2.2f)
                    )
                }

                val labelPos = pickNonOverlappingTopLeft(
                    candidates = labelCandidates,
                    w = lw,
                    h = lh,
                    padX = labelPadX,
                    padY = labelPadY,
                    occupied = occupiedRects
                )
                val labelRect = Rect(
                    labelPos.x - labelPadX,
                    labelPos.y - labelPadY,
                    labelPos.x + lw + labelPadX,
                    labelPos.y + lh + labelPadY
                )
                drawRoundRect(
                    color = pillBg,
                    topLeft = Offset(labelRect.left, labelRect.top),
                    size = Size(labelRect.width, labelRect.height),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawText(labelLayout, topLeft = labelPos)
                occupiedRects += labelRect

                // Live Simulation Telemetry Readout (V drop | I branch | Temp)
                if (showLiveNodeLabels && tel != null && simulationResult?.converged == true && (baseGridPx >= 20f || tel.faultMessage != null)) {
                    val tempSuffix = if (tel.steadyStateTempC >= 55.0) " • ${tel.steadyStateTempC.roundToInt()}°C" else ""
                    val liveText = when {
                        tel.faultMessage != null -> "FAULT!"
                        tel.logicHigh != null -> if (tel.logicHigh) "1 (HI)" else "0 (LO)"
                        tel.motorRpm > 1.0 -> "${tel.motorRpm.roundToInt()} RPM"
                        else -> "${String.format("%.2f", tel.voltageDropV)}V | ${DomainSimulators.formatEng(tel.currentA, "A")}$tempSuffix"
                    }
                    val liveColor = when {
                        tel.isTrippedOrFault -> labColors.faultColor
                        tel.steadyStateTempC >= 120.0 -> labColors.faultColor
                        tel.logicHigh == true -> labColors.logicHigh
                        else -> labColors.currentFlow
                    }
                    val liveLayout = textMeasurer.measure(
                        text = liveText,
                        style = TextStyle(
                            color = liveColor,
                            fontSize = telFontSp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        maxLines = 1
                    )
                    val tw = liveLayout.size.width.toFloat()
                    val th = liveLayout.size.height.toFloat()

                    val telCandidates = when {
                        isGround -> listOf(
                            Offset(cx - tw / 2f, labelRect.bottom + labelPadY + 2f),
                            Offset(cx + 0.78f * baseGridPx, cy - th / 2f)
                        )
                        isVertical -> listOf(
                            Offset(cx + halfBodyX + labelGap, cy + th * 0.25f),
                            Offset(cx - halfBodyX - labelGap - tw, cy + th * 0.25f),
                            Offset(cx + labelGap, cy + 1.25f * baseGridPx),
                            Offset(cx - labelGap - tw, cy + 1.25f * baseGridPx),
                            Offset(cx - tw / 2f, labelRect.bottom + labelPadY + 2f)
                        )
                        else -> listOf(
                            Offset(cx - tw / 2f, cy + halfBodyY + labelGap),
                            Offset(cx - tw / 2f, labelRect.top - th - labelPadY - 3f),
                            Offset(cx + halfBodyX + labelGap, cy + th * 0.2f),
                            Offset(cx - halfBodyX - labelGap - tw, cy + th * 0.2f),
                            Offset(cx - tw / 2f, cy + halfBodyY + labelGap * 2.2f + th * 1.4f)
                        )
                    }

                    val telPos = pickNonOverlappingTopLeft(
                        candidates = telCandidates,
                        w = tw,
                        h = th,
                        padX = labelPadX,
                        padY = labelPadY,
                        occupied = occupiedRects
                    )
                    val telRect = Rect(
                        telPos.x - labelPadX,
                        telPos.y - labelPadY,
                        telPos.x + tw + labelPadX,
                        telPos.y + th + labelPadY
                    )
                    drawRoundRect(
                        color = pillBg,
                        topLeft = Offset(telRect.left, telRect.top),
                        size = Size(telRect.width, telRect.height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawText(liveLayout, topLeft = telPos)
                    occupiedRects += telRect
                }
            }

            // 6. Draw Custom Wire Rail & Net Badges cleanly centered on segments
            pendingNetLabels.forEach { (mid, netName, wireColor) ->
                val layout = textMeasurer.measure(
                    text = netName,
                    style = TextStyle(
                        color = wireColor,
                        fontSize = netFontSp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    maxLines = 1
                )
                val nw = layout.size.width.toFloat()
                val nh = layout.size.height.toFloat()
                val netCandidates = listOf(
                    Offset(mid.x - nw / 2f, mid.y - nh - 6f),
                    Offset(mid.x - nw / 2f, mid.y + 6f),
                    Offset(mid.x + 8f, mid.y - nh / 2f),
                    Offset(mid.x - nw - 8f, mid.y - nh / 2f),
                    Offset(mid.x - nw / 2f, mid.y - nh / 2f)
                )
                val clearPos = netCandidates.firstOrNull { cand ->
                    val r = Rect(cand.x - labelPadX, cand.y - labelPadY, cand.x + nw + labelPadX, cand.y + nh + labelPadY)
                    occupiedRects.none { it.overlapsWithMargin(r, 2f) }
                } ?: pickNonOverlappingTopLeft(
                    candidates = netCandidates,
                    w = nw,
                    h = nh,
                    padX = labelPadX,
                    padY = labelPadY,
                    occupied = occupiedRects,
                    margin = 2f
                )
                val r = Rect(clearPos.x - labelPadX, clearPos.y - labelPadY, clearPos.x + nw + labelPadX, clearPos.y + nh + labelPadY)
                drawRoundRect(
                    color = pillBg,
                    topLeft = Offset(r.left, r.top),
                    size = Size(r.width, r.height),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = wireColor.copy(alpha = 0.65f),
                    topLeft = Offset(r.left, r.top),
                    size = Size(r.width, r.height),
                    cornerRadius = CornerRadius(5f, 5f),
                    style = Stroke(width = 1.1f)
                )
                drawText(layout, topLeft = clearPos)
                occupiedRects += r
            }

            // 7. Live DC Node Voltage Pill Badges (one concise pill per active electrical node)
            if (showLiveNodeLabels && simulationResult?.converged == true && baseGridPx >= 16f && activeNodeVoltages.isNotEmpty()) {
                val labeledNodeIds = mutableSetOf<Int>()
                wires.forEach { wire ->
                    val nodeId = wireNodes[wire.id] ?: return@forEach
                    if (nodeId == 0 || !labeledNodeIds.add(nodeId)) return@forEach
                    val vVal = activeNodeVoltages[nodeId] ?: return@forEach
                    if (!vVal.isFinite()) return@forEach
                    val poly = WireCrossoverHelper.buildWirePolyline(wire, comps)
                    if (poly.size < 2) return@forEach
                    val midGrid = WireStyleRegistry.longestSegmentMidpoint(poly) ?: poly[poly.size / 2]
                    val mid = toScreen(midGrid, baseGridPx, panOffset)
                    val nodeColor = when {
                        vVal > 0.05 -> labColors.voltagePositive
                        vVal < -0.05 -> labColors.voltageNegative
                        else -> labColors.groundColor
                    }
                    val nodeText = "N$nodeId ${DomainSimulators.formatEng(vVal, "V")}"
                    val layout = textMeasurer.measure(
                        text = nodeText,
                        style = TextStyle(
                            color = nodeColor,
                            fontSize = netFontSp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        maxLines = 1
                    )
                    val nw = layout.size.width.toFloat()
                    val nh = layout.size.height.toFloat()
                    val candidates = listOf(
                        Offset(mid.x - nw / 2f, mid.y - nh - 8f),
                        Offset(mid.x - nw / 2f, mid.y + 8f),
                        Offset(mid.x + 10f, mid.y - nh / 2f),
                        Offset(mid.x - nw - 10f, mid.y - nh / 2f)
                    )
                    val clearPos = candidates.firstOrNull { cand ->
                        val r = Rect(cand.x - labelPadX, cand.y - labelPadY, cand.x + nw + labelPadX, cand.y + nh + labelPadY)
                        occupiedRects.none { it.overlapsWithMargin(r, 3f) }
                    } ?: return@forEach
                    val r = Rect(clearPos.x - labelPadX, clearPos.y - labelPadY, clearPos.x + nw + labelPadX, clearPos.y + nh + labelPadY)
                    drawRoundRect(
                        color = pillBg,
                        topLeft = Offset(r.left, r.top),
                        size = Size(r.width, r.height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = nodeColor.copy(alpha = 0.72f),
                        topLeft = Offset(r.left, r.top),
                        size = Size(r.width, r.height),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 1.15f)
                    )
                    drawText(layout, topLeft = clearPos)
                    occupiedRects += r
                }
            }

            // 8. Marquee Multi-Select Box Overlay
            val mqStart = marqueeStartWorld
            val mqEnd = marqueeCurrentWorld
            if (mqStart != null && mqEnd != null) {
                val p1 = Offset(mqStart.x * baseGridPx + panOffset.x, mqStart.y * baseGridPx + panOffset.y)
                val p2 = Offset(mqEnd.x * baseGridPx + panOffset.x, mqEnd.y * baseGridPx + panOffset.y)
                val left = min(p1.x, p2.x)
                val top = min(p1.y, p2.y)
                val width = abs(p2.x - p1.x)
                val height = abs(p2.y - p1.y)
                drawRoundRect(
                    color = labColors.voltagePositive.copy(alpha = 0.14f),
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = labColors.voltagePositive.copy(alpha = 0.90f),
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(
                        width = 2.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                    )
                )
            }
        }
    }
}

private fun Rect.overlapsWithMargin(other: Rect, margin: Float): Boolean {
    return left < other.right + margin &&
        right + margin > other.left &&
        top < other.bottom + margin &&
        bottom + margin > other.top
}

private fun intersectionAreaWithMargin(a: Rect, b: Rect, margin: Float): Float {
    val ox = max(0f, min(a.right + margin, b.right + margin) - max(a.left, b.left))
    val oy = max(0f, min(a.bottom + margin, b.bottom + margin) - max(a.top, b.top))
    return ox * oy
}

private fun pickNonOverlappingTopLeft(
    candidates: List<Offset>,
    w: Float,
    h: Float,
    padX: Float,
    padY: Float,
    occupied: List<Rect>,
    margin: Float = 4f
): Offset {
    var bestCandidate = candidates.first()
    var minOverlapArea = Float.POSITIVE_INFINITY

    for (cand in candidates) {
        val r = Rect(cand.x - padX, cand.y - padY, cand.x + w + padX, cand.y + h + padY)
        var area = 0f
        for (occ in occupied) {
            if (r.overlapsWithMargin(occ, margin)) {
                area += intersectionAreaWithMargin(r, occ, margin)
            }
        }
        if (area <= 0.1f) {
            return cand
        }
        if (area < minOverlapArea) {
            minOverlapArea = area
            bestCandidate = cand
        }
    }
    return bestCandidate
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
