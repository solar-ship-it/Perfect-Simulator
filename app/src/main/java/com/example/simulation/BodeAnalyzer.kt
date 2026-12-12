package com.example.simulation

import kotlin.math.*

data class BodeNodeSummary(
    val nodeId: Int,
    val dcGainDb: Double,
    val peakGainDb: Double,
    val peakFreqHz: Double,
    val cutoffLowHz: Double?,
    val cutoffHighHz: Double?,
    val bandwidthHz: Double?,
    val phaseAtCutoffDeg: Double?,
    val phaseMarginDeg: Double?,
    val minPhaseDeg: Double,
    val maxPhaseDeg: Double,
    val highFreqSlopeDbPerDec: Double?
)

data class BodeCursorSample(
    val frequencyHz: Double,
    val ch1MagDb: Double,
    val ch1MagV: Double,
    val ch1PhaseDeg: Double,
    val ch2MagDb: Double?,
    val ch2MagV: Double?,
    val ch2PhaseDeg: Double?
)

/**
 * Computes Bode transfer characteristics (-3 dB cutoff, bandwidth, resonant peak,
 * phase margin, roll-off slope, and interpolated cursor readouts) from MNA AC sweep results.
 */
object BodeAnalyzer {

    fun summarizeNode(points: List<AcFrequencyPoint>, nodeId: Int): BodeNodeSummary? {
        if (points.size < 2 || nodeId <= 0) return null
        val magsDb = points.map { it.nodeMagnitudesDb[nodeId] ?: -120.0 }
        val phasesDeg = points.map { it.nodePhasesDeg[nodeId] ?: 0.0 }
        val freqs = points.map { it.frequencyHz }

        val maxIdx = magsDb.indices.maxByOrNull { magsDb[it] } ?: 0
        val peakGainDb = magsDb[maxIdx]
        val peakFreqHz = freqs[maxIdx]
        val dcGainDb = magsDb.first()
        val thresholdDb = peakGainDb - 3.0103

        var cutoffLow: Double? = null
        var cutoffHigh: Double? = null
        var phaseAtCutoff: Double? = null
        var phaseMargin: Double? = null

        for (i in 0 until points.lastIndex) {
            val g1 = magsDb[i]
            val g2 = magsDb[i + 1]
            val f1 = freqs[i]
            val f2 = freqs[i + 1]

            // Rising crossing through -3 dB from peak (high-pass / band-pass lower edge)
            if (cutoffLow == null && g1 < thresholdDb && g2 >= thresholdDb) {
                val frac = ((thresholdDb - g1) / (g2 - g1)).coerceIn(0.0, 1.0)
                val fc = logInterpFreq(f1, f2, frac)
                cutoffLow = fc
                if (phaseAtCutoff == null) {
                    phaseAtCutoff = phasesDeg[i] + frac * (phasesDeg[i + 1] - phasesDeg[i])
                }
            }
            // Falling crossing through -3 dB from peak (low-pass / band-pass upper edge)
            if (cutoffHigh == null && g1 >= thresholdDb && g2 < thresholdDb) {
                val frac = ((thresholdDb - g1) / (g2 - g1)).coerceIn(0.0, 1.0)
                val fc = logInterpFreq(f1, f2, frac)
                cutoffHigh = fc
                phaseAtCutoff = phasesDeg[i] + frac * (phasesDeg[i + 1] - phasesDeg[i])
            }
            // 0 dB gain crossover for phase margin (falling through 0 dB)
            if (phaseMargin == null && g1 >= 0.0 && g2 < 0.0) {
                val frac = ((0.0 - g1) / (g2 - g1)).coerceIn(0.0, 1.0)
                val phCross = phasesDeg[i] + frac * (phasesDeg[i + 1] - phasesDeg[i])
                phaseMargin = 180.0 + phCross
            }
        }

        val bandwidth = if (cutoffLow != null && cutoffHigh != null && cutoffHigh > cutoffLow) {
            cutoffHigh - cutoffLow
        } else {
            cutoffHigh ?: cutoffLow
        }

        // High-frequency asymptotic slope from upper 25% of sweep points
        val slope = if (points.size >= 4) {
            val idxStart = (points.size * 3 / 4).coerceAtMost(points.lastIndex - 1)
            val dDec = log10(freqs.last().coerceAtLeast(1e-6) / freqs[idxStart].coerceAtLeast(1e-6))
            if (dDec > 0.05) (magsDb.last() - magsDb[idxStart]) / dDec else null
        } else null

        return BodeNodeSummary(
            nodeId = nodeId,
            dcGainDb = dcGainDb,
            peakGainDb = peakGainDb,
            peakFreqHz = peakFreqHz,
            cutoffLowHz = cutoffLow,
            cutoffHighHz = cutoffHigh,
            bandwidthHz = bandwidth,
            phaseAtCutoffDeg = phaseAtCutoff,
            phaseMarginDeg = phaseMargin,
            minPhaseDeg = phasesDeg.minOrNull() ?: 0.0,
            maxPhaseDeg = phasesDeg.maxOrNull() ?: 0.0,
            highFreqSlopeDbPerDec = slope
        )
    }

    fun sampleAtCursor(
        points: List<AcFrequencyPoint>,
        cursorFrac: Float,
        ch1Node: Int,
        ch2Node: Int
    ): BodeCursorSample? {
        if (points.isEmpty()) return null
        val frac = cursorFrac.coerceIn(0f, 1f).toDouble()
        val pos = frac * (points.size - 1)
        val i0 = floor(pos).toInt().coerceIn(0, points.lastIndex)
        val i1 = ceil(pos).toInt().coerceIn(0, points.lastIndex)
        val t = (pos - i0).coerceIn(0.0, 1.0)

        val p0 = points[i0]
        val p1 = points[i1]
        val freq = if (i0 == i1) p0.frequencyHz else logInterpFreq(p0.frequencyHz, p1.frequencyHz, t)

        fun lerp(a: Double, b: Double): Double = a + t * (b - a)

        val ch1Db = lerp(p0.nodeMagnitudesDb[ch1Node] ?: -120.0, p1.nodeMagnitudesDb[ch1Node] ?: -120.0)
        val ch1V = lerp(p0.nodeVoltagesMag[ch1Node] ?: 0.0, p1.nodeVoltagesMag[ch1Node] ?: 0.0)
        val ch1Ph = lerp(p0.nodePhasesDeg[ch1Node] ?: 0.0, p1.nodePhasesDeg[ch1Node] ?: 0.0)

        val hasCh2 = ch2Node > 0
        return BodeCursorSample(
            frequencyHz = freq,
            ch1MagDb = ch1Db,
            ch1MagV = ch1V,
            ch1PhaseDeg = ch1Ph,
            ch2MagDb = if (hasCh2) lerp(p0.nodeMagnitudesDb[ch2Node] ?: -120.0, p1.nodeMagnitudesDb[ch2Node] ?: -120.0) else null,
            ch2MagV = if (hasCh2) lerp(p0.nodeVoltagesMag[ch2Node] ?: 0.0, p1.nodeVoltagesMag[ch2Node] ?: 0.0) else null,
            ch2PhaseDeg = if (hasCh2) lerp(p0.nodePhasesDeg[ch2Node] ?: 0.0, p1.nodePhasesDeg[ch2Node] ?: 0.0) else null
        )
    }

    private fun logInterpFreq(f1: Double, f2: Double, frac: Double): Double {
        val l1 = log10(f1.coerceAtLeast(1e-6))
        val l2 = log10(f2.coerceAtLeast(1e-6))
        return 10.0.pow(l1 + frac * (l2 - l1))
    }
}
