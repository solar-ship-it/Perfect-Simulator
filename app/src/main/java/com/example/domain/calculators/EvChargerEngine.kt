package com.example.domain.calculators

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object EvChargerEngine {

    enum class EvTab(val label: String) {
        CHARGER_SIZING("AC / DC Sizing"),
        LOAD_MGMT("Site DLM"),
        CHARGE_CURVE("CC-CV Curve")
    }

    enum class ChargerStandard(
        val label: String,
        val isDc: Boolean,
        val defaultKw: Double,
        val defaultVoltageV: Double,
        val phases: Int,
        val defaultEffPct: Double,
        val rcdNote: String
    ) {
        AC_L1_1PH("AC Mode 2 (1φ 3.7kW)", false, 3.7, 230.0, 1, 89.0, "Type A 30mA RCD"),
        AC_L2_1PH("AC Type 2 (1φ 7.4kW)", false, 7.4, 230.0, 1, 91.0, "Type A + 6mA RDC-DD (or Type B)"),
        AC_L2_3PH_11("AC Type 2 (3φ 11kW)", false, 11.0, 400.0, 3, 93.0, "Type A + 6mA RDC-DD (or Type B)"),
        AC_L2_3PH_22("AC Type 2 (3φ 22kW)", false, 22.0, 400.0, 3, 94.0, "Type B 30mA RCD (IEC 61851)"),
        DC_FAST_60("DC CCS2 (60kW)", true, 60.0, 400.0, 3, 94.5, "AC feeder Type B / IMD DC monitor"),
        DC_HPC_150("DC CCS2 HPC (150kW)", true, 150.0, 400.0, 3, 95.5, "AC feeder Type B / IMD DC monitor")
    }

    data class ChargerSizingResult(
        val isValid: Boolean,
        val warning: String = "",
        val inputAcKw: Double = 0.0,
        val outputToBatKw: Double = 0.0,
        val powerLossKw: Double = 0.0,
        val designCurrentA: Double = 0.0,
        val continuous125CurrentA: Double = 0.0,
        val recommendedBreakerA: Int = 32,
        val recommendedCableMm2: Double = 6.0,
        val voltageDropPct: Double = 0.0,
        val rcdRequirement: String = "",
        val energyAddedKwh: Double = 0.0,
        val energyFromGridKwh: Double = 0.0,
        val estimatedTimeHr: Double = 0.0,
        val kmPerHourAdded: Double = 0.0,
        val sessionCost: Double = 0.0,
        val transformerShareKva: Double = 0.0
    )

    data class DlmBayAllocation(
        val label: String,
        val requestedKw: Double,
        val allocatedKw: Double,
        val allocatedCurrentA: Double,
        val curtailed: Boolean
    )

    data class DlmResult(
        val isValid: Boolean,
        val warning: String = "",
        val availableForEvKw: Double = 0.0,
        val totalRequestedKw: Double = 0.0,
        val totalAllocatedKw: Double = 0.0,
        val curtailmentPct: Double = 0.0,
        val feederUtilizationPct: Double = 0.0,
        val pvAndBessSupportKw: Double = 0.0,
        val modeLabel: String = "",
        val bays: List<DlmBayAllocation> = emptyList(),
        val advice: String = ""
    )

    data class ChargeCurvePoint(
        val socPct: Double,
        val powerKw: Double,
        val elapsedMin: Double
    )

    data class ChargeCurveResult(
        val isValid: Boolean,
        val warning: String = "",
        val time10To80Min: Double = 0.0,
        val time80To100Min: Double = 0.0,
        val totalMin: Double = 0.0,
        val avgPowerKw: Double = 0.0,
        val peakPowerKw: Double = 0.0,
        val points: List<ChargeCurvePoint> = emptyList()
    )

    fun computeChargerSizing(
        standard: ChargerStandard,
        chargerKw: Double,
        batteryKwh: Double,
        startSocPct: Double,
        targetSocPct: Double,
        cableLengthM: Double,
        pf: Double,
        tariffPerKwh: Double,
        vehicleWhPerKm: Double = 165.0
    ): ChargerSizingResult {
        if (chargerKw <= 0 || batteryKwh <= 0 || targetSocPct <= startSocPct ||
            cableLengthM < 0 || pf <= 0.5 || pf > 1.0 || vehicleWhPerKm <= 50.0
        ) {
            return ChargerSizingResult(
                isValid = false,
                warning = "Enter positive kW & battery kWh, Target SoC > Start SoC, and valid PF (0.5–1.0)."
            )
        }

        val eta = standard.defaultEffPct / 100.0
        val outputToBatKw = chargerKw * (if (standard.isDc) eta else eta)
        val inputAcKw = if (standard.isDc) chargerKw / eta else chargerKw
        val powerLossKw = max(0.0, inputAcKw - outputToBatKw)

        val lineV = standard.defaultVoltageV
        val iDesign = if (standard.phases == 3) {
            (inputAcKw * 1000.0) / (sqrt(3.0) * lineV * pf)
        } else {
            (inputAcKw * 1000.0) / (lineV * pf)
        }
        val iContinuous = iDesign * 1.25 // IEC/NEC continuous EVSE load factor

        val stdBreakers = listOf(16, 20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250, 320, 400)
        val recBreaker = stdBreakers.firstOrNull { it >= iContinuous } ?: 400
        val recCable = when {
            iContinuous <= 20.0 -> 2.5
            iContinuous <= 27.0 -> 4.0
            iContinuous <= 36.0 -> 6.0
            iContinuous <= 50.0 -> 10.0
            iContinuous <= 68.0 -> 16.0
            iContinuous <= 90.0 -> 25.0
            iContinuous <= 115.0 -> 35.0
            iContinuous <= 145.0 -> 50.0
            iContinuous <= 185.0 -> 70.0
            iContinuous <= 230.0 -> 95.0
            iContinuous <= 275.0 -> 120.0
            else -> 150.0
        }

        // Copper resistivity at ~55°C operating temp ≈ 0.0205 Ω·mm²/m
        val rho = 0.0205
        val rLoop = if (standard.phases == 3) {
            sqrt(3.0) * rho * cableLengthM / recCable
        } else {
            2.0 * rho * cableLengthM / recCable
        }
        val vDropPct = ((iDesign * rLoop) / lineV * 100.0).coerceAtLeast(0.0)

        val deltaSoc = (targetSocPct - startSocPct).coerceIn(1.0, 100.0) / 100.0
        val energyAdded = batteryKwh * deltaSoc
        val energyGrid = energyAdded / eta
        // Include mild CV taper overhead if charging above 80% on DC fast
        val taperFactor = if (standard.isDc && targetSocPct > 80.0) 1.28 else if (targetSocPct > 90.0) 1.08 else 1.0
        val timeHr = (energyAdded / outputToBatKw.coerceAtLeast(0.1)) * taperFactor
        val kmPerHr = (outputToBatKw * 1000.0) / vehicleWhPerKm
        val xfmrKva = inputAcKw / pf

        return ChargerSizingResult(
            isValid = true,
            inputAcKw = inputAcKw,
            outputToBatKw = outputToBatKw,
            powerLossKw = powerLossKw,
            designCurrentA = iDesign,
            continuous125CurrentA = iContinuous,
            recommendedBreakerA = recBreaker,
            recommendedCableMm2 = recCable,
            voltageDropPct = vDropPct,
            rcdRequirement = standard.rcdNote,
            energyAddedKwh = energyAdded,
            energyFromGridKwh = energyGrid,
            estimatedTimeHr = timeHr,
            kmPerHourAdded = kmPerHr,
            sessionCost = energyGrid * tariffPerKwh.coerceAtLeast(0.0),
            transformerShareKva = xfmrKva
        )
    }

    fun computeDlm(
        siteLimitKw: Double,
        buildingBaseKw: Double,
        pvSurplusKw: Double,
        bessDischargeKw: Double,
        bayCount: Int,
        perBayKw: Double,
        priorityMode: Boolean,
        systemVoltageV: Double = 400.0
    ): DlmResult {
        if (siteLimitKw <= 0 || buildingBaseKw < 0 || bayCount < 1 || perBayKw <= 0) {
            return DlmResult(isValid = false, warning = "Enter positive site limit, bay count ≥ 1, and charger kW.")
        }

        val supportKw = (pvSurplusKw.coerceAtLeast(0.0) + bessDischargeKw.coerceAtLeast(0.0))
        val availableKw = (siteLimitKw - buildingBaseKw + supportKw).coerceAtLeast(0.0)
        val totalReq = bayCount * perBayKw
        val minPerBay = min(1.4, perBayKw) // IEC 61851 6A floor ≈ 1.4kW (1φ)

        var remaining = availableKw
        val bays = (1..bayCount).map { idx ->
            val alloc = if (priorityMode) {
                val give = min(perBayKw, remaining)
                remaining = (remaining - give).coerceAtLeast(0.0)
                give
            } else {
                val share = availableKw / bayCount
                if (share >= minPerBay) min(perBayKw, share) else 0.0
            }
            val iAlloc = (alloc * 1000.0) / (sqrt(3.0) * systemVoltageV * 0.96)
            DlmBayAllocation(
                label = "EV-$idx",
                requestedKw = perBayKw,
                allocatedKw = alloc,
                allocatedCurrentA = iAlloc,
                curtailed = alloc + 0.05 < perBayKw
            )
        }

        val totalAlloc = bays.sumOf { it.allocatedKw }
        val curtailPct = if (totalReq > 0) ((totalReq - totalAlloc) / totalReq * 100.0).coerceIn(0.0, 100.0) else 0.0
        val feederUtil = ((buildingBaseKw + totalAlloc - supportKw).coerceAtLeast(0.0) / siteLimitKw * 100.0).coerceAtLeast(0.0)
        val advice = when {
            availableKw >= totalReq -> "No curtailment needed: site capacity covers all $bayCount chargers at full power."
            curtailPct <= 35.0 -> "Healthy DLM diversity: light throttling preserves transformer margin without stalling sessions."
            curtailPct <= 65.0 -> "Moderate curtailment: add PV/BESS peak shaving or upgrade feeder capacity for faster turnover."
            else -> "Heavy curtailment (${String.format(java.util.Locale.US, "%.0f", curtailPct)}%): increase site transformer limit or stagger schedules."
        }

        return DlmResult(
            isValid = true,
            availableForEvKw = availableKw,
            totalRequestedKw = totalReq,
            totalAllocatedKw = totalAlloc,
            curtailmentPct = curtailPct,
            feederUtilizationPct = feederUtil,
            pvAndBessSupportKw = supportKw,
            modeLabel = if (priorityMode) "Priority FIFO" else "Equal Share",
            bays = bays,
            advice = advice
        )
    }

    fun computeChargeCurve(
        batteryKwh: Double,
        chargerMaxKw: Double,
        vehicleMaxKw: Double,
        startSocPct: Double = 10.0,
        targetSocPct: Double = 100.0
    ): ChargeCurveResult {
        if (batteryKwh <= 0 || chargerMaxKw <= 0 || vehicleMaxKw <= 0 || targetSocPct <= startSocPct) {
            return ChargeCurveResult(isValid = false, warning = "Enter valid battery kWh, power limits, and SoC range.")
        }

        val peakLimit = min(chargerMaxKw, vehicleMaxKw)
        val pts = mutableListOf<ChargeCurvePoint>()
        var elapsedMin = 0.0
        var timeTo80 = 0.0
        val start = startSocPct.coerceIn(0.0, 95.0).toInt()
        val end = targetSocPct.coerceIn(start + 1.0, 100.0).toInt()
        val stepSoc = 2

        var soc = start.toDouble()
        while (soc <= end) {
            // Realistic EV CC-CV taper: gentle ramp below 15%, flat plateau to 55%, progressive taper to 100%
            val taper = when {
                soc < 15.0 -> 0.80 + (soc / 15.0) * 0.20
                soc <= 55.0 -> 1.0
                soc <= 80.0 -> 1.0 - ((soc - 55.0) / 25.0) * 0.42
                else -> 0.58 * (1.0 - ((soc - 80.0) / 22.0) * 0.78)
            }.coerceIn(0.10, 1.0)
            val pKw = peakLimit * taper
            pts += ChargeCurvePoint(soc, pKw, elapsedMin)
            if (soc <= 80.0) timeTo80 = elapsedMin

            if (soc < end) {
                val dSoc = min(stepSoc.toDouble(), end - soc)
                val dKwh = batteryKwh * (dSoc / 100.0)
                elapsedMin += (dKwh / pKw.coerceAtLeast(0.5)) * 60.0
                soc += dSoc
            } else {
                break
            }
        }

        val totalKwh = batteryKwh * ((end - start) / 100.0)
        val avgKw = if (elapsedMin > 0) totalKwh / (elapsedMin / 60.0) else peakLimit
        val t1080 = if (end >= 80) timeTo80 else elapsedMin
        val t80100 = (elapsedMin - t1080).coerceAtLeast(0.0)

        return ChargeCurveResult(
            isValid = true,
            time10To80Min = t1080,
            time80To100Min = t80100,
            totalMin = elapsedMin,
            avgPowerKw = avgKw,
            peakPowerKw = pts.maxOfOrNull { it.powerKw } ?: peakLimit,
            points = pts
        )
    }
}
