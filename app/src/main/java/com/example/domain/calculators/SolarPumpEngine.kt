package com.example.domain.calculators

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow

object SolarPumpEngine {

    enum class PumpTab(val label: String) {
        HEAD_FLOW("TDH & Pump"),
        PV_VFD("PV Array & VFD"),
        AFFINITY("Affinity Curve")
    }

    enum class PipeMaterial(val label: String, val hazenC: Double) {
        PVC_HDPE("PVC / HDPE (C=150)", 150.0),
        GI_NEW("GI Steel New (C=120)", 120.0),
        GI_AGED("GI Aged (C=100)", 100.0)
    }

    data class HeadFlowResult(
        val isValid: Boolean,
        val warning: String = "",
        val staticHeadM: Double = 0.0,
        val frictionLossM: Double = 0.0,
        val fittingsLossM: Double = 0.0,
        val totalDynamicHeadM: Double = 0.0,
        val flowM3PerHr: Double = 0.0,
        val flowLpm: Double = 0.0,
        val flowVelocityMs: Double = 0.0,
        val hydraulicPowerKw: Double = 0.0,
        val motorShaftKw: Double = 0.0,
        val motorInputKw: Double = 0.0,
        val recommendedMotorHp: Double = 0.0,
        val recommendedMotorKw: Double = 0.0,
        val recommendedPvKw: Double = 0.0,
        val recommendedCableMm2: Double = 4.0,
        val velocityAdvice: String = ""
    )

    data class PvVfdPumpResult(
        val isValid: Boolean,
        val warning: String = "",
        val recommendedPvKw: Double = 0.0,
        val dcAcOversizeRatio: Double = 0.0,
        val moduleCount: Int = 0,
        val seriesCount: Int = 0,
        val parallelStrings: Int = 0,
        val stringVmpV: Double = 0.0,
        val stringVocColdV: Double = 0.0,
        val vfdRatedKw: Double = 0.0,
        val motorFlaA: Double = 0.0,
        val dailyYieldM3: Double = 0.0,
        val minStartFreqHz: Double = 0.0,
        val advice: String = ""
    )

    data class AffinityPoint(
        val freqHz: Double,
        val flowPct: Double,
        val headPct: Double,
        val powerPct: Double,
        val flowM3Hr: Double,
        val headM: Double,
        val powerKw: Double
    )

    data class AffinityResult(
        val isValid: Boolean,
        val warning: String = "",
        val activeFreqHz: Double = 50.0,
        val flowAtFreqM3Hr: Double = 0.0,
        val headAtFreqM: Double = 0.0,
        val powerAtFreqKw: Double = 0.0,
        val powerSavingPct: Double = 0.0,
        val curve: List<AffinityPoint> = emptyList()
    )

    fun computeHeadFlow(
        dailyVolumeM3: Double,
        effectivePumpHours: Double,
        staticLiftM: Double,
        drawdownM: Double,
        deliveryTankHeightM: Double,
        pipeLengthM: Double,
        pipeInnerDiaMm: Double,
        pipeMaterial: PipeMaterial,
        fittingsPct: Double,
        pumpEffPct: Double,
        motorEffPct: Double,
        pvOversizeFactor: Double = 1.35
    ): HeadFlowResult {
        if (dailyVolumeM3 <= 0 || effectivePumpHours <= 0 || pipeInnerDiaMm <= 5.0 ||
            pipeLengthM < 0 || pumpEffPct <= 10.0 || motorEffPct <= 20.0
        ) {
            return HeadFlowResult(isValid = false, warning = "Enter positive water demand, pump hours, pipe ID > 5 mm, and efficiencies.")
        }

        val qM3Hr = dailyVolumeM3 / effectivePumpHours
        val qM3S = qM3Hr / 3600.0
        val qLpm = qM3Hr * 1000.0 / 60.0
        val dM = pipeInnerDiaMm / 1000.0
        val areaM2 = Math.PI * (dM / 2.0) * (dM / 2.0)
        val velocityMs = qM3S / areaM2

        // Hazen-Williams head loss: hf = 10.67 * L * Q^1.852 / (C^1.852 * D^4.87)
        val hfM = if (pipeLengthM > 0) {
            10.67 * pipeLengthM * qM3S.pow(1.852) / (pipeMaterial.hazenC.pow(1.852) * dM.pow(4.87))
        } else 0.0
        val fittingsM = hfM * (fittingsPct.coerceIn(0.0, 40.0) / 100.0)
        val staticHead = max(0.0, staticLiftM) + max(0.0, drawdownM) + max(0.0, deliveryTankHeightM)
        val tdh = staticHead + hfM + fittingsM

        // Hydraulic power P_hyd (kW) = rho * g * Q * H / 1000
        val pHydKw = (1000.0 * 9.81 * qM3S * tdh) / 1000.0
        val pShaftKw = pHydKw / (pumpEffPct.coerceIn(10.0, 95.0) / 100.0)
        val pInputKw = pShaftKw / (motorEffPct.coerceIn(20.0, 98.0) / 100.0)

        val stdHp = listOf(0.5, 0.75, 1.0, 1.5, 2.0, 3.0, 5.0, 7.5, 10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 75.0, 100.0)
        val requiredHp = pShaftKw / 0.7457
        val recHp = stdHp.firstOrNull { it >= requiredHp * 1.08 } ?: 100.0
        val recMotorKw = recHp * 0.7457
        val recPvKw = pInputKw * pvOversizeFactor.coerceIn(1.1, 1.8)

        val recCable = when {
            recMotorKw <= 2.2 -> 2.5
            recMotorKw <= 5.5 -> 4.0
            recMotorKw <= 11.0 -> 6.0
            recMotorKw <= 18.5 -> 10.0
            recMotorKw <= 30.0 -> 16.0
            else -> 25.0
        }

        val velAdvice = when {
            velocityMs > 2.2 -> "High pipe velocity (${String.format(java.util.Locale.US, "%.2f", velocityMs)} m/s): increase pipe diameter to cut friction loss."
            velocityMs < 0.6 -> "Low pipe velocity: pipe is generously sized with minimal friction loss."
            else -> "Ideal pipe velocity (0.6–2.2 m/s) for reliable low-loss pumping."
        }

        return HeadFlowResult(
            isValid = true,
            staticHeadM = staticHead,
            frictionLossM = hfM,
            fittingsLossM = fittingsM,
            totalDynamicHeadM = tdh,
            flowM3PerHr = qM3Hr,
            flowLpm = qLpm,
            flowVelocityMs = velocityMs,
            hydraulicPowerKw = pHydKw,
            motorShaftKw = pShaftKw,
            motorInputKw = pInputKw,
            recommendedMotorHp = recHp,
            recommendedMotorKw = recMotorKw,
            recommendedPvKw = recPvKw,
            recommendedCableMm2 = recCable,
            velocityAdvice = velAdvice
        )
    }

    fun computePvVfdSizing(
        motorKw: Double,
        motorVoltageV: Double,
        isThreePhase: Boolean,
        panelWp: Double,
        panelVmpV: Double,
        panelVocV: Double,
        dcAcRatio: Double,
        minAmbientC: Double,
        expectedDailyM3: Double
    ): PvVfdPumpResult {
        if (motorKw <= 0 || motorVoltageV <= 0 || panelWp <= 0 || panelVmpV <= 0 || panelVocV <= panelVmpV) {
            return PvVfdPumpResult(isValid = false, warning = "Enter valid motor kW, voltage, and solar module specs.")
        }

        val targetPvKw = motorKw * dcAcRatio.coerceIn(1.1, 1.8)
        val targetVmpDc = if (motorVoltageV >= 350.0) 560.0 else if (motorVoltageV >= 200.0) 320.0 else 72.0
        val ns = max(1, kotlin.math.round(targetVmpDc / panelVmpV).toInt())
        val rawModules = ceil((targetPvKw * 1000.0) / panelWp).toInt().coerceAtLeast(ns)
        val np = max(1, ceil(rawModules.toDouble() / ns).toInt())
        val totalMods = ns * np
        val actualPvKw = (totalMods * panelWp) / 1000.0

        val vocCold = panelVocV * ns * (1.0 - 0.0028 * (minAmbientC - 25.0)).coerceAtLeast(0.85)
        val stdVfd = listOf(0.75, 1.5, 2.2, 3.7, 5.5, 7.5, 11.0, 15.0, 18.5, 22.0, 30.0, 37.0, 45.0, 55.0, 75.0, 90.0)
        val vfdKw = stdVfd.firstOrNull { it >= motorKw * 1.10 } ?: 90.0
        val fla = if (isThreePhase) {
            (motorKw * 1000.0) / (kotlin.math.sqrt(3.0) * motorVoltageV * 0.85 * 0.88)
        } else {
            (motorKw * 1000.0) / (motorVoltageV * 0.88 * 0.82)
        }

        val advice = if (isThreePhase && motorVoltageV >= 350.0 && vocCold > 850.0) {
            "Cold Voc (${String.format(java.util.Locale.US, "%.0f", vocCold)} V) exceeds typical 800–850VDC pump VFD limit — reduce Ns."
        } else {
            "DC bus target ≈ ${targetVmpDc.toInt()} V with MPPT solar pump VFD soft-start and dry-run protection."
        }

        return PvVfdPumpResult(
            isValid = true,
            recommendedPvKw = actualPvKw,
            dcAcOversizeRatio = actualPvKw / motorKw,
            moduleCount = totalMods,
            seriesCount = ns,
            parallelStrings = np,
            stringVmpV = panelVmpV * ns,
            stringVocColdV = vocCold,
            vfdRatedKw = vfdKw,
            motorFlaA = fla,
            dailyYieldM3 = expectedDailyM3,
            minStartFreqHz = 28.0,
            advice = advice
        )
    }

    fun computeAffinityCurve(
        ratedFlowM3Hr: Double,
        ratedHeadM: Double,
        ratedPowerKw: Double,
        ratedFreqHz: Double = 50.0,
        activeFreqHz: Double = 40.0
    ): AffinityResult {
        if (ratedFlowM3Hr <= 0 || ratedHeadM <= 0 || ratedPowerKw <= 0 || ratedFreqHz <= 0) {
            return AffinityResult(isValid = false, warning = "Enter positive rated flow, head, power, and frequency.")
        }

        val pts = (20..60 step 2).map { f ->
            val r = f.toDouble() / ratedFreqHz
            AffinityPoint(
                freqHz = f.toDouble(),
                flowPct = r * 100.0,
                headPct = r * r * 100.0,
                powerPct = r * r * r * 100.0,
                flowM3Hr = ratedFlowM3Hr * r,
                headM = ratedHeadM * r * r,
                powerKw = ratedPowerKw * r * r * r
            )
        }

        val rAct = (activeFreqHz.coerceIn(15.0, ratedFreqHz * 1.15)) / ratedFreqHz
        val qAct = ratedFlowM3Hr * rAct
        val hAct = ratedHeadM * rAct * rAct
        val pAct = ratedPowerKw * rAct * rAct * rAct
        val savingPct = ((1.0 - (pAct / ratedPowerKw)) * 100.0).coerceIn(0.0, 95.0)

        return AffinityResult(
            isValid = true,
            activeFreqHz = activeFreqHz,
            flowAtFreqM3Hr = qAct,
            headAtFreqM = hAct,
            powerAtFreqKw = pAct,
            powerSavingPct = savingPct,
            curve = pts
        )
    }
}
