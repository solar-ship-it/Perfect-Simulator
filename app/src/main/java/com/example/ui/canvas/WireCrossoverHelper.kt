package com.example.ui.canvas

import com.example.domain.model.GridPoint
import com.example.domain.model.PlacedComponent
import com.example.domain.model.WireSegment
import com.example.domain.registry.ComponentLibraryRegistry
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Represents a non-connecting orthogonal wire crossover where a horizontal wire
 * bridges/hops (semi-circular arc) over an underlying vertical wire.
 */
data class WireCrossoverBridge(
    val horizontalWireId: String,
    val horizontalSegmentIndex: Int,
    val verticalWireId: String,
    val centerX: Float,
    val centerY: Float,
    val radiusGrid: Float
)

object WireCrossoverHelper {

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

    /**
     * Detects all strict interior perpendicular crossings between different wires where no
     * electrical junction dot or component pin exists, returning bridge hop arcs placed on the
     * horizontal segment.
     */
    fun detectCrossoverBridges(
        wires: List<WireSegment>,
        comps: List<PlacedComponent>,
        wireToNode: Map<String, Int> = emptyMap(),
        defaultRadiusGrid: Float = 0.25f
    ): List<WireCrossoverBridge> {
        val polylines = wires.map { it to buildWirePolyline(it, comps) }
        val pinPoints = comps.flatMap { c ->
            val spec = ComponentLibraryRegistry.findByTypeId(c.typeId) ?: return@flatMap emptyList()
            spec.pins.map { pin -> c.getPinWorldPosition(pin) }
        }

        // Vertices shared by 3+ endpoints/corners represent explicit junction dots, not bridges.
        val vertexCounts = mutableMapOf<Pair<Int, Int>, Int>()
        polylines.forEach { (_, poly) ->
            poly.forEach { pt ->
                val key = (pt.x * 4f).roundToInt() to (pt.y * 4f).roundToInt()
                vertexCounts[key] = (vertexCounts[key] ?: 0) + 1
            }
        }

        // Collect raw (wireH, segIdxH, wireV, xV, yH, minEdgeX)
        data class RawCross(
            val hWireId: String,
            val hSegIdx: Int,
            val vWireId: String,
            val x: Float,
            val y: Float,
            val maxEdgeDist: Float
        )

        val rawCrosses = mutableListOf<RawCross>()
        val edgeMargin = 0.26f

        for (i in polylines.indices) {
            val (wH, pH) = polylines[i]
            if (pH.size < 2) continue
            for (si in 0 until pH.size - 1) {
                val a = pH[si]
                val b = pH[si + 1]
                if (abs(a.y - b.y) >= 0.05f) continue // not horizontal
                val minHx = minOf(a.x, b.x)
                val maxHx = maxOf(a.x, b.x)
                if (maxHx - minHx < edgeMargin * 2f) continue
                val yH = (a.y + b.y) * 0.5f

                for (j in polylines.indices) {
                    if (i == j) continue
                    val (wV, pV) = polylines[j]
                    if (pV.size < 2) continue

                    // If both wires have resolved net IDs and are on the exact same net AND share an
                    // endpoint at the crossing, skip; if non-junction interior crossing, show hop if
                    // different nets (or unresolved net).
                    val nH = wireToNode[wH.id]
                    val nV = wireToNode[wV.id]
                    if (nH != null && nV != null && nH == nV) continue

                    for (sj in 0 until pV.size - 1) {
                        val c = pV[sj]
                        val d = pV[sj + 1]
                        if (abs(c.x - d.x) >= 0.05f) continue // not vertical
                        val minVy = minOf(c.y, d.y)
                        val maxVy = maxOf(c.y, d.y)
                        if (maxVy - minVy < edgeMargin * 2f) continue
                        val xV = (c.x + d.x) * 0.5f

                        val insideH = xV > minHx + edgeMargin && xV < maxHx - edgeMargin
                        val insideV = yH > minVy + edgeMargin && yH < maxVy - edgeMargin
                        if (!insideH || !insideV) continue

                        // Never draw a hop over a component pin or an explicit junction dot
                        val touchesPin = pinPoints.any { pt -> hypot(pt.x - xV, pt.y - yH) < 0.25f }
                        if (touchesPin) continue
                        val key = (xV * 4f).roundToInt() to (yH * 4f).roundToInt()
                        if ((vertexCounts[key] ?: 0) >= 3) continue

                        val edgeDistX = min(xV - minHx, maxHx - xV)
                        rawCrosses += RawCross(wH.id, si, wV.id, xV, yH, edgeDistX)
                    }
                }
            }
        }

        // Deduplicate multiple vertical segments crossing the same (hWireId, hSegIdx, x) at the same X
        // and adaptively size radii so tight parallel crossovers never overlap each other.
        val grouped = rawCrosses.groupBy { it.hWireId to it.hSegIdx }
        val result = mutableListOf<WireCrossoverBridge>()

        grouped.forEach { (key, list) ->
            val deduped = mutableListOf<RawCross>()
            list.sortedBy { it.x }.forEach { rc ->
                if (deduped.none { abs(it.x - rc.x) < 0.12f }) {
                    deduped += rc
                }
            }
            for (k in deduped.indices) {
                val cur = deduped[k]
                var r = min(defaultRadiusGrid, cur.maxEdgeDist * 0.85f)
                if (k > 0) {
                    val dxPrev = cur.x - deduped[k - 1].x
                    r = min(r, dxPrev * 0.44f)
                }
                if (k + 1 < deduped.size) {
                    val dxNext = deduped[k + 1].x - cur.x
                    r = min(r, dxNext * 0.44f)
                }
                if (r >= 0.10f) {
                    result += WireCrossoverBridge(
                        horizontalWireId = key.first,
                        horizontalSegmentIndex = key.second,
                        verticalWireId = cur.vWireId,
                        centerX = cur.x,
                        centerY = cur.y,
                        radiusGrid = r
                    )
                }
            }
        }
        return result
    }
}
