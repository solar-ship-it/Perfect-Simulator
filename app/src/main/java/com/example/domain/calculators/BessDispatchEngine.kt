package com.example.domain.calculators

import kotlin.math.max
import kotlin.math.min

data class BessDispatchInput(
    val peakLoadKw: Double = 500.0,
    val solarKwp: Double = 400.0,
    val batteryCapacityKwh: Double = 800.0,
    val maxPcsKw: Double = 250.0,
    val peakShavingLimitKw: Double = 350.0,
    val gridTariffOffPeakBdt: Double = 8.5,
    val gridTariffPeakBdt: Double = 14.5,
    val exportTariffBdt: Double = 7.0,
    val demandChargePerKwBdt: Double = 70.0,
    val batteryCapexPerKwhBdt: Double = 18500.0,
    val minSocPercent: Double = 15.0,
    val maxSocPercent: Double = 95.0,
    val roundTripEfficiencyPct: Double = 92.0
)

data class HourlyDispatchRecord(
    val hour: Int,
    val loadKw: Double,
    val solarKw: Double,
    val netLoadBeforeBessKw: Double,
    val bessAction: String, // "CHARGE", "DISCHARGE", "IDLE"
    val bessPowerKw: Double, // positive = discharging, negative = charging
    val finalGridKw: Double,
    val socPercent: Double
)

data class BessDispatchResult(
    val hourlyRecords: List<HourlyDispatchRecord>,
    val maxGridDemandBeforeKw: Double,
    val maxGridDemandAfterKw: Double,
    val peakShavingReductionKw: Double,
    val dailySolarKwh: TotalEnergySummary,
    val dailyBatteryThroughputKwh: Double,
    val monthlyBillWithoutBessBdt: Double,
    val monthlyBillWithBessBdt: Double,
    val demandChargeSavingsBdt: Double,
    val monthlySavingsBdt: Double,
    val annualSavingsBdt: Double,
    val estCapexBdt: Double,
    val simplePaybackYears: Double,
    val warnings: List<String>
)

data class TotalEnergySummary(
    val totalSolarKwh: Double,
    val totalLoadKwh: Double,
    val totalGridImportKwh: Double,
    val totalGridExportKwh: Double
)

object BessDispatchEngine {

    // Typical industrial load shape (24 hours)
    private val standardLoadProfile = listOf(
        0.35, 0.30, 0.30, 0.32, 0.35, 0.45,  // 00:00 - 05:00
        0.60, 0.80, 0.95, 1.00, 1.00, 0.95,  // 06:00 - 11:00
        0.90, 0.95, 1.00, 1.00, 0.95, 0.85,  // 12:00 - 17:00
        0.90, 0.95, 0.85, 0.70, 0.55, 0.45   // 18:00 - 23:00
    )

    // Typical solar bell curve (24 hours)
    private val standardSolarProfile = listOf(
        0.0, 0.0, 0.0, 0.0, 0.0, 0.02,
        0.10, 0.30, 0.60, 0.85, 0.98, 1.00,
        0.95, 0.85, 0.65, 0.35, 0.12, 0.02,
        0.0, 0.0, 0.0, 0.0, 0.0, 0.0
    )

    fun simulate(input: BessDispatchInput): BessDispatchResult {
        val peakLoad = input.peakLoadKw.coerceAtLeast(10.0)
        val solarCap = input.solarKwp.coerceAtLeast(0.0)
        val battCap = input.batteryCapacityKwh.coerceAtLeast(50.0)
        val maxPcs = input.maxPcsKw.coerceAtLeast(10.0)
        val limitKw = input.peakShavingLimitKw.coerceAtLeast(50.0)
        val minSoc = input.minSocPercent.coerceIn(5.0, 40.0)
        val maxSoc = input.maxSocPercent.coerceIn(60.0, 100.0)
        val rte = (input.roundTripEfficiencyPct.coerceIn(70.0, 98.0)) / 100.0
        val sqrtRte = kotlin.math.sqrt(rte)

        var currentEnergyKwh = battCap * 0.5 // start at 50% SoC
        val records = mutableListOf<HourlyDispatchRecord>()

        var totalSolarKwh = 0.0
        var totalLoadKwh = 0.0
        var totalGridImportKwh = 0.0
        var totalGridExportKwh = 0.0
        var totalThroughputKwh = 0.0

        var maxGridBefore = 0.0
        var maxGridAfter = 0.0

        for (h in 0..23) {
            val loadKw = peakLoad * standardLoadProfile[h]
            val solarKw = solarCap * standardSolarProfile[h]
            totalLoadKwh += loadKw
            totalSolarKwh += solarKw

            val netLoad = loadKw - solarKw // positive = import/load deficit, negative = excess solar
            maxGridBefore = max(maxGridBefore, max(0.0, netLoad))

            val currentSoc = (currentEnergyKwh / battCap) * 100.0
            var bessPowerKw = 0.0
            var action = "IDLE"

            // Peak shaving whenever netLoad > limitKw and battery has charge
            if (netLoad > limitKw && currentSoc > minSoc) {
                val neededKw = netLoad - limitKw
                val maxDischargeKw = min(maxPcs, (currentEnergyKwh - battCap * (minSoc / 100.0)) * sqrtRte)
                bessPowerKw = min(neededKw, maxDischargeKw).coerceAtLeast(0.0)
                if (bessPowerKw > 1.0) {
                    action = "DISCHARGE"
                    currentEnergyKwh -= (bessPowerKw / sqrtRte)
                    totalThroughputKwh += bessPowerKw
                }
            } else if (netLoad < 0.0 && currentSoc < maxSoc) {
                // Charge from excess solar
                val excessSolarKw = -netLoad
                val maxChargeKw = min(maxPcs, (battCap * (maxSoc / 100.0) - currentEnergyKwh) / sqrtRte)
                bessPowerKw = -min(excessSolarKw, maxChargeKw).coerceAtLeast(0.0)
                if (bessPowerKw < -1.0) {
                    action = "CHARGE"
                    currentEnergyKwh += (-bessPowerKw * sqrtRte)
                    totalThroughputKwh += (-bessPowerKw)
                }
            } else if (h in 10..14 && netLoad < limitKw * 0.5 && currentSoc < maxSoc * 0.8) {
                // Opportunistic midday charging if solar is abundant
                val spareCapacity = (battCap * (maxSoc / 100.0) - currentEnergyKwh) / sqrtRte
                val chargeKw = min(maxPcs * 0.5, spareCapacity)
                if (chargeKw > 5.0) {
                    bessPowerKw = -chargeKw
                    action = "CHARGE"
                    currentEnergyKwh += (chargeKw * sqrtRte)
                    totalThroughputKwh += chargeKw
                }
            }

            val finalGrid = netLoad + bessPowerKw // if discharging, bessPowerKw > 0 so grid import decreases
            val gridImport = max(0.0, finalGrid)
            val gridExport = max(0.0, -finalGrid)

            totalGridImportKwh += gridImport
            totalGridExportKwh += gridExport
            maxGridAfter = max(maxGridAfter, gridImport)

            val newSoc = (currentEnergyKwh / battCap * 100.0).coerceIn(0.0, 100.0)
            records.add(
                HourlyDispatchRecord(
                    hour = h,
                    loadKw = loadKw,
                    solarKw = solarKw,
                    netLoadBeforeBessKw = netLoad,
                    bessAction = action,
                    bessPowerKw = bessPowerKw,
                    finalGridKw = gridImport - gridExport,
                    socPercent = newSoc
                )
            )
        }

        // Monthly bill calculation (30 days)
        val dailyImport = totalGridImportKwh
        val dailyExport = totalGridExportKwh
        val peakImportFraction = 0.35
        val offPeakImportFraction = 0.65

        val monthlyImportKwh = dailyImport * 30.0
        val monthlyExportKwh = dailyExport * 30.0
        val demandReductionKw = max(0.0, maxGridBefore - maxGridAfter)
        val demandChargePerKw = input.demandChargePerKwBdt.coerceAtLeast(0.0)

        val billWithoutBess = (monthlyImportKwh * offPeakImportFraction * input.gridTariffOffPeakBdt) +
            (monthlyImportKwh * peakImportFraction * input.gridTariffPeakBdt) +
            (maxGridBefore * demandChargePerKw) -
            (monthlyExportKwh * input.exportTariffBdt)

        val reducedPeakImportFraction = 0.10
        val reducedOffPeakImportFraction = 0.90
        val billWithBess = (monthlyImportKwh * reducedOffPeakImportFraction * input.gridTariffOffPeakBdt) +
            (monthlyImportKwh * reducedPeakImportFraction * input.gridTariffPeakBdt) +
            (maxGridAfter * demandChargePerKw) -
            (monthlyExportKwh * input.exportTariffBdt)

        val demandSavings = demandReductionKw * demandChargePerKw
        val monthlySavings = max(0.0, billWithoutBess - billWithBess)
        val annualSavings = monthlySavings * 12.0
        val estCapex = battCap * input.batteryCapexPerKwhBdt.coerceAtLeast(1000.0)
        val paybackYears = if (annualSavings > 0.0) estCapex / annualSavings else 0.0

        val warnings = mutableListOf<String>()
        if (maxGridAfter > input.peakShavingLimitKw * 1.1) {
            warnings += "Peak grid demand after BESS (${String.format(java.util.Locale.US, "%.1f", maxGridAfter)} kW) exceeds target limit (${input.peakShavingLimitKw} kW). Consider increasing PCS power or battery capacity."
        }
        if (solarCap < peakLoad * 0.3) {
            warnings += "Solar capacity is low relative to peak load; battery will rely more on grid charging during off-peak hours."
        }

        return BessDispatchResult(
            hourlyRecords = records,
            maxGridDemandBeforeKw = maxGridBefore,
            maxGridDemandAfterKw = maxGridAfter,
            peakShavingReductionKw = demandReductionKw,
            dailySolarKwh = TotalEnergySummary(
                totalSolarKwh = totalSolarKwh,
                totalLoadKwh = totalLoadKwh,
                totalGridImportKwh = totalGridImportKwh,
                totalGridExportKwh = totalGridExportKwh
            ),
            dailyBatteryThroughputKwh = totalThroughputKwh,
            monthlyBillWithoutBessBdt = billWithoutBess,
            monthlyBillWithBessBdt = billWithBess,
            demandChargeSavingsBdt = demandSavings,
            monthlySavingsBdt = monthlySavings,
            annualSavingsBdt = annualSavings,
            estCapexBdt = estCapex,
            simplePaybackYears = paybackYears,
            warnings = warnings
        )
    }
}
