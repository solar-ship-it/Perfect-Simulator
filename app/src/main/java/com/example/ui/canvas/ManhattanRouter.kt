package com.example.ui.canvas

import com.example.domain.model.CircuitProject
import com.example.domain.model.GridPoint
import com.example.domain.model.PlacedComponent
import com.example.domain.model.WireSegment
import com.example.domain.registry.ComponentLibraryRegistry
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ManhattanRouteResult(
    val wires: List<WireSegment>,
    val routedCount: Int,
    val totalBends: Int
)

/**
 * Orthogonal Manhattan grid auto-router with A* obstacle avoidance around component bodies,
 * bend minimization penalty, and gentle lane separation so parallel wires stay legible.
 */
object ManhattanRouter {

    private data class Cell(val x: Int, val y: Int)
    private data class State(
        val x: Int,
        val y: Int,
        val dir: Int, // 0=none, 1=E, 2=W, 3=S, 4=N
        val gCost: Int,
        val fCost: Int
    )

    private val dirs = arrayOf(
        intArrayOf(1, 0, 1),
        intArrayOf(-1, 0, 2),
        intArrayOf(0, 1, 3),
        intArrayOf(0, -1, 4)
    )

    fun routeAllWires(
        project: CircuitProject,
        sheetId: String = project.sheets.firstOrNull()?.id ?: "main"
    ): ManhattanRouteResult {
        val comps = project.components.filter { it.sheetId == sheetId }
        val sheetWires = project.wires.filter { it.sheetId == sheetId }
        if (sheetWires.isEmpty() || comps.isEmpty()) {
            return ManhattanRouteResult(project.wires, 0, 0)
        }

        val compMap = comps.associateBy { it.instanceId }
        val pinWorldCache = mutableMapOf<Pair<String, String>, GridPoint>()
        val allPinCells = mutableSetOf<Cell>()
        val blockedCells = mutableSetOf<Cell>()

        var minX = Int.MAX_VALUE
        var maxX = Int.MIN_VALUE
        var minY = Int.MAX_VALUE
        var maxY = Int.MIN_VALUE

        comps.forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
            val pinXs = mutableListOf<Float>()
            val pinYs = mutableListOf<Float>()
            spec.pins.forEach { pin ->
                val p = comp.getPinWorldPosition(pin)
                pinWorldCache[comp.instanceId to pin.id] = p
                val cx = p.x.roundToInt()
                val cy = p.y.roundToInt()
                allPinCells.add(Cell(cx, cy))
                pinXs.add(p.x)
                pinYs.add(p.y)
                minX = min(minX, cx)
                maxX = max(maxX, cx)
                minY = min(minY, cy)
                maxY = max(maxY, cy)
            }
            // Mark interior body cell(s) of component as obstacles (leaving pin cells walkable)
            if (pinXs.isNotEmpty() && pinYs.isNotEmpty()) {
                val bx0 = (pinXs.min() + 0.6f).roundToInt()
                val bx1 = (pinXs.max() - 0.6f).roundToInt()
                val by0 = (pinYs.min() + 0.6f).roundToInt()
                val by1 = (pinYs.max() - 0.6f).roundToInt()
                if (bx0 <= bx1 && by0 <= by1) {
                    for (x in bx0..bx1) {
                        for (y in by0..by1) {
                            blockedCells.add(Cell(x, y))
                        }
                    }
                }
            }
        }
        if (minX == Int.MAX_VALUE) {
            return ManhattanRouteResult(project.wires, 0, 0)
        }

        // Expand routing margin generously around schematic extents
        val pad = 5
        val boundMinX = minX - pad
        val boundMaxX = maxX + pad
        val boundMinY = minY - pad
        val boundMaxY = maxY + pad

        // Sort shorter wires first so local connections stay tight and clean
        val orderedWires = sheetWires.sortedBy { wire ->
            val s = pinWorldCache[wire.startComponentId to wire.startPinId]
            val e = pinWorldCache[wire.endComponentId to wire.endPinId]
            if (s == null || e == null) Float.MAX_VALUE
            else abs(s.x - e.x) + abs(s.y - e.y)
        }

        val usedCells = mutableMapOf<Cell, Int>()
        val routedById = mutableMapOf<String, WireSegment>()
        var routedCount = 0
        var totalBends = 0

        orderedWires.forEach { wire ->
            val startPt = pinWorldCache[wire.startComponentId to wire.startPinId]
            val endPt = pinWorldCache[wire.endComponentId to wire.endPinId]
            if (startPt == null || endPt == null) {
                routedById[wire.id] = wire
                return@forEach
            }

            val startCell = Cell(startPt.x.roundToInt(), startPt.y.roundToInt())
            val endCell = Cell(endPt.x.roundToInt(), endPt.y.roundToInt())

            val pathCells = findOrthogonalPath(
                start = startCell,
                goal = endCell,
                blocked = blockedCells,
                allPins = allPinCells,
                usedCells = usedCells,
                minX = boundMinX,
                maxX = boundMaxX,
                minY = boundMinY,
                maxY = boundMaxY
            )

            pathCells.forEach { c ->
                usedCells[c] = (usedCells[c] ?: 0) + 1
            }

            val simplified = simplifyToWaypoints(startPt, endPt, pathCells)
            val bends = simplified.size
            totalBends += bends
            routedCount++
            routedById[wire.id] = wire.copy(waypoints = simplified)
        }

        val updatedWires = project.wires.map { routedById[it.id] ?: it }
        return ManhattanRouteResult(
            wires = updatedWires,
            routedCount = routedCount,
            totalBends = totalBends
        )
    }

    private fun findOrthogonalPath(
        start: Cell,
        goal: Cell,
        blocked: Set<Cell>,
        allPins: Set<Cell>,
        usedCells: Map<Cell, Int>,
        minX: Int,
        maxX: Int,
        minY: Int,
        maxY: Int
    ): List<Cell> {
        if (start == goal) return listOf(start)

        // Direct straight line if completely unblocked
        if (start.x == goal.x || start.y == goal.y) {
            val straight = mutableListOf<Cell>()
            val dx = (goal.x - start.x).coerceIn(-1, 1)
            val dy = (goal.y - start.y).coerceIn(-1, 1)
            var cx = start.x
            var cy = start.y
            var clear = true
            while (true) {
                val c = Cell(cx, cy)
                straight.add(c)
                if (c != start && c != goal && (c in blocked || c in allPins)) {
                    clear = false
                    break
                }
                if (cx == goal.x && cy == goal.y) break
                cx += dx
                cy += dy
            }
            if (clear) return straight
        }

        fun packKey(x: Int, y: Int, dir: Int): Long {
            val xi = (x - minX + 1).toLong()
            val yi = (y - minY + 1).toLong()
            return ((xi * 4096L) + yi) * 8L + dir.toLong()
        }

        val open = PriorityQueue<State>(compareBy { it.fCost })
        val bestG = HashMap<Long, Int>(256)
        val parent = HashMap<Long, Long>(256)
        val cellOfKey = HashMap<Long, Cell>(256)

        val startKey = packKey(start.x, start.y, 0)
        val startH = (abs(goal.x - start.x) + abs(goal.y - start.y)) * 10
        open.add(State(start.x, start.y, 0, 0, startH))
        bestG[startKey] = 0
        cellOfKey[startKey] = start

        var goalKey = -1L
        var expanded = 0
        val maxExpand = 6000

        while (open.isNotEmpty() && expanded < maxExpand) {
            val cur = open.poll() ?: break
            val curKey = packKey(cur.x, cur.y, cur.dir)
            val recorded = bestG[curKey]
            if (recorded != null && cur.gCost > recorded) continue
            expanded++

            if (cur.x == goal.x && cur.y == goal.y) {
                goalKey = curKey
                break
            }

            for (d in dirs) {
                val nx = cur.x + d[0]
                val ny = cur.y + d[1]
                val ndir = d[2]
                if (nx < minX || nx > maxX || ny < minY || ny > maxY) continue
                val nextCell = Cell(nx, ny)
                val isEndpoint = nextCell == goal || nextCell == start
                if (!isEndpoint && nextCell in blocked) continue

                val stepCost = 10
                val bendPenalty = if (cur.dir != 0 && cur.dir != ndir) 14 else 0
                val pinPenalty = if (!isEndpoint && nextCell in allPins) 200 else 0
                val crowdPenalty = if (!isEndpoint) (usedCells[nextCell] ?: 0) * 6 else 0
                val ng = cur.gCost + stepCost + bendPenalty + pinPenalty + crowdPenalty

                val nKey = packKey(nx, ny, ndir)
                val prevG = bestG[nKey]
                if (prevG == null || ng < prevG) {
                    bestG[nKey] = ng
                    parent[nKey] = curKey
                    cellOfKey[nKey] = nextCell
                    val h = (abs(goal.x - nx) + abs(goal.y - ny)) * 10
                    open.add(State(nx, ny, ndir, ng, ng + h))
                }
            }
        }

        if (goalKey == -1L) {
            // Clean deterministic L-bend fallback
            return listOf(start, Cell(goal.x, start.y), goal)
        }

        val reversed = mutableListOf<Cell>()
        var trace = goalKey
        while (trace != -1L) {
            cellOfKey[trace]?.let { reversed.add(it) }
            trace = parent[trace] ?: -1L
        }
        reversed.reverse()
        return reversed
    }

    /**
     * Converts a sequence of integer grid cells into minimal orthogonal corner waypoints
     * preserving exact fractional pin start/end positions.
     */
    private fun simplifyToWaypoints(
        startPt: GridPoint,
        endPt: GridPoint,
        cells: List<Cell>
    ): List<GridPoint> {
        if (cells.size <= 2) {
            // Straight or simple L-bend
            return if (abs(startPt.x - endPt.x) < 0.05f || abs(startPt.y - endPt.y) < 0.05f) {
                emptyList()
            } else {
                listOf(GridPoint(endPt.x, startPt.y))
            }
        }

        val corners = mutableListOf<GridPoint>()
        for (i in 1 until cells.lastIndex) {
            val prev = cells[i - 1]
            val cur = cells[i]
            val next = cells[i + 1]
            val dir1x = cur.x - prev.x
            val dir1y = cur.y - prev.y
            val dir2x = next.x - cur.x
            val dir2y = next.y - cur.y
            if (dir1x != dir2x || dir1y != dir2y) {
                corners.add(GridPoint(cur.x.toFloat(), cur.y.toFloat()))
            }
        }

        // Remove any degenerate waypoint sitting right on top of start or end
        return corners.filter { wp ->
            (abs(wp.x - startPt.x) > 0.05f || abs(wp.y - startPt.y) > 0.05f) &&
                (abs(wp.x - endPt.x) > 0.05f || abs(wp.y - endPt.y) > 0.05f)
        }
    }
}
