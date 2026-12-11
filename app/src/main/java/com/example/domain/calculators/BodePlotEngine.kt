package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

enum class BodeTopology(
    val title: String,
    val shortName: String,
    val transferFormula: String,
    val rollOffLabel: String,
    val usesInductor: Boolean,
    val usesCapacitor: Boolean
) {
    RC_LOW_PASS(
        title = "RC Low-Pass Filter",
        shortName = "RC LPF",
        transferFormula = "H(s) = K / (1 + sRC)",
        rollOffLabel = "-20 dB/dec",
        usesInductor = false,
        usesCapacitor = true
    ),
    RC_HIGH_PASS(
        title = "RC High-Pass Filter",
        shortName = "RC HPF",
        transferFormula = "H(s) = K·sRC / (1 + sRC)",
        rollOffLabel = "+20 dB/dec",
        usesInductor = false,
        usesCapacitor = true
    ),
    RL_LOW_PASS(
        title = "RL Low-Pass Filter",
        shortName = "RL LPF",
        transferFormula = "H(s) = K / (1 + sL/R)",
        rollOffLabel = "-20 dB/dec",
        usesInductor = true,
        usesCapacitor = false
    ),
    RL_HIGH_PASS(
        title = "RL High-Pass Filter",
        shortName = "RL HPF",
        transferFormula = "H(s) = K·(sL/R) / (1 + sL/R)",
        rollOffLabel = "+20 dB/dec",
        usesInductor = true,
        usesCapacitor = false
    ),
    RLC_LOW_PASS(
        title = "RLC 2nd-Order Low-Pass",
        shortName = "RLC LPF",
        transferFormula = "H(s) = K·ω₀² / (s² + s(R/L) + ω₀²)",
        rollOffLabel = "-40 dB/dec",
        usesInductor = true,
        usesCapacitor = true
    ),
    RLC_BAND_PASS(
        title = "RLC Series Band-Pass",
        shortName = "RLC BPF",
        transferFormula = "H(s) = K·s(R/L) / (s² + s(R/L) + ω₀²)",
        rollOffLabel = "±20 dB/dec",
        usesInductor = true,
        usesCapacitor = true
    ),
    RLC_NOTCH(
        title = "RLC Band-Stop / Notch",
        shortName = "RLC Notch",
        transferFormula = "H(s) = K·(s² + ω₀²) / (s² + s(R/L) + ω₀²)",
        rollOffLabel = "Notch @ f₀",
        usesInductor = true,
        usesCapacitor = true
    )
}

data class BodePreset(
    val id: String,
    val name: String,
    val topology: BodeTopology,
    val resistanceOhm: Double,
    val inductanceH: Double,
    val capacitanceF: Double,
    val passbandGainDb: Double,
    val startHz: Double,
    val stopHz: Double
)

data class BodeSamplePoint(
    val frequencyHz: Double,
    val magnitudeLinear: Double,
    val magnitudeDb: Double,
    val phaseDeg: Double,
    val inputImpedanceOhm: Double
)

data class BodeAnalysisResult(
    val topology: BodeTopology,
    val cutoffOrCenterHz: Double,
    val lowerCutoffHz: Double?,
    val upperCutoffHz: Double?,
    val bandwidthHz: Double?,
    val qFactor: Double?,
    val dampingRatio: Double?,
    val peakGainDb: Double,
    val peakFrequencyHz: Double,
    val gainCrossoverHz: Double?,
    val phaseMarginDeg: Double?,
    val samples: List<BodeSamplePoint>,
    val minDb: Double,
    val maxDb: Double
)

object BodePlotEngine {

    private data class Complex(val re: Double, val im: Double) {
        operator fun plus(other: Complex) = Complex(re + other.re, im + other.im)
        operator fun minus(other: Complex) = Complex(re - other.re, im - other.im)
        operator fun times(other: Complex) = Complex(re * other.re - im * other.im, re * other.im + im * other.re)
        operator fun div(other: Complex): Complex {
            val denom = (other.re * other.re + other.im * other.im).coerceAtLeast(1e-30)
            return Complex(
                (re * other.re + im * other.im) / denom,
                (im * other.re - re * other.im) / denom
            )
        }
        fun abs(): Double = hypot(re, im)
        fun phaseDeg(): Double = atan2(im, re) * 180.0 / PI
    }

    val presets: List<BodePreset> = listOf(
        BodePreset(
            id = "rc_lpf_1k",
            name = "RC Audio LPF (1 kHz)",
            topology = BodeTopology.RC_LOW_PASS,
            resistanceOhm = 1591.5,
            inductanceH = 10e-3,
            capacitanceF = 100e-9,
            passbandGainDb = 0.0,
            startHz = 10.0,
            stopHz = 100_000.0
        ),
        BodePreset(
            id = "rc_hpf_159",
            name = "RC Coupling HPF (159 Hz)",
            topology = BodeTopology.RC_HIGH_PASS,
            resistanceOhm = 10_000.0,
            inductanceH = 10e-3,
            capacitanceF = 100e-9,
            passbandGainDb = 0.0,
            startHz = 1.0,
            stopHz = 100_000.0
        ),
        BodePreset(
            id = "rlc_lpf_q2",
            name = "RLC Resonant LPF (Q=2)",
            topology = BodeTopology.RLC_LOW_PASS,
            resistanceOhm = 5.0,
            inductanceH = 1e-3,
            capacitanceF = 10e-6,
            passbandGainDb = 0.0,
            startHz = 100.0,
            stopHz = 100_000.0
        ),
        BodePreset(
            id = "rlc_bpf_10k",
            name = "RLC Band-Pass (10 kHz)",
            topology = BodeTopology.RLC_BAND_PASS,
            resistanceOhm = 15.7,
            inductanceH = 1e-3,
            capacitanceF = 253.3e-9,
            passbandGainDb = 0.0,
            startHz = 100.0,
            stopHz = 1_000_000.0
        ),
        BodePreset(
            id = "rlc_notch_50",
            name = "50 Hz Mains Notch",
            topology = BodeTopology.RLC_NOTCH,
            resistanceOhm = 10.0,
            inductanceH = 100e-3,
            capacitanceF = 101.32e-6,
            passbandGainDb = 0.0,
            startHz = 1.0,
            stopHz = 1_000.0
        ),
        BodePreset(
            id = "rl_lpf_1k6",
            name = "RL Low-Pass (1.59 kHz)",
            topology = BodeTopology.RL_LOW_PASS,
            resistanceOhm = 100.0,
            inductanceH = 10e-3,
            capacitanceF = 100e-9,
            passbandGainDb = 0.0,
            startHz = 10.0,
            stopHz = 100_000.0
        )
    )

    fun evaluateAtFrequency(
        topology: BodeTopology,
        frequencyHz: Double,
        resistanceOhm: Double,
        inductanceH: Double,
        capacitanceF: Double,
        passbandGainDb: Double = 0.0
    ): BodeSamplePoint {
        val f = frequencyHz.coerceAtLeast(1e-6)
        val w = 2.0 * PI * f
        val r = resistanceOhm.coerceAtLeast(1e-6)
        val l = inductanceH.coerceAtLeast(1e-12)
        val c = capacitanceF.coerceAtLeast(1e-15)
        val gainLinear = 10.0.pow(passbandGainDb.coerceIn(-40.0, 60.0) / 20.0)

        val s = Complex(0.0, w)
        val one = Complex(1.0, 0.0)

        val hComplex = when (topology) {
            BodeTopology.RC_LOW_PASS -> {
                val tau = r * c
                one / (one + Complex(0.0, w * tau))
            }
            BodeTopology.RC_HIGH_PASS -> {
                val sTau = Complex(0.0, w * r * c)
                sTau / (one + sTau)
            }
            BodeTopology.RL_LOW_PASS -> {
                val tau = l / r
                one / (one + Complex(0.0, w * tau))
            }
            BodeTopology.RL_HIGH_PASS -> {
                val sTau = Complex(0.0, w * (l / r))
                sTau / (one + sTau)
            }
            BodeTopology.RLC_LOW_PASS -> {
                val w0Sq = 1.0 / (l * c)
                val denom = Complex(w0Sq - w * w, w * (r / l))
                Complex(w0Sq, 0.0) / denom
            }
            BodeTopology.RLC_BAND_PASS -> {
                val w0Sq = 1.0 / (l * c)
                val num = Complex(0.0, w * (r / l))
                val denom = Complex(w0Sq - w * w, w * (r / l))
                num / denom
            }
            BodeTopology.RLC_NOTCH -> {
                val w0Sq = 1.0 / (l * c)
                val num = Complex(w0Sq - w * w, 0.0)
                val denom = Complex(w0Sq - w * w, w * (r / l))
                num / denom
            }
        }

        val scaledH = Complex(hComplex.re * gainLinear, hComplex.im * gainLinear)
        val magLin = scaledH.abs()
        val magDb = (20.0 * log10(magLin.coerceAtLeast(1e-5))).coerceAtLeast(-100.0)

        var phase = scaledH.phaseDeg()
        if (topology == BodeTopology.RLC_LOW_PASS && phase > 0.0) {
            phase -= 360.0
        }
        // Clean -0.0 / +180 wrap noise near zero imag
        if (abs(phase) < 1e-6) phase = 0.0

        val zMag = when (topology) {
            BodeTopology.RC_LOW_PASS, BodeTopology.RC_HIGH_PASS -> hypot(r, 1.0 / (w * c))
            BodeTopology.RL_LOW_PASS, BodeTopology.RL_HIGH_PASS -> hypot(r, w * l)
            BodeTopology.RLC_LOW_PASS, BodeTopology.RLC_BAND_PASS, BodeTopology.RLC_NOTCH ->
                hypot(r, w * l - 1.0 / (w * c))
        }

        return BodeSamplePoint(
            frequencyHz = f,
            magnitudeLinear = magLin,
            magnitudeDb = magDb,
            phaseDeg = phase,
            inputImpedanceOhm = zMag
        )
    }

    fun computeCutoffHz(
        topology: BodeTopology,
        resistanceOhm: Double,
        inductanceH: Double,
        capacitanceF: Double
    ): Double {
        val r = resistanceOhm.coerceAtLeast(1e-6)
        val l = inductanceH.coerceAtLeast(1e-12)
        val c = capacitanceF.coerceAtLeast(1e-15)
        return when (topology) {
            BodeTopology.RC_LOW_PASS, BodeTopology.RC_HIGH_PASS -> 1.0 / (2.0 * PI * r * c)
            BodeTopology.RL_LOW_PASS, BodeTopology.RL_HIGH_PASS -> r / (2.0 * PI * l)
            BodeTopology.RLC_LOW_PASS, BodeTopology.RLC_BAND_PASS, BodeTopology.RLC_NOTCH ->
                1.0 / (2.0 * PI * sqrt(l * c))
        }
    }

    fun suggestSweepBounds(cutoffHz: Double): Pair<Double, Double> {
        val fc = cutoffHz.coerceIn(1e-2, 1e8)
        val exp = floor(log10(fc)).toInt()
        val start = 10.0.pow((exp - 2).coerceIn(-1, 7))
        val stop = 10.0.pow((exp + 3).coerceIn(1, 9))
        return start to max(stop, start * 100.0)
    }

    fun analyze(
        topology: BodeTopology,
        resistanceOhm: Double,
        inductanceH: Double,
        capacitanceF: Double,
        passbandGainDb: Double = 0.0,
        startHz: Double = 10.0,
        stopHz: Double = 100_000.0,
        pointCount: Int = 201
    ): BodeAnalysisResult {
        val r = resistanceOhm.coerceAtLeast(1e-6)
        val l = inductanceH.coerceAtLeast(1e-12)
        val c = capacitanceF.coerceAtLeast(1e-15)
        val fStart = startHz.coerceIn(1e-3, 1e8)
        val fStop = max(stopHz, fStart * 10.0).coerceAtMost(1e9)
        val n = pointCount.coerceIn(21, 501)

        val logStart = log10(fStart)
        val logSpan = log10(fStop) - logStart
        val samples = (0 until n).map { i ->
            val f = 10.0.pow(logStart + logSpan * (i.toDouble() / (n - 1)))
            evaluateAtFrequency(topology, f, r, l, c, passbandGainDb)
        }

        val fc = computeCutoffHz(topology, r, l, c)
        val isSecondOrder = topology == BodeTopology.RLC_LOW_PASS ||
            topology == BodeTopology.RLC_BAND_PASS ||
            topology == BodeTopology.RLC_NOTCH
        val qFactor = if (isSecondOrder) (1.0 / r) * sqrt(l / c) else null
        val zeta = qFactor?.let { 1.0 / (2.0 * it) }

        val (lowerCut, upperCut, bw) = if (topology == BodeTopology.RLC_BAND_PASS || topology == BodeTopology.RLC_NOTCH) {
            val alpha = r / (2.0 * l)
            val rad = sqrt(alpha * alpha + 1.0 / (l * c))
            val fl = (-alpha + rad) / (2.0 * PI)
            val fh = (alpha + rad) / (2.0 * PI)
            Triple(fl, fh, fh - fl)
        } else {
            Triple(null, null, null)
        }

        val peakSample = samples.maxBy { it.magnitudeDb }
        var minDb = samples.minOf { it.magnitudeDb }
        var maxDb = samples.maxOf { it.magnitudeDb }
        if (maxDb - minDb < 12.0) {
            minDb -= 6.0
            maxDb += 6.0
        }

        // Detect first 0 dB gain crossover (e.g., when passbandGainDb > 0 or resonant peaking crosses 0 dB)
        var gainCrossHz: Double? = null
        var phaseMargin: Double? = null
        for (i in 0 until samples.size - 1) {
            val a = samples[i]
            val b = samples[i + 1]
            if ((a.magnitudeDb >= 0.0 && b.magnitudeDb <= 0.0) || (a.magnitudeDb <= 0.0 && b.magnitudeDb >= 0.0)) {
                val denom = b.magnitudeDb - a.magnitudeDb
                val frac = if (abs(denom) > 1e-9) (-a.magnitudeDb / denom).coerceIn(0.0, 1.0) else 0.5
                val fCross = 10.0.pow(log10(a.frequencyHz) + frac * (log10(b.frequencyHz) - log10(a.frequencyHz)))
                val pCross = a.phaseDeg + frac * (b.phaseDeg - a.phaseDeg)
                gainCrossHz = fCross
                phaseMargin = 180.0 + pCross
                break
            }
        }

        return BodeAnalysisResult(
            topology = topology,
            cutoffOrCenterHz = fc,
            lowerCutoffHz = lowerCut,
            upperCutoffHz = upperCut,
            bandwidthHz = bw,
            qFactor = qFactor,
            dampingRatio = zeta,
            peakGainDb = peakSample.magnitudeDb,
            peakFrequencyHz = peakSample.frequencyHz,
            gainCrossoverHz = gainCrossHz,
            phaseMarginDeg = phaseMargin,
            samples = samples,
            minDb = minDb,
            maxDb = maxDb
        )
    }

    fun sampleAtLogFraction(result: BodeAnalysisResult, fraction: Float): BodeSamplePoint? {
        if (result.samples.isEmpty()) return null
        val idx = (fraction.coerceIn(0f, 1f) * (result.samples.size - 1)).toInt()
            .coerceIn(0, result.samples.size - 1)
        return result.samples[idx]
    }

    fun formatFreqHz(hz: Double): String {
        val absHz = abs(hz)
        return when {
            absHz >= 1e9 -> String.format(Locale.US, "%.2f GHz", hz / 1e9)
            absHz >= 1e6 -> String.format(Locale.US, "%.2f MHz", hz / 1e6)
            absHz >= 1e3 -> String.format(Locale.US, "%.2f kHz", hz / 1e3)
            absHz >= 10.0 -> String.format(Locale.US, "%.1f Hz", hz)
            else -> String.format(Locale.US, "%.2f Hz", hz)
        }
    }

    fun formatCompact(value: Double, decimals: Int = 2): String {
        val rounded = String.format(Locale.US, "%.${decimals}f", value)
        return if (rounded.contains('.')) rounded.trimEnd('0').trimEnd('.') else rounded
    }
}
