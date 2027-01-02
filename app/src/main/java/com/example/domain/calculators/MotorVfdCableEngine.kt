package com.example.domain.calculators

import java.util.Locale
import kotlin.math.acos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

object MotorVfdCableEngine {

    enum class MotorLabTab(val label: String) {
        MOTOR("Motor & Breaker"),
        VFD("VFD & Torque"),
        CABLE("Cable & V-Drop")
    }

    enum class StarterType(val label: String, val inrushMult: Double, val breakerFactor: Double) {
        DOL("DOL", 6.5, 1.50),
        STAR_DELTA("Star-Delta (Y-Δ)", 2.2, 1.25),
        SOFT_START("Soft Starter", 3.2, 1.25),
        VFD("VFD Inverter", 1.5, 1.25)
    }

    data class CableSpec(
        val mm2: Double,
        val cuPvcAmp: Double,
        val cuXlpeAmp: Double,
        val alPvcAmp: Double,
        val alXlpeAmp: Double
    )

    val cableTable = listOf(
        CableSpec(1.5, 17.5, 23.0, 13.5, 18.0),
        CableSpec(2.5, 24.0, 31.0, 18.5, 24.0),
        CableSpec(4.0, 32.0, 42.0, 25.0, 32.0),
        CableSpec(6.0, 41.0, 54.0, 32.0, 42.0),
        CableSpec(10.0, 57.0, 75.0, 44.0, 58.0),
        CableSpec(16.0, 76.0, 100.0, 59.0, 77.0),
        CableSpec(25.0, 101.0, 133.0, 78.0, 102.0),
        CableSpec(35.0, 125.0, 164.0, 96.0, 126.0),
        CableSpec(50.0, 151.0, 198.0, 117.0, 153.0),
        CableSpec(70.0, 192.0, 253.0, 150.0, 196.0),
        CableSpec(95.0, 232.0, 306.0, 181.0, 238.0),
        CableSpec(120.0, 269.0, 354.0, 210.0, 276.0),
        CableSpec(150.0, 300.0, 393.0, 235.0, 311.0),
        CableSpec(185.0, 341.0, 449.0, 268.0, 355.0),
        CableSpec(240.0, 400.0, 528.0, 316.0, 419.0),
        CableSpec(300.0, 458.0, 603.0, 362.0, 479.0)
    )

    private val standardBreakersA = listOf(6, 10, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000)
    private val standardContactorsA = listOf(9, 12, 18, 25, 32, 40, 50, 65, 80, 95, 115, 150, 185, 225, 265, 330, 400, 500, 630, 800)

    data class MotorPreset(
        val id: String,
        val label: String,
        val isThreePhase: Boolean,
        val isHp: Boolean,
        val powerValue: Double,
        val voltageV: Double,
        val pf: Double,
        val efficiencyPct: Double,
        val starter: StarterType,
        val cableLengthM: Double
    )

    data class VfdPreset(
        val id: String,
        val label: String,
        val poles: Int,
        val baseFreqHz: Double,
        val runFreqHz: Double,
        val ratedKw: Double,
        val slipPct: Double
    )

    data class CablePreset(
        val id: String,
        val label: String,
        val isThreePhase: Boolean,
        val currentA: Double,
        val voltageV: Double,
        val lengthM: Double,
        val pf: Double,
        val maxDropPct: Double,
        val isCopper: Boolean,
        val isXlpe: Boolean
    )

    data class MotorSizingResult(
        val isValid: Boolean,
        val powerKw: Double = 0.0,
        val flaA: Double = 0.0,
        val startingCurrentA: Double = 0.0,
        val recommendedBreakerA: Int = 0,
        val recommendedContactorA: Int = 0,
        val overloadSettingA: Double = 0.0,
        val cableSizeMm2: Double = 0.0,
        val cableDropPct: Double = 0.0,
        val warning: String = ""
    )

    data class VfdResult(
        val isValid: Boolean,
        val syncRpmBase: Double = 0.0,
        val syncRpmRun: Double = 0.0,
        val actualRpmBase: Double = 0.0,
        val actualRpmRun: Double = 0.0,
        val ratedTorqueNm: Double = 0.0,
        val availableTorqueNm: Double = 0.0,
        val availableTorquePct: Double = 0.0,
        val shaftPowerKw: Double = 0.0,
        val fanAffinityPowerKw: Double = 0.0,
        val fanEnergySavingPct: Double = 0.0,
        val flowPct: Double = 0.0,
        val headPct: Double = 0.0,
        val inFieldWeakening: Boolean = false,
        val warning: String = ""
    )

    data class CableSizingResult(
        val isValid: Boolean,
        val recommendedMm2: Double = 0.0,
        val ampacityA: Double = 0.0,
        val voltageDropV: Double = 0.0,
        val voltageDropPct: Double = 0.0,
        val powerLossW: Double = 0.0,
        val endVoltageV: Double = 0.0,
        val limitingFactor: String = "",
        val parallelRuns: Int = 1,
        val warning: String = ""
    )

    val motorPresets = listOf(
        MotorPreset("mot_5k5_dol", "5.5kW 400V Pump (DOL)", true, false, 5.5, 400.0, 0.85, 88.0, StarterType.DOL, 25.0),
        MotorPreset("mot_15k_yd", "15kW 400V Comp (Y-Δ)", true, false, 15.0, 400.0, 0.86, 91.0, StarterType.STAR_DELTA, 40.0),
        MotorPreset("mot_37k_vfd", "37kW 400V Fan (VFD)", true, false, 37.0, 400.0, 0.88, 93.0, StarterType.VFD, 55.0),
        MotorPreset("mot_2k2_1ph", "2.2kW 230V 1φ Blower", false, false, 2.2, 230.0, 0.82, 82.0, StarterType.DOL, 20.0)
    )

    val vfdPresets = listOf(
        VfdPreset("vfd_7k5_35hz", "7.5kW 4P Fan (35Hz)", 4, 50.0, 35.0, 7.5, 3.0),
        VfdPreset("vfd_15k_25hz", "15kW 4P Pump (25Hz)", 4, 50.0, 25.0, 15.0, 2.8),
        VfdPreset("vfd_4k_60hz", "4kW 2P Overdrive (60Hz)", 2, 50.0, 60.0, 4.0, 3.2),
        VfdPreset("vfd_11k_45hz", "11kW 6P Conv (45Hz)", 6, 60.0, 45.0, 11.0, 3.0)
    )

    val cablePresets = listOf(
        CablePreset("cbl_45a_40m", "3φ 45A 40m Cu XLPE", true, 45.0, 400.0, 40.0, 0.85, 3.0, true, true),
        CablePreset("cbl_120a_80m", "3φ 120A 80m Al XLPE", true, 120.0, 400.0, 80.0, 0.85, 3.0, false, true),
        CablePreset("cbl_20a_30m", "1φ 20A 30m Cu PVC", false, 20.0, 230.0, 30.0, 0.90, 3.0, true, false),
        CablePreset("cbl_250a_60m", "3φ 250A 60m Feeder", true, 250.0, 415.0, 60.0, 0.88, 2.5, true, true)
    )

    fun computeMotor(
        isThreePhase: Boolean,
        isHp: Boolean,
        powerValue: Double,
        voltageV: Double,
        pf: Double,
        efficiencyPct: Double,
        starter: StarterType,
        cableLengthM: Double
    ): MotorSizingResult {
        if (powerValue <= 0.0 || voltageV <= 0.0 || pf <= 0.0 || efficiencyPct <= 0.0) {
            return MotorSizingResult(isValid = false, warning = "Enter positive values for power, voltage, PF, and efficiency.")
        }
        val powerKw = if (isHp) powerValue * 0.7457 else powerValue
        val powerW = powerKw * 1000.0
        val eff = (efficiencyPct / 100.0).coerceIn(0.20, 1.0)
        val clampedPf = pf.coerceIn(0.20, 1.0)
        val denom = if (isThreePhase) sqrt(3.0) * voltageV * eff * clampedPf else voltageV * eff * clampedPf
        val fla = powerW / denom
        val startingA = fla * starter.inrushMult

        val minBreaker = fla * starter.breakerFactor
        val breakerA = standardBreakersA.firstOrNull { it >= minBreaker } ?: standardBreakersA.last()
        val contactorA = standardContactorsA.firstOrNull { it >= fla } ?: standardContactorsA.last()

        val cable = computeCable(
            isThreePhase = isThreePhase,
            currentA = fla * 1.25,
            voltageV = voltageV,
            lengthM = cableLengthM.coerceAtLeast(1.0),
            pf = clampedPf,
            maxDropPct = 3.0,
            isCopper = true,
            isXlpe = true
        )

        val warning = buildString {
            if (starter == StarterType.DOL && powerKw >= 11.0) {
                append("Motor ≥ 11 kW on DOL causes heavy inrush (${formatNum(startingA, 0)} A). Consider Star-Delta, Soft Starter, or VFD.")
            }
            if (!isThreePhase && powerKw > 4.0) {
                if (isNotEmpty()) append(" ")
                append("Large single-phase motor (>4 kW): verify utility phase imbalance limits.")
            }
            if (fla > standardBreakersA.last()) {
                if (isNotEmpty()) append(" ")
                append("Current exceeds 1000 A standard breaker frame; evaluate ACB switchgear.")
            }
        }

        return MotorSizingResult(
            isValid = true,
            powerKw = powerKw,
            flaA = fla,
            startingCurrentA = startingA,
            recommendedBreakerA = breakerA,
            recommendedContactorA = contactorA,
            overloadSettingA = fla,
            cableSizeMm2 = cable.recommendedMm2,
            cableDropPct = cable.voltageDropPct,
            warning = warning
        )
    }

    fun computeVfd(
        poles: Int,
        baseFreqHz: Double,
        runFreqHz: Double,
        ratedKw: Double,
        slipPct: Double
    ): VfdResult {
        if (poles < 2 || baseFreqHz <= 0.0 || runFreqHz <= 0.0 || ratedKw <= 0.0) {
            return VfdResult(isValid = false, warning = "Enter positive values for frequency, poles, and rated kW.")
        }
        val slipFrac = (slipPct / 100.0).coerceIn(0.0, 0.25)
        val syncBase = (120.0 * baseFreqHz) / poles
        val syncRun = (120.0 * runFreqHz) / poles
        val actualBase = (syncBase * (1.0 - slipFrac)).coerceAtLeast(1.0)
        val slipRpm = syncBase * slipFrac
        val actualRun = (syncRun - slipRpm).coerceAtLeast(0.0)

        val ratedTorque = (9550.0 * ratedKw) / actualBase
        val ratio = runFreqHz / baseFreqHz
        val inFieldWeakening = runFreqHz > baseFreqHz
        val availableTorque = if (inFieldWeakening) ratedTorque * (baseFreqHz / runFreqHz) else ratedTorque
        val availableTorquePct = (availableTorque / ratedTorque) * 100.0
        val shaftPower = if (inFieldWeakening) ratedKw else ratedKw * ratio

        val clampedFanRatio = ratio.coerceAtMost(1.30)
        val fanPower = ratedKw * clampedFanRatio * clampedFanRatio * clampedFanRatio
        val savingsPct = ((1.0 - (ratio * ratio * ratio)) * 100.0).coerceIn(0.0, 100.0)

        val warning = when {
            runFreqHz > baseFreqHz * 1.2 -> "Overspeed (>120% base Hz): verify rotor balance, bearings, and reduced torque (${formatNum(availableTorquePct, 0)}%)."
            inFieldWeakening -> "Field-weakening zone: constant power, torque drops as 1/f (${formatNum(availableTorquePct, 0)}% rated)."
            runFreqHz < 15.0 -> "Low speed (<15 Hz): shaft-mounted cooling fan loses airflow; check motor temperature rise."
            else -> ""
        }

        return VfdResult(
            isValid = true,
            syncRpmBase = syncBase,
            syncRpmRun = syncRun,
            actualRpmBase = actualBase,
            actualRpmRun = actualRun,
            ratedTorqueNm = ratedTorque,
            availableTorqueNm = availableTorque,
            availableTorquePct = availableTorquePct,
            shaftPowerKw = shaftPower,
            fanAffinityPowerKw = fanPower,
            fanEnergySavingPct = savingsPct,
            flowPct = ratio * 100.0,
            headPct = ratio * ratio * 100.0,
            inFieldWeakening = inFieldWeakening,
            warning = warning
        )
    }

    fun computeCable(
        isThreePhase: Boolean,
        currentA: Double,
        voltageV: Double,
        lengthM: Double,
        pf: Double,
        maxDropPct: Double,
        isCopper: Boolean,
        isXlpe: Boolean
    ): CableSizingResult {
        if (currentA <= 0.0 || voltageV <= 0.0 || lengthM <= 0.0 || maxDropPct <= 0.0) {
            return CableSizingResult(isValid = false, warning = "Enter positive values for current, voltage, length, and max drop %.")
        }
        val clampedPf = pf.coerceIn(0.20, 1.0)
        val sinPhi = sin(acos(clampedPf))
        val rho = if (isCopper) 0.0225 else 0.036 // Ω·mm²/m at ~75°C operating temp
        val xPerM = 0.00008 // Ω/m typical LV multicore reactance
        val dropFactor = if (isThreePhase) sqrt(3.0) else 2.0
        val lossFactor = if (isThreePhase) 3.0 else 2.0

        fun ampOf(spec: CableSpec): Double = when {
            isCopper && isXlpe -> spec.cuXlpeAmp
            isCopper && !isXlpe -> spec.cuPvcAmp
            !isCopper && isXlpe -> spec.alXlpeAmp
            else -> spec.alPvcAmp
        }

        fun calcDrop(mm2: Double, runCurrent: Double): Pair<Double, Double> {
            val rPerM = rho / mm2
            val vDrop = dropFactor * runCurrent * lengthM * (rPerM * clampedPf + xPerM * sinPhi)
            val pct = (vDrop / voltageV) * 100.0
            return vDrop to pct
        }

        val ampOnly = cableTable.firstOrNull { ampOf(it) >= currentA }
        val both = cableTable.firstOrNull { ampOf(it) >= currentA && calcDrop(it.mm2, currentA).second <= maxDropPct }

        if (both != null) {
            val (vDrop, pct) = calcDrop(both.mm2, currentA)
            val rPerM = rho / both.mm2
            val lossW = lossFactor * currentA * currentA * rPerM * lengthM
            val limit = if (ampOnly != null && both.mm2 > ampOnly.mm2) "Voltage Drop" else "Ampacity"
            val warn = if (pct > 3.0) "Voltage drop exceeds 3% branch circuit recommendation." else ""
            return CableSizingResult(
                isValid = true,
                recommendedMm2 = both.mm2,
                ampacityA = ampOf(both),
                voltageDropV = vDrop,
                voltageDropPct = pct,
                powerLossW = lossW,
                endVoltageV = (voltageV - vDrop).coerceAtLeast(0.0),
                limitingFactor = limit,
                parallelRuns = 1,
                warning = warn
            )
        }

        // Parallel runs fallback for high currents / long feeders
        val maxSpec = cableTable.last()
        val maxAmp = ampOf(maxSpec)
        var runs = 2
        while (runs <= 8) {
            val perRunA = currentA / runs
            val (_, pct) = calcDrop(maxSpec.mm2, perRunA)
            if (maxAmp >= perRunA && pct <= maxDropPct) break
            runs++
        }
        val perRunA = currentA / runs
        val (vDrop, pct) = calcDrop(maxSpec.mm2, perRunA)
        val rPerM = rho / maxSpec.mm2
        val lossW = lossFactor * perRunA * perRunA * rPerM * lengthM * runs
        return CableSizingResult(
            isValid = true,
            recommendedMm2 = maxSpec.mm2,
            ampacityA = maxAmp * runs,
            voltageDropV = vDrop,
            voltageDropPct = pct,
            powerLossW = lossW,
            endVoltageV = (voltageV - vDrop).coerceAtLeast(0.0),
            limitingFactor = "Parallel ($runs×)",
            parallelRuns = runs,
            warning = "Single ${formatNum(maxSpec.mm2, 0)} mm² run insufficient; use $runs parallel runs per phase."
        )
    }

    private val standardAcBreakersA = listOf(6, 10, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500)

    data class AcBreakerRecommendation(
        val ratingA: Int,
        val designCurrentA: Double,
        val breakerType: String,
        val polesLabel: String
    )

    data class AcFeederSizingResult(
        val inverterAcKw: Double,
        val ratedCurrentA: Double,
        val recommendedBreakerA: Int,
        val breakerType: String,
        val breakerPoles: String,
        val cableResult: CableSizingResult
    )

    fun recommendBreakerForCurrent(
        ratedCurrentA: Double,
        isThreePhase: Boolean = true,
        continuousFactor: Double = 1.25
    ): AcBreakerRecommendation {
        val safeI = ratedCurrentA.coerceAtLeast(0.5)
        val designI = safeI * continuousFactor.coerceAtLeast(1.0)
        val ratingA = standardAcBreakersA.firstOrNull { it >= designI } ?: standardAcBreakersA.last()
        val breakerType = when {
            ratingA <= 100 -> "MCB"
            ratingA <= 800 -> "MCCB"
            else -> "ACB"
        }
        val poles = if (isThreePhase) "4P" else "2P"
        return AcBreakerRecommendation(
            ratingA = ratingA,
            designCurrentA = designI,
            breakerType = breakerType,
            polesLabel = poles
        )
    }

    fun recommendAcFeederForInverter(
        inverterAcKw: Double,
        isThreePhase: Boolean = true,
        voltageV: Double = if (isThreePhase) 400.0 else 230.0,
        cableLengthM: Double = 30.0,
        pf: Double = 0.99,
        maxDropPct: Double = 1.5,
        isCopper: Boolean = true,
        isXlpe: Boolean = true
    ): AcFeederSizingResult {
        val safeKw = inverterAcKw.coerceAtLeast(0.5)
        val safeV = voltageV.coerceAtLeast(100.0)
        val safePf = pf.coerceIn(0.5, 1.0)
        val ratedCurrent = if (isThreePhase) {
            (safeKw * 1000.0) / (sqrt(3.0) * safeV * safePf)
        } else {
            (safeKw * 1000.0) / (safeV * safePf)
        }
        val brk = recommendBreakerForCurrent(ratedCurrent, isThreePhase = isThreePhase)
        val cable = computeCable(
            isThreePhase = isThreePhase,
            currentA = ratedCurrent * 1.15,
            voltageV = safeV,
            lengthM = cableLengthM.coerceAtLeast(1.0),
            pf = safePf,
            maxDropPct = maxDropPct.coerceIn(0.5, 5.0),
            isCopper = isCopper,
            isXlpe = isXlpe
        )
        return AcFeederSizingResult(
            inverterAcKw = safeKw,
            ratedCurrentA = ratedCurrent,
            recommendedBreakerA = brk.ratingA,
            breakerType = brk.breakerType,
            breakerPoles = brk.polesLabel,
            cableResult = cable
        )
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
