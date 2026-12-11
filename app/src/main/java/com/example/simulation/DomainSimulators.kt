package com.example.simulation

import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import kotlin.math.*

internal data class TransientHistory(
    val capPrevVoltage: MutableMap<String, Double> = mutableMapOf(),
    val indPrevCurrent: MutableMap<String, Double> = mutableMapOf(),
    val motorOmegaRad: MutableMap<String, Double> = mutableMapOf(),
    val batterySoc: MutableMap<String, Double> = mutableMapOf(),
    val energyWh: MutableMap<String, Double> = mutableMapOf(),
    val fuseBlown: MutableSet<String> = mutableSetOf(),
    val scrLatched: MutableSet<String> = mutableSetOf(),
    val timerEnergizedSec: MutableMap<String, Double> = mutableMapOf(),
    val timerWasEnergized: MutableSet<String> = mutableSetOf()
)

internal data class MnaVoltageSource(
    val instanceId: String,
    val posNode: Int,
    val negNode: Int,
    val voltage: Double
)

/**
 * Handles Digital Logic simulation, Electromechanical machine updates,
 * Power Converter behavioral equations, and Instrument readouts.
 */
internal object DomainSimulators {

    fun runDigitalSimulation(
        project: CircuitProject,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startTimeMs: Long
    ): SimulationResult {
        val comps = project.components.filter { it.sheetId == netlist.sheetId }
        val steps = 80
        val dt = (config.durationSec / steps).coerceAtLeast(1e-4)
        val timeSeries = mutableListOf<TimeStepSample>()
        val logs = mutableListOf("Digital event-driven logic solver initialized (${comps.size} parts).")

        val flipFlopState = mutableMapOf<String, Boolean>()
        val prevClock = mutableMapOf<String, Boolean>()
        val counterVal = mutableMapOf<String, Int>()
        val nodeLogic = mutableMapOf<Int, Boolean>()
        val nodeHighV = mutableMapOf<Int, Double>()

        for (s in 0..steps) {
            val t = s * dt
            nodeLogic.clear()
            nodeHighV.clear()
            nodeLogic[0] = false
            nodeHighV[0] = 0.0

            // Evaluate sources first
            comps.forEach { c ->
                val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
                when (c.typeId) {
                    "digital_io" -> {
                        val state = c.getParam("state", 1.0) >= 0.5
                        val vcc = c.getParam("vcc", 5.0)
                        pins["out"]?.let { n -> nodeLogic[n] = state; nodeHighV[n] = if (state) vcc else 0.0 }
                    }
                    "clock_gen" -> {
                        val f = c.getParam("frequency", 10.0).coerceAtLeast(0.1)
                        val vcc = c.getParam("vcc", 5.0)
                        val phase = (t * f) % 1.0
                        val high = phase < 0.5
                        pins["clk"]?.let { n -> nodeLogic[n] = high; nodeHighV[n] = if (high) vcc else 0.0 }
                    }
                    "pulse_source", "square_source" -> {
                        if (DiagramSwitchHelper.isSourceEnabled(c)) {
                            val f = c.getParam("frequency", 100.0).coerceAtLeast(0.1)
                            val duty = c.getParam("duty", 50.0) / 100.0
                            val vHi = c.getParam("vHigh", c.getParam("amplitude", 5.0))
                            val high = ((t * f) % 1.0) < duty
                            pins["pos"]?.let { n -> nodeLogic[n] = high; nodeHighV[n] = if (high) vHi else 0.0 }
                        }
                    }
                    "dc_voltage", "battery" -> {
                        if (DiagramSwitchHelper.isSourceEnabled(c)) {
                            val v = c.getParam("voltage", c.getParam("nominalV", 5.0))
                            pins["pos"]?.let { n -> nodeLogic[n] = v >= 2.0; nodeHighV[n] = v }
                        }
                    }
                }
            }

            // Relax combinational logic up to 8 passes
            repeat(8) {
                comps.forEach { c ->
                    val pins = netlist.componentPins[c.instanceId] ?: return@forEach
                    val vcc = c.getParam("vcc", 5.0)
                    fun read(pin: String): Boolean = nodeLogic[pins[pin] ?: 0] ?: false
                    fun write(pin: String, value: Boolean) {
                        val n = pins[pin] ?: return
                        if (n != 0) {
                            nodeLogic[n] = value
                            nodeHighV[n] = if (value) vcc else 0.0
                        }
                    }
                    when (c.typeId) {
                        "and_gate" -> write("y", read("a") && read("b"))
                        "or_gate" -> write("y", read("a") || read("b"))
                        "not_gate" -> write("y", !read("a"))
                        "nand_gate" -> write("y", !(read("a") && read("b")))
                        "nor_gate" -> write("y", !(read("a") || read("b")))
                        "xor_gate" -> write("y", read("a") xor read("b"))
                        "xnor_gate" -> write("y", !(read("a") xor read("b")))
                        "buffer_gate" -> write("y", read("a"))
                        "tristate_buffer" -> if (read("oe")) write("y", read("a"))
                        "mux_2to1" -> write("y", if (read("sel")) read("b") else read("a"))
                        "demux_1to2" -> {
                            val d = read("d")
                            val sel = read("sel")
                            write("y0", if (!sel) d else false)
                            write("y1", if (sel) d else false)
                        }
                        "half_adder" -> {
                            val a = read("a"); val b = read("b")
                            write("s", a xor b); write("c", a && b)
                        }
                        "full_adder" -> {
                            val a = read("a"); val b = read("b"); val cin = read("cin")
                            write("s", (a xor b) xor cin)
                            write("cout", (a && b) || (cin && (a xor b)))
                        }
                        "half_subtractor" -> {
                            val a = read("a"); val b = read("b")
                            write("d", a xor b); write("bo", !a && b)
                        }
                        "full_subtractor" -> {
                            val a = read("a"); val b = read("b")
                            write("d", a xor b); write("bo", !a && b)
                        }
                        "d_latch" -> {
                            if (read("en")) {
                                val d = read("d")
                                flipFlopState[c.instanceId] = d
                            }
                            val q = flipFlopState[c.instanceId] ?: false
                            write("q", q); write("qn", !q)
                        }
                    }
                }
            }

            // Evaluate edge-triggered sequential logic once per step
            comps.forEach { c ->
                val pins = netlist.componentPins[c.instanceId] ?: return@forEach
                val vcc = c.getParam("vcc", 5.0)
                fun read(pin: String): Boolean = nodeLogic[pins[pin] ?: 0] ?: false
                fun write(pin: String, value: Boolean) {
                    val n = pins[pin] ?: return
                    if (n != 0) { nodeLogic[n] = value; nodeHighV[n] = if (value) vcc else 0.0 }
                }
                if (c.typeId == "flip_flop") {
                    val clk = read("clk")
                    val prev = prevClock[c.instanceId] ?: false
                    if (!prev && clk) {
                        val d = read("d")
                        val ffType = c.getStringParam("ffType", "D")
                        val curQ = flipFlopState[c.instanceId] ?: false
                        flipFlopState[c.instanceId] = when (ffType) {
                            "T" -> if (d) !curQ else curQ
                            "JK" -> if (d && !curQ) true else if (d && curQ) false else curQ
                            else -> d
                        }
                    }
                    prevClock[c.instanceId] = clk
                    val q = flipFlopState[c.instanceId] ?: false
                    write("q", q); write("qn", !q)
                } else if (c.typeId == "counter_ic" || c.typeId == "up_down_counter") {
                    val clk = read("clk")
                    val prev = prevClock[c.instanceId] ?: false
                    if (!prev && clk) {
                        val mod = c.getParam("modulus", 16.0).toInt().coerceAtLeast(2)
                        val cur = counterVal[c.instanceId] ?: 0
                        counterVal[c.instanceId] = (cur + 1) % mod
                    }
                    prevClock[c.instanceId] = clk
                    val count = counterVal[c.instanceId] ?: 0
                    write("q0", (count and 1) != 0)
                    write("q1", (count and 2) != 0)
                    write("q", (count and 1) != 0)
                } else if (c.typeId == "microcontroller") {
                    val freq = c.getParam("pwmFreq", 1000.0).coerceAtLeast(1.0)
                    val duty = c.getParam("duty", 50.0) / 100.0
                    val pwmHigh = ((t * freq) % 1.0) < duty
                    write("pwm", pwmHigh)
                    write("gpio", s % 2 == 0)
                }
            }

            val vMap = (0..netlist.nodeCount).associateWith { n -> nodeHighV[n] ?: 0.0 }
            val tel = comps.associate { c ->
                val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
                val outPin = pins["y"] ?: pins["q"] ?: pins["out"] ?: pins["clk"] ?: pins["pwm"] ?: pins.values.firstOrNull() ?: 0
                val isHigh = nodeLogic[outPin] ?: false
                c.instanceId to ComponentSimTelemetry(
                    instanceId = c.instanceId,
                    refDes = c.refDes,
                    voltageDropV = vMap[outPin] ?: 0.0,
                    isConducting = isHigh,
                    logicHigh = isHigh,
                    extraMetricLabel = if (isHigh) "HIGH" else "LOW"
                )
            }
            timeSeries.add(TimeStepSample(t, vMap, emptyMap(), tel))
        }

        val finalSample = timeSeries.last()
        val readings = buildInstrumentReadings(comps, netlist, finalSample.nodeVoltages, emptyMap(), finalSample.componentStates, timeSeries)
        return SimulationResult(
            mode = SimulationMode.DIGITAL_LOGIC,
            converged = true,
            iterationsUsed = 1,
            elapsedMs = System.currentTimeMillis() - startTimeMs,
            netlist = netlist,
            nodeVoltages = finalSample.nodeVoltages,
            branchCurrents = emptyMap(),
            telemetry = finalSample.componentStates,
            timeSeries = timeSeries,
            instrumentReadings = readings,
            drcIssues = netlist.drcIssues,
            solverLogs = logs
        )
    }

    fun evaluateSourceVoltage(c: PlacedComponent, t: Double, isTransient: Boolean): Double {
        return when (c.typeId) {
            "dc_voltage", "programmable_source" -> c.getParam("voltage", 12.0)
            "battery", "battery_bank", "li_ion_battery", "lead_acid_battery", "bess", "bess_container", "bess_cabinet", "fuel_cell" -> {
                val nom = c.getParam("nominalV", 12.0)
                val soc = c.getParam("socPercent", 85.0).coerceIn(0.0, 100.0)
                // Realistic OCV curve: 0.90*Vnom at 0% SOC up to 1.08*Vnom at 100% SOC
                nom * (0.90 + 0.18 * (soc / 100.0))
            }
            "solar_pv_source", "solar_module", "solar_cell", "pv_array" -> {
                val irr = c.getParam("irradiance", 1000.0).coerceIn(0.0, 1400.0)
                val voc = when (c.typeId) {
                    "pv_array" -> c.getParam("seriesCount", 10.0) * 41.0
                    else -> c.getParam("voc", 21.6)
                }
                val tempC = c.getParam("tempC", 25.0)
                if (irr <= 5.0) 0.0 else voc * (0.85 + 0.15 * ln(irr / 1000.0 + 1.0) / ln(2.0)) * (1.0 - 0.003 * (tempC - 25.0))
            }
            "ac_voltage", "sine_source", "grid_connection" -> {
                val amp = if (c.typeId == "grid_connection") c.getParam("voltageRms", 230.0) * sqrt(2.0)
                else c.getParam("amplitude", 12.0)
                val f = c.getParam("frequency", 50.0)
                val phase = c.getParam("phaseDeg", 0.0) * PI / 180.0
                val dc = c.getParam("dcOffset", 0.0)
                if (!isTransient) dc else dc + amp * sin(2.0 * PI * f * t + phase)
            }
            "oscillator", "crystal_osc", "alternator", "wind_turbine", "diesel_generator" -> {
                val amp = if (c.typeId == "diesel_generator") c.getParam("voltage", 400.0) * sqrt(2.0)
                else c.getParam("amplitude", c.getParam("voltage", 5.0))
                val f = c.getParam("frequency", 50.0)
                val speedFactor = if (c.typeId == "wind_turbine") (c.getParam("windSpeed", 9.0) / 12.0).coerceIn(0.0, 1.2) else 1.0
                if (!isTransient) 0.0 else amp * speedFactor * sin(2.0 * PI * f * t)
            }
            "pulse_source" -> {
                val vHi = c.getParam("vHigh", 5.0)
                val vLo = c.getParam("vLow", 0.0)
                val f = c.getParam("frequency", 1000.0).coerceAtLeast(0.1)
                val duty = c.getParam("duty", 50.0) / 100.0
                if (!isTransient) vLo else if (((t * f) % 1.0) < duty) vHi else vLo
            }
            "square_source" -> {
                val amp = c.getParam("amplitude", 5.0)
                val f = c.getParam("frequency", 1000.0).coerceAtLeast(0.1)
                if (!isTransient) 0.0 else if (((t * f) % 1.0) < 0.5) amp else -amp
            }
            "triangle_source" -> {
                val amp = c.getParam("amplitude", 5.0)
                val f = c.getParam("frequency", 1000.0).coerceAtLeast(0.1)
                val p = (t * f) % 1.0
                if (!isTransient) 0.0 else amp * (1.0 - 4.0 * abs(p - 0.5))
            }
            "function_generator" -> {
                val amp = c.getParam("amplitude", 5.0)
                val f = c.getParam("frequency", 1000.0).coerceAtLeast(0.1)
                val dc = c.getParam("dcOffset", 0.0)
                val wf = c.getStringParam("waveform", "Sine")
                if (!isTransient) dc else {
                    val p = (t * f) % 1.0
                    dc + when (wf) {
                        "Square" -> if (p < 0.5) amp else -amp
                        "Triangle" -> amp * (1.0 - 4.0 * abs(p - 0.5))
                        "Pulse" -> if (p < 0.25) amp else 0.0
                        else -> amp * sin(2.0 * PI * f * t)
                    }
                }
            }
            "gen_dc" -> {
                val rpm = c.getParam("rpm", 1500.0)
                val ke = c.getParam("ke", 16.0)
                (rpm / 1000.0) * ke
            }
            else -> 0.0
        }
    }

    fun buildInstrumentReadings(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        nodeVoltages: Map<Int, Double>,
        branchCurrents: Map<String, Double>,
        telemetry: Map<String, ComponentSimTelemetry>,
        timeSeries: List<TimeStepSample>
    ): List<InstrumentReading> {
        val out = mutableListOf<InstrumentReading>()
        comps.forEach { c ->
            val spec = ComponentLibraryRegistry.findByTypeId(c.typeId) ?: return@forEach
            val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
            val t = telemetry[c.instanceId]
            when (c.typeId) {
                "dmm", "voltmeter_analog", "voltmeter_digital" -> {
                    val n1 = pins["p1"] ?: 0
                    val n2 = pins["p2"] ?: 0
                    val dv = (nodeVoltages[n1] ?: 0.0) - (nodeVoltages[n2] ?: 0.0)
                    val rms = if (timeSeries.size > 4) {
                        val vals = timeSeries.map { (it.nodeVoltages[n1] ?: 0.0) - (it.nodeVoltages[n2] ?: 0.0) }
                        sqrt(vals.map { it * it }.average())
                    } else abs(dv)
                    out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, String.format("%.3f V", dv), "RMS: ${String.format("%.3f", rms)} V", "V"))
                }
                "ammeter_dc", "ammeter_ac", "clamp_meter" -> {
                    val i = branchCurrents[c.instanceId] ?: 0.0
                    val rms = if (timeSeries.size > 4) {
                        val vals = timeSeries.map { it.branchCurrents[c.instanceId] ?: 0.0 }
                        sqrt(vals.map { it * it }.average())
                    } else abs(i)
                    out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, formatEng(i, "A"), "RMS: ${formatEng(rms, "A")}", "A"))
                }
                "wattmeter", "energy_meter", "bidirectional_meter" -> {
                    val nIn = pins["in"] ?: pins["p1"] ?: 0
                    val v = nodeVoltages[nIn] ?: 0.0
                    val i = branchCurrents[c.instanceId] ?: 0.0
                    val p = v * i
                    out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, formatEng(p, "W"), "V=${String.format("%.2f", v)}V, I=${formatEng(i, "A")}", "W"))
                }
                "pf_meter" -> {
                    val n1 = pins["p1"] ?: 0
                    val n2 = pins["p2"] ?: 0
                    val pf = if (timeSeries.size > 8) {
                        val vArr = timeSeries.map { (it.nodeVoltages[n1] ?: 0.0) - (it.nodeVoltages[n2] ?: 0.0) }
                        val iArr = timeSeries.map { it.branchCurrents[c.instanceId] ?: 0.0 }
                        val vRms = sqrt(vArr.map { it * it }.average())
                        val iRms = sqrt(iArr.map { it * it }.average())
                        val pAvg = vArr.zip(iArr) { v, i -> v * i }.average()
                        if (vRms * iRms > 1e-9) (pAvg / (vRms * iRms)).coerceIn(-1.0, 1.0) else 1.0
                    } else 1.0
                    val deg = acos(abs(pf)) * 180.0 / PI
                    out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, String.format("PF %.3f", pf), "φ = ${String.format("%.1f", deg)}°", ""))
                }
                "freq_meter", "spectrum_analyzer", "power_quality_analyzer" -> {
                    val n1 = pins["p1"] ?: 0
                    if (timeSeries.size >= 16) {
                        val dt = (timeSeries.last().timeSec - timeSeries.first().timeSec) / (timeSeries.size - 1)
                        val fs = if (dt > 0) 1.0 / dt else 1000.0
                        val samples = timeSeries.map { it.nodeVoltages[n1] ?: 0.0 }
                        val fft = LinearAlgebra.computeFft(samples, fs)
                        out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, "${String.format("%.1f", fft.fundamentalHz)} Hz", "THD: ${String.format("%.2f", fft.thdPercent)}%", "Hz"))
                    } else {
                        out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, "0.0 Hz", "Run Transient", "Hz"))
                    }
                }
                "tachometer" -> {
                    val motor = telemetry.values.firstOrNull { it.motorRpm > 0.0 }
                    val rpm = motor?.motorRpm ?: 0.0
                    val trq = motor?.motorTorqueNm ?: 0.0
                    out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, "${String.format("%.0f", rpm)} RPM", "Torque: ${String.format("%.2f", trq)} N·m", "RPM"))
                }
                "oscilloscope_2ch", "oscilloscope_4ch" -> {
                    val ch1 = nodeVoltages[pins["ch1"] ?: 0] ?: 0.0
                    val ch2 = nodeVoltages[pins["ch2"] ?: 0] ?: 0.0
                    out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, "CH1: ${String.format("%.2f", ch1)}V", "CH2: ${String.format("%.2f", ch2)}V", "V"))
                }
                "logic_analyzer" -> {
                    val d0 = (nodeVoltages[pins["d0"] ?: 0] ?: 0.0) > 2.0
                    val d1 = (nodeVoltages[pins["d1"] ?: 0] ?: 0.0) > 2.0
                    val d2 = (nodeVoltages[pins["d2"] ?: 0] ?: 0.0) > 2.0
                    out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, "D0=${if(d0)1 else 0} D1=${if(d1)1 else 0} D2=${if(d2)1 else 0}", "Logic Probe", ""))
                }
            }
            // Also include any motor/battery status automatically if no dedicated meter
            if (t != null && t.motorRpm > 0.0) {
                out.add(InstrumentReading(c.instanceId, c.refDes, spec.name, "${String.format("%.0f", t.motorRpm)} RPM", "${String.format("%.2f", t.motorTorqueNm)} N·m", "RPM"))
            }
        }
        return out
    }

    fun formatEng(value: Double, unit: String): String {
        val absV = abs(value)
        return when {
            absV < 1e-12 -> "0.00 $unit"
            absV >= 1e6 -> String.format("%.2f M%s", value / 1e6, unit)
            absV >= 1e3 -> String.format("%.2f k%s", value / 1e3, unit)
            absV >= 1.0 -> String.format("%.3f %s", value, unit)
            absV >= 1e-3 -> String.format("%.2f m%s", value * 1e3, unit)
            absV >= 1e-6 -> String.format("%.2f µ%s", value * 1e6, unit)
            else -> String.format("%.2f n%s", value * 1e9, unit)
        }
    }
}
