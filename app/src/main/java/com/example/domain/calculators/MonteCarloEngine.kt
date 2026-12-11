package com.example.domain.calculators

import com.example.domain.model.CircuitProject
import com.example.domain.model.PlacedComponent
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

enum class MonteCarloTopology(
    val title: String,
    val metricLabel: String,
    val unit: String,
    val formulaDesc: String
) {
    VOLTAGE_DIVIDER(
        title = "Voltage Divider",
        metricLabel = "Output Voltage Vout",
        unit = "V",
        formulaDesc = "Vout = Vin × R2 / (R1 + R2)"
    ),
    RC_CUTOFF(
        title = "RC Low-Pass Cutoff",
        metricLabel = "Cutoff Frequency fc",
        unit = "Hz",
        formulaDesc = "fc = 1 / (2π × R × C)"
    ),
    RLC_RESONANCE(
        title = "RLC Resonance",
        metricLabel = "Resonant Freq f0",
        unit = "Hz",
        formulaDesc = "f0 = 1 / (2π × √(L × C))"
    ),
    OPAMP_GAIN(
        title = "Non-Inv Op-Amp",
        metricLabel = "Closed-Loop Gain Av",
        unit = "V/V",
        formulaDesc = "Av = 1 + Rf / Rin"
    ),
    WHEATSTONE_BRIDGE(
        title = "Wheatstone Bridge",
        metricLabel = "Bridge Offset Vdiff",
        unit = "mV",
        formulaDesc = "Vdiff = Vex × [R2/(R1+R2) - R4/(R3+R4)]"
    ),
    TIMER_555_ASTABLE(
        title = "555 Astable Timer",
        metricLabel = "Oscillation Freq f",
        unit = "Hz",
        formulaDesc = "f = 1.44 / ((Ra + 2·Rb) × C)"
    ),
    ACTIVE_SCHEMATIC(
        title = "Active Schematic",
        metricLabel = "Peak Node Voltage",
        unit = "V",
        formulaDesc = "MNA DC Operating Point across schematic tolerances"
    )
}

enum class ToleranceDistribution(val label: String, val shortLabel: String) {
    GAUSSIAN_3SIGMA("Gaussian (3σ = ±Tol)", "Gaussian 3σ"),
    UNIFORM("Uniform (Flat ±Tol)", "Uniform Box")
}

data class ToleranceComponentParam(
    val id: String,
    val name: String,
    val nominalValue: Double,
    val displayUnit: String,
    val displayScale: Double, // multiply display by displayScale -> SI base unit
    val tolerancePercent: Double
)

data class HistogramBin(
    val index: Int,
    val low: Double,
    val high: Double,
    val center: Double,
    val count: Int,
    val withinSpec: Boolean
)

data class ComponentSensitivity(
    val paramId: String,
    val name: String,
    val tolerancePercent: Double,
    val correlationR: Double,
    val varianceSharePercent: Double
)

data class MonteCarloResult(
    val topology: MonteCarloTopology,
    val metricLabel: String,
    val unit: String,
    val totalRuns: Int,
    val convergedRuns: Int,
    val nominalValue: Double,
    val mean: Double,
    val median: Double,
    val stdDev: Double,
    val minSample: Double,
    val maxSample: Double,
    val p01: Double,
    val p05: Double,
    val p95: Double,
    val p99: Double,
    val worstCaseMin: Double,
    val worstCaseMax: Double,
    val lowerSpecLimit: Double,
    val upperSpecLimit: Double,
    val passCount: Int,
    val failCount: Int,
    val yieldPercent: Double,
    val cp: Double,
    val cpk: Double,
    val histogramBins: List<HistogramBin>,
    val sensitivities: List<ComponentSensitivity>,
    val samples: List<Double>
)

object MonteCarloEngine {

    fun defaultParams(topology: MonteCarloTopology): List<ToleranceComponentParam> = when (topology) {
        MonteCarloTopology.VOLTAGE_DIVIDER -> listOf(
            ToleranceComponentParam("vin", "Vin Source", 12.0, "V", 1.0, 1.0),
            ToleranceComponentParam("r1", "R1 Upper", 10.0, "kΩ", 1e3, 5.0),
            ToleranceComponentParam("r2", "R2 Lower", 10.0, "kΩ", 1e3, 5.0)
        )
        MonteCarloTopology.RC_CUTOFF -> listOf(
            ToleranceComponentParam("r", "Resistor R", 1.59, "kΩ", 1e3, 1.0),
            ToleranceComponentParam("c", "Capacitor C", 100.0, "nF", 1e-9, 10.0)
        )
        MonteCarloTopology.RLC_RESONANCE -> listOf(
            ToleranceComponentParam("l", "Inductor L", 10.0, "mH", 1e-3, 10.0),
            ToleranceComponentParam("c", "Capacitor C", 100.0, "nF", 1e-9, 5.0),
            ToleranceComponentParam("r", "Series R", 22.0, "Ω", 1.0, 5.0)
        )
        MonteCarloTopology.OPAMP_GAIN -> listOf(
            ToleranceComponentParam("rf", "Feedback Rf", 100.0, "kΩ", 1e3, 1.0),
            ToleranceComponentParam("rin", "Input Rin", 10.0, "kΩ", 1e3, 1.0)
        )
        MonteCarloTopology.WHEATSTONE_BRIDGE -> listOf(
            ToleranceComponentParam("vex", "Excitation Vex", 5.0, "V", 1.0, 0.5),
            ToleranceComponentParam("r1", "Bridge R1", 10.0, "kΩ", 1e3, 1.0),
            ToleranceComponentParam("r2", "Bridge R2", 10.0, "kΩ", 1e3, 1.0),
            ToleranceComponentParam("r3", "Bridge R3", 10.0, "kΩ", 1e3, 1.0),
            ToleranceComponentParam("r4", "Bridge R4", 10.0, "kΩ", 1e3, 1.0)
        )
        MonteCarloTopology.TIMER_555_ASTABLE -> listOf(
            ToleranceComponentParam("ra", "Resistor Ra", 10.0, "kΩ", 1e3, 5.0),
            ToleranceComponentParam("rb", "Resistor Rb", 47.0, "kΩ", 1e3, 5.0),
            ToleranceComponentParam("c", "Timing Cap C", 10.0, "nF", 1e-9, 10.0)
        )
        MonteCarloTopology.ACTIVE_SCHEMATIC -> emptyList()
    }

    fun evaluateFormula(topology: MonteCarloTopology, valuesById: Map<String, Double>): Double {
        return when (topology) {
            MonteCarloTopology.VOLTAGE_DIVIDER -> {
                val vin = valuesById["vin"] ?: 12.0
                val r1 = (valuesById["r1"] ?: 10e3).coerceAtLeast(1e-6)
                val r2 = (valuesById["r2"] ?: 10e3).coerceAtLeast(1e-6)
                vin * (r2 / (r1 + r2))
            }
            MonteCarloTopology.RC_CUTOFF -> {
                val r = (valuesById["r"] ?: 1.59e3).coerceAtLeast(1e-6)
                val c = (valuesById["c"] ?: 100e-9).coerceAtLeast(1e-15)
                1.0 / (2.0 * PI * r * c)
            }
            MonteCarloTopology.RLC_RESONANCE -> {
                val l = (valuesById["l"] ?: 10e-3).coerceAtLeast(1e-12)
                val c = (valuesById["c"] ?: 100e-9).coerceAtLeast(1e-15)
                1.0 / (2.0 * PI * sqrt(l * c))
            }
            MonteCarloTopology.OPAMP_GAIN -> {
                val rf = (valuesById["rf"] ?: 100e3).coerceAtLeast(0.0)
                val rin = (valuesById["rin"] ?: 10e3).coerceAtLeast(1e-6)
                1.0 + (rf / rin)
            }
            MonteCarloTopology.WHEATSTONE_BRIDGE -> {
                val vex = valuesById["vex"] ?: 5.0
                val r1 = (valuesById["r1"] ?: 10e3).coerceAtLeast(1e-6)
                val r2 = (valuesById["r2"] ?: 10e3).coerceAtLeast(1e-6)
                val r3 = (valuesById["r3"] ?: 10e3).coerceAtLeast(1e-6)
                val r4 = (valuesById["r4"] ?: 10e3).coerceAtLeast(1e-6)
                vex * ((r2 / (r1 + r2)) - (r4 / (r3 + r4))) * 1000.0 // mV
            }
            MonteCarloTopology.TIMER_555_ASTABLE -> {
                val ra = (valuesById["ra"] ?: 10e3).coerceAtLeast(1.0)
                val rb = (valuesById["rb"] ?: 47e3).coerceAtLeast(1.0)
                val c = (valuesById["c"] ?: 10e-9).coerceAtLeast(1e-15)
                1.44 / ((ra + 2.0 * rb) * c)
            }
            MonteCarloTopology.ACTIVE_SCHEMATIC -> 0.0
        }
    }

    fun defaultSpecLimits(topology: MonteCarloTopology, nominal: Double): Pair<Double, Double> {
        return if (topology == MonteCarloTopology.WHEATSTONE_BRIDGE && abs(nominal) < 1e-6) {
            -50.0 to 50.0
        } else {
            val band = (abs(nominal) * 0.05).coerceAtLeast(1e-6)
            (nominal - band) to (nominal + band)
        }
    }

    /**
     * Extract tunable electrical parameters from the user's active schematic for real MNA Monte Carlo runs.
     */
    fun extractSchematicParams(
        project: CircuitProject,
        defaultTolPercent: Double = 5.0
    ): List<ToleranceComponentParam> {
        val out = mutableListOf<ToleranceComponentParam>()
        project.components.filter { it.sheetId == "main" }.forEach { comp ->
            when {
                comp.numericParams.containsKey("resistance") -> {
                    val v = comp.numericParams["resistance"] ?: return@forEach
                    if (v > 0.0) {
                        val (scale, unit) = autoResistorUnit(v)
                        out.add(ToleranceComponentParam(comp.instanceId, "${comp.refDes} (R)", v / scale, unit, scale, defaultTolPercent))
                    }
                }
                comp.numericParams.containsKey("capacitance") -> {
                    val v = comp.numericParams["capacitance"] ?: return@forEach
                    if (v > 0.0) {
                        val (scale, unit) = autoCapUnit(v)
                        out.add(ToleranceComponentParam(comp.instanceId, "${comp.refDes} (C)", v / scale, unit, scale, defaultTolPercent * 2.0))
                    }
                }
                comp.numericParams.containsKey("voltage") -> {
                    val v = comp.numericParams["voltage"] ?: return@forEach
                    if (abs(v) > 0.0) {
                        out.add(ToleranceComponentParam(comp.instanceId, "${comp.refDes} (V)", v, "V", 1.0, min(defaultTolPercent, 2.0)))
                    }
                }
                comp.numericParams.containsKey("amplitude") -> {
                    val v = comp.numericParams["amplitude"] ?: return@forEach
                    if (abs(v) > 0.0) {
                        out.add(ToleranceComponentParam(comp.instanceId, "${comp.refDes} (Vac)", v, "V", 1.0, min(defaultTolPercent, 2.0)))
                    }
                }
            }
        }
        return out
    }

    fun runAnalysis(
        topology: MonteCarloTopology,
        params: List<ToleranceComponentParam>,
        runs: Int = 1000,
        distribution: ToleranceDistribution = ToleranceDistribution.GAUSSIAN_3SIGMA,
        lowerSpecLimit: Double? = null,
        upperSpecLimit: Double? = null,
        seed: Long = 42L,
        activeProject: CircuitProject? = null,
        binCount: Int = 20
    ): MonteCarloResult {
        if (topology == MonteCarloTopology.ACTIVE_SCHEMATIC && activeProject != null) {
            return runSchematicAnalysis(
                project = activeProject,
                params = params,
                runs = runs.coerceIn(20, 250),
                distribution = distribution,
                lowerSpecLimit = lowerSpecLimit,
                upperSpecLimit = upperSpecLimit,
                seed = seed,
                binCount = binCount
            )
        }

        val clampedRuns = runs.coerceIn(50, 10000)
        val nominalMap = params.associate { it.id to it.nominalValue * it.displayScale }
        val nominalValue = evaluateFormula(topology, nominalMap)

        val (defaultLsl, defaultUsl) = defaultSpecLimits(topology, nominalValue)
        val lsl = lowerSpecLimit ?: defaultLsl
        val usl = max(upperSpecLimit ?: defaultUsl, lsl + 1e-9)

        // Exact 2^k worst-case corner search (k <= 8)
        val (wcMin, wcMax) = computeWorstCaseCorners(topology, params, nominalValue)

        val rng = Random(seed)
        val samples = DoubleArray(clampedRuns)
        val paramDraws = params.associate { it.id to DoubleArray(clampedRuns) }

        for (i in 0 until clampedRuns) {
            val drawMap = HashMap<String, Double>(params.size)
            for (p in params) {
                val baseVal = p.nominalValue * p.displayScale
                val fracTol = (p.tolerancePercent / 100.0).coerceIn(0.0, 0.9)
                val multiplier = sampleMultiplier(rng, fracTol, distribution)
                val sampledVal = (baseVal * (1.0 + multiplier)).coerceAtLeast(
                    if (baseVal >= 0.0) baseVal * 0.01 else Double.NEGATIVE_INFINITY
                )
                drawMap[p.id] = sampledVal
                paramDraws[p.id]!![i] = sampledVal
            }
            samples[i] = evaluateFormula(topology, drawMap)
        }

        return summarizeSamples(
            topology = topology,
            metricLabel = topology.metricLabel,
            unit = topology.unit,
            nominalValue = nominalValue,
            worstCaseMin = wcMin,
            worstCaseMax = wcMax,
            samples = samples,
            params = params,
            paramDraws = paramDraws,
            lsl = lsl,
            usl = usl,
            binCount = binCount
        )
    }

    private fun runSchematicAnalysis(
        project: CircuitProject,
        params: List<ToleranceComponentParam>,
        runs: Int,
        distribution: ToleranceDistribution,
        lowerSpecLimit: Double?,
        upperSpecLimit: Double?,
        seed: Long,
        binCount: Int
    ): MonteCarloResult {
        val simConfig = SimulationConfig(mode = SimulationMode.DC_OPERATING_POINT)
        val nominalResult = CircuitSimulationEngine.simulate(project, simConfig)
        val targetNode = pickTargetNode(nominalResult.nodeVoltages)
        val nominalVal = if (targetNode > 0) (nominalResult.nodeVoltages[targetNode] ?: 0.0) else 0.0

        val (defaultLsl, defaultUsl) = defaultSpecLimits(MonteCarloTopology.ACTIVE_SCHEMATIC, nominalVal)
        val lsl = lowerSpecLimit ?: defaultLsl
        val usl = max(upperSpecLimit ?: defaultUsl, lsl + 1e-9)

        if (params.isEmpty() || !nominalResult.converged || targetNode <= 0) {
            val fallback = DoubleArray(runs) { nominalVal }
            return summarizeSamples(
                topology = MonteCarloTopology.ACTIVE_SCHEMATIC,
                metricLabel = "Node N$targetNode Voltage",
                unit = "V",
                nominalValue = nominalVal,
                worstCaseMin = nominalVal,
                worstCaseMax = nominalVal,
                samples = fallback,
                params = params,
                paramDraws = params.associate { param ->
                    val base = param.nominalValue * param.displayScale
                    param.id to DoubleArray(runs) { base }
                },
                lsl = lsl,
                usl = usl,
                binCount = binCount
            )
        }

        val rng = Random(seed)
        val paramById = params.associateBy { it.id }
        val paramDrawLists = params.associate { it.id to ArrayList<Double>(runs) }
        val collected = ArrayList<Double>(runs)

        for (i in 0 until runs) {
            val stepDraws = HashMap<String, Double>(params.size)
            val perturbedComps = project.components.map { comp ->
                val p = paramById[comp.instanceId]
                if (p == null) {
                    comp
                } else {
                    val base = p.nominalValue * p.displayScale
                    val fracTol = (p.tolerancePercent / 100.0).coerceIn(0.0, 0.9)
                    val mult = sampleMultiplier(rng, fracTol, distribution)
                    val drawn = (base * (1.0 + mult)).coerceAtLeast(1e-12)
                    stepDraws[p.id] = drawn
                    perturbComponent(comp, drawn)
                }
            }
            val sim = CircuitSimulationEngine.simulate(
                project.copy(components = perturbedComps),
                simConfig
            )
            if (sim.converged) {
                collected.add(sim.nodeVoltages[targetNode] ?: nominalVal)
                stepDraws.forEach { (id, v) -> paramDrawLists[id]?.add(v) }
            }
        }

        val finalSamples = if (collected.isNotEmpty()) collected.toDoubleArray() else DoubleArray(runs) { nominalVal }
        val alignedDraws = if (collected.isNotEmpty()) {
            paramDrawLists.mapValues { (_, list) -> list.toDoubleArray() }
        } else {
            params.associate { param ->
                val base = param.nominalValue * param.displayScale
                param.id to DoubleArray(runs) { base }
            }
        }
        return summarizeSamples(
            topology = MonteCarloTopology.ACTIVE_SCHEMATIC,
            metricLabel = "Node N$targetNode DC Voltage",
            unit = "V",
            nominalValue = nominalVal,
            worstCaseMin = finalSamples.minOrNull() ?: nominalVal,
            worstCaseMax = finalSamples.maxOrNull() ?: nominalVal,
            samples = finalSamples,
            params = params,
            paramDraws = alignedDraws,
            lsl = lsl,
            usl = usl,
            binCount = binCount
        )
    }

    private fun pickTargetNode(nodeVoltages: Map<Int, Double>): Int {
        val nonGround = nodeVoltages.entries.filter { it.key > 0 }
        return nonGround.maxByOrNull { abs(it.value) }?.key ?: 0
    }

    private fun perturbComponent(comp: PlacedComponent, drawnValue: Double): PlacedComponent {
        val newNumeric = comp.numericParams.toMutableMap()
        when {
            newNumeric.containsKey("resistance") -> newNumeric["resistance"] = drawnValue
            newNumeric.containsKey("capacitance") -> newNumeric["capacitance"] = drawnValue
            newNumeric.containsKey("voltage") -> newNumeric["voltage"] = drawnValue
            newNumeric.containsKey("amplitude") -> newNumeric["amplitude"] = drawnValue
        }
        return comp.copy(numericParams = newNumeric)
    }

    private fun computeWorstCaseCorners(
        topology: MonteCarloTopology,
        params: List<ToleranceComponentParam>,
        nominalFallback: Double
    ): Pair<Double, Double> {
        if (params.isEmpty() || params.size > 10) return nominalFallback to nominalFallback
        val cornerCount = 1 shl params.size
        var wcMin = Double.POSITIVE_INFINITY
        var wcMax = Double.NEGATIVE_INFINITY
        val map = HashMap<String, Double>(params.size)
        for (mask in 0 until cornerCount) {
            for (bit in params.indices) {
                val p = params[bit]
                val base = p.nominalValue * p.displayScale
                val tol = (p.tolerancePercent / 100.0).coerceIn(0.0, 0.9)
                val sign = if ((mask and (1 shl bit)) != 0) 1.0 else -1.0
                map[p.id] = (base * (1.0 + sign * tol)).coerceAtLeast(1e-12)
            }
            val y = evaluateFormula(topology, map)
            if (y.isFinite()) {
                wcMin = min(wcMin, y)
                wcMax = max(wcMax, y)
            }
        }
        return if (wcMin.isFinite() && wcMax.isFinite()) wcMin to wcMax else nominalFallback to nominalFallback
    }

    private fun sampleMultiplier(
        rng: Random,
        fracTol: Double,
        distribution: ToleranceDistribution
    ): Double {
        if (fracTol <= 0.0) return 0.0
        return when (distribution) {
            ToleranceDistribution.UNIFORM -> (rng.nextDouble() * 2.0 - 1.0) * fracTol
            ToleranceDistribution.GAUSSIAN_3SIGMA -> {
                // Box-Muller transform: sigma = fracTol / 3.0, truncated cleanly at ±4 sigma
                val u1 = rng.nextDouble().coerceIn(1e-12, 1.0 - 1e-12)
                val u2 = rng.nextDouble()
                val z = sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
                (z * (fracTol / 3.0)).coerceIn(-fracTol * 1.33, fracTol * 1.33)
            }
        }
    }

    private fun summarizeSamples(
        topology: MonteCarloTopology,
        metricLabel: String,
        unit: String,
        nominalValue: Double,
        worstCaseMin: Double,
        worstCaseMax: Double,
        samples: DoubleArray,
        params: List<ToleranceComponentParam>,
        paramDraws: Map<String, DoubleArray>,
        lsl: Double,
        usl: Double,
        binCount: Int
    ): MonteCarloResult {
        val n = samples.size
        val sorted = samples.sortedArray()
        val mean = samples.average()
        var varianceSum = 0.0
        for (v in samples) {
            val d = v - mean
            varianceSum += d * d
        }
        val stdDev = if (n > 1) sqrt(varianceSum / (n - 1)) else 0.0

        val minSample = sorted.first()
        val maxSample = sorted.last()
        val median = percentile(sorted, 0.50)
        val p01 = percentile(sorted, 0.01)
        val p05 = percentile(sorted, 0.05)
        val p95 = percentile(sorted, 0.95)
        val p99 = percentile(sorted, 0.99)

        val passCount = samples.count { it in lsl..usl }
        val failCount = n - passCount
        val yieldPercent = (passCount.toDouble() / n.toDouble()) * 100.0

        val cp = if (stdDev > 1e-12) (usl - lsl) / (6.0 * stdDev) else 99.9
        val cpk = if (stdDev > 1e-12) {
            min((usl - mean) / (3.0 * stdDev), (mean - lsl) / (3.0 * stdDev))
        } else {
            if (mean in lsl..usl) 99.9 else 0.0
        }

        // Build histogram
        val clampedBins = binCount.coerceIn(8, 32)
        val span = (maxSample - minSample)
        val histLow = if (span > 1e-12) minSample else minSample - max(abs(minSample) * 0.02, 1e-3)
        val histHigh = if (span > 1e-12) maxSample else maxSample + max(abs(maxSample) * 0.02, 1e-3)
        val binWidth = ((histHigh - histLow) / clampedBins).coerceAtLeast(1e-12)
        val counts = IntArray(clampedBins)
        for (v in samples) {
            val idx = (((v - histLow) / binWidth).toInt()).coerceIn(0, clampedBins - 1)
            counts[idx]++
        }
        val bins = (0 until clampedBins).map { idx ->
            val lo = histLow + idx * binWidth
            val hi = lo + binWidth
            val center = (lo + hi) * 0.5
            HistogramBin(
                index = idx,
                low = lo,
                high = hi,
                center = center,
                count = counts[idx],
                withinSpec = center in lsl..usl
            )
        }

        // Compute Pearson correlation r & variance share % for sensitivity Pareto
        val rawCorrs = params.map { p ->
            val xs = paramDraws[p.id]
            val r = if (xs != null && xs.size == n) pearsonCorrelation(xs, samples, mean, stdDev) else 0.0
            p to r
        }
        val rSqSum = rawCorrs.sumOf { it.second * it.second }.coerceAtLeast(1e-12)
        val sensitivities = rawCorrs.map { (p, r) ->
            ComponentSensitivity(
                paramId = p.id,
                name = p.name,
                tolerancePercent = p.tolerancePercent,
                correlationR = r,
                varianceSharePercent = ((r * r) / rSqSum) * 100.0
            )
        }.sortedByDescending { it.varianceSharePercent }

        return MonteCarloResult(
            topology = topology,
            metricLabel = metricLabel,
            unit = unit,
            totalRuns = n,
            convergedRuns = n,
            nominalValue = nominalValue,
            mean = mean,
            median = median,
            stdDev = stdDev,
            minSample = minSample,
            maxSample = maxSample,
            p01 = p01,
            p05 = p05,
            p95 = p95,
            p99 = p99,
            worstCaseMin = worstCaseMin,
            worstCaseMax = worstCaseMax,
            lowerSpecLimit = lsl,
            upperSpecLimit = usl,
            passCount = passCount,
            failCount = failCount,
            yieldPercent = yieldPercent,
            cp = cp.coerceIn(-9.99, 99.9),
            cpk = cpk.coerceIn(-9.99, 99.9),
            histogramBins = bins,
            sensitivities = sensitivities,
            samples = samples.toList()
        )
    }

    private fun pearsonCorrelation(
        xs: DoubleArray,
        ys: DoubleArray,
        yMean: Double,
        yStd: Double
    ): Double {
        if (ys.size < 3 || yStd <= 1e-12) return 0.0
        val xMean = xs.average()
        var cov = 0.0
        var xVar = 0.0
        for (i in ys.indices) {
            val dx = xs[i] - xMean
            val dy = ys[i] - yMean
            cov += dx * dy
            xVar += dx * dx
        }
        val denom = sqrt(xVar) * yStd * sqrt((ys.size - 1).toDouble())
        return if (denom > 1e-15) (cov / denom).coerceIn(-1.0, 1.0) else 0.0
    }

    private fun percentile(sorted: DoubleArray, q: Double): Double {
        if (sorted.isEmpty()) return 0.0
        if (sorted.size == 1) return sorted[0]
        val pos = q.coerceIn(0.0, 1.0) * (sorted.size - 1)
        val lo = pos.toInt()
        val hi = min(lo + 1, sorted.size - 1)
        val frac = pos - lo
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac
    }

    fun gaussianPdf(x: Double, mean: Double, stdDev: Double): Double {
        if (stdDev <= 1e-12) return 0.0
        val z = (x - mean) / stdDev
        return (1.0 / (stdDev * sqrt(2.0 * PI))) * exp(-0.5 * z * z)
    }

    fun formatMetric(value: Double, unit: String): String {
        val absV = abs(value)
        return when (unit) {
            "Hz" -> when {
                absV >= 1e6 -> String.format(java.util.Locale.US, "%.3f MHz", value / 1e6)
                absV >= 1e3 -> String.format(java.util.Locale.US, "%.3f kHz", value / 1e3)
                else -> String.format(java.util.Locale.US, "%.2f Hz", value)
            }
            "V", "mV", "V/V" -> when {
                absV >= 100.0 -> String.format(java.util.Locale.US, "%.2f %s", value, unit)
                absV >= 1.0 -> String.format(java.util.Locale.US, "%.3f %s", value, unit)
                else -> String.format(java.util.Locale.US, "%.4f %s", value, unit)
            }
            else -> String.format(java.util.Locale.US, "%.3f %s", value, unit)
        }.trim()
    }

    fun formatInput(value: Double): String {
        val rounded = (value * 10000.0).roundToInt() / 10000.0
        return if (abs(rounded - rounded.toLong()) < 1e-6) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    private fun autoResistorUnit(ohm: Double): Pair<Double, String> = when {
        ohm >= 1e6 -> 1e6 to "MΩ"
        ohm >= 1e3 -> 1e3 to "kΩ"
        else -> 1.0 to "Ω"
    }

    private fun autoCapUnit(f: Double): Pair<Double, String> = when {
        f >= 1e-6 -> 1e-6 to "µF"
        f >= 1e-9 -> 1e-9 to "nF"
        else -> 1e-12 to "pF"
    }
}
