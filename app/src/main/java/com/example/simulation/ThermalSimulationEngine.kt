package com.example.simulation

import com.example.domain.model.PlacedComponent
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * First-order RC Foster thermal network estimator for resistors, transistors, diodes,
 * inductors/transformers, and ICs during Transient and DC Operating Point simulations.
 */
object ThermalSimulationEngine {

    internal data class ThermalDeviceModel(
        val categoryLabel: String,
        val rThetaJa: Double,     // °C/W junction-to-ambient
        val cThermalJPerC: Double,// J/°C thermal capacitance
        val maxTempC: Double      // Maximum rated junction/body temperature (°C)
    ) {
        val tauSec: Double get() = (rThetaJa * cThermalJPerC).coerceAtLeast(1e-3)
    }

    internal fun thermalModelFor(c: PlacedComponent): ThermalDeviceModel? {
        val defaultModel: ThermalDeviceModel = when (c.typeId) {
            "resistor", "var_resistor", "potentiometer", "thermistor", "ldr" -> {
                val pRated = c.getParam("powerRating", 0.5).coerceAtLeast(0.125)
                val rJa = (105.0 / pRated).coerceIn(1e-4, 220.0)
                val cTh = (0.35 * pRated).coerceIn(0.10, 5000.0)
                val tMax = if (c.typeId == "potentiometer" || c.typeId == "thermistor") 125.0 else 155.0
                ThermalDeviceModel(
                    categoryLabel = "Resistor",
                    rThetaJa = rJa,
                    cThermalJPerC = cTh,
                    maxTempC = tMax
                )
            }
            "bjt_npn", "bjt_pnp" -> ThermalDeviceModel(
                categoryLabel = "BJT Transistor",
                rThetaJa = 120.0,
                cThermalJPerC = 0.08,
                maxTempC = 150.0
            )
            "mosfet_n", "mosfet_p", "igbt" -> ThermalDeviceModel(
                categoryLabel = if (c.typeId == "igbt") "IGBT" else "MOSFET",
                rThetaJa = 62.0,
                cThermalJPerC = 0.18,
                maxTempC = 175.0
            )
            "pn_diode", "schottky_diode", "zener_diode", "tvs_diode", "voltage_reference" -> ThermalDeviceModel(
                categoryLabel = if (c.typeId.contains("zener") || c.typeId.contains("tvs")) "Zener / TVS" else "Diode",
                rThetaJa = 140.0,
                cThermalJPerC = 0.10,
                maxTempC = 150.0
            )
            "led", "photodiode" -> ThermalDeviceModel(
                categoryLabel = "LED / Opto",
                rThetaJa = 220.0,
                cThermalJPerC = 0.06,
                maxTempC = 105.0
            )
            "power_diode", "bridge_rectifier_ic", "rect_1ph_bridge", "rect_3ph_bridge", "controlled_rectifier" -> ThermalDeviceModel(
                categoryLabel = "Power Rectifier",
                rThetaJa = 45.0,
                cThermalJPerC = 0.45,
                maxTempC = 150.0
            )
            "voltage_regulator", "linear_regulator", "adjustable_regulator" -> ThermalDeviceModel(
                categoryLabel = "Linear Regulator IC",
                rThetaJa = 65.0,
                cThermalJPerC = 0.25,
                maxTempC = 125.0
            )
            "opamp", "diff_amp", "instrumentation_amp", "comparator", "voltage_follower", "timer_555" -> ThermalDeviceModel(
                categoryLabel = "Analog / Mixed IC",
                rThetaJa = 135.0,
                cThermalJPerC = 0.12,
                maxTempC = 125.0
            )
            "mppt_controller", "pwm_charge_ctrl" -> ThermalDeviceModel(
                categoryLabel = "Charge Controller",
                rThetaJa = 2.0,
                cThermalJPerC = 25.0,
                maxTempC = 110.0
            )
            "buck_converter", "boost_converter", "buck_boost_conv", "sepic_conv", "cuk_conv",
            "zeta_conv", "flyback_conv", "forward_conv", "push_pull_conv", "half_bridge_conv",
            "full_bridge_conv", "llc_resonant_conv", "dab_conv", "phase_shifted_fb",
            "interleaved_buck", "interleaved_boost", "bidirectional_dcdc", "charge_pump_conv" -> ThermalDeviceModel(
                categoryLabel = "Power Converter IC",
                rThetaJa = 50.0,
                cThermalJPerC = 0.35,
                maxTempC = 125.0
            )
            "inductor", "var_inductor" -> {
                val iRated = c.getParam("currentRating", 5.0).coerceAtLeast(0.5)
                val scale = (5.0 / iRated).coerceIn(0.04, 1.5)
                ThermalDeviceModel(
                    categoryLabel = "Inductor",
                    rThetaJa = 35.0 * scale,
                    cThermalJPerC = (1.20 / scale).coerceIn(0.5, 500.0),
                    maxTempC = 130.0
                )
            }
            "transformer", "xfmr_1ph", "xfmr_3ph" -> {
                val ratedKva = c.getParam("ratedPower", if (c.typeId == "xfmr_3ph") 1000.0 else 500.0)
                val ratedVa = if (ratedKva >= 100.0 && c.typeId == "transformer") ratedKva else ratedKva * 1000.0
                val scale = (250.0 / max(ratedVa, 50.0)).coerceIn(0.00004, 1.0)
                ThermalDeviceModel(
                    categoryLabel = "Transformer",
                    rThetaJa = (35.0 * scale).coerceAtLeast(0.0015),
                    cThermalJPerC = (1.5 / scale).coerceIn(1.5, 250000.0),
                    maxTempC = 130.0
                )
            }
            else -> return null
        }

        val customRJa = c.numericParams["rThetaJa"]?.takeIf { it > 0.1 }
        val customCTh = c.numericParams["cThermal"]?.takeIf { it > 1e-4 }
        val customTMax = c.numericParams["tMaxC"]?.takeIf { it > 30.0 }
        return defaultModel.copy(
            rThetaJa = customRJa ?: defaultModel.rThetaJa,
            cThermalJPerC = customCTh ?: defaultModel.cThermalJPerC,
            maxTempC = customTMax ?: defaultModel.maxTempC
        )
    }

    data class TransientThermalOutcome(
        val updatedSamples: List<TimeStepSample>,
        val updatedTelemetry: Map<String, ComponentSimTelemetry>,
        val report: ThermalReport,
        val thermalIssues: List<DrcIssue>
    )

    /**
     * Integrates Backward-Euler RC thermal state T(t) at every MNA transient sample:
     *   C_th * dT/dt = P(t) - (T - T_amb) / R_thJA
     * and computes projected steady-state temperature T_ss = T_amb + P_avg * R_thJA.
     */
    fun analyzeTransient(
        comps: List<PlacedComponent>,
        samples: List<TimeStepSample>,
        finalTelemetry: Map<String, ComponentSimTelemetry>,
        ambientTempC: Double
    ): TransientThermalOutcome {
        val tAmb = ambientTempC.coerceIn(-40.0, 125.0)
        if (samples.isEmpty()) {
            return analyzeDc(comps, finalTelemetry, tAmb).let { (tel, rep, issues) ->
                TransientThermalOutcome(samples, tel, rep, issues)
            }
        }

        val models = comps.mapNotNull { c -> thermalModelFor(c)?.let { c to it } }
        val modelById = models.associate { it.first.instanceId to it.second }

        val tempState = mutableMapOf<String, Double>()
        val powerSum = mutableMapOf<String, Double>()
        val peakPower = mutableMapOf<String, Double>()
        val tempTraces = mutableMapOf<String, MutableList<Pair<Double, Double>>>()

        models.forEach { (c, _) ->
            tempState[c.instanceId] = tAmb
            powerSum[c.instanceId] = 0.0
            peakPower[c.instanceId] = 0.0
            tempTraces[c.instanceId] = ArrayList(samples.size)
        }

        val updatedSamples = ArrayList<TimeStepSample>(samples.size)
        var prevTime = samples.first().timeSec

        samples.forEachIndexed { idx, sample ->
            val dt = if (idx == 0) 0.0 else (sample.timeSec - prevTime).coerceAtLeast(1e-9)
            prevTime = sample.timeSec

            val updatedStates = sample.componentStates.toMutableMap()
            models.forEach { (c, m) ->
                val id = c.instanceId
                val p = (sample.componentStates[id]?.powerWatts ?: 0.0).coerceAtLeast(0.0)
                powerSum[id] = (powerSum[id] ?: 0.0) + p
                if (p > (peakPower[id] ?: 0.0)) peakPower[id] = p

                val prevT = tempState[id] ?: tAmb
                val nextT = if (idx == 0 || dt <= 0.0) {
                    tAmb + (p * 0.0)
                } else {
                    val alpha = dt / m.tauSec
                    (prevT + (dt / m.cThermalJPerC) * p + alpha * tAmb) / (1.0 + alpha)
                }
                tempState[id] = nextT
                tempTraces[id]?.add(sample.timeSec to nextT)

                val existingTel = updatedStates[id]
                if (existingTel != null) {
                    updatedStates[id] = existingTel.copy(temperatureC = nextT)
                }
            }
            updatedSamples.add(sample.copy(componentStates = updatedStates))
        }

        val nSamples = samples.size.coerceAtLeast(1)
        return buildOutcome(
            comps = comps,
            models = models,
            baseTelemetry = finalTelemetry,
            ambientTempC = tAmb,
            avgPowerProvider = { id -> (powerSum[id] ?: 0.0) / nSamples.toDouble() },
            peakPowerProvider = { id -> peakPower[id] ?: 0.0 },
            transientEndProvider = { id -> tempState[id] ?: tAmb },
            traceProvider = { id -> tempTraces[id] ?: emptyList() },
            updatedSamples = updatedSamples,
            modelById = modelById
        )
    }

    /**
     * Computes steady-state thermal rise T_ss = T_amb + P * R_thJA for DC Operating Point.
     */
    fun analyzeDc(
        comps: List<PlacedComponent>,
        telemetry: Map<String, ComponentSimTelemetry>,
        ambientTempC: Double
    ): Triple<Map<String, ComponentSimTelemetry>, ThermalReport, List<DrcIssue>> {
        val tAmb = ambientTempC.coerceIn(-40.0, 125.0)
        val models = comps.mapNotNull { c -> thermalModelFor(c)?.let { c to it } }
        val modelById = models.associate { it.first.instanceId to it.second }
        val outcome = buildOutcome(
            comps = comps,
            models = models,
            baseTelemetry = telemetry,
            ambientTempC = tAmb,
            avgPowerProvider = { id -> (telemetry[id]?.powerWatts ?: 0.0).coerceAtLeast(0.0) },
            peakPowerProvider = { id -> (telemetry[id]?.powerWatts ?: 0.0).coerceAtLeast(0.0) },
            transientEndProvider = { id ->
                val p = (telemetry[id]?.powerWatts ?: 0.0).coerceAtLeast(0.0)
                val rJa = modelById[id]?.rThetaJa ?: 0.0
                tAmb + p * rJa
            },
            traceProvider = { emptyList() },
            updatedSamples = emptyList(),
            modelById = modelById
        )
        return Triple(outcome.updatedTelemetry, outcome.report, outcome.thermalIssues)
    }

    private fun buildOutcome(
        comps: List<PlacedComponent>,
        models: List<Pair<PlacedComponent, ThermalDeviceModel>>,
        baseTelemetry: Map<String, ComponentSimTelemetry>,
        ambientTempC: Double,
        avgPowerProvider: (String) -> Double,
        peakPowerProvider: (String) -> Double,
        transientEndProvider: (String) -> Double,
        traceProvider: (String) -> List<Pair<Double, Double>>,
        updatedSamples: List<TimeStepSample>,
        modelById: Map<String, ThermalDeviceModel>
    ): TransientThermalOutcome {
        val results = mutableListOf<ComponentThermalResult>()
        val updatedTelemetry = baseTelemetry.toMutableMap()
        val thermalIssues = mutableListOf<DrcIssue>()

        models.forEach { (c, m) ->
            val id = c.instanceId
            val pAvg = avgPowerProvider(id)
            val pPeak = peakPowerProvider(id)
            val tEnd = transientEndProvider(id)
            val tSteady = ambientTempC + pAvg * m.rThetaJa
            val margin = m.maxTempC - tSteady

            val status = when {
                tSteady >= m.maxTempC || tEnd >= m.maxTempC -> ThermalStatus.OVERHEAT
                tSteady >= max(85.0, m.maxTempC - 25.0) -> ThermalStatus.HOT
                tSteady >= 55.0 -> ThermalStatus.WARM
                else -> ThermalStatus.COOL
            }

            // Projected warm-up trajectory from tEnd to steady-state over 5*tauSec (25 pts)
            val horizon = 5.0 * m.tauSec
            val curvePts = (0..24).map { step ->
                val t = horizon * (step / 24.0)
                val tCurve = tSteady + (tEnd - tSteady) * exp(-t / m.tauSec)
                t to tCurve
            }

            val compResult = ComponentThermalResult(
                instanceId = id,
                refDes = c.refDes,
                categoryLabel = m.categoryLabel,
                rThetaJa = m.rThetaJa,
                cThermalJPerC = m.cThermalJPerC,
                tauSec = m.tauSec,
                ambientTempC = ambientTempC,
                maxTempC = m.maxTempC,
                avgPowerW = pAvg,
                peakPowerW = pPeak,
                transientEndTempC = tEnd,
                transientRiseC = tEnd - ambientTempC,
                steadyStateTempC = tSteady,
                steadyStateRiseC = tSteady - ambientTempC,
                marginToMaxC = margin,
                status = status,
                transientTempSeries = traceProvider(id),
                steadyStateCurvePoints = curvePts
            )
            results.add(compResult)

            val prevTel = updatedTelemetry[id]
            if (prevTel != null) {
                updatedTelemetry[id] = prevTel.copy(
                    temperatureC = tEnd,
                    steadyStateTempC = tSteady
                )
            }

            if (status == ThermalStatus.OVERHEAT) {
                thermalIssues.add(
                    DrcIssue(
                        id = "therm_$id",
                        severity = DrcSeverity.WARNING,
                        title = "${c.refDes} Thermal Limit Exceeded",
                        description = "Projected steady-state ${tSteady.roundToInt()}°C > ${m.maxTempC.roundToInt()}°C max (P=${DomainSimulators.formatEng(pAvg, "W")}, θJA=${m.rThetaJa.roundToInt()}°C/W).",
                        resolution = "Add heatsink / reduce θJA, increase power rating, or lower dissipation on ${c.refDes}.",
                        componentId = id,
                        fixActionId = "improve_heatsink:$id",
                        fixLabel = "Lower θJA"
                    )
                )
            }
        }

        // Keep any remaining components' telemetry aligned at ambient
        comps.forEach { c ->
            if (c.instanceId !in modelById) {
                updatedTelemetry[c.instanceId]?.let { tel ->
                    updatedTelemetry[c.instanceId] = tel.copy(
                        temperatureC = ambientTempC,
                        steadyStateTempC = ambientTempC
                    )
                }
            }
        }

        val sorted = results.sortedByDescending { it.steadyStateTempC }
        val hottest = sorted.firstOrNull()
        val report = ThermalReport(
            ambientTempC = ambientTempC,
            hottestComponentId = hottest?.instanceId,
            hottestRefDes = hottest?.refDes ?: "None",
            maxSteadyStateTempC = sorted.maxOfOrNull { it.steadyStateTempC } ?: ambientTempC,
            maxTransientTempC = sorted.maxOfOrNull { it.transientEndTempC } ?: ambientTempC,
            totalThermalPowerW = sorted.sumOf { it.avgPowerW },
            overheatCount = sorted.count { it.status == ThermalStatus.OVERHEAT },
            components = sorted
        )
        return TransientThermalOutcome(updatedSamples, updatedTelemetry, report, thermalIssues)
    }
}
