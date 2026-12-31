package com.example.domain.calculators

import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class BjtBiasTopology(val label: String, val shortLabel: String) {
    VOLTAGE_DIVIDER("Voltage Divider (4-R)", "Divider"),
    FIXED_BASE("Fixed Base Bias", "Fixed"),
    EMITTER_STABILIZED("Emitter-Stabilized", "Emitter"),
    COLLECTOR_FEEDBACK("Collector Feedback", "Feedback")
}

enum class BjtSolveMode(val label: String) {
    ANALYZE_Q("Analyze Q-Point"),
    SYNTHESIZE_R("Synthesize R Values")
}

enum class BjtOperatingRegion(val label: String) {
    ACTIVE("Forward Active (Linear)"),
    SATURATION("Saturation (Clipped)"),
    CUTOFF("Cutoff (Off)")
}

data class BjtBiasPreset(
    val id: String,
    val name: String,
    val topology: BjtBiasTopology,
    val solveMode: BjtSolveMode,
    val vccV: Double,
    val beta: Double,
    val vbeV: Double,
    val r1Ohm: Double,
    val r2Ohm: Double,
    val rcOhm: Double,
    val reOhm: Double,
    val targetIcMa: Double,
    val targetVceV: Double
)

data class BjtBiasResult(
    val topology: BjtBiasTopology,
    val solveMode: BjtSolveMode,
    val region: BjtOperatingRegion,
    val vccV: Double,
    val beta: Double,
    val vbeV: Double,
    val r1Ohm: Double,
    val r2Ohm: Double,
    val rcOhm: Double,
    val reOhm: Double,
    val r1E24Ohm: Double,
    val r2E24Ohm: Double,
    val rcE24Ohm: Double,
    val reE24Ohm: Double,
    val vthV: Double,
    val rthOhm: Double,
    val ibUa: Double,
    val icMa: Double,
    val ieMa: Double,
    val vceV: Double,
    val vcV: Double,
    val vbV: Double,
    val veV: Double,
    val icSatMa: Double,
    val vceCutoffV: Double,
    val stabilityFactor: Double,
    val powerDissipationMw: Double,
    val maxUnclippedVpp: Double,
    val gmMs: Double,
    val rpiOhm: Double,
    val avUnbypassed: Double,
    val avBypassed: Double
)

object BjtBiasEngine {

    private const val VCE_SAT = 0.2
    private const val VT_MV = 25.85

    val presets: List<BjtBiasPreset> = listOf(
        BjtBiasPreset(
            id = "div_2n2222_12v",
            name = "12V 2N2222 Audio Preamp",
            topology = BjtBiasTopology.VOLTAGE_DIVIDER,
            solveMode = BjtSolveMode.ANALYZE_Q,
            vccV = 12.0,
            beta = 150.0,
            vbeV = 0.7,
            r1Ohm = 39_000.0,
            r2Ohm = 8_200.0,
            rcOhm = 2_200.0,
            reOhm = 680.0,
            targetIcMa = 2.0,
            targetVceV = 6.0
        ),
        BjtBiasPreset(
            id = "synth_5v_2ma",
            name = "5V Synth (2mA @ 2.2V)",
            topology = BjtBiasTopology.VOLTAGE_DIVIDER,
            solveMode = BjtSolveMode.SYNTHESIZE_R,
            vccV = 5.0,
            beta = 180.0,
            vbeV = 0.68,
            r1Ohm = 22_000.0,
            r2Ohm = 6_800.0,
            rcOhm = 1_150.0,
            reOhm = 250.0,
            targetIcMa = 2.0,
            targetVceV = 2.2
        ),
        BjtBiasPreset(
            id = "fixed_led_switch",
            name = "5V Fixed-Bias Switch",
            topology = BjtBiasTopology.FIXED_BASE,
            solveMode = BjtSolveMode.ANALYZE_Q,
            vccV = 5.0,
            beta = 100.0,
            vbeV = 0.7,
            r1Ohm = 47_000.0,
            r2Ohm = 10_000.0,
            rcOhm = 470.0,
            reOhm = 0.0,
            targetIcMa = 10.0,
            targetVceV = 0.2
        ),
        BjtBiasPreset(
            id = "feedback_9v",
            name = "9V Collector-Feedback",
            topology = BjtBiasTopology.COLLECTOR_FEEDBACK,
            solveMode = BjtSolveMode.ANALYZE_Q,
            vccV = 9.0,
            beta = 120.0,
            vbeV = 0.7,
            r1Ohm = 180_000.0,
            r2Ohm = 10_000.0,
            rcOhm = 2_200.0,
            reOhm = 220.0,
            targetIcMa = 2.0,
            targetVceV = 4.2
        ),
        BjtBiasPreset(
            id = "emitter_3v3_led",
            name = "3.3V Emitter-Stabilized",
            topology = BjtBiasTopology.EMITTER_STABILIZED,
            solveMode = BjtSolveMode.ANALYZE_Q,
            vccV = 3.3,
            beta = 200.0,
            vbeV = 0.65,
            r1Ohm = 100_000.0,
            r2Ohm = 10_000.0,
            rcOhm = 680.0,
            reOhm = 220.0,
            targetIcMa = 1.8,
            targetVceV = 1.6
        ),
        BjtBiasPreset(
            id = "div_24v_driver",
            name = "24V High-Swing Stage",
            topology = BjtBiasTopology.VOLTAGE_DIVIDER,
            solveMode = BjtSolveMode.SYNTHESIZE_R,
            vccV = 24.0,
            beta = 100.0,
            vbeV = 0.72,
            r1Ohm = 47_000.0,
            r2Ohm = 10_000.0,
            rcOhm = 2_200.0,
            reOhm = 470.0,
            targetIcMa = 5.0,
            targetVceV = 11.0
        )
    )

    fun calculate(
        topology: BjtBiasTopology,
        solveMode: BjtSolveMode,
        vccV: Double,
        beta: Double,
        vbeV: Double = 0.7,
        r1Ohm: Double = 39_000.0,
        r2Ohm: Double = 8_200.0,
        rcOhm: Double = 2_200.0,
        reOhm: Double = 680.0,
        targetIcMa: Double = 2.0,
        targetVceV: Double = 6.0
    ): BjtBiasResult {
        val vcc = vccV.coerceIn(1.0, 200.0)
        val b = beta.coerceIn(5.0, 1000.0)
        val vbe = vbeV.coerceIn(0.2, 1.5)

        val (resolvedR1, resolvedR2, resolvedRc, resolvedRe) = if (solveMode == BjtSolveMode.SYNTHESIZE_R) {
            synthesizeResistors(topology, vcc, b, vbe, targetIcMa, targetVceV)
        } else {
            val r1Safe = r1Ohm.coerceIn(10.0, 10_000_000.0)
            val r2Safe = r2Ohm.coerceIn(10.0, 10_000_000.0)
            val rcSafe = rcOhm.coerceIn(1.0, 1_000_000.0)
            val reSafe = if (topology == BjtBiasTopology.FIXED_BASE) 0.0 else reOhm.coerceIn(0.0, 1_000_000.0)
            listOf(r1Safe, r2Safe, rcSafe, reSafe)
        }

        val vth: Double
        val rth: Double
        when (topology) {
            BjtBiasTopology.VOLTAGE_DIVIDER -> {
                vth = vcc * (resolvedR2 / (resolvedR1 + resolvedR2))
                rth = (resolvedR1 * resolvedR2) / (resolvedR1 + resolvedR2)
            }
            BjtBiasTopology.FIXED_BASE, BjtBiasTopology.EMITTER_STABILIZED -> {
                vth = vcc
                rth = resolvedR1
            }
            BjtBiasTopology.COLLECTOR_FEEDBACK -> {
                vth = vcc
                rth = resolvedR1
            }
        }

        val dcLoadRes = (resolvedRc + resolvedRe).coerceAtLeast(1.0)
        val icSatA = ((vcc - VCE_SAT) / dcLoadRes).coerceAtLeast(0.0)
        val icLoadZeroVceSatA = vcc / dcLoadRes

        val ibActiveA: Double = when (topology) {
            BjtBiasTopology.VOLTAGE_DIVIDER, BjtBiasTopology.FIXED_BASE, BjtBiasTopology.EMITTER_STABILIZED -> {
                if (vth <= vbe) 0.0 else (vth - vbe) / (rth + (b + 1.0) * resolvedRe)
            }
            BjtBiasTopology.COLLECTOR_FEEDBACK -> {
                if (vcc <= vbe) 0.0 else (vcc - vbe) / (resolvedR1 + (b + 1.0) * (resolvedRc + resolvedRe))
            }
        }

        val region: BjtOperatingRegion
        val ibA: Double
        val icA: Double
        val ieA: Double
        val vce: Double
        val vc: Double
        val ve: Double
        val vb: Double

        if (ibActiveA <= 1e-12) {
            region = BjtOperatingRegion.CUTOFF
            ibA = 0.0
            icA = 0.0
            ieA = 0.0
            ve = 0.0
            vc = vcc
            vce = vcc
            vb = min(vth, vbe)
        } else {
            val icCandidate = b * ibActiveA
            if (icCandidate >= icSatA) {
                region = BjtOperatingRegion.SATURATION
                icA = icSatA
                ibA = if (topology == BjtBiasTopology.COLLECTOR_FEEDBACK) {
                    val veSat = icSatA * resolvedRe
                    val vcSat = veSat + VCE_SAT
                    val vbSat = veSat + vbe
                    ((vcSat - vbSat) / resolvedR1).coerceAtLeast(icSatA / b)
                } else {
                    ibActiveA
                }
                ieA = icA + ibA
                ve = ieA * resolvedRe
                vce = VCE_SAT
                vc = ve + VCE_SAT
                vb = ve + vbe
            } else {
                region = BjtOperatingRegion.ACTIVE
                ibA = ibActiveA
                icA = icCandidate
                ieA = icA + ibA
                ve = ieA * resolvedRe
                vc = vcc - (if (topology == BjtBiasTopology.COLLECTOR_FEEDBACK) ieA else icA) * resolvedRc
                vce = (vc - ve).coerceAtLeast(VCE_SAT)
                vb = ve + vbe
            }
        }

        val stability = when (topology) {
            BjtBiasTopology.VOLTAGE_DIVIDER -> (1.0 + b) / (1.0 + b * (resolvedRe / (rth + resolvedRe).coerceAtLeast(1.0)))
            BjtBiasTopology.FIXED_BASE -> 1.0 + b
            BjtBiasTopology.EMITTER_STABILIZED -> (1.0 + b) / (1.0 + b * (resolvedRe / (resolvedR1 + resolvedRe).coerceAtLeast(1.0)))
            BjtBiasTopology.COLLECTOR_FEEDBACK -> (1.0 + b) / (1.0 + b * ((resolvedRc + resolvedRe) / (resolvedR1 + resolvedRc + resolvedRe).coerceAtLeast(1.0)))
        }

        val powerMw = (vce * icA + vbe * ibA) * 1000.0
        val maxSwingVpp = 2.0 * min(max(0.0, vce - VCE_SAT), icA * resolvedRc)

        val ieMa = ieA * 1000.0
        val icMa = icA * 1000.0
        val gmMs = if (region == BjtOperatingRegion.ACTIVE) (icMa / VT_MV) * 1000.0 else 0.0
        val gmS = gmMs / 1000.0
        val rpi = if (gmS > 1e-6) b / gmS else 0.0
        val rePrime = if (ieMa > 1e-6) VT_MV / ieMa else 0.0
        val avUnbypass = if (region == BjtOperatingRegion.ACTIVE && (rePrime + resolvedRe) > 1e-6) {
            -resolvedRc / (rePrime + resolvedRe)
        } else 0.0
        val avBypass = if (region == BjtOperatingRegion.ACTIVE && rePrime > 1e-6) {
            -resolvedRc / rePrime
        } else 0.0

        return BjtBiasResult(
            topology = topology,
            solveMode = solveMode,
            region = region,
            vccV = vcc,
            beta = b,
            vbeV = vbe,
            r1Ohm = resolvedR1,
            r2Ohm = resolvedR2,
            rcOhm = resolvedRc,
            reOhm = resolvedRe,
            r1E24Ohm = AnalogFilterEngine.nearestE24(resolvedR1),
            r2E24Ohm = AnalogFilterEngine.nearestE24(resolvedR2),
            rcE24Ohm = AnalogFilterEngine.nearestE24(resolvedRc),
            reE24Ohm = if (resolvedRe > 0.0) AnalogFilterEngine.nearestE24(resolvedRe) else 0.0,
            vthV = vth,
            rthOhm = rth,
            ibUa = ibA * 1_000_000.0,
            icMa = icMa,
            ieMa = ieMa,
            vceV = vce,
            vcV = vc,
            vbV = vb,
            veV = ve,
            icSatMa = icLoadZeroVceSatA * 1000.0,
            vceCutoffV = vcc,
            stabilityFactor = stability,
            powerDissipationMw = powerMw,
            maxUnclippedVpp = maxSwingVpp,
            gmMs = gmS * 1000.0,
            rpiOhm = rpi,
            avUnbypassed = avUnbypass,
            avBypassed = avBypass
        )
    }

    private fun synthesizeResistors(
        topology: BjtBiasTopology,
        vcc: Double,
        beta: Double,
        vbe: Double,
        targetIcMa: Double,
        targetVceV: Double
    ): List<Double> {
        val ic = (targetIcMa / 1000.0).coerceIn(1e-5, 10.0)
        val ib = ic / beta
        val ie = ic + ib
        val vce = targetVceV.coerceIn(VCE_SAT + 0.1, vcc - 0.3)

        return when (topology) {
            BjtBiasTopology.FIXED_BASE -> {
                val rc = ((vcc - vce) / ic).coerceIn(1.0, 1_000_000.0)
                val rb = ((vcc - vbe).coerceAtLeast(0.1) / ib).coerceIn(10.0, 10_000_000.0)
                listOf(rb, 10_000.0, rc, 0.0)
            }
            BjtBiasTopology.EMITTER_STABILIZED -> {
                val headroom = (vcc - vce).coerceAtLeast(0.2)
                val ve = min(0.1 * vcc, headroom * 0.25)
                val re = (ve / ie).coerceIn(1.0, 100_000.0)
                val rc = ((vcc - vce - ve) / ic).coerceIn(1.0, 1_000_000.0)
                val rb = ((vcc - vbe - ve).coerceAtLeast(0.1) / ib).coerceIn(10.0, 10_000_000.0)
                listOf(rb, 10_000.0, rc, re)
            }
            BjtBiasTopology.COLLECTOR_FEEDBACK -> {
                val headroom = (vcc - vce).coerceAtLeast(0.2)
                val ve = min(0.08 * vcc, headroom * 0.2)
                val re = (ve / ie).coerceIn(0.0, 100_000.0)
                val rc = ((vcc - vce - ve) / ie).coerceIn(1.0, 1_000_000.0)
                val rb = ((vce + ve - (ve + vbe)).coerceAtLeast(0.05) / ib).coerceIn(10.0, 10_000_000.0)
                listOf(rb, 10_000.0, rc, re)
            }
            BjtBiasTopology.VOLTAGE_DIVIDER -> {
                val headroom = (vcc - vce).coerceAtLeast(0.2)
                val ve = min(0.1 * vcc, headroom * 0.25)
                val re = (ve / ie).coerceIn(1.0, 100_000.0)
                val rc = ((vcc - vce - ve) / ic).coerceIn(1.0, 1_000_000.0)
                val vb = ve + vbe
                // Exact stiff divider (I2 = 10*Ib, I1 = 11*Ib)
                val iDiv = 10.0 * ib
                val r2 = (vb / iDiv).coerceIn(10.0, 10_000_000.0)
                val r1 = ((vcc - vb).coerceAtLeast(0.1) / (11.0 * ib)).coerceIn(10.0, 10_000_000.0)
                listOf(r1, r2, rc, re)
            }
        }
    }

    fun collectorCurveCurrentMa(vce: Double, ibUa: Double, beta: Double, vEarly: Double = 100.0): Double {
        if (vce <= 0.0 || ibUa <= 0.0) return 0.0
        val icIdealMa = (ibUa / 1000.0) * beta
        val satKnee = 1.0 - exp(-vce / 0.14)
        val earlyFactor = 1.0 + vce / vEarly
        return icIdealMa * satKnee * earlyFactor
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
