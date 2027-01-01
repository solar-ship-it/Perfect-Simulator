package com.example.domain.calculators

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

object MpptLabEngine {

    enum class MpptTab(val label: String) {
        STRING_WINDOW("String & Window"),
        IV_PV_CURVE("I-V / P-V & Shade"),
        TRACKING_ALGO("P&O / IncCond"),
        CONTROLLER_SIZING("Charge Ctrl & Buck"),
        CLIPPING_LOSS("DC/AC & Losses")
    }

    enum class MpptAlgorithm(val label: String, val shortLabel: String) {
        PERTURB_OBSERVE("Perturb & Observe (P&O)", "P&O"),
        INCREMENTAL_COND("Incremental Conductance", "IncCond"),
        CONSTANT_VOLTAGE("Constant Voltage (76% Voc)", "CV 76%"),
        GLOBAL_SWEEP("Global Scan + P&O (GMPPT)", "GMPPT")
    }

    data class StringWindowResult(
        val isValid: Boolean,
        val warning: String = "",
        val vocStcV: Double = 0.0,
        val vmpStcV: Double = 0.0,
        val vocColdV: Double = 0.0,
        val vmpHotV: Double = 0.0,
        val vmpColdV: Double = 0.0,
        val iscDesignA: Double = 0.0,
        val impTotalA: Double = 0.0,
        val arrayDcKw: Double = 0.0,
        val dcAcRatio: Double = 0.0,
        val nsMin: Int = 0,
        val nsMax: Int = 0,
        val nsOptimal: Int = 0,
        val npMax: Int = 0,
        val recommendedFuseA: Int = 0,
        val recommendedDcBreakerA: Int = 0,
        val vocStatus: String = "OK",
        val vmpWindowStatus: String = "OK",
        val currentStatus: String = "OK",
        val overallVerdict: String = "PASS",
        val startupOk: Boolean = true,
        val invMpptMinV: Double = 0.0,
        val invMpptMaxV: Double = 0.0,
        val invMaxDcV: Double = 0.0,
        val invStartV: Double = 0.0,
        val invMaxIa: Double = 0.0,
        val recommendedCableMm2: Double = 4.0
    )

    data class IvPvPoint(
        val v: Double,
        val i: Double,
        val p: Double
    )

    data class IvPvCurveResult(
        val isValid: Boolean,
        val warning: String = "",
        val cellTempC: Double = 25.0,
        val vocV: Double = 0.0,
        val iscA: Double = 0.0,
        val gmppV: Double = 0.0,
        val gmppI: Double = 0.0,
        val gmppP: Double = 0.0,
        val localPeakV: Double = 0.0,
        val localPeakP: Double = 0.0,
        val hasMultiplePeaks: Boolean = false,
        val fillFactor: Double = 0.0,
        val unshadedPmaxW: Double = 0.0,
        val shadeMismatchLossPct: Double = 0.0,
        val gmpptRecoveryPct: Double = 0.0,
        val idealCurve: List<IvPvPoint> = emptyList(),
        val shadedCurve: List<IvPvPoint> = emptyList()
    )

    data class TrackingStep(
        val step: Int,
        val vOp: Double,
        val pOp: Double,
        val pTrueMax: Double,
        val irradiance: Double
    )

    data class TrackingSimResult(
        val isValid: Boolean,
        val warning: String = "",
        val algorithm: MpptAlgorithm = MpptAlgorithm.PERTURB_OBSERVE,
        val trackingEfficiencyPct: Double = 0.0,
        val steadyStateRipplePct: Double = 0.0,
        val settleStep: Int = 0,
        val avgHarvestW: Double = 0.0,
        val avgIdealW: Double = 0.0,
        val lostEnergyPct: Double = 0.0,
        val traces: List<TrackingStep> = emptyList(),
        val comparisonSummary: Map<MpptAlgorithm, Double> = emptyMap()
    )

    data class ChargeControllerResult(
        val isValid: Boolean,
        val warning: String = "",
        val arrayPmaxW: Double = 0.0,
        val vmpHotV: Double = 0.0,
        val vocColdV: Double = 0.0,
        val dutyCycle: Double = 0.0,
        val mpptChargeCurrentA: Double = 0.0,
        val pwmChargeCurrentA: Double = 0.0,
        val mpptPowerToBatW: Double = 0.0,
        val pwmPowerToBatW: Double = 0.0,
        val mpptGainPct: Double = 0.0,
        val dailyMpptWh: Double = 0.0,
        val dailyPwmWh: Double = 0.0,
        val inductorUh: Double = 0.0,
        val rippleCurrentA: Double = 0.0,
        val cinUf: Double = 0.0,
        val coutUf: Double = 0.0,
        val switchingLossW: Double = 0.0,
        val conductionLossW: Double = 0.0,
        val estimatedEfficiencyPct: Double = 0.0,
        val recommendedControllerA: Int = 40,
        val recommendedBatteryBreakerA: Int = 50,
        val recommendedPvCableMm2: Double = 6.0,
        val voltageLimitOk: Boolean = true
    )

    data class DiurnalPoint(
        val hour: Double,
        val irradianceWm2: Double,
        val dcAvailableKw: Double,
        val acExportKw: Double,
        val clippedKw: Double
    )

    data class ClippingLossResult(
        val isValid: Boolean,
        val warning: String = "",
        val dcAcRatio: Double = 0.0,
        val effectiveDcKw: Double = 0.0,
        val bifacialGainPct: Double = 0.0,
        val tempDeratingPct: Double = 0.0,
        val otherLossesPct: Double = 0.0,
        val clippingLossPct: Double = 0.0,
        val dailyUnclippedKwh: Double = 0.0,
        val dailyClippedKwh: Double = 0.0,
        val dailyExportKwh: Double = 0.0,
        val annualYieldKwh: Double = 0.0,
        val specificYieldKwhPerKwp: Double = 0.0,
        val performanceRatioPct: Double = 0.0,
        val diurnalCurve: List<DiurnalPoint> = emptyList(),
        val sizingAdvice: String = ""
    )

    fun computeStringWindow(
        modVocV: Double,
        modVmpV: Double,
        modIscA: Double,
        modImpA: Double,
        modPmaxW: Double,
        betaVocPctPerC: Double,
        gammaPmpPctPerC: Double,
        minAmbientC: Double,
        maxCellC: Double,
        seriesCount: Int,
        parallelStrings: Int,
        invStartV: Double,
        invMpptMinV: Double,
        invMpptMaxV: Double,
        invAbsMaxV: Double,
        invMaxIa: Double,
        invAcKw: Double
    ): StringWindowResult {
        if (modVocV <= 0 || modVmpV <= 0 || modVmpV >= modVocV || modIscA <= 0 || modImpA <= 0 ||
            seriesCount < 1 || parallelStrings < 1 || invAbsMaxV <= invMpptMinV || invMpptMaxV <= invMpptMinV ||
            invMaxIa <= 0 || invAcKw <= 0
        ) {
            return StringWindowResult(
                isValid = false,
                warning = "Enter valid PV module ratings (Vmp < Voc), string counts ≥ 1, and inverter limits."
            )
        }

        val beta = -abs(betaVocPctPerC) / 100.0
        val gamma = -abs(gammaPmpPctPerC) / 100.0
        val vmpCoeff = gamma * 0.85 // typical Vmp temp coeff ≈ 85% of Pmp coeff

        val vocColdFactor = (1.0 + beta * (minAmbientC - 25.0)).coerceAtLeast(0.85)
        val vocHotFactor = (1.0 + beta * (maxCellC - 25.0)).coerceAtLeast(0.55)
        val vmpHotFactor = (1.0 + vmpCoeff * (maxCellC - 25.0)).coerceAtLeast(0.55)
        val vmpColdFactor = (1.0 + vmpCoeff * (minAmbientC - 25.0)).coerceAtLeast(0.85)

        val modVocCold = modVocV * vocColdFactor
        val modVmpHot = modVmpV * vmpHotFactor
        val modVmpCold = modVmpV * vmpColdFactor

        val vocStc = modVocV * seriesCount
        val vmpStc = modVmpV * seriesCount
        val vocCold = modVocCold * seriesCount
        val vmpHot = modVmpHot * seriesCount
        val vmpCold = modVmpCold * seriesCount

        val iscTotal = modIscA * parallelStrings
        val iscDesign = iscTotal * 1.25
        val impTotal = modImpA * parallelStrings
        val arrayDcKw = (modPmaxW * seriesCount * parallelStrings) / 1000.0
        val dcAcRatio = arrayDcKw / invAcKw

        val nsMin = ceil(max(invMpptMinV, invStartV) / modVmpHot).toInt().coerceAtLeast(1)
        val nsMax = min(
            kotlin.math.floor(invAbsMaxV / modVocCold).toInt(),
            kotlin.math.floor(invMpptMaxV / modVmpCold).toInt().coerceAtLeast(1)
        ).coerceAtLeast(1)
        val nsOptimal = ((nsMin + nsMax) / 2.0).roundToInt().coerceIn(nsMin, max(nsMin, nsMax))
        val npMax = kotlin.math.floor(invMaxIa / (modIscA * 1.25)).toInt().coerceAtLeast(0)

        val stdFuses = listOf(10, 15, 20, 25, 30, 32, 40, 50, 63, 80, 100, 125)
        val recFuse = stdFuses.firstOrNull { it >= modIscA * 1.56 } ?: 125
        val recBreaker = stdFuses.firstOrNull { it >= iscDesign } ?: 125
        val recCable = when {
            iscDesign <= 18.0 -> 4.0
            iscDesign <= 28.0 -> 6.0
            iscDesign <= 40.0 -> 10.0
            iscDesign <= 55.0 -> 16.0
            else -> 25.0
        }

        val startupOk = vmpStc >= invStartV && vocCold * 0.90 >= invStartV
        val vocStatus = when {
            vocCold > invAbsMaxV -> "FAIL"
            vocCold > invAbsMaxV * 0.95 -> "WARN"
            else -> "OK"
        }
        val vmpWindowStatus = when {
            vmpHot < invMpptMinV || vmpCold > invMpptMaxV -> "WARN"
            !startupOk -> "FAIL"
            else -> "OK"
        }
        val currentStatus = when {
            impTotal > invMaxIa * 1.05 -> "WARN"
            iscDesign > invMaxIa * 1.25 -> "FAIL"
            else -> "OK"
        }
        val overallVerdict = when {
            vocStatus == "FAIL" || currentStatus == "FAIL" || !startupOk -> "FAIL"
            vocStatus == "WARN" || vmpWindowStatus == "WARN" || currentStatus == "WARN" || dcAcRatio > 1.55 -> "WARN"
            else -> "PASS"
        }

        return StringWindowResult(
            isValid = true,
            vocStcV = vocStc,
            vmpStcV = vmpStc,
            vocColdV = vocCold,
            vmpHotV = vmpHot,
            vmpColdV = vmpCold,
            iscDesignA = iscDesign,
            impTotalA = impTotal,
            arrayDcKw = arrayDcKw,
            dcAcRatio = dcAcRatio,
            nsMin = nsMin,
            nsMax = nsMax,
            nsOptimal = nsOptimal,
            npMax = npMax,
            recommendedFuseA = recFuse,
            recommendedDcBreakerA = recBreaker,
            vocStatus = vocStatus,
            vmpWindowStatus = vmpWindowStatus,
            currentStatus = currentStatus,
            overallVerdict = overallVerdict,
            startupOk = startupOk,
            invMpptMinV = invMpptMinV,
            invMpptMaxV = invMpptMaxV,
            invMaxDcV = invAbsMaxV,
            invStartV = invStartV,
            invMaxIa = invMaxIa,
            recommendedCableMm2 = recCable
        )
    }

    /**
     * Generates physically faithful I-V & P-V curves for a solar string including
     * partial shading with bypass diodes producing multiple P-V peaks (LMPP vs GMPP).
     */
    fun computeIvPvCurve(
        vocPerPanelV: Double,
        vmpPerPanelV: Double,
        iscA: Double,
        impA: Double,
        seriesPanels: Int,
        irradianceWm2: Double,
        ambientTempC: Double,
        noctC: Double = 45.0,
        shadedModules: Int = 2,
        shadeIrradianceRatioPct: Double = 35.0,
        bypassDiodesActive: Boolean = true
    ): IvPvCurveResult {
        if (vocPerPanelV <= 0 || vmpPerPanelV <= 0 || vmpPerPanelV >= vocPerPanelV ||
            iscA <= 0 || impA <= 0 || impA >= iscA || seriesPanels < 1 || irradianceWm2 <= 20.0
        ) {
            return IvPvCurveResult(
                isValid = false,
                warning = "Check panel STC parameters (Vmp < Voc, Imp < Isc), series count ≥ 1, and irradiance > 20 W/m²."
            )
        }

        val gFactor = (irradianceWm2 / 1000.0).coerceIn(0.05, 1.35)
        val cellTempC = ambientTempC + ((noctC - 20.0) / 800.0) * irradianceWm2
        val vocT = vocPerPanelV * seriesPanels * (1.0 - 0.0028 * (cellTempC - 25.0)).coerceIn(0.65, 1.25) *
            (1.0 + 0.045 * kotlin.math.ln(gFactor)).coerceIn(0.75, 1.05)
        val vmpT = vmpPerPanelV * seriesPanels * (1.0 - 0.0033 * (cellTempC - 25.0)).coerceIn(0.60, 1.20) *
            (1.0 + 0.03 * kotlin.math.ln(gFactor)).coerceIn(0.75, 1.05)
        val iscFull = iscA * gFactor * (1.0 + 0.0005 * (cellTempC - 25.0)).coerceAtLeast(0.85)
        val impFull = impA * gFactor

        // Exponential single-diode approximation calibrated to pass through (0, Isc), (Vmp, Imp), (Voc, 0)
        val ratio = (1.0 - impFull / iscFull).coerceIn(0.005, 0.35)
        val c2 = ((vmpT / vocT) - 1.0) / kotlin.math.ln(ratio)
        val c1 = ratio * exp(-vmpT / (c2 * vocT))

        fun singleBranchI(v: Double, vocRef: Double, iscRef: Double): Double {
            if (v <= 0.0) return iscRef
            if (v >= vocRef) return 0.0
            val term = c1 * (exp(v / (c2 * vocRef)) - 1.0)
            return (iscRef * (1.0 - term)).coerceIn(0.0, iscRef)
        }

        val effShaded = shadedModules.coerceIn(0, seriesPanels)
        val unshadedCount = seriesPanels - effShaded
        val shadeRatio = (shadeIrradianceRatioPct / 100.0).coerceIn(0.05, 1.0)
        val iscShaded = iscFull * shadeRatio

        val steps = 80
        val idealPoints = mutableListOf<IvPvPoint>()
        val shadedPoints = mutableListOf<IvPvPoint>()

        val vocUnshadedPart = vocT * (unshadedCount.toDouble() / seriesPanels)
        val vocShadedPart = vocT * (effShaded.toDouble() / seriesPanels)
        val vDiodeDrop = 0.65 * effShaded

        for (k in 0..steps) {
            val v = (vocT * k) / steps
            val iIdeal = singleBranchI(v, vocT, iscFull)
            idealPoints += IvPvPoint(v, iIdeal, v * iIdeal)

            val iShaded = when {
                effShaded == 0 || shadeRatio >= 0.99 -> iIdeal
                effShaded == seriesPanels -> singleBranchI(v, vocT, iscShaded)
                bypassDiodesActive -> {
                    // Bypass diode conducts when I > Isc_shaded: active voltage is reduced by shaded modules + bypass drop
                    val vEffHigh = v + vDiodeDrop
                    val iHigh = if (vEffHigh < vocUnshadedPart) {
                        singleBranchI(vEffHigh, vocUnshadedPart, iscFull)
                    } else 0.0
                    // Low-current branch where shaded modules carry current without bypass conduction
                    val iLow = min(
                        singleBranchI(v, vocT, iscShaded),
                        singleBranchI((v - vocShadedPart).coerceAtLeast(0.0), vocUnshadedPart.coerceAtLeast(1.0), iscFull)
                    )
                    max(iHigh, iLow).coerceIn(0.0, iscFull)
                }
                else -> {
                    // Without bypass diodes, shaded modules bottleneck the entire series string
                    singleBranchI(v, vocT, iscShaded)
                }
            }
            shadedPoints += IvPvPoint(v, iShaded, v * iShaded)
        }

        val idealBest = idealPoints.maxByOrNull { it.p } ?: IvPvPoint(0.0, 0.0, 0.0)
        val gmpp = shadedPoints.maxByOrNull { it.p } ?: IvPvPoint(0.0, 0.0, 0.0)

        // Find local maxima on shaded P-V curve
        val localPeaks = mutableListOf<IvPvPoint>()
        for (idx in 2 until shadedPoints.size - 2) {
            val prev = shadedPoints[idx - 1].p
            val cur = shadedPoints[idx].p
            val next = shadedPoints[idx + 1].p
            if (cur >= prev && cur > next && cur > idealBest.p * 0.08) {
                localPeaks += shadedPoints[idx]
            }
        }
        val distinctSecondPeak = localPeaks
            .filter { abs(it.v - gmpp.v) > vocT * 0.12 }
            .maxByOrNull { it.p }

        val fillFactor = if (vocT * iscFull > 0) idealBest.p / (vocT * iscFull) else 0.0
        val mismatchLossPct = if (idealBest.p > 0) ((idealBest.p - gmpp.p) / idealBest.p * 100.0).coerceIn(0.0, 100.0) else 0.0
        val gmpptRecoveryPct = if (distinctSecondPeak != null && distinctSecondPeak.p > 1.0) {
            ((gmpp.p - distinctSecondPeak.p) / distinctSecondPeak.p * 100.0).coerceAtLeast(0.0)
        } else 0.0

        return IvPvCurveResult(
            isValid = true,
            cellTempC = cellTempC,
            vocV = vocT,
            iscA = iscFull,
            gmppV = gmpp.v,
            gmppI = gmpp.i,
            gmppP = gmpp.p,
            localPeakV = distinctSecondPeak?.v ?: gmpp.v,
            localPeakP = distinctSecondPeak?.p ?: gmpp.p,
            hasMultiplePeaks = distinctSecondPeak != null,
            fillFactor = fillFactor,
            unshadedPmaxW = idealBest.p,
            shadeMismatchLossPct = mismatchLossPct,
            gmpptRecoveryPct = gmpptRecoveryPct,
            idealCurve = idealPoints,
            shadedCurve = shadedPoints
        )
    }

    /**
     * Simulates dynamic MPPT algorithm tracking across a 60-step irradiance / shading profile
     * (starts at G1, steps down at step 20 to G2, recovers with partial shading at step 40).
     */
    fun simulateTrackingAlgorithm(
        algorithm: MpptAlgorithm,
        vocPerPanelV: Double,
        vmpPerPanelV: Double,
        iscA: Double,
        impA: Double,
        seriesPanels: Int,
        stepSizeV: Double = 3.5,
        startIrradianceWm2: Double = 950.0,
        cloudDropWm2: Double = 450.0,
        partialShadeActive: Boolean = true
    ): TrackingSimResult {
        if (vocPerPanelV <= 0 || vmpPerPanelV <= 0 || vmpPerPanelV >= vocPerPanelV ||
            iscA <= 0 || seriesPanels < 1 || stepSizeV <= 0.1
        ) {
            return TrackingSimResult(
                isValid = false,
                warning = "Enter valid panel parameters and voltage step size > 0.1 V."
            )
        }

        val totalSteps = 60
        fun curveAt(step: Int): Pair<Double, IvPvCurveResult> {
            val g = when {
                step < 20 -> startIrradianceWm2
                step < 40 -> cloudDropWm2
                else -> startIrradianceWm2 * 0.90
            }
            val shadedMods = if (partialShadeActive && step >= 40) max(1, seriesPanels / 3) else 0
            val c = computeIvPvCurve(
                vocPerPanelV = vocPerPanelV,
                vmpPerPanelV = vmpPerPanelV,
                iscA = iscA,
                impA = impA,
                seriesPanels = seriesPanels,
                irradianceWm2 = g,
                ambientTempC = 28.0,
                shadedModules = shadedMods,
                shadeIrradianceRatioPct = 35.0,
                bypassDiodesActive = true
            )
            return g to c
        }

        fun evalPower(v: Double, curve: IvPvCurveResult): Double {
            if (curve.shadedCurve.isEmpty()) return 0.0
            val vc = v.coerceIn(0.0, curve.vocV)
            val idxF = (vc / curve.vocV) * (curve.shadedCurve.size - 1)
            val i0 = idxF.toInt().coerceIn(0, curve.shadedCurve.size - 1)
            val i1 = (i0 + 1).coerceIn(0, curve.shadedCurve.size - 1)
            val frac = idxF - i0
            return curve.shadedCurve[i0].p * (1.0 - frac) + curve.shadedCurve[i1].p * frac
        }

        fun runAlgo(algo: MpptAlgorithm): List<TrackingStep> {
            val out = mutableListOf<TrackingStep>()
            val (_, c0) = curveAt(0)
            var vOp = c0.vocV * 0.56
            var vPrev = vOp - stepSizeV * 0.5
            var pPrev = evalPower(vPrev, c0)
            var dir = 1.0
            var settle = totalSteps

            for (s in 0 until totalSteps) {
                val (g, curve) = curveAt(s)
                // When partial shading appears at step 40, basic P&O/IncCond start near the higher-V local peak
                if (s == 40 && partialShadeActive && algo != MpptAlgorithm.GLOBAL_SWEEP && algo != MpptAlgorithm.CONSTANT_VOLTAGE) {
                    vOp = max(vOp, curve.localPeakV)
                }
                val pOp = evalPower(vOp, curve)
                out += TrackingStep(s, vOp, pOp, curve.gmppP, g)

                if (settle == totalSteps && s < 20 && abs(pOp - curve.gmppP) <= curve.gmppP * 0.025) {
                    settle = s
                }

                when (algo) {
                    MpptAlgorithm.PERTURB_OBSERVE -> {
                        val dp = pOp - pPrev
                        val dv = vOp - vPrev
                        if (abs(dp) > 1e-3) {
                            dir = if ((dp > 0 && dv >= 0) || (dp < 0 && dv < 0)) 1.0 else -1.0
                        }
                        vPrev = vOp
                        pPrev = pOp
                        vOp = (vOp + dir * stepSizeV).coerceIn(curve.vocV * 0.25, curve.vocV * 0.96)
                    }
                    MpptAlgorithm.INCREMENTAL_COND -> {
                        val dv = vOp - vPrev
                        val iCur = if (vOp > 0.1) pOp / vOp else 0.0
                        val iPrev = if (vPrev > 0.1) pPrev / vPrev else 0.0
                        val di = iCur - iPrev
                        val deadband = max(0.008, iscA * 0.0012)
                        val deltaV = when {
                            abs(dv) < 0.05 -> if (di > 0) stepSizeV * 0.7 else -stepSizeV * 0.7
                            abs(di / dv + iCur / max(vOp, 1.0)) < deadband / max(vOp, 1.0) -> 0.0
                            (di / dv + iCur / max(vOp, 1.0)) > 0 -> stepSizeV * 0.65
                            else -> -stepSizeV * 0.65
                        }
                        vPrev = vOp
                        pPrev = pOp
                        vOp = (vOp + deltaV).coerceIn(curve.vocV * 0.25, curve.vocV * 0.96)
                    }
                    MpptAlgorithm.CONSTANT_VOLTAGE -> {
                        // Fixed 76% of STC Voc without tracking irradiance/temperature or shading shifts
                        val targetV = vocPerPanelV * seriesPanels * 0.76
                        vPrev = vOp
                        pPrev = pOp
                        vOp = (vOp + (targetV - vOp) * 0.45).coerceIn(curve.vocV * 0.25, curve.vocV * 0.96)
                    }
                    MpptAlgorithm.GLOBAL_SWEEP -> {
                        // Triggers fast global scan at startup and shading transition (step 41), then fine P&O
                        if (s == 2 || s == 41 || s == 21) {
                            vPrev = vOp
                            pPrev = pOp
                            vOp = curve.gmppV
                        } else {
                            val dp = pOp - pPrev
                            val dv = vOp - vPrev
                            if (abs(dp) > 1e-3) {
                                dir = if ((dp > 0 && dv >= 0) || (dp < 0 && dv < 0)) 1.0 else -1.0
                            }
                            vPrev = vOp
                            pPrev = pOp
                            vOp = (vOp + dir * (stepSizeV * 0.45)).coerceIn(curve.vocV * 0.25, curve.vocV * 0.96)
                        }
                    }
                }
            }
            return out
        }

        val comp = MpptAlgorithm.entries.associateWith { algo ->
            val t = runAlgo(algo)
            val totP = t.sumOf { it.pOp }
            val totIdeal = t.sumOf { it.pTrueMax }
            if (totIdeal > 0) (totP / totIdeal * 100.0).coerceIn(0.0, 100.0) else 0.0
        }

        val traces = runAlgo(algorithm)
        val avgHarvest = traces.map { it.pOp }.average()
        val avgIdeal = traces.map { it.pTrueMax }.average()
        val effPct = if (avgIdeal > 0) (avgHarvest / avgIdeal * 100.0).coerceIn(0.0, 100.0) else 0.0

        val tail = traces.subList(10, 20)
        val tailAvg = tail.map { it.pOp }.average().coerceAtLeast(1.0)
        val ripplePct = ((tail.maxOf { it.pOp } - tail.minOf { it.pOp }) / tailAvg * 100.0).coerceAtLeast(0.0)

        val settleStep = traces.take(20).firstOrNull { abs(it.pOp - it.pTrueMax) <= it.pTrueMax * 0.03 }?.step ?: 20

        return TrackingSimResult(
            isValid = true,
            algorithm = algorithm,
            trackingEfficiencyPct = effPct,
            steadyStateRipplePct = ripplePct,
            settleStep = settleStep,
            avgHarvestW = avgHarvest,
            avgIdealW = avgIdeal,
            lostEnergyPct = (100.0 - effPct).coerceAtLeast(0.0),
            traces = traces,
            comparisonSummary = comp
        )
    }

    /**
     * Sizes an off-grid/hybrid MPPT charge controller, buck inductor/capacitors,
     * and compares daily harvest vs legacy PWM charge controllers.
     */
    fun computeChargeController(
        arrayPowerW: Double,
        vmpStcV: Double,
        vocStcV: Double,
        batteryNominalV: Double,
        peakSunHours: Double,
        ambientTempC: Double,
        minAmbientC: Double,
        switchingFreqKhz: Double,
        inductorRipplePct: Double,
        controllerMaxVinV: Double
    ): ChargeControllerResult {
        if (arrayPowerW <= 0 || vmpStcV <= batteryNominalV || vocStcV <= vmpStcV ||
            batteryNominalV <= 0 || peakSunHours <= 0 || switchingFreqKhz <= 1.0 || controllerMaxVinV <= 0
        ) {
            return ChargeControllerResult(
                isValid = false,
                warning = "Ensure array Vmp exceeds battery voltage (for buck MPPT) and all inputs are positive."
            )
        }

        val vmpHot = vmpStcV * (1.0 - 0.0033 * (ambientTempC + 25.0 - 25.0)).coerceIn(0.65, 1.15)
        val vocCold = vocStcV * (1.0 - 0.0028 * (minAmbientC - 25.0)).coerceIn(0.9, 1.35)
        val bulkChargeV = when {
            batteryNominalV <= 15.0 -> 14.4
            batteryNominalV <= 28.0 -> 28.8
            else -> 57.6
        }

        val iArray = arrayPowerW / vmpStcV
        val duty = (bulkChargeV / vmpHot).coerceIn(0.10, 0.96)
        val idealIbat = (arrayPowerW / bulkChargeV) * 0.96
        val condLossW = (idealIbat * idealIbat * 0.012).coerceAtMost(arrayPowerW * 0.08)
        val swLossW = (0.00018 * vmpHot * idealIbat * (switchingFreqKhz / 40.0)).coerceAtMost(arrayPowerW * 0.06)
        val etaPct = ((arrayPowerW - condLossW - swLossW) / arrayPowerW * 100.0).coerceIn(85.0, 99.0)

        val mpptOutW = arrayPowerW * (etaPct / 100.0)
        val mpptIbat = mpptOutW / bulkChargeV

        // PWM forces the array down to battery bulk voltage; current remains ≈ Isc/Imp
        val pwmOutW = iArray * bulkChargeV * 0.98
        val pwmIbat = pwmOutW / bulkChargeV
        val gainPct = if (pwmOutW > 0) ((mpptOutW - pwmOutW) / pwmOutW * 100.0).coerceAtLeast(0.0) else 0.0

        val fswHz = switchingFreqKhz * 1000.0
        val rippleI = (mpptIbat * (inductorRipplePct.coerceIn(10.0, 50.0) / 100.0)).coerceAtLeast(0.2)
        val inductorH = ((vmpHot - bulkChargeV) * duty) / (rippleI * fswHz)
        val inductorUh = inductorH * 1e6
        val cinUf = ((mpptIbat * duty * (1.0 - duty)) / (0.015 * vmpHot * fswHz)) * 1e6
        val coutUf = (rippleI / (8.0 * fswHz * 0.01 * bulkChargeV)) * 1e6

        val ctrlRatings = listOf(20, 30, 40, 60, 80, 100, 120, 150, 200)
        val recCtrlA = ctrlRatings.firstOrNull { it >= mpptIbat * 1.15 } ?: 200
        val brkRatings = listOf(20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250)
        val recBreakerA = brkRatings.firstOrNull { it >= mpptIbat * 1.25 } ?: 250
        val pvCable = when {
            iArray * 1.25 <= 18.0 -> 4.0
            iArray * 1.25 <= 28.0 -> 6.0
            iArray * 1.25 <= 40.0 -> 10.0
            iArray * 1.25 <= 55.0 -> 16.0
            else -> 25.0
        }

        return ChargeControllerResult(
            isValid = true,
            arrayPmaxW = arrayPowerW,
            vmpHotV = vmpHot,
            vocColdV = vocCold,
            dutyCycle = duty,
            mpptChargeCurrentA = mpptIbat,
            pwmChargeCurrentA = pwmIbat,
            mpptPowerToBatW = mpptOutW,
            pwmPowerToBatW = pwmOutW,
            mpptGainPct = gainPct,
            dailyMpptWh = mpptOutW * peakSunHours * 0.90,
            dailyPwmWh = pwmOutW * peakSunHours * 0.90,
            inductorUh = inductorUh,
            rippleCurrentA = rippleI,
            cinUf = cinUf.coerceAtLeast(10.0),
            coutUf = coutUf.coerceAtLeast(10.0),
            switchingLossW = swLossW,
            conductionLossW = condLossW,
            estimatedEfficiencyPct = etaPct,
            recommendedControllerA = recCtrlA,
            recommendedBatteryBreakerA = recBreakerA,
            recommendedPvCableMm2 = pvCable,
            voltageLimitOk = vocCold <= controllerMaxVinV
        )
    }

    /**
     * Computes clear-sky diurnal DC/AC inverter clipping loss, bifacial rear-side boost,
     * and full PV-to-Grid loss budget / Performance Ratio.
     */
    fun computeClippingAndLoss(
        arrayDcKw: Double,
        inverterAcKw: Double,
        peakSunHours: Double,
        ambientTempC: Double,
        bifacialGainPct: Double,
        soilingPct: Double,
        mismatchCablePct: Double,
        mpptEffPct: Double,
        inverterEffPct: Double
    ): ClippingLossResult {
        if (arrayDcKw <= 0 || inverterAcKw <= 0 || peakSunHours <= 0 || mpptEffPct <= 50.0 || inverterEffPct <= 50.0) {
            return ClippingLossResult(
                isValid = false,
                warning = "Enter positive array kWp, inverter kWac, PSH, and efficiencies > 50%."
            )
        }

        val dcAcRatio = arrayDcKw / inverterAcKw
        val bifGain = bifacialGainPct.coerceIn(0.0, 25.0)
        val effDcKw = arrayDcKw * (1.0 + bifGain / 100.0)

        val cellTempC = ambientTempC + 22.0
        val tempDeratingPct = ((cellTempC - 25.0) * 0.35).coerceIn(0.0, 22.0)
        val otherLossFactor = (1.0 - soilingPct.coerceIn(0.0, 20.0) / 100.0) *
            (1.0 - mismatchCablePct.coerceIn(0.0, 15.0) / 100.0) *
            (mpptEffPct.coerceIn(70.0, 100.0) / 100.0) *
            (inverterEffPct.coerceIn(70.0, 100.0) / 100.0)

        val netBeforeClipFactor = (1.0 - tempDeratingPct / 100.0) * otherLossFactor
        val dtHr = 0.5
        val rawShapes = (0..24).map { i ->
            val hr = 6.0 + i * dtHr
            val norm = ((hr - 6.0) / 12.0).coerceIn(0.0, 1.0)
            hr to sin(norm * Math.PI).pow(2.0)
        }
        val shapeIntegralHr = rawShapes.sumOf { it.second * dtHr }.coerceAtLeast(1.0)
        val peakIrradianceWm2 = (peakSunHours * 1000.0) / shapeIntegralHr

        val points = mutableListOf<DiurnalPoint>()
        var unclippedKwh = 0.0
        var exportKwh = 0.0
        for ((hr, shape) in rawShapes) {
            val g = peakIrradianceWm2 * shape
            val dcAvail = effDcKw * (g / 1000.0) * netBeforeClipFactor
            val acOut = min(dcAvail, inverterAcKw)
            val clipped = (dcAvail - acOut).coerceAtLeast(0.0)
            points += DiurnalPoint(hr, g, dcAvail, acOut, clipped)
            unclippedKwh += dcAvail * dtHr
            exportKwh += acOut * dtHr
        }

        val clippedKwh = (unclippedKwh - exportKwh).coerceAtLeast(0.0)
        val clipLossPct = if (unclippedKwh > 0) (clippedKwh / unclippedKwh * 100.0) else 0.0
        val annualYieldKwh = exportKwh * 365.0 * 0.90 // realistic cloud/weather annual factor
        val specificYield = annualYieldKwh / arrayDcKw
        val idealAnnualRef = arrayDcKw * peakSunHours * 365.0 * 0.90
        val prPct = if (idealAnnualRef > 0) (annualYieldKwh / idealAnnualRef * 100.0).coerceIn(0.0, 105.0) else 0.0

        val advice = when {
            dcAcRatio < 1.05 -> "Under-sized array: increase DC/AC to 1.15–1.30 to utilize inverter morning/evening capacity."
            clipLossPct < 1.0 -> "Balanced design: negligible clipping loss (${String.format(java.util.Locale.US, "%.1f", clipLossPct)}%) with strong inverter utilization."
            clipLossPct <= 4.0 -> "Sweet-spot oversizing: minor peak clipping maximizes annual kWh/kWp LCOE."
            else -> "High clipping (${String.format(java.util.Locale.US, "%.1f", clipLossPct)}%): consider larger inverter AC frame or splitting East/West MPPTs."
        }

        return ClippingLossResult(
            isValid = true,
            dcAcRatio = dcAcRatio,
            effectiveDcKw = effDcKw,
            bifacialGainPct = bifGain,
            tempDeratingPct = tempDeratingPct,
            otherLossesPct = (1.0 - otherLossFactor) * 100.0,
            clippingLossPct = clipLossPct,
            dailyUnclippedKwh = unclippedKwh,
            dailyClippedKwh = clippedKwh,
            dailyExportKwh = exportKwh,
            annualYieldKwh = annualYieldKwh,
            specificYieldKwhPerKwp = specificYield,
            performanceRatioPct = prPct,
            diurnalCurve = points,
            sizingAdvice = advice
        )
    }
}
