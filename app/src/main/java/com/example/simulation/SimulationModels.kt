package com.example.simulation

enum class SimulationMode(val displayName: String, val shortName: String) {
    TRANSIENT("Time-Domain Transient", "Transient"),
    DC_OPERATING_POINT("DC Operating Point", "DC OP"),
    DC_SWEEP("DC Voltage Sweep", "DC Sweep"),
    AC_FREQUENCY("AC Frequency (Bode)", "AC Bode"),
    DIGITAL_LOGIC("Digital Logic Timing", "Digital"),
    POWER_LOAD_FLOW("Load Flow & Short-Circuit", "Load Flow")
}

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
    val useRealisticModels: Boolean = true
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
    val extraMetricLabel: String = ""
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
    val shortCircuitCurrentA: Double = 0.0
)
