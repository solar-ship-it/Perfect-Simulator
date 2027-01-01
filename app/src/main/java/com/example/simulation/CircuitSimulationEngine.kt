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
            SimulationMode.MONTE_CARLO -> MonteCarloSimulationSolver.runSweep(project, comps, netlist, config, startMs)
        }
    }

    internal fun runDcOperatingPoint(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val history = TransientHistory()
        val logs = mutableListOf<String>()
        val stepRes = solveMnaStep(comps, netlist, t = 0.0, dt = 1e-3, isTransient = false, history = history, config = config, logs = logs)
            ?: return failedResult(SimulationMode.DC_OPERATING_POINT, netlist, startMs, logs + "MNA matrix singular at DC operating point. Check for floating nodes or missing ground.")

        val (thermalTel, thermalReport, thermalIssues) = ThermalSimulationEngine.analyzeDc(comps, stepRes.telemetry, config.ambientTempC)
        val readings = DomainSimulators.buildInstrumentReadings(comps, netlist, stepRes.nodeVoltages, stepRes.branchCurrents, thermalTel, emptyList())
        val (pIn, pOut, eff) = computePowerBalance(comps, thermalTel)
        return SimulationResult(
            mode = SimulationMode.DC_OPERATING_POINT,
            converged = stepRes.converged,
            iterationsUsed = stepRes.iterations,
            elapsedMs = System.currentTimeMillis() - startMs,
            netlist = netlist,
            nodeVoltages = stepRes.nodeVoltages,
            branchCurrents = stepRes.branchCurrents,
            telemetry = thermalTel,
            instrumentReadings = readings,
            drcIssues = (netlist.drcIssues + stepRes.runtimeIssues + thermalIssues).distinctBy { it.id },
            solverLogs = logs,
            totalInputPowerW = pIn,
            totalDissipatedPowerW = pOut,
            efficiencyPercent = eff,
            thermalReport = thermalReport
        )
    }

    internal fun runTransientSimulation(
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
            if (c.typeId in setOf("battery", "battery_bank", "li_ion_battery", "lead_acid_battery", "bess", "bess_container", "bess_cabinet")) {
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
                    "battery", "battery_bank", "li_ion_battery", "lead_acid_battery", "bess", "bess_container", "bess_cabinet" -> {
                        val capAh = c.getParam("capacityAh", (c.getParam("capacityKwh", 100.0) * 1000.0 / c.getParam("nominalV", 400.0).coerceAtLeast(12.0))).coerceAtLeast(0.01)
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
                    "timer_relay" -> {
                        val c1 = pins["c1"] ?: 0; val c2 = pins["c2"] ?: 0
                        val vCoil = abs((sol.nodeVoltages[c1] ?: 0.0) - (sol.nodeVoltages[c2] ?: 0.0))
                        val pickup = c.getParam("coilVoltage", 24.0) * 0.75
                        val mode = c.getStringParam("mode", "On-Delay (TON)")
                        val elapsed = history.timerEnergizedSec[c.instanceId] ?: 0.0
                        if (vCoil >= pickup) {
                            history.timerWasEnergized.add(c.instanceId)
                            history.timerEnergizedSec[c.instanceId] = elapsed + dt
                        } else if (mode.startsWith("Off-Delay") && c.instanceId in history.timerWasEnergized) {
                            history.timerEnergizedSec[c.instanceId] = elapsed + dt
                        } else {
                            history.timerEnergizedSec[c.instanceId] = 0.0
                        }
                    }
                }
            }

            samples.add(TimeStepSample(t, sol.nodeVoltages, sol.branchCurrents, sol.telemetry))
        }

        val finalSol = lastStep!!
        val thermalOutcome = ThermalSimulationEngine.analyzeTransient(comps, samples, finalSol.telemetry, config.ambientTempC)
        thermalOutcome.report.let { rep ->
            if (rep.hottestComponentId != null) {
                logs.add("Thermal: ${rep.hottestRefDes} hottest at ${String.format("%.1f", rep.maxSteadyStateTempC)}°C steady (trans ${String.format("%.1f", rep.maxTransientTempC)}°C, Tamb=${rep.ambientTempC.roundToInt()}°C)")
            }
        }
        val readings = DomainSimulators.buildInstrumentReadings(comps, netlist, finalSol.nodeVoltages, finalSol.branchCurrents, thermalOutcome.updatedTelemetry, thermalOutcome.updatedSamples)
        val (pIn, pOut, eff) = computePowerBalance(comps, thermalOutcome.updatedTelemetry)

        return SimulationResult(
            mode = SimulationMode.TRANSIENT,
            converged = true,
            iterationsUsed = totalIter,
            elapsedMs = System.currentTimeMillis() - startMs,
            netlist = netlist,
            nodeVoltages = finalSol.nodeVoltages,
            branchCurrents = finalSol.branchCurrents,
            telemetry = thermalOutcome.updatedTelemetry,
            timeSeries = thermalOutcome.updatedSamples,
            instrumentReadings = readings,
            drcIssues = (netlist.drcIssues + finalSol.runtimeIssues + thermalOutcome.thermalIssues).distinctBy { it.id },
            solverLogs = logs,
            totalInputPowerW = pIn,
            totalDissipatedPowerW = pOut,
            efficiencyPercent = eff,
            thermalReport = thermalOutcome.report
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

    internal fun runAcFrequencySweep(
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
        val totalPts = (decades * config.acPointsPerDecade).roundToInt().coerceIn(16, 240)

        val acSourceTypes = setOf(
            "ac_voltage", "sine_source", "function_generator", "grid_connection",
            "oscillator", "crystal_osc", "alternator"
        )
        val dcFallbackTypes = setOf("dc_voltage", "programmable_source", "battery")

        val enabledVoltageSources = comps.filter {
            (it.typeId in acSourceTypes || it.typeId in dcFallbackTypes) &&
                DiagramSwitchHelper.isSourceEnabled(it)
        }
        val vSources = enabledVoltageSources.filter { src ->
            src.typeId in acSourceTypes || enabledVoltageSources.none { it.typeId in acSourceTypes }
        }
        val iSources = comps.filter { it.typeId == "current_source" && DiagramSwitchHelper.isSourceEnabled(it) }

        if (vSources.isEmpty() && iSources.isEmpty()) {
            return failedResult(
                SimulationMode.AC_FREQUENCY,
                netlist,
                startMs,
                logs + "AC Bode Sweep requires an enabled AC/Sine/Function Generator or DC excitation source."
            )
        }

        // Solve DC Operating Point first whenever nonlinear semiconductors exist so small-signal gm/rpi/rd match bias
        val hasNonlinearDevices = comps.any {
            it.typeId in setOf(
                "bjt_npn", "bjt_pnp", "mosfet_n", "mosfet_p", "igbt",
                "pn_diode", "schottky_diode", "led", "power_diode", "zener_diode", "tvs_diode", "bridge_rectifier_ic"
            )
        }
        val dcNodeVoltages: Map<Int, Double> = if (hasNonlinearDevices) {
            val dcSol = solveMnaStep(
                comps = comps,
                netlist = netlist,
                t = 0.0,
                dt = 1e-3,
                isTransient = false,
                history = TransientHistory(),
                config = config,
                logs = mutableListOf()
            )
            if (dcSol != null) {
                logs.add("Linearized ${comps.count { it.typeId.startsWith("bjt") || it.typeId.startsWith("mosfet") || it.typeId.contains("diode") || it.typeId == "led" }} nonlinear devices around DC operating point.")
                dcSol.nodeVoltages
            } else emptyMap()
        } else emptyMap()

        // Extra constraint rows: dependent voltage sources (opamps, buffers) + ideal/linearized 1-ph transformers
        val opampComps = comps.filter {
            it.typeId in setOf("opamp", "diff_amp", "instrumentation_amp", "comparator", "voltage_follower")
        }
        val xfmrComps = comps.filter { it.typeId in setOf("transformer", "xfmr_1ph", "pt_sensor") }

        val refSource = vSources.firstOrNull()
        val refAmp = when {
            refSource != null -> acSourceAmplitude(refSource)
            iSources.isNotEmpty() -> iSources.first().getParam("current", 1.0).coerceAtLeast(1e-3)
            else -> 1.0
        }
        val refPhaseDeg = refSource?.getParam("phaseDeg", 0.0) ?: 0.0

        val acPoints = mutableListOf<AcFrequencyPoint>()
        val prevUnwrappedPhase = mutableMapOf<Int, Double>()

        for (k in 0..totalPts) {
            val freq = fMin * 10.0.pow(decades * k / totalPts)
            val omega = 2.0 * PI * freq
            val mV = vSources.size
            val mOp = opampComps.size
            val mXf = xfmrComps.size
            val dim = n + mV + mOp + mXf
            if (dim == 0) break

            val mat = Array(dim) { Array(dim) { Complex(0.0, 0.0) } }
            val rhs = Array(dim) { Complex(0.0, 0.0) }

            for (i in 0 until n) mat[i][i] = Complex(1e-9, 0.0) // Gmin stabilization

            fun dcV(node: Int): Double = dcNodeVoltages[node] ?: 0.0

            comps.forEach { c ->
                val pins = netlist.componentPins[c.instanceId] ?: return@forEach
                when (c.typeId) {
                    "resistor", "var_resistor", "thermistor", "ldr", "terminal_block", "fuse", "circuit_breaker",
                    "switch_spst", "isolator", "mcb", "mccb", "acb", "vcb", "rccb", "rcbo", "elcb",
                    "fuse_switch", "motor_starter_dol", "star_delta_starter", "thermal_overload_relay",
                    "overcurrent_relay", "earth_fault_relay", "diff_relay", "uv_ov_relay", "motor_prot_relay",
                    "dist_board", "switchgear", "bbt_tapoff", "bbt_end_feed", "bms" -> {
                        val r = when (c.typeId) {
                            "var_resistor" -> c.getParam("maxResistance", 10000.0) * (c.getParam("wiperPos", 50.0) / 100.0)
                            "thermistor" -> {
                                val r25 = c.getParam("r25", 10000.0)
                                val beta = c.getParam("beta", 3950.0)
                                val tK = c.getParam("tempC", 25.0) + 273.15
                                r25 * exp(beta * (1.0 / tK - 1.0 / 298.15))
                            }
                            "ldr" -> (400000.0 / c.getParam("lux", 500.0).coerceAtLeast(0.1)).coerceIn(50.0, c.getParam("darkR", 1e6))
                            "switch_spst", "isolator", "circuit_breaker", "mcb", "mccb", "acb", "vcb",
                            "rccb", "rcbo", "elcb", "fuse_switch", "motor_starter_dol", "star_delta_starter",
                            "thermal_overload_relay", "overcurrent_relay", "earth_fault_relay", "diff_relay",
                            "uv_ov_relay", "motor_prot_relay", "dist_board", "switchgear", "bbt_tapoff" ->
                                if (c.getParam("closed", 1.0) >= 0.5) c.getParam("ron", 0.008) else 1e8
                            "bbt_end_feed" -> c.getParam("ron", 0.002)
                            "bms" -> 0.01
                            else -> c.getParam("resistance", 1000.0)
                        }.coerceAtLeast(1e-4)
                        stampAdmittanceComplex(mat, pins["p1"] ?: 0, pins["p2"] ?: 0, Complex(1.0 / r, 0.0))
                    }
                    "potentiometer" -> {
                        val rTot = c.getParam("resistance", 10000.0).coerceAtLeast(1.0)
                        val ratio = (c.getParam("wiperPos", 50.0) / 100.0).coerceIn(0.01, 0.99)
                        val r1 = (rTot * ratio).coerceAtLeast(0.01)
                        val r2 = (rTot * (1.0 - ratio)).coerceAtLeast(0.01)
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0; val w = pins["wiper"] ?: 0
                        stampAdmittanceComplex(mat, p1, w, Complex(1.0 / r1, 0.0))
                        stampAdmittanceComplex(mat, w, p2, Complex(1.0 / r2, 0.0))
                    }
                    "busbar" -> {
                        stampAdmittanceComplex(mat, pins["b1"] ?: 0, pins["b2"] ?: 0, Complex(1000.0, 0.0))
                        stampAdmittanceComplex(mat, pins["b2"] ?: 0, pins["b3"] ?: 0, Complex(1000.0, 0.0))
                    }
                    "push_button" -> {
                        val pressed = c.getParam("pressed", 0.0) >= 0.5
                        val nc = c.getParam("normallyClosed", 0.0) >= 0.5
                        val closed = if (nc) !pressed else pressed
                        stampAdmittanceComplex(mat, pins["p1"] ?: 0, pins["p2"] ?: 0, Complex(if (closed) 100.0 else 1e-8, 0.0))
                    }
                    "switch_spdt", "ats_changeover" -> {
                        val com = pins["com"] ?: 0; val n1 = pins["n1"] ?: 0; val n2 = pins["n2"] ?: 0
                        val sel = c.getParam("position", c.getParam("sourceSelect", 0.0)) >= 0.5
                        val rOn = c.getParam("ron", 0.01).coerceAtLeast(1e-4)
                        stampAdmittanceComplex(mat, com, n1, Complex(if (!sel) 1.0 / rOn else 1e-8, 0.0))
                        stampAdmittanceComplex(mat, com, n2, Complex(if (sel) 1.0 / rOn else 1e-8, 0.0))
                    }
                    "spd", "lightning_arrester", "mov" -> {
                        stampAdmittanceComplex(mat, pins["p1"] ?: 0, pins["p2"] ?: 0, Complex(1e-7, 0.0))
                    }
                    "bbt_trunking", "bbt_tee" -> {
                        val r = bbtSectionResistance(c)
                        val inN = pins["in"] ?: 0; val outN = pins["out"] ?: 0
                        if (c.typeId == "bbt_trunking") {
                            val tapN = pins["tap"] ?: 0
                            val yHalf = Complex(2.0 / r, 0.0)
                            stampAdmittanceComplex(mat, inN, tapN, yHalf)
                            stampAdmittanceComplex(mat, tapN, outN, yHalf)
                        } else {
                            val yJoint = Complex(1.0 / r, 0.0)
                            stampAdmittanceComplex(mat, inN, outN, yJoint)
                            stampAdmittanceComplex(mat, inN, pins["b1"] ?: 0, yJoint)
                            stampAdmittanceComplex(mat, inN, pins["b2"] ?: 0, yJoint)
                        }
                    }
                    "capacitor", "polarized_capacitor", "var_capacitor" -> {
                        val cap = c.getParam("capacitance", 100e-6).coerceAtLeast(1e-12)
                        val esr = c.getParam("esr", 0.05).coerceAtLeast(0.0)
                        val leakR = c.getParam("leakageR", 1e8).coerceAtLeast(1e3)
                        val p1 = pins["p1"] ?: pins["pos"] ?: 0
                        val p2 = pins["p2"] ?: pins["neg"] ?: 0
                        val zSeries = Complex(esr, -1.0 / (omega * cap))
                        val yCap = (Complex(1.0, 0.0) / zSeries) + Complex(1.0 / leakR, 0.0)
                        stampAdmittanceComplex(mat, p1, p2, yCap)
                    }
                    "inductor", "var_inductor" -> {
                        val l = c.getParam("inductance", 10e-3).coerceAtLeast(1e-9)
                        val dcr = c.getParam("dcr", 0.2).coerceAtLeast(1e-4)
                        val z = Complex(dcr, omega * l)
                        stampAdmittanceComplex(mat, pins["p1"] ?: 0, pins["p2"] ?: 0, Complex(1.0, 0.0) / z)
                    }
                    "mutual_inductor" -> {
                        val l1 = c.getParam("l1", 10e-3).coerceAtLeast(1e-8)
                        val l2 = c.getParam("l2", 10e-3).coerceAtLeast(1e-8)
                        val coupling = c.getParam("couplingK", 0.98).coerceIn(0.0, 0.9999)
                        val mMutual = coupling * sqrt(l1 * l2)
                        val rW = 0.2
                        val z11 = Complex(rW, omega * l1)
                        val z22 = Complex(rW, omega * l2)
                        val z12 = Complex(0.0, omega * mMutual)
                        val det = (z11 * z22) - (z12 * z12)
                        if (det.abs() > 1e-18) {
                            val y11 = z22 / det
                            val y22 = z11 / det
                            val y12 = (z12 * Complex(-1.0, 0.0)) / det
                            val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                            val s1 = pins["s1"] ?: 0; val s2 = pins["s2"] ?: 0
                            stampAdmittanceComplex(mat, p1, p2, y11)
                            stampAdmittanceComplex(mat, s1, s2, y22)
                            stampComplexVccs(mat, p1, p2, s1, s2, y12)
                            stampComplexVccs(mat, s1, s2, p1, p2, y12)
                        }
                    }
                    "autotransformer" -> {
                        val inPin = pins["in"] ?: 0; val tapPin = pins["tap"] ?: 0; val comPin = pins["com"] ?: 0
                        val tapFrac = (c.getParam("tapRatio", 50.0) / 100.0).coerceIn(0.05, 1.2)
                        val rW = 0.5
                        stampAdmittanceComplex(mat, inPin, comPin, Complex(1.0 / (rW * 20.0), -1.0 / (omega * 0.5).coerceAtLeast(1.0)))
                        val gOut = 1.0 / rW
                        stampAdmittanceComplex(mat, tapPin, comPin, Complex(gOut, 0.0))
                        stampComplexVccs(mat, tapPin, comPin, inPin, comPin, Complex(-tapFrac * gOut, 0.0))
                    }
                    "pn_diode", "schottky_diode", "led", "power_diode", "zener_diode", "tvs_diode" -> {
                        val anode = pins["anode"] ?: 0; val cathode = pins["cathode"] ?: 0
                        val vd = dcV(anode) - dcV(cathode)
                        val vf = c.getParam("vf", 0.7)
                        val ron = c.getParam("ron", 0.25).coerceAtLeast(0.05)
                        val rd = when (c.typeId) {
                            "zener_diode", "tvs_diode" -> {
                                val vz = c.getParam("vz", 5.1)
                                val rz = c.getParam("rz", 2.0).coerceAtLeast(0.1)
                                if (vd >= vf * 0.9 || vd <= -vz * 0.95) rz else 1e7
                            }
                            else -> if (vd >= vf * 0.85) (ron + 1.0).coerceIn(0.25, 25.0) else 1e7
                        }
                        stampAdmittanceComplex(mat, anode, cathode, Complex(1.0 / rd, omega * 5e-12))
                    }
                    "bjt_npn", "bjt_pnp" -> {
                        val base = pins["b_g"] ?: 0; val col = pins["c_d"] ?: 0; val emit = pins["e_s"] ?: 0
                        val vbeOn = c.getParam("vbeOn", 0.7)
                        val beta = c.getParam("beta", 150.0).coerceIn(10.0, 1000.0)
                        val vJunction = if (c.typeId == "bjt_npn") dcV(base) - dcV(emit) else dcV(emit) - dcV(base)
                        val ib = ((vJunction - vbeOn) / 50.0).coerceAtLeast(0.0)
                        val ic = (beta * ib).coerceAtLeast(0.0)
                        if (vJunction >= vbeOn * 0.85 && ic > 1e-6) {
                            val gm = (ic / 0.02585).coerceIn(1e-3, 10.0)
                            val rPi = (beta / gm).coerceIn(50.0, 1e6)
                            val rO = (100.0 / ic).coerceIn(1000.0, 1e6)
                            stampAdmittanceComplex(mat, base, emit, Complex(1.0 / rPi, omega * 10e-12))
                            stampAdmittanceComplex(mat, col, emit, Complex(1.0 / rO, 0.0))
                            stampAdmittanceComplex(mat, base, col, Complex(0.0, omega * 2e-12))
                            stampComplexVccs(mat, col, emit, base, emit, Complex(gm, 0.0))
                        } else {
                            stampAdmittanceComplex(mat, base, emit, Complex(1e-7, omega * 2e-12))
                            stampAdmittanceComplex(mat, col, emit, Complex(1e-7, 0.0))
                        }
                    }
                    "mosfet_n", "mosfet_p", "igbt" -> {
                        val gate = pins["b_g"] ?: 0; val drain = pins["c_d"] ?: 0; val src = pins["e_s"] ?: 0
                        val vth = c.getParam("vth", 3.0)
                        val rdsOn = c.getParam("rdsOn", c.getParam("vceSat", 0.05)).coerceAtLeast(0.005)
                        val cgs = c.getParam("cgs", 1.5e-9).coerceAtLeast(1e-12)
                        val vCtrl = if (c.typeId == "mosfet_p") dcV(src) - dcV(gate) else dcV(gate) - dcV(src)
                        stampAdmittanceComplex(mat, gate, src, Complex(1e-9, omega * cgs))
                        if (vCtrl >= vth * 0.9) {
                            val gm = (0.5 / rdsOn).coerceIn(0.05, 10.0)
                            val rO = (rdsOn * 20.0).coerceIn(5.0, 1e4)
                            stampAdmittanceComplex(mat, drain, src, Complex(1.0 / rO, 0.0))
                            stampComplexVccs(mat, drain, src, gate, src, Complex(gm, 0.0))
                        } else {
                            stampAdmittanceComplex(mat, drain, src, Complex(1e-7, 0.0))
                        }
                    }
                    "current_source" -> {
                        if (DiagramSwitchHelper.isSourceEnabled(c)) {
                            val p = pins["pos"] ?: 0; val ng = pins["neg"] ?: 0
                            val amp = c.getParam("current", 1.0)
                            if (p > 0) rhs[p - 1] = rhs[p - 1] + Complex(amp, 0.0)
                            if (ng > 0) rhs[ng - 1] = rhs[ng - 1] - Complex(amp, 0.0)
                        }
                    }
                    "ammeter_dc", "ammeter_ac", "wattmeter", "energy_meter", "pf_meter", "clamp_meter", "bidirectional_meter" -> {
                        stampAdmittanceComplex(mat, pins["p1"] ?: pins["in"] ?: 0, pins["p2"] ?: pins["out"] ?: 0, Complex(1000.0, 0.0))
                    }
                    "dmm", "voltmeter_analog", "voltmeter_digital", "freq_meter", "lcr_meter",
                    "oscilloscope_2ch", "oscilloscope_4ch", "spectrum_analyzer" -> {
                        stampAdmittanceComplex(mat, pins["p1"] ?: pins["ch1"] ?: 0, pins["p2"] ?: pins["gnd"] ?: 0, Complex(1e-7, 0.0))
                    }
                }
            }

            // Stamp independent AC excitation voltage sources
            vSources.forEachIndexed { idx, src ->
                val pins = netlist.componentPins[src.instanceId] ?: emptyMap()
                val np = pins["pos"] ?: pins["out"] ?: 0
                val nn = pins["neg"] ?: pins["gnd"] ?: 0
                val row = n + idx
                if (np > 0) { mat[np - 1][row] = Complex(1.0, 0.0); mat[row][np - 1] = Complex(1.0, 0.0) }
                if (nn > 0) { mat[nn - 1][row] = Complex(-1.0, 0.0); mat[row][nn - 1] = Complex(-1.0, 0.0) }
                val amp = acSourceAmplitude(src)
                val ph = src.getParam("phaseDeg", 0.0) * PI / 180.0
                rhs[row] = Complex(amp * cos(ph), amp * sin(ph))
            }

            // Stamp active op-amps / instrumentation / differential amplifiers / voltage followers as 1-pole complex VCVS
            opampComps.forEachIndexed { idx, c ->
                val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
                val row = n + mV + idx
                if (c.typeId == "voltage_follower") {
                    val inPin = pins["a"] ?: pins["vp"] ?: 0
                    val outPin = pins["y"] ?: pins["out"] ?: 0
                    val gainComplex = Complex(1.0, 0.0) / Complex(1.0, freq / 5e6)
                    stampAdmittanceComplex(mat, inPin, 0, Complex(1e-9, 0.0))
                    if (outPin > 0) {
                        mat[outPin - 1][row] = mat[outPin - 1][row] + Complex(1.0, 0.0)
                        mat[row][outPin - 1] = mat[row][outPin - 1] + Complex(1.0, 0.0)
                    }
                    if (inPin > 0) {
                        mat[row][inPin - 1] = mat[row][inPin - 1] - gainComplex
                    }
                    mat[row][row] = Complex(-1.0, 0.0) // 1 Ω open-loop Zout
                } else {
                    val vp = pins["vp"] ?: 0; val vn = pins["vn"] ?: 0; val outPin = pins["out"] ?: 0
                    stampAdmittanceComplex(mat, vp, vn, Complex(1e-7, 0.0)) // 10 MΩ differential input impedance
                    val a0 = when (c.typeId) {
                        "opamp" -> c.getParam("aol", 1e5).coerceAtLeast(10.0)
                        "comparator" -> 1000.0
                        else -> c.getParam("gain", if (c.typeId == "diff_amp") 10.0 else 100.0).coerceAtLeast(0.1)
                    }
                    val gbwHz = if (c.typeId == "opamp") {
                        c.getParam("gbwMHz", 3.0).coerceAtLeast(0.05) * 1e6
                    } else {
                        (a0 * 5e5).coerceAtLeast(2e6)
                    }
                    val fp1 = (gbwHz / a0).coerceAtLeast(1.0)
                    val aComplex = Complex(a0, 0.0) / Complex(1.0, freq / fp1)
                    if (outPin > 0) {
                        mat[outPin - 1][row] = mat[outPin - 1][row] + Complex(1.0, 0.0)
                        mat[row][outPin - 1] = mat[row][outPin - 1] + Complex(1.0, 0.0)
                    }
                    if (vp > 0) mat[row][vp - 1] = mat[row][vp - 1] - aComplex
                    if (vn > 0) mat[row][vn - 1] = mat[row][vn - 1] + aComplex
                    mat[row][row] = Complex(-1.0, 0.0) // 1 Ω open-loop Zout
                }
            }

            // Stamp coupled 2-winding single-phase transformers & PTs
            xfmrComps.forEachIndexed { idx, c ->
                val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
                val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                val s1 = pins["s1"] ?: 0; val s2 = pins["s2"] ?: 0
                val row = n + mV + mOp + idx
                val vp = c.getParam("primaryV", if (c.typeId == "pt_sensor") 11000.0 else 230.0).coerceAtLeast(0.1)
                val vs = c.getParam("secondaryV", if (c.typeId == "pt_sensor") 110.0 else 24.0).coerceAtLeast(0.1)
                val ratio = vs / vp
                val rW = c.getParam("windingR", 0.5).coerceAtLeast(0.02)
                val lMag = (c.getParam("lMag", 2.0)).coerceAtLeast(0.05)
                stampAdmittanceComplex(mat, p1, p2, Complex(1.0 / (rW * 200.0), -1.0 / (omega * lMag)))
                if (s1 > 0) { mat[s1 - 1][row] = mat[s1 - 1][row] + Complex(1.0, 0.0); mat[row][s1 - 1] = mat[row][s1 - 1] + Complex(1.0, 0.0) }
                if (s2 > 0) { mat[s2 - 1][row] = mat[s2 - 1][row] - Complex(1.0, 0.0); mat[row][s2 - 1] = mat[row][s2 - 1] - Complex(1.0, 0.0) }
                if (p1 > 0) { mat[p1 - 1][row] = mat[p1 - 1][row] - Complex(ratio, 0.0); mat[row][p1 - 1] = mat[row][p1 - 1] - Complex(ratio, 0.0) }
                if (p2 > 0) { mat[p2 - 1][row] = mat[p2 - 1][row] + Complex(ratio, 0.0); mat[row][p2 - 1] = mat[row][p2 - 1] + Complex(ratio, 0.0) }
                mat[row][row] = Complex(-rW, -omega * 1e-5)
            }

            val sol = LinearAlgebra.solveComplex(mat, rhs) ?: continue
            val magMap = mutableMapOf<Int, Double>(0 to 0.0)
            val dbMap = mutableMapOf<Int, Double>(0 to -120.0)
            val phMap = mutableMapOf<Int, Double>(0 to 0.0)
            for (node in 1..n) {
                val cVal = sol[node - 1]
                val mAbs = cVal.abs()
                magMap[node] = mAbs
                dbMap[node] = 20.0 * log10((mAbs / refAmp).coerceAtLeast(1e-6))
                var deg = if (mAbs < 1e-12) 0.0 else (cVal.phaseDeg() - refPhaseDeg)
                while (deg > 180.0) deg -= 360.0
                while (deg <= -180.0) deg += 360.0
                val prev = prevUnwrappedPhase[node]
                if (prev != null) {
                    while (deg - prev > 180.0) deg -= 360.0
                    while (deg - prev < -180.0) deg += 360.0
                }
                prevUnwrappedPhase[node] = deg
                phMap[node] = deg
            }
            acPoints.add(AcFrequencyPoint(freq, dbMap, phMap, magMap))
        }

        val lastV = acPoints.lastOrNull()?.nodeVoltagesMag ?: mapOf(0 to 0.0)
        if (acPoints.isNotEmpty()) {
            logs.add(
                "Solved ${acPoints.size} log-spaced AC points (${DomainSimulators.formatEng(acPoints.first().frequencyHz, "Hz")} .. ${DomainSimulators.formatEng(acPoints.last().frequencyHz, "Hz")})."
            )
        }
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

    private fun acSourceAmplitude(src: PlacedComponent): Double {
        return when (src.typeId) {
            "grid_connection" -> src.getParam("voltageRms", 230.0) * sqrt(2.0)
            else -> src.getParam("amplitude", src.getParam("voltage", src.getParam("nominalV", 1.0)))
        }.coerceAtLeast(1e-3)
    }

    private fun stampComplexVccs(
        mat: Array<Array<Complex>>,
        outPos: Int,
        outNeg: Int,
        ctrlPos: Int,
        ctrlNeg: Int,
        gm: Complex
    ) {
        if (outPos > 0) {
            if (ctrlPos > 0) mat[outPos - 1][ctrlPos - 1] = mat[outPos - 1][ctrlPos - 1] + gm
            if (ctrlNeg > 0) mat[outPos - 1][ctrlNeg - 1] = mat[outPos - 1][ctrlNeg - 1] - gm
        }
        if (outNeg > 0) {
            if (ctrlPos > 0) mat[outNeg - 1][ctrlPos - 1] = mat[outNeg - 1][ctrlPos - 1] - gm
            if (ctrlNeg > 0) mat[outNeg - 1][ctrlNeg - 1] = mat[outNeg - 1][ctrlNeg - 1] + gm
        }
    }

    private fun runLoadFlowAndShortCircuit(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val dcRes = runDcOperatingPoint(comps, netlist, config, startMs)
        val activeSources = comps.filter {
            it.typeId in setOf("dc_voltage", "ac_voltage", "grid_connection", "three_phase_source", "battery") &&
                DiagramSwitchHelper.isSourceEnabled(it)
        }
        val totalSrcV = activeSources
            .maxOfOrNull { it.getParam("voltage", it.getParam("voltageRms", it.getParam("amplitude", 230.0))) } ?: 0.0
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
            if (!DiagramSwitchHelper.isSourceEnabled(c)) return@forEach
            when (c.typeId) {
                "dc_voltage", "ac_voltage", "sine_source", "pulse_source", "square_source",
                "triangle_source", "function_generator", "battery", "battery_bank",
                "li_ion_battery", "lead_acid_battery", "solar_pv_source", "solar_module",
                "solar_cell", "pv_array", "programmable_source", "grid_connection", "fuel_cell",
                "bess", "bess_container", "bess_cabinet" -> {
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
                    "switch_spst", "isolator", "circuit_breaker", "mcb", "mccb", "acb", "vcb", "rccb", "rcbo", "elcb",
                    "fuse_switch", "motor_starter_dol", "star_delta_starter", "thermal_overload_relay",
                    "overcurrent_relay", "earth_fault_relay", "diff_relay", "uv_ov_relay", "motor_prot_relay",
                    "dist_board", "switchgear", "bbt_tapoff" -> {
                        val closed = c.getParam("closed", 1.0) >= 0.5
                        val ron = c.getParam("ron", 0.008).coerceAtLeast(1e-4)
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, if (closed) 1.0 / ron else 1e-8)
                    }
                    "switch_spdt", "ats_changeover" -> {
                        val com = pins["com"] ?: 0; val n1 = pins["n1"] ?: 0; val n2 = pins["n2"] ?: 0
                        val sel = c.getParam("position", c.getParam("sourceSelect", 0.0)) >= 0.5
                        val ron = c.getParam("ron", 0.01).coerceAtLeast(1e-4)
                        stampConductance(a, com, n1, if (!sel) 1.0 / ron else 1e-8)
                        stampConductance(a, com, n2, if (sel) 1.0 / ron else 1e-8)
                    }
                    "spd", "lightning_arrester", "mov" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                        val vClamp = c.getParam("clampV", 450.0)
                        val dv = vNode(p1) - vNode(p2)
                        if (abs(dv) > vClamp) {
                            stampConductance(a, p1, p2, 1.0 / 0.5)
                            val clampSigned = if (dv > 0) vClamp else -vClamp
                            stampCurrentSource(b, p2, p1, clampSigned / 0.5)
                        } else {
                            stampConductance(a, p1, p2, 1e-7)
                        }
                    }
                    "dc_combiner_box" -> {
                        val outP = pins["out_p"] ?: 0; val gnd = pins["gnd"] ?: 0
                        val closed = c.getParam("closed", 1.0) >= 0.5
                        val gPath = if (closed) 1.0 / 0.02 else 1e-8
                        listOf("pv1", "pv2", "pv3").forEach { pinId ->
                            val inNode = pins[pinId] ?: 0
                            if (inNode > 0) {
                                val vd = vNode(inNode) - vNode(outP)
                                stampConductance(a, inNode, outP, if (vd >= -0.2) gPath else 1e-7)
                            }
                        }
                        val vSpd = abs(vNode(outP) - vNode(gnd))
                        val spdClamp = c.getParam("spdClampV", 1200.0)
                        stampConductance(a, outP, gnd, if (vSpd > spdClamp) 1.0 / 0.5 else 1e-7)
                    }
                    "bbt_end_feed" -> {
                        val matFactor = if (c.getStringParam("conductor", "Copper (Cu)").startsWith("Aluminum")) 1.55 else 1.0
                        val ron = (c.getParam("ron", 0.002) * matFactor).coerceAtLeast(2e-4)
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1.0 / ron)
                    }
                    "bbt_trunking" -> {
                        val inN = pins["in"] ?: 0; val outN = pins["out"] ?: 0; val tapN = pins["tap"] ?: 0
                        val rHalf = (bbtSectionResistance(c) / 2.0).coerceAtLeast(2e-4)
                        stampConductance(a, inN, tapN, 1.0 / rHalf)
                        stampConductance(a, tapN, outN, 1.0 / rHalf)
                    }
                    "bbt_tee" -> {
                        val inN = pins["in"] ?: 0; val outN = pins["out"] ?: 0
                        val b1 = pins["b1"] ?: 0; val b2 = pins["b2"] ?: 0
                        val rJoint = bbtSectionResistance(c).coerceAtLeast(2e-4)
                        stampConductance(a, inN, outN, 1.0 / rJoint)
                        stampConductance(a, inN, b1, 1.0 / rJoint)
                        stampConductance(a, inN, b2, 1.0 / rJoint)
                    }
                    "bms" -> {
                        stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1.0 / 0.01)
                    }
                    "busbar" -> {
                        val b1 = pins["b1"] ?: 0; val b2 = pins["b2"] ?: 0; val b3 = pins["b3"] ?: 0
                        stampConductance(a, b1, b2, 1000.0)
                        stampConductance(a, b2, b3, 1000.0)
                    }
                    "diesel_generator" -> {
                        val outPin = pins["out"] ?: 0; val gndPin = pins["gnd"] ?: 0
                        val online = c.getParam("enabled", 1.0) >= 0.5
                        if (online) {
                            val rGen = c.getParam("internalR", 0.2).coerceAtLeast(0.02)
                            val vInst = DomainSimulators.evaluateSourceVoltage(c, t, isTransient)
                            stampConductance(a, outPin, gndPin, 1.0 / rGen)
                            stampCurrentSource(b, gndPin, outPin, vInst / rGen)
                        } else {
                            stampConductance(a, outPin, gndPin, 1e-7)
                        }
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
                    "timer_relay" -> {
                        val c1 = pins["c1"] ?: 0; val c2 = pins["c2"] ?: 0
                        val rCoil = c.getParam("coilResistance", 200.0).coerceAtLeast(1.0)
                        stampConductance(a, c1, c2, 1.0 / rCoil)
                        val vCoil = abs(vNode(c1) - vNode(c2))
                        val pickup = c.getParam("coilVoltage", 24.0) * 0.75
                        val coilOn = vCoil >= pickup
                        val delay = c.getParam("delaySec", 0.015).coerceAtLeast(0.0)
                        val elapsed = history.timerEnergizedSec[c.instanceId] ?: 0.0
                        val mode = c.getStringParam("mode", "On-Delay (TON)")
                        val closed = when {
                            mode.startsWith("Off-Delay") ->
                                if (!isTransient) coilOn else (coilOn || (c.instanceId in history.timerWasEnergized && elapsed < delay))
                            mode.startsWith("Star-Delta") ->
                                if (!isTransient) coilOn else (coilOn && elapsed < delay)
                            else ->
                                if (!isTransient) (coilOn && delay == 0.0) else (coilOn && elapsed >= delay)
                        }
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
                    "dc_voltage", "ac_voltage", "sine_source", "pulse_source", "square_source",
                    "triangle_source", "function_generator", "battery", "battery_bank",
                    "li_ion_battery", "lead_acid_battery", "solar_pv_source", "solar_module",
                    "solar_cell", "pv_array", "programmable_source", "grid_connection", "fuel_cell",
                    "bess", "bess_container", "bess_cabinet" -> {
                        if (!DiagramSwitchHelper.isSourceEnabled(c)) {
                            stampConductance(a, pins["pos"] ?: 0, pins["neg"] ?: 0, 1e-8)
                        }
                    }
                    "oscillator", "crystal_osc", "alternator", "wind_turbine" -> {
                        if (!DiagramSwitchHelper.isSourceEnabled(c)) {
                            stampConductance(a, pins["out"] ?: 0, pins["gnd"] ?: 0, 1e-8)
                        }
                    }
                    "gen_dc" -> {
                        if (!DiagramSwitchHelper.isSourceEnabled(c)) {
                            stampConductance(a, pins["p1"] ?: 0, pins["p2"] ?: 0, 1e-8)
                        }
                    }
                    "three_phase_source", "gen_sync" -> {
                        if (!DiagramSwitchHelper.isSourceEnabled(c)) {
                            val nNode = pins["n"] ?: 0
                            stampConductance(a, pins["l1"] ?: 0, nNode, 1e-8)
                            stampConductance(a, pins["l2"] ?: 0, nNode, 1e-8)
                            stampConductance(a, pins["l3"] ?: 0, nNode, 1e-8)
                        }
                    }
                    "current_source" -> {
                        val p = pins["pos"] ?: 0
                        val ng = pins["neg"] ?: 0
                        if (DiagramSwitchHelper.isSourceEnabled(c)) {
                            stampCurrentSource(b, ng, p, c.getParam("current", 1.0))
                        } else {
                            stampConductance(a, p, ng, 1e-8)
                        }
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
                        val vce = vNode(col) - vNode(emit)
                        val vbeOn = c.getParam("vbeOn", 0.7)
                        val beta = c.getParam("beta", 150.0).coerceIn(5.0, 1500.0)
                        val vEarly = c.getParam("va", 100.0).coerceAtLeast(10.0)
                        val vt = 0.02585
                        val rBe = (c.getParam("rbb", 20.0) + (beta * vt / 0.005).coerceIn(15.0, 250.0)).coerceIn(25.0, 250.0)
                        if (vbe >= vbeOn) {
                            stampConductance(a, base, emit, 1.0 / rBe)
                            stampCurrentSource(b, emit, base, vbeOn / rBe)
                            val ib = ((vbe - vbeOn) / rBe).coerceAtLeast(0.0)
                            val earlyFactor = 1.0 + (vce.coerceAtLeast(0.0) / vEarly)
                            // Smooth saturation factor between VCE=0 and VCE=0.35V
                            val satBlend = tanh((vce / 0.14).coerceIn(-6.0, 6.0)).coerceAtLeast(0.0)
                            if (vce > 0.25) {
                                val ic = (beta * ib * earlyFactor * satBlend).coerceAtMost(20.0)
                                val gOut = (ic / vEarly).coerceIn(1e-7, 1e-2)
                                stampConductance(a, col, emit, gOut)
                                stampCurrentSource(b, col, emit, (ic - gOut * vce).coerceAtLeast(0.0))
                            } else {
                                val rCeSat = c.getParam("rceSat", 0.35).coerceAtLeast(0.05)
                                stampConductance(a, col, emit, 1.0 / rCeSat)
                            }
                        } else {
                            stampConductance(a, base, emit, 1e-7)
                            stampConductance(a, col, emit, 1e-7)
                        }
                    }
                    "bjt_pnp" -> {
                        val base = pins["b_g"] ?: 0; val col = pins["c_d"] ?: 0; val emit = pins["e_s"] ?: 0
                        val veb = vNode(emit) - vNode(base)
                        val vec = vNode(emit) - vNode(col)
                        val vebOn = c.getParam("vbeOn", 0.7)
                        val beta = c.getParam("beta", 150.0).coerceIn(5.0, 1500.0)
                        val vEarly = c.getParam("va", 100.0).coerceAtLeast(10.0)
                        val vt = 0.02585
                        val rEb = (c.getParam("rbb", 20.0) + (beta * vt / 0.005).coerceIn(15.0, 250.0)).coerceIn(25.0, 250.0)
                        if (veb >= vebOn) {
                            stampConductance(a, emit, base, 1.0 / rEb)
                            stampCurrentSource(b, base, emit, vebOn / rEb)
                            val ib = ((veb - vebOn) / rEb).coerceAtLeast(0.0)
                            val earlyFactor = 1.0 + (vec.coerceAtLeast(0.0) / vEarly)
                            val satBlend = tanh((vec / 0.14).coerceIn(-6.0, 6.0)).coerceAtLeast(0.0)
                            if (vec > 0.25) {
                                val ic = (beta * ib * earlyFactor * satBlend).coerceAtMost(20.0)
                                val gOut = (ic / vEarly).coerceIn(1e-7, 1e-2)
                                stampConductance(a, emit, col, gOut)
                                stampCurrentSource(b, emit, col, (ic - gOut * vec).coerceAtLeast(0.0))
                            } else {
                                val rEcSat = c.getParam("rceSat", 0.35).coerceAtLeast(0.05)
                                stampConductance(a, emit, col, 1.0 / rEcSat)
                            }
                        } else {
                            stampConductance(a, emit, base, 1e-7)
                            stampConductance(a, emit, col, 1e-7)
                        }
                    }
                    "mosfet_n", "igbt" -> {
                        val gate = pins["b_g"] ?: 0; val drain = pins["c_d"] ?: 0; val src = pins["e_s"] ?: 0
                        val vgs = vNode(gate) - vNode(src)
                        val vds = (vNode(drain) - vNode(src)).coerceAtLeast(0.0)
                        val vth = c.getParam("vth", 3.0)
                        val rdsOn = c.getParam("rdsOn", c.getParam("vceSat", 0.05)).coerceAtLeast(0.005)
                        val lambda = c.getParam("lambda", 0.02).coerceIn(0.0, 0.2)
                        stampConductance(a, gate, src, 1e-9)
                        if (vgs > vth) {
                            val vov = (vgs - vth).coerceAtLeast(0.01)
                            // Calibrate Shichman-Hodges transconductance kn from Rds(on) at 5V overdrive
                            val kn = (1.0 / (rdsOn * 5.0)).coerceIn(0.01, 200.0)
                            if (vds < vov) {
                                // Triode / linear region
                                val id = kn * (vov * vds - 0.5 * vds * vds) * (1.0 + lambda * vds)
                                val gds = (kn * (vov - vds)).coerceIn(1e-6, 1.0 / rdsOn)
                                stampConductance(a, drain, src, gds)
                                stampCurrentSource(b, drain, src, (id - gds * vds).coerceAtLeast(0.0))
                            } else {
                                // Saturation region with channel-length modulation
                                val idSat = 0.5 * kn * vov * vov * (1.0 + lambda * vds)
                                val gds = (0.5 * kn * vov * vov * lambda).coerceIn(1e-6, 0.5)
                                stampConductance(a, drain, src, gds)
                                stampCurrentSource(b, drain, src, (idSat - gds * vds).coerceAtLeast(0.0))
                            }
                        } else {
                            // Weak subthreshold leakage
                            stampConductance(a, drain, src, 1e-7)
                        }
                    }
                    "mosfet_p" -> {
                        val gate = pins["b_g"] ?: 0; val drain = pins["c_d"] ?: 0; val src = pins["e_s"] ?: 0
                        val vsg = vNode(src) - vNode(gate)
                        val vsd = (vNode(src) - vNode(drain)).coerceAtLeast(0.0)
                        val vth = c.getParam("vth", 3.5)
                        val rdsOn = c.getParam("rdsOn", 0.1).coerceAtLeast(0.005)
                        val lambda = c.getParam("lambda", 0.02).coerceIn(0.0, 0.2)
                        stampConductance(a, gate, src, 1e-9)
                        if (vsg > vth) {
                            val vov = (vsg - vth).coerceAtLeast(0.01)
                            val kp = (1.0 / (rdsOn * 5.0)).coerceIn(0.01, 200.0)
                            if (vsd < vov) {
                                val id = kp * (vov * vsd - 0.5 * vsd * vsd) * (1.0 + lambda * vsd)
                                val gsd = (kp * (vov - vsd)).coerceIn(1e-6, 1.0 / rdsOn)
                                stampConductance(a, src, drain, gsd)
                                stampCurrentSource(b, src, drain, (id - gsd * vsd).coerceAtLeast(0.0))
                            } else {
                                val idSat = 0.5 * kp * vov * vov * (1.0 + lambda * vsd)
                                val gsd = (0.5 * kp * vov * vov * lambda).coerceIn(1e-6, 0.5)
                                stampConductance(a, src, drain, gsd)
                                stampCurrentSource(b, src, drain, (idSat - gsd * vsd).coerceAtLeast(0.0))
                            }
                        } else {
                            stampConductance(a, src, drain, 1e-7)
                        }
                    }
                    "opamp", "comparator", "instrumentation_amp", "diff_amp" -> {
                        val vp = pins["vp"] ?: 0; val vn = pins["vn"] ?: 0; val out = pins["out"] ?: 0
                        // Realistic differential input impedance (10 MΩ)
                        stampConductance(a, vp, vn, 1e-7)
                        val gain = if (c.typeId == "opamp") {
                            c.getParam("aol", 1e5).coerceIn(100.0, 1e6)
                        } else {
                            c.getParam("gain", if (c.typeId == "diff_amp") 10.0 else 100.0)
                        }
                        val vMax = c.getParam("vRailPos", c.getParam("vHigh", 15.0))
                        val vMin = c.getParam("vRailNeg", c.getParam("vLow", -15.0))
                        val rOut = c.getParam("rOut", 10.0).coerceIn(1.0, 500.0)
                        val gOut = 1.0 / rOut
                        val vDiff = vNode(vp) - vNode(vn)
                        val rawOut = gain * vDiff
                        val useLinear = c.typeId != "comparator" && (iter == 1 || (rawOut >= vMin - 0.01 && rawOut <= vMax + 0.01))
                        if (useLinear) {
                            if (out > 0) {
                                a[out - 1][out - 1] += gOut
                                if (vp > 0) a[out - 1][vp - 1] -= gain * gOut
                                if (vn > 0) a[out - 1][vn - 1] += gain * gOut
                            }
                        } else {
                            val midRail = 0.5 * (vMax + vMin)
                            val halfSpan = (0.5 * (vMax - vMin)).coerceAtLeast(0.1)
                            val targetV = if (c.typeId == "comparator") {
                                if (vDiff >= 0.0) vMax else vMin
                            } else {
                                midRail + halfSpan * tanh((rawOut - midRail) / halfSpan)
                            }
                            stampConductance(a, out, 0, gOut)
                            stampCurrentSource(b, 0, out, targetV * gOut)
                        }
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
                    "buck_converter", "boost_converter", "buck_boost_conv", "sepic_conv", "cuk_conv", "zeta_conv",
                    "flyback_conv", "forward_conv", "push_pull_conv", "half_bridge_conv", "full_bridge_conv",
                    "llc_resonant_conv", "dab_conv", "phase_shifted_fb", "interleaved_buck", "interleaved_boost",
                    "bidirectional_dcdc", "charge_pump_conv", "mppt_controller", "pwm_charge_ctrl" -> {
                        val vin = pins["vin"] ?: pins["pv_p"] ?: pins["pv"] ?: 0
                        val gnd = pins["gnd"] ?: 0
                        val vout = pins["vout"] ?: pins["bat_p"] ?: pins["bat"] ?: 0
                        val d = (c.getParam("duty", 50.0) / 100.0).coerceIn(0.05, 0.94)
                        val nRatio = c.getParam("turnsRatio", 0.5)
                        val vInVal = (vNode(vin) - vNode(gnd)).coerceAtLeast(0.0)
                        val vTarget = when (c.typeId) {
                            "buck_converter", "interleaved_buck" -> vInVal * d
                            "boost_converter", "interleaved_boost" -> vInVal / (1.0 - d)
                            "buck_boost_conv", "sepic_conv", "cuk_conv", "zeta_conv" -> vInVal * d / (1.0 - d)
                            "flyback_conv" -> vInVal * nRatio * d / (1.0 - d)
                            "forward_conv" -> vInVal * nRatio * d
                            "push_pull_conv", "half_bridge_conv", "full_bridge_conv", "phase_shifted_fb" -> vInVal * 2.0 * nRatio * d
                            "llc_resonant_conv" -> {
                                val npNs = c.getParam("turnsRatio", 4.0).coerceAtLeast(0.1)
                                val mGain = c.getParam("gainRatio", 1.0)
                                (vInVal / npNs) * mGain
                            }
                            "dab_conv" -> {
                                val phi = abs(c.getParam("phaseShiftDeg", 30.0)) / 90.0
                                vInVal * nRatio * (0.4 + 0.6 * phi)
                            }
                            "bidirectional_dcdc" -> {
                                val vReg = c.getParam("vOutTarget", 48.0)
                                min(vReg, vInVal * d.coerceAtLeast(0.1) * 2.0)
                            }
                            "charge_pump_conv" -> vInVal * c.getParam("multiplier", 2.0)
                            "mppt_controller" -> c.getParam("vOutTarget", 48.0).coerceAtMost(vInVal * 1.8)
                            "pwm_charge_ctrl" -> c.getParam("floatV", 13.8).coerceAtMost(vInVal)
                            else -> vInVal * d
                        }
                        stampConductance(a, vin, gnd, 1e-3)
                        stampConductance(a, vout, gnd, 1.0 / 0.1)
                        stampCurrentSource(b, gnd, vout, vTarget / 0.1)
                    }
                    "half_wave_rect", "full_wave_rect", "pfc_circuit", "battery_charger", "ac_v_controller", "cycloconverter", "soft_starter" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                        val vIn = vNode(p1) - vNode(p2)
                        val vf = c.getParam("vf", 0.7)
                        when (c.typeId) {
                            "half_wave_rect" -> {
                                val g = if (vIn >= vf) 1.0 / 0.25 else 1e-7
                                stampConductance(a, p1, p2, g)
                                if (vIn >= vf) stampCurrentSource(b, p2, p1, vf / 0.25)
                            }
                            "full_wave_rect" -> {
                                val vOut = (abs(vIn) - vf).coerceAtLeast(0.0)
                                stampConductance(a, p1, p2, 1.0 / 0.5)
                                stampCurrentSource(b, p2, p1, vOut / 0.5)
                            }
                            "pfc_circuit" -> {
                                val vBus = c.getParam("vBus", 400.0)
                                stampConductance(a, p1, 0, 1e-3)
                                stampConductance(a, p2, 0, 1.0 / 0.2)
                                stampCurrentSource(b, 0, p2, vBus / 0.2)
                            }
                            "battery_charger" -> {
                                val vChg = c.getParam("chargeV", 14.4)
                                stampConductance(a, p1, 0, 1e-3)
                                stampConductance(a, p2, 0, 1.0 / 0.2)
                                stampCurrentSource(b, 0, p2, vChg / 0.2)
                            }
                            "ac_v_controller" -> {
                                val alpha = c.getParam("alphaDeg", 45.0).coerceIn(0.0, 175.0)
                                val scale = (1.0 - alpha / 180.0).coerceIn(0.05, 1.0)
                                stampConductance(a, p1, p2, scale / 0.5)
                            }
                            else -> stampConductance(a, p1, p2, 1.0 / 0.5)
                        }
                    }
                    "controlled_rectifier" -> {
                        val ac1 = pins["ac1"] ?: 0; val ac2 = pins["ac2"] ?: 0
                        val pos = pins["pos"] ?: 0; val neg = pins["neg"] ?: 0
                        val alphaRad = c.getParam("alphaDeg", 30.0) * PI / 180.0
                        val vAc = abs(vNode(ac1) - vNode(ac2))
                        val vDc = (vAc * 0.9 * cos(alphaRad)).coerceAtLeast(0.0)
                        stampConductance(a, ac1, ac2, 1e-3)
                        stampConductance(a, pos, neg, 1.0 / 0.2)
                        stampCurrentSource(b, neg, pos, vDc / 0.2)
                    }
                    "rect_3ph_bridge", "vienna_rectifier", "active_front_end" -> {
                        val l1 = pins["l1"] ?: 0; val l2 = pins["l2"] ?: 0; val l3 = pins["l3"] ?: 0
                        val pos = pins["pos"] ?: 0; val neg = pins["neg"] ?: 0
                        val v12 = abs(vNode(l1) - vNode(l2))
                        val v23 = abs(vNode(l2) - vNode(l3))
                        val v31 = abs(vNode(l3) - vNode(l1))
                        val vPeakLl = max(v12, max(v23, v31))
                        val vTarget = if (c.typeId == "rect_3ph_bridge") {
                            (vPeakLl - 2.0 * c.getParam("vf", 0.8)).coerceAtLeast(0.0)
                        } else {
                            c.getParam("vBus", 750.0)
                        }
                        stampConductance(a, l1, l2, 1e-3)
                        stampConductance(a, l2, l3, 1e-3)
                        stampConductance(a, pos, neg, 1.0 / 0.2)
                        stampCurrentSource(b, neg, pos, vTarget / 0.2)
                    }
                    "inverter_1ph", "string_inverter", "central_inverter", "hybrid_inverter",
                    "offgrid_inverter", "ongrid_inverter", "microinverter_pv", "ups_double_conv", "bess_pcs" -> {
                        val dcp = pins["dcp"] ?: 0; val dcn = pins["dcn"] ?: 0
                        val batp = pins["batp"] ?: 0
                        val ac1 = pins["ac1"] ?: 0; val ac2 = pins["ac2"] ?: 0
                        val vDc = max(abs(vNode(dcp) - vNode(dcn)), if (batp > 0) abs(vNode(batp) - vNode(dcn)) else 0.0).coerceAtLeast(12.0)
                        val fOut = c.getParam("frequency", 50.0)
                        val ma = c.getParam("modIndex", 0.85)
                        val vPeak = if (c.numericParams.containsKey("acVrms")) {
                            c.getParam("acVrms", 230.0) * sqrt(2.0)
                        } else {
                            vDc * ma
                        }
                        val vInstant = if (isTransient) vPeak * sin(2.0 * PI * fOut * t) else 0.0
                        stampConductance(a, dcp, dcn, 1e-3)
                        if (batp > 0) {
                            stampConductance(a, batp, dcn, 1e-3)
                        }
                        stampConductance(a, ac1, ac2, 1.0 / 0.2)
                        stampCurrentSource(b, ac2, ac1, vInstant / 0.2)
                    }
                    "inverter_3ph", "vfd_drive", "matrix_conv", "npc_3level_inv", "mmc_inverter",
                    "solar_ongrid_3ph", "solar_offgrid_3ph", "solar_hybrid_3ph" -> {
                        val in1 = pins["dcp"] ?: pins["in1"] ?: 0
                        val in2 = pins["dcn"] ?: pins["in2"] ?: 0
                        val batp = pins["batp"] ?: 0
                        val u = pins["u"] ?: 0; val vPin = pins["v"] ?: 0; val w = pins["w"] ?: 0
                        val vDc = max(abs(vNode(in1) - vNode(in2)), if (batp > 0) abs(vNode(batp) - vNode(in2)) else 0.0).coerceAtLeast(24.0)
                        val fOut = c.getParam("frequency", c.getParam("outFreq", c.getParam("targetFreq", 50.0)))
                        val ma = c.getParam("modIndex", c.getParam("gain", 0.9))
                        val vPhasePk = when {
                            c.typeId == "vfd_drive" ->
                                c.getParam("baseV", 400.0) / sqrt(3.0) * sqrt(2.0) * (fOut / 50.0).coerceIn(0.05, 1.0)
                            c.numericParams.containsKey("acVll") ->
                                c.getParam("acVll", 400.0) / sqrt(3.0) * sqrt(2.0)
                            else ->
                                (vDc * 0.5 * ma)
                        }
                        val vu = if (isTransient) vPhasePk * sin(2.0 * PI * fOut * t) else 0.0
                        val vv = if (isTransient) vPhasePk * sin(2.0 * PI * fOut * t - 2.0 * PI / 3.0) else 0.0
                        val vw = if (isTransient) vPhasePk * sin(2.0 * PI * fOut * t + 2.0 * PI / 3.0) else 0.0
                        stampConductance(a, in1, in2, 1e-3)
                        if (batp > 0) {
                            stampConductance(a, batp, in2, 1e-3)
                        }
                        stampConductance(a, u, 0, 1.0 / 0.2); stampCurrentSource(b, 0, u, vu / 0.2)
                        stampConductance(a, vPin, 0, 1.0 / 0.2); stampCurrentSource(b, 0, vPin, vv / 0.2)
                        stampConductance(a, w, 0, 1.0 / 0.2); stampCurrentSource(b, 0, w, vw / 0.2)
                    }
                    "statcom_conv" -> {
                        val l1 = pins["l1"] ?: 0; val l2 = pins["l2"] ?: 0; val l3 = pins["l3"] ?: 0
                        stampConductance(a, l1, l2, 1e-3)
                        stampConductance(a, l2, l3, 1e-3)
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
                    "ct_sensor" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                        val s1 = pins["s1"] ?: 0; val s2 = pins["s2"] ?: 0
                        val rPri = 0.005
                        stampConductance(a, p1, p2, 1.0 / rPri)
                        val iPri = (vNode(p1) - vNode(p2)) / rPri
                        val ratio = c.getParam("ratio", 20.0).coerceAtLeast(1.0)
                        stampConductance(a, s1, s2, 1.0)
                        stampCurrentSource(b, s2, s1, iPri / ratio)
                    }
                    "pt_sensor" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0
                        val s1 = pins["s1"] ?: 0; val s2 = pins["s2"] ?: 0
                        val vp = c.getParam("primaryV", 11000.0).coerceAtLeast(1.0)
                        val vs = c.getParam("secondaryV", 110.0).coerceAtLeast(1.0)
                        val ratio = vs / vp
                        val rW = 0.5
                        stampConductance(a, p1, p2, 1.0 / (rW * 200.0))
                        val vPri = vNode(p1) - vNode(p2)
                        stampConductance(a, s1, s2, 1.0 / rW)
                        stampCurrentSource(b, s2, s1, (vPri * ratio) / rW)
                    }
                    "xfmr_3ph" -> {
                        val p1 = pins["p1"] ?: 0; val p2 = pins["p2"] ?: 0; val p3 = pins["p3"] ?: 0
                        val s1 = pins["s1"] ?: 0; val s2 = pins["s2"] ?: 0; val s3 = pins["s3"] ?: 0
                        val vp = c.getParam("primaryV", 11000.0).coerceAtLeast(1.0)
                        val vs = c.getParam("secondaryV", 400.0).coerceAtLeast(1.0)
                        val ratio = vs / vp
                        val rW = 0.5
                        stampConductance(a, p1, 0, 1.0 / (rW * 20.0))
                        stampConductance(a, p2, 0, 1.0 / (rW * 20.0))
                        stampConductance(a, p3, 0, 1.0 / (rW * 20.0))
                        stampConductance(a, s1, 0, 1.0 / rW); stampCurrentSource(b, 0, s1, (vNode(p1) * ratio) / rW)
                        stampConductance(a, s2, 0, 1.0 / rW); stampCurrentSource(b, 0, s2, (vNode(p2) * ratio) / rW)
                        stampConductance(a, s3, 0, 1.0 / rW); stampCurrentSource(b, 0, s3, (vNode(p3) * ratio) / rW)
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
                "switch_spst", "circuit_breaker", "mcb", "mccb", "acb", "vcb", "rccb", "rcbo", "elcb",
                "fuse_switch", "isolator", "motor_starter_dol", "star_delta_starter", "thermal_overload_relay",
                "overcurrent_relay", "earth_fault_relay", "diff_relay", "uv_ov_relay", "motor_prot_relay",
                "dist_board", "switchgear", "bbt_tapoff" ->
                    if (c.getParam("closed", 1.0) >= 0.5) dv / c.getParam("ron", 0.008).coerceAtLeast(1e-4) else 0.0
                "switch_spdt", "ats_changeover" -> {
                    val vCom = nodeVoltages[pins["com"] ?: 0] ?: 0.0
                    val sel = c.getParam("position", c.getParam("sourceSelect", 0.0)) >= 0.5
                    val target = nodeVoltages[pins[if (!sel) "n1" else "n2"] ?: 0] ?: 0.0
                    val ron = c.getParam("ron", 0.01).coerceAtLeast(1e-4)
                    (target - vCom) / ron
                }
                "dc_combiner_box" -> {
                    if (c.getParam("closed", 1.0) < 0.5) 0.0
                    else {
                        val vOut = nodeVoltages[pins["out_p"] ?: 0] ?: 0.0
                        listOf("pv1", "pv2", "pv3").sumOf { pid ->
                            val nIn = pins[pid] ?: 0
                            if (nIn > 0) {
                                val vIn = nodeVoltages[nIn] ?: 0.0
                                if (vIn >= vOut) (vIn - vOut) / 0.02 else 0.0
                            } else 0.0
                        }
                    }
                }
                "spd", "lightning_arrester", "mov" -> {
                    val vClamp = c.getParam("clampV", 450.0)
                    if (abs(dv) > vClamp) (abs(dv) - vClamp) / 0.5 else dv * 1e-7
                }
                "ct_sensor" -> {
                    val vP1 = nodeVoltages[pins["p1"] ?: 0] ?: 0.0
                    val vP2 = nodeVoltages[pins["p2"] ?: 0] ?: 0.0
                    (vP1 - vP2) / 0.005
                }
                "relay", "contactor", "timer_relay" -> {
                    val vNo = nodeVoltages[pins["no"] ?: 0] ?: 0.0
                    val vCom = nodeVoltages[pins["com"] ?: 0] ?: 0.0
                    (vNo - vCom) * 100.0
                }
                "bbt_end_feed" -> {
                    val matFactor = if (c.getStringParam("conductor", "Copper (Cu)").startsWith("Aluminum")) 1.55 else 1.0
                    dv / (c.getParam("ron", 0.002) * matFactor).coerceAtLeast(2e-4)
                }
                "bbt_trunking" -> {
                    val vIn = nodeVoltages[pins["in"] ?: 0] ?: 0.0
                    val vTap = nodeVoltages[pins["tap"] ?: 0] ?: 0.0
                    val vOut = nodeVoltages[pins["out"] ?: 0] ?: 0.0
                    val rHalf = (bbtSectionResistance(c) / 2.0).coerceAtLeast(2e-4)
                    val i1 = (vIn - vTap) / rHalf
                    val i2 = (vTap - vOut) / rHalf
                    if (abs(i1) >= abs(i2)) i1 else i2
                }
                "bbt_tee" -> {
                    val vIn = nodeVoltages[pins["in"] ?: 0] ?: 0.0
                    val rJoint = bbtSectionResistance(c).coerceAtLeast(2e-4)
                    val iOut = (vIn - (nodeVoltages[pins["out"] ?: 0] ?: 0.0)) / rJoint
                    val iB1 = (vIn - (nodeVoltages[pins["b1"] ?: 0] ?: 0.0)) / rJoint
                    val iB2 = (vIn - (nodeVoltages[pins["b2"] ?: 0] ?: 0.0)) / rJoint
                    iOut + iB1 + iB2
                }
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
                "ammeter_dc", "ammeter_ac", "wattmeter", "energy_meter", "pf_meter", "clamp_meter", "bidirectional_meter" -> dv * 1000.0
                "motor_dc", "motor_1ph_ind" -> {
                    val ra = c.getParam("ra", 2.0).coerceAtLeast(0.1)
                    val omega = history.motorOmegaRad[c.instanceId] ?: 0.0
                    (dv - c.getParam("kt", 0.1) * omega) / ra
                }
                "push_button" -> {
                    val pressed = c.getParam("pressed", 0.0) >= 0.5
                    val nc = c.getParam("normallyClosed", 0.0) >= 0.5
                    val closed = if (nc) !pressed else pressed
                    if (closed) dv * 100.0 else 0.0
                }
                in DiagramSwitchHelper.sourceTypeIds -> {
                    if (!DiagramSwitchHelper.isSourceEnabled(c)) {
                        dv * 1e-8
                    } else when (c.typeId) {
                        "three_phase_source", "gen_sync" -> {
                            val i1 = branchCurrents["${c.instanceId}_l1"] ?: 0.0
                            val i2 = branchCurrents["${c.instanceId}_l2"] ?: 0.0
                            val i3 = branchCurrents["${c.instanceId}_l3"] ?: 0.0
                            listOf(i1, i2, i3).maxByOrNull { abs(it) } ?: 0.0
                        }
                        "current_source" -> c.getParam("current", 1.0)
                        else -> branchCurrents[c.instanceId] ?: (dv * 1e-8)
                    }
                }
                "bjt_npn" -> {
                    val vbe = (nodeVoltages[pins["b_g"] ?: 0] ?: 0.0) - (nodeVoltages[pins["e_s"] ?: 0] ?: 0.0)
                    val vce = (nodeVoltages[pins["c_d"] ?: 0] ?: 0.0) - (nodeVoltages[pins["e_s"] ?: 0] ?: 0.0)
                    val vbeOn = c.getParam("vbeOn", 0.7)
                    val beta = c.getParam("beta", 150.0)
                    if (vbe >= vbeOn) {
                        val ib = ((vbe - vbeOn) / 50.0).coerceAtLeast(0.0)
                        if (vce > 0.2) (beta * ib).coerceAtMost(20.0) else (vce / 0.5)
                    } else 0.0
                }
                "bjt_pnp" -> {
                    val veb = (nodeVoltages[pins["e_s"] ?: 0] ?: 0.0) - (nodeVoltages[pins["b_g"] ?: 0] ?: 0.0)
                    val vbeOn = c.getParam("vbeOn", 0.7)
                    val beta = c.getParam("beta", 150.0)
                    if (veb >= vbeOn) (beta * ((veb - vbeOn) / 50.0)).coerceAtMost(20.0) else 0.0
                }
                "mosfet_n", "igbt" -> {
                    val vgs = (nodeVoltages[pins["b_g"] ?: 0] ?: 0.0) - (nodeVoltages[pins["e_s"] ?: 0] ?: 0.0)
                    val vds = (nodeVoltages[pins["c_d"] ?: 0] ?: 0.0) - (nodeVoltages[pins["e_s"] ?: 0] ?: 0.0)
                    val vth = c.getParam("vth", 3.0)
                    val rdsOn = c.getParam("rdsOn", c.getParam("vceSat", 0.05)).coerceAtLeast(0.005)
                    if (vgs >= vth) {
                        val overdrive = (vgs - vth).coerceAtLeast(0.1)
                        val gCh = (1.0 / rdsOn) * (overdrive / 5.0).coerceIn(0.2, 1.0)
                        vds * gCh
                    } else vds * 1e-7
                }
                "mosfet_p" -> {
                    val vsg = (nodeVoltages[pins["e_s"] ?: 0] ?: 0.0) - (nodeVoltages[pins["b_g"] ?: 0] ?: 0.0)
                    val vsd = (nodeVoltages[pins["e_s"] ?: 0] ?: 0.0) - (nodeVoltages[pins["c_d"] ?: 0] ?: 0.0)
                    val vth = c.getParam("vth", 3.5)
                    val rdsOn = c.getParam("rdsOn", 0.1).coerceAtLeast(0.005)
                    if (vsg >= vth) vsd / rdsOn else vsd * 1e-7
                }
                "voltage_regulator", "linear_regulator", "adjustable_regulator" -> {
                    val vIn = (nodeVoltages[pins["vin"] ?: 0] ?: 0.0) - (nodeVoltages[pins["gnd"] ?: 0] ?: 0.0)
                    val vOut = (nodeVoltages[pins["vout"] ?: 0] ?: 0.0) - (nodeVoltages[pins["gnd"] ?: 0] ?: 0.0)
                    val vTarget = c.getParam("vout", 5.0)
                    val dropout = c.getParam("dropout", 1.5)
                    val regV = (vIn - dropout).coerceIn(0.0, vTarget)
                    ((regV - vOut) / 0.1).coerceAtLeast(0.0)
                }
                "bms" -> dv / 0.01
                else -> branchCurrents[c.instanceId] ?: (dv * 1e-3)
            }

            branchCurrents[c.instanceId] = current
            val power = computeThermalPowerWatts(c, pins, nodeVoltages, current, dv, isTransient)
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
                runtimeIssues.add(
                    DrcIssue(
                        id = "rev_${c.instanceId}",
                        severity = DrcSeverity.ERROR,
                        title = "Reverse Polarity on ${c.refDes}",
                        description = faultMsg,
                        resolution = "Flip ${c.refDes} so + faces higher potential.",
                        componentId = c.instanceId,
                        fixActionId = "flip_polarity:${c.instanceId}",
                        fixLabel = "Flip 180°"
                    )
                )
            }
            if (c.typeId == "resistor" && power > c.getParam("powerRating", 0.5)) {
                faultFlag = true
                faultMsg = "Overpower: ${String.format("%.2f", power)}W > ${c.getParam("powerRating", 0.5)}W"
                runtimeIssues.add(
                    DrcIssue(
                        id = "pwr_${c.instanceId}",
                        severity = DrcSeverity.WARNING,
                        title = "${c.refDes} Overloaded",
                        description = faultMsg,
                        resolution = "Increase resistance or power rating.",
                        componentId = c.instanceId,
                        fixActionId = "upgrade_res_power:${c.instanceId}",
                        fixLabel = "Upgrade W"
                    )
                )
            }
            if (c.typeId == "led" && current > c.getParam("maxCurrent", 0.03)) {
                faultFlag = true
                faultMsg = "LED Overcurrent: ${DomainSimulators.formatEng(current, "A")}"
                runtimeIssues.add(
                    DrcIssue(
                        id = "led_${c.instanceId}",
                        severity = DrcSeverity.WARNING,
                        title = "${c.refDes} Overcurrent",
                        description = faultMsg,
                        resolution = "Add a current-limiting series resistor.",
                        componentId = c.instanceId,
                        fixActionId = "limit_led:${c.instanceId}",
                        fixLabel = "Add Series R"
                    )
                )
            }
            if (c.typeId in setOf("bbt_trunking", "bbt_tapoff", "bbt_end_feed", "bbt_tee")) {
                val ratedA = c.getParam("ratedCurrent", if (c.typeId == "bbt_tapoff") 160.0 else 1600.0)
                if (abs(current) > ratedA) {
                    faultFlag = true
                    faultMsg = "BBT Overload: ${DomainSimulators.formatEng(abs(current), "A")} > ${ratedA.toInt()}A"
                    runtimeIssues.add(
                        DrcIssue(
                            id = "bbt_${c.instanceId}",
                            severity = DrcSeverity.WARNING,
                            title = "${c.refDes} Ampacity Exceeded",
                            description = faultMsg,
                            resolution = "Upgrade BBT busbar rating or split load across an additional tap-off box.",
                            componentId = c.instanceId,
                            fixActionId = "upgrade_bbt:${c.instanceId}",
                            fixLabel = "Upgrade A"
                        )
                    )
                }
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

    private fun computeThermalPowerWatts(
        c: PlacedComponent,
        pins: Map<String, Int>,
        nodeVoltages: Map<Int, Double>,
        primaryCurrent: Double,
        primaryDv: Double,
        isTransient: Boolean
    ): Double {
        fun v(pinKey: String): Double = nodeVoltages[pins[pinKey] ?: 0] ?: 0.0
        return when (c.typeId) {
            "capacitor", "polarized_capacitor", "var_capacitor" -> {
                if (!isTransient) 0.0
                else {
                    val esr = c.getParam("esr", 0.05).coerceAtLeast(0.0)
                    primaryCurrent * primaryCurrent * esr
                }
            }
            "inductor", "var_inductor" -> {
                val dcr = c.getParam("dcr", 0.2).coerceAtLeast(1e-3)
                primaryCurrent * primaryCurrent * dcr
            }
            "transformer", "xfmr_1ph" -> {
                val vp = c.getParam("primaryV", 230.0).coerceAtLeast(0.1)
                val vs = c.getParam("secondaryV", 24.0).coerceAtLeast(0.1)
                val ratio = vs / vp
                val rW = c.getParam("windingR", 0.5).coerceAtLeast(0.05)
                val eta = (c.getParam("efficiency", 96.0) / 100.0).coerceIn(0.80, 0.997)
                val vPri = v("p1") - v("p2")
                val vSec = v("s1") - v("s2")
                val iSec = (vPri * ratio - vSec) / rW
                val throughputW = abs(vSec * iSec)
                val copperLoss = iSec * iSec * rW
                val coreLoss = throughputW * (1.0 - eta)
                (copperLoss * 0.25 + coreLoss).coerceAtMost(max(1.0, abs(vPri * primaryCurrent) * 0.08))
            }
            "xfmr_3ph" -> {
                val vp = c.getParam("primaryV", 11000.0).coerceAtLeast(1.0)
                val vs = c.getParam("secondaryV", 400.0).coerceAtLeast(1.0)
                val ratio = vs / vp
                val rW = 0.5
                val throughputW = abs(v("s1") * ((v("p1") * ratio - v("s1")) / rW)) +
                    abs(v("s2") * ((v("p2") * ratio - v("s2")) / rW)) +
                    abs(v("s3") * ((v("p3") * ratio - v("s3")) / rW))
                throughputW * 0.025
            }
            "potentiometer" -> {
                val rTot = c.getParam("resistance", 10000.0).coerceAtLeast(1.0)
                val ratio = (c.getParam("wiperPos", 50.0) / 100.0).coerceIn(0.01, 0.99)
                val ra = (rTot * ratio).coerceAtLeast(0.1)
                val rb = (rTot * (1.0 - ratio)).coerceAtLeast(0.1)
                val va = v("p1")
                val vw = v("wiper")
                val vb = v("p2")
                ((va - vw) * (va - vw) / ra) + ((vw - vb) * (vw - vb) / rb)
            }
            "bjt_npn" -> {
                val vbe = v("b_g") - v("e_s")
                val vce = v("c_d") - v("e_s")
                val vbeOn = c.getParam("vbeOn", 0.7)
                if (vbe >= vbeOn) {
                    val ib = ((vbe - vbeOn) / 50.0).coerceAtLeast(0.0)
                    abs(vce * primaryCurrent) + abs(vbe * ib)
                } else 0.0
            }
            "bjt_pnp" -> {
                val veb = v("e_s") - v("b_g")
                val vec = v("e_s") - v("c_d")
                val vbeOn = c.getParam("vbeOn", 0.7)
                if (veb >= vbeOn) {
                    val ib = ((veb - vbeOn) / 50.0).coerceAtLeast(0.0)
                    abs(vec * primaryCurrent) + abs(veb * ib)
                } else 0.0
            }
            "mosfet_n", "igbt" -> {
                val vds = v("c_d") - v("e_s")
                abs(vds * primaryCurrent)
            }
            "mosfet_p" -> {
                val vsd = v("e_s") - v("c_d")
                abs(vsd * primaryCurrent)
            }
            "bridge_rectifier_ic", "rect_1ph_bridge" -> {
                val ac1 = v("ac1"); val ac2 = v("ac2")
                val pos = v("pos"); val neg = v("neg")
                val vf = c.getParam("vf", 0.7)
                val ron = c.getParam("ron", 0.1).coerceAtLeast(0.01)
                val pairs = listOf(ac1 to pos, ac2 to pos, neg to ac1, neg to ac2)
                pairs.sumOf { (va, vk) ->
                    val vd = va - vk
                    if (vd >= vf) {
                        val id = (vd - vf) / ron
                        abs(vd * id)
                    } else 0.0
                }
            }
            "voltage_regulator", "linear_regulator", "adjustable_regulator" -> {
                val vIn = v("vin") - v("gnd")
                val vOut = v("vout") - v("gnd")
                val passHeat = max(0.0, (vIn - vOut) * max(0.0, primaryCurrent))
                val iqHeat = max(0.0, vIn) * 0.005
                passHeat + iqHeat
            }
            "opamp", "comparator", "instrumentation_amp", "diff_amp" -> {
                val vp = v("vp"); val vn = v("vn"); val vOut = v("out")
                val gain = if (c.typeId == "opamp") {
                    c.getParam("aol", 1e5).coerceIn(100.0, 1e6)
                } else {
                    c.getParam("gain", if (c.typeId == "diff_amp") 10.0 else 100.0)
                }
                val vPos = c.getParam("vRailPos", c.getParam("vHigh", 15.0))
                val vNeg = c.getParam("vRailNeg", c.getParam("vLow", -15.0))
                val rOut = c.getParam("rOut", 10.0).coerceIn(1.0, 500.0)
                val vDiff = vp - vn
                val rawOut = gain * vDiff
                val targetV = if (c.typeId == "comparator") {
                    if (vDiff >= 0.0) vPos else vNeg
                } else if (rawOut >= vNeg - 0.01 && rawOut <= vPos + 0.01) {
                    rawOut
                } else {
                    val midRail = 0.5 * (vPos + vNeg)
                    val halfSpan = (0.5 * (vPos - vNeg)).coerceAtLeast(0.1)
                    midRail + halfSpan * tanh((rawOut - midRail) / halfSpan)
                }
                val iOut = (targetV - vOut) / rOut
                val railDrop = if (iOut >= 0.0) max(0.5, vPos - vOut) else max(0.5, vOut - vNeg)
                val iqHeat = 0.002 * abs(vPos - vNeg)
                abs(iOut) * railDrop + iqHeat
            }
            "voltage_follower" -> {
                val vOut = v("y")
                val vIn = v("a")
                val iOut = (vIn - vOut) / 5.0
                abs(iOut) * 1.5 + 0.025
            }
            "timer_555" -> {
                val vcc = v("vcc") - v("gnd")
                val vOut = v("out") - v("gnd")
                abs(vcc) * 0.008 + abs(vOut * 0.015)
            }
            "buck_converter", "boost_converter", "buck_boost_conv", "sepic_conv", "cuk_conv",
            "zeta_conv", "flyback_conv", "forward_conv", "push_pull_conv", "half_bridge_conv",
            "full_bridge_conv", "llc_resonant_conv", "dab_conv", "phase_shifted_fb",
            "interleaved_buck", "interleaved_boost", "bidirectional_dcdc", "charge_pump_conv",
            "mppt_controller", "pwm_charge_ctrl" -> {
                val vinN = pins["vin"] ?: pins["pv_p"] ?: pins["pv"] ?: 0
                val voutN = pins["vout"] ?: pins["bat_p"] ?: pins["bat"] ?: 0
                val gndN = pins["gnd"] ?: 0
                val vGnd = nodeVoltages[gndN] ?: 0.0
                val vIn = ((nodeVoltages[vinN] ?: 0.0) - vGnd).coerceAtLeast(0.0)
                val vOut = (nodeVoltages[voutN] ?: 0.0) - vGnd
                val d = (c.getParam("duty", 50.0) / 100.0).coerceIn(0.05, 0.94)
                val nRatio = c.getParam("turnsRatio", 0.5)
                val vTarget = when (c.typeId) {
                    "buck_converter", "interleaved_buck" -> vIn * d
                    "boost_converter", "interleaved_boost" -> vIn / (1.0 - d)
                    "buck_boost_conv", "sepic_conv", "cuk_conv", "zeta_conv" -> vIn * d / (1.0 - d)
                    "flyback_conv" -> vIn * nRatio * d / (1.0 - d)
                    "forward_conv" -> vIn * nRatio * d
                    "push_pull_conv", "half_bridge_conv", "full_bridge_conv", "phase_shifted_fb" -> vIn * 2.0 * nRatio * d
                    "llc_resonant_conv" -> {
                        val npNs = c.getParam("turnsRatio", 4.0).coerceAtLeast(0.1)
                        val mGain = c.getParam("gainRatio", 1.0)
                        (vIn / npNs) * mGain
                    }
                    "dab_conv" -> {
                        val phi = abs(c.getParam("phaseShiftDeg", 30.0)) / 90.0
                        vIn * nRatio * (0.4 + 0.6 * phi)
                    }
                    "bidirectional_dcdc" -> min(c.getParam("vOutTarget", 48.0), vIn * d.coerceAtLeast(0.1) * 2.0)
                    "charge_pump_conv" -> vIn * c.getParam("multiplier", 2.0)
                    "mppt_controller" -> c.getParam("vOutTarget", 48.0).coerceAtMost(vIn * 1.8)
                    "pwm_charge_ctrl" -> c.getParam("floatV", 13.8).coerceAtMost(vIn)
                    else -> vIn * d
                }
                val iOut = ((vTarget - vOut) / 0.1).coerceAtLeast(0.0)
                val eta = (c.getParam("efficiency", 90.0) / 100.0).coerceIn(0.5, 0.99)
                val pOut = max(0.0, vOut * iOut)
                pOut * ((1.0 / eta) - 1.0) + vIn * 0.004
            }
            else -> abs(primaryDv * primaryCurrent)
        }
    }

    private fun computePowerBalance(comps: List<PlacedComponent>, telemetry: Map<String, ComponentSimTelemetry>): Triple<Double, Double, Double> {
        var pIn = 0.0
        var pDiss = 0.0
        comps.forEach { c ->
            val p = telemetry[c.instanceId]?.powerWatts ?: 0.0
            if (c.typeId in DiagramSwitchHelper.sourceTypeIds) {
                if (DiagramSwitchHelper.isSourceEnabled(c)) {
                    pIn += p
                }
            } else {
                pDiss += p
            }
        }
        val eff = if (pIn > 1e-6) ((pDiss / pIn) * 100.0).coerceIn(0.0, 100.0) else 0.0
        return Triple(pIn, pDiss, eff)
    }

    private fun bbtSectionResistance(c: PlacedComponent): Double {
        val baseR = c.getParam("barR", if (c.typeId == "bbt_tee") 0.003 else 0.004)
        val lengthFactor = if (c.numericParams.containsKey("lengthM")) {
            c.getParam("lengthM", 3.0).coerceAtLeast(0.1) / 3.0
        } else 1.0
        val matFactor = if (c.getStringParam("conductor", "Copper (Cu)").startsWith("Aluminum")) 1.55 else 1.0
        val ratingScale = 1600.0 / c.getParam("ratedCurrent", 1600.0).coerceAtLeast(100.0)
        return (baseR * lengthFactor * matFactor * ratingScale).coerceAtLeast(5e-4)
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
