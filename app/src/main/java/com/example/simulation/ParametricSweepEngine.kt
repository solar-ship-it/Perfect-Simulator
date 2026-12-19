package com.example.simulation

import com.example.domain.model.CircuitProject
import com.example.domain.model.PlacedComponent
import com.example.domain.registry.ComponentLibraryRegistry
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

enum class SweepScaleSpacing(val label: String) {
    LINEAR("Linear"),
    LOG("Log")
}

data class SweepablePart(
    val instanceId: String,
    val refDes: String,
    val name: String,
    val paramKey: String,
    val paramLabel: String,
    val unit: String,
    val nominalValue: Double,
    val typeTag: String // R, C, L, or Other
)

data class ParametricSweepConfig(
    val componentId: String,
    val paramKey: String,
    val targetNode: Int,
    val startValue: Double,
    val stopValue: Double,
    val steps: Int = 11,
    val spacing: SweepScaleSpacing = SweepScaleSpacing.LINEAR,
    val analysisMode: SimulationMode = SimulationMode.DC_OPERATING_POINT,
    val transientDurationSec: Double = 0.02,
    val transientStepSec: Double = 0.0002
)

data class ParametricSweepPoint(
    val stepIndex: Int,
    val paramValue: Double,
    val nodeVoltageDc: Double,
    val peakV: Double,
    val rmsV: Double,
    val peakToPeakV: Double,
    val componentPowerW: Double,
    val converged: Boolean
)

data class ParametricSweepResult(
    val part: SweepablePart,
    val targetNode: Int,
    val analysisMode: SimulationMode,
    val spacing: SweepScaleSpacing,
    val points: List<ParametricSweepPoint>,
    val convergedCount: Int,
    val minMetricV: Double,
    val maxMetricV: Double,
    val metricLabel: String
)

/**
 * Parametric sweep engine stepping an R, C, or L component value across linear or logarithmic
 * intervals and running real MNA DC Operating Point or Transient simulations at each point.
 */
object ParametricSweepEngine {

    fun listSweepableParts(project: CircuitProject): List<SweepablePart> {
        val parts = mutableListOf<SweepablePart>()
        project.components.forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId) ?: return@forEach
            val (preferredKey, typeTag) = when (comp.typeId) {
                "resistor", "var_resistor", "potentiometer", "thermistor", "ldr" -> "resistance" to "R"
                "capacitor", "var_capacitor", "polarized_capacitor" -> "capacitance" to "C"
                "inductor", "var_inductor" -> "inductance" to "L"
                else -> {
                    val firstNum = spec.parameters.firstOrNull { it.options.isEmpty() } ?: return@forEach
                    firstNum.key to spec.refPrefix.take(2)
                }
            }
            val paramDef = spec.parameters.firstOrNull { it.key == preferredKey && it.options.isEmpty() }
                ?: spec.parameters.firstOrNull { it.options.isEmpty() }
                ?: return@forEach
            val nominal = comp.getParam(paramDef.key, paramDef.defaultValue)
            if (nominal > 0.0 || typeTag in setOf("R", "C", "L")) {
                parts.add(
                    SweepablePart(
                        instanceId = comp.instanceId,
                        refDes = comp.refDes,
                        name = spec.name,
                        paramKey = paramDef.key,
                        paramLabel = paramDef.label,
                        unit = paramDef.unit,
                        nominalValue = nominal,
                        typeTag = typeTag
                    )
                )
            }
        }
        // Prioritize R, C, L first so users immediately see passives to sweep
        return parts.sortedWith(
            compareBy<SweepablePart> {
                when (it.typeTag) {
                    "R" -> 0
                    "C" -> 1
                    "L" -> 2
                    else -> 3
                }
            }.thenBy { it.refDes }
        )
    }

    fun defaultBoundsFor(part: SweepablePart): Pair<Double, Double> {
        val base = part.nominalValue.takeIf { it > 0.0 && it.isFinite() } ?: 1.0
        return (base * 0.2) to (base * 5.0)
    }

    fun runSweep(
        project: CircuitProject,
        config: ParametricSweepConfig
    ): ParametricSweepResult? {
        val part = listSweepableParts(project).firstOrNull {
            it.instanceId == config.componentId && it.paramKey == config.paramKey
        } ?: return null

        val stepCount = config.steps.coerceIn(2, 41)
        val rawStart = config.startValue.takeIf { it.isFinite() } ?: return null
        val rawStop = config.stopValue.takeIf { it.isFinite() } ?: return null
        if (abs(rawStop - rawStart) < 1e-18) return null

        val useLog = config.spacing == SweepScaleSpacing.LOG && rawStart > 0.0 && rawStop > 0.0
        val sweepValues = List(stepCount) { idx ->
            val t = idx.toDouble() / (stepCount - 1).coerceAtLeast(1)
            if (useLog) {
                val lo = log10(rawStart)
                val hi = log10(rawStop)
                10.0.pow(lo + t * (hi - lo))
            } else {
                rawStart + t * (rawStop - rawStart)
            }
        }

        val simMode = if (config.analysisMode == SimulationMode.TRANSIENT) {
            SimulationMode.TRANSIENT
        } else {
            SimulationMode.DC_OPERATING_POINT
        }

        val points = sweepValues.mapIndexed { idx, value ->
            val mutatedComps = project.components.map { c ->
                if (c.instanceId == part.instanceId) {
                    val updatedParams = c.numericParams.toMutableMap().apply { put(part.paramKey, value) }
                    c.copy(numericParams = updatedParams)
                } else c
            }
            val trialProject = project.copy(components = mutatedComps)
            val simCfg = SimulationConfig(
                mode = simMode,
                durationSec = config.transientDurationSec,
                timeStepSec = config.transientStepSec
            )
            val res = CircuitSimulationEngine.simulate(trialProject, simCfg)
            val dcV = res.nodeVoltages[config.targetNode] ?: 0.0
            val pWatts = res.telemetry[part.instanceId]?.powerWatts ?: 0.0

            val (peakV, rmsV, pkPkV) = if (simMode == SimulationMode.TRANSIENT && res.timeSeries.isNotEmpty()) {
                val vals = res.timeSeries.map { it.nodeVoltages[config.targetNode] ?: 0.0 }
                val mx = vals.maxOrNull() ?: 0.0
                val mn = vals.minOrNull() ?: 0.0
                val pk = max(abs(mx), abs(mn))
                val rms = sqrt(vals.sumOf { it * it } / vals.size)
                Triple(pk, rms, mx - mn)
            } else {
                Triple(abs(dcV), abs(dcV), 0.0)
            }

            ParametricSweepPoint(
                stepIndex = idx,
                paramValue = value,
                nodeVoltageDc = dcV,
                peakV = peakV,
                rmsV = rmsV,
                peakToPeakV = pkPkV,
                componentPowerW = pWatts,
                converged = res.converged
            )
        }

        val metricValues = if (simMode == SimulationMode.TRANSIENT) {
            points.map { it.rmsV }
        } else {
            points.map { it.nodeVoltageDc }
        }

        return ParametricSweepResult(
            part = part,
            targetNode = config.targetNode,
            analysisMode = simMode,
            spacing = if (useLog) SweepScaleSpacing.LOG else SweepScaleSpacing.LINEAR,
            points = points,
            convergedCount = points.count { it.converged },
            minMetricV = metricValues.minOrNull() ?: 0.0,
            maxMetricV = metricValues.maxOrNull() ?: 0.0,
            metricLabel = if (simMode == SimulationMode.TRANSIENT) "RMS V" else "DC V"
        )
    }
}
