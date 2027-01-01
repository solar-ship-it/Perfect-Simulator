package com.example.domain.calculators

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

object GeneratorAtsUpsEngine {

    enum class GauTab(val label: String) {
        DG_FUEL("DG & Fuel"),
        ATS_LOAD("ATS & Step Load"),
        ONLINE_UPS("Online UPS")
    }

    enum class DutyRating(val label: String, val targetLoadRatio: Double) {
        STANDBY("Standby (ESP 85%)", 0.85),
        PRIME("Prime (PRP 75%)", 0.75)
    }

    enum class NeutralSwitching(val label: String, val polesLabel: String) {
        FOUR_POLE("4-Pole (Switched N)", "4P"),
        THREE_POLE("3-Pole (Solid N)", "3P")
    }

    enum class BatteryChemistry(val label: String, val agingFactor: Double, val maxDod: Double) {
        VRLA_AGM("VRLA AGM", 1.15, 0.80),
        LFP("LiFePO4 (LFP)", 1.05, 0.90)
    }

    data class DgPreset(
        val id: String,
        val label: String,
        val continuousKw: Double,
        val loadPf: Double,
        val stepMotorKw: Double,
        val inrushMult: Double,
        val ambientTempC: Double,
        val altitudeM: Double,
        val tankLiters: Double,
        val runHoursPerDay: Double,
        val duty: DutyRating
    )

    data class AtsPreset(
        val id: String,
        val label: String,
        val isThreePhase: Boolean,
        val voltageV: Double,
        val loadKw: Double,
        val loadPf: Double,
        val sourceFaultKa: Double,
        val gensetStartSec: Double,
        val transferBreakMs: Double,
        val retransferDelayMin: Double,
        val neutralMode: NeutralSwitching
    )

    data class UpsPreset(
        val id: String,
        val label: String,
        val criticalLoadKw: Double,
        val upsOutputPf: Double,
        val backupMinutes: Double,
        val dcBusVoltageV: Double,
        val inverterEffPct: Double,
        val chemistry: BatteryChemistry
    )

    data class DgResult(
        val isValid: Boolean,
        val warning: String = "",
        val continuousKva: Double = 0.0,
        val siteDeratingFactor: Double = 1.0,
        val stepStartingKva: Double = 0.0,
        val requiredSiteKva: Double = 0.0,
        val selectedKva: Int = 0,
        val deratedOutputKva: Double = 0.0,
        val runningLoadPct: Double = 0.0,
        val flc400vA: Double = 0.0,
        val fuelBurnLph: Double = 0.0,
        val autonomyHours: Double = 0.0,
        val dailyFuelLiters: Double = 0.0,
        val coolingAirCfm: Double = 0.0
    )

    data class AtsResult(
        val isValid: Boolean,
        val warning: String = "",
        val loadCurrentA: Double = 0.0,
        val designCurrentA: Double = 0.0,
        val recommendedFrameA: Int = 0,
        val breakingIcuKa: Int = 0,
        val utilizationCat: String = "AC-33A",
        val cableSpec: String = "",
        val outageGapSec: Double = 0.0,
        val polesText: String = "4P"
    )

    data class UpsResult(
        val isValid: Boolean,
        val warning: String = "",
        val requiredUpsKva: Double = 0.0,
        val selectedUpsKva: Int = 0,
        val upsLoadPct: Double = 0.0,
        val dcPowerKw: Double = 0.0,
        val dcCurrentA: Double = 0.0,
        val requiredEnergyKwh: Double = 0.0,
        val requiredAh: Double = 0.0,
        val blocksPerString: Int = 0,
        val parallelStrings: Int = 1,
        val blockAh: Int = 100,
        val totalBatteriesCount: Int = 0,
        val chargerCurrentA: Double = 0.0,
        val heatLossKw: Double = 0.0,
        val heatBtuHr: Double = 0.0
    )

    val dgPresets = listOf(
        DgPreset("dg_comm_100", "100kW Commercial", 100.0, 0.80, 22.0, 3.0, 35.0, 150.0, 400.0, 6.0, DutyRating.STANDBY),
        DgPreset("dg_fact_250", "250kW Factory", 250.0, 0.82, 55.0, 3.5, 40.0, 400.0, 1000.0, 10.0, DutyRating.PRIME),
        DgPreset("dg_clinic_50", "50kW Clinic", 50.0, 0.85, 11.0, 2.5, 30.0, 100.0, 250.0, 8.0, DutyRating.STANDBY),
        DgPreset("dg_tower_500", "500kW High-Alt", 500.0, 0.80, 90.0, 2.8, 42.0, 1800.0, 2000.0, 12.0, DutyRating.PRIME)
    )

    val atsPresets = listOf(
        AtsPreset("ats_160_ess", "160A Essential DB", true, 400.0, 85.0, 0.85, 25.0, 8.0, 80.0, 5.0, NeutralSwitching.FOUR_POLE),
        AtsPreset("ats_400_mcc", "400A Factory MCC", true, 400.0, 210.0, 0.82, 36.0, 10.0, 120.0, 8.0, NeutralSwitching.FOUR_POLE),
        AtsPreset("ats_63_1ph", "63A 1φ Clinic", false, 230.0, 10.5, 0.90, 10.0, 6.0, 60.0, 3.0, NeutralSwitching.FOUR_POLE),
        AtsPreset("ats_1250_main", "1250A Main Bus", true, 400.0, 680.0, 0.85, 50.0, 12.0, 150.0, 10.0, NeutralSwitching.THREE_POLE)
    )

    val upsPresets = listOf(
        UpsPreset("ups_10_rack", "10kVA Server Rack", 7.5, 0.90, 30.0, 192.0, 94.0, BatteryChemistry.VRLA_AGM),
        UpsPreset("ups_40_idc", "40kVA 15m IDC", 32.0, 0.90, 15.0, 384.0, 95.5, BatteryChemistry.LFP),
        UpsPreset("ups_3_clinic", "3kVA 30m Clinic", 2.2, 0.85, 30.0, 48.0, 92.0, BatteryChemistry.VRLA_AGM),
        UpsPreset("ups_100_scada", "100kVA Plant SCADA", 80.0, 0.95, 20.0, 480.0, 96.0, BatteryChemistry.LFP)
    )

    private val standardDgKva = listOf(
        15, 20, 30, 45, 60, 80, 100, 125, 160, 200, 250, 300, 350, 400, 500, 625, 750, 1000, 1250, 1500, 2000, 2500
    )

    private val standardAtsFrames = listOf(
        63, 100, 125, 160, 250, 400, 630, 800, 1000, 1250, 1600, 2000, 2500, 3200
    )

    private val standardIcuKa = listOf(10, 16, 25, 36, 50, 65, 85, 100)

    private val standardUpsKva = listOf(
        1, 2, 3, 5, 6, 10, 15, 20, 30, 40, 60, 80, 100, 120, 160, 200, 300, 400, 500
    )

    private val standardBlockAh = listOf(7, 9, 12, 18, 26, 42, 65, 100, 120, 150, 200)

    fun computeDieselGenerator(
        continuousKw: Double,
        loadPf: Double,
        stepMotorKw: Double,
        inrushMult: Double,
        ambientTempC: Double,
        altitudeM: Double,
        tankLiters: Double,
        runHoursPerDay: Double,
        duty: DutyRating
    ): DgResult {
        if (continuousKw <= 0.0 || loadPf !in 0.5..1.0 || stepMotorKw < 0.0 ||
            inrushMult < 1.0 || tankLiters <= 0.0 || runHoursPerDay < 0.0
        ) {
            return DgResult(isValid = false, warning = "Enter valid load kW (>0), PF (0.5–1.0), and fuel tank volume.")
        }

        val continuousKva = continuousKw / loadPf
        val tempDerate = if (ambientTempC > 25.0) max(0.65, 1.0 - (ambientTempC - 25.0) * 0.004) else 1.0
        val altDerate = if (altitudeM > 1000.0) max(0.65, 1.0 - ((altitudeM - 1000.0) / 500.0) * 0.04) else 1.0
        val derate = (tempDerate * altDerate).coerceIn(0.55, 1.0)

        val stepStartingKva = stepMotorKw * inrushMult
        val steadyReq = continuousKva / (duty.targetLoadRatio * derate)
        val stepReq = if (stepMotorKw > 0.0) {
            (continuousKva * 0.5 + stepStartingKva) / (1.85 * derate)
        } else 0.0

        val requiredSiteKva = max(steadyReq, stepReq)
        val selectedKva = standardDgKva.firstOrNull { it >= requiredSiteKva }
            ?: (ceil(requiredSiteKva / 250.0).toInt() * 250)

        val deratedOut = selectedKva * derate
        val loadPct = ((continuousKva / deratedOut) * 100.0).coerceAtLeast(1.0)
        val flc400vA = (selectedKva * 1000.0) / (sqrt(3.0) * 400.0)

        // ISO 8528 typical BSFC curve: ~0.055 L/kVA no-load + ~0.22 L/kVA at rated PF
        val loadFraction = (loadPct / 100.0).coerceIn(0.15, 1.15)
        val fuelBurnLph = selectedKva * (0.055 + 0.215 * loadFraction)
        val autonomyHours = tankLiters / fuelBurnLph
        val dailyFuelLiters = fuelBurnLph * runHoursPerDay
        val coolingAirCfm = selectedKva * 52.0

        val warnings = buildList {
            if (loadPct < 30.0) add("Load is ${formatNum(loadPct, 0)}% (<30%): wet stacking / soot buildup risk.")
            if (loadPct > 90.0) add("Load exceeds 90% of site-derated kVA — consider next frame.")
            if (derate < 0.90) add("Site derating active (${formatNum(derate * 100.0, 0)}%) due to temp/altitude.")
            if (stepReq > steadyReq) add("Genset frame governed by motor step inrush (${formatNum(stepStartingKva, 0)} kVA).")
        }

        return DgResult(
            isValid = true,
            warning = warnings.joinToString(" "),
            continuousKva = continuousKva,
            siteDeratingFactor = derate,
            stepStartingKva = stepStartingKva,
            requiredSiteKva = requiredSiteKva,
            selectedKva = selectedKva,
            deratedOutputKva = deratedOut,
            runningLoadPct = loadPct,
            flc400vA = flc400vA,
            fuelBurnLph = fuelBurnLph,
            autonomyHours = autonomyHours,
            dailyFuelLiters = dailyFuelLiters,
            coolingAirCfm = coolingAirCfm
        )
    }

    fun computeAtsChangeover(
        isThreePhase: Boolean,
        voltageV: Double,
        loadKw: Double,
        loadPf: Double,
        sourceFaultKa: Double,
        gensetStartSec: Double,
        transferBreakMs: Double,
        retransferDelayMin: Double,
        neutralMode: NeutralSwitching
    ): AtsResult {
        if (voltageV <= 0.0 || loadKw <= 0.0 || loadPf !in 0.5..1.0 || sourceFaultKa <= 0.0 ||
            gensetStartSec < 0.0 || transferBreakMs < 0.0 || retransferDelayMin < 0.0
        ) {
            return AtsResult(isValid = false, warning = "Enter valid voltage, load kW, PF (0.5–1.0), and fault kA.")
        }

        val loadA = if (isThreePhase) {
            (loadKw * 1000.0) / (sqrt(3.0) * voltageV * loadPf)
        } else {
            (loadKw * 1000.0) / (voltageV * loadPf)
        }
        val designA = loadA * 1.25
        val frameA = standardAtsFrames.firstOrNull { it >= designA }
            ?: (ceil(designA / 400.0).toInt() * 400)
        val icuKa = standardIcuKa.firstOrNull { it >= sourceFaultKa } ?: 100
        val utilCat = if (loadPf < 0.85) "AC-33A (Mixed Motor & Load)" else "AC-31A (Non-Inductive / UPS)"
        val cableSpec = when {
            frameA <= 63 -> "4×16 mm² Cu"
            frameA <= 100 -> "4×35 mm² Cu"
            frameA <= 160 -> "4×70 mm² Cu"
            frameA <= 250 -> "4×120 mm² Cu"
            frameA <= 400 -> "4×240 mm² Cu"
            frameA <= 630 -> "2×(4×185 mm²) Cu"
            frameA <= 800 -> "2×(4×240 mm²) Cu"
            frameA <= 1250 -> "3×(4×240 mm²) or Busway"
            else -> "Cu Busbar / Busway (${frameA}A)"
        }
        val outageGapSec = gensetStartSec + transferBreakMs / 1000.0

        val warnings = buildList {
            if (neutralMode == NeutralSwitching.THREE_POLE) {
                add("3-pole ATS keeps utility and DG neutrals tied; verify single N-PE bond to avoid circulating earth current.")
            }
            if (outageGapSec > 10.0) {
                add("Blackout gap is ${formatNum(outageGapSec, 1)}s; pair with Online UPS for IT/medical loads.")
            }
        }

        return AtsResult(
            isValid = true,
            warning = warnings.joinToString(" "),
            loadCurrentA = loadA,
            designCurrentA = designA,
            recommendedFrameA = frameA,
            breakingIcuKa = icuKa,
            utilizationCat = utilCat,
            cableSpec = cableSpec,
            outageGapSec = outageGapSec,
            polesText = neutralMode.polesLabel
        )
    }

    fun computeOnlineUps(
        criticalLoadKw: Double,
        upsOutputPf: Double,
        backupMinutes: Double,
        dcBusVoltageV: Double,
        inverterEffPct: Double,
        chemistry: BatteryChemistry
    ): UpsResult {
        if (criticalLoadKw <= 0.0 || upsOutputPf !in 0.6..1.0 || backupMinutes <= 0.0 ||
            dcBusVoltageV < 12.0 || inverterEffPct !in 70.0..99.0
        ) {
            return UpsResult(isValid = false, warning = "Enter valid critical load kW, PF (0.6–1.0), backup minutes, and DC bus V.")
        }

        val eff = inverterEffPct / 100.0
        val reqKva = criticalLoadKw / upsOutputPf
        val selKva = standardUpsKva.firstOrNull { it >= reqKva }
            ?: (ceil(reqKva / 100.0).toInt() * 100)
        val upsLoadPct = (reqKva / selKva) * 100.0
        val dcKw = criticalLoadKw / eff
        val dcCurrentA = (dcKw * 1000.0) / dcBusVoltageV
        val reqEnergyKwh = dcKw * (backupMinutes / 60.0) * chemistry.agingFactor / chemistry.maxDod
        val reqAh = (reqEnergyKwh * 1000.0) / dcBusVoltageV
        val blocksPerString = (dcBusVoltageV / 12.0).roundToInt().coerceAtLeast(1)

        // Find optimal (parallelStrings, blockAh) combination covering reqAh
        var bestStrings = 1
        var bestAh = standardBlockAh.last()
        var bestTotal = Int.MAX_VALUE
        for (p in 1..4) {
            val neededPerStr = reqAh / p
            val candidate = standardBlockAh.firstOrNull { it >= neededPerStr }
            if (candidate != null) {
                val totalAh = p * candidate
                if (totalAh < bestTotal || (totalAh == bestTotal && p < bestStrings)) {
                    bestTotal = totalAh
                    bestStrings = p
                    bestAh = candidate
                }
            }
        }
        if (bestTotal == Int.MAX_VALUE) {
            bestAh = 200
            bestStrings = ceil(reqAh / 200.0).toInt().coerceAtLeast(1)
        }

        val totalBatteries = blocksPerString * bestStrings
        val chargerA = bestAh * bestStrings * 0.15
        val heatLossKw = criticalLoadKw * (1.0 / eff - 1.0)
        val heatBtuHr = heatLossKw * 3412.14

        val warnings = buildList {
            if (upsLoadPct > 85.0) add("UPS load is ${formatNum(upsLoadPct, 0)}% — minimal headroom for expansion.")
            if (bestStrings > 2) add("$bestStrings parallel strings needed; add per-string DC fuses and equal-length bus cables.")
        }

        return UpsResult(
            isValid = true,
            warning = warnings.joinToString(" "),
            requiredUpsKva = reqKva,
            selectedUpsKva = selKva,
            upsLoadPct = upsLoadPct,
            dcPowerKw = dcKw,
            dcCurrentA = dcCurrentA,
            requiredEnergyKwh = reqEnergyKwh,
            requiredAh = reqAh,
            blocksPerString = blocksPerString,
            parallelStrings = bestStrings,
            blockAh = bestAh,
            totalBatteriesCount = totalBatteries,
            chargerCurrentA = chargerA,
            heatLossKw = heatLossKw,
            heatBtuHr = heatBtuHr
        )
    }

    fun formatNum(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%.${decimals}f", value)
}
