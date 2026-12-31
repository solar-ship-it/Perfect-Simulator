package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

object RlcTransientEngine {

    enum class RlcLabMode(val label: String) {
        RC_STEP("RC Step"),
        RL_STEP("RL Step"),
        RLC_RESONANCE("RLC Step & Res.")
    }

    data class WaveSample(val tSec: Double, val primary: Double, val secondary: Double)

    data class RcPreset(val id: String, val label: String, val rOhm: Double, val cUf: Double, val vStep: Double, val charging: Boolean = true)
    data class RlPreset(val id: String, val label: String, val rOhm: Double, val lMh: Double, val vStep: Double)
    data class RlcPreset(val id: String, val label: String, val rOhm: Double, val lMh: Double, val cUf: Double, val vStep: Double, val isParallel: Boolean = false)

    data class RcResult(
        val isValid: Boolean,
        val tauSec: Double = 0.0,
        val settle5TauSec: Double = 0.0,
        val cutoffHz: Double = 0.0,
        val iPeakA: Double = 0.0,
        val energyJ: Double = 0.0,
        val samples: List<WaveSample> = emptyList(),
        val warning: String = ""
    )

    data class RlResult(
        val isValid: Boolean,
        val tauSec: Double = 0.0,
        val settle5TauSec: Double = 0.0,
        val cutoffHz: Double = 0.0,
        val iSteadyA: Double = 0.0,
        val energyJ: Double = 0.0,
        val samples: List<WaveSample> = emptyList(),
        val warning: String = ""
    )

    data class RlcResult(
        val isValid: Boolean,
        val f0Hz: Double = 0.0,
        val omega0: Double = 0.0,
        val alpha: Double = 0.0,
        val zeta: Double = 0.0,
        val qFactor: Double = 0.0,
        val bandwidthHz: Double = 0.0,
        val dampingRegime: String = "",
        val overshootPct: Double = 0.0,
        val peakTimeSec: Double = 0.0,
        val settleTimeSec: Double = 0.0,
        val samples: List<WaveSample> = emptyList(),
        val warning: String = ""
    )

    val rcPresets = listOf(
        RcPreset("rc_1k_10u", "1kΩ • 10µF (τ=10ms)", 1000.0, 10.0, 5.0, true),
        RcPreset("rc_10k_100u", "10kΩ • 100µF (τ=1s)", 10_000.0, 100.0, 12.0, true),
        RcPreset("rc_220_470u", "220Ω • 470µF Disch.", 220.0, 470.0, 5.0, false),
        RcPreset("rc_4k7_1u", "4.7kΩ • 1µF Debounce", 4700.0, 1.0, 3.3, true)
    )

    val rlPresets = listOf(
        RlPreset("rl_10_100m", "10Ω • 100mH (12V)", 10.0, 100.0, 12.0),
        RlPreset("rl_100_50m", "100Ω • 50mH Relay", 100.0, 50.0, 24.0),
        RlPreset("rl_4_22m", "4Ω • 22mH Motor Coil", 4.0, 22.0, 12.0),
        RlPreset("rl_50_10m", "50Ω • 10mH Choke", 50.0, 10.0, 5.0)
    )

    val rlcPresets = listOf(
        RlcPreset("rlc_under", "Underdamped (ζ=0.25)", 25.0, 10.0, 4.0, 5.0, false),
        RlcPreset("rlc_crit", "Critical (ζ=1.0)", 100.0, 10.0, 4.0, 5.0, false),
        RlcPreset("rlc_over", "Overdamped (ζ=2.0)", 200.0, 10.0, 4.0, 5.0, false),
        RlcPreset("rlc_tank", "Parallel Tank 10kHz", 2000.0, 1.0, 0.253, 5.0, true)
    )

    fun computeRc(rOhm: Double, cUf: Double, vStep: Double, charging: Boolean): RcResult {
        if (rOhm <= 0.0 || cUf <= 0.0 || vStep <= 0.0) {
            return RcResult(isValid = false, warning = "Enter positive values for R, C, and step voltage.")
        }
        val cF = cUf * 1e-6
        val tau = rOhm * cF
        val fc = 1.0 / (2.0 * PI * tau)
        val iPeak = vStep / rOhm
        val energy = 0.5 * cF * vStep * vStep
        val tMax = tau * 6.0
        val count = 80
        val samples = (0..count).map { i ->
            val t = tMax * i / count.toDouble()
            val e = exp(-t / tau)
            val vC = if (charging) vStep * (1.0 - e) else vStep * e
            val iA = if (charging) iPeak * e else -iPeak * e
            WaveSample(t, vC, iA)
        }
        return RcResult(
            isValid = true,
            tauSec = tau,
            settle5TauSec = tau * 5.0,
            cutoffHz = fc,
            iPeakA = iPeak,
            energyJ = energy,
            samples = samples
        )
    }

    fun computeRl(rOhm: Double, lMh: Double, vStep: Double): RlResult {
        if (rOhm <= 0.0 || lMh <= 0.0 || vStep <= 0.0) {
            return RlResult(isValid = false, warning = "Enter positive values for R, L, and step voltage.")
        }
        val lH = lMh * 1e-3
        val tau = lH / rOhm
        val fc = rOhm / (2.0 * PI * lH)
        val iSteady = vStep / rOhm
        val energy = 0.5 * lH * iSteady * iSteady
        val tMax = tau * 6.0
        val count = 80
        val samples = (0..count).map { i ->
            val t = tMax * i / count.toDouble()
            val e = exp(-t / tau)
            WaveSample(t, iSteady * (1.0 - e), vStep * e)
        }
        val warn = if (iSteady > 5.0) "High steady-state current (${formatNum(iSteady, 1)} A): ensure coil & flyback diode ratings." else ""
        return RlResult(
            isValid = true,
            tauSec = tau,
            settle5TauSec = tau * 5.0,
            cutoffHz = fc,
            iSteadyA = iSteady,
            energyJ = energy,
            samples = samples,
            warning = warn
        )
    }

    fun computeRlc(rOhm: Double, lMh: Double, cUf: Double, vStep: Double, isParallel: Boolean): RlcResult {
        if (rOhm <= 0.0 || lMh <= 0.0 || cUf <= 0.0 || vStep <= 0.0) {
            return RlcResult(isValid = false, warning = "Enter positive values for R, L, C, and step voltage.")
        }
        val lH = lMh * 1e-3
        val cF = cUf * 1e-6
        val omega0 = 1.0 / sqrt(lH * cF)
        val f0 = omega0 / (2.0 * PI)
        val alpha = if (isParallel) 1.0 / (2.0 * rOhm * cF) else rOhm / (2.0 * lH)
        val zeta = alpha / omega0
        val qFactor = if (zeta > 0.0) 1.0 / (2.0 * zeta) else Double.POSITIVE_INFINITY
        val bwHz = if (qFactor.isFinite() && qFactor > 0.0) f0 / qFactor else 0.0

        val period0 = 1.0 / f0
        val regime: String
        val overshootPct: Double
        val peakTimeSec: Double
        val settleTimeSec: Double
        val tMax: Double

        when {
            zeta < 0.995 -> {
                regime = "Underdamped"
                val root = sqrt(1.0 - zeta * zeta)
                val omegaD = omega0 * root
                overshootPct = 100.0 * exp(-PI * zeta / root)
                peakTimeSec = PI / omegaD
                settleTimeSec = 4.0 / alpha
                tMax = (settleTimeSec * 1.25).coerceIn(2.0 * period0, 12.0 * period0)
            }
            zeta <= 1.005 -> {
                regime = "Critically Damped"
                overshootPct = 0.0
                peakTimeSec = 0.0
                settleTimeSec = 5.83 / omega0
                tMax = settleTimeSec * 1.35
            }
            else -> {
                regime = "Overdamped"
                overshootPct = 0.0
                peakTimeSec = 0.0
                val root = sqrt(alpha * alpha - omega0 * omega0)
                val slowPole = (alpha - root).coerceAtLeast(1e-6)
                settleTimeSec = 4.0 / slowPole
                tMax = settleTimeSec * 1.25
            }
        }

        val count = 100
        val samples = (0..count).map { i ->
            val t = tMax * i / count.toDouble()
            val y = when {
                zeta < 0.995 -> {
                    val omegaD = omega0 * sqrt(1.0 - zeta * zeta)
                    1.0 - exp(-alpha * t) * (cos(omegaD * t) + (alpha / omegaD) * sin(omegaD * t))
                }
                zeta <= 1.005 -> 1.0 - exp(-omega0 * t) * (1.0 + omega0 * t)
                else -> {
                    val root = sqrt(alpha * alpha - omega0 * omega0)
                    val s1 = -alpha + root
                    val s2 = -alpha - root
                    1.0 - (s2 * exp(s1 * t) - s1 * exp(s2 * t)) / (s2 - s1)
                }
            }
            WaveSample(t, y * vStep, vStep)
        }

        val warn = when {
            overshootPct > 50.0 -> "Severe ringing (${formatNum(overshootPct, 0)}% overshoot): add series damping or snubber resistance."
            overshootPct > 20.0 -> "Noticeable overshoot (${formatNum(overshootPct, 1)}%): consider increasing damping toward ζ = 0.707."
            else -> ""
        }

        return RlcResult(
            isValid = true,
            f0Hz = f0,
            omega0 = omega0,
            alpha = alpha,
            zeta = zeta,
            qFactor = qFactor,
            bandwidthHz = bwHz,
            dampingRegime = regime,
            overshootPct = overshootPct,
            peakTimeSec = peakTimeSec,
            settleTimeSec = settleTimeSec,
            samples = samples,
            warning = warn
        )
    }

    fun formatTime(sec: Double): String = when {
        !sec.isFinite() || sec <= 0.0 -> "0 s"
        sec >= 1.0 -> "${formatNum(sec, 2)} s"
        sec >= 1e-3 -> "${formatNum(sec * 1e3, 2)} ms"
        sec >= 1e-6 -> "${formatNum(sec * 1e6, 1)} µs"
        else -> "${formatNum(sec * 1e9, 1)} ns"
    }

    fun formatFreq(hz: Double): String = when {
        !hz.isFinite() || hz <= 0.0 -> "0 Hz"
        hz >= 1e6 -> "${formatNum(hz / 1e6, 2)} MHz"
        hz >= 1e3 -> "${formatNum(hz / 1e3, 2)} kHz"
        else -> "${formatNum(hz, 1)} Hz"
    }

    fun formatEnergy(joules: Double): String = when {
        !joules.isFinite() -> "—"
        joules >= 1.0 -> "${formatNum(joules, 2)} J"
        joules >= 1e-3 -> "${formatNum(joules * 1e3, 2)} mJ"
        else -> "${formatNum(joules * 1e6, 1)} µJ"
    }

    fun formatNum(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return "—"
        if (decimals == 0 || (floor(value) == value && decimals <= 2)) {
            return if (value >= 100.0 || decimals == 0) String.format(Locale.US, "%.0f", value)
            else String.format(Locale.US, "%.${decimals}f", value).trimEnd('0').trimEnd('.')
        }
        return String.format(Locale.US, "%.${decimals}f", value).trimEnd('0').trimEnd('.')
    }
}
