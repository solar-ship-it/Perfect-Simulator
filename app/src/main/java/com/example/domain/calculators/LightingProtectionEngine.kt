package com.example.domain.calculators

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

object LightingProtectionEngine {

    enum class LightingProtTab(val label: String) {
        LUMEN_LAYOUT("Lumen & UGR"),
        LED_DRIVER("LED Driver"),
        BREAKER_TCC("Breaker TCC")
    }

    enum class UpstreamBreakerType(val label: String, val defaultIiMult: Double, val supportsShortTimeDelay: Boolean) {
        ACB_LSIG("ACB (LSIG)", 12.0, true),
        MCCB_ADJ("MCCB (Adj.)", 10.0, true),
        MCB_D("MCB Type D", 14.0, false)
    }

    enum class DownstreamBreakerType(val label: String, val magPickupMult: Double, val thermalExp: Double) {
        MCB_B("MCB Type B (3-5×In)", 4.0, 2.0),
        MCB_C("MCB Type C (5-10×In)", 7.5, 2.0),
        MCB_D("MCB Type D (10-20×In)", 14.0, 2.0),
        MCCB_TM("MCCB Thermal-Mag", 10.0, 2.05)
    }

    data class LumenPreset(
        val id: String,
        val label: String,
        val lengthM: Double,
        val widthM: Double,
        val mountHeightM: Double,
        val workplaneM: Double,
        val targetLux: Double,
        val fixtureLumens: Double,
        val fixtureWattW: Double,
        val uf: Double,
        val mf: Double,
        val threePhase: Boolean
    )

    data class LumenLayoutResult(
        val isValid: Boolean,
        val areaM2: Double = 0.0,
        val hm: Double = 0.0,
        val roomIndexK: Double = 0.0,
        val exactFixtures: Double = 0.0,
        val count: Int = 0,
        val gridCols: Int = 1,
        val gridRows: Int = 1,
        val achievedLux: Double = 0.0,
        val shrRatio: Double = 0.0,
        val lpdWPerM2: Double = 0.0,
        val totalLoadKw: Double = 0.0,
        val phaseCurrentA: Double = 0.0,
        val estimatedUgr: Double = 19.0,
        val warning: String = ""
    )

    data class LedDriverPreset(
        val id: String,
        val label: String,
        val vfPerLed: Double,
        val ifPerStringMa: Double,
        val seriesCount: Int,
        val parallelStrings: Int,
        val efficiencyPct: Double,
        val mainsV: Double,
        val hoursPerDay: Double,
        val legacyWatts: Double,
        val fixtureCostUsd: Double
    )

    data class LedDriverResult(
        val isValid: Boolean,
        val complianceV: Double = 0.0,
        val driverMaxV: Double = 0.0,
        val outputCurrentMa: Double = 0.0,
        val dcPowerW: Double = 0.0,
        val acInputPowerW: Double = 0.0,
        val mainsCurrentA: Double = 0.0,
        val annualKwh: Double = 0.0,
        val annualCost: Double = 0.0,
        val annualSavingsCost: Double = 0.0,
        val simplePaybackYr: Double = 0.0,
        val warning: String = ""
    )

    data class TccPreset(
        val id: String,
        val label: String,
        val upType: UpstreamBreakerType,
        val upIrA: Double,
        val upIiMult: Double,
        val upTsdMs: Double,
        val dnType: DownstreamBreakerType,
        val dnInA: Double,
        val faultKa: Double
    )

    data class TccCoordinationResult(
        val isValid: Boolean,
        val upstreamTripAtIscMs: Double = 0.0,
        val downstreamTripAtIscMs: Double = 0.0,
        val marginMs: Double = 0.0,
        val selectivityStatus: String = "FULL SELECTIVE",
        val selectivityLimitKa: Double = 0.0,
        val isSelective: Boolean = true,
        val upstreamCurve: List<Pair<Double, Double>> = emptyList(),
        val downstreamCurve: List<Pair<Double, Double>> = emptyList(),
        val warning: String = ""
    )

    val lumenPresets = listOf(
        LumenPreset("office_400", "Office 12×8m 400lx", 12.0, 8.0, 3.0, 0.8, 400.0, 4200.0, 34.0, 0.68, 0.80, true),
        LumenPreset("highbay_300", "Factory High-Bay", 24.0, 15.0, 8.5, 0.85, 300.0, 21000.0, 150.0, 0.72, 0.70, true),
        LumenPreset("lab_750", "Inspection Lab 750lx", 10.0, 6.0, 3.0, 0.85, 750.0, 5200.0, 40.0, 0.66, 0.80, false),
        LumenPreset("wh_150", "Warehouse 30×12m", 30.0, 12.0, 9.0, 0.0, 150.0, 18000.0, 120.0, 0.65, 0.70, true)
    )

    val ledDriverPresets = listOf(
        LedDriverPreset("panel_36w", "36W Panel (12S3P)", 3.1, 320.0, 12, 3, 90.0, 230.0, 10.0, 72.0, 28.0),
        LedDriverPreset("hb_150w", "150W High-Bay (16S4P)", 3.2, 700.0, 16, 4, 93.0, 230.0, 14.0, 400.0, 110.0),
        LedDriverPreset("strip_24w", "24W Linear (8S2P)", 3.0, 480.0, 8, 2, 88.0, 230.0, 12.0, 58.0, 20.0),
        LedDriverPreset("street_100w", "100W Street (20S2P)", 3.15, 750.0, 20, 2, 92.0, 230.0, 11.0, 250.0, 95.0)
    )

    val tccPresets = listOf(
        TccPreset("mccb_mcb", "400A MCCB -> 32A C", UpstreamBreakerType.MCCB_ADJ, 400.0, 10.0, 120.0, DownstreamBreakerType.MCB_C, 32.0, 6.0),
        TccPreset("acb_mccb", "1600A ACB -> 250A MCCB", UpstreamBreakerType.ACB_LSIG, 1600.0, 12.0, 200.0, DownstreamBreakerType.MCCB_TM, 250.0, 25.0),
        TccPreset("mcb_overlap", "63A C -> 25A C Overlap", UpstreamBreakerType.MCB_D, 63.0, 14.0, 0.0, DownstreamBreakerType.MCB_C, 25.0, 4.5),
        TccPreset("motor_100", "100A MCCB -> 25A D", UpstreamBreakerType.MCCB_ADJ, 100.0, 10.0, 100.0, DownstreamBreakerType.MCB_D, 25.0, 5.0)
    )

    fun computeLumenLayout(
        lengthM: Double,
        widthM: Double,
        mountHeightM: Double,
        workplaneM: Double,
        targetLux: Double,
        fixtureLumens: Double,
        fixtureWattW: Double,
        uf: Double,
        mf: Double,
        threePhaseSupply: Boolean
    ): LumenLayoutResult {
        if (lengthM <= 0.0 || widthM <= 0.0 || fixtureLumens <= 0.0 || targetLux <= 0.0 || uf <= 0.0 || mf <= 0.0) {
            return LumenLayoutResult(isValid = false, warning = "Enter positive room dimensions, target lux, lumens, UF, and MF.")
        }
        val hm = mountHeightM - workplaneM
        if (hm <= 0.2) {
            return LumenLayoutResult(isValid = false, warning = "Mounting height must exceed workplane height by at least 0.2 m.")
        }
        val area = lengthM * widthM
        val k = area / (hm * (lengthM + widthM))
        val exactN = (targetLux * area) / (fixtureLumens * uf * mf)
        val minCount = ceil(exactN).toInt().coerceAtLeast(1)

        // Snap to clean rectangular grid cols x rows >= minCount
        var bestCols = max(1, sqrt(minCount * (lengthM / widthM)).roundToInt())
        var bestRows = max(1, ceil(minCount.toDouble() / bestCols).toInt())
        if (bestCols * bestRows < minCount) bestRows++
        val count = bestCols * bestRows

        val achievedLux = (count * fixtureLumens * uf * mf) / area
        val spacingX = lengthM / bestCols
        val spacingY = widthM / bestRows
        val shr = max(spacingX, spacingY) / hm
        val totalKw = (count * fixtureWattW) / 1000.0
        val lpd = (count * fixtureWattW) / area
        val currentA = if (threePhaseSupply) {
            (totalKw * 1000.0) / (sqrt(3.0) * 400.0 * 0.95)
        } else {
            (totalKw * 1000.0) / (230.0 * 0.95)
        }
        // Approximate UGR from room index and mounting height
        val ugr = (15.5 + 2.8 * log10(max(0.5, k)) + (fixtureLumens / 10000.0) * 2.2 - (hm - 2.0) * 0.35).coerceIn(13.0, 28.0)

        val warnings = buildList {
            if (shr > 1.5) add("Spacing-to-height ratio ${formatNum(shr, 2)} > 1.5 — add rows/columns for uniform illumination.")
            if (lpd > 12.0) add("LPD ${formatNum(lpd, 1)} W/m² exceeds 12 W/m² target — use higher efficacy (≥130 lm/W) LEDs.")
            if (ugr > 22.0) add("Estimated UGR ${formatNum(ugr, 1)} > 22 — add low-glare optics/baffles for visual tasks.")
        }.joinToString(" ")

        return LumenLayoutResult(
            isValid = true,
            areaM2 = area,
            hm = hm,
            roomIndexK = k,
            exactFixtures = exactN,
            count = count,
            gridCols = bestCols,
            gridRows = bestRows,
            achievedLux = achievedLux,
            shrRatio = shr,
            lpdWPerM2 = lpd,
            totalLoadKw = totalKw,
            phaseCurrentA = currentA,
            estimatedUgr = ugr,
            warning = warnings
        )
    }

    fun computeLedDriver(
        vfPerLed: Double,
        ifPerStringMa: Double,
        seriesCount: Int,
        parallelStrings: Int,
        efficiencyPct: Double,
        mainsV: Double,
        hoursPerDay: Double,
        tariffPerKwh: Double,
        legacyFixtureW: Double,
        fixtureCost: Double
    ): LedDriverResult {
        if (vfPerLed <= 0.0 || ifPerStringMa <= 0.0 || seriesCount <= 0 || parallelStrings <= 0 || efficiencyPct <= 10.0 || mainsV <= 0.0) {
            return LedDriverResult(isValid = false, warning = "Enter valid LED Vf, drive current, S/P string counts, and driver efficiency.")
        }
        val complianceV = seriesCount * vfPerLed
        val driverMaxV = complianceV * 1.18
        val outMa = parallelStrings * ifPerStringMa
        val dcW = complianceV * (outMa / 1000.0)
        val acW = dcW / (efficiencyPct / 100.0)
        val mainsI = acW / (mainsV * 0.95)
        val annualKwh = (acW / 1000.0) * hoursPerDay * 365.0
        val annualCost = annualKwh * tariffPerKwh
        val legacyKwh = (legacyFixtureW / 1000.0) * hoursPerDay * 365.0
        val annualSavings = ((legacyKwh - annualKwh) * tariffPerKwh).coerceAtLeast(0.0)
        val payback = if (annualSavings > 0.0 && fixtureCost > 0.0) fixtureCost / annualSavings else 0.0

        val warn = buildList {
            if (parallelStrings > 1) add("Parallel LED strings ($parallelStrings P): add current-sharing resistors or matched bin Vf to prevent thermal runaway.")
            if (complianceV > 60.0) add("String voltage ${formatNum(complianceV, 1)} V exceeds 60V SELV — classify as non-SELV insulated fixture.")
        }.joinToString(" ")

        return LedDriverResult(
            isValid = true,
            complianceV = complianceV,
            driverMaxV = driverMaxV,
            outputCurrentMa = outMa,
            dcPowerW = dcW,
            acInputPowerW = acW,
            mainsCurrentA = mainsI,
            annualKwh = annualKwh,
            annualCost = annualCost,
            annualSavingsCost = annualSavings,
            simplePaybackYr = payback,
            warning = warn
        )
    }

    private fun tripTimeSec(
        currentA: Double,
        irA: Double,
        magPickupMult: Double,
        shortTimeDelayMs: Double,
        thermalExp: Double = 2.0
    ): Double {
        if (currentA <= irA * 1.05) return 3600.0
        val ratio = currentA / irA
        val thermalBase = if (shortTimeDelayMs > 0.0) 48.0 else 14.0
        val thermalTime = (thermalBase / (ratio.pow(thermalExp) - 1.0)).coerceIn(0.015, 3600.0)
        val magThreshold = irA * magPickupMult
        return if (currentA >= magThreshold) {
            if (shortTimeDelayMs > 0.0) {
                minOf(thermalTime, shortTimeDelayMs / 1000.0 + 0.020)
            } else {
                0.010 // 10 ms instantaneous magnetic unlatching
            }
        } else {
            if (shortTimeDelayMs > 0.0 && ratio >= 6.0) {
                minOf(thermalTime, shortTimeDelayMs / 1000.0 + 0.020)
            } else {
                thermalTime
            }
        }
    }

    fun computeBreakerTcc(
        upType: UpstreamBreakerType,
        upIrA: Double,
        upIiMult: Double,
        upTsdMs: Double,
        dnType: DownstreamBreakerType,
        dnInA: Double,
        faultKa: Double
    ): TccCoordinationResult {
        if (upIrA <= 0.0 || dnInA <= 0.0 || upIiMult <= 1.0 || faultKa <= 0.0) {
            return TccCoordinationResult(isValid = false, warning = "Enter positive breaker ratings, pickup multiplier, and fault level.")
        }
        val iscA = faultKa * 1000.0
        val effTsd = if (upType.supportsShortTimeDelay) upTsdMs else 0.0
        val upTripMs = tripTimeSec(iscA, upIrA, upIiMult, effTsd) * 1000.0
        val dnTripMs = tripTimeSec(iscA, dnInA, dnType.magPickupMult, 0.0, dnType.thermalExp) * 1000.0
        val marginMs = upTripMs - dnTripMs

        // Find selectivity limit kA where upstream time - downstream time drops below 30 ms
        var limitKa = faultKa
        var foundOverlap = false
        for (iA in generateSequence(dnInA * 1.5) { it * 1.18 }.takeWhile { it <= max(iscA * 1.5, upIrA * 30.0) }) {
            val tu = tripTimeSec(iA, upIrA, upIiMult, effTsd) * 1000.0
            val td = tripTimeSec(iA, dnInA, dnType.magPickupMult, 0.0, dnType.thermalExp) * 1000.0
            if (tu - td < 30.0) {
                limitKa = iA / 1000.0
                foundOverlap = true
                break
            }
        }

        val status = when {
            upIrA <= dnInA * 1.25 -> "OVERLAP / NON-SELECTIVE"
            !foundOverlap && marginMs >= 40.0 -> "FULL SELECTIVE"
            limitKa >= faultKa && marginMs >= 30.0 -> "FULL SELECTIVE"
            limitKa > (dnInA * dnType.magPickupMult) / 1000.0 -> "PARTIAL (${formatNum(limitKa, 1)} kA)"
            else -> "OVERLAP / NON-SELECTIVE"
        }
        val isSelective = status == "FULL SELECTIVE"

        val minI = dnInA * 1.15
        val maxI = max(iscA * 1.4, upIrA * upIiMult * 1.6)
        val steps = 28
        val upCurve = (0..steps).map { idx ->
            val frac = idx.toDouble() / steps
            val iVal = minI * (maxI / minI).pow(frac)
            iVal to tripTimeSec(iVal, upIrA, upIiMult, effTsd)
        }
        val dnCurve = (0..steps).map { idx ->
            val frac = idx.toDouble() / steps
            val iVal = minI * (maxI / minI).pow(frac)
            iVal to tripTimeSec(iVal, dnInA, dnType.magPickupMult, 0.0, dnType.thermalExp)
        }

        val warn = buildList {
            if (upIrA <= dnInA * 1.25) {
                add("Upstream Ir (${upIrA.toInt()} A) is too close to downstream In (${dnInA.toInt()} A) — use ≥ 1.6× ratio.")
            } else if (!isSelective) {
                add("Loss of discrimination above ${formatNum(limitKa, 1)} kA (margin ${marginMs.toInt()} ms at ${formatNum(faultKa, 1)} kA) — add short-time delay tsd or raise upstream Ii.")
            }
        }.joinToString(" ")

        return TccCoordinationResult(
            isValid = true,
            upstreamTripAtIscMs = upTripMs,
            downstreamTripAtIscMs = dnTripMs,
            marginMs = marginMs,
            selectivityStatus = status,
            selectivityLimitKa = limitKa,
            isSelective = isSelective,
            upstreamCurve = upCurve,
            downstreamCurve = dnCurve,
            warning = warn
        )
    }

    fun formatNum(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", value)
}
