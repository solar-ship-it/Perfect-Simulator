package com.example

import com.example.domain.model.CircuitProject
import com.example.domain.model.GridPoint
import com.example.domain.model.PlacedComponent
import com.example.domain.model.WireSegment
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.ConnectivityEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import com.example.ui.canvas.WireCrossoverHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class TemplateAuditAndCrossoverTest {

    private fun pointToSegDist(pt: GridPoint, a: GridPoint, b: GridPoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-6f) return hypot(pt.x - a.x, pt.y - a.y)
        val t = (((pt.x - a.x) * dx + (pt.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
        return hypot(pt.x - (a.x + t * dx), pt.y - (a.y + t * dy))
    }

    @Test
    fun all55TemplatesPassWiringClarityDrcAndSimulation() {
        val templates = CircuitTemplates.getAllTemplates()
        assertEquals(55, templates.size)

        val failures = mutableListOf<String>()

        templates.forEachIndexed { idx, tpl ->
            val comps = tpl.components
            val compMap = comps.associateBy { it.instanceId }
            val net = ConnectivityEngine.compile(tpl)
            val isDigital = tpl.folder.contains("Digital", ignoreCase = true)
            val sim = CircuitSimulationEngine.simulate(
                tpl,
                SimulationConfig(
                    mode = if (isDigital) SimulationMode.DIGITAL_LOGIC else SimulationMode.TRANSIENT,
                    durationSec = 0.04,
                    timeStepSec = 0.0005
                )
            )

            val tplIssues = mutableListOf<String>()

            // 1. Valid component & pin references on all wires
            tpl.wires.forEach { w ->
                val c1 = compMap[w.startComponentId]
                val c2 = compMap[w.endComponentId]
                val s1 = c1?.let { ComponentLibraryRegistry.findByTypeId(it.typeId) }
                val s2 = c2?.let { ComponentLibraryRegistry.findByTypeId(it.typeId) }
                if (s1?.pins?.firstOrNull { it.id == w.startPinId } == null) {
                    tplIssues.add("INVALID_START ${w.id}: ${w.startComponentId}.${w.startPinId}")
                }
                if (s2?.pins?.firstOrNull { it.id == w.endPinId } == null) {
                    tplIssues.add("INVALID_END ${w.id}: ${w.endComponentId}.${w.endPinId}")
                }
            }

            // 2. Connectivity & Simulation DRC warnings/errors + convergence
            net.drcIssues.forEach { drc ->
                tplIssues.add("DRC[${drc.severity}] ${drc.title}: ${drc.description}")
            }
            sim.drcIssues.filter { it.id !in net.drcIssues.map { n -> n.id } }.forEach { drc ->
                tplIssues.add("SIM_DRC[${drc.severity}] ${drc.title}: ${drc.description}")
            }
            if (!sim.converged) {
                tplIssues.add("NO_CONVERGE: ${sim.solverLogs.joinToString("; ")}")
            }

            // 3. Active simulation outputs (not all-zero dead circuit)
            if (sim.converged && sim.nodeVoltages.values.all { abs(it) < 1e-6 } &&
                sim.timeSeries.all { s -> s.nodeVoltages.values.all { abs(it) < 1e-6 } }
            ) {
                tplIssues.add("ALL_ZERO_VOLTAGES across entire simulation!")
            }

            // 4. Orthogonal clarity: no diagonal wires, unintended pin touches, or body crossings
            val allPins = comps.flatMap { c ->
                val spec = ComponentLibraryRegistry.findByTypeId(c.typeId) ?: return@flatMap emptyList()
                spec.pins.map { pin -> Triple(c.instanceId, pin.id, c.getPinWorldPosition(pin)) }
            }

            val polys = tpl.wires.map { w -> w to WireCrossoverHelper.buildWirePolyline(w, comps) }
            polys.forEach { (w, poly) ->
                for (i in 0 until poly.size - 1) {
                    val a = poly[i]
                    val b = poly[i + 1]
                    val dx = abs(b.x - a.x)
                    val dy = abs(b.y - a.y)
                    if (dx > 0.05f && dy > 0.05f) {
                        tplIssues.add("DIAGONAL ${w.id}[$i] (${a.x},${a.y})->(${b.x},${b.y})")
                    }
                    allPins.forEach { (cid, pid, ppos) ->
                        if ((cid == w.startComponentId && pid == w.startPinId) ||
                            (cid == w.endComponentId && pid == w.endPinId)
                        ) return@forEach
                        val dist = pointToSegDist(ppos, a, b)
                        if (dist < 0.25f) {
                            tplIssues.add("PIN_GRAZE ${w.id}[$i] touches $cid.$pid (${ppos.x},${ppos.y})")
                        }
                    }
                    comps.forEach { c ->
                        if (c.instanceId == w.startComponentId || c.instanceId == w.endComponentId) return@forEach
                        val dist = pointToSegDist(GridPoint(c.x, c.y), a, b)
                        if (dist < 0.85f) {
                            tplIssues.add("BODY_CROSS ${w.id}[$i] (${a.x},${a.y})->(${b.x},${b.y}) over ${c.instanceId}(${c.x},${c.y})")
                        }
                    }
                }
            }

            // 5. No different-net collinear wire overlaps
            for (i in polys.indices) {
                val (w1, p1) = polys[i]
                for (j in i + 1 until polys.size) {
                    val (w2, p2) = polys[j]
                    val n1 = net.wireToNode[w1.id]
                    val n2 = net.wireToNode[w2.id]
                    if (n1 == n2) continue
                    for (si in 0 until p1.size - 1) {
                        val a1 = p1[si]
                        val b1 = p1[si + 1]
                        for (sj in 0 until p2.size - 1) {
                            val a2 = p2[sj]
                            val b2 = p2[sj + 1]
                            val horiz1 = abs(a1.y - b1.y) < 0.05f && abs(a1.x - b1.x) > 0.2f
                            val horiz2 = abs(a2.y - b2.y) < 0.05f && abs(a2.x - b2.x) > 0.2f
                            val overlapH = if (horiz1 && horiz2 && abs(a1.y - a2.y) < 0.1f) {
                                minOf(maxOf(a1.x, b1.x), maxOf(a2.x, b2.x)) - maxOf(minOf(a1.x, b1.x), minOf(a2.x, b2.x))
                            } else 0f
                            val vert1 = abs(a1.x - b1.x) < 0.05f && abs(a1.y - b1.y) > 0.2f
                            val vert2 = abs(a2.x - b2.x) < 0.05f && abs(a2.y - b2.y) > 0.2f
                            val overlapV = if (vert1 && vert2 && abs(a1.x - a2.x) < 0.1f) {
                                minOf(maxOf(a1.y, b1.y), maxOf(a2.y, b2.y)) - maxOf(minOf(a1.y, b1.y), minOf(a2.y, b2.y))
                            } else 0f
                            if (overlapH > 0.35f) {
                                tplIssues.add("DIFFNET_OVERLAP_H ${w1.id}(n=$n1)&${w2.id}(n=$n2) y=${a1.y} len=$overlapH")
                            }
                            if (overlapV > 0.35f) {
                                tplIssues.add("DIFFNET_OVERLAP_V ${w1.id}(n=$n1)&${w2.id}(n=$n2) x=${a1.x} len=$overlapV")
                            }
                        }
                    }
                }
            }

            if (tplIssues.isNotEmpty()) {
                val msg = "[${idx + 1}/${templates.size}] ${tpl.id} (${tpl.name}) -> ${tplIssues.joinToString(" | ")}"
                println(msg)
                failures += msg
            } else {
                val bridges = WireCrossoverHelper.detectCrossoverBridges(tpl.wires, comps, net.wireToNode)
                println("[${idx + 1}/${templates.size}] ${tpl.id} -> CLEAN (crossoverBridges=${bridges.size})")
            }
        }

        assertTrue(
            "Found template audit issues:\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }

    @Test
    fun crossoverBridgeHelperDetectsPerpendicularNonConnectingCrossingsAndShrinksAdjacentRadii() {
        // Synthetic circuit: Horizontal R1 wire crosses two closely spaced vertical wires (R2 & R3)
        // at x = 8.0 and x = 8.5, y = 6.0, on distinct nets -> both crossings get non-overlapping bridges!
        val vSrc = PlacedComponent("v1", "dc_voltage", "V1", x = 2f, y = 6f, numericParams = mapOf("voltage" to 12.0))
        val gnd = PlacedComponent("g1", "ground", "GND", x = 2f, y = 12f)
        val rH = PlacedComponent("rh", "resistor", "RH", x = 14f, y = 6f, numericParams = mapOf("resistance" to 1000.0))
        val rV1 = PlacedComponent("rv1", "resistor", "RV1", x = 8f, y = 2f, rotationDeg = 90f, numericParams = mapOf("resistance" to 1000.0))
        val rV2 = PlacedComponent("rv2", "resistor", "RV2", x = 8.5f, y = 10f, rotationDeg = 90f, numericParams = mapOf("resistance" to 1000.0))

        // Build horizontal wire crossing two independent vertical wires
        val wH = WireSegment("wH", "v1", "pos", "rh", "p1", waypoints = listOf(GridPoint(2f, 6f), GridPoint(12f, 6f)))
        val wV1 = WireSegment("wV1", "rv1", "p2", "g1", "gnd", waypoints = listOf(GridPoint(8f, 4f), GridPoint(8f, 11f)))
        val wV2 = WireSegment("wV2", "rv1", "p1", "rv2", "p2", waypoints = listOf(GridPoint(8.5f, 0f), GridPoint(8.5f, 12f)))
        val wReturn = WireSegment("wRet", "rh", "p2", "g1", "gnd", waypoints = listOf(GridPoint(16f, 12f)))
        val wSrcGnd = WireSegment("wSg", "v1", "neg", "g1", "gnd")

        val proj = CircuitProject(
            id = "test_cross",
            name = "Test Cross",
            components = listOf(vSrc, gnd, rH, rV1, rV2),
            wires = listOf(wH, wV1, wV2, wReturn, wSrcGnd)
        )
        val net = ConnectivityEngine.compile(proj)
        val bridges = WireCrossoverHelper.detectCrossoverBridges(proj.wires, proj.components, net.wireToNode)

        val hBridges = bridges.filter { it.horizontalWireId == "wH" }.sortedBy { it.centerX }
        assertTrue("Expected at least 2 crossover bridges on wH, got ${hBridges.size}", hBridges.size >= 2)
        // Verify adjacent bridges shrunk so they never collide (gap > 0 between arches)
        for (k in 0 until hBridges.size - 1) {
            val rightEdge = hBridges[k].centerX + hBridges[k].radiusGrid
            val leftEdgeNext = hBridges[k + 1].centerX - hBridges[k + 1].radiusGrid
            assertTrue("Adjacent crossover bridge arcs overlapped: $rightEdge >= $leftEdgeNext", rightEdge < leftEdgeNext)
        }
    }

    @Test
    fun halfAdderAndRealTemplatesProduceExpectedCrossoverBridges() {
        val halfAdder = CircuitTemplates.getAllTemplates().first { it.id == "tpl_half_adder" }
        val net = ConnectivityEngine.compile(halfAdder)
        val bridges = WireCrossoverHelper.detectCrossoverBridges(halfAdder.wires, halfAdder.components, net.wireToNode)
        assertTrue("Half adder inputs/gates should exhibit clear crossover bridge signs", bridges.isNotEmpty())
    }
}
