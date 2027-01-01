package com.example.domain.reference

enum class BatteryFormFactor(val label: String) {
    WALL_RACK_LV("48V Wall/Rack"),
    HV_STACK("HV Stack"),
    CI_CABINET("C&I Cabinet"),
    UTILITY_CONTAINER("Utility Container"),
    TUBULAR_FLA("Tubular Lead-Acid")
}

enum class BatteryCatalogTab(val label: String) {
    DIRECTORY("Batteries & BESS"),
    RUNTIME_CALC("Backup Runtime")
}

data class BatteryBessDatasheet(
    val id: String,
    val brand: String,
    val model: String,
    val chemistry: String,
    val formFactor: BatteryFormFactor,
    val nominalVoltageV: Double,
    val capacityAh: Double,
    val energyKwh: Double,
    val usableDodPct: Double,
    val maxChargeC: Double,
    val maxDischargeC: Double,
    val cycleLife: Int,
    val roundTripEffPct: Double,
    val bmsProtocol: String,
    val ipRating: String,
    val weightKg: Double,
    val dimensionsMm: String,
    val maxParallelUnits: Int,
    val warrantyYr: Int,
    val bdNote: String
) {
    val usableKwh: Double get() = energyKwh * (usableDodPct / 100.0)
    val maxDischargeKw: Double get() = energyKwh * maxDischargeC
}

data class BackupRuntimeResult(
    val totalEnergyKwh: Double,
    val usableEnergyKwh: Double,
    val runtimeHours: Double,
    val peakLoadOk: Boolean,
    val maxContinuousKw: Double,
    val dcCurrentAtLoadA: Double,
    val note: String
)

object BatteryBessCatalog {

    val brands = listOf(
        "Pylontech", "Dyness", "Huawei", "Deye", "Growatt",
        "BYD", "Felicity Solar", "CATL", "Sungrow", "Rahimafrooz / Hamko"
    )

    val entries: List<BatteryBessDatasheet> = listOf(
        BatteryBessDatasheet(
            id = "pylon_us5000", brand = "Pylontech", model = "US5000",
            chemistry = "LiFePO4 (15S)", formFactor = BatteryFormFactor.WALL_RACK_LV,
            nominalVoltageV = 48.0, capacityAh = 100.0, energyKwh = 4.8, usableDodPct = 95.0,
            maxChargeC = 0.8, maxDischargeC = 0.8, cycleLife = 6000, roundTripEffPct = 95.0,
            bmsProtocol = "CAN / RS485", ipRating = "IP20", weightKg = 39.7,
            dimensionsMm = "442 × 420 × 161", maxParallelUnits = 16, warrantyYr = 10,
            bdNote = "Widely paired with Solis, Deye, GoodWe & Growatt 48V hybrids"
        ),
        BatteryBessDatasheet(
            id = "dyness_b4850", brand = "Dyness", model = "B4850 / DL5.0C",
            chemistry = "LiFePO4 (16S)", formFactor = BatteryFormFactor.WALL_RACK_LV,
            nominalVoltageV = 51.2, capacityAh = 100.0, energyKwh = 5.12, usableDodPct = 90.0,
            maxChargeC = 1.0, maxDischargeC = 1.0, cycleLife = 6000, roundTripEffPct = 95.0,
            bmsProtocol = "CAN / RS485", ipRating = "IP20 / IP65", weightKg = 45.0,
            dimensionsMm = "558 × 545 × 150", maxParallelUnits = 50, warrantyYr = 10,
            bdNote = "Popular wall-mount LFP for BD duplex & office backup"
        ),
        BatteryBessDatasheet(
            id = "deye_se_g51", brand = "Deye", model = "SE-G5.1 Pro-B",
            chemistry = "LiFePO4 (16S)", formFactor = BatteryFormFactor.WALL_RACK_LV,
            nominalVoltageV = 51.2, capacityAh = 100.0, energyKwh = 5.12, usableDodPct = 90.0,
            maxChargeC = 1.0, maxDischargeC = 1.0, cycleLife = 6000, roundTripEffPct = 95.0,
            bmsProtocol = "CAN 2.0 / RS485", ipRating = "IP20", weightKg = 44.0,
            dimensionsMm = "440 × 540 × 133", maxParallelUnits = 64, warrantyYr = 10,
            bdNote = "Plug-and-play BMS sync with Deye SUN-SG04 hybrid inverters"
        ),
        BatteryBessDatasheet(
            id = "deye_rw_f16", brand = "Deye", model = "RW-F16 (16 kWh)",
            chemistry = "LiFePO4 (16S)", formFactor = BatteryFormFactor.WALL_RACK_LV,
            nominalVoltageV = 51.2, capacityAh = 314.0, energyKwh = 16.0, usableDodPct = 90.0,
            maxChargeC = 0.5, maxDischargeC = 0.5, cycleLife = 6000, roundTripEffPct = 95.0,
            bmsProtocol = "CAN / RS485", ipRating = "IP65", weightKg = 115.0,
            dimensionsMm = "480 × 830 × 235", maxParallelUnits = 32, warrantyYr = 10,
            bdNote = "High-capacity whole-home LFP bank for load-shedding backup"
        ),
        BatteryBessDatasheet(
            id = "felicity_lpbf48200", brand = "Felicity Solar", model = "LPBF48200-M",
            chemistry = "LiFePO4 (16S)", formFactor = BatteryFormFactor.WALL_RACK_LV,
            nominalVoltageV = 51.2, capacityAh = 200.0, energyKwh = 10.24, usableDodPct = 90.0,
            maxChargeC = 0.5, maxDischargeC = 0.6, cycleLife = 6000, roundTripEffPct = 95.0,
            bmsProtocol = "CAN / RS485", ipRating = "IP21", weightKg = 86.0,
            dimensionsMm = "707 × 442 × 235", maxParallelUnits = 15, warrantyYr = 5,
            bdNote = "Cost-effective 10 kWh floor/wall LFP common in BD market"
        ),
        BatteryBessDatasheet(
            id = "huawei_luna_15", brand = "Huawei", model = "LUNA2000-15-S0",
            chemistry = "LiFePO4 (HV Pack)", formFactor = BatteryFormFactor.HV_STACK,
            nominalVoltageV = 360.0, capacityAh = 41.7, energyKwh = 15.0, usableDodPct = 100.0,
            maxChargeC = 0.5, maxDischargeC = 0.5, cycleLife = 6000, roundTripEffPct = 96.0,
            bmsProtocol = "RS485 (FusionSolar)", ipRating = "IP66", weightKg = 163.8,
            dimensionsMm = "670 × 150 × 1320", maxParallelUnits = 2, warrantyYr = 10,
            bdNote = "Modular 5 kWh blocks with built-in pack optimizer; pairs w/ SUN2000"
        ),
        BatteryBessDatasheet(
            id = "growatt_apx_10", brand = "Growatt", model = "APX 10.0P-B1",
            chemistry = "LiFePO4 (HV Stack)", formFactor = BatteryFormFactor.HV_STACK,
            nominalVoltageV = 380.0, capacityAh = 26.3, energyKwh = 10.0, usableDodPct = 90.0,
            maxChargeC = 0.5, maxDischargeC = 0.5, cycleLife = 6000, roundTripEffPct = 95.5,
            bmsProtocol = "CAN / RS485", ipRating = "IP66", weightKg = 115.0,
            dimensionsMm = "690 × 185 × 660", maxParallelUnits = 6, warrantyYr = 10,
            bdNote = "Outdoor IP66 HV stack for Growatt MID/MOD-XH series"
        ),
        BatteryBessDatasheet(
            id = "byd_hvm_138", brand = "BYD", model = "Battery-Box HVM 13.8",
            chemistry = "LiFePO4 (Cobalt-free)", formFactor = BatteryFormFactor.HV_STACK,
            nominalVoltageV = 256.0, capacityAh = 53.9, energyKwh = 13.8, usableDodPct = 95.0,
            maxChargeC = 0.8, maxDischargeC = 0.8, cycleLife = 6000, roundTripEffPct = 96.0,
            bmsProtocol = "CAN / RS485", ipRating = "IP55", weightKg = 205.0,
            dimensionsMm = "585 × 298 × 1178", maxParallelUnits = 3, warrantyYr = 10,
            bdNote = "Tier-1 scalable stack compatible with GoodWe & SolaX HV hybrids"
        ),
        BatteryBessDatasheet(
            id = "huawei_luna_215_ci", brand = "Huawei", model = "LUNA2000-215-2S10",
            chemistry = "LiFePO4 (Liquid-Cooled)", formFactor = BatteryFormFactor.CI_CABINET,
            nominalVoltageV = 768.0, capacityAh = 280.0, energyKwh = 215.0, usableDodPct = 90.0,
            maxChargeC = 0.5, maxDischargeC = 0.5, cycleLife = 8000, roundTripEffPct = 91.3,
            bmsProtocol = "Modbus TCP / CAN", ipRating = "IP55", weightKg = 2650.0,
            dimensionsMm = "1150 × 1800 × 2100", maxParallelUnits = 20, warrantyYr = 10,
            bdNote = "C&I factory peak-shaving & DG backup cabinet (AC-coupled 108 kW PCS)"
        ),
        BatteryBessDatasheet(
            id = "dyness_dh200f", brand = "Dyness", model = "DH200F (215 kWh)",
            chemistry = "LiFePO4 (Air/Liquid)", formFactor = BatteryFormFactor.CI_CABINET,
            nominalVoltageV = 768.0, capacityAh = 280.0, energyKwh = 215.0, usableDodPct = 90.0,
            maxChargeC = 0.5, maxDischargeC = 0.5, cycleLife = 6000, roundTripEffPct = 90.0,
            bmsProtocol = "Modbus TCP / EMS", ipRating = "IP54", weightKg = 2500.0,
            dimensionsMm = "1000 × 1400 × 2300", maxParallelUnits = 12, warrantyYr = 10,
            bdNote = "All-in-one RMG/textile commercial BESS cabinet with fire suppression"
        ),
        BatteryBessDatasheet(
            id = "catl_enerc_372", brand = "CATL", model = "EnerC 20ft (3.72 MWh)",
            chemistry = "LiFePO4 (280Ah Liquid)", formFactor = BatteryFormFactor.UTILITY_CONTAINER,
            nominalVoltageV = 1331.2, capacityAh = 2800.0, energyKwh = 3727.0, usableDodPct = 90.0,
            maxChargeC = 0.5, maxDischargeC = 0.5, cycleLife = 8000, roundTripEffPct = 88.5,
            bmsProtocol = "Modbus TCP / IEC 104", ipRating = "IP55", weightKg = 34500.0,
            dimensionsMm = "6058 × 2438 × 2896", maxParallelUnits = 100, warrantyYr = 10,
            bdNote = "Utility-scale grid-forming & microgrid container (1500V DC bus)"
        ),
        BatteryBessDatasheet(
            id = "sungrow_pt2", brand = "Sungrow", model = "PowerTitan 2.0 (5 MWh)",
            chemistry = "LiFePO4 (314Ah Liquid)", formFactor = BatteryFormFactor.UTILITY_CONTAINER,
            nominalVoltageV = 1331.2, capacityAh = 3760.0, energyKwh = 5015.0, usableDodPct = 90.0,
            maxChargeC = 0.5, maxDischargeC = 0.5, cycleLife = 8000, roundTripEffPct = 89.0,
            bmsProtocol = "Modbus TCP / IEC 61850", ipRating = "IP55", weightKg = 42000.0,
            dimensionsMm = "6058 × 2438 × 2896", maxParallelUnits = 100, warrantyYr = 10,
            bdNote = "Utility AC-block BESS for industrial parks & grid solar smoothing"
        ),
        BatteryBessDatasheet(
            id = "bd_tubular_12v200", brand = "Rahimafrooz / Hamko", model = "Solar Tubular 12V 200Ah",
            chemistry = "Lead-Acid Deep-Cycle", formFactor = BatteryFormFactor.TUBULAR_FLA,
            nominalVoltageV = 12.0, capacityAh = 200.0, energyKwh = 2.4, usableDodPct = 50.0,
            maxChargeC = 0.12, maxDischargeC = 0.2, cycleLife = 1200, roundTripEffPct = 82.0,
            bmsProtocol = "None (Voltage Profile)", ipRating = "IP20", weightKg = 62.0,
            dimensionsMm = "518 × 274 × 242", maxParallelUnits = 8, warrantyYr = 2,
            bdNote = "Widely available locally in BD; size bank at 50% DoD (4 units = 48V)"
        )
    )

    fun computeBackupRuntime(
        battery: BatteryBessDatasheet,
        unitCount: Int,
        loadKw: Double,
        inverterEffPct: Double = 93.0
    ): BackupRuntimeResult {
        val qty = unitCount.coerceAtLeast(1)
        val totalKwh = battery.energyKwh * qty
        val usableKwh = battery.usableKwh * qty
        val maxKw = battery.maxDischargeKw * qty
        val eff = (inverterEffPct / 100.0).coerceIn(0.65, 0.99)
        val safeLoadKw = loadKw.coerceAtLeast(0.05)
        val dcPowerKw = safeLoadKw / eff
        val runtimeHr = usableKwh / dcPowerKw
        val dcAmps = (dcPowerKw * 1000.0) / battery.nominalVoltageV.coerceAtLeast(12.0)
        val peakOk = dcPowerKw <= maxKw * 1.02

        val note = if (peakOk) {
            "Load draws ${fmt1(dcPowerKw)} kW DC (${fmt1(dcAmps)} A @ ${fmt0(battery.nominalVoltageV)}V). Safe continuous rating: ${fmt1(maxKw)} kW."
        } else {
            "Load (${fmt1(dcPowerKw)} kW DC) exceeds max continuous discharge (${fmt1(maxKw)} kW) — add more units in parallel."
        }

        return BackupRuntimeResult(
            totalEnergyKwh = totalKwh,
            usableEnergyKwh = usableKwh,
            runtimeHours = runtimeHr,
            peakLoadOk = peakOk,
            maxContinuousKw = maxKw,
            dcCurrentAtLoadA = dcAmps,
            note = note
        )
    }

    private fun fmt0(v: Double) = String.format(java.util.Locale.US, "%.0f", v)
    private fun fmt1(v: Double) = String.format(java.util.Locale.US, "%.1f", v)
}
