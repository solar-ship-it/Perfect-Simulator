package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acosh
import kotlin.math.asinh
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

enum class AnalogFilterTopology(val label: String, val shortLabel: String) {
    SALLEN_KEY("Active Sallen-Key", "Sallen-Key"),
    PASSIVE_RC("Passive RC", "Passive RC"),
    PASSIVE_RLC("Passive RLC", "Passive RLC")
}

enum class AnalogFilterResponseType(val label: String, val shortLabel: String) {
    LOW_PASS("Low-Pass", "LPF"),
    HIGH_PASS("High-Pass", "HPF")
}

enum class FilterApproximation(val label: String, val shortLabel: String) {
    BUTTERWORTH("Butterworth (Flat)", "Butterworth"),
    CHEBYSHEV("Chebyshev (Steep)", "Chebyshev"),
    BESSEL("Bessel (Linear Phase)", "Bessel")
}

enum class FilterOrderOption(val order: Int, val label: String) {
    FIRST(1, "1st Order (-20 dB/dec)"),
    SECOND(2, "2nd Order (-40 dB/dec)"),
    FOURTH(4, "4th Order (-80 dB/dec)")
}

data class AnalogFilterPreset(
    val id: String,
    val name: String,
    val topology: AnalogFilterTopology,
    val responseType: AnalogFilterResponseType,
    val approximation: FilterApproximation,
    val orderOption: FilterOrderOption,
    val cutoffHz: Double,
    val baseCapNf: Double,
    val loadResistanceOhm: Double,
    val rippleDb: Double
)

data class SynthesizedFilterStage(
    val stageIndex: Int,
    val naturalFreqHz: Double,
    val qFactor: Double,
    val dampingRatio: Double,
    val r1Ohm: Double,
    val r1E24Ohm: Double,
    val r2Ohm: Double,
    val r2E24Ohm: Double,
    val c1F: Double,
    val c2F: Double,
    val lH: Double?
)

data class FilterSweepPoint(
    val freqHz: Double,
    val magnitudeDb: Double,
    val phaseDeg: Double
)

data class AnalogFilterResult(
    val topology: AnalogFilterTopology,
    val responseType: AnalogFilterResponseType,
    val approximation: FilterApproximation,
    val effectiveOrder: Int,
    val targetCutoffHz: Double,
    val actualMinus3DbHz: Double,
    val gainAtCutoffDb: Double,
    val rollOffDbPerDecade: Int,
    val attenuationAt2xOrHalfFcDb: Double,
    val minOpAmpGbwHz: Double?,
    val rippleDb: Double,
    val stages: List<SynthesizedFilterStage>,
    val sweepPoints: List<FilterSweepPoint>,
    val minDb: Double,
    val maxDb: Double
)

object AnalogFilterEngine {

    private val e24Mantissas = doubleArrayOf(
        1.0, 1.1, 1.2, 1.3, 1.5, 1.6, 1.8, 2.0,
        2.2, 2.4, 2.7, 3.0, 3.3, 3.6, 3.9, 4.3,
        4.7, 5.1, 5.6, 6.2, 6.8, 7.5, 8.2, 9.1, 10.0
    )

    val presets: List<AnalogFilterPreset> = listOf(
        AnalogFilterPreset(
            id = "audio_sk_butter_1khz",
            name = "1 kHz Sallen-Key LPF",
            topology = AnalogFilterTopology.SALLEN_KEY,
            responseType = AnalogFilterResponseType.LOW_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.SECOND,
            cutoffHz = 1000.0,
            baseCapNf = 10.0,
            loadResistanceOhm = 1000.0,
            rippleDb = 0.5
        ),
        AnalogFilterPreset(
            id = "dc_block_sk_hpf_100hz",
            name = "100 Hz Sallen-Key HPF",
            topology = AnalogFilterTopology.SALLEN_KEY,
            responseType = AnalogFilterResponseType.HIGH_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.SECOND,
            cutoffHz = 100.0,
            baseCapNf = 100.0,
            loadResistanceOhm = 1000.0,
            rippleDb = 0.5
        ),
        AnalogFilterPreset(
            id = "antialias_4th_cheby",
            name = "20 kHz 4th-Ord Chebyshev",
            topology = AnalogFilterTopology.SALLEN_KEY,
            responseType = AnalogFilterResponseType.LOW_PASS,
            approximation = FilterApproximation.CHEBYSHEV,
            orderOption = FilterOrderOption.FOURTH,
            cutoffHz = 20_000.0,
            baseCapNf = 1.0,
            loadResistanceOhm = 1000.0,
            rippleDb = 0.5
        ),
        AnalogFilterPreset(
            id = "passive_rc_lpf_10khz",
            name = "10 kHz Passive RC LPF",
            topology = AnalogFilterTopology.PASSIVE_RC,
            responseType = AnalogFilterResponseType.LOW_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.FIRST,
            cutoffHz = 10_000.0,
            baseCapNf = 10.0,
            loadResistanceOhm = 1000.0,
            rippleDb = 0.5
        ),
        AnalogFilterPreset(
            id = "passive_rlc_50ohm_1mhz",
            name = "1 MHz 50Ω RLC LPF",
            topology = AnalogFilterTopology.PASSIVE_RLC,
            responseType = AnalogFilterResponseType.LOW_PASS,
            approximation = FilterApproximation.BUTTERWORTH,
            orderOption = FilterOrderOption.SECOND,
            cutoffHz = 1_000_000.0,
            baseCapNf = 4.7,
            loadResistanceOhm = 50.0,
            rippleDb = 0.5
        )
    )

    private data class NormalizedPolePair(
        val rNorm: Double,
        val qFactor: Double
    )

    fun analyze(
        topology: AnalogFilterTopology,
        responseType: AnalogFilterResponseType,
        approximation: FilterApproximation,
        orderOption: FilterOrderOption,
        cutoffHz: Double,
        baseCapNf: Double,
        loadResistanceOhm: Double = 50.0,
        rippleDb: Double = 0.5
    ): AnalogFilterResult {
        val fc = cutoffHz.coerceIn(0.1, 100_000_000.0)
        val cBaseF = baseCapNf.coerceIn(0.001, 1_000_000.0) * 1e-9
        val rLoad = loadResistanceOhm.coerceIn(1.0, 1_000_000.0)
        val ripple = rippleDb.coerceIn(0.05, 3.0)

        val effectiveOrder = when (topology) {
            AnalogFilterTopology.PASSIVE_RC -> 1
            AnalogFilterTopology.PASSIVE_RLC -> 2
            AnalogFilterTopology.SALLEN_KEY -> if (orderOption == FilterOrderOption.FIRST) 2 else orderOption.order
        }

        val effectiveApprox = if (effectiveOrder == 1) FilterApproximation.BUTTERWORTH else approximation

        val polePairs = computeNormalizedPoles(
            effectiveOrder = effectiveOrder,
            approximation = effectiveApprox,
            rippleDb = ripple
        )

        val stages = if (effectiveOrder == 1) {
            val rIdeal = 1.0 / (2.0 * PI * fc * cBaseF)
            val rE24 = nearestE24(rIdeal)
            listOf(
                SynthesizedFilterStage(
                    stageIndex = 1,
                    naturalFreqHz = fc,
                    qFactor = 0.5,
                    dampingRatio = 1.0,
                    r1Ohm = rIdeal,
                    r1E24Ohm = rE24,
                    r2Ohm = rIdeal,
                    r2E24Ohm = rE24,
                    c1F = cBaseF,
                    c2F = cBaseF,
                    lH = null
                )
            )
        } else {
            polePairs.mapIndexed { idx, pole ->
                val f0 = if (responseType == AnalogFilterResponseType.LOW_PASS) {
                    fc * pole.rNorm
                } else {
                    fc / pole.rNorm
                }
                val omega0 = 2.0 * PI * f0
                val q = pole.qFactor
                val zeta = 1.0 / (2.0 * q)

                when (topology) {
                    AnalogFilterTopology.PASSIVE_RLC -> {
                        val lVal = (q * rLoad) / omega0
                        val cVal = 1.0 / (q * rLoad * omega0)
                        SynthesizedFilterStage(
                            stageIndex = idx + 1,
                            naturalFreqHz = f0,
                            qFactor = q,
                            dampingRatio = zeta,
                            r1Ohm = rLoad,
                            r1E24Ohm = nearestE24(rLoad),
                            r2Ohm = rLoad,
                            r2E24Ohm = nearestE24(rLoad),
                            c1F = cVal,
                            c2F = cVal,
                            lH = lVal
                        )
                    }
                    AnalogFilterTopology.SALLEN_KEY, AnalogFilterTopology.PASSIVE_RC -> {
                        if (responseType == AnalogFilterResponseType.LOW_PASS) {
                            // Unity-gain Sallen-Key LPF: R1 = R2 = R, C1 (fb) = 4*Q^2 * C2, C2 = cBaseF
                            val c2 = cBaseF
                            val c1 = 4.0 * q * q * c2
                            val rVal = 1.0 / (2.0 * omega0 * q * c2)
                            val rStd = nearestE24(rVal)
                            SynthesizedFilterStage(
                                stageIndex = idx + 1,
                                naturalFreqHz = f0,
                                qFactor = q,
                                dampingRatio = zeta,
                                r1Ohm = rVal,
                                r1E24Ohm = rStd,
                                r2Ohm = rVal,
                                r2E24Ohm = rStd,
                                c1F = c1,
                                c2F = c2,
                                lH = null
                            )
                        } else {
                            // Unity-gain Sallen-Key HPF: C1 = C2 = cBaseF, Rfb = 1/(2*w0*Q*C), Rshunt = 4*Q^2*Rfb
                            val rFb = 1.0 / (2.0 * omega0 * q * cBaseF)
                            val rShunt = 4.0 * q * q * rFb
                            SynthesizedFilterStage(
                                stageIndex = idx + 1,
                                naturalFreqHz = f0,
                                qFactor = q,
                                dampingRatio = zeta,
                                r1Ohm = rFb,
                                r1E24Ohm = nearestE24(rFb),
                                r2Ohm = rShunt,
                                r2E24Ohm = nearestE24(rShunt),
                                c1F = cBaseF,
                                c2F = cBaseF,
                                lH = null
                            )
                        }
                    }
                }
            }
        }

        val actualMinus3DbHz = when (effectiveApprox) {
            FilterApproximation.CHEBYSHEV -> {
                val eps = sqrt(10.0.pow(ripple / 10.0) - 1.0)
                val ratio = if (eps >= 1.0) {
                    // Ripple >= 3.01 dB => -3 dB is inside/before passband edge; approximate numerically
                    1.0
                } else {
                    cosh(acosh(1.0 / eps) / effectiveOrder.toDouble())
                }
                if (responseType == AnalogFilterResponseType.LOW_PASS) fc * ratio else fc / ratio
            }
            else -> fc
        }

        val fStart = fc * 0.05
        val fStop = fc * 20.0
        val sweepCount = 80
        val logMin = log10(fStart)
        val logMax = log10(fStop)
        val sweep = (0..sweepCount).map { i ->
            val f = 10.0.pow(logMin + (i.toDouble() / sweepCount) * (logMax - logMin))
            val (magDb, phaseDeg) = evaluateResponse(f, effectiveOrder, stages, responseType)
            FilterSweepPoint(f, magDb, phaseDeg)
        }

        val (gainAtCutoffDb, _) = evaluateResponse(fc, effectiveOrder, stages, responseType)
        val probeFreq = if (responseType == AnalogFilterResponseType.LOW_PASS) fc * 2.0 else fc * 0.5
        val (attenAtOctave, _) = evaluateResponse(probeFreq, effectiveOrder, stages, responseType)

        val minOpAmpGbw = if (topology == AnalogFilterTopology.SALLEN_KEY) {
            stages.maxOf { it.naturalFreqHz * it.qFactor } * 100.0
        } else {
            null
        }

        val minDb = sweep.minOf { it.magnitudeDb }.coerceAtLeast(-100.0)
        val maxDb = sweep.maxOf { it.magnitudeDb }.coerceAtMost(12.0)

        return AnalogFilterResult(
            topology = topology,
            responseType = responseType,
            approximation = effectiveApprox,
            effectiveOrder = effectiveOrder,
            targetCutoffHz = fc,
            actualMinus3DbHz = actualMinus3DbHz,
            gainAtCutoffDb = gainAtCutoffDb,
            rollOffDbPerDecade = if (responseType == AnalogFilterResponseType.LOW_PASS) -20 * effectiveOrder else 20 * effectiveOrder,
            attenuationAt2xOrHalfFcDb = attenAtOctave,
            minOpAmpGbwHz = minOpAmpGbw,
            rippleDb = ripple,
            stages = stages,
            sweepPoints = sweep,
            minDb = minDb,
            maxDb = maxDb
        )
    }

    private fun computeNormalizedPoles(
        effectiveOrder: Int,
        approximation: FilterApproximation,
        rippleDb: Double
    ): List<NormalizedPolePair> {
        if (effectiveOrder == 1) return emptyList()
        return when (approximation) {
            FilterApproximation.BUTTERWORTH -> {
                val pairs = effectiveOrder / 2
                (1..pairs).map { k ->
                    val angle = (2 * k - 1) * PI / (2.0 * effectiveOrder)
                    val q = 1.0 / (2.0 * sin(angle))
                    NormalizedPolePair(rNorm = 1.0, qFactor = q)
                }
            }
            FilterApproximation.CHEBYSHEV -> {
                val eps = sqrt(10.0.pow(rippleDb / 10.0) - 1.0)
                val gamma = asinh(1.0 / eps) / effectiveOrder.toDouble()
                val sinhG = sinh(gamma)
                val coshG = cosh(gamma)
                val pairs = effectiveOrder / 2
                (1..pairs).map { k ->
                    val theta = (2 * k - 1) * PI / (2.0 * effectiveOrder)
                    val sigma = sinhG * sin(theta)
                    val omega = coshG * cos(theta)
                    val r = hypot(sigma, omega)
                    val q = r / (2.0 * sigma)
                    NormalizedPolePair(rNorm = r, qFactor = q)
                }
            }
            FilterApproximation.BESSEL -> {
                if (effectiveOrder == 2) {
                    // Normalized so -3.01 dB occurs cleanly at fc (s^2 + 3s + 3 has w_-3dB = 1.36165)
                    listOf(NormalizedPolePair(rNorm = sqrt(3.0) / 1.361654, qFactor = 1.0 / sqrt(3.0)))
                } else {
                    // 4th-order Bessel roots (delay-normalized scaled to -3.01 dB at 2.1139 rad/s)
                    val scale = 2.113917
                    val p1 = hypot(2.89621, 0.86723)
                    val q1 = p1 / (2.0 * 2.89621)
                    val p2 = hypot(2.10379, 2.65742)
                    val q2 = p2 / (2.0 * 2.10379)
                    listOf(
                        NormalizedPolePair(rNorm = p1 / scale, qFactor = q1),
                        NormalizedPolePair(rNorm = p2 / scale, qFactor = q2)
                    )
                }
            }
        }
    }

    private fun evaluateResponse(
        freqHz: Double,
        effectiveOrder: Int,
        stages: List<SynthesizedFilterStage>,
        responseType: AnalogFilterResponseType
    ): Pair<Double, Double> {
        var totalRe = 1.0
        var totalIm = 0.0

        if (effectiveOrder == 1) {
            val fc = stages.first().naturalFreqHz
            val u = freqHz / fc
            val denom = 1.0 + u * u
            if (responseType == AnalogFilterResponseType.LOW_PASS) {
                totalRe = 1.0 / denom
                totalIm = -u / denom
            } else {
                totalRe = (u * u) / denom
                totalIm = u / denom
            }
        } else {
            for (stage in stages) {
                val u = freqHz / stage.naturalFreqHz
                val denomRe = 1.0 - u * u
                val denomIm = u / stage.qFactor
                val denomMagSq = max(denomRe * denomRe + denomIm * denomIm, 1e-24)

                val (sRe, sIm) = if (responseType == AnalogFilterResponseType.LOW_PASS) {
                    (denomRe / denomMagSq) to (-denomIm / denomMagSq)
                } else {
                    val num = -(u * u)
                    (num * denomRe / denomMagSq) to (-num * denomIm / denomMagSq)
                }

                val nextRe = totalRe * sRe - totalIm * sIm
                val nextIm = totalRe * sIm + totalIm * sRe
                totalRe = nextRe
                totalIm = nextIm
            }
        }

        val mag = hypot(totalRe, totalIm).coerceAtLeast(1e-12)
        val magDb = 20.0 * log10(mag)
        val phaseDeg = atan2(totalIm, totalRe) * 180.0 / PI
        return magDb to phaseDeg
    }

    fun nearestE24(value: Double): Double {
        if (value <= 0.0) return 1.0
        val exp = floor(log10(value))
        val decade = 10.0.pow(exp)
        val normalized = value / decade
        var best = e24Mantissas[0]
        var bestDiff = abs(normalized - best)
        for (m in e24Mantissas) {
            val d = abs(normalized - m)
            if (d < bestDiff) {
                bestDiff = d
                best = m
            }
        }
        return best * decade
    }

    fun formatFreq(hz: Double): String = when {
        hz >= 1_000_000.0 -> "${formatNum(hz / 1_000_000.0, 2)} MHz"
        hz >= 1_000.0 -> "${formatNum(hz / 1_000.0, 2)} kHz"
        else -> "${formatNum(hz, 1)} Hz"
    }

    fun formatResistance(ohm: Double): String = when {
        ohm >= 1_000_000.0 -> "${formatNum(ohm / 1_000_000.0, 2)} MΩ"
        ohm >= 1_000.0 -> "${formatNum(ohm / 1_000.0, 2)} kΩ"
        else -> "${formatNum(ohm, 1)} Ω"
    }

    fun formatCapacitance(farads: Double): String = when {
        farads >= 1e-6 -> "${formatNum(farads * 1e6, 2)} µF"
        farads >= 1e-9 -> "${formatNum(farads * 1e9, 2)} nF"
        else -> "${formatNum(farads * 1e12, 1)} pF"
    }

    fun formatInductance(henrys: Double): String = when {
        henrys >= 1.0 -> "${formatNum(henrys, 2)} H"
        henrys >= 1e-3 -> "${formatNum(henrys * 1e3, 2)} mH"
        else -> "${formatNum(henrys * 1e6, 2)} µH"
    }

    fun formatNum(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", value)

    fun formatInput(value: Double): String {
        val rounded = (value * 1000.0).roundToInt() / 1000.0
        return if (abs(rounded - rounded.toLong()) < 1e-6) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }
}
