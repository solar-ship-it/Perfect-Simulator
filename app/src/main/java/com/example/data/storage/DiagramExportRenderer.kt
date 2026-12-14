package com.example.data.storage

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.BuildConfig
import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.ConnectivityEngine
import com.example.simulation.DomainSimulators
import com.example.simulation.SimulationResult
import com.example.ui.canvas.TerminalMarkings
import com.example.ui.canvas.TerminalPhaseKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class DiagramExportStyle(val label: String) {
    PRINT_LIGHT("Print White (Clean)"),
    BLUEPRINT_DARK("Blueprint Dark")
}

internal data class ExportPalette(
    val background: Int,
    val panelBg: Int,
    val border: Int,
    val gridMinor: Int,
    val gridMajor: Int,
    val strokePrimary: Int,
    val accent: Int,
    val wireNeutral: Int,
    val wirePositive: Int,
    val wireNegative: Int,
    val ground: Int,
    val fault: Int,
    val active: Int,
    val labelText: Int,
    val mutedText: Int,
    val annotation: Int,
    val pinFill: Int
) {
    companion object {
        fun forStyle(style: DiagramExportStyle): ExportPalette = when (style) {
            DiagramExportStyle.PRINT_LIGHT -> ExportPalette(
                background = Color.WHITE,
                panelBg = Color.rgb(248, 250, 252),
                border = Color.rgb(30, 41, 59),
                gridMinor = Color.rgb(241, 245, 249),
                gridMajor = Color.rgb(226, 232, 240),
                strokePrimary = Color.rgb(15, 23, 42),
                accent = Color.rgb(2, 132, 199),
                wireNeutral = Color.rgb(51, 65, 85),
                wirePositive = Color.rgb(3, 105, 161),
                wireNegative = Color.rgb(180, 83, 9),
                ground = Color.rgb(21, 128, 61),
                fault = Color.rgb(220, 38, 38),
                active = Color.rgb(22, 163, 74),
                labelText = Color.rgb(15, 23, 42),
                mutedText = Color.rgb(71, 85, 105),
                annotation = Color.rgb(180, 83, 9),
                pinFill = Color.rgb(100, 116, 139)
            )
            DiagramExportStyle.BLUEPRINT_DARK -> ExportPalette(
                background = Color.rgb(11, 15, 23),
                panelBg = Color.rgb(17, 24, 39),
                border = Color.rgb(56, 189, 248),
                gridMinor = Color.rgb(22, 30, 46),
                gridMajor = Color.rgb(33, 46, 70),
                strokePrimary = Color.rgb(226, 232, 240),
                accent = Color.rgb(56, 189, 248),
                wireNeutral = Color.rgb(148, 163, 184),
                wirePositive = Color.rgb(0, 212, 255),
                wireNegative = Color.rgb(255, 159, 28),
                ground = Color.rgb(52, 211, 153),
                fault = Color.rgb(248, 113, 113),
                active = Color.rgb(74, 222, 128),
                labelText = Color.rgb(241, 245, 249),
                mutedText = Color.rgb(148, 163, 184),
                annotation = Color.rgb(251, 191, 36),
                pinFill = Color.rgb(148, 163, 184)
            )
        }
    }
}

internal object DiagramExportRenderer {

    fun buildWirePolyline(wire: WireSegment, comps: List<PlacedComponent>): List<GridPoint> {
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
        return if (abs(start.x - end.x) < 0.05f || abs(start.y - end.y) < 0.05f) {
            listOf(start, end)
        } else {
            val midX = ((start.x + end.x) / 2f).roundToInt().toFloat()
            listOf(start, GridPoint(midX, start.y), GridPoint(midX, end.y), end)
        }
    }

    fun formatPrimaryParamsSummary(comp: PlacedComponent, spec: ComponentSpec, maxItems: Int = 2): String {
        val items = mutableListOf<String>()
        spec.parameters.filter { it.options.isEmpty() }.take(maxItems).forEach { p ->
            val v = comp.getParam(p.key, p.defaultValue)
            items += if (p.unit.isNotEmpty()) DomainSimulators.formatEng(v, p.unit) else String.format(Locale.US, "%.2g", v)
        }
        spec.parameters.filter { it.options.isNotEmpty() }.take(1).forEach { p ->
            val opt = comp.getStringParam(p.key, p.defaultOption)
            if (opt.isNotBlank()) items += opt
        }
        return items.joinToString(" • ")
    }

    fun drawSchematicSheet(
        canvas: Canvas,
        project: CircuitProject,
        sheetId: String,
        result: SimulationResult?,
        bounds: RectF,
        exportStyle: DiagramExportStyle,
        includeTitleBlock: Boolean = true
    ) {
        val pal = ExportPalette.forStyle(exportStyle)
        val comps = project.components.filter { it.sheetId == sheetId }
        val wires = project.wires.filter { it.sheetId == sheetId }
        val annotations = project.annotations.filter { it.sheetId == sheetId }
        val sheetName = project.sheets.firstOrNull { it.id == sheetId }?.name ?: "Main Sheet"

        val bgPaint = Paint().apply { color = pal.background; style = Paint.Style.FILL }
        canvas.drawRect(bounds, bgPaint)

        val titleBlockH = if (includeTitleBlock) (bounds.height() * 0.13f).coerceIn(58f, 118f) else 0f
        val frameMargin = (min(bounds.width(), bounds.height()) * 0.015f).coerceIn(8f, 20f)
        val schematicRect = RectF(
            bounds.left + frameMargin,
            bounds.top + frameMargin,
            bounds.right - frameMargin,
            bounds.bottom - frameMargin - titleBlockH
        )

        // Outer engineering frame
        val framePaint = Paint().apply {
            color = pal.border
            style = Paint.Style.STROKE
            strokeWidth = (bounds.width() * 0.0018f).coerceIn(1.2f, 3.2f)
            isAntiAlias = true
        }
        canvas.drawRect(
            bounds.left + frameMargin * 0.5f,
            bounds.top + frameMargin * 0.5f,
            bounds.right - frameMargin * 0.5f,
            bounds.bottom - frameMargin * 0.5f,
            framePaint
        )

        // Compute world bounding box
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        comps.forEach { c ->
            minX = min(minX, c.x - 2.6f)
            maxX = max(maxX, c.x + 2.6f)
            minY = min(minY, c.y - 2.4f)
            maxY = max(maxY, c.y + 2.4f)
            val spec = ComponentLibraryRegistry.findByTypeId(c.typeId)
            spec?.pins?.forEach { p ->
                val wp = c.getPinWorldPosition(p)
                minX = min(minX, wp.x - 1.2f)
                maxX = max(maxX, wp.x + 1.2f)
                minY = min(minY, wp.y - 1.2f)
                maxY = max(maxY, wp.y + 1.2f)
            }
        }
        wires.forEach { w ->
            buildWirePolyline(w, comps).forEach { pt ->
                minX = min(minX, pt.x - 1.0f)
                maxX = max(maxX, pt.x + 1.0f)
                minY = min(minY, pt.y - 1.0f)
                maxY = max(maxY, pt.y + 1.0f)
            }
        }
        annotations.forEach { a ->
            minX = min(minX, a.x - 0.5f)
            maxX = max(maxX, a.x + max(6f, a.text.length * 0.35f))
            minY = min(minY, a.y - 1.0f)
            maxY = max(maxY, a.y + 1.2f)
        }

        if (!minX.isFinite() || comps.isEmpty()) {
            val emptyPaint = Paint().apply {
                color = pal.mutedText
                textSize = (schematicRect.height() * 0.05f).coerceIn(14f, 34f)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText(
                "No components placed on '$sheetName'",
                schematicRect.centerX(),
                schematicRect.centerY(),
                emptyPaint
            )
            if (includeTitleBlock) {
                drawTitleBlock(canvas, project, sheetName, result, bounds, frameMargin, titleBlockH, pal)
            }
            return
        }

        val worldW = (maxX - minX).coerceAtLeast(8f)
        val worldH = (maxY - minY).coerceAtLeast(6f)
        val pad = min(schematicRect.width(), schematicRect.height()) * 0.04f
        val availW = (schematicRect.width() - pad * 2f).coerceAtLeast(40f)
        val availH = (schematicRect.height() - pad * 2f).coerceAtLeast(40f)
        val gridPx = min(availW / worldW, availH / worldH).coerceIn(8f, 64f)

        val drawnW = worldW * gridPx
        val drawnH = worldH * gridPx
        val offsetX = schematicRect.left + (schematicRect.width() - drawnW) / 2f - minX * gridPx
        val offsetY = schematicRect.top + (schematicRect.height() - drawnH) / 2f - minY * gridPx

        canvas.save()
        canvas.clipRect(schematicRect)

        // Subtle engineering grid inside schematic viewport
        drawExportGrid(canvas, schematicRect, gridPx, offsetX, offsetY, pal)

        val activeSample = result?.timeSeries?.lastOrNull()
        val nodeVoltages = activeSample?.nodeVoltages ?: result?.nodeVoltages ?: emptyMap()
        val telemetry = activeSample?.componentStates ?: result?.telemetry ?: emptyMap()
        val wireNodes = result?.netlist?.wireToNode ?: emptyMap()

        // 1. Draw Wires + Net/Node Voltage Labels + Junction Dots
        val wireStrokeW = (gridPx * 0.10f).coerceIn(1.5f, 4.5f)
        val wirePaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = wireStrokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }
        val netLabelPaint = Paint().apply {
            textSize = (gridPx * 0.34f).coerceIn(7.5f, 16f)
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }

        val pointCounts = mutableMapOf<Pair<Int, Int>, Int>()
        val labeledNodes = mutableSetOf<Int>()

        wires.forEach { wire ->
            val poly = buildWirePolyline(wire, comps)
            if (poly.size < 2) return@forEach

            poly.forEach { pt ->
                val key = (pt.x * 4).roundToInt() to (pt.y * 4).roundToInt()
                pointCounts[key] = (pointCounts[key] ?: 0) + 1
            }

            val nodeId = wireNodes[wire.id]
            val nodeV = if (nodeId != null) nodeVoltages[nodeId] else null
            wirePaint.color = when {
                wire.colorArgb != null -> wire.colorArgb.toInt()
                nodeId == 0 -> pal.ground
                nodeV != null && nodeV > 0.5 -> pal.wirePositive
                nodeV != null && nodeV < -0.5 -> pal.wireNegative
                else -> pal.wireNeutral
            }

            val path = Path()
            path.moveTo(poly.first().x * gridPx + offsetX, poly.first().y * gridPx + offsetY)
            for (i in 1 until poly.size) {
                path.lineTo(poly[i].x * gridPx + offsetX, poly[i].y * gridPx + offsetY)
            }
            canvas.drawPath(path, wirePaint)

            val midPt = WireStyleRegistry.longestSegmentMidpoint(poly) ?: poly[poly.size / 2]
            val mx = midPt.x * gridPx + offsetX
            val my = midPt.y * gridPx + offsetY

            val badgeParts = mutableListOf<String>()
            if (wire.netName.isNotBlank()) badgeParts += wire.netName
            if (nodeId != null && nodeId > 0 && nodeV != null && labeledNodes.add(nodeId)) {
                badgeParts += "N$nodeId:${String.format(Locale.US, "%.1f", nodeV)}V"
            }
            if (badgeParts.isNotEmpty()) {
                val badgeText = badgeParts.joinToString(" ")
                netLabelPaint.color = wirePaint.color
                val tw = netLabelPaint.measureText(badgeText)
                val th = netLabelPaint.textSize
                val padX = gridPx * 0.12f
                val padY = gridPx * 0.08f
                val tx = mx - tw * 0.5f
                val ty = my - gridPx * 0.22f
                val pillRect = RectF(tx - padX, ty - th - padY * 0.4f, tx + tw + padX, ty + padY)
                val pillBgPaint = Paint().apply {
                    color = Color.argb(232, Color.red(pal.background), Color.green(pal.background), Color.blue(pal.background))
                    style = Paint.Style.FILL
                    isAntiAlias = true
                }
                val pillStrokePaint = Paint().apply {
                    color = wirePaint.color
                    alpha = 175
                    style = Paint.Style.STROKE
                    strokeWidth = (gridPx * 0.03f).coerceIn(0.8f, 1.8f)
                    isAntiAlias = true
                }
                canvas.drawRoundRect(pillRect, 4f, 4f, pillBgPaint)
                canvas.drawRoundRect(pillRect, 4f, 4f, pillStrokePaint)
                canvas.drawText(badgeText, tx, ty, netLabelPaint)
            }
        }

        // Junction dots
        val junctionPaint = Paint().apply { color = pal.wirePositive; style = Paint.Style.FILL; isAntiAlias = true }
        pointCounts.forEach { (k, count) ->
            if (count >= 3) {
                val jx = (k.first / 4f) * gridPx + offsetX
                val jy = (k.second / 4f) * gridPx + offsetY
                canvas.drawCircle(jx, jy, (gridPx * 0.16f).coerceIn(2.6f, 6.5f), junctionPaint)
            }
        }

        // 2. Draw Components, Symbols, Pin Names, Labels, Values & Telemetry
        val refPaint = Paint().apply {
            textSize = (gridPx * 0.36f).coerceIn(8f, 18f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val paramPaint = Paint().apply {
            textSize = (gridPx * 0.29f).coerceIn(7f, 14f)
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val pinDotPaint = Paint().apply { color = pal.pinFill; style = Paint.Style.FILL; isAntiAlias = true }
        val pinNamePaint = Paint().apply {
            color = pal.mutedText
            textSize = (gridPx * 0.25f).coerceIn(6.5f, 12.5f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        val pinPillFillPaint = Paint().apply {
            color = Color.argb(232, Color.red(pal.background), Color.green(pal.background), Color.blue(pal.background))
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val pinPillBorderPaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = (gridPx * 0.03f).coerceIn(0.8f, 1.8f)
            isAntiAlias = true
        }
        val isDarkExport = exportStyle == DiagramExportStyle.BLUEPRINT_DARK

        comps.forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
            val cx = comp.x * gridPx + offsetX
            val cy = comp.y * gridPx + offsetY
            val tel = telemetry[comp.instanceId]
            val isFault = tel?.isTrippedOrFault == true
            val isConducting = tel?.isConducting == true
            val isClosed = DiagramSwitchHelper.isElectricallyClosed(comp)
            val isSourceEnabled = DiagramSwitchHelper.isSourceEnabled(comp)
            val ledIntensity = tel?.ledBrightness ?: 0f
            val logicHigh = tel?.logicHigh

            val baseCompColor = when {
                isFault -> pal.fault
                comp.customColorArgb != null -> comp.customColorArgb.toInt()
                else -> pal.strokePrimary
            }
            val compColor = if (!isSourceEnabled) {
                Color.argb(110, Color.red(baseCompColor), Color.green(baseCompColor), Color.blue(baseCompColor))
            } else {
                baseCompColor
            }

            canvas.save()
            canvas.translate(cx, cy)
            drawAndroidComponentSymbol(
                canvas = canvas,
                spec = spec,
                placed = comp,
                u = gridPx,
                standard = project.symbolStandard,
                effectiveColor = compColor,
                pal = pal,
                isConducting = isConducting,
                isFault = isFault,
                isSwitchClosed = isClosed,
                ledIntensity = ledIntensity,
                logicHigh = logicHigh,
                isSourceEnabled = isSourceEnabled
            )
            canvas.restore()

            // Pins & pin labels (always show power source L1/L2/L3/N/L + multi-pin terminals)
            val isSourceMarked = TerminalMarkings.isPowerSourceForMarking(comp)
            spec.pins.forEach { pin ->
                val wp = comp.getPinWorldPosition(pin)
                val px = wp.x * gridPx + offsetX
                val py = wp.y * gridPx + offsetY
                canvas.drawCircle(px, py, (gridPx * 0.11f).coerceIn(1.8f, 4.5f), pinDotPaint)
                val pinLabel = TerminalMarkings.resolveDisplayPinLabel(
                    comp = comp,
                    spec = spec,
                    pin = pin,
                    gridPx = gridPx,
                    alwaysShowThresholdPx = 10f
                )
                if (pinLabel != null) {
                    val dx = px - cx
                    val dy = py - cy
                    val phaseKind = TerminalMarkings.classifyPhase(pinLabel)
                    pinNamePaint.color = when (phaseKind) {
                        TerminalPhaseKind.L1 -> if (isDarkExport) Color.rgb(248, 113, 113) else Color.rgb(220, 38, 38)
                        TerminalPhaseKind.L2 -> if (isDarkExport) Color.rgb(251, 191, 36) else Color.rgb(217, 119, 6)
                        TerminalPhaseKind.L3 -> if (isDarkExport) Color.rgb(56, 189, 248) else Color.rgb(2, 132, 199)
                        TerminalPhaseKind.NEUTRAL -> if (isDarkExport) Color.rgb(203, 213, 225) else Color.rgb(51, 65, 85)
                        TerminalPhaseKind.OTHER -> pal.mutedText
                    }
                    val fm = pinNamePaint.fontMetrics
                    val th = fm.descent - fm.ascent
                    val tw = pinNamePaint.measureText(pinLabel)
                    val padX = (gridPx * 0.08f).coerceIn(1.8f, 4.5f)
                    val padY = (gridPx * 0.04f).coerceIn(1.0f, 2.5f)
                    val gap = (gridPx * 0.14f).coerceIn(2.5f, 7f)

                    val (left, top) = when {
                        dx > 0.5f * gridPx && abs(dx) >= abs(dy) -> {
                            (px - gap - tw - padX) to (py - th / 2f)
                        }
                        dx < -0.5f * gridPx && abs(dx) >= abs(dy) -> {
                            (px + gap + padX) to (py - th / 2f)
                        }
                        dy < -0.5f * gridPx -> {
                            (px + gap + padX) to (py - th - padY - (gridPx * 0.05f).coerceIn(1.5f, 4f))
                        }
                        dy > 0.5f * gridPx -> {
                            (px + gap + padX) to (py + (gridPx * 0.07f).coerceIn(2f, 5f) + padY)
                        }
                        else -> {
                            (px + gap) to (py - th - padY)
                        }
                    }

                    val pillRect = RectF(left - padX, top - padY, left + tw + padX, top + th + padY)
                    canvas.drawRoundRect(pillRect, 3.5f, 3.5f, pinPillFillPaint)
                    if (isSourceMarked) {
                        val c = pinNamePaint.color
                        pinPillBorderPaint.color = Color.argb(115, Color.red(c), Color.green(c), Color.blue(c))
                        canvas.drawRoundRect(pillRect, 3.5f, 3.5f, pinPillBorderPaint)
                    }
                    pinNamePaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(pinLabel, left, top - fm.ascent, pinNamePaint)
                }
            }

            // RefDes / Custom label + primary parameter values above component
            val titleLabel = if (comp.customLabel.isNotBlank() && comp.customLabel != comp.refDes) {
                "${comp.refDes} (${comp.customLabel})"
            } else {
                comp.refDes
            }
            val valSummary = formatPrimaryParamsSummary(comp, spec)
            refPaint.color = if (isFault) pal.fault else pal.labelText
            val paramLineY = cy - 1.18f * gridPx
            val headerY = if (valSummary.isNotEmpty()) paramLineY - paramPaint.textSize * 1.18f else paramLineY
            canvas.drawText(titleLabel, cx, headerY, refPaint)

            if (valSummary.isNotEmpty()) {
                paramPaint.color = pal.accent
                canvas.drawText(valSummary, cx, paramLineY, paramPaint)
            }

            // Live / Solved Telemetry below component
            if (tel != null && result?.converged == true) {
                val telStr = when {
                    tel.faultMessage != null -> "FAULT: ${tel.faultMessage}"
                    tel.logicHigh != null -> if (tel.logicHigh) "LOGIC: 1 (HI)" else "LOGIC: 0 (LO)"
                    tel.motorRpm > 1.0 -> "${tel.motorRpm.roundToInt()} RPM | ${DomainSimulators.formatEng(tel.powerWatts, "W")}"
                    else -> "${String.format(Locale.US, "%.2f", tel.voltageDropV)}V • ${DomainSimulators.formatEng(tel.currentA, "A")} • ${DomainSimulators.formatEng(tel.powerWatts, "W")}"
                }
                paramPaint.color = when {
                    isFault -> pal.fault
                    logicHigh == true -> pal.active
                    else -> pal.ground
                }
                canvas.drawText(telStr, cx, cy + 1.32f * gridPx + paramPaint.textSize, paramPaint)
            }

            // Controllable ON/OFF or changeover badge on exported sheet
            if (DiagramSwitchHelper.isControllable(comp)) {
                val badgeText = DiagramSwitchHelper.stateBadgeText(comp)
                val isOn = DiagramSwitchHelper.isOnOrActive(comp)
                pinNamePaint.color = if (isOn) pal.active else pal.fault
                pinNamePaint.textAlign = Paint.Align.LEFT
                canvas.drawText("[$badgeText]", cx + 1.05f * gridPx, cy - 0.65f * gridPx, pinNamePaint)
            }
        }

        // 3. Draw Annotations
        val annPaint = Paint().apply {
            textSize = (gridPx * 0.42f).coerceIn(9f, 20f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        annotations.forEach { ann ->
            annPaint.color = ann.colorArgb?.toInt() ?: pal.annotation
            canvas.drawText(ann.text, ann.x * gridPx + offsetX, ann.y * gridPx + offsetY, annPaint)
        }

        canvas.restore()

        // 4. Title Block
        if (includeTitleBlock) {
            drawTitleBlock(canvas, project, sheetName, result, bounds, frameMargin, titleBlockH, pal)
        }
    }

    private fun drawExportGrid(
        canvas: Canvas,
        rect: RectF,
        gridPx: Float,
        offsetX: Float,
        offsetY: Float,
        pal: ExportPalette
    ) {
        val minorPaint = Paint().apply { color = pal.gridMinor; strokeWidth = 0.8f }
        val majorPaint = Paint().apply { color = pal.gridMajor; strokeWidth = 1.2f }
        val step = if (gridPx < 14f) 2 else 1

        val minCol = ((rect.left - offsetX) / gridPx).toInt() - 1
        val maxCol = ((rect.right - offsetX) / gridPx).toInt() + 1
        for (col in minCol..maxCol step step) {
            val x = col * gridPx + offsetX
            if (x in rect.left..rect.right) {
                canvas.drawLine(x, rect.top, x, rect.bottom, if (col % 5 == 0) majorPaint else minorPaint)
            }
        }
        val minRow = ((rect.top - offsetY) / gridPx).toInt() - 1
        val maxRow = ((rect.bottom - offsetY) / gridPx).toInt() + 1
        for (row in minRow..maxRow step step) {
            val y = row * gridPx + offsetY
            if (y in rect.top..rect.bottom) {
                canvas.drawLine(rect.left, y, rect.right, y, if (row % 5 == 0) majorPaint else minorPaint)
            }
        }
    }

    private fun drawTitleBlock(
        canvas: Canvas,
        project: CircuitProject,
        sheetName: String,
        result: SimulationResult?,
        bounds: RectF,
        margin: Float,
        titleBlockH: Float,
        pal: ExportPalette
    ) {
        val left = bounds.left + margin * 0.5f
        val right = bounds.right - margin * 0.5f
        val bottom = bounds.bottom - margin * 0.5f
        val top = bottom - titleBlockH

        val fillPaint = Paint().apply { color = pal.panelBg; style = Paint.Style.FILL }
        val linePaint = Paint().apply {
            color = pal.border
            style = Paint.Style.STROKE
            strokeWidth = (bounds.width() * 0.0014f).coerceIn(1.0f, 2.5f)
        }
        canvas.drawRect(left, top, right, bottom, fillPaint)
        canvas.drawRect(left, top, right, bottom, linePaint)

        val w = right - left
        val col1 = left + w * 0.44f
        val col2 = left + w * 0.74f
        canvas.drawLine(col1, top, col1, bottom, linePaint)
        canvas.drawLine(col2, top, col2, bottom, linePaint)

        val padX = (w * 0.012f).coerceIn(8f, 20f)
        val titleSize = (titleBlockH * 0.24f).coerceIn(10f, 24f)
        val bodySize = (titleBlockH * 0.17f).coerceIn(7.5f, 17f)

        val hPaint = Paint().apply {
            color = pal.strokePrimary
            textSize = titleSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bPaint = Paint().apply {
            color = pal.mutedText
            textSize = bodySize
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }
        val accPaint = Paint().apply {
            color = pal.accent
            textSize = bodySize
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }

        // Col 1: Project + Sheet + Description
        canvas.drawText(project.name.take(46), left + padX, top + titleBlockH * 0.34f, hPaint)
        canvas.drawText("Sheet: $sheetName  |  Category: ${project.folder}", left + padX, top + titleBlockH * 0.61f, bPaint)
        canvas.drawText(project.description.take(72), left + padX, top + titleBlockH * 0.86f, bPaint)

        // Col 2: Electrical Summary
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        canvas.drawText("STD: ${project.symbolStandard.label}  |  PARTS: ${project.components.size}  |  WIRES: ${project.wires.size}", col1 + padX, top + titleBlockH * 0.34f, accPaint)
        val simText = if (result != null && result.converged) {
            "SIM: ${result.mode.shortName} OK  |  Pin=${DomainSimulators.formatEng(result.totalInputPowerW, "W")}  Pout=${DomainSimulators.formatEng(result.totalDissipatedPowerW, "W")}"
        } else if (result != null) {
            "SIM: ${result.mode.shortName} DID NOT CONVERGE"
        } else {
            "SIM: Not Executed Yet (Schematic Only)"
        }
        canvas.drawText(simText, col1 + padX, top + titleBlockH * 0.61f, bPaint)
        val drcCnt = result?.drcIssues?.size ?: ConnectivityEngine.compile(project).drcIssues.size
        canvas.drawText("NODES: ${result?.netlist?.nodeCount ?: "-"}  |  DRC ITEMS: $drcCnt", col1 + padX, top + titleBlockH * 0.86f, bPaint)

        // Col 3: Tool & Date
        canvas.drawText("PERFECT SIMULATOR", col2 + padX, top + titleBlockH * 0.36f, hPaint)
        canvas.drawText("EXPORTED: $dateStr", col2 + padX, top + titleBlockH * 0.62f, bPaint)
        val effStr = if (result != null && result.converged) "EFF: ${String.format(Locale.US, "%.1f%%", result.efficiencyPercent)}" else "REV ${BuildConfig.VERSION_NAME}"
        canvas.drawText(effStr, col2 + padX, top + titleBlockH * 0.86f, accPaint)
    }

    private fun drawAndroidComponentSymbol(
        canvas: Canvas,
        spec: ComponentSpec,
        placed: PlacedComponent,
        u: Float,
        standard: SymbolStandard,
        effectiveColor: Int,
        pal: ExportPalette,
        isConducting: Boolean,
        isFault: Boolean,
        isSwitchClosed: Boolean,
        ledIntensity: Float,
        logicHigh: Boolean?,
        isSourceEnabled: Boolean = true
    ) {
        val sw = (u * 0.085f).coerceAtLeast(1.6f)
        val strokePaint = Paint().apply {
            color = effectiveColor
            style = Paint.Style.STROKE
            strokeWidth = sw
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }
        val accentStroke = Paint(strokePaint).apply { color = pal.accent }
        val activeStroke = Paint(strokePaint).apply { color = pal.active }
        val fillAccent = Paint().apply { color = pal.accent; style = Paint.Style.FILL; isAntiAlias = true }
        val fillEffective = Paint().apply { color = effectiveColor; style = Paint.Style.FILL; isAntiAlias = true }

        canvas.save()
        canvas.rotate(placed.rotationDeg)
        canvas.scale(if (placed.mirrorX) -1f else 1f, if (placed.mirrorY) -1f else 1f)

        // Terminal leads
        if (spec.symbolShape != SymbolShape.JUNCTION && spec.symbolShape != SymbolShape.WIRE_LABEL) {
            spec.pins.forEach { pin ->
                val px = pin.localX * u
                val py = pin.localY * u
                val lx = when {
                    pin.localX <= -1.5f -> -0.9f * u
                    pin.localX >= 1.5f -> 0.9f * u
                    else -> px
                }
                val ly = when {
                    pin.localY <= -1.5f -> -0.9f * u
                    pin.localY >= 1.5f -> 0.9f * u
                    else -> py
                }
                canvas.drawLine(px, py, lx, ly, strokePaint)
                if ((spec.symbolShape == SymbolShape.THREE_PHASE_SOURCE || spec.typeId == "gen_sync") &&
                    abs(pin.localX) >= 1.5f && abs(pin.localY) >= 0.8f
                ) {
                    val rimX = if (pin.localX > 0f) 0.64f * u else -0.64f * u
                    val rimY = if (pin.localY > 0f) 0.64f * u else -0.64f * u
                    canvas.drawLine(lx, ly, rimX, rimY, strokePaint)
                }
            }
        }

        when (spec.symbolShape) {
            SymbolShape.RESISTOR, SymbolShape.VAR_RESISTOR, SymbolShape.THERMISTOR_LDR, SymbolShape.MOV -> {
                if (standard == SymbolStandard.IEC) {
                    canvas.drawRect(-0.9f * u, -0.35f * u, 0.9f * u, 0.35f * u, strokePaint)
                } else {
                    val p = Path().apply {
                        moveTo(-0.9f * u, 0f)
                        lineTo(-0.7f * u, -0.36f * u)
                        lineTo(-0.42f * u, 0.36f * u)
                        lineTo(-0.14f * u, -0.36f * u)
                        lineTo(0.14f * u, 0.36f * u)
                        lineTo(0.42f * u, -0.36f * u)
                        lineTo(0.7f * u, 0.36f * u)
                        lineTo(0.9f * u, 0f)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                if (spec.symbolShape == SymbolShape.VAR_RESISTOR || spec.symbolShape == SymbolShape.THERMISTOR_LDR) {
                    canvas.drawLine(-0.7f * u, 0.65f * u, 0.7f * u, -0.65f * u, accentStroke)
                    canvas.drawLine(0.7f * u, -0.65f * u, 0.45f * u, -0.65f * u, accentStroke)
                    canvas.drawLine(0.7f * u, -0.65f * u, 0.7f * u, -0.4f * u, accentStroke)
                }
                if (spec.symbolShape == SymbolShape.MOV) {
                    canvas.drawLine(-0.7f * u, -0.6f * u, 0.7f * u, 0.6f * u, accentStroke)
                }
            }

            SymbolShape.POTENTIOMETER -> {
                canvas.drawRect(-0.9f * u, -0.32f * u, 0.9f * u, 0.32f * u, strokePaint)
                val wiperRatio = (placed.getParam("wiperPos", 50.0) / 100.0).toFloat().coerceIn(0.05f, 0.95f)
                val wx = (-0.8f + wiperRatio * 1.6f) * u
                canvas.drawLine(0f, -1.0f * u, wx, -0.32f * u, accentStroke)
                canvas.drawCircle(wx, -0.35f * u, sw * 1.4f, fillAccent)
            }

            SymbolShape.CAPACITOR, SymbolShape.POLARIZED_CAP -> {
                canvas.drawLine(-0.9f * u, 0f, -0.18f * u, 0f, strokePaint)
                canvas.drawLine(0.18f * u, 0f, 0.9f * u, 0f, strokePaint)
                val platePaint = Paint(strokePaint).apply { strokeWidth = sw * 1.3f }
                canvas.drawLine(-0.18f * u, -0.65f * u, -0.18f * u, 0.65f * u, platePaint)
                if (spec.symbolShape == SymbolShape.POLARIZED_CAP) {
                    val arc = Path().apply {
                        moveTo(0.32f * u, -0.65f * u)
                        quadTo(0.06f * u, 0f, 0.32f * u, 0.65f * u)
                    }
                    canvas.drawPath(arc, strokePaint)
                    canvas.drawLine(-0.65f * u, -0.45f * u, -0.45f * u, -0.45f * u, accentStroke)
                    canvas.drawLine(-0.55f * u, -0.55f * u, -0.55f * u, -0.35f * u, accentStroke)
                } else {
                    canvas.drawLine(0.18f * u, -0.65f * u, 0.18f * u, 0.65f * u, platePaint)
                }
            }

            SymbolShape.INDUCTOR -> {
                val p = Path().apply {
                    moveTo(-0.9f * u, 0f)
                    for (i in 0 until 4) {
                        val sx = (-0.9f + i * 0.45f) * u
                        val mx = sx + 0.225f * u
                        val ex = sx + 0.45f * u
                        quadTo(mx, -0.65f * u, ex, 0f)
                    }
                }
                canvas.drawPath(p, strokePaint)
            }

            SymbolShape.TRANSFORMER, SymbolShape.AUTOTRANSFORMER -> {
                for (i in 0 until 3) {
                    val cy = (-0.6f + i * 0.6f) * u
                    canvas.drawArc(RectF(-0.85f * u, cy - 0.3f * u, -0.3f * u, cy + 0.3f * u), -90f, 180f, false, strokePaint)
                    canvas.drawArc(RectF(0.3f * u, cy - 0.3f * u, 0.85f * u, cy + 0.3f * u), 90f, 180f, false, strokePaint)
                }
                canvas.drawLine(-0.1f * u, -0.8f * u, -0.1f * u, 0.8f * u, accentStroke)
                canvas.drawLine(0.1f * u, -0.8f * u, 0.1f * u, 0.8f * u, accentStroke)
            }

            SymbolShape.FUSE -> {
                canvas.drawRect(-0.8f * u, -0.3f * u, 0.8f * u, 0.3f * u, strokePaint)
                if (!isFault) {
                    canvas.drawLine(-0.9f * u, 0f, 0.9f * u, 0f, strokePaint)
                } else {
                    val fPaint = Paint(strokePaint).apply { color = pal.fault }
                    canvas.drawLine(-0.9f * u, 0f, -0.25f * u, -0.15f * u, fPaint)
                    canvas.drawLine(0.25f * u, 0.15f * u, 0.9f * u, 0f, fPaint)
                }
            }

            SymbolShape.SWITCH, SymbolShape.PUSH_BUTTON, SymbolShape.BREAKER, SymbolShape.PROTECTION_BREAKER -> {
                if (spec.typeId == "switch_spdt" || spec.typeId == "ats_changeover") {
                    val isAts = spec.typeId == "ats_changeover"
                    val sel = placed.getParam("position", placed.getParam("sourceSelect", 0.0)) >= 0.5
                    val comX = if (isAts) 0.9f * u else -0.9f * u
                    val tX = if (isAts) -0.9f * u else 0.9f * u
                    if (isAts) {
                        canvas.drawRect(-0.6f * u, -0.75f * u, 0.6f * u, 0.75f * u, strokePaint)
                    }
                    canvas.drawCircle(comX, 0f, sw * 1.3f, fillEffective)
                    canvas.drawCircle(tX, -1f * u, sw * 1.3f, fillEffective)
                    canvas.drawCircle(tX, 1f * u, sw * 1.3f, fillEffective)
                    canvas.drawLine(comX, 0f, tX, if (!sel) -1f * u else 1f * u, activeStroke)
                } else {
                    canvas.drawCircle(-0.8f * u, 0f, sw * 1.3f, fillEffective)
                    canvas.drawCircle(0.8f * u, 0f, sw * 1.3f, fillEffective)
                    val bladePaint = Paint(strokePaint).apply {
                        strokeWidth = sw * 1.25f
                        color = when {
                            isFault -> pal.fault
                            isSwitchClosed -> pal.active
                            else -> effectiveColor
                        }
                    }
                    if (isSwitchClosed && !isFault) {
                        canvas.drawLine(-0.8f * u, 0f, 0.8f * u, 0f, bladePaint)
                    } else {
                        canvas.drawLine(-0.8f * u, 0f, 0.65f * u, -0.65f * u, bladePaint)
                    }
                    if (spec.symbolShape == SymbolShape.BREAKER || spec.symbolShape == SymbolShape.PROTECTION_BREAKER) {
                        canvas.drawRect(-0.5f * u, -0.75f * u, 0.5f * u, 0.35f * u, strokePaint)
                    }
                }
            }

            SymbolShape.RELAY -> {
                canvas.drawRect(-0.9f * u, -0.9f * u, 0.9f * u, 0.9f * u, strokePaint)
                val cPaint = if (isConducting) activeStroke else strokePaint
                canvas.drawRect(-0.7f * u, -0.45f * u, -0.15f * u, 0.45f * u, cPaint)
                canvas.drawLine(-0.7f * u, 0.45f * u, -0.15f * u, -0.45f * u, cPaint)
                if (spec.typeId == "timer_relay") {
                    canvas.drawCircle(0.35f * u, -0.45f * u, 0.25f * u, accentStroke)
                    canvas.drawLine(0.35f * u, -0.45f * u, 0.35f * u, -0.6f * u, accentStroke)
                    canvas.drawLine(0.35f * u, -0.45f * u, 0.48f * u, -0.45f * u, accentStroke)
                }
                val endX = if (isConducting) 0.7f * u else 0.4f * u
                val endY = if (isConducting) -0.45f * u else -0.1f * u
                canvas.drawLine(0.7f * u, 0.45f * u, endX, endY, activeStroke)
            }

            SymbolShape.GROUND, SymbolShape.EARTH, SymbolShape.NEUTRAL -> {
                canvas.drawLine(0f, -1f * u, 0f, 0f, strokePaint)
                canvas.drawLine(-0.65f * u, 0f, 0.65f * u, 0f, strokePaint)
                canvas.drawLine(-0.42f * u, 0.3f * u, 0.42f * u, 0.3f * u, strokePaint)
                canvas.drawLine(-0.18f * u, 0.6f * u, 0.18f * u, 0.6f * u, strokePaint)
            }

            SymbolShape.JUNCTION -> {
                canvas.drawCircle(0f, 0f, sw * 2.1f, fillAccent)
            }

            SymbolShape.TERMINAL_BLOCK -> {
                canvas.drawRect(-0.85f * u, -0.45f * u, 0.85f * u, 0.45f * u, strokePaint)
                canvas.drawCircle(-0.4f * u, 0f, sw * 1.5f, accentStroke)
                canvas.drawCircle(0.4f * u, 0f, sw * 1.5f, accentStroke)
            }

            SymbolShape.DC_SOURCE, SymbolShape.BATTERY -> {
                canvas.drawCircle(0f, 0f, 0.9f * u, strokePaint)
                canvas.drawLine(-0.4f * u, -0.25f * u, 0.4f * u, -0.25f * u, accentStroke)
                canvas.drawLine(-0.22f * u, 0.25f * u, 0.22f * u, 0.25f * u, strokePaint)
                canvas.drawLine(-0.15f * u, -0.58f * u, 0.15f * u, -0.58f * u, accentStroke)
                canvas.drawLine(0f, -0.73f * u, 0f, -0.43f * u, accentStroke)
            }

            SymbolShape.THREE_PHASE_SOURCE -> {
                canvas.drawCircle(0f, 0f, 0.9f * u, strokePaint)
                val badgePaint = Paint().apply {
                    color = effectiveColor
                    textSize = (u * 0.42f).coerceIn(8f, 24f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    isAntiAlias = true
                }
                canvas.drawText("3φ", 0f, -0.15f * u, badgePaint)
                val waveY = 0.28f * u
                val wPath = Path().apply {
                    moveTo(-0.48f * u, waveY)
                    cubicTo(-0.26f * u, waveY - 0.36f * u, -0.04f * u, waveY - 0.36f * u, 0f, waveY)
                    cubicTo(0.04f * u, waveY + 0.36f * u, 0.26f * u, waveY + 0.36f * u, 0.48f * u, waveY)
                }
                canvas.drawPath(wPath, accentStroke)
            }

            SymbolShape.AC_SOURCE, SymbolShape.WAVE_GEN, SymbolShape.OSCILLATOR -> {
                canvas.drawCircle(0f, 0f, 0.9f * u, strokePaint)
                val wPath = Path().apply {
                    moveTo(-0.55f * u, 0f)
                    cubicTo(-0.3f * u, -0.55f * u, -0.05f * u, -0.55f * u, 0f, 0f)
                    cubicTo(0.05f * u, 0.55f * u, 0.3f * u, 0.55f * u, 0.55f * u, 0f)
                }
                canvas.drawPath(wPath, accentStroke)
            }

            SymbolShape.CURRENT_SOURCE -> {
                canvas.drawCircle(0f, 0f, 0.9f * u, strokePaint)
                canvas.drawLine(0f, 0.5f * u, 0f, -0.5f * u, accentStroke)
                canvas.drawLine(0f, -0.5f * u, -0.25f * u, -0.2f * u, accentStroke)
                canvas.drawLine(0f, -0.5f * u, 0.25f * u, -0.2f * u, accentStroke)
            }

            SymbolShape.CONTROLLED_SOURCE -> {
                val d = Path().apply {
                    moveTo(0f, -0.95f * u)
                    lineTo(0.95f * u, 0f)
                    lineTo(0f, 0.95f * u)
                    lineTo(-0.95f * u, 0f)
                    close()
                }
                canvas.drawPath(d, strokePaint)
                canvas.drawCircle(0f, 0f, sw * 1.4f, fillAccent)
            }

            SymbolShape.SOLAR_PV -> {
                canvas.drawRect(-0.9f * u, -0.8f * u, 0.9f * u, 0.8f * u, strokePaint)
                canvas.drawLine(-0.9f * u, 0f, 0.9f * u, 0f, accentStroke)
                canvas.drawLine(0f, -0.8f * u, 0f, 0.8f * u, accentStroke)
                val sunPaint = Paint(strokePaint).apply { color = pal.annotation }
                canvas.drawLine(-1.2f * u, -1.1f * u, -0.7f * u, -0.6f * u, sunPaint)
                canvas.drawLine(-0.7f * u, -1.25f * u, -0.25f * u, -0.8f * u, sunPaint)
            }

            SymbolShape.DIODE, SymbolShape.ZENER, SymbolShape.SCHOTTKY, SymbolShape.LED, SymbolShape.PHOTODIODE, SymbolShape.DIAC -> {
                val dPaint = if (isConducting) activeStroke else strokePaint
                if (spec.symbolShape == SymbolShape.LED && ledIntensity > 0.05f) {
                    val glowPaint = Paint().apply {
                        color = Color.argb((70 + 110 * ledIntensity).toInt().coerceIn(0, 200), 52, 211, 153)
                        style = Paint.Style.FILL
                    }
                    canvas.drawCircle(0f, 0f, 1.0f * u, glowPaint)
                }
                val tri = Path().apply {
                    moveTo(-0.45f * u, -0.5f * u)
                    lineTo(0.45f * u, 0f)
                    lineTo(-0.45f * u, 0.5f * u)
                    close()
                }
                canvas.drawPath(tri, dPaint)
                canvas.drawLine(0.45f * u, -0.55f * u, 0.45f * u, 0.55f * u, dPaint)
                if (spec.symbolShape == SymbolShape.ZENER) {
                    canvas.drawLine(0.45f * u, -0.55f * u, 0.7f * u, -0.7f * u, dPaint)
                    canvas.drawLine(0.45f * u, 0.55f * u, 0.2f * u, 0.7f * u, dPaint)
                } else if (spec.symbolShape == SymbolShape.SCHOTTKY) {
                    canvas.drawLine(0.45f * u, -0.55f * u, 0.68f * u, -0.55f * u, dPaint)
                    canvas.drawLine(0.68f * u, -0.55f * u, 0.68f * u, -0.35f * u, dPaint)
                    canvas.drawLine(0.45f * u, 0.55f * u, 0.22f * u, 0.55f * u, dPaint)
                    canvas.drawLine(0.22f * u, 0.55f * u, 0.22f * u, 0.35f * u, dPaint)
                } else if (spec.symbolShape == SymbolShape.LED) {
                    canvas.drawLine(0.1f * u, -0.7f * u, 0.55f * u, -1.1f * u, accentStroke)
                    canvas.drawLine(0.45f * u, -0.6f * u, 0.9f * u, -1.0f * u, accentStroke)
                }
            }

            SymbolShape.SCR, SymbolShape.TRIAC -> {
                val tPaint = if (isConducting) activeStroke else strokePaint
                val tri = Path().apply {
                    moveTo(-0.45f * u, -0.45f * u)
                    lineTo(0.45f * u, 0f)
                    lineTo(-0.45f * u, 0.45f * u)
                    close()
                }
                canvas.drawPath(tri, tPaint)
                canvas.drawLine(0.45f * u, -0.5f * u, 0.45f * u, 0.5f * u, tPaint)
                canvas.drawLine(0f, 1.0f * u, 0.35f * u, 0.2f * u, accentStroke)
            }

            SymbolShape.BRIDGE_RECTIFIER -> {
                val d = Path().apply {
                    moveTo(0f, -0.95f * u)
                    lineTo(0.95f * u, 0f)
                    lineTo(0f, 0.95f * u)
                    lineTo(-0.95f * u, 0f)
                    close()
                }
                canvas.drawPath(d, strokePaint)
                canvas.drawLine(-0.35f * u, 0f, 0.35f * u, 0f, accentStroke)
            }

            SymbolShape.BJT_NPN, SymbolShape.BJT_PNP -> {
                val trPaint = if (isConducting) activeStroke else strokePaint
                canvas.drawCircle(0f, 0f, 0.92f * u, trPaint)
                canvas.drawLine(-0.35f * u, -0.55f * u, -0.35f * u, 0.55f * u, trPaint)
                canvas.drawLine(-0.9f * u, 0f, -0.35f * u, 0f, trPaint)
                canvas.drawLine(-0.35f * u, -0.25f * u, 0.85f * u, -0.9f * u, trPaint)
                canvas.drawLine(-0.35f * u, 0.25f * u, 0.85f * u, 0.9f * u, trPaint)
                canvas.drawCircle(0.45f * u, 0.62f * u, sw * 1.2f, fillAccent)
            }

            SymbolShape.MOSFET_N, SymbolShape.MOSFET_P, SymbolShape.IGBT, SymbolShape.JFET -> {
                val fetPaint = if (isConducting) activeStroke else strokePaint
                canvas.drawCircle(0f, 0f, 0.92f * u, fetPaint)
                canvas.drawLine(-0.45f * u, -0.55f * u, -0.45f * u, 0.55f * u, fetPaint)
                canvas.drawLine(-0.9f * u, 0.45f * u, -0.45f * u, 0.45f * u, fetPaint)
                for (seg in listOf(-0.5f, 0f, 0.5f)) {
                    canvas.drawLine(-0.22f * u, (seg - 0.14f) * u, -0.22f * u, (seg + 0.14f) * u, fetPaint)
                }
                canvas.drawLine(-0.22f * u, -0.5f * u, 0.85f * u, -0.9f * u, fetPaint)
                canvas.drawLine(-0.22f * u, 0.5f * u, 0.85f * u, 0.9f * u, fetPaint)
                canvas.drawLine(-0.22f * u, 0f, 0.55f * u, 0f, accentStroke)
            }

            SymbolShape.OPAMP, SymbolShape.COMPARATOR -> {
                val tri = Path().apply {
                    moveTo(-0.9f * u, -0.95f * u)
                    lineTo(0.95f * u, 0f)
                    lineTo(-0.9f * u, 0.95f * u)
                    close()
                }
                canvas.drawPath(tri, strokePaint)
                canvas.drawLine(-0.7f * u, -0.45f * u, -0.42f * u, -0.45f * u, accentStroke)
                canvas.drawLine(-0.56f * u, -0.59f * u, -0.56f * u, -0.31f * u, accentStroke)
                canvas.drawLine(-0.7f * u, 0.45f * u, -0.42f * u, 0.45f * u, strokePaint)
            }

            SymbolShape.GATE_AND, SymbolShape.GATE_NAND -> {
                val gPaint = if (logicHigh == true) activeStroke else strokePaint
                val p = Path().apply {
                    moveTo(-0.85f * u, -0.75f * u)
                    lineTo(0f, -0.75f * u)
                    cubicTo(0.85f * u, -0.75f * u, 0.85f * u, 0.75f * u, 0f, 0.75f * u)
                    lineTo(-0.85f * u, 0.75f * u)
                    close()
                }
                canvas.drawPath(p, gPaint)
                if (spec.symbolShape == SymbolShape.GATE_NAND) {
                    canvas.drawCircle(0.82f * u, 0f, 0.16f * u, gPaint)
                }
            }

            SymbolShape.GATE_OR, SymbolShape.GATE_NOR, SymbolShape.GATE_XOR, SymbolShape.GATE_XNOR -> {
                val gPaint = if (logicHigh == true) activeStroke else strokePaint
                val p = Path().apply {
                    moveTo(-0.85f * u, -0.75f * u)
                    quadTo(-0.3f * u, 0f, -0.85f * u, 0.75f * u)
                    quadTo(0.35f * u, 0.75f * u, 0.85f * u, 0f)
                    quadTo(0.35f * u, -0.75f * u, -0.85f * u, -0.75f * u)
                }
                canvas.drawPath(p, gPaint)
                if (spec.symbolShape == SymbolShape.GATE_XOR || spec.symbolShape == SymbolShape.GATE_XNOR) {
                    val arc = Path().apply {
                        moveTo(-1.05f * u, -0.75f * u)
                        quadTo(-0.5f * u, 0f, -1.05f * u, 0.75f * u)
                    }
                    canvas.drawPath(arc, accentStroke)
                }
                if (spec.symbolShape == SymbolShape.GATE_NOR || spec.symbolShape == SymbolShape.GATE_XNOR) {
                    canvas.drawCircle(0.95f * u, 0f, 0.16f * u, gPaint)
                }
            }

            SymbolShape.GATE_NOT, SymbolShape.BUFFER -> {
                val gPaint = if (logicHigh == true) activeStroke else strokePaint
                val tri = Path().apply {
                    moveTo(-0.75f * u, -0.65f * u)
                    lineTo(0.65f * u, 0f)
                    lineTo(-0.75f * u, 0.65f * u)
                    close()
                }
                canvas.drawPath(tri, gPaint)
                if (spec.symbolShape == SymbolShape.GATE_NOT) {
                    canvas.drawCircle(0.82f * u, 0f, 0.16f * u, gPaint)
                }
            }

            SymbolShape.MOTOR_AC, SymbolShape.MOTOR_DC, SymbolShape.GENERATOR, SymbolShape.WIND_TURBINE -> {
                canvas.drawCircle(0f, 0f, 0.95f * u, strokePaint)
                val rPaint = if (isConducting) activeStroke else accentStroke
                val rx = 0.65f * u
                canvas.drawLine(-rx, 0f, rx, 0f, rPaint)
                canvas.drawLine(0f, -rx, 0f, rx, rPaint)
                canvas.drawCircle(0f, 0f, 0.25f * u, fillAccent)
            }

            SymbolShape.WIRE_LABEL, SymbolShape.OFF_PAGE_CONN -> {
                val tag = Path().apply {
                    moveTo(-0.95f * u, 0f)
                    lineTo(-0.4f * u, -0.45f * u)
                    lineTo(0.95f * u, -0.45f * u)
                    lineTo(0.95f * u, 0.45f * u)
                    lineTo(-0.4f * u, 0.45f * u)
                    close()
                }
                canvas.drawPath(tag, accentStroke)
            }

            else -> {
                val rect = RectF(-0.95f * u, -0.85f * u, 0.95f * u, 0.85f * u)
                canvas.drawRoundRect(rect, 0.2f * u, 0.2f * u, strokePaint)
                when (spec.symbolShape) {
                    SymbolShape.OSCILLOSCOPE, SymbolShape.SPECTRUM_ANALYZER, SymbolShape.LOGIC_ANALYZER -> {
                        val sp = Path().apply {
                            moveTo(-0.65f * u, 0.2f * u)
                            lineTo(-0.35f * u, -0.35f * u)
                            lineTo(0f, 0.35f * u)
                            lineTo(0.35f * u, -0.35f * u)
                            lineTo(0.65f * u, 0.1f * u)
                        }
                        canvas.drawPath(sp, activeStroke)
                    }
                    SymbolShape.CONVERTER_DCDC, SymbolShape.CONVERTER_INVERTER, SymbolShape.CONVERTER_RECTIFIER, SymbolShape.VFD_CONTROLLER -> {
                        canvas.drawLine(-0.6f * u, 0.5f * u, 0.6f * u, -0.5f * u, accentStroke)
                    }
                    SymbolShape.BESS_CONTAINER -> {
                        canvas.drawLine(-0.55f * u, -0.8f * u, -0.55f * u, 0.8f * u, accentStroke)
                        canvas.drawLine(0.55f * u, -0.8f * u, 0.55f * u, 0.8f * u, accentStroke)
                        canvas.drawLine(-0.32f * u, -0.25f * u, 0.32f * u, -0.25f * u, activeStroke)
                        canvas.drawLine(-0.18f * u, 0.15f * u, 0.18f * u, 0.15f * u, strokePaint)
                    }
                    SymbolShape.BESS_CABINET -> {
                        for (ry in listOf(-0.45f, 0f, 0.45f)) {
                            canvas.drawRect(-0.65f * u, (ry - 0.15f) * u, 0.65f * u, (ry + 0.13f) * u, accentStroke)
                        }
                    }
                    SymbolShape.BBT_TRUNKING -> {
                        val isAl = placed.getStringParam("conductor", "Copper (Cu)").startsWith("Aluminum")
                        val barPaint = Paint(strokePaint).apply {
                            color = if (isAl) Color.rgb(148, 163, 184) else Color.rgb(217, 119, 6)
                            strokeWidth = sw * 1.35f
                        }
                        for (by in listOf(-0.28f, 0f, 0.28f)) {
                            canvas.drawLine(-0.9f * u, by * u, 0.9f * u, by * u, barPaint)
                        }
                        canvas.drawRect(-0.22f * u, 0.55f * u, 0.22f * u, 0.85f * u, accentStroke)
                    }
                    SymbolShape.BBT_TAPOFF -> {
                        val bPaint = if (isFault) Paint(strokePaint).apply { color = pal.fault } else if (isSwitchClosed) activeStroke else strokePaint
                        canvas.drawLine(-0.95f * u, -0.35f * u, -0.65f * u, -0.35f * u, accentStroke)
                        canvas.drawLine(-0.95f * u, 0.35f * u, -0.65f * u, 0.35f * u, accentStroke)
                        canvas.drawCircle(-0.5f * u, 0.25f * u, sw * 1.1f, fillEffective)
                        canvas.drawCircle(0.55f * u, 0.25f * u, sw * 1.1f, fillEffective)
                        if (isSwitchClosed && !isFault) {
                            canvas.drawLine(-0.5f * u, 0.25f * u, 0.55f * u, 0.25f * u, bPaint)
                        } else {
                            canvas.drawLine(-0.5f * u, 0.25f * u, 0.45f * u, -0.35f * u, bPaint)
                        }
                    }
                    SymbolShape.BBT_FEEDER -> {
                        val isAl = placed.getStringParam("conductor", "Copper (Cu)").startsWith("Aluminum")
                        val barPaint = Paint(strokePaint).apply {
                            color = if (isAl) Color.rgb(148, 163, 184) else Color.rgb(217, 119, 6)
                            strokeWidth = sw * 1.3f
                        }
                        canvas.drawCircle(-0.65f * u, -0.35f * u, sw * 1.4f, accentStroke)
                        canvas.drawCircle(-0.65f * u, 0.35f * u, sw * 1.4f, accentStroke)
                        canvas.drawLine(-0.35f * u, -0.25f * u, 0.95f * u, -0.25f * u, barPaint)
                        canvas.drawLine(-0.35f * u, 0.25f * u, 0.95f * u, 0.25f * u, barPaint)
                    }
                    SymbolShape.BUSBAR -> {
                        val baseBus = Color.rgb(217, 119, 6)
                        val barPaint = Paint(strokePaint).apply {
                            color = if (isSwitchClosed) baseBus else Color.argb(105, Color.red(baseBus), Color.green(baseBus), Color.blue(baseBus))
                            strokeWidth = sw * 1.3f
                        }
                        if (isSwitchClosed) {
                            canvas.drawLine(-0.85f * u, -0.52f * u, 0.85f * u, -0.52f * u, barPaint)
                            canvas.drawLine(-0.85f * u, 0.52f * u, 0.85f * u, 0.52f * u, barPaint)
                        } else {
                            canvas.drawLine(-0.85f * u, -0.52f * u, -0.2f * u, -0.52f * u, barPaint)
                            canvas.drawLine(0.2f * u, -0.52f * u, 0.85f * u, -0.52f * u, barPaint)
                            canvas.drawLine(-0.85f * u, 0.52f * u, -0.2f * u, 0.52f * u, barPaint)
                            canvas.drawLine(0.2f * u, 0.52f * u, 0.85f * u, 0.52f * u, barPaint)
                            val fPaint = Paint(strokePaint).apply { color = pal.fault; strokeWidth = sw * 1.1f }
                            canvas.drawLine(-0.25f * u, -0.68f * u, 0.25f * u, 0.68f * u, fPaint)
                        }
                    }
                    SymbolShape.SURGE_ARRESTER -> {
                        canvas.drawLine(-0.6f * u, 0.45f * u, -0.15f * u, -0.15f * u, accentStroke)
                        canvas.drawLine(-0.15f * u, -0.15f * u, 0.15f * u, 0.15f * u, accentStroke)
                        canvas.drawLine(0.15f * u, 0.15f * u, 0.6f * u, -0.45f * u, accentStroke)
                    }
                    else -> {
                        canvas.drawCircle(0f, 0f, 0.22f * u, accentStroke)
                    }
                }
            }
        }

        if (spec.symbolShape in setOf(
                SymbolShape.TIMER_555, SymbolShape.REGULATOR, SymbolShape.FLIP_FLOP,
                SymbolShape.MUX_DEMUX, SymbolShape.ADDER_ALU, SymbolShape.COUNTER_REG,
                SymbolShape.MEMORY_MCU, SymbolShape.INSTRUMENT_METER, SymbolShape.ENERGY_METER,
                SymbolShape.PROTECTION_RELAY, SymbolShape.STARTER, SymbolShape.FILTER_BLOCK,
                SymbolShape.CONVERTER_DCDC, SymbolShape.CONVERTER_INVERTER, SymbolShape.CONVERTER_RECTIFIER,
                SymbolShape.VFD_CONTROLLER, SymbolShape.BESS_CONTAINER, SymbolShape.BESS_CABINET,
                SymbolShape.BBT_TRUNKING, SymbolShape.BBT_TAPOFF, SymbolShape.BBT_FEEDER,
                SymbolShape.BUSBAR, SymbolShape.SURGE_ARRESTER
            )
        ) {
            val badgePaint = Paint().apply {
                color = pal.accent
                textSize = (u * 0.34f).coerceIn(7f, 15f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val fm = badgePaint.fontMetrics
            val baseline = -(fm.ascent + fm.descent) / 2f
            canvas.drawText(spec.refPrefix.take(4), 0f, baseline, badgePaint)
        }

        if (!isSourceEnabled || (!isSwitchClosed && spec.symbolShape in setOf(
                SymbolShape.STARTER, SymbolShape.PROTECTION_RELAY, SymbolShape.BESS_CONTAINER, SymbolShape.BESS_CABINET
            ))
        ) {
            val slashPaint = Paint(strokePaint).apply {
                color = pal.fault
                strokeWidth = sw * 1.25f
            }
            canvas.drawLine(-0.75f * u, 0.75f * u, 0.75f * u, -0.75f * u, slashPaint)
        }

        canvas.restore()
    }
}
