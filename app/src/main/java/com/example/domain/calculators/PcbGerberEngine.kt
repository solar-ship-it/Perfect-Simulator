package com.example.domain.calculators

import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.ConnectivityEngine
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

enum class NetlistFormat(val title: String, val extension: String, val mimeType: String) {
    KICAD("KiCad Netlist (.net)", "net", "text/plain"),
    SPICE("SPICE Netlist (.cir)", "cir", "text/plain"),
    IPC_D_356("IPC-D-356 Fab (.ipc)", "ipc", "text/plain")
}

enum class GerberLayer(
    val title: String,
    val shortName: String,
    val extension: String,
    val fileFunction: String
) {
    F_CU("Top Copper", "F.Cu", "gtl", "Copper,L1,Top"),
    B_CU("Bottom Copper", "B.Cu", "gbl", "Copper,L2,Bot"),
    F_MASK("Top Solder Mask", "F.Mask", "gts", "Soldermask,Top"),
    F_SILK("Top Silkscreen", "F.Silk", "gto", "Legend,Top"),
    EDGE_CUTS("Board Outline", "Edge.Cuts", "gm1", "Profile,NP"),
    DRILL("Excellon NC Drill", "Drill", "drl", "Drill,Plated")
}

data class BoardFabConfig(
    val gridPitchMm: Double = 2.54,
    val boardMarginMm: Double = 10.0,
    val traceWidthMm: Double = 0.40,
    val padDiameterMm: Double = 1.80,
    val drillDiameterMm: Double = 0.90,
    val solderMaskExpansionMm: Double = 0.08,
    val includeMountingHoles: Boolean = true,
    val includeSilkscreen: Boolean = true
)

data class PcbFootprintPlacement(
    val refDes: String,
    val typeId: String,
    val componentName: String,
    val packageName: String,
    val valueText: String,
    val centerXMm: Double,
    val centerYMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val pinCount: Int
)

data class PcbPad(
    val refDes: String,
    val pinId: String,
    val pinName: String,
    val netName: String,
    val nodeIndex: Int,
    val xMm: Double,
    val yMm: Double,
    val diameterMm: Double,
    val drillMm: Double,
    val isPinOne: Boolean
)

data class PcbTrace(
    val netName: String,
    val layer: GerberLayer,
    val widthMm: Double,
    val pointsMm: List<Pair<Double, Double>>
)

data class PcbNetInfo(
    val nodeIndex: Int,
    val netName: String,
    val nodes: List<Pair<String, String>> // refDes to pinId
)

data class PcbFabricationPackage(
    val projectName: String,
    val config: BoardFabConfig,
    val boardWidthMm: Double,
    val boardHeightMm: Double,
    val footprints: List<PcbFootprintPlacement>,
    val pads: List<PcbPad>,
    val traces: List<PcbTrace>,
    val mountingHolesMm: List<Pair<Double, Double>>,
    val nets: List<PcbNetInfo>,
    val netlists: Map<NetlistFormat, String>,
    val gerbers: Map<GerberLayer, String>
)

object PcbGerberEngine {

    fun footprintFor(spec: ComponentSpec?): String {
        if (spec == null) return "Generic:HDR_1x02_P2.54mm"
        return when (spec.symbolShape) {
            SymbolShape.RESISTOR, SymbolShape.VAR_RESISTOR -> "Resistor_THT:R_Axial_DIN0207_L6.3mm_D2.5mm_P10.16mm_Horizontal"
            SymbolShape.POTENTIOMETER -> "Potentiometer_THT:Potentiometer_Bourns_3296W_Vertical"
            SymbolShape.CAPACITOR, SymbolShape.POLARIZED_CAP -> "Capacitor_THT:C_Disc_D5.0mm_W2.5mm_P5.00mm"
            SymbolShape.INDUCTOR -> "Inductor_THT:L_Radial_D10.0mm_P5.00mm"
            SymbolShape.DIODE, SymbolShape.ZENER, SymbolShape.SCHOTTKY -> "Diode_THT:D_DO-41_SOD81_P10.16mm_Horizontal"
            SymbolShape.LED -> "LED_THT:LED_D5.0mm"
            SymbolShape.BRIDGE_RECTIFIER -> "Diode_Bridge:DIP-4_W7.62mm"
            SymbolShape.BJT_NPN, SymbolShape.BJT_PNP, SymbolShape.MOSFET_N, SymbolShape.MOSFET_P,
            SymbolShape.IGBT, SymbolShape.JFET, SymbolShape.SCR, SymbolShape.TRIAC -> "Package_TO_SOT_THT:TO-220-3_Vertical"
            SymbolShape.OPAMP, SymbolShape.COMPARATOR, SymbolShape.TIMER_555, SymbolShape.OPTOCOUPLER -> "Package_DIP:DIP-8_W7.62mm"
            SymbolShape.REGULATOR -> "Package_TO_SOT_THT:TO-220-3_Vertical"
            SymbolShape.GATE_AND, SymbolShape.GATE_OR, SymbolShape.GATE_NOT, SymbolShape.GATE_NAND,
            SymbolShape.GATE_NOR, SymbolShape.GATE_XOR, SymbolShape.GATE_XNOR, SymbolShape.BUFFER,
            SymbolShape.FLIP_FLOP, SymbolShape.MUX_DEMUX, SymbolShape.ADDER_ALU, SymbolShape.COUNTER_REG,
            SymbolShape.MEMORY_MCU -> "Package_DIP:DIP-14_W7.62mm"
            SymbolShape.FUSE -> "Fuse:Fuseholder_Cylinder-5x20mm_Stelvio-Kontek_PTF78_Horizontal"
            SymbolShape.SWITCH, SymbolShape.PUSH_BUTTON -> "Button_Switch_THT:SW_Tactile_SPST_Angled"
            SymbolShape.RELAY, SymbolShape.STARTER -> "Relay_THT:Relay_SPDT_Omron-G5LE-1"
            SymbolShape.TERMINAL_BLOCK, SymbolShape.DC_SOURCE, SymbolShape.AC_SOURCE,
            SymbolShape.THREE_PHASE_SOURCE, SymbolShape.BATTERY, SymbolShape.SOLAR_PV,
            SymbolShape.BREAKER, SymbolShape.PROTECTION_BREAKER -> "TerminalBlock:TerminalBlock_bornier-2_P5.08mm"
            SymbolShape.GROUND, SymbolShape.EARTH, SymbolShape.NEUTRAL -> "TestPoint:TestPoint_Pad_D2.0mm"
            else -> "Connector_PinHeader_2.54mm:PinHeader_1x${spec.pins.size.coerceAtLeast(1).toString().padStart(2, '0')}_P2.54mm_Vertical"
        }
    }

    private fun primaryValueLabel(comp: PlacedComponent, spec: ComponentSpec?): String {
        val p = spec?.parameters?.firstOrNull { it.options.isEmpty() }
        if (p != null) {
            val v = comp.getParam(p.key, p.defaultValue)
            return "${formatNumber(v)}${p.unit}"
        }
        return spec?.name ?: comp.typeId
    }

    private fun formatNumber(v: Double): String {
        val s = String.format(Locale.US, "%.4g", v)
        return if (s.contains('.') && !s.contains('e', true)) s.trimEnd('0').trimEnd('.') else s
    }

    fun generate(
        project: CircuitProject,
        config: BoardFabConfig = BoardFabConfig(),
        sheetId: String = project.sheets.firstOrNull()?.id ?: "main"
    ): PcbFabricationPackage {
        val compiled = ConnectivityEngine.compile(project, sheetId)
        val sheetComps = project.components.filter {
            it.sheetId == sheetId && it.typeId !in setOf("net_label", "off_page_conn")
        }
        val sheetWires = project.wires.filter { it.sheetId == sheetId }

        // Gather all pin world coordinates to normalize origin neatly inside board margin
        val rawCoords = mutableListOf<GridPoint>()
        sheetComps.forEach { comp ->
            rawCoords.add(GridPoint(comp.x, comp.y))
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            spec?.pins?.forEach { pin -> rawCoords.add(comp.getPinWorldPosition(pin)) }
        }
        sheetWires.forEach { w -> rawCoords.addAll(w.waypoints) }

        val minGridX = rawCoords.minOfOrNull { it.x } ?: 0f
        val maxGridX = rawCoords.maxOfOrNull { it.x } ?: 16f
        val minGridY = rawCoords.minOfOrNull { it.y } ?: 0f
        val maxGridY = rawCoords.maxOfOrNull { it.y } ?: 12f

        val pitch = config.gridPitchMm.coerceIn(1.0, 20.0)
        val margin = config.boardMarginMm.coerceIn(4.0, 30.0)

        fun toXMm(gx: Float): Double = margin + (gx - minGridX) * pitch
        fun toYMm(gy: Float): Double = margin + (maxGridY - gy) * pitch // Flip screen Y to CAD Cartesian Y-up

        val boardWidthMm = max(40.0, (maxGridX - minGridX) * pitch + margin * 2.0)
        val boardHeightMm = max(30.0, (maxGridY - minGridY) * pitch + margin * 2.0)

        // Build custom net names from wires or GND
        val nodeNetNameMap = mutableMapOf<Int, String>()
        nodeNetNameMap[0] = "GND"
        sheetWires.forEach { wire ->
            val nodeIdx = compiled.wireToNode[wire.id] ?: return@forEach
            val custom = wire.netName.trim()
            if (custom.isNotEmpty() && nodeIdx != 0) {
                nodeNetNameMap.putIfAbsent(nodeIdx, custom.replace(Regex("[^A-Za-z0-9_+-]"), "_"))
            }
        }
        // Check explicit net_label components
        project.components.filter { it.sheetId == sheetId && (it.typeId == "net_label" || it.typeId == "off_page_conn") }
            .forEach { lbl ->
                val nodeIdx = compiled.componentPins[lbl.instanceId]?.get("p") ?: return@forEach
                val clean = lbl.customLabel.ifBlank { lbl.refDes }.trim().replace(Regex("[^A-Za-z0-9_+-]"), "_")
                if (clean.isNotEmpty() && nodeIdx != 0) {
                    nodeNetNameMap.putIfAbsent(nodeIdx, clean)
                }
            }

        fun netNameFor(nodeIdx: Int): String = nodeNetNameMap.getOrPut(nodeIdx) { "NET_N$nodeIdx" }

        val footprints = mutableListOf<PcbFootprintPlacement>()
        val pads = mutableListOf<PcbPad>()
        val padLookup = mutableMapOf<Pair<String, String>, PcbPad>()
        val netNodesMap = mutableMapOf<Int, MutableList<Pair<String, String>>>()

        sheetComps.forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            val pins = spec?.pins ?: emptyList()
            val compPadPoints = pins.mapIndexed { idx, pin ->
                val wp = comp.getPinWorldPosition(pin)
                val xMm = toXMm(wp.x)
                val yMm = toYMm(wp.y)
                val nodeIdx = compiled.componentPins[comp.instanceId]?.get(pin.id) ?: 0
                val nName = netNameFor(nodeIdx)
                netNodesMap.getOrPut(nodeIdx) { mutableListOf() }.add(comp.refDes to pin.id)
                val pad = PcbPad(
                    refDes = comp.refDes,
                    pinId = pin.id,
                    pinName = pin.name,
                    netName = nName,
                    nodeIndex = nodeIdx,
                    xMm = xMm,
                    yMm = yMm,
                    diameterMm = config.padDiameterMm,
                    drillMm = config.drillDiameterMm,
                    isPinOne = idx == 0
                )
                pads.add(pad)
                padLookup[comp.instanceId to pin.id] = pad
                xMm to yMm
            }

            val cx = toXMm(comp.x)
            val cy = toYMm(comp.y)
            val minPx = compPadPoints.minOfOrNull { it.first } ?: cx
            val maxPx = compPadPoints.maxOfOrNull { it.first } ?: cx
            val minPy = compPadPoints.minOfOrNull { it.second } ?: cy
            val maxPy = compPadPoints.maxOfOrNull { it.second } ?: cy
            val fpWidth = max(4.5, (maxPx - minPx) + config.padDiameterMm + 1.4)
            val fpHeight = max(3.5, (maxPy - minPy) + config.padDiameterMm + 1.4)

            footprints.add(
                PcbFootprintPlacement(
                    refDes = comp.refDes,
                    typeId = comp.typeId,
                    componentName = spec?.name ?: comp.typeId,
                    packageName = footprintFor(spec),
                    valueText = primaryValueLabel(comp, spec),
                    centerXMm = (minPx + maxPx) / 2.0,
                    centerYMm = (minPy + maxPy) / 2.0,
                    widthMm = fpWidth,
                    heightMm = fpHeight,
                    pinCount = pins.size
                )
            )
        }

        // Build Copper Traces from explicit wires + implicit net connections
        val traces = mutableListOf<PcbTrace>()
        val connectedNetNodes = mutableSetOf<Int>()

        sheetWires.forEach { wire ->
            val p1 = padLookup[wire.startComponentId to wire.startPinId]
            val p2 = padLookup[wire.endComponentId to wire.endPinId]
            if (p1 != null && p2 != null) {
                val pts = buildList {
                    add(p1.xMm to p1.yMm)
                    wire.waypoints.forEach { wp -> add(toXMm(wp.x) to toYMm(wp.y)) }
                    add(p2.xMm to p2.yMm)
                }
                val layer = if (p1.nodeIndex == 0) GerberLayer.B_CU else GerberLayer.F_CU
                traces.add(
                    PcbTrace(
                        netName = p1.netName,
                        layer = layer,
                        widthMm = config.traceWidthMm,
                        pointsMm = pts
                    )
                )
                connectedNetNodes.add(p1.nodeIndex)
            }
        }

        // For nets without explicit wire traces (e.g. coincident pins or net labels), route Manhattan chain
        pads.groupBy { it.nodeIndex }.forEach { (nodeIdx, netPads) ->
            if (netPads.size >= 2 && nodeIdx !in connectedNetNodes) {
                val layer = if (nodeIdx == 0) GerberLayer.B_CU else GerberLayer.F_CU
                for (i in 0 until netPads.size - 1) {
                    val a = netPads[i]
                    val b = netPads[i + 1]
                    val pts = if (abs(a.xMm - b.xMm) < 0.05 || abs(a.yMm - b.yMm) < 0.05) {
                        listOf(a.xMm to a.yMm, b.xMm to b.yMm)
                    } else {
                        listOf(a.xMm to a.yMm, b.xMm to a.yMm, b.xMm to b.yMm)
                    }
                    traces.add(
                        PcbTrace(
                            netName = a.netName,
                            layer = layer,
                            widthMm = config.traceWidthMm,
                            pointsMm = pts
                        )
                    )
                }
            }
        }

        val mountingHoles = if (config.includeMountingHoles) {
            val inset = (margin * 0.42).coerceIn(3.5, 6.0)
            listOf(
                inset to inset,
                (boardWidthMm - inset) to inset,
                (boardWidthMm - inset) to (boardHeightMm - inset),
                inset to (boardHeightMm - inset)
            )
        } else {
            emptyList()
        }

        val nets = netNodesMap.entries
            .sortedBy { it.key }
            .map { (idx, nodes) ->
                PcbNetInfo(
                    nodeIndex = idx,
                    netName = netNameFor(idx),
                    nodes = nodes
                )
            }

        val safeName = project.name.ifBlank { "PerfectSimBoard" }
        val netlists = mapOf(
            NetlistFormat.KICAD to buildKicadNetlist(safeName, footprints, nets),
            NetlistFormat.SPICE to buildSpiceNetlist(safeName, sheetComps, compiled.componentPins),
            NetlistFormat.IPC_D_356 to buildIpcD356Netlist(safeName, pads)
        )

        val gerbers = mapOf(
            GerberLayer.F_CU to buildCopperGerber(GerberLayer.F_CU, config, pads, traces),
            GerberLayer.B_CU to buildCopperGerber(GerberLayer.B_CU, config, pads, traces),
            GerberLayer.F_MASK to buildMaskGerber(config, pads),
            GerberLayer.F_SILK to buildSilkGerber(config, footprints, pads),
            GerberLayer.EDGE_CUTS to buildEdgeCutsGerber(boardWidthMm, boardHeightMm),
            GerberLayer.DRILL to buildExcellonDrill(config, pads, mountingHoles)
        )

        return PcbFabricationPackage(
            projectName = safeName,
            config = config,
            boardWidthMm = boardWidthMm,
            boardHeightMm = boardHeightMm,
            footprints = footprints,
            pads = pads,
            traces = traces,
            mountingHolesMm = mountingHoles,
            nets = nets,
            netlists = netlists,
            gerbers = gerbers
        )
    }

    private fun fmtGerberCoord(mm: Double): String {
        val scaled = (mm.coerceAtLeast(0.0) * 1_000_000.0).roundToLong()
        return scaled.toString()
    }

    private fun fmtDec(v: Double, decimals: Int = 3): String =
        String.format(Locale.US, "%.${decimals}f", v)

    private fun buildCopperGerber(
        layer: GerberLayer,
        config: BoardFabConfig,
        pads: List<PcbPad>,
        traces: List<PcbTrace>
    ): String = buildString {
        appendLine("G04 Perfect Simulator RS-274X ${layer.title} (${layer.shortName})*")
        appendLine("%TF.FileFunction,${layer.fileFunction}*%")
        appendLine("%FSLAX36Y36*%")
        appendLine("%MOMM*%")
        appendLine("%LPD*%")
        appendLine("%ADD10C,${fmtDec(config.padDiameterMm)}*%")
        appendLine("%ADD11R,${fmtDec(config.padDiameterMm)}X${fmtDec(config.padDiameterMm)}*%")
        appendLine("%ADD12C,${fmtDec(config.traceWidthMm)}*%")
        appendLine("G01*")

        // Flash Round Pads (pins >= 2)
        val roundPads = pads.filter { !it.isPinOne }
        if (roundPads.isNotEmpty()) {
            appendLine("D10*")
            roundPads.forEach { pad ->
                appendLine("X${fmtGerberCoord(pad.xMm)}Y${fmtGerberCoord(pad.yMm)}D03*")
            }
        }

        // Flash Square Pin-1 Pads
        val pin1Pads = pads.filter { it.isPinOne }
        if (pin1Pads.isNotEmpty()) {
            appendLine("D11*")
            pin1Pads.forEach { pad ->
                appendLine("X${fmtGerberCoord(pad.xMm)}Y${fmtGerberCoord(pad.yMm)}D03*")
            }
        }

        // Draw Copper Traces assigned to this layer
        val layerTraces = traces.filter { it.layer == layer && it.pointsMm.size >= 2 }
        if (layerTraces.isNotEmpty()) {
            appendLine("D12*")
            layerTraces.forEach { trace ->
                appendLine("G04 Net ${trace.netName}*")
                trace.pointsMm.forEachIndexed { idx, (x, y) ->
                    val dCode = if (idx == 0) "D02" else "D01"
                    appendLine("X${fmtGerberCoord(x)}Y${fmtGerberCoord(y)}$dCode*")
                }
            }
        }
        appendLine("M02*")
    }

    private fun buildMaskGerber(config: BoardFabConfig, pads: List<PcbPad>): String = buildString {
        val maskDia = config.padDiameterMm + 2.0 * config.solderMaskExpansionMm
        appendLine("G04 Perfect Simulator RS-274X Top Solder Mask (F.Mask)*")
        appendLine("%TF.FileFunction,${GerberLayer.F_MASK.fileFunction}*%")
        appendLine("%FSLAX36Y36*%")
        appendLine("%MOMM*%")
        appendLine("%LPD*%")
        appendLine("%ADD10C,${fmtDec(maskDia)}*%")
        appendLine("%ADD11R,${fmtDec(maskDia)}X${fmtDec(maskDia)}*%")
        appendLine("D10*")
        pads.filter { !it.isPinOne }.forEach { pad ->
            appendLine("X${fmtGerberCoord(pad.xMm)}Y${fmtGerberCoord(pad.yMm)}D03*")
        }
        appendLine("D11*")
        pads.filter { it.isPinOne }.forEach { pad ->
            appendLine("X${fmtGerberCoord(pad.xMm)}Y${fmtGerberCoord(pad.yMm)}D03*")
        }
        appendLine("M02*")
    }

    private fun buildSilkGerber(
        config: BoardFabConfig,
        footprints: List<PcbFootprintPlacement>,
        pads: List<PcbPad>
    ): String = buildString {
        appendLine("G04 Perfect Simulator RS-274X Top Silkscreen (F.Silk)*")
        appendLine("%TF.FileFunction,${GerberLayer.F_SILK.fileFunction}*%")
        appendLine("%FSLAX36Y36*%")
        appendLine("%MOMM*%")
        appendLine("%LPD*%")
        appendLine("%ADD13C,0.150*%")
        appendLine("%ADD14C,0.400*%")
        appendLine("G01*")
        if (config.includeSilkscreen) {
            footprints.forEach { fp ->
                appendLine("G04 Component ${fp.refDes} (${fp.valueText})*")
                val x1 = (fp.centerXMm - fp.widthMm / 2.0).coerceAtLeast(0.5)
                val x2 = fp.centerXMm + fp.widthMm / 2.0
                val y1 = (fp.centerYMm - fp.heightMm / 2.0).coerceAtLeast(0.5)
                val y2 = fp.centerYMm + fp.heightMm / 2.0
                appendLine("D13*")
                appendLine("X${fmtGerberCoord(x1)}Y${fmtGerberCoord(y1)}D02*")
                appendLine("X${fmtGerberCoord(x2)}Y${fmtGerberCoord(y1)}D01*")
                appendLine("X${fmtGerberCoord(x2)}Y${fmtGerberCoord(y2)}D01*")
                appendLine("X${fmtGerberCoord(x1)}Y${fmtGerberCoord(y2)}D01*")
                appendLine("X${fmtGerberCoord(x1)}Y${fmtGerberCoord(y1)}D01*")
            }
            // Pin-1 orientation markers
            appendLine("D14*")
            pads.filter { it.isPinOne }.forEach { pad ->
                val mx = (pad.xMm - pad.diameterMm * 0.85).coerceAtLeast(0.4)
                val my = pad.yMm
                appendLine("X${fmtGerberCoord(mx)}Y${fmtGerberCoord(my)}D03*")
            }
        }
        appendLine("M02*")
    }

    private fun buildEdgeCutsGerber(boardWidthMm: Double, boardHeightMm: Double): String = buildString {
        appendLine("G04 Perfect Simulator RS-274X Board Outline (Edge.Cuts)*")
        appendLine("%TF.FileFunction,${GerberLayer.EDGE_CUTS.fileFunction}*%")
        appendLine("%FSLAX36Y36*%")
        appendLine("%MOMM*%")
        appendLine("%LPD*%")
        appendLine("%ADD13C,0.150*%")
        appendLine("G01*")
        appendLine("D13*")
        appendLine("X0Y0D02*")
        appendLine("X${fmtGerberCoord(boardWidthMm)}Y0D01*")
        appendLine("X${fmtGerberCoord(boardWidthMm)}Y${fmtGerberCoord(boardHeightMm)}D01*")
        appendLine("X0Y${fmtGerberCoord(boardHeightMm)}D01*")
        appendLine("X0Y0D01*")
        appendLine("M02*")
    }

    private fun buildExcellonDrill(
        config: BoardFabConfig,
        pads: List<PcbPad>,
        mountingHoles: List<Pair<Double, Double>>
    ): String = buildString {
        appendLine("; Excellon NC Drill File - Perfect Simulator")
        appendLine("M48")
        appendLine("FMAT,2")
        appendLine("METRIC,TZ")
        appendLine("T1C${fmtDec(config.drillDiameterMm)}")
        if (mountingHoles.isNotEmpty()) {
            appendLine("T2C3.200")
        }
        appendLine("%")
        appendLine("G90")
        appendLine("G05")
        if (pads.isNotEmpty()) {
            appendLine("T1")
            pads.forEach { pad ->
                appendLine("X${fmtDec(pad.xMm)}Y${fmtDec(pad.yMm)}")
            }
        }
        if (mountingHoles.isNotEmpty()) {
            appendLine("T2")
            mountingHoles.forEach { (hx, hy) ->
                appendLine("X${fmtDec(hx)}Y${fmtDec(hy)}")
            }
        }
        appendLine("T0")
        appendLine("M30")
    }

    private fun buildKicadNetlist(
        projectName: String,
        footprints: List<PcbFootprintPlacement>,
        nets: List<PcbNetInfo>
    ): String = buildString {
        appendLine("(export (version \"D\")")
        appendLine("  (design")
        appendLine("    (source \"$projectName\")")
        appendLine("    (tool \"Perfect Simulator PCB Fabrication Generator\")")
        appendLine("  )")
        appendLine("  (components")
        footprints.forEach { fp ->
            appendLine("    (comp (ref \"${fp.refDes}\")")
            appendLine("      (value \"${fp.valueText}\")")
            appendLine("      (footprint \"${fp.packageName}\")")
            appendLine("    )")
        }
        appendLine("  )")
        appendLine("  (nets")
        nets.forEachIndexed { idx, net ->
            appendLine("    (net (code \"${idx + 1}\") (name \"${net.netName}\")")
            net.nodes.forEach { (ref, pinId) ->
                appendLine("      (node (ref \"$ref\") (pin \"$pinId\"))")
            }
            appendLine("    )")
        }
        appendLine("  )")
        appendLine(")")
    }

    private fun buildSpiceNetlist(
        projectName: String,
        comps: List<PlacedComponent>,
        componentPins: Map<String, Map<String, Int>>
    ): String = buildString {
        appendLine("* SPICE Netlist generated by Perfect Simulator")
        appendLine(".title $projectName")
        comps.forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
            if (spec.symbolShape in setOf(SymbolShape.GROUND, SymbolShape.EARTH, SymbolShape.NEUTRAL)) return@forEach
            val pinMap = componentPins[comp.instanceId] ?: emptyMap()
            val nodeArgs = spec.pins.joinToString(" ") { pin ->
                val n = pinMap[pin.id] ?: 0
                if (n == 0) "0" else "N$n"
            }
            val valStr = primaryValueLabel(comp, spec)
            val prefix = comp.refDes.takeIf { it.isNotBlank() } ?: "${spec.refPrefix}X"
            appendLine("$prefix $nodeArgs $valStr ; ${spec.name}")
        }
        appendLine(".op")
        appendLine(".end")
    }

    private fun buildIpcD356Netlist(projectName: String, pads: List<PcbPad>): String = buildString {
        appendLine("C  IPC-D-356 Bare-Board Netlist - $projectName")
        appendLine("P  JOB $projectName")
        appendLine("P  UNITS CUST 1")
        pads.forEach { pad ->
            val xMil = (pad.xMm * 39.3701).roundToLong().toString().padStart(6, '0')
            val yMil = (pad.yMm * 39.3701).roundToLong().toString().padStart(6, '0')
            val net = pad.netName.take(14).padEnd(14, ' ')
            val ref = pad.refDes.take(6).padEnd(6, ' ')
            val pin = pad.pinId.take(4).padEnd(4, ' ')
            val drillMil = (pad.drillMm * 39.3701).roundToLong().toString().padStart(3, '0')
            appendLine("317$net $ref-$pin D${drillMil}PA00X+$xMil Y+$yMil X0000Y0000R000 S0")
        }
        appendLine("999")
    }

    fun bundleZipBytes(pkg: PcbFabricationPackage): ByteArray {
        val safeBase = pkg.projectName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "pcb_board" }
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            pkg.gerbers.forEach { (layer, content) ->
                zos.putNextEntry(ZipEntry("gerbers/${safeBase}_${layer.shortName}.${layer.extension}"))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            pkg.netlists.forEach { (fmt, content) ->
                zos.putNextEntry(ZipEntry("netlists/${safeBase}.${fmt.extension}"))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val readme = buildString {
                appendLine("Perfect Simulator PCB Fabrication Package")
                appendLine("Project: ${pkg.projectName}")
                appendLine("Board Dimensions: ${fmtDec(pkg.boardWidthMm, 1)} mm x ${fmtDec(pkg.boardHeightMm, 1)} mm")
                appendLine("Components: ${pkg.footprints.size} | Nets: ${pkg.nets.size} | Pads: ${pkg.pads.size} | Traces: ${pkg.traces.size}")
                appendLine("Gerber Format: RS-274X Metric (FSLAX36Y36)")
                appendLine("Drill Format: Excellon Metric (M48, METRIC,TZ)")
            }
            zos.putNextEntry(ZipEntry("README_FAB.txt"))
            zos.write(readme.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }
}
