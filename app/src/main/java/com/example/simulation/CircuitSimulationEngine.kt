package com.example.simulation

import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import kotlin.math.*

/**
 * Genuine Modified Nodal Analysis (MNA) + Newton-Raphson + Companion-Model Transient +
 * Complex Phasor AC + Domain Simulation Engine.
 */
object CircuitSimulationEngine {

    fun simulate(project: CircuitProject, config: SimulationConfig, sheetId: String = "main"): SimulationResult {
        val startMs = System.currentTimeMillis()
        val netlist = ConnectivityEngine.compile(project, sheetId)
        val comps = project.components.filter { it.sheetId == sheetId }

        if (comps.isEmpty() || netlist.nodeCount == 0) {
            return SimulationResult(
                mode = config.mode,
                converged = false,
                iterationsUsed = 0,
                elapsedMs = System.currentTimeMillis() - startMs,
                netlist = netlist,
                nodeVoltages = mapOf(0 to 0.0),
                branchCurrents = emptyMap(),
                telemetry = emptyMap(),
                drcIssues = netlist.drcIssues,
                solverLogs = listOf("Solver aborted: schematic has no active electrical nodes.")
            )
        }

        // Check for critical DRC blocking errors (like shorted voltage sources)
        val blockingErrors = netlist.drcIssues.filter { it.severity == DrcSeverity.ERROR }
        if (blockingErrors.isNotEmpty() && config.mode != SimulationMode.POWER_LOAD_FLOW) {
            return SimulationResult(
                mode = config.mode,
                converged = false,
                iterationsUsed = 0,
                elapsedMs = System.currentTimeMillis() - startMs,
                netlist = netlist,
                nodeVoltages = mapOf(0 to 0.0),
                branchCurrents = emptyMap(),
                telemetry = emptyMap(),
                drcIssues = netlist.drcIssues,
                solverLogs = listOf("Blocked by DRC errors: ${blockingErrors.joinToString { it.title }}")
            )
        }

        return when (config.mode) {
            SimulationMode.DIGITAL_LOGIC -> DomainSimulators.runDigitalSimulation(project, netlist, config, startMs)
            SimulationMode.AC_FREQUENCY -> runAcFrequencySweep(comps, netlist, config, startMs)
            SimulationMode.DC_SWEEP -> runDcSweep(comps, netlist, config, startMs)
            SimulationMode.DC_OPERATING_POINT -> runDcOperatingPoint(comps, netlist, config, startMs)
            SimulationMode.TRANSIENT -> runTransientSimulation(comps, netlist, config, startMs)
            SimulationMode.POWER_LOAD_FLOW -> runLoadFlowAndShortCircuit(comps, netlist, config, startMs)
        }
    }

    private fun runDcOperatingPoint(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val history = TransientHistory()
        val logs = mutableListOf<String>()
        val stepRes = solveMnaStep(comps, netlist, t = 0.0, dt = 1e-3, isTransient = false, history = history, config = config, logs = logs)
            ?: return failedResult(SimulationMode.DC_OPERATING_POINT, netlist, startMs, logs + "MNA matrix singular at DC operating point. Check for floating nodes or missing ground.")

        val readings = DomainSimulators.buildInstrumentReadings(comps, netlist, stepRes.nodeVoltages, stepRes.branchCurrents, stepRes.telemetry, emptyList())
        val (pIn, pOut, eff) = computePowerBalance(comps, stepRes.telemetry)
        return SimulationResult(
            mode = SimulationMode.DC_OPERATING_POINT,
            converged = stepRes.converged,
            iterationsUsed = stepRes.iterations,
            elapsedMs = System.currentTimeMillis() - startMs,
            netlist = netlist,
            nodeVoltages = stepRes.nodeVoltages,
            branchCurrents = stepRes.branchCurrents,
            telemetry = stepRes.telemetry,
            instrumentReadings = readings,
            drcIssues = netlist.drcIssues + stepRes.runtimeIssues,
            solverLogs = logs,
            totalInputPowerW = pIn,
            totalDissipatedPowerW = pOut,
            efficiencyPercent = eff
        )
    }

    private fun runTransientSimulation(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val history = TransientHistory()
        // Initialize capacitor & battery states
        comps.forEach { c ->
            if (c.typeId == "capacitor" || c.typeId == "polarized_capacitor") {
                history.capPrevVoltage[c.instanceId] = c.getParam("initialV", 0.0)
            }
            if (c.typeId == "inductor" || c.typeId == "var_inductor") {
                history.indPrevCurrent[c.instanceId] = c.getParam("initialI", 0.0)
            }
            if (c.typeId in setOf("battery", "battery_bank", "li_ion_battery", "lead_acid_battery", "bess")) {
                history.batterySoc[c.instanceId] = c.getParam("socPercent", 85.0)
            }
        }

        val steps = (config.durationSec / config.timeStepSec).roundToInt().coerceIn(20, 600)
        val dt = config.durationSec / steps
        val samples = mutableListOf<TimeStepSample>()
        val logs = mutableListOf("Transient Backward-Euler MNA started: $steps steps, Δt = ${DomainSimulators.formatEng(dt, "s")}")
        var totalIter = 0
        var lastStep: StepSolution? = null

        for (step in 0..steps) {
            val t = step * dt
            val sol = solveMnaStep(comps, netlist, t = t, dt = dt, isTransient = true, history = history, config = config, logs = logs)
            if (sol == null) {
                logs.add("Convergence failure at t = ${DomainSimulators.formatEng(t, "s")}.")
                return failedResult(SimulationMode.TRANSIENT, netlist, startMs, logs)
            }
            totalIter += sol.iterations
            lastStep = sol

            // Update reactive companion memory, motor dynamics, battery SOC, and fuse state
            comps.forEach { c ->
                val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
                when (c.typeId) {
                    "capacitor", "polarized_capacitor", "var_capacitor" -> {
                        val n1 = pins["p1"] ?: pins["pos"] ?: 0
                        val n2 = pins["p2"] ?: pins["neg"] ?: 0
                        history.capPrevVoltage[c.instanceId] = (sol.nodeVoltages[n1] ?: 0.0) - (sol.nodeVoltages[n2] ?: 0.0)
                    }
                    "inductor", "var_inductor" -> {
                        history.indPrevCurrent[c.instanceId] = sol.branchCurrents[c.instanceId] ?: 0.0
                    }
                    "fuse" -> {
                        val i = abs(sol.branchCurrents[c.instanceId] ?: 0.0)
                        if (i > c.getParam("ratedCurrent", 5.0)) {
                            history.fuseBlown.add(c.instanceId)
                        }
                    }
                    "battery", "battery_bank", "li_ion_battery", "lead_acid_battery" -> {
                        val capAh = c.getParam("capacityAh", 10.0).coerceAtLeast(0.01)
                        val i = sol.branchCurrents[c.instanceId] ?: 0.0
                        val prevSoc = history.batterySoc[c.instanceId] ?: c.getParam("socPercent", 85.0)
                        val deltaSoc = -(i * dt / 3600.0) / capAh * 100.0
                        history.batterySoc[c.instanceId] = (prevSoc + deltaSoc).coerceIn(0.0, 100.0)
                    }
                    "motor_dc", "motor_1ph_ind", "motor_3ph_ind", "motor_sync", "motor_bldc", "motor_universal" -> {
                        val i = abs(sol.branchCurrents[c.instanceId] ?: 0.0)
                        val kt = c.getParam("kt", 0.12)
                        val tLoad = c.getParam("loadTorque", 0.2)
                        val j = c.getParam("inertia", 0.02).coerceAtLeast(0.0005)
                        val omega = history.motorOmegaRad[c.instanceId] ?: 0.0
                        val tEm = kt * i
                        val damp = 0.015 * omega
                        val dOmega = ((tEm - tLoad - damp) / j) * dt
                        history.motorOmegaRad[c.instanceId] = (omega + dOmega).coerceAtLeast(0.0)
                    }
                }
            }

            samples.add(TimeStepSample(t, sol.nodeVoltages, sol.branchCurrents, sol.telemetry))
        }

        val finalSol = lastStep!!
        val readings = DomainSimulators.buildInstrumentReadings(comps, netlist, finalSol.nodeVoltages, finalSol.branchCurrents, finalSol.telemetry, samples)
        val (pIn, pOut, eff) = computePowerBalance(comps, finalSol.telemetry)

        return SimulationResult(
            mode = SimulationMode.TRANSIENT,
            converged = true,
            iterationsUsed = totalIter,
            elapsedMs = System.currentTimeMillis() - startMs,
            netlist = netlist,
            nodeVoltages = finalSol.nodeVoltages,
            branchCurrents = finalSol.branchCurrents,
            telemetry = finalSol.telemetry,
            timeSeries = samples,
            instrumentReadings = readings,
            drcIssues = netlist.drcIssues + finalSol.runtimeIssues,
            solverLogs = logs,
            totalInputPowerW = pIn,
            totalDissipatedPowerW = pOut,
            efficiencyPercent = eff
        )
    }

    private fun runDcSweep(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val primarySrc = comps.firstOrNull { it.typeId in setOf("dc_voltage", "battery", "programmable_source", "solar_pv_source") }
        val logs = mutableListOf<String>()
        if (primarySrc == null) {
            return failedResult(SimulationMode.DC_SWEEP, netlist, startMs, listOf("DC Sweep requires at least one DC Voltage/Battery source."))
        }
        val sweepPoints = mutableListOf<DcSweepPoint>()
        val history = TransientHistory()
        var lastSol: StepSolution? = null
        val nSteps = config.dcSweepSteps.coerceIn(10, 200)

        for (i in 0..nSteps) {
            val vVal = config.dcSweepStartV + (config.dcSweepEndV - config.dcSweepStartV) * i / nSteps
            val modifiedComps = comps.map {
                if (it.instanceId == primarySrc.instanceId) {
                    it.copy(numericParams = it.numericParams + ("voltage" to vVal) + ("nominalV" to vVal))
                } else it
            }
            val sol = solveMnaStep(modifiedComps, netlist, 0.0, 1e-3, false, history, config, logs)
            if (sol != null) {
                lastSol = sol
                sweepPoints.add(DcSweepPoint(vVal, sol.nodeVoltages, sol.branchCurrents))
            }
        }
        val finalSol = lastSol ?: return failedResult(SimulationMode.DC_SWEEP, netlist, startMs, logs + "DC Sweep failed to converge.")
        logs.add("DC Sweep completed over ${sweepPoints.size} points (${config.dcSweepStartV}V..${config.dcSweepEndV}V) on ${primarySrc.refDes}.")
        return SimulationResult(
            mode = SimulationMode.DC_SWEEP,
            converged = true,
            iterationsUsed = sweepPoints.size,
            elapsedMs = System.currentTimeMillis() - startMs,
            netlist = netlist,
            nodeVoltages = finalSol.nodeVoltages,
            branchCurrents = finalSol.branchCurrents,
            telemetry = finalSol.telemetry,
            dcSweepPoints = sweepPoints,
            drcIssues = netlist.drcIssues,
            solverLogs = logs
        )
    }

    private fun runAcFrequencySweep(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val n = netlist.nodeCount
        val logs = mutableListOf("AC Small-Signal Complex Phasor MNA (${config.acStartHz} Hz .. ${config.acStopHz} Hz)")
        val fMin = config.acStartHz.coerceAtLeast(0.1)
        val fMax = config.acStopHz.coerceAtLeast(fMin * 2.0)
        val decades = log10(fMax / fMin)
        val totalPts = (decades * config.acPointsPerDecade).roundToInt().coerceIn(12, 160)

        val acSources = comps.filter {
            it.typeId in setOf("ac_voltage", "sine_source", "function_generator", "grid_connection", "oscillator", "dc_voltage")
        }
        val acPoints = mutableListOf<AcFrequencyPoint>()

        for (k in 0..totalPts) {
            val freq = fMin * 10.0.pow(decades * k / totalPts)
            val omega = 2.0 * PI * freq
            val vSources = acSources.filter {
                it.typeId != "dc_voltage" || acSources.none { s -> s.typeId != "dc_voltage" }
            }
            val m = vSources.size
            val dim = n + m
            val mat = Array(dim) { Array(dim) { Complex(0.0, 0.0) } }
            val rhs = Array(dim) { Complex(0.0, 0.0) }

            for (i in 0 until n) mat[i][i] = Complex(1e-9, 0.0) // Gmin

            comps.forEach { c ->
                val pins = netlist.componentPins[c.instanceId] ?: return@forEach
                when (c.typeId) {
                    "resistor", "var_resistor", "thermistor", "ldr", "terminal_block", "fuse", "circuit_breaker", "switch_spst", "mcb", "mccb" -> {
                        val r = when (c.typeId) {
                            "var_resistor" -> c.getParam("maxResistance", 10000.0) * (c.getParam("wiperPos", 50.0) / 100.0)
                            "switch_spst", "circuit_breaker", "mcb", "mccb" -> if (c.getParam("closed", 1.0) >= 0.5) 0.01 else 1e8
                            else -> c.getParam("resistance", 1000.0)
                        }.coerceAtLeast(1e-4)
                        stampAdmittanceComplex(mat, pins["p1"] ?: 0, pins["p2"] ?: 0, Complex(1.0 / r, 0.0))
                    }
                    "capacitor", "polarized_capacitor", "var_capacitor" -> {
                        val cap = c.getParam("capacitance", 100e-6).coerceAtLeast(1e-12)
                        val esr = c.getParam("esr", 0.05)
                        val z = Complex(esr, -1.0 / (omega * cap))
                        stampAdmittanceComplex(mat, pins["p1"] ?: pins["pos"] ?: 0, pins["p2"] ?: pins["neg"] ?: 0, Complex(1.0, 0.0) / z)
                    }
                    "inductor", "var_inductor" -> {
                        val l = c.getParam("inductance", 10e-3).coerceAtLeast(1e-9)
                        val dcr = c.getParam("dcr", 0.2)
                        val z = Complex(dcr, omega * l)
                        stampAdmittanceComplex(mat, pins["p1"] ?: 0, pins["p2"] ?: 0, Complex(1.0, 0.0) / z)
                    }
                    "pn_diode", "schottky_diode", "led", "zener_diode" -> {
                        stampAdmittanceComplex(mat, pins["anode"] ?: 0, pins["cathode"] ?: 0, Complex(1.0 / 50.0, 0.0))
                    }
                    "ammeter_dc", "ammeter_ac", "wattmeter", "energy_meter", "clamp_meter" -> {
                        stampAdmittanceComplex(mat, pins["p1"] ?: pins["in"] ?: 0, pins["p2"] ?: pins["out"] ?: 0, Complex(1000.0, 0.0))
                    }
                    "dmm", "voltmeter_analog", "voltmeter_digital" -> {
                        stampAdmittanceComplex(mat, pins["p1"] ?: 0, pins["p2"] ?: 0, Complex(1e-7, 0.0))
                    }
                }
            }

            vSources.forEachIndexed { idx, src ->
                val pins = netlist.componentPins[src.instanceId] ?: emptyMap()
                val np = pins["pos"] ?: pins["out"] ?: 0
                val nn = pins["neg"] ?: pins["gnd"] ?: 0
                val row = n + idx
                if (np > 0) { mat[np - 1][row] = Complex(1.0, 0.0); mat[row][np - 1] = Complex(1.0, 0.0) }
                if (nn > 0) { mat[nn - 1][row] = Complex(-1.0, 0.0); mat[row][nn - 1] = Complex(-1.0, 0.0) }
                val amp = src.getParam("amplitude", src.getParam("voltage", 1.0)).coerceAtLeast(1e-3)
                val ph = src.getParam("phaseDeg", 0.0) * PI / 180.0
                rhs[row] = Complex(amp * cos(ph), amp * sin(ph))
            }

            val sol = LinearAlgebra.solveComplex(mat, rhs) ?: continue
            val magMap = mutableMapOf<Int, Double>(0 to 0.0)
            val dbMap = mutableMapOf<Int, Double>(0 to -120.0)
            val phMap = mutableMapOf<Int, Double>(0 to 0.0)
            val refAmp = vSources.firstOrNull()?.getParam("amplitude", 1.0)?.coerceAtLeast(1e-3) ?: 1.0
            for (node in 1..n) {
                val cVal = sol[node - 1]
                val mAbs = cVal.abs()
                magMap[node] = mAbs
                dbMap[node] = 20.0 * log10((mAbs / refAmp).coerceAtLeast(1e-6))
                phMap[node] = cVal.phaseDeg()
            }
            acPoints.add(AcFrequencyPoint(freq, dbMap, phMap, magMap))
        }

        val lastV = acPoints.lastOrNull()?.nodeVoltagesMag ?: mapOf(0 to 0.0)
        return SimulationResult(
            mode = SimulationMode.AC_FREQUENCY,
            converged = acPoints.isNotEmpty(),
            iterationsUsed = acPoints.size,
            elapsedMs = System.currentTimeMillis() - startMs,
            netlist = netlist,
            nodeVoltages = lastV,
            branchCurrents = emptyMap(),
            telemetry = emptyMap(),
            acPoints = acPoints,
            drcIssues = netlist.drcIssues,
            solverLogs = logs
        )
    }

    private fun runLoadFlowAndShortCircuit(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val dcRes = runDcOperatingPoint(comps, netlist, config, startMs)
        val totalSrcV = comps.filter { it.typeId in setOf("dc_voltage", "ac_voltage", "grid_connection", "three_phase_source", "battery") }
            .maxOfOrNull { it.getParam("voltage", it.getParam("voltageRms", it.getParam("amplitude", 230.0))) } ?: 230.0
        val minLoopR = comps.filter { it.typeId in setOf("resistor", "grid_connection", "dc_voltage") }
            .sumOf { it.getParam("internalR", it.getParam("gridR", it.getParam("resistance", 0.05))) }
            .coerceAtLeast(0.05)
        val isc = totalSrcV / minLoopR
        return dcRes.copy(
            mode = SimulationMode.POWER_LOAD_FLOW,
            shortCircuitCurrentA = isc,
            solverLogs = dcRes.solverLogs + "Short-circuit fault estimate: Isc ≈ ${DomainSimulators.formatEng(isc, "A")} (Zth ≈ ${String.format("%.3f", minLoopR)} Ω)"
        )
    }

    private data class StepSolution(
        val converged: Boolean,
        val iterations: Int,
        val nodeVoltages: Map<Int, Double>,
        val branchCurrents: Map<String, Double>,
        val telemetry: Map<String, ComponentSimTelemetry>,
        val runtimeIssues: List<DrcIssue>
    )

    private fun solveMnaStep(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        t: Double,
        dt: Double,
        isTransient: Boolean,
        history: TransientHistory,
        config: SimulationConfig,
        logs: MutableList<String>
    ): StepSolution? {
        val n = netlist.nodeCount
        // Identify independent & dependent voltage-source branches requiring extra MNA rows
        val vSourceEntries = mutableListOf<MnaVoltageSource>()
        comps.forEach { c ->
            val pins = netlist.componentPins[c.instanceId] ?: return@forEach
            when (c.typeId) {
                "dc_voltage", "ac_voltage", "sine_source", "pulse_source", "square_source",
                "triangle_source", "function_generator", "battery", "battery_bank",
                "li_ion_battery", "lead_acid_battery", "solar_pv_source", "solar_module",
                "solar_cell", "pv_array", "programmable_source", "grid_connection", "fuel_cell", "bess" -> {
                    val v = DomainSimulators.evaluateSourceVoltage(c, t, isTransient)
                    vSourceEntries.add(MnaVoltageSource(c.instanceId, pins["pos"] ?: 0, pins["neg"] ?: 0, v))
                }
                "oscillator", "crystal_osc", "alternator", "wind_turbine" -> {
                    val v = DomainSimulators.evaluateSourceVoltage(c, t, isTransient)
                    vSourceEntries.add(MnaVoltageSource(c.instanceId, pins["out"] ?: 0, pins["gnd"] ?: 0, v))
                }
                "gen_dc" -> {
                    val v = DomainSimulators.evaluateSourceVoltage(c, t, isTransient)
                    vSourceEntries.add(MnaVoltageSource(c.instanceId, pins["p1"] ?: 0, pins["p2"] ?: 0, v))
                }
                "three_phase_source", "gen_sync" -> {
                    val vL = c.getParam("lineVoltageRms", c.getParam("ratedV", 400.0)) / sqrt(3.0) * sqrt(2.0)
                    val f = c.getParam("frequency", 50.0)
                    val nNode = pins["n"] ?: 0
                    val v1 = if (isTransient) vL * sin(2.0 * PI * f * t) else 0.0
                    val v2 = if (isTransient) vL * sin(2.0 * PI * f * t - 2.0 * PI / 3.0) else 0.0
                    val v3 = if (isTransient) vL * sin(2.0 * PI * f * t + 2.0 * PI / 3.0) else 0.0
                    vSourceEntries.add(MnaVoltageSource("${c.instanceId}_l1", pins["l1"] ?: 0, nNode, v1))
                    vSourceEntries.add(MnaVoltageSource("${c.instanceId}_l2", pins["l2"] ?: 0, nNode, v2))
                    vSourceEntries.add(MnaVoltageSource("${c.instanceId}_l3", pins["l3"] ?: 0, nNode, v3))
                }
            }
        }

        val m = vSourceEntries.size
        val dim = n + m
        if (dim == 0) return null

        var prevX = DoubleArray(dim)
        var converged = false
        var iterUsed = 0

        for (iter in 1..config.maxNrIterations) {
            iterUsed = iter
            val a = Array(dim) { DoubleArray(dim) }
            val b = DoubleArray(dim)

            // Gmin stabilization to ground prevents singular matrices on floating subcircuits
            for (i in 0 until n) a[i][i] += 1e-9

            // Stamp voltage sources
            vSourceEntries.forEachIndexed { idx, vs ->
                val row = n + idx
                if (vs.posNode > 0) { a[vs.posNode - 1][row] += 1.0; a[row][vs.posNode - 1] += 1.0 }
                if (vs.negNode > 0) { a[vs.negNode - 1][row] -= 1.0; a[row][vs.negNode - 1] -= 1.0 }
                b[row] += vs.voltage
            }

            // Stamp linear, reactive companion, and nonlinear Newton-Raphson elements
            comps.forEach { c ->
                val pins = netlist.componentPins[c.instanceId] ?: return@forEach
                val vNode: (Int) -> Double = { node -> if (node <= 0 || node > n) 0.0 else prevX[node - 1] }

                when (c.typeId) {
                    "resistor", "terminal_block" -> {
                        val r0 = c.getParam("resistance", 1000.0).coerceAtLeast(1e-4)
                        val tC = c.getParam("tempC", 25.0)
                        val tcr = c.getParam("tcr", 0.0)
                        val r = r0 * (1.0 + tcr * 1e-6 * (tC - 25.0))
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1.0 / r.coerceAtLeast(1e-4))
                    }
                    "var_resistor" -> {
                        val r = (c.getParam("maxResistance", 10000.0) * c.getParam("wiperPos", 50.0) / 100.0).coerceAtLeast(1e-2)
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1.0 / r)
                    }
                    "potentiometer" -> {
                        val rTot = c.getParam("resistance", 10000.0).coerceAtLeast(1.0)
                        val ratio = (c.getParam("wiperPos", 50.0) / 100.0).coerceIn(0.01, 0.99)
                        val r1 = rTot * ratio
                        val r2 = rTot * (1.0 - ratio)
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0; val w = pins["wiper"] ?: 0
                        stampConductance(a, p1, w, 1.0 / r1)
                        stampConductance(a, w, p2, 1.0 / r2)
                    }
                    "thermistor" -> {
                        val r25 = c.getParam("r25", 10000.0)
                        val beta = c.getParam("beta", 3950.0)
                        val tK = c.getParam("tempC", 25.0) + 273.15
                        val r = r25 * exp(beta * (1.0 / tK - 1.0 / 298.15))
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1.0 / r.coerceAtLeast(1.0))
                    }
                    "ldr" -> {
                        val lux = c.getParam("lux", 500.0).coerceAtLeast(0.1)
                        val r = (400000.0 / lux).coerceIn(50.0, c.getParam("darkR", 1e6))
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1.0 / r)
                    }
                    "fuse" -> {
                        val blown = c.instanceId in history.fuseBlown
                        val r = if (blown) 1e8 else c.getParam("resistance", 0.02).coerceAtLeast(1e-4)
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1.0 / r)
                    }
                    "switch_spst", "isolator", "circuit_breaker", "mcb", "mccb", "acb", "vcb", "rccb", "rcbo", "elcb", "fuse_switch" -> {
                        val closed = c.getParam("closed", 1.0) >= 0.5
                        val ron = c.getParam("ron", 0.01).coerceAtLeast(1e-4)
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, if (closed) 1.0 / ron else 1e-8)
                    }
                    "push_button" -> {
                        val pressed = c.getParam("pressed", 0.0) >= 0.5
                        val nc = c.getParam("normallyClosed", 0.0) >= 0.5
                        val closed = if (nc) !pressed else pressed
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, if (closed) 100.0 else 1e-8)
                    }
                    "relay", "contactor" -> {
                        val c1 = pins["c1"] ?: 0; val c2 = pins["c2"] ?: 0
                        val rCoil = c.getParam("coilResistance", 200.0).coerceAtLeast(1.0)
                        stampConductance(a, c1, c2, 1.0 / rCoil)
                        val vCoil = abs(vNode(c1) - vNode(c2))
                        val closed = vCoil >= c.getParam("coilVoltage", 12.0) * 0.75
                        stampConductance(a, pins["no"] ?: 0, pins["com"] ?: 0, if (closed) 100.0 else 1e-8)
                    }
                    "capacitor", "polarized_capacitor", "var_capacitor" -> {
                        val p1 = pins["p1"] ?: pins["pos"] ?: 0
                        val p2 = pins["p2"] ?: pins["neg"] ?: 0
                        val leakR = c.getParam("leakageR", 1e8).coerceAtLeast(1e3)
                        stampConductance(a, p1, p2, 1.0 / leakR)
                        if (isTransient) {
                            val cap = c.getParam("capacitance", 100e-6).coerceAtLeast(1e-12)
                            val geq = cap / dt
                            val vPrev = history.capPrevVoltage[c.instanceId] ?: c.getParam("initialV", 0.0)
                            val ieq = geq * vPrev
                            stampConductance(a, p1, p2, geq)
                            stampCurrentSource(b, p1, p2, -ieq) // pushes current out of p1 matching I = C(V - Vprev)/dt
                        }
                    }
                    "inductor", "var_inductor" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                        val dcr = c.getParam("dcr", 0.2).coerceAtLeast(1e-3)
                        if (!isTransient) {
                            stampConductance(a, p1, p2, 1.0 / dcr)
                        } else {
                            val l = c.getParam("inductance", 10e-3).coerceAtLeast(1e-9)
                            val geq = dt / l
                            val rTotal = (1.0 / geq) + dcr
                            val gEff = 1.0 / rTotal
                            val iPrev = history.indPrevCurrent[c.instanceId] ?: c.getParam("initialI", 0.0)
                            stampConductance(a, p1, p2, gEff)
                            stampCurrentSource(b, p1, p2, iPrev * (1.0 / geq) * gEff)
                        }
                    }
                    "current_source" -> {
                        stampCurrentSource(b, pins["neg"] ?: 0, pins["pos"] ?: 0, c.getParam("current", 1.0))
                    }
                    "pn_diode", "schottky_diode", "led", "photodiode", "power_diode", "voltage_reference" -> {
                        val anode = pins["anode"] ?: 0; val cathode = pins["cathode"] ?: 0
                        val vf = c.getParam("vf", c.getParam("vref", 0.7))
                        val ron = c.getParam("ron", 0.25).coerceAtLeast(0.01)
                        val vd = vNode(anode) - vNode(cathode)
                        val conducting = vd >= vf * 0.9
                        val g = if (conducting) 1.0 / ron else 1e-7
                        stampConductance(a, anode, cathode, g)
                        if (conducting) stampCurrentSource(b, cathode, anode, vf / ron)
                    }
                    "zener_diode", "tvs_diode" -> {
                        val anode = pins["anode"] ?: 0; val cathode = pins["cathode"] ?: 0
                        val vf = c.getParam("vf", 0.7)
                        val vz = c.getParam("vz", 5.1)
                        val rz = c.getParam("rz", 2.0).coerceAtLeast(0.1)
                        val vd = vNode(anode) - vNode(cathode)
                        when {
                            vd >= vf -> {
                                stampConductance(a, anode, cathode, 1.0 / rz)
                                stampCurrentSource(b, cathode, anode, vf / rz)
                            }
                            vd <= -vz -> {
                                stampConductance(a, anode, cathode, 1.0 / rz)
                                stampCurrentSource(b, anode, cathode, vz / rz)
                            }
                            else -> stampConductance(a, anode, cathode, 1e-7)
                        }
                    }
                    "bridge_rectifier_ic", "rect_1ph_bridge" -> {
                        val ac1 = pins["ac1"] ?: 0; val ac2 = pins["ac2"] ?: 0
                        val pos = pins["pos"] ?: 0; val neg = pins["neg"] ?: 0
                        val vf = c.getParam("vf", 0.7)
                        val ron = c.getParam("ron", 0.1).coerceAtLeast(0.01)
                        val bridgeDiodes = listOf(ac1 to pos, ac2 to pos, neg to ac1, neg to ac2)
                        bridgeDiodes.forEach { (da, dk) ->
                            val vd = vNode(da) - vNode(dk)
                            if (vd >= vf) {
                                stampConductance(a, da, dk, 1.0 / ron)
                                stampCurrentSource(b, dk, da, vf / ron)
                            } else {
                                stampConductance(a, da, dk, 1e-7)
                            }
                        }
                    }
                    "bjt_npn" -> {
                        val base = pins["b_g"] ?: 0; val col = pins["c_d"] ?: 0; val emit = pins["e_s"] ?: 0
                        val vbe = vNode(base) - vNode(emit)
                        val vbeOn = c.getParam("vbeOn", 0.7)
                        val beta = c.getParam("beta", 150.0)
                        if (vbe >= vbeOn) {
                            stampConductance(a, base, emit, 1.0 / 50.0)
                            stampCurrentSource(b, emit, base, vbeOn / 50.0)
                            val ib = ((vbe - vbeOn) / 50.0).coerceAtLeast(0.0)
                            val vce = vNode(col) - vNode(emit)
                            if (vce > 0.2) {
                                val ic = (beta * ib).coerceAtMost(20.0)
                                stampCurrentSource(b, col, emit, ic)
                            } else {
                                stampConductance(a, col, emit, 1.0 / 0.5)
                            }
                        } else {
                            stampConductance(a, base, emit, 1e-7)
                            stampConductance(a, col, emit, 1e-7)
                        }
                    }
                    "bjt_pnp" -> {
                        val base = pins["b_g"] ?: 0; val col = pins["c_d"] ?: 0; val emit = pins["e_s"] ?: 0
                        val veb = vNode(emit) - vNode(base)
                        val vebOn = c.getParam("vbeOn", 0.7)
                        val beta = c.getParam("beta", 150.0)
                        if (veb >= vebOn) {
                            stampConductance(a, emit, base, 1.0 / 50.0)
                            stampCurrentSource(b, base, emit, vebOn / 50.0)
                            val ib = ((veb - vebOn) / 50.0).coerceAtLeast(0.0)
                            stampCurrentSource(b, emit, col, (beta * ib).coerceAtMost(20.0))
                        } else {
                            stampConductance(a, emit, base, 1e-7)
                            stampConductance(a, emit, col, 1e-7)
                        }
                    }
                    "mosfet_n", "igbt" -> {
                        val gate = pins["b_g"] ?: 0; val drain = pins["c_d"] ?: 0; val src = pins["e_s"] ?: 0
                        val vgs = vNode(gate) - vNode(src)
                        val vth = c.getParam("vth", 3.0)
                        val rdsOn = c.getParam("rdsOn", c.getParam("vceSat", 0.05)).coerceAtLeast(0.005)
                        stampConductance(a, gate, src, 1e-9)
                        if (vgs >= vth) {
                            val overdrive = (vgs - vth).coerceAtLeast(0.1)
                            val gCh = (1.0 / rdsOn) * (overdrive / 5.0).coerceIn(0.2, 1.0)
                            stampConductance(a, drain, src, gCh)
                        } else {
                            stampConductance(a, drain, src, 1e-7)
                        }
                    }
                    "mosfet_p" -> {
                        val gate = pins["b_g"] ?: 0; val drain = pins["c_d"] ?: 0; val src = pins["e_s"] ?: 0
                        val vsg = vNode(src) - vNode(gate)
                        val vth = c.getParam("vth", 3.5)
                        val rdsOn = c.getParam("rdsOn", 0.1).coerceAtLeast(0.005)
                        stampConductance(a, gate, src, 1e-9)
                        stampConductance(a, src, drain, if (vsg >= vth) 1.0 / rdsOn else 1e-7)
                    }
                    "opamp", "comparator", "instrumentation_amp", "diff_amp" -> {
                        val vp = pins["vp"] ?: 0; val vn = pins["vn"] ?: 0; val out = pins["out"] ?: 0
                        stampConductance(a, vp, vn, 1e-8)
                        val gain = if (c.typeId == "opamp") 1000.0 else c.getParam("gain", 100.0)
                        val vMax = c.getParam("vRailPos", c.getParam("vHigh", 15.0))
                        val vMin = c.getParam("vRailNeg", c.getParam("vLow", -15.0))
                        val targetV = (gain * (vNode(vp) - vNode(vn))).coerceIn(vMin, vMax)
                        val rOut = 10.0
                        stampConductance(a, out, 0, 1.0 / rOut)
                        stampCurrentSource(b, 0, out, targetV / rOut)
                    }
                    "voltage_regulator", "linear_regulator", "adjustable_regulator" -> {
                        val vin = pins["vin"] ?: 0; val gnd = pins["gnd"] ?: 0; val vout = pins["vout"] ?: 0
                        val vTarget = c.getParam("vout", 5.0)
                        val dropout = c.getParam("dropout", 1.5)
                        val vInVal = vNode(vin) - vNode(gnd)
                        val regV = (vInVal - dropout).coerceIn(0.0, vTarget)
                        stampConductance(a, vin, gnd, 1e-4)
                        stampConductance(a, vout, gnd, 1.0 / 0.1)
                        stampCurrentSource(b, gnd, vout, regV / 0.1)
                    }
                    "buck_converter", "boost_converter", "buck_boost_conv", "sepic_conv", "cuk_conv", "flyback_conv", "forward_conv", "mppt_controller" -> {
                        val vin = pins["vin"] ?: pins["pv_p"] ?: 0
                        val gnd = pins["gnd"] ?: 0
                        val vout = pins["vout"] ?: pins["bat_p"] ?: 0
                        val d = (c.getParam("duty", 50.0) / 100.0).coerceIn(0.05, 0.92)
                        val nRatio = c.getParam("turnsRatio", 0.5)
                        val vInVal = (vNode(vin) - vNode(gnd)).coerceAtLeast(0.0)
                        val vTarget = when (c.typeId) {
                            "buck_converter" -> vInVal * d
                            "boost_converter" -> vInVal / (1.0 - d)
                            "buck_boost_conv", "sepic_conv", "cuk_conv" -> vInVal * d / (1.0 - d)
                            "flyback_conv" -> vInVal * nRatio * d / (1.0 - d)
                            "forward_conv" -> vInVal * nRatio * d
                            "mppt_controller" -> c.getParam("vOutTarget", 48.0).coerceAtMost(vInVal * 1.8)
                            else -> vInVal * d
                        }
                        stampConductance(a, vin, gnd, 1e-3)
                        stampConductance(a, vout, gnd, 1.0 / 0.1)
                        stampCurrentSource(b, gnd, vout, vTarget / 0.1)
                    }
                    "transformer", "xfmr_1ph" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                        val s1 = pins["s1"] ?: 0; val s2 = pins["s2"] ?: 0
                        val vp = c.getParam("primaryV", 230.0).coerceAtLeast(0.1)
                        val vs = c.getParam("secondaryV", 24.0).coerceAtLeast(0.1)
                        val ratio = vs / vp
                        val rW = c.getParam("windingR", 0.5).coerceAtLeast(0.05)
                        stampConductance(a, p1, p2, 1.0 / (rW * 20.0))
                        val vPri = vNode(p1) - vNode(p2)
                        stampConductance(a, s1, s2, 1.0 / rW)
                        stampCurrentSource(b, s2, s1, (vPri * ratio) / rW)
                    }
                    "motor_dc", "motor_1ph_ind", "motor_universal" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                        val ra = c.getParam("ra", 2.0).coerceAtLeast(0.1)
                        val kt = c.getParam("kt", 0.1)
                        val omega = history.motorOmegaRad[c.instanceId] ?: 0.0
                        val backEmf = kt * omega
                        stampConductance(a, p1, p2, 1.0 / ra)
                        stampCurrentSource(b, p2, p1, backEmf / ra)
                    }
                    "motor_3ph_ind", "motor_sync", "motor_bldc" -> {
                        val l1 = pins["l1"] ?: 0; val l2 = pins["l2"] ?: 0; val l3 = pins["l3"] ?: 0
                        val pRated = c.getParam("ratedPowerW", 2200.0).coerceAtLeast(10.0)
                        val vRated = c.getParam("ratedV", 400.0).coerceAtLeast(10.0)
                        val rEq = (vRated * vRated) / pRated
                        stampConductance(a, l1, l2, 1.0 / rEq)
                        stampConductance(a, l2, l3, 1.0 / rEq)
                        stampConductance(a, l3, l1, 1.0 / rEq)
                    }
                    "ammeter_dc", "ammeter_ac", "wattmeter", "energy_meter", "pf_meter", "clamp_meter", "bidirectional_meter" -> {
                        val p1 = pins["p1"] ?: pins["in"] ?: 0
                        val p2 = pins["p2"] ?: pins["out"] ?: 0
                        stampConductance(a, p1, p2, 1000.0) // 1 mΩ shunt
                    }
                    "dmm", "voltmeter_analog", "voltmeter_digital", "freq_meter", "lcr_meter", "oscilloscope_2ch", "oscilloscope_4ch", "spectrum_analyzer" -> {
                        val p1 = pins["p1"] ?: pins["ch1"] ?: 0
                        val p2 = pins["p2"] ?: pins["gnd"] ?: 0
                        stampConductance(a, p1, p2, 1e-7) // 10 MΩ input impedance
                    }
                }
            }

            val nextX = LinearAlgebra.solveReal(a, b) ?: return null
            var maxDiff = 0.0
            for (i in 0 until n) {
                maxDiff = max(maxDiff, abs(nextX[i] - prevX[i]))
            }
            prevX = nextX
            if (maxDiff < config.convergenceTolV) {
                converged = true
                break
            }
        }

        val nodeVoltages = mutableMapOf(0 to 0.0)
        for (i in 1..n) nodeVoltages[i] = prevX[i - 1]

        // Compute branch currents & rich telemetry
        val branchCurrents = mutableMapOf<String, Double>()
        val telemetry = mutableMapOf<String, ComponentSimTelemetry>()
        val runtimeIssues = mutableListOf<DrcIssue>()

        vSourceEntries.forEachIndexed { idx, vs ->
            branchCurrents[vs.instanceId] = prevX[n + idx]
        }

        comps.forEach { c ->
            val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
            val n1 = pins.values.elementAtOrElse(0) { 0 }
            val n2 = pins.values.elementAtOrElse(1) { 0 }
            val v1 = nodeVoltages[n1] ?: 0.0
            val v2 = nodeVoltages[n2] ?: 0.0
            val dv = v1 - v2

            val current = when (c.typeId) {
                "resistor", "terminal_block" -> dv / c.getParam("resistance", 1000.0).coerceAtLeast(1e-4)
                "var_resistor" -> dv / (c.getParam("maxResistance", 10000.0) * c.getParam("wiperPos", 50.0) / 100.0).coerceAtLeast(1e-2)
                "fuse" -> if (c.instanceId in history.fuseBlown) 0.0 else dv / c.getParam("resistance", 0.02).coerceAtLeast(1e-4)
                "switch_spst", "circuit_breaker", "mcb", "mccb", "isolator" ->
                    if (c.getParam("closed", 1.0) >= 0.5) dv / c.getParam("ron", 0.01).coerceAtLeast(1e-4) else 0.0
                "capacitor", "polarized_capacitor", "var_capacitor" -> {
                    if (!isTransient) 0.0
                    else {
                        val cap = c.getParam("capacitance", 100e-6)
                        val vPrev = history.capPrevVoltage[c.instanceId] ?: 0.0
                        cap * (dv - vPrev) / dt
                    }
                }
                "inductor", "var_inductor" -> {
                    val dcr = c.getParam("dcr", 0.2).coerceAtLeast(1e-3)
                    if (!isTransient) dv / dcr
                    else {
                        val l = c.getParam("inductance", 10e-3).coerceAtLeast(1e-9)
                        val iPrev = history.indPrevCurrent[c.instanceId] ?: 0.0
                        (iPrev + (dv * dt / l)) / (1.0 + dcr * dt / l)
                    }
                }
                "pn_diode", "schottky_diode", "led", "photodiode", "power_diode" -> {
                    val vf = c.getParam("vf", 0.7)
                    val ron = c.getParam("ron", 0.25).coerceAtLeast(0.01)
                    if (dv >= vf) (dv - vf) / ron else 0.0
                }
                "zener_diode" -> {
                    val vf = c.getParam("vf", 0.7); val vz = c.getParam("vz", 5.1); val rz = c.getParam("rz", 2.0)
                    when {
                        dv >= vf -> (dv - vf) / rz
                        dv <= -vz -> (dv + vz) / rz
                        else -> 0.0
                    }
                }
                "ammeter_dc", "ammeter_ac", "wattmeter", "energy_meter", "pf_meter", "clamp_meter" -> dv * 1000.0
                "motor_dc", "motor_1ph_ind" -> {
                    val ra = c.getParam("ra", 2.0).coerceAtLeast(0.1)
                    val omega = history.motorOmegaRad[c.instanceId] ?: 0.0
                    (dv - c.getParam("kt", 0.1) * omega) / ra
                }
                else -> branchCurrents[c.instanceId] ?: (dv * 1e-3)
            }

            branchCurrents[c.instanceId] = current
            val power = abs(dv * current)
            val isBlown = c.instanceId in history.fuseBlown
            val ledI = if (c.typeId == "led") (current / 0.020).toFloat().coerceIn(0f, 1.5f) else 0f
            val omega = history.motorOmegaRad[c.instanceId] ?: 0.0
            val rpm = omega * 60.0 / (2.0 * PI)
            val trq = c.getParam("kt", 0.1) * abs(current)
            val soc = history.batterySoc[c.instanceId] ?: c.getParam("socPercent", 85.0)

            // Runtime safety & fault diagnostics
            var faultMsg: String? = null
            var faultFlag = isBlown
            if (c.typeId == "polarized_capacitor" && dv < -0.5) {
                faultFlag = true
                faultMsg = "Reverse polarity (${String.format("%.2f", dv)}V) on electrolytic ${c.refDes}"
                runtimeIssues.add(DrcIssue("rev_${c.instanceId}", DrcSeverity.ERROR, "Reverse Polarity on ${c.refDes}", faultMsg, "Flip ${c.refDes} so + faces higher potential.", c.instanceId))
            }
            if (c.typeId == "resistor" && power > c.getParam("powerRating", 0.5)) {
                faultFlag = true
                faultMsg = "Overpower: ${String.format("%.2f", power)}W > ${c.getParam("powerRating", 0.5)}W"
                runtimeIssues.add(DrcIssue("pwr_${c.instanceId}", DrcSeverity.WARNING, "${c.refDes} Overloaded", faultMsg, "Increase resistance or power rating.", c.instanceId))
            }
            if (c.typeId == "led" && current > c.getParam("maxCurrent", 0.03)) {
                faultFlag = true
                faultMsg = "LED Overcurrent: ${DomainSimulators.formatEng(current, "A")}"
                runtimeIssues.add(DrcIssue("led_${c.instanceId}", DrcSeverity.WARNING, "${c.refDes} Overcurrent", faultMsg, "Add a current-limiting series resistor.", c.instanceId))
            }

            telemetry[c.instanceId] = ComponentSimTelemetry(
                instanceId = c.instanceId,
                refDes = c.refDes,
                voltageDropV = dv,
                currentA = current,
                powerWatts = power,
                isConducting = abs(current) > 1e-4 || (c.typeId == "led" && ledI > 0.05f),
                isTrippedOrFault = faultFlag,
                faultMessage = faultMsg,
                ledBrightness = ledI,
                motorRpm = rpm,
                motorTorqueNm = trq,
                batterySocPercent = soc,
                extraMetricLabel = if (rpm > 0.5) "${rpm.roundToInt()} RPM" else DomainSimulators.formatEng(current, "A")
            )
        }

        return StepSolution(converged, iterUsed, nodeVoltages, branchCurrents, telemetry, runtimeIssues.distinctBy { it.id })
    }

    private fun stampConductance(a: Array<DoubleArray>, n1: Int, n2: Int, g: Double) {
        if (n1 > 0) a[n1 - 1][n1 - 1] += g
        if (n2 > 0) a[n2 - 1][n2 - 1] += g
        if (n1 > 0 && n2 > 0) {
            a[n1 - 1][n2 - 1] -= g
            a[n2 - 1][n1 - 1] -= g
        }
    }

    private fun stampCurrentSource(b: DoubleArray, fromNode: Int, toNode: Int, current: Double) {
        if (fromNode > 0) b[fromNode - 1] -= current
        if (toNode > 0) b[toNode - 1] += current
    }

    private fun stampAdmittanceComplex(a: Array<Array<Complex>>, n1: Int, n2: Int, y: Complex) {
        if (n1 > 0) a[n1 - 1][n1 - 1] = a[n1 - 1][n1 - 1] + y
        if (n2 > 0) a[n2 - 1][n2 - 1] = a[n2 - 1][n2 - 1] + y
        if (n1 > 0 && n2 > 0) {
            a[n1 - 1][n2 - 1] = a[n1 - 1][n2 - 1] - y
            a[n2 - 1][n1 - 1] = a[n2 - 1][n1 - 1] - y
        }
    }

    private fun computePowerBalance(comps: List<PlacedComponent>, telemetry: Map<String, ComponentSimTelemetry>): Triple<Double, Double, Double> {
        var pIn = 0.0
        var pDiss = 0.0
        comps.forEach { c ->
            val p = telemetry[c.instanceId]?.powerWatts ?: 0.0
            if (c.typeId in setOf("dc_voltage", "ac_voltage", "battery", "solar_pv_source", "solar_module", "grid_connection", "programmable_source")) {
                pIn += p
            } else {
                pDiss += p
            }
        }
        val eff = if (pIn > 1e-6) ((pDiss / pIn) * 100.0).coerceIn(0.0, 100.0) else 0.0
        return Triple(pIn, pDiss, eff)
    }

    private fun failedResult(mode: SimulationMode, netlist: CompiledNetlist, startMs: Long, logs: List<String>) = SimulationResult(
        mode = mode,
        converged = false,
        iterationsUsed = 0,
        elapsedMs = System.currentTimeMillis() - startMs,
        netlist = netlist,
        nodeVoltages = mapOf(0 to 0.0),
        branchCurrents = emptyMap(),
        telemetry = emptyMap(),
        drcIssues = netlist.drcIssues,
        solverLogs = logs
    )
}
