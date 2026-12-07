package com.example.domain.calculators

import kotlin.math.*

enum class LoadEnvironment(val label: String) {
    HOME("Home / Residential"),
    INDUSTRIAL("Industrial / Commercial"),
    ALL("All Appliances")
}

enum class ApplianceGroup(val label: String, val environment: LoadEnvironment) {
    LIGHTING_FANS("Lighting & Fans", LoadEnvironment.HOME),
    HOME_HVAC("AC & Heating", LoadEnvironment.HOME),
    KITCHEN_LAUNDRY("Kitchen & Laundry", LoadEnvironment.HOME),
    HOME_UTILITY_EV("Electronics, Pump & EV", LoadEnvironment.HOME),
    IND_MOTORS("Industrial Motors & Pumps", LoadEnvironment.INDUSTRIAL),
    IND_MACHINERY("Welding, CNC & Press", LoadEnvironment.INDUSTRIAL),
    IND_PLANT_HVAC("Furnace, Chiller & Plant", LoadEnvironment.INDUSTRIAL)
}

enum class PowerInputUnit(val symbol: String) {
    WATTS("W"),
    KILOWATTS("kW"),
    HORSEPOWER("HP"),
    KVA("kVA")
}

enum class SupplySystemType(val label: String, val defaultVoltage: Double) {
    SINGLE_PHASE_230("1φ 230V AC", 230.0),
    SINGLE_PHASE_120("1φ 120V AC", 120.0),
    THREE_PHASE_400("3φ 400V AC", 400.0),
    THREE_PHASE_480("3φ 480V AC", 480.0),
    DC_48V("48V DC Bus", 48.0)
}

data class AppliancePreset(
    val id: String,
    val name: String,
    val group: ApplianceGroup,
    val approxWatts: Double,
    val powerFactor: Double = 0.90,
    val surgeFactor: Double = 1.0,
    val defaultHoursPerDay: Double = 4.0,
    val note: String = ""
)

data class LoadLineItem(
    val id: String,
    val name: String,
    val groupLabel: String,
    val ratedWatts: Double,
    val quantity: Int = 1,
    val powerFactor: Double = 0.90,
    val surgeFactor: Double = 1.0,
    val hoursPerDay: Double = 4.0,
    val enabled: Boolean = true
) {
    val totalWatts: Double get() = if (enabled) ratedWatts * quantity else 0.0
    val totalVa: Double get() = if (enabled) (ratedWatts * quantity) / powerFactor.coerceIn(0.1, 1.0) else 0.0
    val totalVar: Double get() {
        if (!enabled) return 0.0
        val pf = powerFactor.coerceIn(0.1, 1.0)
        return totalVa * sqrt(1.0 - pf * pf)
    }
    val dailyKwh: Double get() = (totalWatts * hoursPerDay) / 1000.0
}

data class LoadCalculationSummary(
    val activeItemCount: Int,
    val totalUnitsCount: Int,
    val connectedWatts: Double,
    val demandWatts: Double,
    val totalVa: Double,
    val totalVar: Double,
    val weightedPowerFactor: Double,
    val peakSurgeWatts: Double,
    val runningCurrentA: Double,
    val recommendedBreakerA: Int,
    val recommendedCopperMm2: Double,
    val recommendedGeneratorKva: Double,
    val dailyEnergyKwh: Double,
    val monthlyEnergyKwh: Double,
    val estimatedMonthlyCost: Double
)

object LoadCalculatorEngine {

    val presets: List<AppliancePreset> = listOf(
        // Home: Lighting & Fans
        AppliancePreset("led_bulb", "LED Bulb (9–15W)", ApplianceGroup.LIGHTING_FANS, 12.0, 0.90, 1.0, 6.0, "~12 W avg"),
        AppliancePreset("led_tube", "LED Tube Light (18–22W)", ApplianceGroup.LIGHTING_FANS, 20.0, 0.92, 1.0, 6.0, "~20 W avg"),
        AppliancePreset("ceiling_fan", "Ceiling Fan", ApplianceGroup.LIGHTING_FANS, 75.0, 0.85, 1.2, 10.0, "~75 W"),
        AppliancePreset("bldc_fan", "BLDC Energy-Saver Fan", ApplianceGroup.LIGHTING_FANS, 32.0, 0.95, 1.1, 10.0, "~32 W"),
        AppliancePreset("exhaust_fan", "Exhaust / Pedestal Fan", ApplianceGroup.LIGHTING_FANS, 55.0, 0.85, 1.2, 4.0, "~55 W"),
        AppliancePreset("outdoor_flood", "LED Flood / Security Light", ApplianceGroup.LIGHTING_FANS, 100.0, 0.95, 1.0, 10.0, "~100 W"),

        // Home: AC & Heating
        AppliancePreset("ac_1t", "Split AC 1.0 Ton", ApplianceGroup.HOME_HVAC, 1100.0, 0.88, 2.5, 6.0, "~1.1 kW (2.5x start)"),
        AppliancePreset("ac_1_5t", "Split AC 1.5 Ton", ApplianceGroup.HOME_HVAC, 1600.0, 0.88, 2.5, 6.0, "~1.6 kW (2.5x start)"),
        AppliancePreset("ac_2t", "Split AC 2.0 Ton", ApplianceGroup.HOME_HVAC, 2200.0, 0.88, 2.5, 6.0, "~2.2 kW"),
        AppliancePreset("ac_inv_1_5t", "Inverter Split AC 1.5 Ton", ApplianceGroup.HOME_HVAC, 1250.0, 0.95, 1.2, 8.0, "~1.25 kW soft-start"),
        AppliancePreset("geyser", "Electric Water Heater / Geyser", ApplianceGroup.HOME_HVAC, 2000.0, 1.00, 1.0, 1.5, "~2.0 kW resistive"),
        AppliancePreset("instant_geyser", "Instant Tankless Heater", ApplianceGroup.HOME_HVAC, 3500.0, 1.00, 1.0, 0.5, "~3.5 kW"),
        AppliancePreset("room_heater", "Room Space Heater", ApplianceGroup.HOME_HVAC, 1500.0, 1.00, 1.0, 3.0, "~1.5 kW"),

        // Home: Kitchen & Laundry
        AppliancePreset("fridge", "Refrigerator (Single/Double Door)", ApplianceGroup.KITCHEN_LAUNDRY, 200.0, 0.80, 3.0, 12.0, "~200 W (compressor 3x)"),
        AppliancePreset("deep_freezer", "Deep Freezer", ApplianceGroup.KITCHEN_LAUNDRY, 350.0, 0.80, 3.0, 12.0, "~350 W"),
        AppliancePreset("microwave", "Microwave Oven", ApplianceGroup.KITCHEN_LAUNDRY, 1200.0, 0.90, 1.2, 0.5, "~1.2 kW"),
        AppliancePreset("induction_cooktop", "Induction Cooktop", ApplianceGroup.KITCHEN_LAUNDRY, 2000.0, 0.95, 1.0, 1.5, "~2.0 kW"),
        AppliancePreset("electric_kettle", "Electric Kettle / Toaster", ApplianceGroup.KITCHEN_LAUNDRY, 1500.0, 1.00, 1.0, 0.5, "~1.5 kW"),
        AppliancePreset("rice_cooker", "Rice Cooker / Coffee Maker", ApplianceGroup.KITCHEN_LAUNDRY, 800.0, 1.00, 1.0, 1.0, "~800 W"),
        AppliancePreset("mixer_grinder", "Mixer Grinder / Blender", ApplianceGroup.KITCHEN_LAUNDRY, 750.0, 0.85, 2.0, 0.3, "~750 W"),
        AppliancePreset("washing_machine", "Washing Machine", ApplianceGroup.KITCHEN_LAUNDRY, 800.0, 0.85, 2.0, 1.0, "~800 W (2kW w/ heater)"),
        AppliancePreset("clothes_dryer", "Electric Clothes Dryer", ApplianceGroup.KITCHEN_LAUNDRY, 2800.0, 0.98, 1.2, 1.0, "~2.8 kW"),
        AppliancePreset("dishwasher", "Dishwasher", ApplianceGroup.KITCHEN_LAUNDRY, 1800.0, 0.98, 1.1, 1.0, "~1.8 kW"),

        // Home: Electronics, Pump & EV
        AppliancePreset("led_tv", "LED / Smart TV (43–65\")", ApplianceGroup.HOME_UTILITY_EV, 120.0, 0.92, 1.0, 5.0, "~120 W"),
        AppliancePreset("wifi_router", "Wi-Fi Router & ONT Modem", ApplianceGroup.HOME_UTILITY_EV, 15.0, 0.90, 1.0, 24.0, "~15 W 24/7"),
        AppliancePreset("laptop", "Laptop Charger", ApplianceGroup.HOME_UTILITY_EV, 65.0, 0.92, 1.0, 6.0, "~65 W"),
        AppliancePreset("desktop_pc", "Desktop Workstation + Monitor", ApplianceGroup.HOME_UTILITY_EV, 350.0, 0.95, 1.0, 6.0, "~350 W"),
        AppliancePreset("laser_printer", "Laser Printer", ApplianceGroup.HOME_UTILITY_EV, 650.0, 0.90, 1.8, 0.5, "~650 W fuser"),
        AppliancePreset("electric_iron", "Steam / Dry Iron", ApplianceGroup.HOME_UTILITY_EV, 1200.0, 1.00, 1.0, 0.5, "~1.2 kW"),
        AppliancePreset("vacuum", "Vacuum Cleaner", ApplianceGroup.HOME_UTILITY_EV, 1400.0, 0.88, 2.0, 0.5, "~1.4 kW"),
        AppliancePreset("water_pump_1hp", "Home Water Pump (1 HP)", ApplianceGroup.HOME_UTILITY_EV, 900.0, 0.82, 3.5, 1.5, "~900 W input (3.5x start)"),
        AppliancePreset("ev_charger_l2", "EV Home Charger (7.4 kW L2)", ApplianceGroup.HOME_UTILITY_EV, 7400.0, 0.99, 1.0, 4.0, "~7.4 kW (32A)"),

        // Industrial: Motors & Pumps
        AppliancePreset("ind_motor_1hp", "1 HP 3φ Induction Motor", ApplianceGroup.IND_MOTORS, 900.0, 0.80, 5.0, 8.0, "~0.9 kW in (DOL 5x start)"),
        AppliancePreset("ind_motor_3hp", "3 HP 3φ Induction Motor", ApplianceGroup.IND_MOTORS, 2500.0, 0.83, 5.0, 8.0, "~2.5 kW in (5x start)"),
        AppliancePreset("ind_motor_5hp", "5 HP 3φ Induction Motor", ApplianceGroup.IND_MOTORS, 4200.0, 0.85, 5.0, 8.0, "~4.2 kW in (5x start)"),
        AppliancePreset("ind_motor_10hp", "10 HP 3φ Induction Motor", ApplianceGroup.IND_MOTORS, 8300.0, 0.86, 5.0, 8.0, "~8.3 kW in (5x start)"),
        AppliancePreset("ind_motor_25hp", "25 HP 3φ Process Motor", ApplianceGroup.IND_MOTORS, 20500.0, 0.88, 5.0, 8.0, "~20.5 kW in"),
        AppliancePreset("ind_motor_50hp_vfd", "50 HP VFD-Driven Motor", ApplianceGroup.IND_MOTORS, 40000.0, 0.95, 1.3, 10.0, "~40 kW (VFD soft-start)"),
        AppliancePreset("ind_pump_5_5kw", "Industrial Centrifugal Pump", ApplianceGroup.IND_MOTORS, 5500.0, 0.85, 4.5, 8.0, "~5.5 kW"),
        AppliancePreset("air_compressor", "Industrial Air Compressor", ApplianceGroup.IND_MOTORS, 3700.0, 0.84, 5.0, 6.0, "~3.7 kW (5 HP)"),

        // Industrial: Welding, CNC & Press
        AppliancePreset("arc_welder", "Arc Welder (MMA / TIG)", ApplianceGroup.IND_MACHINERY, 5000.0, 0.70, 2.0, 4.0, "~5.0 kW (PF 0.70)"),
        AppliancePreset("mig_welder", "MIG / Spot Welding Station", ApplianceGroup.IND_MACHINERY, 8500.0, 0.75, 2.5, 4.0, "~8.5 kW"),
        AppliancePreset("cnc_center", "CNC Milling / Lathe Center", ApplianceGroup.IND_MACHINERY, 12000.0, 0.88, 2.0, 8.0, "~12.0 kW"),
        AppliancePreset("hydraulic_press", "Hydraulic Press Power Pack", ApplianceGroup.IND_MACHINERY, 15000.0, 0.85, 4.0, 6.0, "~15.0 kW"),
        AppliancePreset("conveyor_drive", "Conveyor Belt Drive System", ApplianceGroup.IND_MACHINERY, 4500.0, 0.86, 3.0, 10.0, "~4.5 kW"),
        AppliancePreset("lathe_bench", "Workshop Bench Grinder / Drill", ApplianceGroup.IND_MACHINERY, 1100.0, 0.84, 3.0, 3.0, "~1.1 kW"),

        // Industrial: Furnace, Chiller & Plant
        AppliancePreset("ind_furnace", "Industrial Electric Furnace / Kiln", ApplianceGroup.IND_PLANT_HVAC, 18000.0, 0.99, 1.0, 8.0, "~18.0 kW resistive"),
        AppliancePreset("ind_chiller", "Industrial Chiller / HVAC Plant", ApplianceGroup.IND_PLANT_HVAC, 25000.0, 0.87, 3.5, 10.0, "~25.0 kW"),
        AppliancePreset("cold_storage", "Cold Storage Compressor Unit", ApplianceGroup.IND_PLANT_HVAC, 11000.0, 0.85, 4.0, 14.0, "~11.0 kW"),
        AppliancePreset("high_bay_led", "Factory High-Bay LED Bank (10x)", ApplianceGroup.IND_PLANT_HVAC, 1500.0, 0.95, 1.0, 12.0, "~1.5 kW (10×150W)"),
        AppliancePreset("plc_server_rack", "Industrial PLC & Server Rack", ApplianceGroup.IND_PLANT_HVAC, 2500.0, 0.96, 1.0, 24.0, "~2.5 kW 24/7")
    )

    fun toWatts(rawValue: Double, unit: PowerInputUnit, powerFactor: Double): Double {
        val v = rawValue.coerceAtLeast(0.0)
        return when (unit) {
            PowerInputUnit.WATTS -> v
            PowerInputUnit.KILOWATTS -> v * 1000.0
            PowerInputUnit.HORSEPOWER -> (v * 745.7) / 0.85 // ~electrical input watts assuming 85% motor eff
            PowerInputUnit.KVA -> v * 1000.0 * powerFactor.coerceIn(0.1, 1.0)
        }
    }

    fun buildQuickFacilityBundle(bundleId: String): List<LoadLineItem> {
        var idx = 1
        fun add(presetId: String, qty: Int): LoadLineItem {
            val p = presets.first { it.id == presetId }
            return LoadLineItem(
                id = "quick_${bundleId}_${idx++}",
                name = p.name,
                groupLabel = p.group.label,
                ratedWatts = p.approxWatts,
                quantity = qty,
                powerFactor = p.powerFactor,
                surgeFactor = p.surgeFactor,
                hoursPerDay = p.defaultHoursPerDay
            )
        }
        return when (bundleId) {
            "home_2bhk" -> listOf(
                add("led_bulb", 8),
                add("ceiling_fan", 4),
                add("fridge", 1),
                add("led_tv", 1),
                add("wifi_router", 1),
                add("washing_machine", 1),
                add("ac_1_5t", 1),
                add("geyser", 1)
            )
            "home_3bhk_ev" -> listOf(
                add("led_bulb", 14),
                add("bldc_fan", 5),
                add("ac_inv_1_5t", 3),
                add("fridge", 1),
                add("induction_cooktop", 1),
                add("microwave", 1),
                add("washing_machine", 1),
                add("water_pump_1hp", 1),
                add("ev_charger_l2", 1)
            )
            "small_workshop" -> listOf(
                add("high_bay_led", 1),
                add("ind_motor_5hp", 2),
                add("air_compressor", 1),
                add("arc_welder", 1),
                add("lathe_bench", 2)
            )
            else -> listOf(
                add("high_bay_led", 3),
                add("ind_motor_10hp", 2),
                add("ind_motor_25hp", 1),
                add("cnc_center", 2),
                add("ind_chiller", 1),
                add("air_compressor", 2),
                add("plc_server_rack", 1)
            )
        }
    }

    fun calculate(
        items: List<LoadLineItem>,
        supplySystem: SupplySystemType,
        systemVoltage: Double,
        diversityPercent: Double,
        futureMarginPercent: Double,
        tariffPerKwh: Double
    ): LoadCalculationSummary {
        val active = items.filter { it.enabled && it.quantity > 0 }
        val connectedW = active.sumOf { it.totalWatts }
        val totalVaRaw = active.sumOf { it.totalVa }
        val totalVarRaw = active.sumOf { it.totalVar }

        val div = (diversityPercent / 100.0).coerceIn(0.1, 1.0)
        val margin = 1.0 + (futureMarginPercent / 100.0).coerceIn(0.0, 1.0)
        val demandW = connectedW * div
        val demandVa = totalVaRaw * div
        val demandVar = totalVarRaw * div
        val designVa = demandVa * margin

        val weightedPf = if (totalVaRaw > 1e-6) (connectedW / totalVaRaw).coerceIn(0.1, 1.0) else 1.0

        // Peak starting surge = running demand + max single appliance locked-rotor extra surge
        val maxExtraSurgeW = active.maxOfOrNull { item ->
            (item.surgeFactor - 1.0).coerceAtLeast(0.0) * item.ratedWatts
        } ?: 0.0
        val peakSurgeW = demandW + maxExtraSurgeW

        val safeV = systemVoltage.coerceAtLeast(12.0)
        val runningCurrent = when (supplySystem) {
            SupplySystemType.THREE_PHASE_400, SupplySystemType.THREE_PHASE_480 ->
                designVa / (sqrt(3.0) * safeV)
            SupplySystemType.SINGLE_PHASE_230, SupplySystemType.SINGLE_PHASE_120 ->
                designVa / safeV
            SupplySystemType.DC_48V ->
                (demandW * margin) / safeV
        }

        val breakerSteps = listOf(6, 10, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500)
        val requiredBreaker = runningCurrent * 1.25
        val recBreaker = breakerSteps.firstOrNull { it >= requiredBreaker } ?: breakerSteps.last()

        val copperTable = listOf(
            1.5 to 15.0, 2.5 to 21.0, 4.0 to 28.0, 6.0 to 36.0, 10.0 to 50.0,
            16.0 to 68.0, 25.0 to 89.0, 35.0 to 110.0, 50.0 to 134.0, 70.0 to 171.0,
            95.0 to 207.0, 120.0 to 239.0, 150.0 to 275.0, 185.0 to 314.0, 240.0 to 370.0, 300.0 to 425.0
        )
        val recCable = copperTable.firstOrNull { it.second >= requiredBreaker }?.first ?: 300.0

        // Generator / Inverter sizing with 25% headroom and surge check (0.8 PF typical genset)
        val surgeKva = (peakSurgeW / weightedPf.coerceAtLeast(0.7)) / 1000.0
        val recGenKva = max((designVa / 1000.0) * 1.25, surgeKva * 0.75)

        val dailyKwh = active.sumOf { it.dailyKwh } * div
        val monthlyKwh = dailyKwh * 30.0
        val monthlyCost = monthlyKwh * tariffPerKwh.coerceAtLeast(0.0)

        return LoadCalculationSummary(
            activeItemCount = active.size,
            totalUnitsCount = active.sumOf { it.quantity },
            connectedWatts = connectedW,
            demandWatts = demandW,
            totalVa = demandVa,
            totalVar = demandVar,
            weightedPowerFactor = weightedPf,
            peakSurgeWatts = peakSurgeW,
            runningCurrentA = runningCurrent,
            recommendedBreakerA = recBreaker,
            recommendedCopperMm2 = recCable,
            recommendedGeneratorKva = recGenKva,
            dailyEnergyKwh = dailyKwh,
            monthlyEnergyKwh = monthlyKwh,
            estimatedMonthlyCost = monthlyCost
        )
    }
}
