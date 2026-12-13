package com.example.simulation

enum class SimulationMode(val displayName: String, val shortName: String) {
    TRANSIENT("Time-Domain Transient", "Transient"),
    DC_OPERATING_POINT("DC Operating Point", "DC OP"),
    DC_SWEEP("DC Voltage Sweep", "DC Sweep"),
    AC_FREQUENCY("AC Frequency (Bode)", "AC Bode"),
    DIGITAL_LOGIC("Digital Logic Timing", "Digital"),
    POWER_LOAD_FLOW("Load Flow & Short-Circuit", "Load Flow"),
    MONTE_CARLO("Monte Carlo Tolerance Sweep", "Monte Carlo")
}

enum class MonteCarloDistType(val displayName: String, val shortName: String) {
    GAUSSIAN_3SIGMA("Gaussian (3σ = ±Tol)", "Gaussian 3σ"),
    UNIFORM("Uniform (Flat ±Tol)", "Uniform Box")
}

enum class MonteCarloDomain(val displayName: String, val shortName: String) {
    DC_OPERATING_POINT("DC Node Voltage (V)", "DC Node"),
    AC_BODE_CUTOFF("AC Bode Cutoff / Gain", "AC Bode"),
    TRANSIENT_PEAK("Transient Peak (V)", "Transient")
}

data class MonteCarloEnvelopePoint(
    val axisValue: Double,
    val nominalValue: Double,
    val minValue: Double,
    val maxValue: Double
)

data class MonteCarloBin(
    val index: Int,
    val low: Double,
    val high: Double,
    val center: Double,
    val count: Int,
    val withinSpec: Boolean
)

data class MonteCarloSensitivity(
    val componentId: String,
    val refDes: String,
    val paramKey: String,
    val paramLabel: String,
    val nominalValue: Double,
    val tolerancePercent: Double,
    val correlationR: Double,
    val varianceSharePercent: Double,
    val elasticityPercentPerPercent: Double = 0.0
)

data class MonteCarloTrial(
    val trialIndex: Int,
    val metricValue: Double,
    val passed: Boolean,
    val converged: Boolean
)

data class MonteCarloSweepResult(
    val domain: MonteCarloDomain,
    val targetNode: Int,
    val targetNodeLabel: String,
    val metricLabel: String,
    val metricUnit: String,
    val distribution: MonteCarloDistType,
    val totalRuns: Int,
    val convergedRuns: Int,
    val defaultTolerancePct: Double,
    val nominalValue: Double,
    val mean: Double,
    val median: Double,
    val stdDev: Double,
    val minSample: Double,
    val maxSample: Double,
    val p05: Double,
    val p95: Double,
    val lowerSpecLimit: Double,
    val upperSpecLimit: Double,
    val passCount: Int,
    val failCount: Int,
    val yieldPercent: Double,
    val cp: Double,
    val cpk: Double,
    val parameterCount: Int,
    val histogramBins: List<MonteCarloBin>,
    val sensitivities: List<MonteCarloSensitivity>,
    val envelopePoints: List<MonteCarloEnvelopePoint> = emptyList(),
    val envelopeAxisLabel: String = "",
    val envelopeValueLabel: String = "",
    val trials: List<MonteCarloTrial> = emptyList(),
    val note: String = ""
)

data class SimulationConfig(
    val mode: SimulationMode = SimulationMode.TRANSIENT,
    val durationSec: Double = 0.04,       // 40ms default (2 cycles of 50Hz)
    val timeStepSec: Double = 0.0002,     // 200us default (200 steps)
    val dcSweepStartV: Double = 0.0,
    val dcSweepEndV: Double = 15.0,
    val dcSweepSteps: Int = 50,
    val acStartHz: Double = 10.0,
    val acStopHz: Double = 100000.0,
    val acPointsPerDecade: Int = 12,
    val maxNrIterations: Int = 40,
    val convergenceTolV: Double = 1e-4,
    val useRealisticModels: Boolean = true,
    val mcRuns: Int = 100,
    val mcDefaultTolerancePct: Double = 5.0,
    val mcDistribution: MonteCarloDistType = MonteCarloDistType.GAUSSIAN_3SIGMA,
    val mcDomain: MonteCarloDomain = MonteCarloDomain.DC_OPERATING_POINT,
    val mcTargetNode: Int = 0,
    val mcSpecMin: Double? = null,
    val mcSpecMax: Double? = null,
    val mcSeed: Long = 42L,
    val ambientTempC: Double = 25.0
)

enum class ThermalStatus(val label: String) {
    COOL("Cool"),
    WARM("Warm"),
    HOT("Hot"),
    OVERHEAT("Overheat")
}

data class ComponentThermalResult(
    val instanceId: String,
    val refDes: String,
    val categoryLabel: String,
    val rThetaJa: Double,
    val cThermalJPerC: Double,
    val tauSec: Double,
    val ambientTempC: Double,
    val maxTempC: Double,
    val avgPowerW: Double,
    val peakPowerW: Double,
    val transientEndTempC: Double,
    val transientRiseC: Double,
    val steadyStateTempC: Double,
    val steadyStateRiseC: Double,
    val marginToMaxC: Double,
    val status: ThermalStatus,
    val transientTempSeries: List<Pair<Double, Double>> = emptyList(),
    val steadyStateCurvePoints: List<Pair<Double, Double>> = emptyList()
)

data class ThermalReport(
    val ambientTempC: Double,
    val hottestComponentId: String?,
    val hottestRefDes: String,
    val maxSteadyStateTempC: Double,
    val maxTransientTempC: Double,
    val totalThermalPowerW: Double,
    val overheatCount: Int,
    val components: List<ComponentThermalResult>
)

data class ComponentSimTelemetry(
    val instanceId: String,
    val refDes: String,
    val voltageDropV: Double = 0.0,
    val currentA: Double = 0.0,
    val powerWatts: Double = 0.0,
    val isConducting: Boolean = false,
    val isTrippedOrFault: Boolean = false,
    val faultMessage: String? = null,
    val ledBrightness: Float = 0f,
    val motorRpm: Double = 0.0,
    val motorTorqueNm: Double = 0.0,
    val batterySocPercent: Double = 0.0,
    val logicHigh: Boolean? = null,
    val extraMetricLabel: String = "",
    val temperatureC: Double = 25.0,
    val steadyStateTempC: Double = 25.0
)

data class TimeStepSample(
    val timeSec: Double,
    val nodeVoltages: Map<Int, Double>,
    val branchCurrents: Map<String, Double>,
    val componentStates: Map<String, ComponentSimTelemetry>
)

data class AcFrequencyPoint(
    val frequencyHz: Double,
    val nodeMagnitudesDb: Map<Int, Double>,
    val nodePhasesDeg: Map<Int, Double>,
    val nodeVoltagesMag: Map<Int, Double>
)

data class DcSweepPoint(
    val inputVoltage: Double,
    val nodeVoltages: Map<Int, Double>,
    val branchCurrents: Map<String, Double>
)

data class InstrumentReading(
    val instanceId: String,
    val refDes: String,
    val instrumentName: String,
    val primaryValue: String,
    val secondaryValue: String = "",
    val unit: String = ""
)

data class SimulationResult(
    val mode: SimulationMode,
    val converged: Boolean,
    val iterationsUsed: Int,
    val elapsedMs: Long,
    val netlist: CompiledNetlist,
    val nodeVoltages: Map<Int, Double>,
    val branchCurrents: Map<String, Double>,
    val telemetry: Map<String, ComponentSimTelemetry>,
    val timeSeries: List<TimeStepSample> = emptyList(),
    val acPoints: List<AcFrequencyPoint> = emptyList(),
    val dcSweepPoints: List<DcSweepPoint> = emptyList(),
    val instrumentReadings: List<InstrumentReading> = emptyList(),
    val drcIssues: List<DrcIssue> = emptyList(),
    val solverLogs: List<String> = emptyList(),
    val totalInputPowerW: Double = 0.0,
    val totalDissipatedPowerW: Double = 0.0,
    val efficiencyPercent: Double = 0.0,
    val shortCircuitCurrentA: Double = 0.0,
    val monteCarloResult: MonteCarloSweepResult? = null,
    val thermalReport: ThermalReport? = null
)
