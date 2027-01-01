package com.example.domain.calculators

import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sqrt

object BusbarTrayEngine {

    enum class BusbarTab(val label: String) {
        BUSBAR("Cu/Al Busbar"),
        CABLE_TRAY("Cable Tray Fill"),
        THERMAL_DERATE("Thermal Derating")
    }

    enum class BusbarMaterial(
        val label: String,
        val rho20OhmMm2PerM: Double,
        val alpha20PerC: Double,
        val kAdiabatic: Double,
        val densityKgPerDm3: Double,
        val conductivityFactor: Double
    ) {
        COPPER("Copper (ETP)", 0.0178, 0.00393, 176.0, 8.96, 1.00),
        ALUMINUM("Aluminum (6101)", 0.0286, 0.00403, 116.0, 2.70, 0.78)
    }

    enum class BusbarEnclosure(val label: String, val factor: Double) {
        VENTILATED("Open / Ventilated", 1.00),
        IP31_PANEL("IP31 Switchboard", 0.88),
        IP54_CUBICLE("IP54 Sealed Cubicle", 0.78)
    }

    enum class TrayType(val label: String, val maxFillPercent: Double, val thermalFactor: Double) {
        LADDER("Cable Ladder", 50.0, 1.00),
        PERFORATED("Perforated Tray", 40.0, 0.97),
        SOLID_BOTTOM("Solid Bottom Tray", 40.0, 0.92)
    }

    enum class CableInsulation(val label: String, val maxTempC: Double, val refAmbientC: Double) {
        XLPE_90("XLPE (90°C)", 90.0, 30.0),
        PVC_70("PVC (70°C)", 70.0, 30.0)
    }

    enum class InstallMethod(val label: String, val methodFactor: Double) {
        TRAY_SPACED("Tray / Ladder (Spaced)", 1.00),
        TRAY_TOUCHING("Tray (Touching)", 0.88),
        CONDUIT_WALL("Conduit / Trunking", 0.78),
        BURIED_DUCT("Buried Duct Bank", 0.82)
    }

    data class BusbarPreset(
        val id: String,
        val label: String,
        val material: BusbarMaterial,
        val widthMm: Double,
        val thicknessMm: Double,
        val barsPerPhase: Int,
        val ambientC: Double,
        val maxTempC: Double,
        val enclosure: BusbarEnclosure,
        val tinPlated: Boolean,
        val loadA: Double,
        val faultKa: Double,
        val faultSec: Double
    )

    data class BusbarResult(
        val isValid: Boolean,
        val totalAreaMm2: Double = 0.0,
        val ratedAmpacityA: Double = 0.0,
        val utilizationPct: Double = 0.0,
        val currentDensityAPerMm2: Double = 0.0,
        val hotResistanceMOhmPerM: Double = 0.0,
        val powerLossWPerMPerPhase: Double = 0.0,
        val minFaultAreaMm2: Double = 0.0,
        val faultPass: Boolean = true,
        val weightKgPerM3Ph: Double = 0.0,
        val warning: String = ""
    )

    data class TrayPreset(
        val id: String,
        val label: String,
        val trayWidthMm: Double,
        val trayHeightMm: Double,
        val trayType: TrayType,
        val cableCount: Int,
        val cableOdMm: Double,
        val singleCableAmpA: Double,
        val spacedOneDiam: Boolean
    )

    data class TrayResult(
        val isValid: Boolean,
        val usableAreaMm2: Double = 0.0,
        val totalCableAreaMm2: Double = 0.0,
        val fillPercent: Double = 0.0,
        val maxAllowedFillPercent: Double = 40.0,
        val recommendedWidthMm: Int = 300,
        val layersNeeded: Int = 1,
        val groupingFactor: Double = 1.0,
        val effectiveAmpacityPerCableA: Double = 0.0,
        val estWeightKgPerM: Double = 0.0,
        val warning: String = ""
    )

    data class ThermalPreset(
        val id: String,
        val label: String,
        val insulation: CableInsulation,
        val nominalAmpA: Double,
        val ambientC: Double,
        val circuits: Int,
        val method: InstallMethod,
        val soilResistivity: Double,
        val designLoadA: Double
    )

    data class ThermalDerateResult(
        val isValid: Boolean,
        val tempFactorKt: Double = 1.0,
        val groupingFactorKg: Double = 1.0,
        val methodFactor: Double = 1.0,
        val soilFactorKs: Double = 1.0,
        val combinedFactorK: Double = 1.0,
        val deratedAmpacityA: Double = 0.0,
        val utilizationPct: Double = 0.0,
        val warning: String = ""
    )

    val busbarPresets = listOf(
        BusbarPreset("cu_400", "400A Cu 40×5", BusbarMaterial.COPPER, 40.0, 5.0, 1, 35.0, 70.0, BusbarEnclosure.IP31_PANEL, true, 360.0, 25.0, 1.0),
        BusbarPreset("cu_1600", "1600A Cu 2×80×10", BusbarMaterial.COPPER, 80.0, 10.0, 2, 40.0, 90.0, BusbarEnclosure.IP31_PANEL, true, 1450.0, 50.0, 1.0),
        BusbarPreset("al_1600", "1600A Al 2×100×10", BusbarMaterial.ALUMINUM, 100.0, 10.0, 2, 40.0, 85.0, BusbarEnclosure.IP31_PANEL, true, 1300.0, 36.0, 1.0),
        BusbarPreset("cu_3200", "3200A Main PCC", BusbarMaterial.COPPER, 120.0, 10.0, 3, 40.0, 95.0, BusbarEnclosure.VENTILATED, true, 2850.0, 65.0, 1.0)
    )

    val trayPresets = listOf(
        TrayPreset("pwr_tray", "4× 4C-95mm² Feeder", 300.0, 60.0, TrayType.PERFORATED, 4, 38.0, 235.0, false),
        TrayPreset("ctrl_tray", "12× Control 12mm", 200.0, 50.0, TrayType.PERFORATED, 12, 12.0, 24.0, false),
        TrayPreset("ht_ladder", "6× HV Ladder", 450.0, 100.0, TrayType.LADDER, 6, 46.0, 360.0, true),
        TrayPreset("pv_solid", "10× PV 10mm²", 150.0, 50.0, TrayType.SOLID_BOTTOM, 10, 8.5, 42.0, false)
    )

    val thermalPresets = listOf(
        ThermalPreset("xlpe_6grp", "6× XLPE @ 40°C", CableInsulation.XLPE_90, 180.0, 40.0, 6, InstallMethod.TRAY_TOUCHING, 2.5, 85.0),
        ThermalPreset("pvc_cond", "PVC Conduit 45°C", CableInsulation.PVC_70, 68.0, 45.0, 3, InstallMethod.CONDUIT_WALL, 2.5, 34.0),
        ThermalPreset("buried_2", "Buried Duct 2.0", CableInsulation.XLPE_90, 320.0, 30.0, 4, InstallMethod.BURIED_DUCT, 2.0, 165.0),
        ThermalPreset("roof_pv", "Roof Conduit 55°C", CableInsulation.XLPE_90, 55.0, 55.0, 4, InstallMethod.CONDUIT_WALL, 2.5, 24.0)
    )

    private val multiBarFactor = mapOf(1 to 1.00, 2 to 1.72, 3 to 2.30, 4 to 2.78)
    private val stdTrayWidthsMm = listOf(100, 150, 200, 300, 400, 450, 500, 600, 750, 900)

    fun computeBusbar(
        material: BusbarMaterial,
        widthMm: Double,
        thicknessMm: Double,
        barsPerPhase: Int,
        ambientTempC: Double,
        maxBusTempC: Double,
        enclosure: BusbarEnclosure,
        isTinPlated: Boolean,
        loadCurrentA: Double,
        faultIscKa: Double,
        faultTimeSec: Double
    ): BusbarResult {
        if (widthMm <= 0.0 || thicknessMm <= 0.0 || barsPerPhase <= 0 || loadCurrentA < 0.0) {
            return BusbarResult(isValid = false, warning = "Enter positive busbar dimensions, bar count, and current.")
        }
        val deltaT = maxBusTempC - ambientTempC
        if (deltaT <= 2.0) {
            return BusbarResult(isValid = false, warning = "Max busbar temperature must exceed ambient temperature.")
        }
        val nBars = barsPerPhase.coerceIn(1, 4)
        val totalArea = widthMm * thicknessMm * nBars
        val base1Bar = 21.2 * material.conductivityFactor * widthMm.pow(0.72) * thicknessMm.pow(0.42)
        val barMult = multiBarFactor[nBars] ?: 1.0
        val tempScale = (deltaT / 35.0).pow(0.54)
        val plateMult = if (isTinPlated) 1.04 else 1.0
        val ratedA = base1Bar * barMult * tempScale * enclosure.factor * plateMult

        val skinFactor = 1.0 + 0.04 * (nBars - 1) + 0.015 * (thicknessMm / 10.0)
        val r20OhmPerM = material.rho20OhmMm2PerM / totalArea
        val rHotMOhmPerM = r20OhmPerM * (1.0 + material.alpha20PerC * (maxBusTempC - 20.0)) * skinFactor * 1000.0
        val lossWPerM = loadCurrentA * loadCurrentA * (rHotMOhmPerM / 1000.0)

        val minFaultArea = if (faultIscKa > 0.0 && faultTimeSec > 0.0) {
            (faultIscKa * 1000.0 * sqrt(faultTimeSec)) / material.kAdiabatic
        } else 0.0
        val faultPass = totalArea >= minFaultArea
        val utilizationPct = if (ratedA > 0.0) (loadCurrentA / ratedA) * 100.0 else 999.0
        val j = loadCurrentA / totalArea
        val weight3Ph = totalArea * 1e-3 * material.densityKgPerDm3 * 3.0

        val warning = buildList {
            if (utilizationPct > 100.0) {
                add("Load ${formatNum(loadCurrentA, 0)} A exceeds rated ${formatNum(ratedA, 0)} A — add bar or widen section.")
            } else if (utilizationPct > 85.0) {
                add("High thermal utilization (${formatNum(utilizationPct, 0)}%) — consider extra margin.")
            }
            if (!faultPass) {
                add("Cross-section ${formatNum(totalArea, 0)} mm² < adiabatic minimum ${formatNum(minFaultArea, 0)} mm² for ${formatNum(faultIscKa, 1)} kA / ${formatNum(faultTimeSec, 2)} s.")
            }
            if (!isTinPlated && maxBusTempC > 75.0 && material == BusbarMaterial.COPPER) {
                add("Bare copper joints oxidize above 75°C — use tin/silver plating at bolted joints.")
            }
        }.joinToString(" ")

        return BusbarResult(
            isValid = true,
            totalAreaMm2 = totalArea,
            ratedAmpacityA = ratedA,
            utilizationPct = utilizationPct,
            currentDensityAPerMm2 = j,
            hotResistanceMOhmPerM = rHotMOhmPerM,
            powerLossWPerMPerPhase = lossWPerM,
            minFaultAreaMm2 = minFaultArea,
            faultPass = faultPass,
            weightKgPerM3Ph = weight3Ph,
            warning = warning
        )
    }

    fun computeCableTray(
        trayWidthMm: Double,
        trayHeightMm: Double,
        trayType: TrayType,
        cableCount: Int,
        cableOdMm: Double,
        singleCableAmpacityA: Double,
        spacedOneDiameter: Boolean
    ): TrayResult {
        if (trayWidthMm <= 0.0 || trayHeightMm <= 0.0 || cableCount <= 0 || cableOdMm <= 0.0) {
            return TrayResult(isValid = false, warning = "Enter positive tray dimensions, cable count, and cable OD.")
        }
        val usableArea = trayWidthMm * trayHeightMm
        val singleArea = PI * (cableOdMm / 2.0).pow(2)
        val totalCableArea = singleArea * cableCount
        val fillPct = (totalCableArea / usableArea) * 100.0
        val pitchFactor = if (spacedOneDiameter) 2.0 else 1.05
        val widthNeededSingleLayer = cableCount * cableOdMm * pitchFactor
        val layersNeeded = ceil(widthNeededSingleLayer / trayWidthMm).toInt().coerceAtLeast(1)

        val baseGrouping = if (spacedOneDiameter) {
            if (layersNeeded <= 1) 1.0 else 0.86
        } else {
            val effGroup = cableCount.coerceIn(1, 20)
            groupingFactorFor(effGroup)
        }
        val kg = (baseGrouping * trayType.thermalFactor).coerceIn(0.30, 1.0)
        val effAmp = singleCableAmpacityA.coerceAtLeast(0.0) * kg
        val estWeight = 0.0022 * cableOdMm * cableOdMm * cableCount

        val reqArea = totalCableArea / (trayType.maxFillPercent / 100.0)
        val recWidth = stdTrayWidthsMm.firstOrNull { w -> (w * trayHeightMm) >= reqArea && (!spacedOneDiameter || w >= widthNeededSingleLayer * 0.8) }
            ?: stdTrayWidthsMm.last()

        val warning = buildList {
            if (fillPct > trayType.maxFillPercent) {
                add("Tray fill ${formatNum(fillPct, 1)}% exceeds ${formatNum(trayType.maxFillPercent, 0)}% limit — upgrade to ${recWidth} mm tray.")
            }
            if (spacedOneDiameter && layersNeeded > 1) {
                add("1D spaced arrangement needs ${layersNeeded} layers in ${trayWidthMm.toInt()} mm width; widen tray to maintain free-air spacing.")
            }
        }.joinToString(" ")

        return TrayResult(
            isValid = true,
            usableAreaMm2 = usableArea,
            totalCableAreaMm2 = totalCableArea,
            fillPercent = fillPct,
            maxAllowedFillPercent = trayType.maxFillPercent,
            recommendedWidthMm = recWidth,
            layersNeeded = layersNeeded,
            groupingFactor = kg,
            effectiveAmpacityPerCableA = effAmp,
            estWeightKgPerM = estWeight,
            warning = warning
        )
    }

    fun computeThermalDerating(
        insulation: CableInsulation,
        nominalAmpacityA: Double,
        ambientTempC: Double,
        groupedCircuits: Int,
        installMethod: InstallMethod,
        soilThermalResistivityKmPerW: Double,
        designLoadA: Double
    ): ThermalDerateResult {
        if (nominalAmpacityA <= 0.0 || groupedCircuits <= 0 || designLoadA < 0.0) {
            return ThermalDerateResult(isValid = false, warning = "Enter positive nominal ampacity and circuit count.")
        }
        if (ambientTempC >= insulation.maxTempC - 2.0) {
            return ThermalDerateResult(isValid = false, warning = "Ambient temperature reaches or exceeds ${insulation.maxTempC.toInt()}°C conductor limit.")
        }
        val kt = sqrt((insulation.maxTempC - ambientTempC) / (insulation.maxTempC - insulation.refAmbientC))
        val kg = groupingFactorFor(groupedCircuits)
        val ks = if (installMethod == InstallMethod.BURIED_DUCT && soilThermalResistivityKmPerW > 0.2) {
            (2.5 / soilThermalResistivityKmPerW).pow(0.32).coerceIn(0.65, 1.18)
        } else 1.0
        val kTotal = kt * kg * installMethod.methodFactor * ks
        val derated = nominalAmpacityA * kTotal
        val utilPct = if (derated > 0.0) (designLoadA / derated) * 100.0 else 999.0

        val warning = when {
            utilPct > 100.0 -> "Design load ${formatNum(designLoadA, 0)} A exceeds derated cable capacity ${formatNum(derated, 1)} A! Step up cable size."
            kTotal < 0.55 -> "Severe cumulative derating (K=${formatNum(kTotal, 2)}) — separate circuits or improve ventilation."
            else -> ""
        }

        return ThermalDerateResult(
            isValid = true,
            tempFactorKt = kt,
            groupingFactorKg = kg,
            methodFactor = installMethod.methodFactor,
            soilFactorKs = ks,
            combinedFactorK = kTotal,
            deratedAmpacityA = derated,
            utilizationPct = utilPct,
            warning = warning
        )
    }

    private fun groupingFactorFor(circuits: Int): Double = when {
        circuits <= 1 -> 1.00
        circuits == 2 -> 0.80
        circuits == 3 -> 0.70
        circuits == 4 -> 0.65
        circuits == 5 -> 0.60
        circuits == 6 -> 0.57
        circuits == 7 -> 0.54
        circuits == 8 -> 0.52
        circuits == 9 -> 0.50
        circuits <= 12 -> 0.45
        circuits <= 16 -> 0.41
        else -> 0.38
    }

    fun formatNum(v: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", v)
}
