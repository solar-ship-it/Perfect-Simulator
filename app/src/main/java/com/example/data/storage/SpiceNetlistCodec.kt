package com.example.data.storage

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.domain.model.CircuitProject
import com.example.domain.model.PlacedComponent
import com.example.domain.model.WireSegment
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.ConnectivityEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

data class SpiceImportResult(
    val project: CircuitProject,
    val importedCount: Int,
    val warnings: List<String> = emptyList()
)

object SpiceNetlistCodec {

    val SAMPLE_RC_NETLIST = """
        * RC Low-Pass Filter (1 kHz)
        V1 in 0 SIN(0 5 1k)
        R1 in out 1.5k
        C1 out 0 100n
        R2 out 0 100k
        .tran 10u 5m
        .end
    """.trimIndent()

    val SAMPLE_BJT_AMP_NETLIST = """
        * Common-Emitter NPN Bias Stage
        VCC vcc 0 DC 12
        R1 vcc base 47k
        R2 base 0 10k
        RC vcc col 2.2k
        RE emit 0 470
        Q1 col base emit QNPN
        .model QNPN NPN (BF=150 VAF=100)
        .op
        .end
    """.trimIndent()

    fun exportToSpice(
        project: CircuitProject,
        simConfig: SimulationConfig = SimulationConfig(),
        sheetId: String = project.sheets.firstOrNull()?.id ?: "main"
    ): String = buildString {
        val netlist = ConnectivityEngine.compile(project, sheetId)
        val nodeNames = mutableMapOf<Int, String>(0 to "0")
        for (n in 1..netlist.nodeCount) {
            val named = netlist.wireToNode.entries.firstOrNull { it.value == n }
                ?.let { e -> project.wires.firstOrNull { it.id == e.key && it.netName.isNotBlank() }?.netName }
            val clean = named
                ?.replace(Regex("[^A-Za-z0-9_]"), "_")
                ?.take(16)
                ?.takeIf { it.isNotBlank() && it != "0" }
            nodeNames[n] = clean ?: "N$n"
        }

        fun nodeOf(compId: String, pinId: String): String {
            val n = netlist.componentPins[compId]?.get(pinId) ?: 0
            return nodeNames[n] ?: "N$n"
        }

        appendLine("* ${project.name}")
        appendLine("* Exported by Perfect Simulator v${BuildConfig.VERSION_NAME}")
        val usedModels = linkedSetOf<String>()

        project.components.filter { it.sheetId == sheetId }.forEach { c ->
            val ref = c.refDes.replace(Regex("\\s+"), "_")
            when (c.typeId) {
                "ground" -> Unit // Represented by node 0
                "resistor", "var_resistor" -> {
                    val r = c.getParam("resistance", c.getParam("maxResistance", 1000.0))
                    appendLine("${ensurePrefix(ref, 'R')} ${nodeOf(c.instanceId, "p1")} ${nodeOf(c.instanceId, "p2")} ${fmtSpice(r)}")
                }
                "capacitor" -> {
                    val cap = c.getParam("capacitance", 100e-6)
                    appendLine("${ensurePrefix(ref, 'C')} ${nodeOf(c.instanceId, "p1")} ${nodeOf(c.instanceId, "p2")} ${fmtSpice(cap)}")
                }
                "capacitor_pol" -> {
                    val cap = c.getParam("capacitance", 470e-6)
                    appendLine("${ensurePrefix(ref, 'C')} ${nodeOf(c.instanceId, "pos")} ${nodeOf(c.instanceId, "neg")} ${fmtSpice(cap)}")
                }
                "inductor" -> {
                    val ind = c.getParam("inductance", 1e-3)
                    appendLine("${ensurePrefix(ref, 'L')} ${nodeOf(c.instanceId, "p1")} ${nodeOf(c.instanceId, "p2")} ${fmtSpice(ind)}")
                }
                "dc_voltage", "battery" -> {
                    val v = c.getParam("voltage", 12.0)
                    appendLine("${ensurePrefix(ref, 'V')} ${nodeOf(c.instanceId, "pos")} ${nodeOf(c.instanceId, "neg")} DC ${fmtSpice(v)}")
                }
                "ac_voltage", "sine_source" -> {
                    val amp = c.getParam("amplitude", 12.0)
                    val freq = c.getParam("frequency", 50.0)
                    val offset = c.getParam("dcOffset", 0.0)
                    val phase = c.getParam("phaseDeg", 0.0)
                    appendLine(
                        "${ensurePrefix(ref, 'V')} ${nodeOf(c.instanceId, "pos")} ${nodeOf(c.instanceId, "neg")} " +
                            "SIN(${fmtSpice(offset)} ${fmtSpice(amp)} ${fmtSpice(freq)} 0 0 ${fmtSpice(phase)})"
                    )
                }
                "current_source" -> {
                    val i = c.getParam("current", 1.0)
                    appendLine("${ensurePrefix(ref, 'I')} ${nodeOf(c.instanceId, "pos")} ${nodeOf(c.instanceId, "neg")} DC ${fmtSpice(i)}")
                }
                "pn_diode", "power_diode", "schottky_diode", "led", "zener_diode" -> {
                    val modelName = when (c.typeId) {
                        "schottky_diode" -> "DSCH"
                        "led" -> "DLED"
                        "zener_diode" -> "DZENER"
                        else -> "DMOD"
                    }
                    usedModels.add(".model $modelName D (IS=1e-9 N=1.8)")
                    appendLine("${ensurePrefix(ref, 'D')} ${nodeOf(c.instanceId, "anode")} ${nodeOf(c.instanceId, "cathode")} $modelName")
                }
                "bjt_npn" -> {
                    val beta = c.getParam("beta", 150.0)
                    val va = c.getParam("va", 100.0)
                    val model = "QNPN_${beta.toInt()}"
                    usedModels.add(".model $model NPN (BF=${fmtSpice(beta)} VAF=${fmtSpice(va)})")
                    appendLine("${ensurePrefix(ref, 'Q')} ${nodeOf(c.instanceId, "c_d")} ${nodeOf(c.instanceId, "b_g")} ${nodeOf(c.instanceId, "e_s")} $model")
                }
                "bjt_pnp" -> {
                    val beta = c.getParam("beta", 150.0)
                    val va = c.getParam("va", 100.0)
                    val model = "QPNP_${beta.toInt()}"
                    usedModels.add(".model $model PNP (BF=${fmtSpice(beta)} VAF=${fmtSpice(va)})")
                    appendLine("${ensurePrefix(ref, 'Q')} ${nodeOf(c.instanceId, "c_d")} ${nodeOf(c.instanceId, "b_g")} ${nodeOf(c.instanceId, "e_s")} $model")
                }
                "mosfet_n", "igbt" -> {
                    val vth = c.getParam("vth", 3.0)
                    val lam = c.getParam("lambda", 0.02)
                    val model = "MNMOS_${(vth * 10).toInt()}"
                    usedModels.add(".model $model NMOS (VTO=${fmtSpice(vth)} LAMBDA=${fmtSpice(lam)})")
                    val d = nodeOf(c.instanceId, "c_d")
                    val g = nodeOf(c.instanceId, "b_g")
                    val s = nodeOf(c.instanceId, "e_s")
                    appendLine("${ensurePrefix(ref, 'M')} $d $g $s $s $model")
                }
                "mosfet_p" -> {
                    val vth = c.getParam("vth", 3.5)
                    val lam = c.getParam("lambda", 0.02)
                    val model = "MPMOS_${(vth * 10).toInt()}"
                    usedModels.add(".model $model PMOS (VTO=-${fmtSpice(vth)} LAMBDA=${fmtSpice(lam)})")
                    val d = nodeOf(c.instanceId, "c_d")
                    val g = nodeOf(c.instanceId, "b_g")
                    val s = nodeOf(c.instanceId, "e_s")
                    appendLine("${ensurePrefix(ref, 'M')} $d $g $s $s $model")
                }
                else -> {
                    val pins = netlist.componentPins[c.instanceId]?.values?.joinToString(" ") { nodeNames[it] ?: "N$it" } ?: "0"
                    appendLine("* Unmapped element $ref (${c.typeId}) nodes: $pins")
                }
            }
        }

        if (usedModels.isNotEmpty()) {
            appendLine()
            usedModels.forEach { appendLine(it) }
        }

        appendLine()
        when (simConfig.mode) {
            SimulationMode.TRANSIENT -> {
                val step = simConfig.timeStepSec.coerceAtLeast(1e-9)
                appendLine(".tran ${fmtSpice(step)} ${fmtSpice(simConfig.durationSec)}")
            }
            SimulationMode.AC_FREQUENCY -> {
                appendLine(".ac dec ${simConfig.acPointsPerDecade.coerceAtLeast(1)} ${fmtSpice(simConfig.acStartHz)} ${fmtSpice(simConfig.acStopHz)}")
            }
            else -> appendLine(".op")
        }
        appendLine(".end")
    }

    fun importFromSpice(netlistText: String): Result<SpiceImportResult> = runCatching {
        val rawLines = netlistText.replace("\r\n", "\n").split("\n")
        require(rawLines.any { it.isNotBlank() }) { "Netlist is empty." }

        // Join '+' continuation lines
        val logicalLines = mutableListOf<String>()
        rawLines.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@forEach
            if (trimmed.startsWith("+") && logicalLines.isNotEmpty()) {
                logicalLines[logicalLines.lastIndex] = logicalLines.last() + " " + trimmed.drop(1).trim()
            } else {
                logicalLines.add(trimmed)
            }
        }

        var title = "Imported SPICE Circuit"
        if (logicalLines.firstOrNull()?.startsWith("*") == true) {
            title = logicalLines.first().drop(1).trim().ifBlank { title }.take(40)
        }

        // First pass: collect .model definitions
        data class ModelDef(val type: String, val params: Map<String, Double>)
        val models = mutableMapOf<String, ModelDef>()
        logicalLines.forEach { line ->
            if (line.startsWith(".model", ignoreCase = true)) {
                val tokens = line.split(Regex("\\s+"))
                if (tokens.size >= 3) {
                    val name = tokens[1].uppercase(Locale.US)
                    val type = tokens[2].substringBefore('(').uppercase(Locale.US)
                    val parenBody = line.substringAfter('(', "").substringBeforeLast(')', "")
                    val kv = mutableMapOf<String, Double>()
                    Regex("([A-Za-z0-9_]+)\\s*=\\s*([+-]?[0-9.eE]+[A-Za-z]*)").findAll(parenBody).forEach { m ->
                        parseSpiceValue(m.groupValues[2])?.let { v -> kv[m.groupValues[1].uppercase(Locale.US)] = v }
                    }
                    models[name] = ModelDef(type, kv)
                }
            }
        }

        val components = mutableListOf<PlacedComponent>()
        val pinConnections = mutableListOf<Triple<String, String, String>>() // (netName, compId, pinId)
        val warnings = mutableListOf<String>()

        fun nextGridPos(index: Int): Pair<Float, Float> {
            val cols = 4
            val col = index % cols
            val row = index / cols
            return (4f + col * 7f) to (4f + row * 6f)
        }

        fun addComp(typeId: String, ref: String, params: Map<String, Double>, pins: List<Pair<String, String>>) {
            val (gx, gy) = nextGridPos(components.size)
            val base = ComponentLibraryRegistry.instantiateComponent(typeId, gx, gy, components)
            val comp = base.copy(
                refDes = ref.take(10),
                numericParams = base.numericParams + params
            )
            components.add(comp)
            pins.forEach { (pinId, rawNet) ->
                val normNet = normalizeNet(rawNet)
                pinConnections.add(Triple(normNet, comp.instanceId, pinId))
            }
        }

        logicalLines.forEachIndexed { idx, originalLine ->
            val line = originalLine.substringBefore(';').trim()
            if (line.isEmpty() || line.startsWith("*") || line.startsWith(".")) return@forEachIndexed
            val tokens = tokenizeSpiceLine(line)
            if (tokens.size < 3) return@forEachIndexed

            val ref = tokens[0]
            val kind = ref.first().uppercaseChar()
            when (kind) {
                'R' -> if (tokens.size >= 4) {
                    val value = parseSpiceValue(tokens[3]) ?: 1000.0
                    addComp("resistor", ref, mapOf("resistance" to value.coerceAtLeast(1e-3)), listOf("p1" to tokens[1], "p2" to tokens[2]))
                }
                'C' -> if (tokens.size >= 4) {
                    val value = parseSpiceValue(tokens[3]) ?: 100e-6
                    addComp("capacitor", ref, mapOf("capacitance" to value.coerceAtLeast(1e-12)), listOf("p1" to tokens[1], "p2" to tokens[2]))
                }
                'L' -> if (tokens.size >= 4) {
                    val value = parseSpiceValue(tokens[3]) ?: 1e-3
                    addComp("inductor", ref, mapOf("inductance" to value.coerceAtLeast(1e-9)), listOf("p1" to tokens[1], "p2" to tokens[2]))
                }
                'V' -> if (tokens.size >= 4) {
                    val sinMatch = Regex("SIN\\s*\\(([^)]*)\\)", RegexOption.IGNORE_CASE).find(line)
                    if (sinMatch != null) {
                        val args = sinMatch.groupValues[1].trim().split(Regex("[\\s,]+")).filter { it.isNotBlank() }
                        val offset = args.getOrNull(0)?.let(::parseSpiceValue) ?: 0.0
                        val amp = args.getOrNull(1)?.let(::parseSpiceValue) ?: 5.0
                        val freq = args.getOrNull(2)?.let(::parseSpiceValue) ?: 1000.0
                        val phase = args.getOrNull(5)?.let(::parseSpiceValue) ?: 0.0
                        addComp(
                            "ac_voltage",
                            ref,
                            mapOf("dcOffset" to offset, "amplitude" to abs(amp), "frequency" to freq.coerceAtLeast(0.01), "phaseDeg" to phase),
                            listOf("pos" to tokens[1], "neg" to tokens[2])
                        )
                    } else {
                        val dcIdx = tokens.indexOfFirst { it.equals("DC", ignoreCase = true) }
                        val vToken = if (dcIdx >= 0 && dcIdx + 1 < tokens.size) tokens[dcIdx + 1] else tokens[3]
                        val volts = parseSpiceValue(vToken) ?: 12.0
                        addComp("dc_voltage", ref, mapOf("voltage" to volts), listOf("pos" to tokens[1], "neg" to tokens[2]))
                    }
                }
                'I' -> if (tokens.size >= 4) {
                    val dcIdx = tokens.indexOfFirst { it.equals("DC", ignoreCase = true) }
                    val iToken = if (dcIdx >= 0 && dcIdx + 1 < tokens.size) tokens[dcIdx + 1] else tokens[3]
                    val amps = parseSpiceValue(iToken) ?: 1.0
                    addComp("current_source", ref, mapOf("current" to amps), listOf("pos" to tokens[1], "neg" to tokens[2]))
                }
                'D' -> if (tokens.size >= 4) {
                    addComp("pn_diode", ref, emptyMap(), listOf("anode" to tokens[1], "cathode" to tokens[2]))
                }
                'Q' -> if (tokens.size >= 5) {
                    val modelName = tokens[4].uppercase(Locale.US)
                    val mDef = models[modelName]
                    val isPnp = mDef?.type == "PNP" || modelName.contains("PNP")
                    val params = buildMap {
                        mDef?.params?.get("BF")?.let { put("beta", it.coerceIn(5.0, 1500.0)) }
                        mDef?.params?.get("VAF")?.let { put("va", it.coerceAtLeast(10.0)) }
                    }
                    addComp(if (isPnp) "bjt_pnp" else "bjt_npn", ref, params, listOf("c_d" to tokens[1], "b_g" to tokens[2], "e_s" to tokens[3]))
                }
                'M' -> if (tokens.size >= 6) {
                    val modelName = tokens[5].uppercase(Locale.US)
                    val mDef = models[modelName]
                    val isPmos = mDef?.type == "PMOS" || modelName.contains("PMOS")
                    val params = buildMap {
                        mDef?.params?.get("VTO")?.let { put("vth", abs(it).coerceIn(0.3, 15.0)) }
                        mDef?.params?.get("LAMBDA")?.let { put("lambda", it.coerceIn(0.0, 0.2)) }
                    }
                    addComp(if (isPmos) "mosfet_p" else "mosfet_n", ref, params, listOf("c_d" to tokens[1], "b_g" to tokens[2], "e_s" to tokens[3]))
                }
                else -> warnings.add("Skipped line ${idx + 1}: $ref")
            }
        }

        require(components.isNotEmpty()) { "No supported SPICE elements (R, C, L, V, I, D, Q, M) found." }

        // Add ground reference component if net "0" is used
        val hasGroundNet = pinConnections.any { it.first == "0" }
        if (hasGroundNet) {
            val (gx, gy) = nextGridPos(components.size)
            val gnd = ComponentLibraryRegistry.instantiateComponent("ground", gx, gy, components)
            components.add(gnd)
            pinConnections.add(Triple("0", gnd.instanceId, "gnd"))
        }

        // Chain wires connecting all pins that share each net name
        val wires = mutableListOf<WireSegment>()
        pinConnections.groupBy { it.first }.forEach { (netName, members) ->
            if (members.size < 2) return@forEach
            val anchor = members.first()
            val label = if (netName == "0") "GND" else netName
            members.drop(1).forEach { target ->
                wires.add(
                    WireSegment(
                        id = UUID.randomUUID().toString(),
                        startComponentId = anchor.second,
                        startPinId = anchor.third,
                        endComponentId = target.second,
                        endPinId = target.third,
                        netName = label,
                        sheetId = "main"
                    )
                )
            }
        }

        val proj = CircuitProject(
            id = UUID.randomUUID().toString(),
            name = title,
            description = "Imported from SPICE netlist (${components.size} elements, ${wires.size} connections)",
            components = components,
            wires = wires
        )
        SpiceImportResult(proj, components.count { it.typeId != "ground" }, warnings)
    }

    fun writeAndShareSpiceFile(context: Context, project: CircuitProject, simConfig: SimulationConfig): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_').take(40).ifBlank { "circuit" }
        val file = File(dir, "${safeName}.cir").canonicalFile
        require(file.path.startsWith(dir.canonicalFile.path + File.separator)) { "Invalid export path" }
        val text = exportToSpice(project, simConfig)
        file.writeText(text)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${project.name} SPICE Netlist (.cir)")
            putExtra(Intent.EXTRA_TEXT, text.take(2000))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share SPICE Netlist (.cir)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        file
    }

    internal fun parseSpiceValue(raw: String): Double? {
        val cleaned = raw.trim().lowercase(Locale.US)
            .removeSuffix("ohms").removeSuffix("ohm")
            .removeSuffix("hz").removeSuffix("v").removeSuffix("a")
            .removeSuffix("f").removeSuffix("h")
            .trim()
        val match = Regex("^([+-]?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)(meg|mil|[tgkmunp])?$").find(cleaned)
            ?: return cleaned.toDoubleOrNull()
        val num = match.groupValues[1].toDoubleOrNull() ?: return null
        val mult = when (match.groupValues[2]) {
            "t" -> 1e12
            "g" -> 1e9
            "meg" -> 1e6
            "k" -> 1e3
            "mil" -> 25.4e-6
            "m" -> 1e-3
            "u" -> 1e-6
            "n" -> 1e-9
            "p" -> 1e-12
            else -> 1.0
        }
        return num * mult
    }

    private fun tokenizeSpiceLine(line: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < line.length) {
            while (i < line.length && line[i].isWhitespace()) i++
            if (i >= line.length) break
            val start = i
            while (i < line.length && !line[i].isWhitespace()) {
                if (line[i] == '(') {
                    while (i < line.length && line[i] != ')') i++
                    if (i < line.length) i++
                } else i++
            }
            out.add(line.substring(start, i))
        }
        return out
    }

    private fun normalizeNet(raw: String): String {
        val s = raw.trim()
        return if (s.equals("gnd", ignoreCase = true) || s == "0") "0" else s
    }

    private fun ensurePrefix(ref: String, prefix: Char): String =
        if (ref.firstOrNull()?.uppercaseChar() == prefix) ref else "${prefix}$ref"

    private fun fmtSpice(v: Double): String {
        val a = abs(v)
        return when {
            a == 0.0 -> "0"
            a >= 1e9 -> String.format(Locale.US, "%.4gG", v / 1e9)
            a >= 1e6 -> String.format(Locale.US, "%.4gMEG", v / 1e6)
            a >= 1e3 -> String.format(Locale.US, "%.4gk", v / 1e3)
            a >= 1.0 -> String.format(Locale.US, "%.4g", v)
            a >= 1e-3 -> String.format(Locale.US, "%.4gm", v * 1e3)
            a >= 1e-6 -> String.format(Locale.US, "%.4gu", v * 1e6)
            a >= 1e-9 -> String.format(Locale.US, "%.4gn", v * 1e9)
            a >= 1e-12 -> String.format(Locale.US, "%.4gp", v * 1e12)
            else -> String.format(Locale.US, "%.4g", v)
        }
    }
}
