package com.example.simulation

import com.example.domain.model.CircuitProject
import com.example.domain.model.PlacedComponent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * First-class Monte Carlo component tolerance & parameter variation sweep solver.
 * Executes repeated MNA simulations (DC OP, AC Bode, or Transient) across passive,
 * semiconductor, and source tolerances to compute yield, Cpk, spread envelopes,
 * and Pearson-correlation sensitivity distributions.
 */
object MonteCarloSimulationSolver {

    internal data class PerturbableParam(
        val componentId: String,
        val refDes: String,
        val paramKey: String,
        val paramLabel: String,
        val nominalValue: Double,
        val tolerancePercent: Double,
        val minBound: Double,
        val maxBound: Double
    )

    fun runSweep(
        project: CircuitProject,
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        config: SimulationConfig,
        startMs: Long
    ): SimulationResult {
        val runs = config.mcRuns.coerceIn(10, 500)
        val defaultTol = config.mcDefaultTolerancePct.coerceIn(0.05, 50.0)
        val rng = Random(config.mcSeed)
        val domain = config.mcDomain

        val targetNode = resolveTargetNode(project, comps, netlist, config.mcTargetNode)
        val targetNodeLabel = resolveNodeLabel(project, comps, netlist, targetNode)
        val params = extractPerturbableParams(comps, defaultTol, domain)

        val simSubConfig = buildDomainSubConfig(config, domain)
        val nominalResult = executeSubDomain(comps, netlist, simSubConfig, domain, startMs)
        if (!nominalResult.converged) {
            return SimulationResult(
                mode = SimulationMode.MONTE_CARLO,
                converged = false,
                iterationsUsed = nominalResult.iterationsUsed,
                elapsedMs = System.currentTimeMillis() - startMs,
                netlist = netlist,
                nodeVoltages = nominalResult.nodeVoltages,
                branchCurrents = nominalResult.branchCurrents,
                telemetry = nominalResult.telemetry,
                drcIssues = nominalResult.drcIssues,
                solverLogs = nominalResult.solverLogs + "Monte Carlo aborted: nominal ${domain.shortName} simulation failed to converge."
            )
        }

        val nominalExtraction = extractMetricDefinition(nominalResult, targetNode, domain)
        val nominalValue = nominalExtraction.value
        val (lsl, usl) = resolveSpecLimits(config, nominalValue)

        // Pre-allocate trial storage and envelope min/max trackers
        val trialMetrics = mutableListOf<Double>()
        val trialPassed = mutableListOf<Boolean>()
        val trialRecords = mutableListOf<MonteCarloTrial>()
        // Store per-param sampled values ONLY for converged trials so correlations match 1:1
        val paramSamples = List(params.size) { mutableListOf<Double>() }

        val nomEnvPairs = extractEnvelopeSeries(nominalResult, targetNode, domain)
        val envAxes = nomEnvPairs.map { it.first }
        val envNom = nomEnvPairs.map { it.second }
        val envMin = DoubleArray(envNom.size) { envNom[it] }
        val envMax = DoubleArray(envNom.size) { envNom[it] }

        var totalIterations = nominalResult.iterationsUsed
        var convergedCount = 0

        for (runIdx in 0 until runs) {
            val sampledVals = DoubleArray(params.size)
            val overrideByComp = mutableMapOf<String, MutableMap<String, Double>>()

            params.forEachIndexed { pIdx, spec ->
                val zUnit = sampleUnitDeviate(rng, config.mcDistribution)
                val relDelta = (spec.tolerancePercent / 100.0) * zUnit
                val rawVal = spec.nominalValue * (1.0 + relDelta)
                val clamped = rawVal.coerceIn(spec.minBound, spec.maxBound)
                sampledVals[pIdx] = clamped
                overrideByComp.getOrPut(spec.componentId) { mutableMapOf() }[spec.paramKey] = clamped
            }

            val perturbedComps = comps.map { c ->
                val overrides = overrideByComp[c.instanceId]
                if (overrides == null) c
                else c.copy(numericParams = c.numericParams + overrides)
            }

            val trialRes = executeSubDomain(perturbedComps, netlist, simSubConfig, domain, startMs)
            totalIterations += trialRes.iterationsUsed

            val metric = if (trialRes.converged) {
                extractMetricValue(trialRes, targetNode, domain, nominalExtraction.metricKind)
            } else null

            if (metric != null && metric.isFinite()) {
                convergedCount++
                val passed = metric in lsl..usl
                trialMetrics.add(metric)
                trialPassed.add(passed)
                trialRecords.add(MonteCarloTrial(runIdx + 1, metric, passed, converged = true))
                for (pIdx in params.indices) {
                    paramSamples[pIdx].add(sampledVals[pIdx])
                }

                // Update envelope if point grid aligns
                if (envNom.isNotEmpty()) {
                    val trialEnv = extractEnvelopeSeries(trialRes, targetNode, domain)
                    val count = min(envNom.size, trialEnv.size)
                    for (k in 0 until count) {
                        val v = trialEnv[k].second
                        if (v.isFinite()) {
                            if (v < envMin[k]) envMin[k] = v
                            if (v > envMax[k]) envMax[k] = v
                        }
                    }
                }
            } else {
                trialRecords.add(MonteCarloTrial(runIdx + 1, nominalValue, passed = false, converged = false))
            }
        }

        if (trialMetrics.isEmpty()) {
            return SimulationResult(
                mode = SimulationMode.MONTE_CARLO,
                converged = false,
                iterationsUsed = totalIterations,
                elapsedMs = System.currentTimeMillis() - startMs,
                netlist = netlist,
                nodeVoltages = nominalResult.nodeVoltages,
                branchCurrents = nominalResult.branchCurrents,
                telemetry = nominalResult.telemetry,
                drcIssues = nominalResult.drcIssues,
                solverLogs = listOf("Monte Carlo sweep had 0 converged trials out of $runs runs.")
            )
        }

        val sorted = trialMetrics.sorted()
        val nValid = trialMetrics.size
        val mean = trialMetrics.average()
        val median = if (nValid % 2 == 1) sorted[nValid / 2]
        else 0.5 * (sorted[nValid / 2 - 1] + sorted[nValid / 2])
        val variance = if (nValid > 1) {
            trialMetrics.sumOf { (it - mean) * (it - mean) } / (nValid - 1)
        } else 0.0
        val stdDev = sqrt(max(0.0, variance))
        val minVal = sorted.first()
        val maxVal = sorted.last()
        val p05 = percentile(sorted, 0.05)
        val p95 = percentile(sorted, 0.95)

        val passCount = trialPassed.count { it }
        val failCount = nValid - passCount
        val yieldPct = (passCount.toDouble() / nValid.toDouble()) * 100.0

        val cp = if (stdDev > 1e-12) (usl - lsl) / (6.0 * stdDev) else 99.9
        val cpk = if (stdDev > 1e-12) {
            min((usl - mean) / (3.0 * stdDev), (mean - lsl) / (3.0 * stdDev))
        } else 99.9

        val bins = buildHistogram(trialMetrics, minVal, maxVal, lsl, usl, binCount = 18)
        val sensitivities = computeSensitivities(params, paramSamples, trialMetrics, mean, nominalValue)

        val envelopePoints = envAxes.indices.map { k ->
            MonteCarloEnvelopePoint(
                axisValue = envAxes[k],
                nominalValue = envNom[k],
                minValue = envMin[k],
                maxValue = envMax[k]
            )
        }

        val (envAxisLbl, envValLbl) = when (domain) {
            MonteCarloDomain.AC_BODE_CUTOFF -> "Frequency (Hz)" to "Magnitude (dB)"
            MonteCarloDomain.TRANSIENT_PEAK -> "Time (s)" to "Node Voltage (V)"
            MonteCarloDomain.DC_OPERATING_POINT -> "" to ""
        }

        val note = when {
            params.isEmpty() -> "No passive/active tolerance parameters found on active sheet."
            else -> "Swept ${params.size} parameter(s) across $runs ${config.mcDistribution.shortName} trials (±${formatCompact(defaultTol)}% default)."
        }

        val mcResult = MonteCarloSweepResult(
            domain = domain,
            targetNode = targetNode,
            targetNodeLabel = targetNodeLabel,
            metricLabel = nominalExtraction.label,
            metricUnit = nominalExtraction.unit,
            distribution = config.mcDistribution,
            totalRuns = runs,
            convergedRuns = convergedCount,
            defaultTolerancePct = defaultTol,
            nominalValue = nominalValue,
            mean = mean,
            median = median,
            stdDev = stdDev,
            minSample = minVal,
            maxSample = maxVal,
            p05 = p05,
            p95 = p95,
            lowerSpecLimit = lsl,
            upperSpecLimit = usl,
            passCount = passCount,
            failCount = failCount,
            yieldPercent = yieldPct,
            cp = cp,
            cpk = cpk,
            parameterCount = params.size,
            histogramBins = bins,
            sensitivities = sensitivities,
            envelopePoints = envelopePoints,
            envelopeAxisLabel = envAxisLbl,
            envelopeValueLabel = envValLbl,
            trials = trialRecords,
            note = note
        )

        val topSensText = sensitivities.firstOrNull()?.let {
            " • Top driver: ${it.refDes}.${it.paramLabel} (${String.format("%.0f", it.varianceSharePercent)}% var)"
        } ?: ""

        val logs = mutableListOf(
            "Monte Carlo (${domain.shortName}) on $targetNodeLabel: $convergedCount/$runs converged.",
            "Metric ${nominalExtraction.label}: nom=${formatMetric(nominalValue, nominalExtraction.unit)}, mean=${formatMetric(mean, nominalExtraction.unit)}, σ=${formatMetric(stdDev, nominalExtraction.unit)}",
            "Yield=${String.format("%.1f", yieldPct)}% ($passCount/$nValid pass), Cpk=${String.format("%.2f", cpk)}$topSensText"
        )

        return SimulationResult(
            mode = SimulationMode.MONTE_CARLO,
            converged = true,
            iterationsUsed = totalIterations,
            elapsedMs = System.currentTimeMillis() - startMs,
            netlist = netlist,
            nodeVoltages = nominalResult.nodeVoltages,
            branchCurrents = nominalResult.branchCurrents,
            telemetry = nominalResult.telemetry,
            timeSeries = nominalResult.timeSeries,
            acPoints = nominalResult.acPoints,
            instrumentReadings = nominalResult.instrumentReadings,
            drcIssues = nominalResult.drcIssues,
            solverLogs = logs,
            totalInputPowerW = nominalResult.totalInputPowerW,
            totalDissipatedPowerW = nominalResult.totalDissipatedPowerW,
            efficiencyPercent = nominalResult.efficiencyPercent,
            monteCarloResult = mcResult
        )
    }

    private fun buildDomainSubConfig(config: SimulationConfig, domain: MonteCarloDomain): SimulationConfig =
        when (domain) {
            MonteCarloDomain.DC_OPERATING_POINT -> config.copy(mode = SimulationMode.DC_OPERATING_POINT)
            MonteCarloDomain.AC_BODE_CUTOFF -> config.copy(
                mode = SimulationMode.AC_FREQUENCY,
                acPointsPerDecade = config.acPointsPerDecade.coerceIn(10, 18)
            )
            MonteCarloDomain.TRANSIENT_PEAK -> {
                val dur = config.durationSec.coerceAtLeast(1e-4)
                val step = max(config.timeStepSec, dur / 45.0)
                config.copy(
                    mode = SimulationMode.TRANSIENT,
                    durationSec = dur,
                    timeStepSec = step
                )
            }
        }

    private fun executeSubDomain(
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        subConfig: SimulationConfig,
        domain: MonteCarloDomain,
        startMs: Long
    ): SimulationResult = when (domain) {
        MonteCarloDomain.DC_OPERATING_POINT ->
            CircuitSimulationEngine.runDcOperatingPoint(comps, netlist, subConfig, startMs)
        MonteCarloDomain.AC_BODE_CUTOFF ->
            CircuitSimulationEngine.runAcFrequencySweep(comps, netlist, subConfig, startMs)
        MonteCarloDomain.TRANSIENT_PEAK ->
            CircuitSimulationEngine.runTransientSimulation(comps, netlist, subConfig, startMs)
    }

    private enum class AcMetricKind {
        CUTOFF_HIGH_HZ,
        CUTOFF_LOW_HZ,
        PEAK_GAIN_DB,
        DC_OR_TRANSIENT
    }

    private data class MetricExtraction(
        val value: Double,
        val label: String,
        val unit: String,
        val metricKind: AcMetricKind
    )

    private fun extractMetricDefinition(
        nominalResult: SimulationResult,
        targetNode: Int,
        domain: MonteCarloDomain
    ): MetricExtraction = when (domain) {
        MonteCarloDomain.DC_OPERATING_POINT -> MetricExtraction(
            value = nominalResult.nodeVoltages[targetNode] ?: 0.0,
            label = "DC Node Voltage",
            unit = "V",
            metricKind = AcMetricKind.DC_OR_TRANSIENT
        )
        MonteCarloDomain.TRANSIENT_PEAK -> {
            val peak = nominalResult.timeSeries.maxOfOrNull { abs(it.nodeVoltages[targetNode] ?: 0.0) }
                ?: abs(nominalResult.nodeVoltages[targetNode] ?: 0.0)
            MetricExtraction(
                value = peak,
                label = "Transient Peak |V|",
                unit = "V",
                metricKind = AcMetricKind.DC_OR_TRANSIENT
            )
        }
        MonteCarloDomain.AC_BODE_CUTOFF -> {
            val summary = BodeAnalyzer.summarizeNode(nominalResult.acPoints, targetNode)
            when {
                summary?.cutoffHighHz != null -> MetricExtraction(
                    value = summary.cutoffHighHz,
                    label = "-3dB Cutoff Freq fc",
                    unit = "Hz",
                    metricKind = AcMetricKind.CUTOFF_HIGH_HZ
                )
                summary?.cutoffLowHz != null -> MetricExtraction(
                    value = summary.cutoffLowHz,
                    label = "Lower -3dB Freq fc",
                    unit = "Hz",
                    metricKind = AcMetricKind.CUTOFF_LOW_HZ
                )
                else -> MetricExtraction(
                    value = summary?.peakGainDb ?: 0.0,
                    label = "Peak AC Gain",
                    unit = "dB",
                    metricKind = AcMetricKind.PEAK_GAIN_DB
                )
            }
        }
    }

    private fun extractMetricValue(
        result: SimulationResult,
        targetNode: Int,
        domain: MonteCarloDomain,
        kind: AcMetricKind
    ): Double? = when (domain) {
        MonteCarloDomain.DC_OPERATING_POINT -> result.nodeVoltages[targetNode]
        MonteCarloDomain.TRANSIENT_PEAK ->
            result.timeSeries.maxOfOrNull { abs(it.nodeVoltages[targetNode] ?: 0.0) }
        MonteCarloDomain.AC_BODE_CUTOFF -> {
            val summary = BodeAnalyzer.summarizeNode(result.acPoints, targetNode) ?: return null
            when (kind) {
                AcMetricKind.CUTOFF_HIGH_HZ -> summary.cutoffHighHz
                AcMetricKind.CUTOFF_LOW_HZ -> summary.cutoffLowHz
                AcMetricKind.PEAK_GAIN_DB -> summary.peakGainDb
                AcMetricKind.DC_OR_TRANSIENT -> summary.peakGainDb
            }
        }
    }

    private fun extractEnvelopeSeries(
        result: SimulationResult,
        targetNode: Int,
        domain: MonteCarloDomain
    ): List<Pair<Double, Double>> = when (domain) {
        MonteCarloDomain.AC_BODE_CUTOFF ->
            result.acPoints.map { pt -> pt.frequencyHz to (pt.nodeMagnitudesDb[targetNode] ?: -120.0) }
        MonteCarloDomain.TRANSIENT_PEAK ->
            result.timeSeries.map { sample -> sample.timeSec to (sample.nodeVoltages[targetNode] ?: 0.0) }
        MonteCarloDomain.DC_OPERATING_POINT -> emptyList()
    }

    internal fun extractPerturbableParams(
        comps: List<PlacedComponent>,
        defaultTolerancePct: Double,
        domain: MonteCarloDomain
    ): List<PerturbableParam> {
        val list = mutableListOf<PerturbableParam>()
        comps.forEach { c ->
            val explicitTol = c.numericParams["tolerancePct"]?.takeIf { it > 0.0 }
            val passiveTol = explicitTol ?: defaultTolerancePct
            val sourceTol = explicitTol ?: min(defaultTolerancePct, 2.0)

            when (c.typeId) {
                "resistor" -> {
                    val v = c.getParam("resistance", 1000.0)
                    if (v > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "resistance", "R", v, passiveTol, 1e-4, 1e11))
                }
                "var_resistor" -> {
                    val v = c.getParam("maxResistance", 10000.0)
                    if (v > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "maxResistance", "Rmax", v, passiveTol, 1e-2, 1e11))
                }
                "potentiometer" -> {
                    val v = c.getParam("resistance", 10000.0)
                    if (v > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "resistance", "Rpot", v, passiveTol, 1.0, 1e11))
                }
                "thermistor" -> {
                    val v = c.getParam("r25", 10000.0)
                    if (v > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "r25", "R25", v, passiveTol, 1.0, 1e9))
                }
                "capacitor", "polarized_capacitor", "var_capacitor" -> {
                    val v = c.getParam("capacitance", 100e-6)
                    if (v > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "capacitance", "C", v, passiveTol, 1e-15, 100.0))
                }
                "inductor", "var_inductor" -> {
                    val v = c.getParam("inductance", 10e-3)
                    if (v > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "inductance", "L", v, passiveTol, 1e-12, 1000.0))
                }
                "mutual_inductor" -> {
                    val l1 = c.getParam("l1", 10e-3)
                    val l2 = c.getParam("l2", 10e-3)
                    if (l1 > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "l1", "L1", l1, passiveTol, 1e-10, 1000.0))
                    if (l2 > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "l2", "L2", l2, passiveTol, 1e-10, 1000.0))
                }
                "transformer", "xfmr_1ph", "pt_sensor" -> {
                    val defSec = if (c.typeId == "pt_sensor") 110.0 else 24.0
                    val vs = c.getParam("secondaryV", defSec)
                    if (vs > 0.0) list.add(PerturbableParam(c.instanceId, c.refDes, "secondaryV", "Vsec", vs, passiveTol, 0.1, 1e6))
                }
                "bjt_npn", "bjt_pnp" -> {
                    val beta = c.getParam("beta", 150.0)
                    // BJT hFE / beta naturally spreads wider than resistors
                    val betaTol = explicitTol ?: (defaultTolerancePct * 2.0).coerceAtMost(45.0)
                    list.add(PerturbableParam(c.instanceId, c.refDes, "beta", "β(hFE)", beta, betaTol, 10.0, 1000.0))
                }
                "mosfet_n", "mosfet_p", "igbt" -> {
                    val vth = c.getParam("vth", 3.0)
                    val rdsOn = c.getParam("rdsOn", 0.05)
                    list.add(PerturbableParam(c.instanceId, c.refDes, "vth", "Vth", vth, passiveTol, 0.2, 20.0))
                    list.add(PerturbableParam(c.instanceId, c.refDes, "rdsOn", "Rds(on)", rdsOn, passiveTol, 1e-3, 100.0))
                }
                "zener_diode", "tvs_diode" -> {
                    val vz = c.getParam("vz", 5.1)
                    list.add(PerturbableParam(c.instanceId, c.refDes, "vz", "Vz", vz, passiveTol, 1.0, 1000.0))
                }
                "pn_diode", "schottky_diode", "led" -> {
                    val vf = c.getParam("vf", 0.7)
                    list.add(PerturbableParam(c.instanceId, c.refDes, "vf", "Vf", vf, passiveTol, 0.1, 10.0))
                }
                "opamp" -> {
                    val gbw = c.getParam("gbwMHz", 3.0)
                    list.add(PerturbableParam(c.instanceId, c.refDes, "gbwMHz", "GBW", gbw, passiveTol, 0.05, 500.0))
                }
                "ina_amp", "diff_amp" -> {
                    val defGain = if (c.typeId == "diff_amp") 10.0 else 100.0
                    val gain = c.getParam("gain", defGain)
                    list.add(PerturbableParam(c.instanceId, c.refDes, "gain", "Gain", gain, passiveTol, 0.1, 1e5))
                }
                "dc_voltage", "programmable_source" -> {
                    val v = c.getParam("voltage", 5.0)
                    if (abs(v) > 1e-6 && domain != MonteCarloDomain.AC_BODE_CUTOFF) {
                        list.add(PerturbableParam(c.instanceId, c.refDes, "voltage", "Vin", v, sourceTol, -1e5, 1e5))
                    }
                }
                "ac_voltage", "sine_source", "function_generator", "oscillator" -> {
                    val amp = c.getParam("amplitude", 10.0)
                    if (abs(amp) > 1e-6 && domain == MonteCarloDomain.TRANSIENT_PEAK) {
                        list.add(PerturbableParam(c.instanceId, c.refDes, "amplitude", "Vpk", amp, sourceTol, 1e-3, 1e5))
                    }
                }
                "current_source" -> {
                    val cur = c.getParam("current", 1.0)
                    if (abs(cur) > 1e-9 && domain != MonteCarloDomain.AC_BODE_CUTOFF) {
                        list.add(PerturbableParam(c.instanceId, c.refDes, "current", "Iin", cur, sourceTol, -1e4, 1e4))
                    }
                }
                "battery", "li_ion_battery", "lead_acid_battery" -> {
                    val vBat = c.getParam("nominalV", 12.0)
                    if (vBat > 0.0 && domain != MonteCarloDomain.AC_BODE_CUTOFF) {
                        list.add(PerturbableParam(c.instanceId, c.refDes, "nominalV", "Vbat", vBat, sourceTol, 0.5, 2000.0))
                    }
                }
            }
        }
        return list
    }

    private fun resolveTargetNode(
        project: CircuitProject,
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        requestedNode: Int
    ): Int {
        if (requestedNode in 1..netlist.nodeCount) return requestedNode
        val scopeComp = comps.firstOrNull { it.typeId in setOf("oscilloscope_2ch", "oscilloscope_4ch") }
        val scopePins = scopeComp?.let { netlist.componentPins[it.instanceId] }
        val scopeCh2 = scopePins?.get("ch2")?.takeIf { it in 1..netlist.nodeCount }
        val scopeCh1 = scopePins?.get("ch1")?.takeIf { it in 1..netlist.nodeCount }
        if (scopeCh2 != null) return scopeCh2

        val sourceNodes = buildSet {
            comps.forEach { c ->
                if (c.typeId in setOf("ac_voltage", "sine_source", "function_generator", "dc_voltage", "grid_connection", "oscillator", "battery")) {
                    netlist.componentPins[c.instanceId]?.get("pos")?.let { add(it) }
                    netlist.componentPins[c.instanceId]?.get("out")?.let { add(it) }
                }
            }
        }
        val availableNodes = (1..netlist.nodeCount).toList()
        return availableNodes.firstOrNull { it !in sourceNodes }
            ?: scopeCh1
            ?: availableNodes.firstOrNull()
            ?: 1
    }

    private fun resolveNodeLabel(
        project: CircuitProject,
        comps: List<PlacedComponent>,
        netlist: CompiledNetlist,
        node: Int
    ): String {
        val namedWire = netlist.wireToNode.entries.firstOrNull { it.value == node }
            ?.let { e -> project.wires.firstOrNull { it.id == e.key && it.netName.isNotBlank() }?.netName }
        val pinTag = comps.firstNotNullOfOrNull { c ->
            val pins = netlist.componentPins[c.instanceId] ?: emptyMap()
            val match = pins.entries.firstOrNull { it.value == node && !c.typeId.startsWith("oscilloscope") }
            match?.let { "${c.refDes}·${it.key}" }
        }
        return namedWire?.let { "N$node ($it)" } ?: pinTag?.let { "N$node ($it)" } ?: "Node $node"
    }

    private fun resolveSpecLimits(config: SimulationConfig, nominalValue: Double): Pair<Double, Double> {
        val customMin = config.mcSpecMin
        val customMax = config.mcSpecMax
        val defaultHalfSpan = if (abs(nominalValue) < 1e-4) 0.25 else abs(nominalValue) * 0.05
        val rawMin = customMin ?: (nominalValue - defaultHalfSpan)
        val rawMax = customMax ?: (nominalValue + defaultHalfSpan)
        return if (rawMin <= rawMax) rawMin to rawMax else rawMax to rawMin
    }

    private fun sampleUnitDeviate(rng: Random, dist: MonteCarloDistType): Double = when (dist) {
        MonteCarloDistType.UNIFORM -> rng.nextDouble(-1.0, 1.0)
        MonteCarloDistType.GAUSSIAN_3SIGMA -> {
            val u1 = rng.nextDouble().coerceIn(1e-12, 1.0 - 1e-12)
            val u2 = rng.nextDouble()
            val z = sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
            (z / 3.0).coerceIn(-1.333, 1.333)
        }
    }

    private fun percentile(sorted: List<Double>, q: Double): Double {
        if (sorted.isEmpty()) return 0.0
        if (sorted.size == 1) return sorted.first()
        val idx = q.coerceIn(0.0, 1.0) * (sorted.size - 1)
        val lo = idx.toInt().coerceIn(0, sorted.lastIndex)
        val hi = (lo + 1).coerceIn(0, sorted.lastIndex)
        val frac = idx - lo
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac
    }

    private fun buildHistogram(
        samples: List<Double>,
        minVal: Double,
        maxVal: Double,
        lsl: Double,
        usl: Double,
        binCount: Int
    ): List<MonteCarloBin> {
        val rawSpan = maxVal - minVal
        val span = if (rawSpan > 1e-9) rawSpan else max(1e-4, abs(minVal) * 0.02)
        val lowStart = if (rawSpan > 1e-9) minVal else minVal - span * 0.5
        val step = span / binCount
        val counts = IntArray(binCount)
        samples.forEach { s ->
            val idx = ((s - lowStart) / step).toInt().coerceIn(0, binCount - 1)
            counts[idx]++
        }
        return (0 until binCount).map { i ->
            val bLow = lowStart + i * step
            val bHigh = bLow + step
            val bCenter = 0.5 * (bLow + bHigh)
            MonteCarloBin(
                index = i,
                low = bLow,
                high = bHigh,
                center = bCenter,
                count = counts[i],
                withinSpec = bCenter in lsl..usl
            )
        }
    }

    private fun computeSensitivities(
        params: List<PerturbableParam>,
        paramSamples: List<List<Double>>,
        metrics: List<Double>,
        metricMean: Double,
        nominalMetric: Double
    ): List<MonteCarloSensitivity> {
        if (params.isEmpty() || metrics.size < 3) return emptyList()
        val metricVarSum = metrics.sumOf { (it - metricMean) * (it - metricMean) }
        val rawCorrs = params.indices.map { idx ->
            val xs = paramSamples[idx]
            val xMean = xs.average()
            val xVarSum = xs.sumOf { (it - xMean) * (it - xMean) }
            val covSum = xs.indices.sumOf { k -> (xs[k] - xMean) * (metrics[k] - metricMean) }
            val r = if (xVarSum > 1e-24 && metricVarSum > 1e-24) {
                (covSum / sqrt(xVarSum * metricVarSum)).coerceIn(-1.0, 1.0)
            } else 0.0
            val elasticity = if (xVarSum > 1e-24 && abs(nominalMetric) > 1e-9 && abs(params[idx].nominalValue) > 1e-18) {
                val slope = covSum / xVarSum
                slope * (params[idx].nominalValue / nominalMetric)
            } else 0.0
            r to elasticity
        }
        val r2Sum = rawCorrs.sumOf { it.first * it.first }.coerceAtLeast(1e-12)
        return params.indices.map { idx ->
            val (r, elast) = rawCorrs[idx]
            val share = (r * r / r2Sum) * 100.0
            val p = params[idx]
            MonteCarloSensitivity(
                componentId = p.componentId,
                refDes = p.refDes,
                paramKey = p.paramKey,
                paramLabel = p.paramLabel,
                nominalValue = p.nominalValue,
                tolerancePercent = p.tolerancePercent,
                correlationR = r,
                varianceSharePercent = share,
                elasticityPercentPerPercent = elast
            )
        }.sortedByDescending { abs(it.correlationR) }
    }

    private fun formatCompact(v: Double): String {
        val rounded = (v * 100.0).roundToInt() / 100.0
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
    }

    private fun formatMetric(v: Double, unit: String): String = when (unit) {
        "Hz" -> DomainSimulators.formatEng(v, "Hz")
        "dB" -> "${String.format("%.2f", v)} dB"
        else -> "${String.format("%.3f", v)} $unit".trim()
    }
}
