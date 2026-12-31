package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

object ApfcReactorEngine {

    enum class ApfcLabTab(val label: String) {
        BANK("kVAR & Steps"),
        REACTOR("Detuned Reactor"),
        RESONANCE("Harmonic Check")
    }

    enum class ResonanceRisk(val label: String) {
        SAFE("Safe"),
        CAUTION("Caution"),
        DANGER("Resonance Risk")
    }

    data class BankPreset(
        val label: String,
        val activePowerKw: Double,
        val currentPf: Double,
        val targetPf: Double,
        val voltageV: Double,
        val freqHz: Double,
        val stepCount: Int,
        val isDelta: Boolean = true
    )

    data class ReactorPreset(
        val label: String,
        val bankKvar: Double,
        val sysVoltageV: Double,
        val freqHz: Double,
        val detuningPct: Double
    )

    data class ResonancePreset(
        val label: String,
        val xfmrKva: Double,
        val xfmrZpct: Double,
        val bankKvar: Double,
        val freqHz: Double,
        val detuningPct: Double
    )

    data class BankResult(
        val isValid: Boolean,
        val qcRequiredKvar: Double,
        val kvaBefore: Double,
        val kvaAfter: Double,
        val kvaSaved: Double,
        val currentBeforeA: Double,
        val currentAfterA: Double,
        val currentSavedA: Double,
        val stepCount: Int,
        val stepSizeKvar: Double,
        val installedKvar: Double,
        val achievedPf: Double,
        val capUfPerPhasePerStep: Double,
        val totalBankCurrentA: Double,
        val recommendedMccbA: Double,
        val stepCurrentA: Double,
        val recommendedContactorA: Double,
        val formulaText: String,
        val note: String
    )

    data class ReactorResult(
        val isValid: Boolean,
        val detuningPct: Double,
        val tuningOrder: Double,
        val tuningFreqHz: Double,
        val capVoltageRiseV: Double,
        val recommendedCapRatedV: Double,
        val capNameplateKvar: Double,
        val reactorKvar: Double,
        val reactorReactanceOhm: Double,
        val reactorInductanceMh: Double,
        val bankCurrentA: Double,
        val estLossW: Double,
        val capReactanceStarOhm: Double,
        val nearHarmonicWarning: String?,
        val formulaText: String
    )

    data class ResonancePoint(
        val order: Double,
        val relImpedancePu: Double
    )

    data class ResonanceResult(
        val isValid: Boolean,
        val shortCircuitKva: Double,
        val undetunedOrder: Double,
        val effectiveOrder: Double,
        val effectiveFreqHz: Double,
        val nearestOddHarmonic: Int,
        val distanceToHarmonic: Double,
        val risk: ResonanceRisk,
        val warningText: String,
        val recommendedAction: String,
        val curve: List<ResonancePoint>,
        val formulaText: String
    )

    private val standardStepKvar = listOf(
        2.5, 5.0, 10.0, 12.5, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 75.0, 100.0
    )

    private val standardBreakersA = listOf(
        16.0, 20.0, 25.0, 32.0, 40.0, 50.0, 63.0, 80.0, 100.0, 125.0,
        160.0, 200.0, 250.0, 315.0, 400.0, 500.0, 630.0, 800.0, 1000.0, 1250.0, 1600.0
    )

    private val standardContactorsA = listOf(
        9.0, 12.0, 16.0, 25.0, 32.0, 40.0, 50.0, 65.0, 80.0, 95.0, 115.0, 150.0, 185.0, 225.0
    )

    private val standardCapRatingsV = listOf(440.0, 480.0, 525.0, 690.0, 800.0, 1000.0)
    private val oddHarmonics = listOf(3, 5, 7, 11, 13)

    val bankPresets = listOf(
        BankPreset("100kW 0.72→0.96", 100.0, 0.72, 0.96, 400.0, 50.0, 6),
        BankPreset("250kW 0.68→0.95", 250.0, 0.68, 0.95, 400.0, 50.0, 8),
        BankPreset("500kW 0.75→0.98", 500.0, 0.75, 0.98, 415.0, 50.0, 12),
        BankPreset("75kW 480V 60Hz", 75.0, 0.70, 0.95, 480.0, 60.0, 6)
    )

    val reactorPresets = listOf(
        ReactorPreset("50kVAR 400V 7%", 50.0, 400.0, 50.0, 7.0),
        ReactorPreset("100kVAR 400V 14%", 100.0, 400.0, 50.0, 14.0),
        ReactorPreset("50kVAR 480V 7%", 50.0, 480.0, 60.0, 7.0),
        ReactorPreset("200kVAR 415V 7%", 200.0, 415.0, 50.0, 7.0)
    )

    val resonancePresets = listOf(
        ResonancePreset("1000kVA + 200kVAR", 1000.0, 5.0, 200.0, 50.0, 0.0),
        ResonancePreset("500kVA + 200kVAR (H7)", 500.0, 4.5, 200.0, 50.0, 0.0),
        ResonancePreset("1600kVA + 400 (7%)", 1600.0, 6.0, 400.0, 50.0, 7.0),
        ResonancePreset("630kVA + 100kVAR", 630.0, 4.0, 100.0, 50.0, 0.0)
    )

    fun computeBank(
        activePowerKw: Double,
        currentPf: Double,
        targetPf: Double,
        voltageV: Double,
        freqHz: Double,
        stepCount: Int,
        isDelta: Boolean = true
    ): BankResult {
        if (activePowerKw <= 0.0 || voltageV <= 0.0 || freqHz <= 0.0 || stepCount <= 0 ||
            currentPf <= 0.1 || currentPf > 1.0 || targetPf <= 0.1 || targetPf > 1.0
        ) {
            return BankResult(
                isValid = false,
                qcRequiredKvar = 0.0,
                kvaBefore = 0.0,
                kvaAfter = 0.0,
                kvaSaved = 0.0,
                currentBeforeA = 0.0,
                currentAfterA = 0.0,
                currentSavedA = 0.0,
                stepCount = stepCount.coerceAtLeast(1),
                stepSizeKvar = 0.0,
                installedKvar = 0.0,
                achievedPf = currentPf.coerceIn(0.0, 1.0),
                capUfPerPhasePerStep = 0.0,
                totalBankCurrentA = 0.0,
                recommendedMccbA = 0.0,
                stepCurrentA = 0.0,
                recommendedContactorA = 0.0,
                formulaText = "Qc = P·(tan φ1 − tan φ2)",
                note = "Enter valid power, PF (0.1–1.0), voltage, frequency and step count."
            )
        }

        val pf1 = currentPf.coerceIn(0.1, 0.9999)
        val pf2 = targetPf.coerceIn(0.1, 0.9999)
        val kvaBefore = activePowerKw / pf1
        val kvaAfter = activePowerKw / pf2
        val kvaSaved = max(0.0, kvaBefore - kvaAfter)
        val sqrt3 = sqrt(3.0)
        val currentBefore = (kvaBefore * 1000.0) / (sqrt3 * voltageV)
        val currentAfter = (kvaAfter * 1000.0) / (sqrt3 * voltageV)
        val currentSaved = max(0.0, currentBefore - currentAfter)

        if (pf2 <= pf1) {
            return BankResult(
                isValid = true,
                qcRequiredKvar = 0.0,
                kvaBefore = kvaBefore,
                kvaAfter = kvaBefore,
                kvaSaved = 0.0,
                currentBeforeA = currentBefore,
                currentAfterA = currentBefore,
                currentSavedA = 0.0,
                stepCount = stepCount,
                stepSizeKvar = 0.0,
                installedKvar = 0.0,
                achievedPf = pf1,
                capUfPerPhasePerStep = 0.0,
                totalBankCurrentA = 0.0,
                recommendedMccbA = 0.0,
                stepCurrentA = 0.0,
                recommendedContactorA = 0.0,
                formulaText = "Qc = P·(tan φ1 − tan φ2)",
                note = "Target PF is already met or below current PF — no capacitor bank needed."
            )
        }

        val phi1 = acos(pf1)
        val phi2 = acos(pf2)
        val qcReq = activePowerKw * (tan(phi1) - tan(phi2))
        val rawStep = qcReq / stepCount.toDouble()
        val stepSize = standardStepKvar.firstOrNull { it >= rawStep } ?: (ceil(rawStep / 25.0) * 25.0)
        val installed = stepSize * stepCount

        val qOld = activePowerKw * tan(phi1)
        val qNew = (qOld - installed).coerceAtLeast(0.0)
        val achievedPf = activePowerKw / sqrt(activePowerKw * activePowerKw + qNew * qNew)

        val omega = 2.0 * PI * freqHz
        val cStarUf = (stepSize * 1000.0 * 1_000_000.0) / (omega * voltageV * voltageV)
        val capUfPerPhase = if (isDelta) cStarUf / 3.0 else cStarUf

        val iBank = (installed * 1000.0) / (sqrt3 * voltageV)
        val iStep = (stepSize * 1000.0) / (sqrt3 * voltageV)
        val mccb = nextRating(iBank * 1.5, standardBreakersA, 50.0)
        val contactor = nextRating(iStep * 1.43, standardContactorsA, 25.0)

        val note = if (installed > qOld) {
            "Installed bank slightly exceeds reactive load at full step; APFC controller avoids over-compensation."
        } else {
            "Use capacitor-duty contactors (AC-6b) and allow 60 s discharge time before re-closing."
        }

        return BankResult(
            isValid = true,
            qcRequiredKvar = qcReq,
            kvaBefore = kvaBefore,
            kvaAfter = kvaAfter,
            kvaSaved = kvaSaved,
            currentBeforeA = currentBefore,
            currentAfterA = currentAfter,
            currentSavedA = currentSaved,
            stepCount = stepCount,
            stepSizeKvar = stepSize,
            installedKvar = installed,
            achievedPf = achievedPf,
            capUfPerPhasePerStep = capUfPerPhase,
            totalBankCurrentA = iBank,
            recommendedMccbA = mccb,
            stepCurrentA = iStep,
            recommendedContactorA = contactor,
            formulaText = "Qc = P·(tan φ1 − tan φ2) | CΔ = Qc/(6πf·V²) | MCCB ≥ 1.5·In",
            note = note
        )
    }

    fun computeReactor(
        bankKvar: Double,
        sysVoltageV: Double,
        freqHz: Double,
        detuningPct: Double
    ): ReactorResult {
        if (bankKvar <= 0.0 || sysVoltageV <= 0.0 || freqHz <= 0.0 || detuningPct <= 0.5 || detuningPct >= 30.0) {
            return ReactorResult(
                isValid = false,
                detuningPct = detuningPct,
                tuningOrder = 0.0,
                tuningFreqHz = 0.0,
                capVoltageRiseV = 0.0,
                recommendedCapRatedV = 0.0,
                capNameplateKvar = 0.0,
                reactorKvar = 0.0,
                reactorReactanceOhm = 0.0,
                reactorInductanceMh = 0.0,
                bankCurrentA = 0.0,
                estLossW = 0.0,
                capReactanceStarOhm = 0.0,
                nearHarmonicWarning = null,
                formulaText = "p = XL/XC | fr = f / √p | VC = Vsys / (1 − p)"
            )
        }

        val p = detuningPct / 100.0
        val tuningOrder = 1.0 / sqrt(p)
        val tuningFreq = freqHz * tuningOrder
        val vCapRise = sysVoltageV / (1.0 - p)
        val recommendedCapV = standardCapRatingsV.firstOrNull { it >= vCapRise * 1.02 }
            ?: (ceil(vCapRise / 100.0) * 100.0)

        val xcStar = (sysVoltageV * sysVoltageV) / (bankKvar * 1000.0 * (1.0 - p))
        val xl = p * xcStar
        val inductanceMh = (xl / (2.0 * PI * freqHz)) * 1000.0
        val reactorKvar = bankKvar * p / (1.0 - p)
        val capNameplateKvar = (recommendedCapV * recommendedCapV) / (xcStar * 1000.0)
        val iBank = (bankKvar * 1000.0) / (sqrt(3.0) * sysVoltageV)
        val estLossW = bankKvar * 8.0

        val nearestHarmonic = oddHarmonics.minByOrNull { abs(tuningOrder - it) } ?: 5
        val warning = when {
            abs(tuningOrder - nearestHarmonic) <= 0.35 ->
                "Tuning order ${formatNum(tuningOrder, 2)} is close to H$nearestHarmonic — select 7% (3.78) or 14% (2.67) detuning."
            detuningPct < 6.0 && tuningOrder > 4.0 ->
                "5.67% detuning sits close to the 5th harmonic; use 7% unless background H5 is very low."
            else -> null
        }

        return ReactorResult(
            isValid = true,
            detuningPct = detuningPct,
            tuningOrder = tuningOrder,
            tuningFreqHz = tuningFreq,
            capVoltageRiseV = vCapRise,
            recommendedCapRatedV = recommendedCapV,
            capNameplateKvar = capNameplateKvar,
            reactorKvar = reactorKvar,
            reactorReactanceOhm = xl,
            reactorInductanceMh = inductanceMh,
            bankCurrentA = iBank,
            estLossW = estLossW,
            capReactanceStarOhm = xcStar,
            nearHarmonicWarning = warning,
            formulaText = "fr = f/√p | VC = Vsys/(1−p) | L = p·XC/(2πf)"
        )
    }

    fun computeResonance(
        xfmrKva: Double,
        xfmrZpct: Double,
        bankKvar: Double,
        freqHz: Double,
        detuningPct: Double
    ): ResonanceResult {
        if (xfmrKva <= 0.0 || xfmrZpct <= 0.0 || bankKvar <= 0.0 || freqHz <= 0.0 || detuningPct < 0.0 || detuningPct >= 30.0) {
            return ResonanceResult(
                isValid = false,
                shortCircuitKva = 0.0,
                undetunedOrder = 0.0,
                effectiveOrder = 0.0,
                effectiveFreqHz = 0.0,
                nearestOddHarmonic = 5,
                distanceToHarmonic = 0.0,
                risk = ResonanceRisk.SAFE,
                warningText = "Enter valid transformer kVA, %Z, capacitor kVAR and frequency.",
                recommendedAction = "",
                curve = emptyList(),
                formulaText = "fh = f · √(Ssc / Qc)"
            )
        }

        val sSc = xfmrKva / (xfmrZpct / 100.0)
        val undetunedOrder = sqrt(sSc / bankKvar)
        val p = detuningPct / 100.0
        val effectiveOrder = if (p <= 0.0001) {
            undetunedOrder
        } else {
            sqrt(1.0 / (p + (bankKvar * (1.0 - p) / sSc)))
        }
        val effectiveFreq = effectiveOrder * freqHz
        val nearestOdd = oddHarmonics.minByOrNull { abs(effectiveOrder - it) } ?: 5
        val dist = abs(effectiveOrder - nearestOdd)

        val risk = when {
            dist <= 0.55 && p <= 0.001 -> ResonanceRisk.DANGER
            dist <= 0.35 -> ResonanceRisk.DANGER
            dist <= 0.95 && p <= 0.001 -> ResonanceRisk.CAUTION
            else -> ResonanceRisk.SAFE
        }

        val warningText = when (risk) {
            ResonanceRisk.DANGER ->
                "Parallel resonance at H${formatNum(effectiveOrder, 2)} (${formatNum(effectiveFreq, 0)} Hz) dangerously excites H$nearestOdd."
            ResonanceRisk.CAUTION ->
                "Resonance order H${formatNum(effectiveOrder, 2)} is moderately close to H$nearestOdd; harmonic currents may amplify."
            ResonanceRisk.SAFE ->
                if (p > 0.001) {
                    "Detuned reactor (${formatNum(detuningPct, 1)}%) shifts resonance safely to H${formatNum(effectiveOrder, 2)} (${formatNum(effectiveFreq, 0)} Hz)."
                } else {
                    "Parallel resonance H${formatNum(effectiveOrder, 2)} is well clear of major odd harmonics."
                }
        }

        val recommendedAction = when (risk) {
            ResonanceRisk.DANGER ->
                if (nearestOdd <= 3) "Add a 14% detuned reactor (134 Hz @ 50 Hz) to sit below H3."
                else "Add a 7% detuned reactor (189 Hz @ 50 Hz) with 440 V/480 V rated capacitors."
            ResonanceRisk.CAUTION ->
                "Measure site THD-I; consider 7% detuned reactors for VFD, UPS, or welding loads."
            ResonanceRisk.SAFE ->
                "Continue monitoring THD-V (<5% IEEE 519) as plant load or capacitor steps change."
        }

        // Normalized parallel impedance curve Z(h) for orders 1.0..15.0
        val samples = 120
        val xSys = 1.0 / sSc
        val xC = 1.0 / (bankKvar * (1.0 - p))
        val xL = p * xC
        val rawCurve = (0..samples).map { i ->
            val h = 1.0 + (14.0 * i / samples)
            val rSys = xSys * 0.12 // damp peak realistically
            val rCap = xC * 0.025
            val numRe = rSys
            val numIm = h * xSys
            val denRe = rSys + rCap
            val denIm = h * (xSys + xL) - (xC / h)
            val zMag = sqrt(numRe * numRe + numIm * numIm) / sqrt(denRe * denRe + denIm * denIm).coerceAtLeast(1e-9)
            val zRef = xSys * h
            val rel = (zMag / zRef.coerceAtLeast(1e-9)).coerceIn(0.0, 12.0)
            ResonancePoint(h, rel)
        }
        val maxRel = rawCurve.maxOfOrNull { it.relImpedancePu }?.coerceAtLeast(1.0) ?: 1.0
        val curve = rawCurve.map { ResonancePoint(it.order, it.relImpedancePu / maxRel) }

        val formula = if (p > 0.001) {
            "h_eff = 1/√(p + Qc(1−p)/Ssc) | Ssc = Sxfmr/(%Z/100)"
        } else {
            "Ssc = Sxfmr/(%Z/100) | h_res = √(Ssc / Qc)"
        }

        return ResonanceResult(
            isValid = true,
            shortCircuitKva = sSc,
            undetunedOrder = undetunedOrder,
            effectiveOrder = effectiveOrder,
            effectiveFreqHz = effectiveFreq,
            nearestOddHarmonic = nearestOdd,
            distanceToHarmonic = dist,
            risk = risk,
            warningText = warningText,
            recommendedAction = recommendedAction,
            curve = curve,
            formulaText = formula
        )
    }

    private fun nextRating(required: Double, table: List<Double>, fallbackStep: Double): Double {
        return table.firstOrNull { it >= required } ?: (ceil(required / fallbackStep) * fallbackStep)
    }

    fun formatNum(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return "—"
        val s = String.format(Locale.US, "%.${decimals}f", value)
        return if (decimals > 0) s.trimEnd('0').trimEnd('.') else s
    }
}
