package com.example.domain.calculators

import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class BessEnclosureType(
    val label: String,
    val unitKwh: Double,
    val defaultDcV: Double,
    val defaultPcsKw: Double,
    val summary: String
) {
    CABINET_SYSTEM(
        "Cabinet System (215 kWh)",
        215.0,
        768.0,
        100.0,
        "Modular Outdoor C&I Rack Cabinet (768 VDC, 215 kWh/unit)"
    ),
    CONTAINER_20FT(
        "20ft ISO Container (1.5 MWh)",
        1500.0,
        1500.0,
        750.0,
        "20ft Liquid-Cooled ISO Utility Container (1500 VDC, 1.5 MWh)"
    ),
    CONTAINER_40FT(
        "40ft ISO Container (3.44 MWh)",
        3440.0,
        1500.0,
        1720.0,
        "40ft High-Density ISO Utility Container (1500 VDC, 3.44 MWh)"
    )
}

data class BessSizingInput(
    val enclosureType: BessEnclosureType = BessEnclosureType.CONTAINER_40FT,
    val targetLoadKw: Double = 1000.0,
    val backupHours: Double = 3.0,
    val dodPercent: Double = 90.0,
    val roundTripEffPercent: Double = 88.0,
    val eolReservePercent: Double = 12.0,
    val auxHvacPercent: Double = 2.5,
    val dcBusVoltage: Double = 1500.0,
    val cellNominalV: Double = 3.2,
    val cellCapacityAh: Double = 280.0,
    val pcsPowerFactor: Double = 0.9,
    val pcsEffPercent: Double = 97.5,
    val acLowVoltageV: Double = 400.0,
    val mvGridVoltageKv: Double = 11.0,
    val transformerZPercent: Double = 5.0,
    val pvArrayKwp: Double = 1200.0,
    val peakSunHours: Double = 5.0,
    val pvInverterEffPercent: Double = 98.0,
    val generatorPf: Double = 0.8
)

data class BessPreset(
    val id: String,
    val label: String,
    val input: BessSizingInput
)

data class BessSizingResult(
    val usableEnergyKwh: Double,
    val grossRequiredKwh: Double,
    val enclosureCount: Int,
    val actualInstalledKwh: Double,
    val cellsInSeries: Int,
    val actualDcVoltage: Double,
    val singleStringKwh: Double,
    val parallelStrings: Int,
    val totalBankAh: Double,
    val cRate: Double,
    val maxDcCurrentA: Double,
    val pcsRatedKva: Double,
    val pcsAcCurrentA: Double,
    val recommendedTransformerKva: Int,
    val xfmrLvCurrentA: Double,
    val xfmrHvCurrentA: Double,
    val xfmrLvFaultKa: Double,
    val pvRecommendedInverterKw: Double,
    val pvDailyEnergyKwh: Double,
    val pvCoveragePercent: Double,
    val pvInverterAcCurrentA: Double,
    val recommendedGeneratorKva: Int,
    val genFuelBurnLph: Double,
    val auxHvacLoadKw: Double,
    val estimatedWeightTons: Double
)

object BessCalculatorEngine {

    private val standardTransformerKvas = listOf(
        50, 100, 160, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000
    )

    private val standardGenKvas = listOf(
        30, 50, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1500, 2000, 2500, 3000, 4000
    )

    val presets: List<BessPreset> = listOf(
        BessPreset(
            "ci_1cab",
            "1× Cabinet (100kW / 215kWh)",
            BessSizingInput(
                enclosureType = BessEnclosureType.CABINET_SYSTEM,
                targetLoadKw = 100.0,
                backupHours = 1.5,
                dcBusVoltage = 768.0,
                acLowVoltageV = 400.0,
                mvGridVoltageKv = 11.0,
                pvArrayKwp = 120.0
            )
        ),
        BessPreset(
            "ci_cluster",
            "4× Cabinets (400kW / 860kWh)",
            BessSizingInput(
                enclosureType = BessEnclosureType.CABINET_SYSTEM,
                targetLoadKw = 400.0,
                backupHours = 1.5,
                dcBusVoltage = 768.0,
                acLowVoltageV = 400.0,
                mvGridVoltageKv = 11.0,
                pvArrayKwp = 450.0
            )
        ),
        BessPreset(
            "util_20ft",
            "20ft Container (750kW / 1.5MWh)",
            BessSizingInput(
                enclosureType = BessEnclosureType.CONTAINER_20FT,
                targetLoadKw = 750.0,
                backupHours = 1.4,
                dcBusVoltage = 1500.0,
                acLowVoltageV = 400.0,
                mvGridVoltageKv = 11.0,
                pvArrayKwp = 900.0
            )
        ),
        BessPreset(
            "util_40ft",
            "40ft Container (1.7MW / 3.44MWh)",
            BessSizingInput(
                enclosureType = BessEnclosureType.CONTAINER_40FT,
                targetLoadKw = 1500.0,
                backupHours = 1.6,
                dcBusVoltage = 1500.0,
                acLowVoltageV = 690.0,
                mvGridVoltageKv = 33.0,
                pvArrayKwp = 2000.0
            )
        )
    )

    fun calculate(input: BessSizingInput): BessSizingResult {
        val loadKw = input.targetLoadKw.coerceAtLeast(1.0)
        val hours = input.backupHours.coerceAtLeast(0.25)
        val dod = (input.dodPercent / 100.0).coerceIn(0.2, 1.0)
        val rteSqrt = sqrt((input.roundTripEffPercent / 100.0).coerceIn(0.4, 1.0))
        val eolFactor = (1.0 - input.eolReservePercent / 100.0).coerceIn(0.5, 1.0)
        val auxFactor = (1.0 - input.auxHvacPercent / 100.0).coerceIn(0.7, 1.0)

        val usableKwh = loadKw * hours
        val grossKwh = usableKwh / (dod * rteSqrt * eolFactor * auxFactor)

        val unitCount = ceil(grossKwh / input.enclosureType.unitKwh).toInt().coerceAtLeast(1)
        val installedKwh = unitCount * input.enclosureType.unitKwh

        val cellV = input.cellNominalV.coerceIn(1.2, 4.5)
        val cellAh = input.cellCapacityAh.coerceAtLeast(10.0)
        val cellsInSeries = (input.dcBusVoltage.coerceIn(48.0, 1500.0) / cellV).roundToInt().coerceAtLeast(12)
        val actualDcV = cellsInSeries * cellV
        val singleStringKwh = (actualDcV * cellAh) / 1000.0
        val parallelStrings = ceil(installedKwh / singleStringKwh).toInt().coerceAtLeast(1)
        val totalBankAh = parallelStrings * cellAh
        val cRate = loadKw / installedKwh

        val pcsEff = (input.pcsEffPercent / 100.0).coerceIn(0.7, 1.0)
        val pcsPf = input.pcsPowerFactor.coerceIn(0.5, 1.0)
        val maxDcI = (loadKw * 1000.0) / (pcsEff * actualDcV)

        val pcsKva = (loadKw / pcsPf) * 1.10
        val acLvV = input.acLowVoltageV.coerceAtLeast(100.0)
        val pcsAcI = (pcsKva * 1000.0) / (sqrt(3.0) * acLvV)

        val minXfmrKva = pcsKva * 1.15
        val recXfmrKva = standardTransformerKvas.firstOrNull { it >= minXfmrKva }
            ?: (ceil(minXfmrKva / 500.0).toInt() * 500)
        val mvV = input.mvGridVoltageKv.coerceAtLeast(0.4) * 1000.0
        val xfmrLvI = (recXfmrKva * 1000.0) / (sqrt(3.0) * acLvV)
        val xfmrHvI = (recXfmrKva * 1000.0) / (sqrt(3.0) * mvV)
        val zPu = (input.transformerZPercent / 100.0).coerceIn(0.01, 0.25)
        val xfmrFaultKa = (xfmrLvI / zPu) / 1000.0

        val pvKwp = input.pvArrayKwp.coerceAtLeast(0.0)
        val pvInvKw = pvKwp / 1.15
        val pvInvEff = (input.pvInverterEffPercent / 100.0).coerceIn(0.7, 1.0)
        val pvDailyKwh = pvKwp * input.peakSunHours.coerceAtLeast(0.0) * pvInvEff * 0.85
        val pvCoverage = if (usableKwh > 0.0) (pvDailyKwh / usableKwh) * 100.0 else 0.0
        val pvAcI = (pvInvKw * 1000.0) / (sqrt(3.0) * acLvV)

        val genPf = input.generatorPf.coerceIn(0.6, 1.0)
        val rechargeKw = installedKwh * 0.25
        val minGenKva = ((loadKw + rechargeKw) / genPf) * 1.10
        val recGenKva = standardGenKvas.firstOrNull { it >= minGenKva }
            ?: (ceil(minGenKva / 250.0).toInt() * 250)
        val genFuelLph = (loadKw + rechargeKw * 0.5) * 0.24

        val auxKw = loadKw * (input.auxHvacPercent / 100.0)
        val weightTons = installedKwh * 0.0095 + unitCount * 2.5

        return BessSizingResult(
            usableEnergyKwh = usableKwh,
            grossRequiredKwh = grossKwh,
            enclosureCount = unitCount,
            actualInstalledKwh = installedKwh,
            cellsInSeries = cellsInSeries,
            actualDcVoltage = actualDcV,
            singleStringKwh = singleStringKwh,
            parallelStrings = parallelStrings,
            totalBankAh = totalBankAh,
            cRate = cRate,
            maxDcCurrentA = maxDcI,
            pcsRatedKva = pcsKva,
            pcsAcCurrentA = pcsAcI,
            recommendedTransformerKva = recXfmrKva,
            xfmrLvCurrentA = xfmrLvI,
            xfmrHvCurrentA = xfmrHvI,
            xfmrLvFaultKa = xfmrFaultKa,
            pvRecommendedInverterKw = pvInvKw,
            pvDailyEnergyKwh = pvDailyKwh,
            pvCoveragePercent = pvCoverage,
            pvInverterAcCurrentA = pvAcI,
            recommendedGeneratorKva = recGenKva,
            genFuelBurnLph = genFuelLph,
            auxHvacLoadKw = auxKw,
            estimatedWeightTons = weightTons
        )
    }
}
