package com.example.domain.calculators

import com.example.simulation.LinearAlgebra
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

enum class ThdInputMode(val label: String) {
    PERCENT_OF_H1("% of H1"),
    ABSOLUTE_RMS("Abs RMS")
}

enum class SpectrumScaleMode(val label: String) {
    PERCENT_H1("% H1"),
    MAGNITUDE_RMS("RMS Mag"),
    DECIBELS("dBc")
}

data class HarmonicComponentResult(
    val order: Int,
    val frequencyHz: Double,
    val rmsMagnitude: Double,
    val percentOfH1: Double,
    val dbRelative: Double,
    val kFactorContribution: Double
)

data class ThdSpectrumPreset(
    val id: String,
    val name: String,
    val fundamentalHz: Double,
    val fundamentalRms: Double,
    val displacementPf: Double,
    val harmonicPercentMap: Map<Int, Double>
)

data class ThdAnalysisResult(
    val fundamentalHz: Double,
    val fundamentalRms: Double,
    val totalRms: Double,
    val harmonicRms: Double,
    val thdFPercent: Double,
    val thdRPercent: Double,
    val distortionFactor: Double,
    val displacementPf: Double,
    val truePowerFactor: Double,
    val crestFactor: Double,
    val peakValue: Double,
    val kFactor: Double,
    val ieee519VoltageCompliant: Boolean,
    val ieee519MaxHarmonicPct: Double,
    val harmonics: List<HarmonicComponentResult>,
    val waveformCyclePoints: List<Pair<Double, Double>>,
    val fundamentalCyclePoints: List<Pair<Double, Double>>,
    val fftFrequenciesHz: List<Double>,
    val fftMagnitudesRms: List<Double>,
    val fftDominantHz: Double
)

object ThdSpectrumEngine {

    val harmonicOrders: List<Int> = (2..11).toList()

    val presets: List<ThdSpectrumPreset> = listOf(
        ThdSpectrumPreset(
            id = "pure_sine",
            name = "Pure Sine",
            fundamentalHz = 50.0,
            fundamentalRms = 230.0,
            displacementPf = 1.0,
            harmonicPercentMap = emptyMap()
        ),
        ThdSpectrumPreset(
            id = "vfd_6pulse",
            name = "6-Pulse VFD",
            fundamentalHz = 50.0,
            fundamentalRms = 100.0,
            displacementPf = 0.96,
            harmonicPercentMap = mapOf(5 to 23.0, 7 to 11.0, 11 to 8.0)
        ),
        ThdSpectrumPreset(
            id = "smps_1ph",
            name = "1φ SMPS / PC",
            fundamentalHz = 50.0,
            fundamentalRms = 10.0,
            displacementPf = 0.99,
            harmonicPercentMap = mapOf(3 to 72.0, 5 to 48.0, 7 to 26.0, 9 to 12.0, 11 to 6.0)
        ),
        ThdSpectrumPreset(
            id = "led_bank",
            name = "LED Driver",
            fundamentalHz = 50.0,
            fundamentalRms = 16.0,
            displacementPf = 0.94,
            harmonicPercentMap = mapOf(3 to 18.0, 5 to 11.0, 7 to 7.0, 9 to 4.5, 11 to 2.5)
        ),
        ThdSpectrumPreset(
            id = "square_wave",
            name = "Square Wave",
            fundamentalHz = 1000.0,
            fundamentalRms = 5.0,
            displacementPf = 1.0,
            harmonicPercentMap = mapOf(
                3 to 100.0 / 3.0,
                5 to 100.0 / 5.0,
                7 to 100.0 / 7.0,
                9 to 100.0 / 9.0,
                11 to 100.0 / 11.0
            )
        ),
        ThdSpectrumPreset(
            id = "half_wave",
            name = "Half-Wave Rect",
            fundamentalHz = 50.0,
            fundamentalRms = 230.0,
            displacementPf = 0.95,
            harmonicPercentMap = mapOf(2 to 42.4, 4 to 8.5, 6 to 3.6, 8 to 2.0, 10 to 1.2)
        )
    )

    fun analyze(
        fundamentalHz: Double,
        fundamentalRms: Double,
        harmonicInputs: Map<Int, Double>,
        inputMode: ThdInputMode,
        displacementPf: Double = 0.98
    ): ThdAnalysisResult {
        val f1 = fundamentalHz.coerceIn(0.1, 1e6)
        val h1 = fundamentalRms.coerceAtLeast(1e-6)
        val dPf = displacementPf.coerceIn(0.05, 1.0)

        val rmsByOrder = harmonicOrders.associateWith { order ->
            val raw = (harmonicInputs[order] ?: 0.0).coerceAtLeast(0.0)
            when (inputMode) {
                ThdInputMode.PERCENT_OF_H1 -> h1 * (raw / 100.0)
                ThdInputMode.ABSOLUTE_RMS -> raw
            }
        }

        val harmonicSqSum = rmsByOrder.values.sumOf { it * it }
        val harmonicRms = sqrt(harmonicSqSum)
        val totalRms = sqrt(h1 * h1 + harmonicSqSum).coerceAtLeast(1e-9)

        val thdFPercent = (harmonicRms / h1) * 100.0
        val thdRPercent = (harmonicRms / totalRms) * 100.0
        val distortionFactor = 1.0 / sqrt(1.0 + (thdFPercent / 100.0) * (thdFPercent / 100.0))
        val truePowerFactor = (dPf * distortionFactor).coerceIn(0.0, 1.0)

        val kFactor = ((h1 / totalRms) * (h1 / totalRms)) + harmonicOrders.sumOf { order ->
            val ratio = (rmsByOrder[order] ?: 0.0) / totalRms
            order * order * ratio * ratio
        }

        val harmonicResults = harmonicOrders.map { order ->
            val mag = rmsByOrder[order] ?: 0.0
            val pct = (mag / h1) * 100.0
            val db = if (mag > 1e-12) 20.0 * log10(mag / h1) else -120.0
            val ratio = mag / totalRms
            HarmonicComponentResult(
                order = order,
                frequencyHz = f1 * order,
                rmsMagnitude = mag,
                percentOfH1 = pct,
                dbRelative = db.coerceAtLeast(-120.0),
                kFactorContribution = order * order * ratio * ratio
            )
        }

        val maxIndivPct = harmonicResults.maxOfOrNull { it.percentOfH1 } ?: 0.0
        val ieeeCompliant = thdFPercent <= 5.0 && maxIndivPct <= 3.0

        // Synthesize 2 cycles for crisp time-domain waveform comparison
        val waveCount = 160
        val wavePoints = ArrayList<Pair<Double, Double>>(waveCount + 1)
        val fundPoints = ArrayList<Pair<Double, Double>>(waveCount + 1)
        val periodSec = 1.0 / f1
        val sqrt2 = sqrt(2.0)
        var peakVal = 0.0
        for (i in 0..waveCount) {
            val phaseCycles = 2.0 * i / waveCount
            val angle = 2.0 * PI * phaseCycles
            val fVal = sqrt2 * h1 * sin(angle)
            var totalVal = fVal
            for (order in harmonicOrders) {
                val mag = rmsByOrder[order] ?: 0.0
                if (mag > 0.0) {
                    totalVal += sqrt2 * mag * sin(order * angle)
                }
            }
            peakVal = max(peakVal, abs(totalVal))
            val tMs = phaseCycles * periodSec * 1000.0
            wavePoints.add(tMs to totalVal)
            fundPoints.add(tMs to fVal)
        }
        val crestFactor = peakVal / totalRms

        // Synthesize 512 coherent samples over 8 cycles and run Radix-2 Cooley-Tukey FFT
        val fftN = 512
        val fftCycles = 8.0
        val fftSampleRate = fftN * f1 / fftCycles
        val fftSamples = ArrayList<Double>(fftN)
        for (i in 0 until fftN) {
            val angle = 2.0 * PI * fftCycles * i / fftN
            var y = sqrt2 * h1 * sin(angle)
            for (order in harmonicOrders) {
                val mag = rmsByOrder[order] ?: 0.0
                if (mag > 0.0) {
                    y += sqrt2 * mag * sin(order * angle)
                }
            }
            fftSamples.add(y)
        }
        val fft = LinearAlgebra.computeFft(fftSamples, fftSampleRate)
        val fftMagsRms = fft.magnitudes.map { it / sqrt2 }

        return ThdAnalysisResult(
            fundamentalHz = f1,
            fundamentalRms = h1,
            totalRms = totalRms,
            harmonicRms = harmonicRms,
            thdFPercent = thdFPercent,
            thdRPercent = thdRPercent,
            distortionFactor = distortionFactor,
            displacementPf = dPf,
            truePowerFactor = truePowerFactor,
            crestFactor = crestFactor,
            peakValue = peakVal,
            kFactor = kFactor,
            ieee519VoltageCompliant = ieeeCompliant,
            ieee519MaxHarmonicPct = maxIndivPct,
            harmonics = harmonicResults,
            waveformCyclePoints = wavePoints,
            fundamentalCyclePoints = fundPoints,
            fftFrequenciesHz = fft.frequenciesHz,
            fftMagnitudesRms = fftMagsRms,
            fftDominantHz = if (fft.fundamentalHz > 0.0) fft.fundamentalHz else f1
        )
    }

    /**
     * Extracts fundamental frequency, fundamental RMS, and H2..H11 harmonic %
     * from an active transient simulation trace using Radix-2 FFT.
     */
    fun extractHarmonicsFromTransient(
        samples: List<Double>,
        sampleRateHz: Double
    ): Triple<Double, Double, Map<Int, Double>> {
        if (samples.size < 16 || sampleRateHz <= 0.0) {
            return Triple(50.0, 1.0, emptyMap())
        }
        val fft = LinearAlgebra.computeFft(samples, sampleRateHz)
        if (fft.magnitudes.size < 4 || fft.fundamentalHz <= 0.0) {
            return Triple(50.0, 1.0, emptyMap())
        }
        val fundIdx = fft.frequenciesHz.indices.drop(1).maxByOrNull { fft.magnitudes[it] } ?: 1
        val fundPeak = fft.magnitudes[fundIdx].coerceAtLeast(1e-6)
        val fundRms = fundPeak / sqrt(2.0)
        val extracted = mutableMapOf<Int, Double>()
        for (order in harmonicOrders) {
            val targetBin = fundIdx * order
            if (targetBin < fft.magnitudes.size) {
                val windowLo = (targetBin - 1).coerceAtLeast(1)
                val windowHi = (targetBin + 1).coerceAtMost(fft.magnitudes.lastIndex)
                val peakBin = (windowLo..windowHi).maxOf { fft.magnitudes[it] }
                val pct = ((peakBin / fundPeak) * 100.0).coerceIn(0.0, 200.0)
                if (pct >= 0.05) {
                    extracted[order] = ((pct * 10.0).toInt()) / 10.0
                }
            }
        }
        return Triple(fft.fundamentalHz, fundRms, extracted)
    }

    fun formatCompact(value: Double, decimals: Int = 2): String {
        val pattern = "%.${decimals}f"
        return String.format(java.util.Locale.US, pattern, value)
    }
}
