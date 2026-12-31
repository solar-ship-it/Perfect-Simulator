package com.example.domain.calculators

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

object Analog555LedOpAmpEngine {

    // Standard E12 and E24 resistor decade series
    private val e12Series = listOf(1.0, 1.2, 1.5, 1.8, 2.2, 2.7, 3.3, 3.9, 4.7, 5.6, 6.8, 8.2)
    private val e24Series = listOf(
        1.0, 1.1, 1.2, 1.3, 1.5, 1.6, 1.8, 2.0, 2.2, 2.4, 2.7, 3.0,
        3.3, 3.6, 3.9, 4.3, 4.7, 5.1, 5.6, 6.2, 6.8, 7.5, 8.2, 9.1
    )
    private val standardWattages = listOf(0.125, 0.25, 0.5, 1.0, 2.0, 5.0, 10.0)

    enum class TimerMode(val label: String) {
        ASTABLE("Astable (Oscillator)"),
        MONOSTABLE("Monostable (One-Shot)")
    }

    data class TimerPreset(
        val id: String,
        val label: String,
        val mode: TimerMode,
        val r1Ohm: Double,
        val r2Ohm: Double,
        val cMicroF: Double
    )

    data class TimerAstableResult(
        val tHighSec: Double,
        val tLowSec: Double,
        val periodSec: Double,
        val frequencyHz: Double,
        val dutyCyclePct: Double,
        val isValid: Boolean
    )

    data class TimerMonostableResult(
        val pulseWidthSec: Double,
        val maxTriggerHz: Double,
        val isValid: Boolean
    )

    data class LedPreset(
        val id: String,
        val label: String,
        val supplyV: Double,
        val ledVf: Double,
        val ledIfMa: Double,
        val ledsInSeries: Int,
        val parallelStrings: Int
    )

    data class LedResult(
        val totalVf: Double,
        val dropV: Double,
        val exactResistorOhm: Double,
        val nearestE12Ohm: Double,
        val nearestE24Ohm: Double,
        val actualIfMaWithE12: Double,
        val resistorPowerMw: Double,
        val recommendedWattageW: Double,
        val totalCurrentMa: Double,
        val efficiencyPct: Double,
        val isValid: Boolean,
        val warning: String = ""
    )

    enum class OpAmpTopology(val label: String, val formula: String) {
        NON_INVERTING("Non-Inverting", "Av = 1 + Rf / Rin"),
        INVERTING("Inverting", "Av = −Rf / Rin"),
        DIFFERENTIAL("Differential", "Vout = (Rf / Rin) · (V2 − V1)"),
        FOLLOWER("Voltage Follower", "Av = 1 (Unity Buffer)")
    }

    data class OpAmpPreset(
        val id: String,
        val label: String,
        val topology: OpAmpTopology,
        val rInOhm: Double,
        val rFbOhm: Double,
        val vIn1: Double,
        val vIn2: Double,
        val vRailPos: Double,
        val vRailNeg: Double
    )

    data class OpAmpResult(
        val gainLinear: Double,
        val gainDb: Double,
        val vOutIdeal: Double,
        val vOutClamped: Double,
        val isClipped: Boolean,
        val inputImpedanceOhm: Double?,
        val phaseShiftDeg: Int,
        val isValid: Boolean
    )

    val timerPresets: List<TimerPreset> = listOf(
        TimerPreset("blink_1hz", "1 Hz Blink", TimerMode.ASTABLE, 1000.0, 6800.0, 100.0),
        TimerPreset("pwm_500hz", "500 Hz PWM", TimerMode.ASTABLE, 1000.0, 10000.0, 0.14),
        TimerPreset("tone_1khz", "1 kHz Tone", TimerMode.ASTABLE, 1000.0, 6800.0, 0.1),
        TimerPreset("ir_38khz", "38 kHz IR", TimerMode.ASTABLE, 1000.0, 1400.0, 0.01),
        TimerPreset("debounce_100ms", "100 ms Pulse", TimerMode.MONOSTABLE, 9100.0, 0.0, 10.0),
        TimerPreset("delay_10s", "10 s Delay", TimerMode.MONOSTABLE, 91000.0, 0.0, 100.0),
        TimerPreset("watchdog_60s", "60 s Watchdog", TimerMode.MONOSTABLE, 545000.0, 0.0, 100.0)
    )

    val ledPresets: List<LedPreset> = listOf(
        LedPreset("red_5v", "Red 5V", 5.0, 2.0, 15.0, 1, 1),
        LedPreset("green_12v", "Green 12V", 12.0, 2.1, 20.0, 1, 1),
        LedPreset("white_12v_3", "White 12V ×3", 12.0, 3.2, 20.0, 3, 1),
        LedPreset("blue_3v3", "Blue 3.3V", 3.3, 2.9, 10.0, 1, 1),
        LedPreset("uv_5v", "UV 5V 20mA", 5.0, 3.4, 20.0, 1, 1),
        LedPreset("ir_5v_50", "IR 5V 50mA", 5.0, 1.4, 50.0, 1, 1),
        LedPreset("strip_24v", "24V ×5 ×2", 24.0, 3.2, 20.0, 5, 2)
    )

    val opAmpPresets: List<OpAmpPreset> = listOf(
        OpAmpPreset("non_inv_11", "×11 Preamp", OpAmpTopology.NON_INVERTING, 1000.0, 10000.0, 0.5, 0.0, 12.0, -12.0),
        OpAmpPreset("inv_10", "×−10 Inv", OpAmpTopology.INVERTING, 1000.0, 10000.0, 0.4, 0.0, 12.0, -12.0),
        OpAmpPreset("inv_1", "×−1 Phase Flip", OpAmpTopology.INVERTING, 10000.0, 10000.0, 2.0, 0.0, 12.0, -12.0),
        OpAmpPreset("audio_2x", "×2 Audio", OpAmpTopology.NON_INVERTING, 10000.0, 10000.0, 1.2, 0.0, 5.0, 0.0),
        OpAmpPreset("sensor_100x", "×100 Sensor", OpAmpTopology.NON_INVERTING, 1000.0, 99000.0, 0.05, 0.0, 5.0, 0.0),
        OpAmpPreset("diff_sensor", "Diff ×10", OpAmpTopology.DIFFERENTIAL, 10000.0, 100000.0, 1.0, 1.25, 12.0, -12.0),
        OpAmpPreset("buffer", "×1 Buffer", OpAmpTopology.FOLLOWER, 1000.0, 0.0, 2.5, 0.0, 5.0, 0.0)
    )

    fun computeAstable(r1Ohm: Double, r2Ohm: Double, cMicroF: Double): TimerAstableResult {
        if (r1Ohm <= 0.0 || r2Ohm <= 0.0 || cMicroF <= 0.0) {
            return TimerAstableResult(0.0, 0.0, 0.0, 0.0, 0.0, false)
        }
        val cFarad = cMicroF * 1e-6
        val ln2 = 0.69314718056
        val tHigh = ln2 * (r1Ohm + r2Ohm) * cFarad
        val tLow = ln2 * r2Ohm * cFarad
        val period = tHigh + tLow
        val freq = 1.0 / period
        val duty = (tHigh / period) * 100.0
        return TimerAstableResult(tHigh, tLow, period, freq, duty, true)
    }

    fun computeMonostable(rOhm: Double, cMicroF: Double): TimerMonostableResult {
        if (rOhm <= 0.0 || cMicroF <= 0.0) {
            return TimerMonostableResult(0.0, 0.0, false)
        }
        val cFarad = cMicroF * 1e-6
        val pulseWidth = 1.1 * rOhm * cFarad
        return TimerMonostableResult(pulseWidth, 1.0 / pulseWidth, true)
    }

    fun computeLedResistor(
        supplyV: Double,
        ledVf: Double,
        ledIfMa: Double,
        ledsInSeries: Int,
        parallelStrings: Int
    ): LedResult {
        val series = max(1, ledsInSeries)
        val strings = max(1, parallelStrings)
        if (supplyV <= 0.0 || ledVf <= 0.0 || ledIfMa <= 0.0) {
            return LedResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, false, "Enter positive values.")
        }
        val totalVf = ledVf * series
        val dropV = supplyV - totalVf
        if (dropV <= 0.0) {
            return LedResult(
                totalVf = totalVf,
                dropV = dropV,
                exactResistorOhm = 0.0,
                nearestE12Ohm = 0.0,
                nearestE24Ohm = 0.0,
                actualIfMaWithE12 = 0.0,
                resistorPowerMw = 0.0,
                recommendedWattageW = 0.0,
                totalCurrentMa = 0.0,
                efficiencyPct = 0.0,
                isValid = false,
                warning = "Supply (${formatNum(supplyV)} V) must exceed LED chain Vf (${formatNum(totalVf)} V)."
            )
        }
        val iTotalStringMa = ledIfMa * strings
        val iTotalA = iTotalStringMa / 1000.0
        val exactR = dropV / iTotalA
        val e12 = nearestStandardValue(exactR, e12Series, preferCeiling = true)
        val e24 = nearestStandardValue(exactR, e24Series, preferCeiling = true)
        val actualIfPerStringMa = ((dropV / e12) * 1000.0) / strings
        val powerW = (dropV * dropV) / exactR
        val powerMw = powerW * 1000.0
        val recWatt = standardWattages.firstOrNull { it >= powerW * 2.0 } ?: 10.0
        val efficiency = (totalVf / supplyV) * 100.0
        val warning = when {
            strings > 1 -> "Using one shared resistor for parallel LED strings risks current hogging; prefer 1 resistor per string."
            powerW > 0.5 -> "High resistor dissipation (${formatNum(powerMw)} mW). Consider higher wattage or more LEDs in series."
            else -> ""
        }
        return LedResult(
            totalVf = totalVf,
            dropV = dropV,
            exactResistorOhm = exactR,
            nearestE12Ohm = e12,
            nearestE24Ohm = e24,
            actualIfMaWithE12 = actualIfPerStringMa,
            resistorPowerMw = powerMw,
            recommendedWattageW = recWatt,
            totalCurrentMa = iTotalStringMa,
            efficiencyPct = efficiency,
            isValid = true,
            warning = warning
        )
    }

    fun computeOpAmp(
        topology: OpAmpTopology,
        rInOhm: Double,
        rFbOhm: Double,
        vIn1: Double,
        vIn2: Double,
        vRailPos: Double,
        vRailNeg: Double
    ): OpAmpResult {
        if (vRailPos <= vRailNeg) {
            return OpAmpResult(0.0, 0.0, 0.0, 0.0, false, null, 0, false)
        }
        val gain: Double
        val vOutIdeal: Double
        val zIn: Double?
        val phase: Int

        when (topology) {
            OpAmpTopology.NON_INVERTING -> {
                if (rInOhm <= 0.0 || rFbOhm < 0.0) return OpAmpResult(0.0, 0.0, 0.0, 0.0, false, null, 0, false)
                gain = 1.0 + (rFbOhm / rInOhm)
                vOutIdeal = gain * vIn1
                zIn = null // ~MΩ / GΩ ideal high-Z
                phase = 0
            }
            OpAmpTopology.INVERTING -> {
                if (rInOhm <= 0.0 || rFbOhm < 0.0) return OpAmpResult(0.0, 0.0, 0.0, 0.0, false, null, 180, false)
                gain = -(rFbOhm / rInOhm)
                vOutIdeal = gain * vIn1
                zIn = rInOhm
                phase = 180
            }
            OpAmpTopology.DIFFERENTIAL -> {
                if (rInOhm <= 0.0 || rFbOhm < 0.0) return OpAmpResult(0.0, 0.0, 0.0, 0.0, false, null, 0, false)
                gain = rFbOhm / rInOhm
                vOutIdeal = gain * (vIn2 - vIn1)
                zIn = rInOhm
                phase = 0
            }
            OpAmpTopology.FOLLOWER -> {
                gain = 1.0
                vOutIdeal = vIn1
                zIn = null
                phase = 0
            }
        }
        val gainMag = abs(gain)
        val gainDb = if (gainMag > 1e-12) 20.0 * log10(gainMag) else -120.0
        val clamped = vOutIdeal.coerceIn(vRailNeg, vRailPos)
        val clipped = vOutIdeal > vRailPos + 1e-9 || vOutIdeal < vRailNeg - 1e-9
        return OpAmpResult(
            gainLinear = gain,
            gainDb = gainDb,
            vOutIdeal = vOutIdeal,
            vOutClamped = clamped,
            isClipped = clipped,
            inputImpedanceOhm = zIn,
            phaseShiftDeg = phase,
            isValid = true
        )
    }

    fun nearestStandardValue(target: Double, series: List<Double>, preferCeiling: Boolean = true): Double {
        if (target <= 0.0) return 0.0
        val exponent = kotlin.math.floor(log10(target))
        val scale = 10.0.pow(exponent)
        val candidates = buildList {
            for (expOffset in -1..1) {
                val mult = 10.0.pow(exponent + expOffset)
                series.forEach { add(it * mult) }
            }
        }.sorted()
        return if (preferCeiling) {
            candidates.firstOrNull { it >= target * 0.999 } ?: candidates.last()
        } else {
            candidates.minByOrNull { abs(it - target) } ?: target
        }
    }

    fun formatDuration(seconds: Double): String = when {
        seconds <= 0.0 -> "0 s"
        seconds < 1e-6 -> "${formatNum(seconds * 1e9)} ns"
        seconds < 1e-3 -> "${formatNum(seconds * 1e6)} µs"
        seconds < 1.0 -> "${formatNum(seconds * 1e3)} ms"
        seconds < 60.0 -> "${formatNum(seconds)} s"
        else -> "${formatNum(seconds / 60.0)} min"
    }

    fun formatFreq(hz: Double): String = when {
        hz <= 0.0 -> "0 Hz"
        hz >= 1e6 -> "${formatNum(hz / 1e6)} MHz"
        hz >= 1e3 -> "${formatNum(hz / 1e3)} kHz"
        else -> "${formatNum(hz)} Hz"
    }

    fun formatOhm(ohm: Double): String = when {
        ohm <= 0.0 -> "0 Ω"
        ohm >= 1e6 -> "${formatNum(ohm / 1e6)} MΩ"
        ohm >= 1e3 -> "${formatNum(ohm / 1e3)} kΩ"
        else -> "${formatNum(ohm)} Ω"
    }

    fun formatNum(value: Double): String {
        val absV = abs(value)
        return when {
            absV == 0.0 -> "0"
            absV >= 100.0 -> String.format("%.1f", value).trimEnd('0').trimEnd('.')
            absV >= 10.0 -> String.format("%.2f", value).trimEnd('0').trimEnd('.')
            absV >= 1.0 -> String.format("%.3f", value).trimEnd('0').trimEnd('.')
            else -> String.format("%.4f", value).trimEnd('0').trimEnd('.')
        }
    }
}
