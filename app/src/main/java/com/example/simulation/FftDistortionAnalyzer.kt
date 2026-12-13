package com.example.simulation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class FftWindowType(
    val label: String,
    val shortLabel: String,
    val mainLobeHalfBins: Int
) {
    HANN("Hann", "Hann", 2),
    HAMMING("Hamming", "Hamming", 2),
    BLACKMAN("Blackman", "Blackman", 3),
    FLAT_TOP("Flat-Top", "Flat-Top", 4),
    RECTANGULAR("Rectangular", "Rect", 1)
}

enum class FftDisplayScale(val label: String) {
    DECIBELS_DBC("dBc"),
    LINEAR_RMS("Vrms"),
    PERCENT_H1("% H1")
}

data class FftHarmonicBin(
    val order: Int,
    val frequencyHz: Double,
    val rmsV: Double,
    val peakV: Double,
    val percentOfH1: Double,
    val dbcRelative: Double,
    val isOdd: Boolean,
    val exceedsIeeeIndivLimit: Boolean
)

data class FftDistortionResult(
    val sampleCount: Int,
    val fftSize: Int,
    val sampleRateHz: Double,
    val nyquistHz: Double,
    val binResolutionHz: Double,
    val windowType: FftWindowType,
    val dcIncluded: Boolean,
    val dcOffsetV: Double,
    val fundamentalHz: Double,
    val fundamentalPeakV: Double,
    val fundamentalRmsV: Double,
    val totalRmsV: Double,
    val harmonicRmsV: Double,
    val noiseFloorRmsV: Double,
    val oddHarmonicRmsV: Double,
    val evenHarmonicRmsV: Double,
    val thdFPercent: Double,
    val thdRPercent: Double,
    val thdPlusNPercent: Double,
    val sinadDb: Double,
    val snrDb: Double,
    val sfdrDb: Double,
    val enobBits: Double,
    val crestFactor: Double,
    val peakAmplitudeV: Double,
    val purityScorePercent: Double,
    val purityGrade: String,
    val ieee519Compliant: Boolean,
    val ieee519MaxIndivPct: Double,
    val harmonics: List<FftHarmonicBin>,
    val frequenciesHz: List<Double>,
    val magnitudesPeakV: List<Double>,
    val magnitudesRmsV: List<Double>,
    val magnitudesDbc: List<Double>,
    val magnitudesPctH1: List<Double>,
    val fundamentalBinIndex: Int
)

/**
 * Virtual Oscilloscope FFT & Harmonic Distortion (THD / SINAD / SFDR / ENOB / Signal Purity)
 * analyzer using window-compensated Radix-2 Cooley-Tukey FFT and Parseval main-lobe integration.
 */
object FftDistortionAnalyzer {

    fun analyze(
        samples: List<Double>,
        sampleRateHz: Double,
        windowType: FftWindowType = FftWindowType.HANN,
        includeDc: Boolean = false,
        maxHarmonicOrder: Int = 15
    ): FftDistortionResult? {
        if (samples.size < 8 || sampleRateHz <= 0.0 || !sampleRateHz.isFinite()) return null

        val m = samples.size.coerceAtMost(2048)
        val trimmed = if (samples.size == m) samples else samples.takeLast(m)

        val dcMean = trimmed.average()
        val acCentered = DoubleArray(m) { i ->
            val raw = trimmed[i]
            if (includeDc) raw else (raw - dcMean)
        }

        val totalRmsV = sqrt(acCentered.sumOf { it * it } / m).coerceAtLeast(1e-12)
        val peakAmpV = acCentered.maxOfOrNull { abs(it) } ?: 0.0
        val crestFactor = peakAmpV / totalRmsV

        val window = buildWindow(m, windowType)
        val sumW = window.sum().coerceAtLeast(1e-12)
        val sumW2 = window.sumOf { it * it }.coerceAtLeast(1e-12)

        // Zero-pad windowed signal to power-of-2 >= 256 (up to 2048) for crisp peak interpolation
        var fftSize = 256
        while (fftSize < m && fftSize < 2048) fftSize *= 2
        if (m >= 1024 && fftSize < 2048) fftSize = 2048

        val re = DoubleArray(fftSize)
        val im = DoubleArray(fftSize)
        for (i in 0 until m) {
            re[i] = acCentered[i] * window[i]
        }

        radix2FftInPlace(re, im)

        val half = fftSize / 2
        val binResHz = sampleRateHz / fftSize
        val nyquistHz = sampleRateHz * 0.5
        val enbwPadded = (fftSize.toDouble() * sumW2) / (sumW * sumW)
        val zpRatio = fftSize.toDouble() / m.toDouble()

        val freqs = ArrayList<Double>(half)
        val magsPeak = ArrayList<Double>(half)
        val magsRms = ArrayList<Double>(half)

        val sqrt2 = sqrt(2.0)
        var peakAcBin = 1
        var peakAcMag = 0.0
        val minAcBin = max(1, ceil(windowType.mainLobeHalfBins * zpRatio * 0.6).toInt())

        for (k in 0 until half) {
            freqs.add(k * binResHz)
            val amp = if (k == 0) {
                if (includeDc) abs(dcMean) else 0.0
            } else {
                2.0 * hypot(re[k], im[k]) / sumW
            }
            magsPeak.add(amp)
            magsRms.add(if (k == 0) amp else amp / sqrt2)
            if (k >= minAcBin && amp > peakAcMag) {
                peakAcMag = amp
                peakAcBin = k
            }
        }

        // Fallback if signal frequency is extremely close to bin 1
        if (peakAcMag <= 1e-9) {
            for (k in 1 until half) {
                if (magsPeak[k] > peakAcMag) {
                    peakAcMag = magsPeak[k]
                    peakAcBin = k
                }
            }
        }

        // Parabolic 3-point frequency refinement around peakAcBin
        val exactFundBin = if (peakAcBin in 1 until (half - 1)) {
            val yL = magsPeak[peakAcBin - 1]
            val yC = magsPeak[peakAcBin]
            val yR = magsPeak[peakAcBin + 1]
            val denom = yL - 2.0 * yC + yR
            val delta = if (abs(denom) > 1e-18) (0.5 * (yL - yR) / denom).coerceIn(-0.5, 0.5) else 0.0
            peakAcBin + delta
        } else {
            peakAcBin.toDouble()
        }

        val fundamentalHz = if (peakAcMag > 1e-9) exactFundBin * binResHz else 0.0
        val fullWindowHalfBins = ceil(windowType.mainLobeHalfBins * zpRatio).toInt().coerceAtLeast(1)
        val harmSearchRadius = max(1, (0.55 * zpRatio).roundToInt())
        val harmLobeRadius = max(
            1,
            min(
                fullWindowHalfBins,
                max(1, (exactFundBin * 0.28).toInt())
            )
        )

        // Track which bins belong to any harmonic neighborhood so residual noise floor doesn't double-count
        val assignedBins = BooleanArray(half)
        assignedBins[0] = true

        var h1RightEdge = peakAcBin
        fun measureH1PeakSq(): Double {
            if (peakAcMag <= 1e-9) return 0.0
            var energySum = magsPeak[peakAcBin] * magsPeak[peakAcBin]
            assignedBins[peakAcBin] = true

            // Walk left across monotonically decaying H1 main-lobe skirt
            val leftLimit = (peakAcBin - fullWindowHalfBins).coerceAtLeast(1)
            for (b in (peakAcBin - 1) downTo leftLimit) {
                if (magsPeak[b] <= magsPeak[b + 1] * 1.02) {
                    energySum += magsPeak[b] * magsPeak[b]
                    assignedBins[b] = true
                } else break
            }

            // Walk right up to window main-lobe edge or before H2 search zone
            val h2Guard = ((exactFundBin * 2.0).roundToInt() - harmSearchRadius - 1).coerceAtLeast(peakAcBin)
            val rightLimit = min(peakAcBin + fullWindowHalfBins, h2Guard).coerceAtMost(half - 1)
            for (b in (peakAcBin + 1)..rightLimit) {
                if (magsPeak[b] <= magsPeak[b - 1] * 1.02) {
                    energySum += magsPeak[b] * magsPeak[b]
                    assignedBins[b] = true
                    h1RightEdge = b
                } else break
            }
            return (energySum / enbwPadded).coerceAtLeast(0.0)
        }

        fun measureHarmonicPeakSq(order: Int): Double {
            if (peakAcMag <= 1e-9) return 0.0
            val nominalCenter = (exactFundBin * order).roundToInt()
            if (nominalCenter >= half) return 0.0

            val sLo = (nominalCenter - harmSearchRadius).coerceAtLeast(1)
            val sHi = (nominalCenter + harmSearchRadius).coerceAtMost(half - 1)
            var bestB = nominalCenter
            var bestM = -1.0
            for (b in sLo..sHi) {
                if (!assignedBins[b] && magsPeak[b] > bestM) {
                    bestM = magsPeak[b]
                    bestB = b
                }
            }
            if (bestM <= 0.0) return 0.0
            val leftM = if (bestB > 1) magsPeak[bestB - 1] else 0.0
            val rightM = if (bestB < half - 1) magsPeak[bestB + 1] else 0.0
            // Require genuine local spectral peak so monotonic skirt of H1 is not misclassified as H2
            if (bestM < leftM || bestM < rightM) return 0.0

            val lo = (bestB - harmLobeRadius).coerceAtLeast(1)
            val hi = (bestB + harmLobeRadius).coerceAtMost(half - 1)
            var energySum = 0.0
            for (b in lo..hi) {
                if (!assignedBins[b]) {
                    energySum += magsPeak[b] * magsPeak[b]
                    assignedBins[b] = true
                }
            }
            return (energySum / enbwPadded).coerceAtLeast(0.0)
        }

        val h1PeakSq = measureH1PeakSq()
        val h1PeakV = sqrt(h1PeakSq).coerceAtLeast(peakAcMag * 0.5).coerceAtLeast(1e-12)
        val h1RmsV = h1PeakV / sqrt2

        val harmonics = mutableListOf<FftHarmonicBin>()
        harmonics.add(
            FftHarmonicBin(
                order = 1,
                frequencyHz = fundamentalHz,
                rmsV = h1RmsV,
                peakV = h1PeakV,
                percentOfH1 = 100.0,
                dbcRelative = 0.0,
                isOdd = true,
                exceedsIeeeIndivLimit = false
            )
        )

        var harmRmsSq = 0.0
        var oddHarmRmsSq = 0.0
        var evenHarmRmsSq = 0.0
        for (order in 2..maxHarmonicOrder) {
            val hFreq = fundamentalHz * order
            if (fundamentalHz <= 0.0 || hFreq >= nyquistHz) break
            val peakSq = measureHarmonicPeakSq(order)
            val pk = sqrt(peakSq)
            val rms = pk / sqrt2
            val pct = (rms / h1RmsV) * 100.0
            val dbc = if (rms > 1e-12) 20.0 * log10(rms / h1RmsV) else -120.0
            val isOdd = order % 2 == 1

            harmRmsSq += rms * rms
            if (isOdd) oddHarmRmsSq += rms * rms else evenHarmRmsSq += rms * rms

            harmonics.add(
                FftHarmonicBin(
                    order = order,
                    frequencyHz = hFreq,
                    rmsV = rms,
                    peakV = pk,
                    percentOfH1 = pct,
                    dbcRelative = dbc.coerceAtLeast(-120.0),
                    isOdd = isOdd,
                    exceedsIeeeIndivLimit = pct > 3.0
                )
            )
        }

        // Residual noise / spurious energy outside assigned harmonic lobes
        var residualPeakSq = 0.0
        var maxSpurPeak = 0.0
        val h1ExcludeSpan = max(fullWindowHalfBins, h1RightEdge - peakAcBin)
        for (b in 1 until half) {
            val p = magsPeak[b]
            if (!assignedBins[b]) {
                residualPeakSq += p * p
                if (p > maxSpurPeak) maxSpurPeak = p
            } else {
                // For SFDR, include harmonic spurs >= H2 as competing spurious peaks
                val distFromH1 = abs(b - peakAcBin)
                if (distFromH1 > h1ExcludeSpan && p > maxSpurPeak) {
                    maxSpurPeak = p
                }
            }
        }
        val noiseFloorRmsV = sqrt((residualPeakSq / enbwPadded).coerceAtLeast(0.0)) / sqrt2
        val harmonicRmsV = sqrt(harmRmsSq)
        val oddHarmRmsV = sqrt(oddHarmRmsSq)
        val evenHarmRmsV = sqrt(evenHarmRmsSq)

        val thdFPercent = (harmonicRmsV / h1RmsV) * 100.0
        val rmsWithHarm = sqrt(h1RmsV * h1RmsV + harmRmsSq).coerceAtLeast(1e-12)
        val thdRPercent = (harmonicRmsV / rmsWithHarm) * 100.0

        val distPlusNoiseRms = sqrt(harmRmsSq + noiseFloorRmsV * noiseFloorRmsV).coerceAtLeast(1e-12)
        val signalPlusDistRms = sqrt(h1RmsV * h1RmsV + harmRmsSq + noiseFloorRmsV * noiseFloorRmsV).coerceAtLeast(1e-12)
        val thdPlusNPercent = (distPlusNoiseRms / signalPlusDistRms) * 100.0

        val sinadDb = (20.0 * log10(signalPlusDistRms / distPlusNoiseRms)).coerceIn(0.0, 120.0)
        val snrDb = (20.0 * log10(h1RmsV / noiseFloorRmsV.coerceAtLeast(1e-12))).coerceIn(0.0, 120.0)
        val sfdrDb = if (maxSpurPeak > 1e-12) {
            (20.0 * log10(h1PeakV / maxSpurPeak)).coerceIn(0.0, 120.0)
        } else 100.0
        val enobBits = ((sinadDb - 1.76) / 6.02).coerceIn(0.0, 20.0)

        val maxIndivPct = harmonics.drop(1).maxOfOrNull { it.percentOfH1 } ?: 0.0
        val ieeeCompliant = thdFPercent <= 5.0 && maxIndivPct <= 3.0
        val purityScore = (100.0 - thdPlusNPercent).coerceIn(0.0, 100.0)
        val purityGrade = when {
            thdFPercent < 0.5 -> "Ultra Pure (<0.5%)"
            thdFPercent < 3.0 -> "Low Distortion (<3%)"
            ieeeCompliant -> "IEEE 519 Compliant (≤5%)"
            thdFPercent <= 15.0 -> "Moderate THD (5–15%)"
            else -> "Heavy Nonlinear (>15%)"
        }

        val h1RefPeak = h1PeakV.coerceAtLeast(1e-12)
        val magsDbc = magsPeak.map { p ->
            if (p > 1e-12) (20.0 * log10(p / h1RefPeak)).coerceIn(-120.0, 20.0) else -120.0
        }
        val magsPctH1 = magsPeak.map { p -> ((p / h1RefPeak) * 100.0).coerceIn(0.0, 500.0) }

        return FftDistortionResult(
            sampleCount = m,
            fftSize = fftSize,
            sampleRateHz = sampleRateHz,
            nyquistHz = nyquistHz,
            binResolutionHz = binResHz,
            windowType = windowType,
            dcIncluded = includeDc,
            dcOffsetV = dcMean,
            fundamentalHz = fundamentalHz,
            fundamentalPeakV = h1PeakV,
            fundamentalRmsV = h1RmsV,
            totalRmsV = totalRmsV,
            harmonicRmsV = harmonicRmsV,
            noiseFloorRmsV = noiseFloorRmsV,
            oddHarmonicRmsV = oddHarmRmsV,
            evenHarmonicRmsV = evenHarmRmsV,
            thdFPercent = thdFPercent,
            thdRPercent = thdRPercent,
            thdPlusNPercent = thdPlusNPercent,
            sinadDb = sinadDb,
            snrDb = snrDb,
            sfdrDb = sfdrDb,
            enobBits = enobBits,
            crestFactor = crestFactor,
            peakAmplitudeV = peakAmpV,
            purityScorePercent = purityScore,
            purityGrade = purityGrade,
            ieee519Compliant = ieeeCompliant,
            ieee519MaxIndivPct = maxIndivPct,
            harmonics = harmonics,
            frequenciesHz = freqs,
            magnitudesPeakV = magsPeak,
            magnitudesRmsV = magsRms,
            magnitudesDbc = magsDbc,
            magnitudesPctH1 = magsPctH1,
            fundamentalBinIndex = peakAcBin
        )
    }

    private fun buildWindow(m: Int, type: FftWindowType): DoubleArray {
        if (m <= 1) return DoubleArray(m) { 1.0 }
        val denom = (m - 1).toDouble()
        return DoubleArray(m) { i ->
            val phase = 2.0 * PI * i / denom
            when (type) {
                FftWindowType.RECTANGULAR -> 1.0
                FftWindowType.HANN -> 0.5 * (1.0 - cos(phase))
                FftWindowType.HAMMING -> 0.54 - 0.46 * cos(phase)
                FftWindowType.BLACKMAN -> 0.42 - 0.50 * cos(phase) + 0.08 * cos(2.0 * phase)
                FftWindowType.FLAT_TOP ->
                    0.21557895 - 0.41663158 * cos(phase) + 0.277263158 * cos(2.0 * phase) -
                        0.083578947 * cos(3.0 * phase) + 0.006947368 * cos(4.0 * phase)
            }
        }
    }

    private fun radix2FftInPlace(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = sin(ang)
            for (i in 0 until n step len) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until len / 2) {
                    val idx1 = i + k
                    val idx2 = idx1 + len / 2
                    val uRe = re[idx1]
                    val uIm = im[idx1]
                    val vRe = re[idx2] * wRe - im[idx2] * wIm
                    val vIm = re[idx2] * wIm + im[idx2] * wRe
                    re[idx1] = uRe + vRe
                    im[idx1] = uIm + vIm
                    re[idx2] = uRe - vRe
                    im[idx2] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
            }
            len = len shl 1
        }
    }
}
