package com.example.domain.calculators

import kotlin.math.pow

enum class SolarSystemTopology(
    val label: String,
    val defaultCostPerKw: Double,
    val defaultSelfConsumePct: Double,
    val defaultExportEnabled: Boolean
) {
    ON_GRID("On-Grid (Net Metering)", 85000.0, 45.0, true),
    OFF_GRID("Off-Grid (+ Battery)", 135000.0, 100.0, false),
    HYBRID("Hybrid (PV + Bat + Grid)", 118000.0, 78.0, true)
}

data class SolarRoiInput(
    val topology: SolarSystemTopology = SolarSystemTopology.ON_GRID,
    val systemKw: Double = 10.0,
    val peakSunHours: Double = 4.8,
    val performanceRatioPct: Double = 80.0,
    val totalInstallCost: Double = 850000.0,
    val importTariffPerKwh: Double = 8.5,
    val exportTariffPerKwh: Double = 6.0,
    val selfConsumePct: Double = 45.0,
    val annualDegradationPct: Double = 0.5,
    val annualOmCost: Double = 10000.0,
    val lifespanYears: Int = 25,
    val gridInflationPct: Double = 3.0
)

data class SolarRoiYearRow(
    val year: Int,
    val generationKwh: Double,
    val netSavings: Double,
    val cumulativeCashFlow: Double
)

data class SolarRoiResult(
    val year1GenerationKwh: Double,
    val dailyAvgGenerationKwh: Double,
    val monthlyAvgSavings: Double,
    val year1GrossSavings: Double,
    val year1NetSavings: Double,
    val lifetimeGenerationKwh: Double,
    val lifetimeNetProfit: Double,
    val paybackYears: Double,
    val roiPercent: Double,
    val irrApproxPercent: Double,
    val lcoePerKwh: Double,
    val co2OffsetTonsYear: Double,
    val co2OffsetTonsLifetime: Double,
    val breakEvenYear: Int?,
    val cashFlowRows: List<SolarRoiYearRow>
)

data class SolarRoiPreset(
    val id: String,
    val label: String,
    val input: SolarRoiInput
)

object SolarRoiCalculatorEngine {

    val presets: List<SolarRoiPreset> = listOf(
        SolarRoiPreset(
            id = "home_5kw_ongrid",
            label = "5kW Home On-Grid",
            input = SolarRoiInput(
                topology = SolarSystemTopology.ON_GRID,
                systemKw = 5.0,
                peakSunHours = 4.8,
                performanceRatioPct = 80.0,
                totalInstallCost = 425000.0,
                importTariffPerKwh = 8.5,
                exportTariffPerKwh = 6.0,
                selfConsumePct = 45.0,
                annualOmCost = 6000.0
            )
        ),
        SolarRoiPreset(
            id = "home_8kw_hybrid",
            label = "8kW Hybrid + Bat",
            input = SolarRoiInput(
                topology = SolarSystemTopology.HYBRID,
                systemKw = 8.0,
                peakSunHours = 4.8,
                performanceRatioPct = 78.0,
                totalInstallCost = 944000.0,
                importTariffPerKwh = 9.5,
                exportTariffPerKwh = 6.0,
                selfConsumePct = 80.0,
                annualOmCost = 9000.0
            )
        ),
        SolarRoiPreset(
            id = "rural_5kw_offgrid",
            label = "5kW Off-Grid",
            input = SolarRoiInput(
                topology = SolarSystemTopology.OFF_GRID,
                systemKw = 5.0,
                peakSunHours = 5.0,
                performanceRatioPct = 74.0,
                totalInstallCost = 675000.0,
                importTariffPerKwh = 11.0,
                exportTariffPerKwh = 0.0,
                selfConsumePct = 100.0,
                annualOmCost = 12000.0
            )
        ),
        SolarRoiPreset(
            id = "comm_50kw_net",
            label = "50kW Commercial Net",
            input = SolarRoiInput(
                topology = SolarSystemTopology.ON_GRID,
                systemKw = 50.0,
                peakSunHours = 5.0,
                performanceRatioPct = 82.0,
                totalInstallCost = 3600000.0,
                importTariffPerKwh = 10.5,
                exportTariffPerKwh = 6.5,
                selfConsumePct = 65.0,
                annualOmCost = 40000.0
            )
        )
    )

    fun calculate(input: SolarRoiInput): SolarRoiResult {
        val kw = input.systemKw.coerceAtLeast(0.1)
        val psh = input.peakSunHours.coerceIn(0.5, 10.0)
        val pr = (input.performanceRatioPct / 100.0).coerceIn(0.3, 0.98)
        val capex = input.totalInstallCost.coerceAtLeast(1.0)
        val importRate = input.importTariffPerKwh.coerceAtLeast(0.0)
        val exportRate = if (input.topology.defaultExportEnabled) input.exportTariffPerKwh.coerceAtLeast(0.0) else 0.0
        val selfRatio = if (input.topology == SolarSystemTopology.OFF_GRID) {
            1.0
        } else {
            (input.selfConsumePct / 100.0).coerceIn(0.0, 1.0)
        }
        val deg = (input.annualDegradationPct / 100.0).coerceIn(0.0, 0.05)
        val om = input.annualOmCost.coerceAtLeast(0.0)
        val years = input.lifespanYears.coerceIn(1, 40)
        val inflation = (input.gridInflationPct / 100.0).coerceIn(0.0, 0.15)

        val dailyGen = kw * psh * pr
        val year1Gen = dailyGen * 365.0

        val blendedRateY1 = selfRatio * importRate + (1.0 - selfRatio) * exportRate
        val year1Gross = year1Gen * blendedRateY1
        val year1Net = year1Gross - om

        var cumCash = -capex
        var totalGen = 0.0
        var totalOm = 0.0
        var breakEvenYear: Int? = null
        val rows = mutableListOf<SolarRoiYearRow>()

        for (yr in 1..years) {
            val genFactor = (1.0 - deg).pow(yr - 1)
            val rateFactor = (1.0 + inflation).pow(yr - 1)
            val genYr = year1Gen * genFactor
            val grossYr = genYr * blendedRateY1 * rateFactor
            val omYr = om * (1.0 + inflation * 0.5).pow(yr - 1)
            val netYr = grossYr - omYr
            cumCash += netYr
            totalGen += genYr
            totalOm += omYr
            if (breakEvenYear == null && cumCash >= 0.0) {
                breakEvenYear = yr
            }
            rows.add(
                SolarRoiYearRow(
                    year = yr,
                    generationKwh = genYr,
                    netSavings = netYr,
                    cumulativeCashFlow = cumCash
                )
            )
        }

        val payback = if (year1Net > 1e-3) {
            // Interpolate from cash flow table when available for inflation-aware payback
            val prevNegative = rows.lastOrNull { it.cumulativeCashFlow < 0.0 }
            val firstPositive = rows.firstOrNull { it.cumulativeCashFlow >= 0.0 }
            when {
                firstPositive != null && firstPositive.year == 1 ->
                    capex / firstPositive.netSavings.coerceAtLeast(1e-3)
                prevNegative != null && firstPositive != null ->
                    prevNegative.year + (-prevNegative.cumulativeCashFlow / firstPositive.netSavings.coerceAtLeast(1e-3))
                else -> capex / year1Net
            }
        } else {
            99.9
        }

        val roiPct = (cumCash / capex) * 100.0
        val lcoe = (capex + totalOm) / totalGen.coerceAtLeast(1.0)
        // Simple annualized IRR approximation from steady yield vs capital recovery
        val avgAnnualNet = (cumCash + capex) / years.toDouble()
        val irrApprox = ((avgAnnualNet / capex) - (1.0 / years.toDouble())) * 100.0
        val co2FactorTonPerKwh = 0.000709 // EPA weighted grid CO2 factor (~0.709 kg/kWh)
        val co2Year = year1Gen * co2FactorTonPerKwh
        val co2Life = totalGen * co2FactorTonPerKwh

        return SolarRoiResult(
            year1GenerationKwh = year1Gen,
            dailyAvgGenerationKwh = dailyGen,
            monthlyAvgSavings = year1Net / 12.0,
            year1GrossSavings = year1Gross,
            year1NetSavings = year1Net,
            lifetimeGenerationKwh = totalGen,
            lifetimeNetProfit = cumCash,
            paybackYears = payback.coerceIn(0.1, 99.9),
            roiPercent = roiPct,
            irrApproxPercent = irrApprox.coerceAtLeast(0.0),
            lcoePerKwh = lcoe,
            co2OffsetTonsYear = co2Year,
            co2OffsetTonsLifetime = co2Life,
            breakEvenYear = breakEvenYear,
            cashFlowRows = rows
        )
    }
}
