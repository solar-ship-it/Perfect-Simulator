package com.example.simulation

import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import kotlin.math.abs

enum class DrcSeverity { ERROR, WARNING, INFO }

data class DrcIssue(
    val id: String,
    val severity: DrcSeverity,
    val title: String,
    val description: String,
    val resolution: String,
    val componentId: String? = null,
    val fixActionId: String? = null,
    val fixLabel: String? = null
)

data class CompiledNetlist(
    val sheetId: String,
    val nodeCount: Int, // highest node index (0 is ground)
    val pinToNode: Map<Pair<String, String>, Int>,
    val wireToNode: Map<String, Int>,
    val componentPins: Map<String, Map<String, Int>>,
    val drcIssues: List<DrcIssue>,
    val hasGround: Boolean
)

object ConnectivityEngine {

    private class UnionFind(size: Int) {
        private val parent = IntArray(size) { it }
        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) r = parent[r]
            var c = x
            while (c != r) {
                val next = parent[c]
                parent[c] = r
                c = next
            }
            return r
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }
    }

    fun compile(project: CircuitProject, sheetId: String = "main"): CompiledNetlist {
        val comps = project.components.filter { it.sheetId == sheetId }
        val wires = project.wires.filter { it.sheetId == sheetId }

        val pinKeys = mutableListOf<Pair<String, String>>()
        val pinIndex = mutableMapOf<Pair<String, String>, Int>()
        val pinWorldPos = mutableMapOf<Pair<String, String>, GridPoint>()

        comps.forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            spec?.pins?.forEach { pin ->
                val key = comp.instanceId to pin.id
                pinIndex[key] = pinKeys.size
                pinKeys.add(key)
                pinWorldPos[key] = comp.getPinWorldPosition(pin)
            }
        }

        if (pinKeys.isEmpty()) {
            return CompiledNetlist(
                sheetId = sheetId,
                nodeCount = 0,
                pinToNode = emptyMap(),
                wireToNode = emptyMap(),
                componentPins = emptyMap(),
                drcIssues = listOf(
                    DrcIssue(
                        id = "empty",
                        severity = DrcSeverity.INFO,
                        title = "Empty Schematic",
                        description = "No components placed on the canvas.",
                        resolution = "Add components from the Library panel or load a circuit template."
                    )
                ),
                hasGround = false
            )
        }

        val uf = UnionFind(pinKeys.size)

        // 1. Connect explicit wires
        wires.forEach { wire ->
            val a = pinIndex[wire.startComponentId to wire.startPinId]
            val b = pinIndex[wire.endComponentId to wire.endPinId]
            if (a != null && b != null) {
                uf.union(a, b)
            }
        }

        // 2. Connect coincident pins at identical grid coordinates (within 0.15 grid units)
        for (i in pinKeys.indices) {
            val p1 = pinWorldPos[pinKeys[i]] ?: continue
            for (j in i + 1 until pinKeys.size) {
                val p2 = pinWorldPos[pinKeys[j]] ?: continue
                if (abs(p1.x - p2.x) < 0.15f && abs(p1.y - p2.y) < 0.15f) {
                    uf.union(i, j)
                }
            }
        }

        // 3. Connect pins touching wire segments / junction waypoints (T-junction detection)
        wires.forEach { wire ->
            val startPos = pinWorldPos[wire.startComponentId to wire.startPinId]
            val endPos = pinWorldPos[wire.endComponentId to wire.endPinId]
            val startIdx = pinIndex[wire.startComponentId to wire.startPinId]
            if (startPos != null && endPos != null && startIdx != null) {
                val poly = listOf(startPos) + wire.waypoints + listOf(endPos)
                pinKeys.forEachIndexed { idx, key ->
                    val pt = pinWorldPos[key] ?: return@forEachIndexed
                    if (isPointOnPolyline(pt, poly)) {
                        uf.union(startIdx, idx)
                    }
                }
            }
        }

        // 4. Connect matching Net Labels & Off-Page Connectors
        val netLabelGroups = mutableMapOf<String, MutableList<Int>>()
        comps.filter { it.typeId == "net_label" || it.typeId == "off_page_conn" }.forEach { comp ->
            val name = comp.customLabel.ifBlank { comp.refDes }.trim().uppercase()
            val pinKey = comp.instanceId to "p"
            val idx = pinIndex[pinKey]
            if (idx != null && name.isNotEmpty()) {
                netLabelGroups.getOrPut(name) { mutableListOf() }.add(idx)
            }
        }
        netLabelGroups.values.forEach { group ->
            for (i in 1 until group.size) uf.union(group[0], group[i])
        }

        // 5. Connect pass-through 0-ohm wiring/protection components when closed
        // Note: Ground, Earth, Neutral all tie to ground group
        val groundRoots = mutableSetOf<Int>()
        comps.forEach { comp ->
            if (comp.typeId == "ground" || comp.typeId == "earth" || comp.typeId == "neutral" || comp.typeId == "earthing_sys") {
                val idx = pinIndex[comp.instanceId to "gnd"]
                if (idx != null) groundRoots.add(uf.find(idx))
            }
        }

        // Assign compact node IDs: 0 for ground, 1..N for others
        val rootToNode = mutableMapOf<Int, Int>()
        var nextNode = 1
        groundRoots.forEach { root -> rootToNode[root] = 0 }

        // If no explicit ground exists, assign negative terminal of first voltage source or battery as virtual reference for DRC warning + fallback
        val hasExplicitGround = groundRoots.isNotEmpty()
        if (!hasExplicitGround) {
            val firstSource = comps.firstOrNull {
                it.typeId in setOf("dc_voltage", "ac_voltage", "battery", "battery_bank", "bess", "bess_container", "bess_cabinet", "solar_pv_source", "pv_array", "sine_source", "pulse_source", "square_source", "triangle_source", "function_generator", "grid_connection")
            }
            val negIdx = firstSource?.let { pinIndex[it.instanceId to "neg"] }
            if (negIdx != null) {
                rootToNode[uf.find(negIdx)] = 0
            }
        }

        pinKeys.forEachIndexed { idx, _ ->
            val r = uf.find(idx)
            if (r !in rootToNode) {
                rootToNode[r] = nextNode++
            }
        }

        val pinToNode = mutableMapOf<Pair<String, String>, Int>()
        val compPins = mutableMapOf<String, MutableMap<String, Int>>()
        pinKeys.forEachIndexed { idx, key ->
            val node = rootToNode[uf.find(idx)] ?: 0
            pinToNode[key] = node
            compPins.getOrPut(key.first) { mutableMapOf() }[key.second] = node
        }

        val wireToNode = mutableMapOf<String, Int>()
        wires.forEach { wire ->
            val n = pinToNode[wire.startComponentId to wire.startPinId]
                ?: pinToNode[wire.endComponentId to wire.endPinId] ?: 0
            wireToNode[wire.id] = n
        }

        // Run Design Rule Checking (DRC)
        val issues = runDrc(comps, wires, pinToNode, compPins, hasExplicitGround)

        return CompiledNetlist(
            sheetId = sheetId,
            nodeCount = (nextNode - 1).coerceAtLeast(0),
            pinToNode = pinToNode,
            wireToNode = wireToNode,
            componentPins = compPins,
            drcIssues = issues,
            hasGround = hasExplicitGround
        )
    }

    private fun isPointOnPolyline(pt: GridPoint, poly: List<GridPoint>): Boolean {
        for (i in 0 until poly.size - 1) {
            val a = poly[i]
            val b = poly[i + 1]
            val minX = minOf(a.x, b.x) - 0.12f
            val maxX = maxOf(a.x, b.x) + 0.12f
            val minY = minOf(a.y, b.y) - 0.12f
            val maxY = maxOf(a.y, b.y) + 0.12f
            if (pt.x in minX..maxX && pt.y in minY..maxY) {
                // Distance from pt to segment ab
                val dx = b.x - a.x
                val dy = b.y - a.y
                val lenSq = dx * dx + dy * dy
                if (lenSq < 1e-4f) {
                    if (abs(pt.x - a.x) < 0.12f && abs(pt.y - a.y) < 0.12f) return true
                } else {
                    val cross = abs((pt.y - a.y) * dx - (pt.x - a.x) * dy)
                    val dist = cross / kotlin.math.sqrt(lenSq)
                    if (dist < 0.12f) return true
                }
            }
        }
        return false
    }

    private fun runDrc(
        comps: List<PlacedComponent>,
        wires: List<WireSegment>,
        pinToNode: Map<Pair<String, String>, Int>,
        compPins: Map<String, Map<String, Int>>,
        hasExplicitGround: Boolean
    ): List<DrcIssue> {
        val issues = mutableListOf<DrcIssue>()

        val isPureDigitalLogic = comps.isNotEmpty() && comps.all { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            spec != null && (
                spec.category == ComponentCategory.DIGITAL_ELECTRONICS ||
                    comp.typeId in setOf("logic_analyzer", "logic_probe", "junction", "net_label", "off_page_conn")
                ) && spec.pins.none { it.type == PinElectricalType.GROUND || it.id == "gnd" }
        }

        if (!hasExplicitGround && comps.isNotEmpty() && !isPureDigitalLogic) {
            issues.add(
                DrcIssue(
                    id = "no_gnd",
                    severity = DrcSeverity.WARNING,
                    title = "Missing Ground (0V Reference)",
                    description = "No explicit Ground component is connected. Solver auto-referenced the negative source terminal.",
                    resolution = "Place a Ground (GND) component from Category A and wire it to your return node.",
                    fixActionId = "add_ground",
                    fixLabel = "Add GND"
                )
            )
        }

        // Count connections per node
        val nodeDegree = mutableMapOf<Int, Int>()
        pinToNode.values.forEach { n -> nodeDegree[n] = (nodeDegree[n] ?: 0) + 1 }

        // Check unconnected terminals / open circuits
        comps.forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
            if (spec.symbolShape == SymbolShape.JUNCTION || spec.symbolShape == SymbolShape.GROUND || spec.symbolShape == SymbolShape.EARTH || spec.symbolShape == SymbolShape.NEUTRAL) return@forEach
            val pinMap = compPins[comp.instanceId] ?: emptyMap()
            val connectedPinsCount = spec.pins.count { pin ->
                val n = pinMap[pin.id]
                n != null && (n == 0 || (nodeDegree[n] ?: 0) > 1)
            }
            val floatingPins = spec.pins.filter { pin ->
                val n = pinMap[pin.id]
                val isOptionalBbtSpare = (comp.typeId == "bbt_trunking" || comp.typeId == "bbt_tee") &&
                    connectedPinsCount >= 2 && pin.id in setOf("out", "b1", "b2", "tap")
                val isOptionalHybridBat = comp.typeId in setOf("hybrid_inverter", "solar_hybrid_3ph") &&
                    connectedPinsCount >= 4 && pin.id == "batp"
                val isOptionalDcCombinerSpare = comp.typeId == "dc_combiner_box" &&
                    connectedPinsCount >= 3 && pin.id == "pv3"
                val isOptionalInvertedQ = comp.typeId in setOf("flip_flop", "d_latch") &&
                    connectedPinsCount >= 3 && pin.id == "qn"
                !isOptionalBbtSpare && !isOptionalHybridBat && !isOptionalDcCombinerSpare && !isOptionalInvertedQ &&
                    n != null && n != 0 && (nodeDegree[n] ?: 0) <= 1
            }
            if (floatingPins.isNotEmpty() && comp.typeId !in setOf("net_label", "off_page_conn")) {
                issues.add(
                    DrcIssue(
                        id = "open_${comp.instanceId}",
                        severity = DrcSeverity.WARNING,
                        title = "Unconnected Terminal on ${comp.refDes}",
                        description = "${comp.refDes} (${spec.name}) has floating pin(s): ${floatingPins.joinToString { it.name }}.",
                        resolution = "Wire ${floatingPins.joinToString { it.name }} to complete the circuit path.",
                        componentId = comp.instanceId,
                        fixActionId = "connect_open:${comp.instanceId}",
                        fixLabel = "Auto-Wire"
                    )
                )
            }

            // Check shorted 2-pin components (both pins on same node)
            if (spec.pins.size == 2) {
                val n1 = pinMap[spec.pins[0].id]
                val n2 = pinMap[spec.pins[1].id]
                if (n1 != null && n1 == n2) {
                    val isSource = comp.typeId in setOf("dc_voltage", "ac_voltage", "battery", "battery_bank", "bess", "bess_container", "bess_cabinet", "solar_pv_source", "pv_array", "sine_source", "pulse_source", "square_source", "triangle_source", "diesel_generator")
                    issues.add(
                        DrcIssue(
                            id = "short_${comp.instanceId}",
                            severity = if (isSource) DrcSeverity.ERROR else DrcSeverity.WARNING,
                            title = if (isSource) "Short Circuit Across ${comp.refDes}" else "${comp.refDes} Terminals Shorted",
                            description = "Both terminals of ${comp.refDes} (${spec.name}) are connected to Node $n1.",
                            resolution = if (isSource) "Insert a load resistor or open the shorted wire across ${comp.refDes}." else "Separate the wires connected to ${comp.refDes}.",
                            componentId = comp.instanceId,
                            fixActionId = "unshort:${comp.instanceId}",
                            fixLabel = "Break Short"
                        )
                    )
                }
            }

            // Check parameter sanity
            if (comp.typeId == "resistor" && comp.getParam("resistance", 1000.0) <= 0.0) {
                issues.add(
                    DrcIssue(
                        id = "bad_r_${comp.instanceId}",
                        severity = DrcSeverity.ERROR,
                        title = "Invalid Resistance on ${comp.refDes}",
                        description = "Resistance must be strictly greater than 0 Ω.",
                        resolution = "Set resistance > 0 Ω in the Properties panel.",
                        componentId = comp.instanceId,
                        fixActionId = "fix_resistance:${comp.instanceId}",
                        fixLabel = "Set 100 Ω"
                    )
                )
            }
        }

        // Check multiple ideal voltage sources shorted in parallel
        val sourceNodes = mutableMapOf<Pair<Int, Int>, String>()
        comps.filter {
            it.typeId in setOf("dc_voltage", "ac_voltage", "sine_source", "square_source", "pulse_source") &&
                DiagramSwitchHelper.isSourceEnabled(it)
        }.forEach { src ->
            val p = compPins[src.instanceId]?.get("pos") ?: return@forEach
            val n = compPins[src.instanceId]?.get("neg") ?: return@forEach
            val key = minOf(p, n) to maxOf(p, n)
            if (key in sourceNodes && p != n) {
                issues.add(
                    DrcIssue(
                        id = "par_src_${src.instanceId}",
                        severity = DrcSeverity.ERROR,
                        title = "Parallel Voltage Sources (${sourceNodes[key]} & ${src.refDes})",
                        description = "Two low-impedance voltage sources share the exact same node pair ($p, $n).",
                        resolution = "Add series internal resistance or isolate sources with diodes/resistors.",
                        componentId = src.instanceId,
                        fixActionId = "disable_par_src:${src.instanceId}",
                        fixLabel = "Turn Off"
                    )
                )
            } else {
                sourceNodes[key] = src.refDes
            }
        }

        return issues
    }
}
