package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

object EarthingFaultLightningEngine {

    enum class EflTab(val label: String) {
        EARTHING("Earthing Grid"),
        FAULT("Fault Current"),
        LIGHTNING("Lightning (IEC)")
    }

    enum class EarthConductorMaterial(val label: String, val kFactor: Double) {
        COPPER("Copper (Cu)", 143.0),
        ALUMINUM("Aluminum (Al)", 94.0),
        GI_STEEL("GI Steel", 80.0)
    }

    enum class BreakerStatus(val label: String) {
        PASS("Safe Margin"),
        MARGINAL("Marginal"),
        UPGRADE("Upgrade Breaker")
    }

    enum class LplLevel(val label: String, val sphereRadiusM: Double, val spacingM: Double, val baseAngleDeg: Double) {
        LPL_I("LPL I (20m)", 20.0, 10.0, 25.0),
        LPL_II("LPL II (30m)", 30.0, 10.0, 35.0),
        LPL_III("LPL III (45m)", 45.0, 15.0, 45.0),
        LPL_IV("LPL IV (60m)", 60.0, 20.0, 55.0)
    }

    data class EarthingPreset(
        val label: String,
        val rhoOhmM: Double,
        val rodLengthM: Double,
        val rodDiamMm: Double,
        val rodCount: Int,
        val gridAreaM2: Double,
        val totalBuriedM: Double,
        val burialDepthM: Double,
        val faultCurrentKa: Double,
        val faultTimeSec: Double,
        val material: EarthConductorMaterial
    )

    data class FaultPreset(
        val label: String,
        val xfmrKva: Double,
        val xfmrZpct: Double,
        val vLineV: Double,
        val rxRatio: Double,
        val cableLenM: Double,
        val cableMm2: Double,
        val isCopper: Boolean,
        val breakerKa: Double
    )

    data class LightningPreset(
        val label: String,
        val lpl: LplLevel,
        val rodHeightM: Double,
        val buildingWidthM: Double,
        val buildingLengthM: Double,
        val buildingHeightM: Double
    )

    data class EarthingResult(
        val isValid: Boolean,
        val singleRodOhm: Double,
        val rodArrayOhm: Double,
        val matGridOhm: Double,
        val combinedOhm: Double,
        val targetMet: Boolean,
        val minConductorMm2: Double,
        val estTouchV: Double,
        val estStepV: Double,
        val allowTouch50kgV: Double,
        val allowStep50kgV: Double,
        val formulaText: String,
        val guidance: String
    )

    data class FaultResult(
        val isValid: Boolean,
        val xfmrFlcA: Double,
        val busIsc3PhKa: Double,
        val busPeakIpKa: Double,
        val faultMva: Double,
        val slgEstKa: Double,
        val cableZOhm: Double,
        val endIsc3PhKa: Double,
        val status: BreakerStatus,
        val utilizationPct: Double,
        val recommendedBreakerKa: Double,
        val formulaText: String,
        val note: String
    )

    data class LightningResult(
        val isValid: Boolean,
        val sphereRadiusM: Double,
        val protectionAngleDeg: Double,
        val protectedRadiusM: Double,
        val effectiveHeightAboveRoofM: Double,
        val perimeterM: Double,
        val downConductorCount: Int,
        val minSpacingM: Double,
        val spdClassText: String,
        val spdIimpKa: String,
        val coversBuilding: Boolean,
        val formulaText: String
    )

    private val standardBreakerKa = listOf(6.0, 10.0, 16.0, 25.0, 36.0, 50.0, 65.0, 85.0, 100.0)

    val earthingPresets = listOf(
        EarthingPreset("Substation 100 Ω·m", 100.0, 3.0, 20.0, 8, 400.0, 220.0, 0.8, 25.0, 0.5, EarthConductorMaterial.COPPER),
        EarthingPreset("Clay Plant 40 Ω·m", 40.0, 3.0, 16.0, 4, 100.0, 80.0, 0.6, 16.0, 0.5, EarthConductorMaterial.COPPER),
        EarthingPreset("Rocky Site 300 Ω·m", 300.0, 3.0, 20.0, 12, 600.0, 320.0, 0.8, 20.0, 0.5, EarthConductorMaterial.GI_STEEL),
        EarthingPreset("Building Pit 80 Ω·m", 80.0, 2.5, 16.0, 2, 16.0, 20.0, 0.5, 10.0, 0.3, EarthConductorMaterial.COPPER)
    )

    val faultPresets = listOf(
        FaultPreset("1000kVA 5%Z 400V", 1000.0, 5.0, 400.0, 5.0, 25.0, 185.0, true, 36.0),
        FaultPreset("1600kVA 6%Z 400V", 1600.0, 6.0, 400.0, 7.0, 10.0, 240.0, true, 50.0),
        FaultPreset("500kVA 4%Z Remote", 500.0, 4.0, 400.0, 4.0, 85.0, 95.0, false, 25.0),
        FaultPreset("2500kVA 6.25%Z Tight", 2500.0, 6.25, 415.0, 8.0, 5.0, 300.0, true, 50.0)
    )

    val lightningPresets = listOf(
        LightningPreset("Substation LPL I", LplLevel.LPL_I, 12.0, 14.0, 20.0, 6.0),
        LightningPreset("Factory Roof LPL II", LplLevel.LPL_II, 10.0, 20.0, 36.0, 8.0),
        LightningPreset("Warehouse LPL III", LplLevel.LPL_III, 8.0, 25.0, 40.0, 9.0),
        LightningPreset("Office Tower LPL II", LplLevel.LPL_II, 6.0, 12.0, 18.0, 20.0)
    )

    fun computeEarthing(
        rhoOhmM: Double,
        rodLengthM: Double,
        rodDiamMm: Double,
        rodCount: Int,
        gridAreaM2: Double,
        totalBuriedM: Double,
        burialDepthM: Double,
        faultCurrentKa: Double,
        faultTimeSec: Double,
        material: EarthConductorMaterial
    ): EarthingResult {
        val dM = rodDiamMm / 1000.0
        if (rhoOhmM <= 0.0 || rodLengthM <= 0.2 || dM <= 0.002 || rodCount <= 0 ||
            gridAreaM2 <= 0.0 || totalBuriedM <= 0.0 || burialDepthM < 0.1 ||
            faultCurrentKa <= 0.0 || faultTimeSec <= 0.01
        ) {
            return EarthingResult(
                isValid = false, singleRodOhm = 0.0, rodArrayOhm = 0.0, matGridOhm = 0.0,
                combinedOhm = 0.0, targetMet = false, minConductorMm2 = 0.0,
                estTouchV = 0.0, estStepV = 0.0, allowTouch50kgV = 0.0, allowStep50kgV = 0.0,
                formulaText = "R = (ρ/2πL)·[ln(4L/d)−1] | A = I·√t / K",
                guidance = "Enter valid soil resistivity, rod geometry, grid area, and fault duration."
            )
        }

        // Dwight single-rod resistance
        val ratio = (4.0 * rodLengthM / dM).coerceAtLeast(3.0)
        val rSingle = (rhoOhmM / (2.0 * PI * rodLengthM)) * (ln(ratio) - 1.0).coerceAtLeast(0.5)

        // Practical spacing factor (~1.15–1.35 for typical spacing ≥ L)
        val spacingEfficiency = when {
            rodCount == 1 -> 1.0
            rodCount <= 4 -> 0.85
            rodCount <= 8 -> 0.78
            else -> 0.72
        }
        val rRodArray = rSingle / (rodCount * spacingEfficiency)

        // Sverak IEEE 80 simplified ground mat resistance
        val sqrt20OverA = sqrt(20.0 / gridAreaM2)
        val rMat = rhoOhmM * ((1.0 / totalBuriedM) + (1.0 / sqrt(20.0 * gridAreaM2)) * (1.0 + 1.0 / (1.0 + burialDepthM * sqrt20OverA)))

        // Combined resistance (rods in parallel with mat, 0.9 mutual coupling factor)
        val rCombined = (rMat * rRodArray) / (rMat + rRodArray) * 1.05

        // Adiabatic earth conductor sizing (IEC 60364 / IEEE 80 simplified)
        val minConductorMm2 = (faultCurrentKa * 1000.0 * sqrt(faultTimeSec)) / material.kFactor

        // IEEE 80 allowable touch & step voltage (50 kg body, 0.1m crushed rock rho_s = 3000 Ω·m)
        val rhoSurface = 3000.0
        val cs = (1.0 - (0.09 * (1.0 - rhoOhmM / rhoSurface)) / (2.0 * 0.1 + 0.09)).coerceIn(0.65, 1.0)
        val allowTouch = (1000.0 + 1.5 * cs * rhoSurface) * (0.116 / sqrt(faultTimeSec))
        val allowStep = (1000.0 + 6.0 * cs * rhoSurface) * (0.116 / sqrt(faultTimeSec))

        // Estimate GPR-based mesh touch/step fraction (typical well-meshed grid: Km*Ki ~ 0.35, Ks*Ki ~ 0.22)
        val gpr = (faultCurrentKa * 1000.0 * 0.45) * rCombined // 0.45 split factor
        val estTouch = gpr * 0.32
        val estStep = gpr * 0.20

        val targetMet = rCombined <= 1.0 && estTouch <= allowTouch
        val guidance = when {
            rCombined > 5.0 -> "Resistance > 5 Ω: add deeper rods, enlarge mat area, or apply soil enhancement backfill."
            rCombined > 1.0 -> "Acceptable for LV/general buildings (< 5 Ω); lower below 1 Ω for HV substations."
            estTouch > allowTouch -> "Grid R ≤ 1 Ω, but touch voltage exceeds IEEE 80 limit — add closer mesh spacing or crushed rock layer."
            else -> "Meets IEEE 80 substation target (≤ 1 Ω) and touch/step voltage limits."
        }

        return EarthingResult(
            isValid = true,
            singleRodOhm = rSingle,
            rodArrayOhm = rRodArray,
            matGridOhm = rMat,
            combinedOhm = rCombined,
            targetMet = targetMet,
            minConductorMm2 = minConductorMm2,
            estTouchV = estTouch,
            estStepV = estStep,
            allowTouch50kgV = allowTouch,
            allowStep50kgV = allowStep,
            formulaText = "Sverak R = ρ[1/Lt + (1/√20A)(1 + 1/(1+h√(20/A)))] | A = I·√t/K",
            guidance = guidance
        )
    }

    fun computeFault(
        xfmrKva: Double,
        xfmrZpct: Double,
        vLineV: Double,
        rxRatio: Double,
        cableLenM: Double,
        cableMm2: Double,
        isCopper: Boolean,
        breakerKa: Double
    ): FaultResult {
        if (xfmrKva <= 0.0 || xfmrZpct <= 0.0 || vLineV <= 0.0 || rxRatio <= 0.0 ||
            cableLenM < 0.0 || cableMm2 <= 0.0 || breakerKa <= 0.0
        ) {
            return FaultResult(
                isValid = false, xfmrFlcA = 0.0, busIsc3PhKa = 0.0, busPeakIpKa = 0.0,
                faultMva = 0.0, slgEstKa = 0.0, cableZOhm = 0.0, endIsc3PhKa = 0.0,
                status = BreakerStatus.PASS, utilizationPct = 0.0, recommendedBreakerKa = 0.0,
                formulaText = "Isc = S/(√3·V·Zpu) | Ip = κ·√2·Isc",
                note = "Enter valid transformer kVA, %Z, voltage, cable size, and breaker kA rating."
            )
        }

        val sqrt3 = sqrt(3.0)
        val zPu = xfmrZpct / 100.0
        val flcA = (xfmrKva * 1000.0) / (sqrt3 * vLineV)
        val busIscA = flcA / zPu
        val busIscKa = busIscA / 1000.0
        val faultMva = (xfmrKva / 1000.0) / zPu

        // IEC 60909 peak factor kappa = 1.02 + 0.98 * exp(-3 / (X/R))
        val kappa = 1.02 + 0.98 * exp(-3.0 / rxRatio.coerceAtLeast(0.1))
        val peakIpKa = kappa * sqrt(2.0) * busIscKa

        // Source impedance per phase (ohms)
        val zBusOhm = (vLineV * vLineV) / (xfmrKva * 1000.0) * zPu
        val xBus = zBusOhm * (rxRatio / sqrt(1.0 + rxRatio * rxRatio))
        val rBus = zBusOhm / sqrt(1.0 + rxRatio * rxRatio)

        // Cable impedance (single run to fault point)
        val rhoConductor = if (isCopper) 0.0225 else 0.036 // Ω·mm²/m at ~75°C
        val rCable = (rhoConductor * cableLenM) / cableMm2
        val xCable = 0.00008 * cableLenM // ~0.08 mΩ/m LV cable
        val zCable = sqrt(rCable * rCable + xCable * xCable)

        val zTotal = sqrt((rBus + rCable) * (rBus + rCable) + (xBus + xCable) * (xBus + xCable))
        val endIscKa = ((vLineV / sqrt3) / zTotal.coerceAtLeast(1e-9)) / 1000.0
        val slgEstKa = busIscKa * 0.85 // typical solidly earthed Dyn11

        val utilization = (busIscKa / breakerKa) * 100.0
        val status = when {
            busIscKa > breakerKa -> BreakerStatus.UPGRADE
            busIscKa > breakerKa * 0.80 -> BreakerStatus.MARGINAL
            else -> BreakerStatus.PASS
        }
        val recBreaker = standardBreakerKa.firstOrNull { it >= busIscKa * 1.15 } ?: 100.0

        val note = when (status) {
            BreakerStatus.UPGRADE -> "Bus fault ${formatNum(busIscKa, 1)} kA exceeds breaker ${formatNum(breakerKa, 0)} kA Icu! Upgrade to ≥ ${formatNum(recBreaker, 0)} kA."
            BreakerStatus.MARGINAL -> "Breaker is within 20% of bus fault level; consider ${formatNum(recBreaker, 0)} kA for future upstream growth."
            BreakerStatus.PASS -> "Breaker breaking capacity (${formatNum(breakerKa, 0)} kA) safely clears the ${formatNum(busIscKa, 1)} kA bus fault."
        }

        return FaultResult(
            isValid = true,
            xfmrFlcA = flcA,
            busIsc3PhKa = busIscKa,
            busPeakIpKa = peakIpKa,
            faultMva = faultMva,
            slgEstKa = slgEstKa,
            cableZOhm = zCable,
            endIsc3PhKa = endIscKa,
            status = status,
            utilizationPct = utilization,
            recommendedBreakerKa = recBreaker,
            formulaText = "Isc = S/(√3·V·Zpu) | κ = 1.02 + 0.98·e^(−3/(X/R))",
            note = note
        )
    }

    fun computeLightning(
        lpl: LplLevel,
        rodHeightM: Double,
        buildingWidthM: Double,
        buildingLengthM: Double,
        buildingHeightM: Double
    ): LightningResult {
        if (rodHeightM <= 0.5 || buildingWidthM <= 0.5 || buildingLengthM <= 0.5 || buildingHeightM <= 0.5) {
            return LightningResult(
                isValid = false, sphereRadiusM = lpl.sphereRadiusM, protectionAngleDeg = 0.0,
                protectedRadiusM = 0.0, effectiveHeightAboveRoofM = 0.0, perimeterM = 0.0,
                downConductorCount = 2, minSpacingM = lpl.spacingM, spdClassText = "", spdIimpKa = "",
                coversBuilding = false, formulaText = "r = h · tan(α)"
            )
        }

        // IEC 62305 protective angle decreases gently with higher total height
        val totalH = buildingHeightM + rodHeightM
        val heightPenalty = ((totalH - 10.0) / 3.0).coerceIn(0.0, 20.0)
        val alphaDeg = (lpl.baseAngleDeg - heightPenalty * 0.6).coerceIn(18.0, 65.0)
        val rad = alphaDeg * PI / 180.0
        val protectedRadius = rodHeightM * tan(rad)

        val perimeter = 2.0 * (buildingWidthM + buildingLengthM)
        val downCount = max(2, kotlin.math.ceil(perimeter / lpl.spacingM).toInt())
        val halfDiag = sqrt(buildingWidthM * buildingWidthM + buildingLengthM * buildingLengthM) / 2.0
        val coversBuilding = protectedRadius >= halfDiag

        val (spdClass, spdIimp) = when (lpl) {
            LplLevel.LPL_I -> "Type 1 + Type 2 (Main DB)" to "25 kA/pole (10/350 µs)"
            LplLevel.LPL_II -> "Type 1 + Type 2 (Main DB)" to "18.75 kA/pole (10/350 µs)"
            LplLevel.LPL_III -> "Type 1 / 2 Combined" to "12.5 kA/pole (10/350 µs)"
            LplLevel.LPL_IV -> "Type 2 (Sub DB / Panel)" to "40 kA (8/20 µs)"
        }

        return LightningResult(
            isValid = true,
            sphereRadiusM = lpl.sphereRadiusM,
            protectionAngleDeg = alphaDeg,
            protectedRadiusM = protectedRadius,
            effectiveHeightAboveRoofM = rodHeightM,
            perimeterM = perimeter,
            downConductorCount = downCount,
            minSpacingM = lpl.spacingM,
            spdClassText = spdClass,
            spdIimpKa = spdIimp,
            coversBuilding = coversBuilding,
            formulaText = "r_p = h · tan(α) | N_down ≥ max(2, ⌈P / d_LPL⌉)"
        )
    }

    fun formatNum(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return "—"
        val s = String.format(Locale.US, "%.${decimals}f", value)
        return if (decimals > 0) s.trimEnd('0').trimEnd('.') else s
    }
}
