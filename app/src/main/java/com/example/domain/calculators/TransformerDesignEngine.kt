package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class TransformerModelMode(val label: String) {
    IDEAL("Ideal Transformer"),
    COUPLED("Coupled (L1, L2, k)")
}

enum class TransformerPolarity(val label: String, val sign: Double) {
    IN_PHASE("In-Phase (0°)", 1.0),
    INVERTING("Inverting (180°)", -1.0)
}

data class TransformerPreset(
    val id: String,
    val name: String,
    val mode: TransformerModelMode,
    val primaryV: Double,
    val freqHz: Double,
    val primaryTurns: Double,
    val secondaryTurns: Double,
    val primaryInductanceH: Double,
    val secondaryInductanceH: Double,
    val couplingK: Double,
    val primaryDcrOhm: Double,
    val secondaryDcrOhm: Double,
    val sourceZOhm: Double,
    val loadROhm: Double,
    val loadXOhm: Double,
    val coreAreaCm2: Double,
    val polarity: TransformerPolarity = TransformerPolarity.IN_PHASE
)

data class TransformerSweepPoint(
    val freqHz: Double,
    val gainDb: Double,
    val powerTransferPercent: Double,
    val inputZMagOhm: Double
)

data class TransformerDesignResult(
    val mode: TransformerModelMode,
    val polarity: TransformerPolarity,
    val turnsRatioNpOverNs: Double,
    val effectiveTurnsRatio: Double,
    val optimalMatchRatio: Double,
    val mutualInductanceH: Double,
    val leakageL1H: Double,
    val leakageL2H: Double,
    val magnetizingLmH: Double,
    val seriesAidingLH: Double,
    val seriesOpposingLH: Double,
    val reflectedImpedanceRealOhm: Double,
    val reflectedImpedanceImagOhm: Double,
    val reflectedImpedanceMagOhm: Double,
    val inputImpedanceRealOhm: Double,
    val inputImpedanceImagOhm: Double,
    val inputImpedanceMagOhm: Double,
    val reflectionCoeffMag: Double,
    val vswr: Double,
    val returnLossDb: Double,
    val primaryVoltageV: Double,
    val secondaryVoltageV: Double,
    val primaryCurrentA: Double,
    val secondaryCurrentA: Double,
    val secondaryPhaseDeg: Double,
    val inputPowerW: Double,
    val loadPowerW: Double,
    val windingLossW: Double,
    val maxAvailablePowerW: Double,
    val powerTransferPercent: Double,
    val efficiencyPercent: Double,
    val peakFluxDensityT: Double,
    val lowCutoffHz: Double,
    val highCutoffHz: Double,
    val sweepPoints: List<TransformerSweepPoint>
)

private data class Cx(val re: Double, val im: Double) {
    operator fun plus(o: Cx) = Cx(re + o.re, im + o.im)
    operator fun minus(o: Cx) = Cx(re - o.re, im - o.im)
    operator fun times(o: Cx) = Cx(re * o.re - im * o.im, re * o.im + im * o.re)
    operator fun div(o: Cx): Cx {
        val d = (o.re * o.re + o.im * o.im).coerceAtLeast(1e-30)
        return Cx((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
    }
    fun mag(): Double = hypot(re, im)
    fun phaseDeg(): Double = Math.toDegrees(atan2(im, re))
}

object TransformerDesignEngine {

    val presets: List<TransformerPreset> = listOf(
        TransformerPreset(
            id = "audio_match",
            name = "Audio 2.5kΩ→8Ω",
            mode = TransformerModelMode.IDEAL,
            primaryV = 100.0,
            freqHz = 1000.0,
            primaryTurns = 1768.0,
            secondaryTurns = 100.0,
            primaryInductanceH = 1.2,
            secondaryInductanceH = 3.84e-3,
            couplingK = 0.996,
            primaryDcrOhm = 45.0,
            secondaryDcrOhm = 0.25,
            sourceZOhm = 2500.0,
            loadROhm = 8.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 6.5
        ),
        TransformerPreset(
            id = "rf_balun_1_4",
            name = "RF 50Ω↔200Ω Balun",
            mode = TransformerModelMode.COUPLED,
            primaryV = 10.0,
            freqHz = 10_000_000.0,
            primaryTurns = 6.0,
            secondaryTurns = 12.0,
            primaryInductanceH = 2.0e-6,
            secondaryInductanceH = 8.0e-6,
            couplingK = 0.985,
            primaryDcrOhm = 0.08,
            secondaryDcrOhm = 0.16,
            sourceZOhm = 50.0,
            loadROhm = 200.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 0.45
        ),
        TransformerPreset(
            id = "power_230_12",
            name = "230V→12V Mains",
            mode = TransformerModelMode.IDEAL,
            primaryV = 230.0,
            freqHz = 50.0,
            primaryTurns = 920.0,
            secondaryTurns = 48.0,
            primaryInductanceH = 14.0,
            secondaryInductanceH = 0.038,
            couplingK = 0.994,
            primaryDcrOhm = 6.2,
            secondaryDcrOhm = 0.04,
            sourceZOhm = 1.5,
            loadROhm = 4.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 12.0
        ),
        TransformerPreset(
            id = "flyback_smps",
            name = "SMPS 100kHz Coupled",
            mode = TransformerModelMode.COUPLED,
            primaryV = 48.0,
            freqHz = 100_000.0,
            primaryTurns = 24.0,
            secondaryTurns = 6.0,
            primaryInductanceH = 450e-6,
            secondaryInductanceH = 28.125e-6,
            couplingK = 0.975,
            primaryDcrOhm = 0.18,
            secondaryDcrOhm = 0.03,
            sourceZOhm = 0.5,
            loadROhm = 6.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 1.4
        ),
        TransformerPreset(
            id = "line_600_10k",
            name = "Line 600Ω→10kΩ",
            mode = TransformerModelMode.COUPLED,
            primaryV = 1.23,
            freqHz = 1000.0,
            primaryTurns = 100.0,
            secondaryTurns = 408.0,
            primaryInductanceH = 0.65,
            secondaryInductanceH = 10.8,
            couplingK = 0.992,
            primaryDcrOhm = 18.0,
            secondaryDcrOhm = 240.0,
            sourceZOhm = 600.0,
            loadROhm = 10_000.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 1.8
        ),
        TransformerPreset(
            id = "inverter_12_230",
            name = "12V→230V Inverter Step-Up",
            mode = TransformerModelMode.IDEAL,
            primaryV = 12.0,
            freqHz = 50.0,
            primaryTurns = 24.0,
            secondaryTurns = 460.0,
            primaryInductanceH = 0.025,
            secondaryInductanceH = 9.2,
            couplingK = 0.992,
            primaryDcrOhm = 0.04,
            secondaryDcrOhm = 12.0,
            sourceZOhm = 0.2,
            loadROhm = 529.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 16.0
        ),
        TransformerPreset(
            id = "iso_1_1_230v",
            name = "230V 1:1 Safety Isolation",
            mode = TransformerModelMode.COUPLED,
            primaryV = 230.0,
            freqHz = 50.0,
            primaryTurns = 600.0,
            secondaryTurns = 600.0,
            primaryInductanceH = 8.5,
            secondaryInductanceH = 8.5,
            couplingK = 0.995,
            primaryDcrOhm = 4.2,
            secondaryDcrOhm = 4.2,
            sourceZOhm = 2.0,
            loadROhm = 100.0,
            loadXOhm = 0.0,
            coreAreaCm2 = 14.0
        )
    )

    fun analyze(
        mode: TransformerModelMode,
        primaryV: Double,
        freqHz: Double,
        primaryTurns: Double,
        secondaryTurns: Double,
        primaryInductanceH: Double,
        secondaryInductanceH: Double,
        couplingK: Double,
        primaryDcrOhm: Double,
        secondaryDcrOhm: Double,
        sourceZOhm: Double,
        loadROhm: Double,
        loadXOhm: Double,
        coreAreaCm2: Double,
        polarity: TransformerPolarity = TransformerPolarity.IN_PHASE
    ): TransformerDesignResult {
        val vpSrc = primaryV.coerceIn(0.01, 1_000_000.0)
        val f = freqHz.coerceIn(0.1, 1e9)
        val np = primaryTurns.coerceIn(0.1, 1_000_000.0)
        val ns = secondaryTurns.coerceIn(0.1, 1_000_000.0)
        val nTurns = np / ns

        val l1 = primaryInductanceH.coerceIn(1e-9, 1000.0)
        val l2 = secondaryInductanceH.coerceIn(1e-9, 1000.0)
        val k = couplingK.coerceIn(0.01, 0.999999)
        val rw1 = primaryDcrOhm.coerceIn(0.0, 1e6)
        val rw2 = secondaryDcrOhm.coerceIn(0.0, 1e6)
        val rs = sourceZOhm.coerceIn(0.0, 1e6)
        val rl = loadROhm.coerceIn(1e-4, 1e7)
        val xl = loadXOhm.coerceIn(-1e7, 1e7)
        val acM2 = (coreAreaCm2.coerceIn(0.01, 10000.0)) * 1e-4

        val nEff = if (mode == TransformerModelMode.IDEAL) nTurns else sqrt(l1 / l2)
        val zLoadMag = hypot(rl, xl)
        val optimalMatchRatio = sqrt(max(rs, 1e-4) / max(zLoadMag, 1e-4))

        val m = k * sqrt(l1 * l2)
        val lAid = l1 + l2 + 2.0 * m
        val lOpp = (l1 + l2 - 2.0 * m).coerceAtLeast(0.0)
        val lLeak1 = (1.0 - k) * l1
        val lLeak2 = (1.0 - k) * l2
        val lMag = k * l1

        val maxAvailP = if (rs > 1e-6) (vpSrc * vpSrc) / (4.0 * rs) else 0.0

        return if (mode == TransformerModelMode.IDEAL) {
            val zRefRe = nTurns * nTurns * rl
            val zRefIm = nTurns * nTurns * xl
            val zRef = Cx(zRefRe, zRefIm)
            val zRefMag = zRef.mag()
            val zIn = Cx(zRefRe, zRefIm)
            val zTotal = Cx(rs + zRefRe, zRefIm)

            val i1Cx = Cx(vpSrc, 0.0) / zTotal
            val i1Mag = i1Cx.mag()
            val vPrimTerm = i1Cx * zIn
            val vPrimMag = vPrimTerm.mag()

            val vsCx = Cx((vPrimTerm.re / nTurns) * polarity.sign, (vPrimTerm.im / nTurns) * polarity.sign)
            val vsMag = vsCx.mag()
            val i2Cx = vsCx / Cx(rl, xl)
            val i2Mag = i2Cx.mag()

            val pLoad = i2Mag * i2Mag * rl
            val pIn = vPrimTerm.re * i1Cx.re + vPrimTerm.im * i1Cx.im

            val gamma = if (rs > 1e-9) ((zIn - Cx(rs, 0.0)) / (zIn + Cx(rs, 0.0))).mag().coerceIn(0.0, 0.99999) else 0.0
            val vswr = (1.0 + gamma) / (1.0 - gamma).coerceAtLeast(1e-6)
            val rlDb = if (gamma > 1e-9) -20.0 * log10(gamma) else 60.0
            val transferPct = if (maxAvailP > 1e-12) (pLoad / maxAvailP) * 100.0 else 100.0

            val bPeak = vPrimMag / (4.44 * f * np * acM2)

            // Flat ideal frequency response curve
            val sweep = generateSweepPoints(
                mode = mode,
                centerFreqHz = f,
                vpSrc = vpSrc,
                nTurns = nTurns,
                l1 = l1,
                l2 = l2,
                m = m,
                rw1 = rw1,
                rw2 = rw2,
                rs = rs,
                rl = rl,
                xl = xl,
                polaritySign = polarity.sign,
                maxAvailP = maxAvailP
            )

            TransformerDesignResult(
                mode = mode,
                polarity = polarity,
                turnsRatioNpOverNs = nTurns,
                effectiveTurnsRatio = nTurns,
                optimalMatchRatio = optimalMatchRatio,
                mutualInductanceH = m,
                leakageL1H = 0.0,
                leakageL2H = 0.0,
                magnetizingLmH = Double.POSITIVE_INFINITY,
                seriesAidingLH = lAid,
                seriesOpposingLH = lOpp,
                reflectedImpedanceRealOhm = zRef.re,
                reflectedImpedanceImagOhm = zRef.im,
                reflectedImpedanceMagOhm = zRefMag,
                inputImpedanceRealOhm = zIn.re,
                inputImpedanceImagOhm = zIn.im,
                inputImpedanceMagOhm = zIn.mag(),
                reflectionCoeffMag = gamma,
                vswr = vswr,
                returnLossDb = rlDb,
                primaryVoltageV = vPrimMag,
                secondaryVoltageV = vsMag,
                primaryCurrentA = i1Mag,
                secondaryCurrentA = i2Mag,
                secondaryPhaseDeg = vsCx.phaseDeg(),
                inputPowerW = pIn,
                loadPowerW = pLoad,
                windingLossW = 0.0,
                maxAvailablePowerW = maxAvailP,
                powerTransferPercent = transferPct.coerceIn(0.0, 100.0),
                efficiencyPercent = if (pIn > 1e-12) ((pLoad / pIn) * 100.0).coerceIn(0.0, 100.0) else 100.0,
                peakFluxDensityT = bPeak,
                lowCutoffHz = 0.0,
                highCutoffHz = Double.POSITIVE_INFINITY,
                sweepPoints = sweep
            )
        } else {
            val omega = 2.0 * PI * f
            val z22 = Cx(rl + rw2, omega * l2 + xl)
            // Reflected impedance from secondary into primary: (omega * M)^2 / Z22
            val wM2 = (omega * m) * (omega * m)
            val zRef = Cx(wM2, 0.0) / z22
            val zIn = Cx(rw1, omega * l1) + zRef
            val zTotal = Cx(rs, 0.0) + zIn

            val i1Cx = Cx(vpSrc, 0.0) / zTotal
            val i1Mag = i1Cx.mag()
            val vPrimTerm = i1Cx * zIn
            val vPrimMag = vPrimTerm.mag()

            // Secondary induced voltage = -j * omega * M * polaritySign * I1; current flows into load Z22
            val e2 = Cx(0.0, -omega * m * polarity.sign) * i1Cx
            val i2Cx = e2 / z22
            val i2Mag = i2Cx.mag()
            val vLoadCx = i2Cx * Cx(rl, xl)
            val vLoadMag = vLoadCx.mag()

            val pLoad = i2Mag * i2Mag * rl
            val pWinding = i1Mag * i1Mag * rw1 + i2Mag * i2Mag * rw2
            val pIn = vPrimTerm.re * i1Cx.re + vPrimTerm.im * i1Cx.im

            val gamma = if (rs > 1e-9) ((zIn - Cx(rs, 0.0)) / (zIn + Cx(rs, 0.0))).mag().coerceIn(0.0, 0.99999) else 0.0
            val vswr = (1.0 + gamma) / (1.0 - gamma).coerceAtLeast(1e-6)
            val rlDb = if (gamma > 1e-9) -20.0 * log10(gamma) else 60.0
            val transferPct = if (maxAvailP > 1e-12) (pLoad / maxAvailP) * 100.0 else (if (pIn > 1e-12) (pLoad / pIn) * 100.0 else 0.0)
            val effPct = if (pIn > 1e-12) ((pLoad / pIn) * 100.0).coerceIn(0.0, 100.0) else 0.0

            val bPeak = vPrimMag / (4.44 * f * np * acM2)

            // Coupled transformer magnetizing low-cutoff & leakage high-cutoff approximations
            val rParallel = if (rs > 1e-3) {
                val rRef = nEff * nEff * (rl + rw2)
                val rPri = rs + rw1
                (rPri * rRef) / (rPri + rRef).coerceAtLeast(1e-6)
            } else {
                rw1 + nEff * nEff * (rl + rw2)
            }
            val fLow = rParallel / (2.0 * PI * lMag.coerceAtLeast(1e-12))
            val lLeakTotal = (lLeak1 + nEff * nEff * lLeak2).coerceAtLeast(1e-12)
            val rSeriesHigh = rs + rw1 + nEff * nEff * (rl + rw2)
            val fHigh = rSeriesHigh / (2.0 * PI * lLeakTotal)

            val sweep = generateSweepPoints(
                mode = mode,
                centerFreqHz = f,
                vpSrc = vpSrc,
                nTurns = nEff,
                l1 = l1,
                l2 = l2,
                m = m,
                rw1 = rw1,
                rw2 = rw2,
                rs = rs,
                rl = rl,
                xl = xl,
                polaritySign = polarity.sign,
                maxAvailP = maxAvailP
            )

            TransformerDesignResult(
                mode = mode,
                polarity = polarity,
                turnsRatioNpOverNs = nTurns,
                effectiveTurnsRatio = nEff,
                optimalMatchRatio = optimalMatchRatio,
                mutualInductanceH = m,
                leakageL1H = lLeak1,
                leakageL2H = lLeak2,
                magnetizingLmH = lMag,
                seriesAidingLH = lAid,
                seriesOpposingLH = lOpp,
                reflectedImpedanceRealOhm = zRef.re,
                reflectedImpedanceImagOhm = zRef.im,
                reflectedImpedanceMagOhm = zRef.mag(),
                inputImpedanceRealOhm = zIn.re,
                inputImpedanceImagOhm = zIn.im,
                inputImpedanceMagOhm = zIn.mag(),
                reflectionCoeffMag = gamma,
                vswr = vswr,
                returnLossDb = rlDb,
                primaryVoltageV = vPrimMag,
                secondaryVoltageV = vLoadMag,
                primaryCurrentA = i1Mag,
                secondaryCurrentA = i2Mag,
                secondaryPhaseDeg = vLoadCx.phaseDeg(),
                inputPowerW = pIn,
                loadPowerW = pLoad,
                windingLossW = pWinding,
                maxAvailablePowerW = maxAvailP,
                powerTransferPercent = transferPct.coerceIn(0.0, 100.0),
                efficiencyPercent = effPct,
                peakFluxDensityT = bPeak,
                lowCutoffHz = fLow,
                highCutoffHz = fHigh,
                sweepPoints = sweep
            )
        }
    }

    private fun generateSweepPoints(
        mode: TransformerModelMode,
        centerFreqHz: Double,
        vpSrc: Double,
        nTurns: Double,
        l1: Double,
        l2: Double,
        m: Double,
        rw1: Double,
        rw2: Double,
        rs: Double,
        rl: Double,
        xl: Double,
        polaritySign: Double,
        maxAvailP: Double
    ): List<TransformerSweepPoint> {
        val fMin = (centerFreqHz / 50.0).coerceAtLeast(0.1)
        val fMax = (centerFreqHz * 50.0).coerceAtMost(1e9)
        val logMin = log10(fMin)
        val logMax = log10(fMax)
        val count = 33
        return (0 until count).map { idx ->
            val frac = idx.toDouble() / (count - 1)
            val freq = 10.0.pow(logMin + frac * (logMax - logMin))
            if (mode == TransformerModelMode.IDEAL) {
                val zIn = Cx(nTurns * nTurns * rl, nTurns * nTurns * xl)
                val i1 = Cx(vpSrc, 0.0) / Cx(rs + zIn.re, zIn.im)
                val vTerm = i1 * zIn
                val vs = Cx(vTerm.re / nTurns, vTerm.im / nTurns)
                val i2 = vs / Cx(rl, xl)
                val pLoad = i2.mag() * i2.mag() * rl
                val gainDb = 20.0 * log10((vs.mag() / vpSrc).coerceAtLeast(1e-6))
                val pwrPct = if (maxAvailP > 1e-12) ((pLoad / maxAvailP) * 100.0).coerceIn(0.0, 100.0) else 100.0
                TransformerSweepPoint(freq, gainDb, pwrPct, zIn.mag())
            } else {
                val w = 2.0 * PI * freq
                val z22 = Cx(rl + rw2, w * l2 + xl)
                val zRef = Cx((w * m) * (w * m), 0.0) / z22
                val zIn = Cx(rw1, w * l1) + zRef
                val i1 = Cx(vpSrc, 0.0) / (Cx(rs, 0.0) + zIn)
                val e2 = Cx(0.0, -w * m * polaritySign) * i1
                val i2 = e2 / z22
                val vLoad = i2 * Cx(rl, xl)
                val pLoad = i2.mag() * i2.mag() * rl
                val gainDb = 20.0 * log10((vLoad.mag() / vpSrc).coerceAtLeast(1e-6))
                val pwrPct = if (maxAvailP > 1e-12) ((pLoad / maxAvailP) * 100.0).coerceIn(0.0, 100.0) else 0.0
                TransformerSweepPoint(freq, gainDb, pwrPct, zIn.mag())
            }
        }
    }

    fun formatEng(value: Double, unit: String): String {
        if (!value.isFinite()) return if (unit == "Hz") "∞ Hz" else "∞"
        val absV = abs(value)
        return when {
            absV == 0.0 -> "0 $unit".trim()
            absV >= 1e6 -> String.format(Locale.US, "%.2f M%s", value / 1e6, unit)
            absV >= 1e3 -> String.format(Locale.US, "%.2f k%s", value / 1e3, unit)
            absV >= 1.0 -> String.format(Locale.US, "%.3f %s", value, unit)
            absV >= 1e-3 -> String.format(Locale.US, "%.2f m%s", value * 1e3, unit)
            absV >= 1e-6 -> String.format(Locale.US, "%.2f µ%s", value * 1e6, unit)
            else -> String.format(Locale.US, "%.2f n%s", value * 1e9, unit)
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
}
