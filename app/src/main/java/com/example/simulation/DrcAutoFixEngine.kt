package com.example.simulation

import com.example.domain.model.CircuitProject
import com.example.domain.model.PlacedComponent
import com.example.domain.model.WireSegment
import com.example.domain.registry.ComponentLibraryRegistry
import java.util.UUID
import kotlin.math.abs

data class DrcAutoFixOutcome(
    val project: CircuitProject,
    val applied: Boolean,
    val summary: String
)

data class NetlistNodePinRef(
    val componentId: String,
    val refDes: String,
    val componentName: String,
    val pinId: String,
    val pinName: String
)

data class NetlistNodeSummary(
    val nodeIndex: Int,
    val displayLabel: String,
    val isGround: Boolean,
    val voltageV: Double?,
    val wireCount: Int,
    val connectedPins: List<NetlistNodePinRef>
)

object DrcAutoFixEngine {

    private val returnPinIds = setOf("neg", "gnd", "cathode", "e_s", "in_n", "n", "com")
    private val sourceTypeIds = setOf(
        "dc_voltage", "ac_voltage", "battery", "battery_bank", "bess",
        "bess_container", "bess_cabinet", "solar_pv_source", "pv_array",
        "sine_source", "pulse_source", "square_source", "triangle_source",
        "function_generator", "grid_connection", "diesel_generator"
    )
    private val standardPowerRatingsW = listOf(0.5, 1.0, 2.0, 5.0, 10.0, 25.0, 50.0, 100.0, 250.0)
    private val standardBbtRatingsA = listOf(160.0, 250.0, 400.0, 630.0, 800.0, 1000.0, 1250.0, 1600.0, 2000.0, 2500.0, 3200.0, 4000.0, 5000.0)

    fun applyFix(
        project: CircuitProject,
        issue: DrcIssue,
        sheetId: String = "main",
        simResult: SimulationResult? = null
    ): DrcAutoFixOutcome {
        val action = issue.fixActionId ?: return DrcAutoFixOutcome(project, false, "No automatic fix available")
        val prefix = action.substringBefore(':')
        val targetId = action.substringAfter(':', issue.componentId ?: "")

        return when (prefix) {
            "add_ground" -> fixMissingGround(project, sheetId)
            "connect_open" -> fixOpenPins(project, sheetId, targetId)
            "unshort" -> fixShortedComponent(project, sheetId, targetId)
            "fix_resistance" -> fixInvalidResistance(project, targetId)
            "disable_par_src" -> fixParallelSource(project, targetId)
            "flip_polarity" -> fixReversePolarity(project, sheetId, targetId)
            "upgrade_res_power" -> fixResistorOverload(project, targetId, simResult)
            "limit_led" -> fixLedOvercurrent(project, sheetId, targetId)
            "upgrade_bbt" -> fixBbtAmpacity(project, targetId, simResult)
            "improve_heatsink" -> fixThermalOverheat(project, targetId)
            else -> DrcAutoFixOutcome(project, false, "Unknown fix action")
        }
    }

    fun applyAllSafeFixes(
        project: CircuitProject,
        issues: List<DrcIssue>,
        sheetId: String = "main",
        simResult: SimulationResult? = null
    ): Pair<CircuitProject, Int> {
        var current = project
        var count = 0
        // Prioritize ground and resistance/polarity/rating fixes before pin wiring
        val ordered = issues
            .filter { it.fixActionId != null }
            .sortedBy {
                when {
                    it.fixActionId == "add_ground" -> 0
                    it.fixActionId.orEmpty().startsWith("fix_resistance") -> 1
                    it.fixActionId.orEmpty().startsWith("disable_par_src") -> 2
                    it.fixActionId.orEmpty().startsWith("unshort") -> 3
                    it.fixActionId.orEmpty().startsWith("flip_polarity") -> 4
                    else -> 5
                }
            }
        ordered.forEach { issue ->
            val outcome = applyFix(current, issue, sheetId, simResult)
            if (outcome.applied) {
                current = outcome.project
                count++
            }
        }
        return current to count
    }

    fun buildNodeSummaries(
        project: CircuitProject,
        sheetId: String = "main",
        simResult: SimulationResult? = null
    ): List<NetlistNodeSummary> {
        val compiled = ConnectivityEngine.compile(project, sheetId)
        val compsById = project.components.filter { it.sheetId == sheetId }.associateBy { it.instanceId }
        val wires = project.wires.filter { it.sheetId == sheetId }

        val nodes = (0..compiled.nodeCount).mapNotNull { nodeIdx ->
            val pins = compiled.pinToNode.entries
                .filter { it.value == nodeIdx }
                .mapNotNull { (key, _) ->
                    val comp = compsById[key.first] ?: return@mapNotNull null
                    val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
                    val pinName = spec?.pins?.firstOrNull { it.id == key.second }?.name ?: key.second
                    NetlistNodePinRef(
                        componentId = comp.instanceId,
                        refDes = comp.refDes,
                        componentName = spec?.name ?: comp.typeId,
                        pinId = key.second,
                        pinName = pinName
                    )
                }
                .sortedBy { it.refDes }
            val matchingWires = wires.filter { compiled.wireToNode[it.id] == nodeIdx }
            if (pins.isEmpty() && matchingWires.isEmpty()) return@mapNotNull null

            val netLabel = matchingWires.firstOrNull { it.netName.isNotBlank() }?.netName
                ?: compsById.values.firstOrNull {
                    (it.typeId == "net_label" || it.typeId == "off_page_conn") &&
                        compiled.componentPins[it.instanceId]?.get("p") == nodeIdx
                }?.let { it.customLabel.ifBlank { it.refDes } }

            val isGnd = nodeIdx == 0
            val label = when {
                isGnd -> if (!netLabel.isNullOrBlank()) "Node 0 (GND • $netLabel)" else "Node 0 (GND)"
                !netLabel.isNullOrBlank() -> "Node $nodeIdx ($netLabel)"
                else -> "Node $nodeIdx"
            }

            NetlistNodeSummary(
                nodeIndex = nodeIdx,
                displayLabel = label,
                isGround = isGnd,
                voltageV = simResult?.nodeVoltages?.get(nodeIdx),
                wireCount = matchingWires.size,
                connectedPins = pins
            )
        }
        return nodes
    }

    private fun fixMissingGround(project: CircuitProject, sheetId: String): DrcAutoFixOutcome {
        val comps = project.components.filter { it.sheetId == sheetId }
        val existingGnd = comps.firstOrNull { it.typeId in setOf("ground", "earth", "neutral", "earthing_sys") }
        val source = comps.firstOrNull { it.typeId in sourceTypeIds }
            ?: comps.maxByOrNull { it.y }

        val targetPin = source?.let { s ->
            val spec = ComponentLibraryRegistry.findByTypeId(s.typeId)
            spec?.pins?.firstOrNull { it.id == "neg" }
                ?: spec?.pins?.firstOrNull { it.id in returnPinIds }
                ?: spec?.pins?.lastOrNull()
        }

        val gndX = (source?.x ?: 10f)
        val gndY = ((source?.y ?: 10f) + 4f)
        val gnd = existingGnd ?: ComponentLibraryRegistry.instantiateComponent(
            typeId = "ground",
            x = gndX,
            y = gndY,
            existingComponents = project.components,
            sheetId = sheetId
        )

        val newComps = if (existingGnd == null) project.components + gnd else project.components
        val newWires = if (source != null && targetPin != null) {
            val alreadyWired = project.wires.any {
                it.sheetId == sheetId &&
                    ((it.startComponentId == source.instanceId && it.startPinId == targetPin.id && it.endComponentId == gnd.instanceId) ||
                        (it.endComponentId == source.instanceId && it.endPinId == targetPin.id && it.startComponentId == gnd.instanceId))
            }
            if (alreadyWired) project.wires else project.wires + WireSegment(
                id = UUID.randomUUID().toString(),
                startComponentId = source.instanceId,
                startPinId = targetPin.id,
                endComponentId = gnd.instanceId,
                endPinId = "gnd",
                netName = "GND",
                sheetId = sheetId
            )
        } else {
            project.wires
        }

        return DrcAutoFixOutcome(
            project = project.copy(components = newComps, wires = newWires),
            applied = true,
            summary = if (source != null) "Added GND reference & wired ${source.refDes}" else "Placed Ground reference"
        )
    }

    private fun fixOpenPins(project: CircuitProject, sheetId: String, compId: String): DrcAutoFixOutcome {
        val comps = project.components.filter { it.sheetId == sheetId }
        val comp = comps.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "Component not found")
        val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            ?: return DrcAutoFixOutcome(project, false, "Component spec not found")

        val compiled = ConnectivityEngine.compile(project, sheetId)
        val nodeDegree = mutableMapOf<Int, Int>()
        compiled.pinToNode.values.forEach { n -> nodeDegree[n] = (nodeDegree[n] ?: 0) + 1 }
        val pinMap = compiled.componentPins[comp.instanceId] ?: emptyMap()

        val floatingPins = spec.pins.filter { pin ->
            val n = pinMap[pin.id]
            n != null && n != 0 && (nodeDegree[n] ?: 0) <= 1
        }
        if (floatingPins.isEmpty()) {
            return DrcAutoFixOutcome(project, false, "${comp.refDes} already has all pins connected")
        }

        var workingComps = project.components
        var workingWires = project.wires
        var gnd = comps.firstOrNull { it.typeId in setOf("ground", "earth", "neutral", "earthing_sys") }
        var wiredCount = 0

        // Find other floating pins on the same sheet to pair up non-ground terminals
        val otherFloatingCandidates = comps
            .filter { it.instanceId != comp.instanceId && it.typeId !in setOf("ground", "earth", "neutral", "earthing_sys", "junction") }
            .flatMap { other ->
                val oSpec = ComponentLibraryRegistry.findByTypeId(other.typeId) ?: return@flatMap emptyList()
                val oMap = compiled.componentPins[other.instanceId] ?: emptyMap()
                oSpec.pins.filter { p ->
                    val n = oMap[p.id]
                    n != null && n != 0 && (nodeDegree[n] ?: 0) <= 1
                }.map { p -> other to p }
            }.toMutableList()

        floatingPins.forEach { pin ->
            val isReturnLike = pin.id in returnPinIds ||
                (floatingPins.size > 1 && pin == spec.pins.last())
            val mateIdx = if (!isReturnLike) {
                otherFloatingCandidates.indexOfFirst { (_, p) -> p.id !in returnPinIds }
                    .takeIf { it >= 0 } ?: otherFloatingCandidates.indexOfFirst { true }
            } else -1

            if (mateIdx >= 0) {
                val (otherComp, otherPin) = otherFloatingCandidates.removeAt(mateIdx)
                workingWires = workingWires + WireSegment(
                    id = UUID.randomUUID().toString(),
                    startComponentId = comp.instanceId,
                    startPinId = pin.id,
                    endComponentId = otherComp.instanceId,
                    endPinId = otherPin.id,
                    sheetId = sheetId
                )
                wiredCount++
            } else {
                // Wire return pin (or single remaining open pin) to Ground or first active non-same node
                if (isReturnLike || floatingPins.size == 1) {
                    val existingGnd = gnd
                    val targetGnd = existingGnd ?: ComponentLibraryRegistry.instantiateComponent(
                        typeId = "ground",
                        x = comp.x,
                        y = comp.y + 4f,
                        existingComponents = workingComps,
                        sheetId = sheetId
                    ).also { created ->
                        gnd = created
                        workingComps = workingComps + created
                    }
                    workingWires = workingWires + WireSegment(
                        id = UUID.randomUUID().toString(),
                        startComponentId = comp.instanceId,
                        startPinId = pin.id,
                        endComponentId = targetGnd.instanceId,
                        endPinId = "gnd",
                        netName = "GND",
                        sheetId = sheetId
                    )
                    wiredCount++
                }
            }
        }

        return if (wiredCount > 0) {
            DrcAutoFixOutcome(
                project = project.copy(components = workingComps, wires = workingWires),
                applied = true,
                summary = "Auto-wired $wiredCount terminal(s) on ${comp.refDes}"
            )
        } else {
            DrcAutoFixOutcome(project, false, "Could not auto-wire ${comp.refDes}")
        }
    }

    private fun fixShortedComponent(project: CircuitProject, sheetId: String, compId: String): DrcAutoFixOutcome {
        val comp = project.components.firstOrNull { it.instanceId == compId && it.sheetId == sheetId }
            ?: return DrcAutoFixOutcome(project, false, "Component not found")
        val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
        if (spec == null || spec.pins.size < 2) {
            return DrcAutoFixOutcome(project, false, "Cannot unshort ${comp.refDes}")
        }
        val p0 = spec.pins[0].id
        val p1 = spec.pins[1].id

        // 1. Remove any direct wire connecting p0 and p1 of this component
        val directShortWires = project.wires.filter { w ->
            w.sheetId == sheetId && (
                (w.startComponentId == compId && w.endComponentId == compId &&
                    ((w.startPinId == p0 && w.endPinId == p1) || (w.startPinId == p1 && w.endPinId == p0)))
                )
        }
        if (directShortWires.isNotEmpty()) {
            val ids = directShortWires.map { it.id }.toSet()
            return DrcAutoFixOutcome(
                project = project.copy(wires = project.wires.filterNot { it.id in ids }),
                applied = true,
                summary = "Removed direct shorting wire on ${comp.refDes}"
            )
        }

        // 2. Otherwise remove redundant parallel wire touching p1 that bridges to p0's node
        val compiled = ConnectivityEngine.compile(project, sheetId)
        val n0 = compiled.componentPins[compId]?.get(p0)
        val p1Wires = project.wires.filter { w ->
            w.sheetId == sheetId &&
                ((w.startComponentId == compId && w.startPinId == p1) || (w.endComponentId == compId && w.endPinId == p1))
        }
        if (n0 != null && p1Wires.size > 1) {
            val dropId = p1Wires.last().id
            return DrcAutoFixOutcome(
                project = project.copy(wires = project.wires.filterNot { it.id == dropId }),
                applied = true,
                summary = "Removed redundant bridging wire on ${comp.refDes}"
            )
        }

        // 3. Fallback: insert a 100-ohm load resistor in series with p0 if source is shorted via bus/node
        val p0Wire = project.wires.firstOrNull { w ->
            w.sheetId == sheetId &&
                ((w.startComponentId == compId && w.startPinId == p0) || (w.endComponentId == compId && w.endPinId == p0))
        }
        if (p0Wire != null) {
            val res = ComponentLibraryRegistry.instantiateComponent(
                typeId = "resistor",
                x = comp.x + 3f,
                y = comp.y,
                existingComponents = project.components,
                sheetId = sheetId
            ).let { it.copy(numericParams = it.numericParams + ("resistance" to 100.0)) }
            val otherCompId = if (p0Wire.startComponentId == compId) p0Wire.endComponentId else p0Wire.startComponentId
            val otherPinId = if (p0Wire.startComponentId == compId) p0Wire.endPinId else p0Wire.startPinId
            val replacedWires = project.wires.filterNot { it.id == p0Wire.id } + listOf(
                WireSegment(
                    id = UUID.randomUUID().toString(),
                    startComponentId = compId,
                    startPinId = p0,
                    endComponentId = res.instanceId,
                    endPinId = "p1",
                    sheetId = sheetId
                ),
                WireSegment(
                    id = UUID.randomUUID().toString(),
                    startComponentId = res.instanceId,
                    startPinId = "p2",
                    endComponentId = otherCompId,
                    endPinId = otherPinId,
                    sheetId = sheetId
                )
            )
            return DrcAutoFixOutcome(
                project = project.copy(components = project.components + res, wires = replacedWires),
                applied = true,
                summary = "Inserted 100 Ω series load (${res.refDes}) to clear short on ${comp.refDes}"
            )
        }

        return DrcAutoFixOutcome(project, false, "Separate overlapping pins on ${comp.refDes}")
    }

    private fun fixInvalidResistance(project: CircuitProject, compId: String): DrcAutoFixOutcome {
        val target = project.components.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "Resistor not found")
        val updated = project.components.map { c ->
            if (c.instanceId == compId) c.copy(numericParams = c.numericParams + ("resistance" to 100.0)) else c
        }
        return DrcAutoFixOutcome(
            project = project.copy(components = updated),
            applied = true,
            summary = "Set ${target.refDes} resistance to 100 Ω"
        )
    }

    private fun fixParallelSource(project: CircuitProject, compId: String): DrcAutoFixOutcome {
        val target = project.components.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "Source not found")
        val updated = project.components.map { c ->
            if (c.instanceId == compId) c.copy(numericParams = c.numericParams + ("enabled" to 0.0)) else c
        }
        return DrcAutoFixOutcome(
            project = project.copy(components = updated),
            applied = true,
            summary = "Turned OFF conflicting source ${target.refDes}"
        )
    }

    private fun fixReversePolarity(project: CircuitProject, sheetId: String, compId: String): DrcAutoFixOutcome {
        val target = project.components.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "Component not found")
        val spec = ComponentLibraryRegistry.findByTypeId(target.typeId)
        val p0 = spec?.pins?.getOrNull(0)?.id ?: "pos"
        val p1 = spec?.pins?.getOrNull(1)?.id ?: "neg"

        val updatedComps = project.components.map { c ->
            if (c.instanceId == compId) c.copy(rotationDeg = (c.rotationDeg + 180f) % 360f) else c
        }
        val updatedWires = project.wires.map { w ->
            if (w.sheetId != sheetId) w
            else {
                var next = w
                if (next.startComponentId == compId) {
                    next = next.copy(
                        startPinId = when (next.startPinId) {
                            p0 -> p1
                            p1 -> p0
                            else -> next.startPinId
                        }
                    )
                }
                if (next.endComponentId == compId) {
                    next = next.copy(
                        endPinId = when (next.endPinId) {
                            p0 -> p1
                            p1 -> p0
                            else -> next.endPinId
                        }
                    )
                }
                next
            }
        }
        return DrcAutoFixOutcome(
            project = project.copy(components = updatedComps, wires = updatedWires),
            applied = true,
            summary = "Reversed polarity on ${target.refDes} (+ ↔ -)"
        )
    }

    private fun fixResistorOverload(project: CircuitProject, compId: String, simResult: SimulationResult?): DrcAutoFixOutcome {
        val target = project.components.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "Resistor not found")
        val curRating = target.getParam("powerRating", 0.5)
        val actualPower = simResult?.telemetry?.get(compId)?.powerWatts ?: (curRating * 2.0)
        val needed = maxOf(actualPower * 1.5, curRating * 2.0)
        val nextRating = standardPowerRatingsW.firstOrNull { it >= needed } ?: (needed * 1.25)
        val updated = project.components.map { c ->
            if (c.instanceId == compId) c.copy(numericParams = c.numericParams + ("powerRating" to nextRating)) else c
        }
        return DrcAutoFixOutcome(
            project = project.copy(components = updated),
            applied = true,
            summary = "Upgraded ${target.refDes} rating to ${nextRating} W"
        )
    }

    private fun fixLedOvercurrent(project: CircuitProject, sheetId: String, compId: String): DrcAutoFixOutcome {
        val led = project.components.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "LED not found")

        // If a resistor is already directly wired to the LED anode or cathode, bump its resistance
        val connectedResistorIds = project.wires
            .filter { it.sheetId == sheetId && (it.startComponentId == compId || it.endComponentId == compId) }
            .mapNotNull { w ->
                val otherId = if (w.startComponentId == compId) w.endComponentId else w.startComponentId
                project.components.firstOrNull { it.instanceId == otherId && it.typeId == "resistor" }?.instanceId
            }
            .toSet()

        if (connectedResistorIds.isNotEmpty()) {
            val updated = project.components.map { c ->
                if (c.instanceId in connectedResistorIds) {
                    val curR = c.getParam("resistance", 100.0)
                    val nextR = maxOf(curR * 2.0, 330.0)
                    c.copy(numericParams = c.numericParams + ("resistance" to nextR))
                } else c
            }
            return DrcAutoFixOutcome(
                project = project.copy(components = updated),
                applied = true,
                summary = "Increased series resistor for ${led.refDes}"
            )
        }

        // Otherwise insert a 330 Ω limiting resistor on the anode wire (or cathode wire)
        val targetWire = project.wires.firstOrNull {
            it.sheetId == sheetId &&
                ((it.endComponentId == compId && it.endPinId == "anode") ||
                    (it.startComponentId == compId && it.startPinId == "anode"))
        } ?: project.wires.firstOrNull {
            it.sheetId == sheetId && (it.startComponentId == compId || it.endComponentId == compId)
        } ?: return DrcAutoFixOutcome(project, false, "No wire found on ${led.refDes} to insert series R")

        val ledPin = if (targetWire.startComponentId == compId) targetWire.startPinId else targetWire.endPinId
        val remoteCompId = if (targetWire.startComponentId == compId) targetWire.endComponentId else targetWire.startComponentId
        val remotePin = if (targetWire.startComponentId == compId) targetWire.endPinId else targetWire.startPinId

        val seriesRes = ComponentLibraryRegistry.instantiateComponent(
            typeId = "resistor",
            x = (led.x - 3f).coerceAtLeast(2f),
            y = led.y,
            existingComponents = project.components,
            sheetId = sheetId
        ).let { it.copy(numericParams = it.numericParams + ("resistance" to 330.0)) }

        val updatedWires = project.wires.filterNot { it.id == targetWire.id } + listOf(
            WireSegment(
                id = UUID.randomUUID().toString(),
                startComponentId = remoteCompId,
                startPinId = remotePin,
                endComponentId = seriesRes.instanceId,
                endPinId = "p1",
                netName = targetWire.netName,
                colorArgb = targetWire.colorArgb,
                sheetId = sheetId
            ),
            WireSegment(
                id = UUID.randomUUID().toString(),
                startComponentId = seriesRes.instanceId,
                startPinId = "p2",
                endComponentId = compId,
                endPinId = ledPin,
                sheetId = sheetId
            )
        )
        return DrcAutoFixOutcome(
            project = project.copy(components = project.components + seriesRes, wires = updatedWires),
            applied = true,
            summary = "Inserted 330 Ω limiting resistor (${seriesRes.refDes}) on ${led.refDes}"
        )
    }

    private fun fixBbtAmpacity(project: CircuitProject, compId: String, simResult: SimulationResult?): DrcAutoFixOutcome {
        val target = project.components.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "BBT element not found")
        val curA = target.getParam("ratedCurrent", if (target.typeId == "bbt_tapoff") 160.0 else 1600.0)
        val actualA = abs(simResult?.telemetry?.get(compId)?.currentA ?: (curA * 1.25))
        val targetA = standardBbtRatingsA.firstOrNull { it >= maxOf(actualA * 1.2, curA * 1.25) } ?: 5000.0
        val updated = project.components.map { c ->
            if (c.instanceId == compId) c.copy(numericParams = c.numericParams + ("ratedCurrent" to targetA)) else c
        }
        return DrcAutoFixOutcome(
            project = project.copy(components = updated),
            applied = true,
            summary = "Upgraded ${target.refDes} BBT rating to ${targetA.toInt()} A"
        )
    }

    private fun fixThermalOverheat(project: CircuitProject, compId: String): DrcAutoFixOutcome {
        val target = project.components.firstOrNull { it.instanceId == compId }
            ?: return DrcAutoFixOutcome(project, false, "Component not found")
        val model = ThermalSimulationEngine.thermalModelFor(target)
        val curRja = model?.rThetaJa ?: target.getParam("rThetaJa", 60.0)
        val nextRja = (curRja * 0.4).coerceAtLeast(3.0)
        val nextParams = buildMap {
            putAll(target.numericParams)
            put("rThetaJa", nextRja)
            if (target.typeId == "resistor") {
                val p = target.getParam("powerRating", 0.5)
                put("powerRating", maxOf(p * 2.5, 2.0))
            }
        }
        val updated = project.components.map { c ->
            if (c.instanceId == compId) c.copy(numericParams = nextParams) else c
        }
        return DrcAutoFixOutcome(
            project = project.copy(components = updated),
            applied = true,
            summary = "Reduced ${target.refDes} thermal resistance θJA to ${String.format("%.1f", nextRja)} °C/W"
        )
    }
}
