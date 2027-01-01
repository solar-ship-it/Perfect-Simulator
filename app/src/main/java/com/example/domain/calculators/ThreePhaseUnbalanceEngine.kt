package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

object ThreePhaseUnbalanceEngine {

    enum class UnbalanceTab(val label: String) {
        PHASOR_NEUTRAL("Phase & Neutral"),
        LOAD_BALANCER("Load Balancer"),
        NEUTRAL_SIZING("Neutral & 4P Size")
    }

    data class UnbalancePreset(
        val id: String,
        val label: String,
        val vll: Double,
        val kwA: Double,
        val kwB: Double,
        val kwC: Double,
        val pfA: Double,
        val pfB: Double,
        val pfC: Double,
        val thd3Pct: Double
    )

    data class PhasorResult(
        val isValid: Boolean,
        val vln: Double = 230.9,
        val iaRms: Double = 0.0,
        val ibRms: Double = 0.0,
        val icRms: Double = 0.0,
        val iaVec: Pair<Double, Double> = 0.0 to 0.0,
        val ibVec: Pair<Double, Double> = 0.0 to 0.0,
        val icVec: Pair<Double, Double> = 0.0 to 0.0,
        val inVec: Pair<Double, Double> = 0.0 to 0.0,
        val inFundamentalA: Double = 0.0,
        val inTriplen3A: Double = 0.0,
        val inTotalRmsA: Double = 0.0,
        val zeroSeqI0A: Double = 0.0,
        val unbalancePct: Double = 0.0,
        val totalKw: Double = 0.0,
        val neutralPctOfMaxPhase: Double = 0.0,
        val neutralSizingRecommendation: String = "100% Full Neutral",
        val warning: String = ""
    )

    data class BranchCircuitItem(
        val label: String,
        val kw: Double,
        val assignedPhase: Int // 0=L1, 1=L2, 2=L3
    )

    data class BalancerResult(
        val isValid: Boolean,
        val beforeKw: Triple<Double, Double, Double> = Triple(0.0, 0.0, 0.0),
        val afterKw: Triple<Double, Double, Double> = Triple(0.0, 0.0, 0.0),
        val beforeNeutralA: Double = 0.0,
        val afterNeutralA: Double = 0.0,
        val beforeUnbalancePct: Double = 0.0,
        val afterUnbalancePct: Double = 0.0,
        val reductionPct: Double = 0.0,
        val reassignments: List<String> = emptyList(),
        val warning: String = ""
    )

    data class NeutralSizingResult(
        val isValid: Boolean,
        val harmonicDeratingFactor: Double = 1.0,
        val breakerRecommendation: String = "4P MCCB (100% N)",
        val minNeutralMm2: Double = 16.0,
        val neutralVoltageDropV: Double = 0.0,
        val warning: String = ""
    )

    val unbalancePresets = listOf(
        UnbalancePreset("balanced", "Balanced 3×15 kW", 400.0, 15.0, 15.0, 15.0, 0.90, 0.90, 0.90, 5.0),
        UnbalancePreset("heavy_1ph", "Heavy Unbalance", 400.0, 28.0, 8.0, 12.0, 0.85, 0.90, 0.88, 8.0),
        UnbalancePreset("led_smps", "LED / IT High 3rd-H", 400.0, 12.0, 12.0, 11.5, 0.95, 0.95, 0.95, 34.0),
        UnbalancePreset("mixed_floor", "Office Floor SMDB", 400.0, 22.0, 14.0, 18.0, 0.88, 0.92, 0.86, 18.0)
    )

    private val stdWireSizesMm2 = listOf(1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0, 50.0, 70.0, 95.0, 120.0, 150.0, 185.0, 240.0, 300.0)

    fun computePhasorNeutral(
        vll: Double,
        kwA: Double,
        kwB: Double,
        kwC: Double,
        pfA: Double,
        pfB: Double,
        pfC: Double,
        thd3Pct: Double
    ): PhasorResult {
        if (vll <= 0.0 || kwA < 0.0 || kwB < 0.0 || kwC < 0.0 || pfA !in 0.1..1.0 || pfB !in 0.1..1.0 || pfC !in 0.1..1.0 || thd3Pct < 0.0) {
            return PhasorResult(isValid = false, warning = "Enter positive V_L-L, non-negative kW loads, PF (0.1–1.0), and 3rd harmonic %.")
        }
        val vln = vll / sqrt(3.0)
        val i1a = (kwA * 1000.0) / (vln * pfA)
        val i1b = (kwB * 1000.0) / (vln * pfB)
        val i1c = (kwC * 1000.0) / (vln * pfC)

        val degToRad = PI / 180.0
        // Lagging PF angles relative to R(0°), Y(-120°), B(+120°)
        val angA = 0.0 - acos(pfA.coerceIn(0.1, 1.0))
        val angB = -120.0 * degToRad - acos(pfB.coerceIn(0.1, 1.0))
        val angC = 120.0 * degToRad - acos(pfC.coerceIn(0.1, 1.0))

        val va = (i1a * cos(angA)) to (i1a * sin(angA))
        val vb = (i1b * cos(angB)) to (i1b * sin(angB))
        val vc = (i1c * cos(angC)) to (i1c * sin(angC))

        val inFundX = va.first + vb.first + vc.first
        val inFundY = va.second + vb.second + vc.second
        val inFund = hypot(inFundX, inFundY)

        val hRatio = thd3Pct / 100.0
        val i3a = i1a * hRatio
        val i3b = i1b * hRatio
        val i3c = i1c * hRatio
        // Triplen harmonics are zero-sequence -> add arithmetically in neutral!
        val in3 = i3a + i3b + i3c
        val inTotal = hypot(inFund, in3)

        val iaRms = hypot(i1a, i3a)
        val ibRms = hypot(i1b, i3b)
        val icRms = hypot(i1c, i3c)
        val iAvg = (iaRms + ibRms + icRms) / 3.0
        val maxDev = max(max(kotlin.math.abs(iaRms - iAvg), kotlin.math.abs(ibRms - iAvg)), kotlin.math.abs(icRms - iAvg))
        val unbalancePct = if (iAvg > 0.01) (maxDev / iAvg) * 100.0 else 0.0
        val maxPhase = max(iaRms, max(ibRms, icRms)).coerceAtLeast(0.01)
        val nRatioPct = (inTotal / maxPhase) * 100.0

        val rec = when {
            nRatioPct > 135.0 -> "200% Double Neutral"
            nRatioPct > 95.0 -> "150% Oversized Neutral"
            nRatioPct > 55.0 -> "100% Full Neutral"
            else -> "50–100% Standard Neutral"
        }

        val warns = buildList {
            if (inTotal > maxPhase) {
                add("Neutral current (${formatNum(inTotal, 1)} A) exceeds highest phase current (${formatNum(maxPhase, 1)} A) due to triplen harmonics / unbalance — oversize neutral & verify 4P breaker!")
            }
            if (unbalancePct > 15.0) {
                add("Severe phase unbalance (${formatNum(unbalancePct, 1)}%) — rebalance single-phase circuits to cut neutral loss and transformer heating.")
            }
            if (thd3Pct >= 25.0) {
                add("High 3rd harmonic (${formatNum(thd3Pct, 0)}%): triplen currents sum 3× in neutral (IEC 60364-5-52 derating required).")
            }
        }.joinToString(" ")

        return PhasorResult(
            isValid = true,
            vln = vln,
            iaRms = iaRms,
            ibRms = ibRms,
            icRms = icRms,
            iaVec = va,
            ibVec = vb,
            icVec = vc,
            inVec = inFundX to inFundY,
            inFundamentalA = inFund,
            inTriplen3A = in3,
            inTotalRmsA = inTotal,
            zeroSeqI0A = inTotal / 3.0,
            unbalancePct = unbalancePct,
            totalKw = kwA + kwB + kwC,
            neutralPctOfMaxPhase = nRatioPct,
            neutralSizingRecommendation = rec,
            warning = warns
        )
    }

    fun balanceBranchCircuits(
        vll: Double,
        circuits: List<BranchCircuitItem>
    ): BalancerResult {
        if (vll <= 0.0 || circuits.isEmpty()) {
            return BalancerResult(isValid = false, warning = "Add positive circuit loads to balance.")
        }
        val before = DoubleArray(3)
        circuits.forEach { c ->
            before[c.assignedPhase.coerceIn(0, 2)] += c.kw.coerceAtLeast(0.0)
        }
        val beforePh = computePhasorNeutral(vll, before[0], before[1], before[2], 0.90, 0.90, 0.90, 0.0)

        // Greedy LPT (Longest Processing Time first) assignment onto lowest-loaded phase
        val after = DoubleArray(3)
        val newPhase = IntArray(circuits.size)
        val indexed = circuits.mapIndexed { idx, item -> idx to item }.sortedByDescending { it.second.kw }
        indexed.forEach { (idx, item) ->
            val minP = (0..2).minByOrNull { after[it] } ?: 0
            after[minP] += item.kw.coerceAtLeast(0.0)
            newPhase[idx] = minP
        }
        val afterPh = computePhasorNeutral(vll, after[0], after[1], after[2], 0.90, 0.90, 0.90, 0.0)

        val phaseNames = listOf("L1", "L2", "L3")
        val moves = circuits.mapIndexedNotNull { idx, item ->
            val oldP = item.assignedPhase.coerceIn(0, 2)
            val np = newPhase[idx]
            if (oldP != np && item.kw > 0.0) {
                "${item.label} (${formatNum(item.kw, 1)} kW): ${phaseNames[oldP]} → ${phaseNames[np]}"
            } else null
        }

        val redPct = if (beforePh.inTotalRmsA > 0.1) {
            ((beforePh.inTotalRmsA - afterPh.inTotalRmsA) / beforePh.inTotalRmsA * 100.0).coerceAtLeast(0.0)
        } else 0.0

        return BalancerResult(
            isValid = true,
            beforeKw = Triple(before[0], before[1], before[2]),
            afterKw = Triple(after[0], after[1], after[2]),
            beforeNeutralA = beforePh.inTotalRmsA,
            afterNeutralA = afterPh.inTotalRmsA,
            beforeUnbalancePct = beforePh.unbalancePct,
            afterUnbalancePct = afterPh.unbalancePct,
            reductionPct = redPct,
            reassignments = moves
        )
    }

    fun computeNeutralSizing(
        maxPhaseA: Double,
        neutralA: Double,
        triplenPct: Double,
        phaseMm2: Double,
        lengthM: Double
    ): NeutralSizingResult {
        if (maxPhaseA <= 0.0 || neutralA < 0.0 || phaseMm2 <= 0.0 || lengthM < 0.0) {
            return NeutralSizingResult(isValid = false, warning = "Enter positive phase current, cable size, and feeder length.")
        }
        // IEC 60364-5-52 Table E.52.1 harmonic reduction factor
        val kHarm = when {
            triplenPct <= 15.0 -> 1.00
            triplenPct <= 33.0 -> 0.86
            triplenPct <= 45.0 -> 0.86
            else -> 1.00 // neutral becomes governing conductor
        }
        val reqAmp = max(neutralA, maxPhaseA * 0.5)
        // Approximate Cu ampacity lookup scaling (~ 6.5 * S^0.68 A for multi-core XLPE)
        val recMm2 = stdWireSizesMm2.firstOrNull { s ->
            val approxAmp = 14.5 * Math.pow(s, 0.62) * kHarm
            approxAmp >= reqAmp && (neutralA <= maxPhaseA || s >= phaseMm2)
        } ?: stdWireSizesMm2.last()

        val vDropN = neutralA * (0.0185 / recMm2) * lengthM
        val breakerRec = when {
            neutralA > maxPhaseA * 0.95 -> "4P Breaker (100%+ Neutral Protection)"
            neutralA > maxPhaseA * 0.30 -> "3P+N / 4P Breaker (Monitored Neutral)"
            else -> "3P MCCB + Solid Neutral Bar"
        }
        val warn = if (neutralA > maxPhaseA) {
            "Neutral current (${formatNum(neutralA, 1)} A) > Phase current (${formatNum(maxPhaseA, 1)} A): use 4-pole protection and run dedicated full/double neutral (${recMm2} mm²)."
        } else ""

        return NeutralSizingResult(
            isValid = true,
            harmonicDeratingFactor = kHarm,
            breakerRecommendation = breakerRec,
            minNeutralMm2 = recMm2,
            neutralVoltageDropV = vDropN,
            warning = warn
        )
    }

    fun formatNum(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", value)
}
