package com.example.domain.registry

import com.example.domain.model.*

internal object HouseAndBoardTemplates {

    fun all(): List<CircuitProject> = listOf(
        houseSinglePhaseMainWiring(),
        houseTwoWayStaircaseWiring(),
        houseInverterHybridBackupWiring(),
        singlePhaseHomeDistributionBoard(),
        threePhaseCommercialSmdb(),
        atsEssentialAcDistributionBoard(),
        ledBayLightingPanel(),
        solar4StringDcCombinerBox(),
        utility1500vDcCombinerDiagram(),
        solarDualMpptStringArray(),
        solar6StringHybridDcCombiner(),
        mpptBuckChargeControllerPanel()
    )

    // ── Typical House Wiring ────────────────────────────────────────────────

    fun houseSinglePhaseMainWiring(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "MAINS_230V", customLabel = "230V 50Hz", x = 3f, y = 9f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val kwh = PlacedComponent("m1", "energy_meter", "KWH_MAIN", customLabel = "Utility kWh", x = 8f, y = 7f)
        val iso = PlacedComponent("iso1", "isolator", "MAIN_63A", customLabel = "63A DP Iso", x = 13f, y = 7f, numericParams = mapOf("closed" to 1.0))
        val rccb = PlacedComponent("rccb1", "rccb", "RCCB_30MA", customLabel = "30mA RCD", x = 18f, y = 7f, numericParams = mapOf("idnMa" to 30.0, "closed" to 1.0))
        val spd = PlacedComponent("spd1", "spd", "SPD_T2", customLabel = "275V SPD", x = 13f, y = 13f, rotationDeg = 90f, numericParams = mapOf("clampV" to 450.0))
        val bus = PlacedComponent("bus1", "busbar", "HOUSE_BUS", customLabel = "Live Bus", x = 23f, y = 7f, numericParams = mapOf("ampacity" to 100.0))

        val cb1 = PlacedComponent("cb1", "mcb", "MCB_6A", customLabel = "6A Light", x = 28f, y = 4f, numericParams = mapOf("ratedCurrent" to 6.0, "closed" to 1.0))
        val cb2 = PlacedComponent("cb2", "rcbo", "RCBO_16A", customLabel = "16A Socket", x = 28f, y = 8f, numericParams = mapOf("ratedCurrent" to 16.0, "closed" to 1.0))
        val cb3 = PlacedComponent("cb3", "mcb", "MCB_20A", customLabel = "20A AC Unit", x = 28f, y = 12f, numericParams = mapOf("ratedCurrent" to 20.0, "closed" to 1.0))
        val cb4 = PlacedComponent("cb4", "mcb", "MCB_16A", customLabel = "16A Geyser", x = 28f, y = 16f, numericParams = mapOf("ratedCurrent" to 16.0, "closed" to 1.0))

        val ld1 = PlacedComponent("ld1", "resistor", "LIGHTS", customLabel = "LED 260Ω", x = 34f, y = 4f, numericParams = mapOf("resistance" to 260.0, "powerRating" to 500.0))
        val ld2 = PlacedComponent("ld2", "resistor", "SOCKETS", customLabel = "Plugs 44Ω", x = 34f, y = 8f, numericParams = mapOf("resistance" to 44.0, "powerRating" to 3000.0))
        val ld3 = PlacedComponent("ld3", "resistor", "SPLIT_AC", customLabel = "AC 24Ω", x = 34f, y = 12f, numericParams = mapOf("resistance" to 24.0, "powerRating" to 4000.0))
        val ld4 = PlacedComponent("ld4", "resistor", "HEATER", customLabel = "Heater 35Ω", x = 34f, y = 16f, numericParams = mapOf("resistance" to 35.0, "powerRating" to 3000.0))

        val neu = PlacedComponent("n1", "neutral", "N_BAR", x = 39f, y = 10f)
        val pe = PlacedComponent("pe1", "earthing_sys", "PE_ROD", x = 13f, y = 18f, numericParams = mapOf("earthR" to 1.0))
        val gnd = PlacedComponent("gnd1", "ground", "GND_SUP", x = 3f, y = 14f)

        return CircuitProject(
            id = "tpl_house_1ph_main",
            name = "1-Phase House Wiring (Meter -> RCCB -> Sub-Circuits)",
            description = "Standard residential 230V 50Hz wiring: Utility kWh meter, 63A DP Isolator, 30mA RCCB, Type-2 SPD to PE earth, and 4 MCB/RCBO sub-circuits for Lighting, Sockets, Split AC & Water Heater.",
            folder = "House Wiring",
            isTemplate = true,
            components = listOf(ac, kwh, iso, rccb, spd, bus, cb1, cb2, cb3, cb4, ld1, ld2, ld3, ld4, neu, pe, gnd),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "m1", "p1"),
                WireSegment("w2", "m1", "p2", "iso1", "p1"),
                WireSegment("w3", "iso1", "p2", "spd1", "p1"),
                WireSegment("w4", "spd1", "p2", "pe1", "gnd"),
                WireSegment("w5", "iso1", "p2", "rccb1", "p1"),
                WireSegment("w6", "rccb1", "p2", "bus1", "b1"),
                WireSegment("w7", "bus1", "b2", "cb1", "p1", waypoints = listOf(GridPoint(23f, 4f))),
                WireSegment("w8", "bus1", "b2", "cb2", "p1", waypoints = listOf(GridPoint(23f, 8f))),
                WireSegment("w9", "bus1", "b3", "cb3", "p1", waypoints = listOf(GridPoint(25f, 12f))),
                WireSegment("w10", "bus1", "b3", "cb4", "p1", waypoints = listOf(GridPoint(24.5f, 7f), GridPoint(24.5f, 16f))),
                WireSegment("w11", "cb1", "p2", "ld1", "p1"),
                WireSegment("w12", "cb2", "p2", "ld2", "p1"),
                WireSegment("w13", "cb3", "p2", "ld3", "p1"),
                WireSegment("w14", "cb4", "p2", "ld4", "p1"),
                WireSegment("w15", "ld1", "p2", "n1", "gnd"),
                WireSegment("w16", "ld2", "p2", "n1", "gnd"),
                WireSegment("w17", "ld3", "p2", "n1", "gnd"),
                WireSegment("w18", "ld4", "p2", "n1", "gnd"),
                WireSegment("w19", "ac1", "neg", "gnd1", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_hw1", "SERVICE ENTRY: kWh -> DP ISO -> SPD -> 30mA RCCB", 4f, 2f),
                CircuitAnnotation("ann_hw2", "RESIDENTIAL SUB-CIRCUITS (L1..L4 -> NEUTRAL)", 26f, 1.5f)
            )
        )
    }

    fun houseTwoWayStaircaseWiring(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "MAINS_230V", customLabel = "230V 50Hz", x = 3f, y = 8f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val mcb = PlacedComponent("cb1", "mcb", "MCB_6A", customLabel = "6A Light CB", x = 8f, y = 6f, numericParams = mapOf("ratedCurrent" to 6.0, "closed" to 1.0))
        val sw1 = PlacedComponent("sw1", "switch_spdt", "SW_GROUND", customLabel = "Downstairs S1", x = 14f, y = 6f, numericParams = mapOf("position" to 0.0, "ron" to 0.01))
        val sw2 = PlacedComponent("sw2", "switch_spdt", "SW_FIRST", customLabel = "Upstairs S2", x = 21f, y = 6f, mirrorX = true, numericParams = mapOf("position" to 0.0, "ron" to 0.01))
        val amm = PlacedComponent("a1", "ammeter_ac", "I_LAMP", x = 26f, y = 6f)
        val lamp = PlacedComponent("r1", "resistor", "STAIR_LAMP", customLabel = "24W LED Eq", x = 31f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 2200.0, "powerRating" to 50.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_LAMP", x = 36f, y = 8f, rotationDeg = 90f)
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_2WAY", x = 26f, y = 13f)
        val neu = PlacedComponent("n1", "neutral", "NEUTRAL", x = 31f, y = 15f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_MAINS", x = 3f, y = 14f)

        return CircuitProject(
            id = "tpl_house_twoway_stair",
            name = "Two-Way Staircase Lighting Wiring (Dual SPDT)",
            description = "Classic residential 2-way lighting control using two SPDT switches (S1 & S2) connected via L1/L2 traveler conductors. Toggle either switch position (0/1) to turn staircase lamp ON or OFF.",
            folder = "House Wiring",
            isTemplate = true,
            components = listOf(ac, mcb, sw1, sw2, amm, lamp, vm, osc, neu, gnd),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "cb1", "p1"),
                WireSegment("w2", "cb1", "p2", "sw1", "com"),
                WireSegment("w3", "sw1", "n1", "sw2", "n1"),
                WireSegment("w4", "sw1", "n2", "sw2", "n2"),
                WireSegment("w5", "sw2", "com", "a1", "p1"),
                WireSegment("w6", "a1", "p2", "r1", "p1"),
                WireSegment("w7", "r1", "p1", "vm1", "p1"),
                WireSegment("w8", "cb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(10f, 12f))),
                WireSegment("w9", "r1", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(29.5f, 6f), GridPoint(29.5f, 14f))),
                WireSegment("w10", "r1", "p2", "n1", "gnd"),
                WireSegment("w11", "vm1", "p2", "n1", "gnd"),
                WireSegment("w12", "osc1", "gnd", "n1", "gnd", waypoints = listOf(GridPoint(26f, 16.5f), GridPoint(30.3f, 16.5f), GridPoint(30.3f, 14f))),
                WireSegment("w13", "ac1", "neg", "gnd1", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_2w1", "L1 & L2 TRAVELER WIRES BETWEEN SPDT SWITCHES", 12f, 2.5f),
                CircuitAnnotation("ann_2w2", "STAIRCASE LAMP & NEUTRAL RETURN", 27f, 2.5f)
            )
        )
    }

    fun houseInverterHybridBackupWiring(): CircuitProject {
        val mains = PlacedComponent("ac1", "ac_voltage", "GRID_230V", customLabel = "Utility 230V", x = 3f, y = 6f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val cbMain = PlacedComponent("cb1", "mcb", "MAIN_40A", customLabel = "40A Main", x = 8f, y = 5f, numericParams = mapOf("ratedCurrent" to 40.0, "closed" to 1.0))
        val cbNon = PlacedComponent("cb2", "mcb", "MCB_AC", customLabel = "Non-Ess 20A", x = 14f, y = 3f, numericParams = mapOf("ratedCurrent" to 20.0, "closed" to 1.0))
        val nonLoad = PlacedComponent("rl1", "resistor", "HEAVY_AC", customLabel = "Heavy AC 30Ω", x = 20f, y = 3f, numericParams = mapOf("resistance" to 30.0, "powerRating" to 3000.0))

        val bat = PlacedComponent("bat1", "battery", "IPS_BAT", customLabel = "24V 200Ah", x = 3f, y = 14f, numericParams = mapOf("nominalV" to 24.0, "capacityAh" to 200.0, "internalR" to 0.02))
        val inv = PlacedComponent("inv1", "offgrid_inverter", "IPS_INV", customLabel = "2kVA Pure Sine", x = 9f, y = 14f, numericParams = mapOf("ratedKw" to 2.0, "acVrms" to 230.0, "frequency" to 50.0))
        val ats = PlacedComponent("ats1", "ats_changeover", "UPS_ATS", customLabel = "Auto Bypass", x = 16f, y = 10f, numericParams = mapOf("sourceSelect" to 1.0, "ron" to 0.008))
        val busEss = PlacedComponent("bus1", "busbar", "ESS_BUS", customLabel = "UPS Bus", x = 22f, y = 10f, numericParams = mapOf("ampacity" to 63.0))
        val cbEss = PlacedComponent("cb3", "mcb", "MCB_ESS", customLabel = "10A Ess.", x = 27f, y = 10f, numericParams = mapOf("ratedCurrent" to 10.0, "closed" to 1.0))
        val essLoad = PlacedComponent("rl2", "resistor", "FANS_LIGHTS", customLabel = "Lights/WiFi", x = 33f, y = 10f, numericParams = mapOf("resistance" to 110.0, "powerRating" to 800.0))

        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_IPS", x = 27f, y = 16f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 6f, y = 18f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_AC", x = 26f, y = 6f)

        return CircuitProject(
            id = "tpl_house_inverter_backup",
            name = "Home Inverter / IPS Backup & Essential DB Wiring",
            description = "Whole-home IPS/Inverter backup split wiring separating Non-Essential heavy AC loads (mains only) from Essential Lighting/Fan/Router sub-circuits fed via automatic ATS changeover.",
            folder = "House Wiring",
            isTemplate = true,
            components = listOf(mains, cbMain, cbNon, nonLoad, bat, inv, ats, busEss, cbEss, essLoad, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "cb1", "p1"),
                WireSegment("w2", "cb1", "p2", "cb2", "p1"),
                WireSegment("w3", "cb2", "p2", "rl1", "p1"),
                WireSegment("w4", "cb1", "p2", "ats1", "n1"),
                WireSegment("w5", "bat1", "pos", "inv1", "dcp"),
                WireSegment("w6", "inv1", "ac1", "ats1", "n2"),
                WireSegment("w7", "ats1", "com", "bus1", "b1"),
                WireSegment("w8", "bus1", "b3", "cb3", "p1"),
                WireSegment("w9", "cb3", "p2", "rl2", "p1"),
                WireSegment("w10", "cb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(10f, 7f), GridPoint(12.5f, 7f), GridPoint(12.5f, 19.5f), GridPoint(24f, 19.5f), GridPoint(24f, 15f))),
                WireSegment("w11", "bus1", "b2", "osc1", "ch2", waypoints = listOf(GridPoint(22f, 17f))),
                WireSegment("w12", "ac1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 8f), GridPoint(1f, 17f))),
                WireSegment("w13", "bat1", "neg", "gnd1", "gnd"),
                WireSegment("w14", "inv1", "dcn", "gnd1", "gnd"),
                WireSegment("w15", "inv1", "ac2", "gnd1", "gnd"),
                WireSegment("w16", "rl1", "p2", "gnd2", "gnd"),
                WireSegment("w17", "rl2", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(35f, 5f))),
                WireSegment("w18", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(30f, 18f), GridPoint(30f, 5f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_hb1", "NON-ESSENTIAL MAINS CIRCUIT (AC / GEYSER)", 12f, 1.2f),
                CircuitAnnotation("ann_hb2", "24V IPS INVERTER + ATS -> ESSENTIAL DB", 9f, 17f)
            )
        )
    }

    // ── AC Distribution Boards ──────────────────────────────────────────────

    fun singlePhaseHomeDistributionBoard(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "INCOMER_230V", customLabel = "230V Supply", x = 3f, y = 8f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val iso = PlacedComponent("iso1", "isolator", "MAIN_SW", customLabel = "100A Isolator", x = 8f, y = 7f, numericParams = mapOf("closed" to 1.0))
        val db = PlacedComponent("db1", "dist_board", "MDB_1PH", customLabel = "1φ MDB", x = 13f, y = 7f, numericParams = mapOf("ratedCurrent" to 100.0, "closed" to 1.0))
        val rccb = PlacedComponent("rccb1", "rccb", "RCD_30MA", customLabel = "63A 30mA", x = 18f, y = 7f, numericParams = mapOf("idnMa" to 30.0, "closed" to 1.0))
        val spd = PlacedComponent("spd1", "spd", "TYPE2_SPD", x = 13f, y = 13f, rotationDeg = 90f, numericParams = mapOf("clampV" to 450.0))
        val bus = PlacedComponent("bus1", "busbar", "COMB_BUS", customLabel = "Cu Busbar", x = 23f, y = 7f, numericParams = mapOf("ampacity" to 100.0))

        val cb1 = PlacedComponent("cb1", "mcb", "MCB_L1", customLabel = "B6 Lighting", x = 28f, y = 4f, numericParams = mapOf("ratedCurrent" to 6.0, "closed" to 1.0))
        val cb2 = PlacedComponent("cb2", "rcbo", "RCBO_K1", customLabel = "C16 Kitchen", x = 28f, y = 8f, numericParams = mapOf("ratedCurrent" to 16.0, "closed" to 1.0))
        val cb3 = PlacedComponent("cb3", "mcb", "MCB_AC", customLabel = "C20 HVAC", x = 28f, y = 12f, numericParams = mapOf("ratedCurrent" to 20.0, "closed" to 1.0))
        val cb4 = PlacedComponent("cb4", "mcb", "MCB_EV", customLabel = "C32 Cooker/EV", x = 28f, y = 16f, numericParams = mapOf("ratedCurrent" to 32.0, "closed" to 1.0))

        val r1 = PlacedComponent("r1", "resistor", "R_LIGHT", customLabel = "200Ω", x = 34f, y = 4f, numericParams = mapOf("resistance" to 200.0, "powerRating" to 500.0))
        val r2 = PlacedComponent("r2", "resistor", "R_KITCH", customLabel = "30Ω", x = 34f, y = 8f, numericParams = mapOf("resistance" to 30.0, "powerRating" to 3000.0))
        val r3 = PlacedComponent("r3", "resistor", "R_HVAC", customLabel = "22Ω", x = 34f, y = 12f, numericParams = mapOf("resistance" to 22.0, "powerRating" to 3500.0))
        val r4 = PlacedComponent("r4", "resistor", "R_EV", customLabel = "15Ω", x = 34f, y = 16f, numericParams = mapOf("resistance" to 15.0, "powerRating" to 6000.0))

        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_MDB", x = 23f, y = 14f, rotationDeg = 90f)
        val pe = PlacedComponent("pe1", "earthing_sys", "EARTH_BAR", x = 13f, y = 18f, numericParams = mapOf("earthR" to 1.0))
        val neu = PlacedComponent("n1", "neutral", "NEUTRAL_BAR", x = 39f, y = 10f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_SUP", x = 3f, y = 14f)

        return CircuitProject(
            id = "tpl_ac_db_1ph_mdb",
            name = "1-Phase Main AC Distribution Board (MDB)",
            description = "IEC 61439 residential/office Main Distribution Board (MDB) with 100A Main Switch, Type-2 SPD, 30mA RCCB, copper comb busbar, voltmeter, and B6/C16/C20/C32 branch breakers.",
            folder = "AC Distribution Boards",
            isTemplate = true,
            components = listOf(ac, iso, db, rccb, spd, bus, cb1, cb2, cb3, cb4, r1, r2, r3, r4, vm, pe, neu, gnd),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "iso1", "p1"),
                WireSegment("w2", "iso1", "p2", "db1", "p1"),
                WireSegment("w3", "db1", "p2", "spd1", "p1"),
                WireSegment("w4", "spd1", "p2", "pe1", "gnd"),
                WireSegment("w5", "db1", "p2", "rccb1", "p1"),
                WireSegment("w6", "rccb1", "p2", "bus1", "b1"),
                WireSegment("w7", "bus1", "b2", "vm1", "p1"),
                WireSegment("w8", "vm1", "p2", "pe1", "gnd"),
                WireSegment("w9", "bus1", "b3", "cb1", "p1", waypoints = listOf(GridPoint(25f, 4f))),
                WireSegment("w10", "bus1", "b3", "cb2", "p1", waypoints = listOf(GridPoint(25f, 8f))),
                WireSegment("w11", "bus1", "b3", "cb3", "p1", waypoints = listOf(GridPoint(25f, 8.5f), GridPoint(25.5f, 8.5f), GridPoint(25.5f, 12f))),
                WireSegment("w12", "bus1", "b3", "cb4", "p1", waypoints = listOf(GridPoint(24.5f, 7f), GridPoint(24.5f, 16f))),
                WireSegment("w13", "cb1", "p2", "r1", "p1"),
                WireSegment("w14", "cb2", "p2", "r2", "p1"),
                WireSegment("w15", "cb3", "p2", "r3", "p1"),
                WireSegment("w16", "cb4", "p2", "r4", "p1"),
                WireSegment("w17", "r1", "p2", "n1", "gnd"),
                WireSegment("w18", "r2", "p2", "n1", "gnd"),
                WireSegment("w19", "r3", "p2", "n1", "gnd"),
                WireSegment("w20", "r4", "p2", "n1", "gnd"),
                WireSegment("w21", "ac1", "neg", "gnd1", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_mdb1", "100A INCOMER -> SPD -> 30mA RCCB -> COMB BUSBAR", 4f, 2f),
                CircuitAnnotation("ann_mdb2", "OUTGOING MCB / RCBO WAYS", 28f, 1.5f)
            )
        )
    }

    fun threePhaseCommercialSmdb(): CircuitProject {
        val src = PlacedComponent("v3p", "three_phase_source", "GRID_400V", customLabel = "400V 3φ 50Hz", x = 3f, y = 9f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))
        val cb1 = PlacedComponent("cb1", "mccb", "MCCB_L1", customLabel = "250A R-Ph", x = 9f, y = 4f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val cb2 = PlacedComponent("cb2", "mccb", "MCCB_L2", customLabel = "250A Y-Ph", x = 9f, y = 9f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val cb3 = PlacedComponent("cb3", "mccb", "MCCB_L3", customLabel = "250A B-Ph", x = 9f, y = 14f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))

        val db = PlacedComponent("db1", "dist_board", "SMDB_BUS", customLabel = "SMDB L1", x = 15f, y = 4f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val a2 = PlacedComponent("a2", "ammeter_ac", "AMP_L2", x = 15f, y = 9f)
        val a3 = PlacedComponent("a3", "ammeter_ac", "AMP_L3", x = 15f, y = 14f)

        val spd1 = PlacedComponent("spd1", "spd", "SPD_L1", x = 20f, y = 1f, rotationDeg = 90f, numericParams = mapOf("clampV" to 450.0))
        val rL1 = PlacedComponent("rl1", "resistor", "L1_LIGHTS", customLabel = "L1 25Ω", x = 23f, y = 4f, numericParams = mapOf("resistance" to 25.0, "powerRating" to 5000.0))
        val rL2 = PlacedComponent("rl2", "resistor", "L2_POWER", customLabel = "L2 20Ω", x = 23f, y = 9f, numericParams = mapOf("resistance" to 20.0, "powerRating" to 5000.0))
        val rL3 = PlacedComponent("rl3", "resistor", "L3_UPS", customLabel = "L3 18Ω", x = 23f, y = 14f, numericParams = mapOf("resistance" to 18.0, "powerRating" to 5000.0))
        val chiller = PlacedComponent("m3", "motor_3ph_ind", "CHILLER_3PH", customLabel = "15kW 3φ Load", x = 33f, y = 10f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 15000.0))

        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_SMDB", x = 33f, y = 17f)
        val pe = PlacedComponent("pe1", "earthing_sys", "PE_SMDB", x = 20f, y = 19f, numericParams = mapOf("earthR" to 1.0))
        val neu = PlacedComponent("n1", "neutral", "N_SMDB", x = 27f, y = 15f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_SRC", x = 3f, y = 15f)

        return CircuitProject(
            id = "tpl_ac_db_3ph_smdb",
            name = "3-Phase Commercial Sub-Main DB (SMDB 400V)",
            description = "Balanced 400V 3-Phase Commercial SMDB with 3-pole 250A MCCB incomer, phase ammeters, surge arrester, single-phase L1/L2/L3 branch feeders, and a 15kW 3-phase HVAC Chiller motor.",
            folder = "AC Distribution Boards",
            isTemplate = true,
            components = listOf(src, cb1, cb2, cb3, db, a2, a3, spd1, rL1, rL2, rL3, chiller, osc, pe, neu, gnd),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "cb1", "p1"),
                WireSegment("w3", "v3p", "l2", "cb2", "p1"),
                WireSegment("w4", "v3p", "l3", "cb3", "p1"),
                WireSegment("w5", "cb1", "p2", "db1", "p1"),
                WireSegment("w6", "cb2", "p2", "a2", "p1"),
                WireSegment("w7", "cb3", "p2", "a3", "p1"),
                WireSegment("w8", "db1", "p2", "spd1", "p1"),
                WireSegment("w9", "spd1", "p2", "pe1", "gnd"),
                WireSegment("w10", "db1", "p2", "rl1", "p1"),
                WireSegment("w11", "a2", "p2", "rl2", "p1"),
                WireSegment("w12", "a3", "p2", "rl3", "p1"),
                WireSegment("w13", "rl1", "p2", "n1", "gnd", waypoints = listOf(GridPoint(26.5f, 4f), GridPoint(26.5f, 14f))),
                WireSegment("w14", "rl2", "p2", "n1", "gnd", waypoints = listOf(GridPoint(26f, 9f), GridPoint(26f, 14f))),
                WireSegment("w15", "rl3", "p2", "n1", "gnd"),
                WireSegment("w16", "db1", "p2", "m3", "l1", waypoints = listOf(GridPoint(18f, 4f), GridPoint(18f, 2.2f), GridPoint(29.5f, 2.2f), GridPoint(29.5f, 9f))),
                WireSegment("w17", "a2", "p2", "m3", "l2", waypoints = listOf(GridPoint(18.5f, 9f), GridPoint(18.5f, 11.2f), GridPoint(29f, 11.2f), GridPoint(29f, 10f))),
                WireSegment("w18", "a3", "p2", "m3", "l3", waypoints = listOf(GridPoint(19f, 14f), GridPoint(19f, 16f), GridPoint(30f, 16f), GridPoint(30f, 11f))),
                WireSegment("w19", "db1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(17.4f, 4f), GridPoint(17.4f, 16.5f), GridPoint(30.4f, 16.5f), GridPoint(30.4f, 16f))),
                WireSegment("w20", "a2", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(17.8f, 9f), GridPoint(17.8f, 17f))),
                WireSegment("w21", "a3", "p2", "osc1", "ch3", waypoints = listOf(GridPoint(18.2f, 14f), GridPoint(18.2f, 17.5f), GridPoint(30.6f, 17.5f), GridPoint(30.6f, 18f))),
                WireSegment("w22", "n1", "gnd", "osc1", "ch4", waypoints = listOf(GridPoint(27f, 19.5f), GridPoint(35f, 19.5f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_smdb1", "3-PHASE 400V MCCB INCOMER & METERING", 3f, 2f),
                CircuitAnnotation("ann_smdb2", "R-Y-B FEEDERS & 15kW 3φ CHILLER", 22f, 2f)
            )
        )
    }

    fun atsEssentialAcDistributionBoard(): CircuitProject {
        val grid = PlacedComponent("grid1", "grid_connection", "UTILITY_230V", customLabel = "Utility Mains", x = 3f, y = 5f, numericParams = mapOf("voltageRms" to 230.0, "frequency" to 50.0))
        val gen = PlacedComponent("dg1", "diesel_generator", "DG_100KVA", customLabel = "Standby Genset", x = 3f, y = 13f, numericParams = mapOf("ratedKva" to 100.0, "voltage" to 230.0, "frequency" to 50.0, "enabled" to 1.0))
        val mcbGrid = PlacedComponent("cb1", "mccb", "CB_MAINS", customLabel = "Mains MCCB", x = 8f, y = 5f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))
        val mcbGen = PlacedComponent("cb2", "mccb", "CB_GEN", customLabel = "Gen MCCB", x = 8f, y = 13f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))

        val mcbNon = PlacedComponent("cbNon", "mcb", "NON_ESS_CB", customLabel = "Non-Ess CB", x = 14f, y = 2f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))
        val rNon = PlacedComponent("rNon", "resistor", "SHED_LOAD", customLabel = "Non-Ess 20Ω", x = 20f, y = 2f, numericParams = mapOf("resistance" to 20.0, "powerRating" to 4000.0))

        val ats = PlacedComponent("ats1", "ats_changeover", "ATS_160A", customLabel = "ATS Switch", x = 14f, y = 9f, numericParams = mapOf("sourceSelect" to 0.0, "ron" to 0.005))
        val esdb = PlacedComponent("db1", "dist_board", "ESDB_PANEL", customLabel = "Essential DB", x = 19f, y = 9f, numericParams = mapOf("ratedCurrent" to 125.0, "closed" to 1.0))
        val bus = PlacedComponent("bus1", "busbar", "ESS_BUS", customLabel = "Critical Bus", x = 24f, y = 9f, numericParams = mapOf("ampacity" to 125.0))
        val cbSrv = PlacedComponent("cb3", "rcbo", "SERVER_CB", customLabel = "32A Server", x = 29f, y = 7f, numericParams = mapOf("ratedCurrent" to 32.0, "closed" to 1.0))
        val cbEmg = PlacedComponent("cb4", "mcb", "EMG_LIGHT", customLabel = "10A Emerg.", x = 29f, y = 12f, numericParams = mapOf("ratedCurrent" to 10.0, "closed" to 1.0))
        val rSrv = PlacedComponent("rSrv", "resistor", "SERVERS", customLabel = "Server 18Ω", x = 35f, y = 7f, numericParams = mapOf("resistance" to 18.0, "powerRating" to 4000.0))
        val rEmg = PlacedComponent("rEmg", "resistor", "EMG_LED", customLabel = "Lights 90Ω", x = 35f, y = 12f, numericParams = mapOf("resistance" to 90.0, "powerRating" to 1000.0))

        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_ATS", x = 24f, y = 16f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_SRC", x = 3f, y = 18f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_LOAD", x = 35f, y = 17f)

        return CircuitProject(
            id = "tpl_ac_db_ats_esdb",
            name = "ATS Dual-Bus Essential & Non-Essential AC DB",
            description = "Commercial Automatic Transfer Switch (ATS) AC Distribution panel separating Utility-only Non-Essential loads from Generator-backed Essential DB (Server & Emergency Lighting) circuits.",
            folder = "AC Distribution Boards",
            isTemplate = true,
            components = listOf(grid, gen, mcbGrid, mcbGen, mcbNon, rNon, ats, esdb, bus, cbSrv, cbEmg, rSrv, rEmg, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "grid1", "pos", "cb1", "p1"),
                WireSegment("w2", "cb1", "p2", "cbNon", "p1"),
                WireSegment("w3", "cbNon", "p2", "rNon", "p1"),
                WireSegment("w4", "cb1", "p2", "ats1", "n1"),
                WireSegment("w5", "dg1", "out", "cb2", "p1"),
                WireSegment("w6", "cb2", "p2", "ats1", "n2"),
                WireSegment("w7", "ats1", "com", "db1", "p1"),
                WireSegment("w8", "db1", "p2", "bus1", "b1"),
                WireSegment("w9", "bus1", "b3", "cb3", "p1"),
                WireSegment("w10", "bus1", "b3", "cb4", "p1"),
                WireSegment("w11", "cb3", "p2", "rSrv", "p1"),
                WireSegment("w12", "cb4", "p2", "rEmg", "p1"),
                WireSegment("w13", "cb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(10.5f, 5f), GridPoint(10.5f, 15f))),
                WireSegment("w14", "bus1", "b2", "osc1", "ch2"),
                WireSegment("w15", "grid1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(0.4f, 7f), GridPoint(0.4f, 17f))),
                WireSegment("w16", "dg1", "gnd", "gnd1", "gnd"),
                WireSegment("w17", "rNon", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(38.5f, 2f), GridPoint(38.5f, 16f))),
                WireSegment("w18", "rSrv", "p2", "gnd2", "gnd"),
                WireSegment("w19", "rEmg", "p2", "gnd2", "gnd"),
                WireSegment("w20", "osc1", "gnd", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_ats1", "MAINS + STANDBY GEN -> ATS CHANGEOVER", 3f, 17f),
                CircuitAnnotation("ann_ats2", "ESSENTIAL SUB-DB (ESDB) BACKUP FEEDERS", 22f, 5f)
            )
        )
    }

    // ── DC Combiner Box Diagrams ────────────────────────────────────────────

    fun solar4StringDcCombinerBox(): CircuitProject {
        val pv1 = PlacedComponent("pv1", "pv_array", "STR1", customLabel = "Str1 10s1p", x = 3f, y = 3f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv2 = PlacedComponent("pv2", "pv_array", "STR2", customLabel = "Str2 10s1p", x = 3f, y = 8f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv3 = PlacedComponent("pv3", "pv_array", "STR3", customLabel = "Str3 10s1p", x = 3f, y = 13f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv4 = PlacedComponent("pv4", "pv_array", "STR4", customLabel = "Str4 10s1p", x = 3f, y = 18f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))

        val f1 = PlacedComponent("f1", "fuse", "F_PV1", customLabel = "20A gPV", x = 8f, y = 3f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f2 = PlacedComponent("f2", "fuse", "F_PV2", customLabel = "20A gPV", x = 8f, y = 8f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f3 = PlacedComponent("f3", "fuse", "F_PV3", customLabel = "20A gPV", x = 8f, y = 13f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f4 = PlacedComponent("f4", "fuse", "F_PV4", customLabel = "20A gPV", x = 8f, y = 18f, numericParams = mapOf("ratedCurrent" to 20.0))

        val d1 = PlacedComponent("d1", "power_diode", "D1_BLK", x = 13f, y = 3f, numericParams = mapOf("vf" to 0.7))
        val d2 = PlacedComponent("d2", "power_diode", "D2_BLK", x = 13f, y = 8f, numericParams = mapOf("vf" to 0.7))
        val d3 = PlacedComponent("d3", "power_diode", "D3_BLK", x = 13f, y = 13f, numericParams = mapOf("vf" to 0.7))
        val d4 = PlacedComponent("d4", "power_diode", "D4_BLK", x = 13f, y = 18f, numericParams = mapOf("vf" to 0.7))

        val bus = PlacedComponent("bus1", "busbar", "DC_COMB_BUS", customLabel = "DC Combiner", x = 19f, y = 10f, numericParams = mapOf("ampacity" to 125.0))
        val spd = PlacedComponent("spd1", "spd", "DC_SPD_1KV", customLabel = "1000V DC SPD", x = 19f, y = 15f, rotationDeg = 90f, numericParams = mapOf("clampV" to 1000.0))
        val iso = PlacedComponent("iso1", "isolator", "DC_ISO_100A", customLabel = "100A DC Iso", x = 24f, y = 10f, numericParams = mapOf("closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_COMB_DC", x = 29f, y = 10f)
        val inv = PlacedComponent("inv1", "string_inverter", "SINV_15KW", customLabel = "15kW Inverter", x = 34f, y = 10f, numericParams = mapOf("ratedKw" to 15.0, "acVrms" to 230.0, "frequency" to 50.0))
        val load = PlacedComponent("rl1", "resistor", "AC_GRID_EQ", customLabel = "Grid 18Ω", x = 39f, y = 11f, rotationDeg = 90f, numericParams = mapOf("resistance" to 18.0, "powerRating" to 15000.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_DC_COMB", x = 29f, y = 5f, rotationDeg = 90f)

        val pe = PlacedComponent("pe1", "earthing_sys", "PE_SPD", x = 19f, y = 20f, numericParams = mapOf("earthR" to 1.0))
        val gnd1 = PlacedComponent("gnd1", "ground", "DC_NEG_BUS", x = 9f, y = 22f)
        val gnd2 = PlacedComponent("gnd2", "ground", "AC_NEU", x = 36f, y = 17f)

        return CircuitProject(
            id = "tpl_dc_combiner_4str",
            name = "4-String Solar PV DC Combiner Box Diagram",
            description = "Discrete 4-String Solar DC Combiner Box schematic showing PV strings 1–4, 20A gPV string fuses, reverse-blocking diodes, common DC busbar, 1000VDC SPD to earth, DC isolator, shunt ammeter, and String Inverter.",
            folder = "DC Combiner Boxes",
            isTemplate = true,
            components = listOf(pv1, pv2, pv3, pv4, f1, f2, f3, f4, d1, d2, d3, d4, bus, spd, iso, amm, inv, load, vm, pe, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1"),
                WireSegment("w2", "pv2", "pos", "f2", "p1"),
                WireSegment("w3", "pv3", "pos", "f3", "p1"),
                WireSegment("w4", "pv4", "pos", "f4", "p1"),
                WireSegment("w5", "f1", "p2", "d1", "anode"),
                WireSegment("w6", "f2", "p2", "d2", "anode"),
                WireSegment("w7", "f3", "p2", "d3", "anode"),
                WireSegment("w8", "f4", "p2", "d4", "anode"),
                WireSegment("w9", "d1", "cathode", "bus1", "b1"),
                WireSegment("w10", "d2", "cathode", "bus1", "b1"),
                WireSegment("w11", "d3", "cathode", "bus1", "b1"),
                WireSegment("w12", "d4", "cathode", "bus1", "b1"),
                WireSegment("w13", "bus1", "b2", "spd1", "p1"),
                WireSegment("w14", "spd1", "p2", "pe1", "gnd"),
                WireSegment("w15", "bus1", "b3", "iso1", "p1"),
                WireSegment("w16", "iso1", "p2", "a1", "p1"),
                WireSegment("w17", "a1", "p2", "inv1", "dcp"),
                WireSegment("w18", "a1", "p2", "vm1", "p1"),
                WireSegment("w19", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(26.5f, 7f), GridPoint(26.5f, 21f))),
                WireSegment("w20", "inv1", "ac1", "rl1", "p1"),
                WireSegment("w21", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 5f), GridPoint(1f, 21f))),
                WireSegment("w22", "pv2", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 10f), GridPoint(1f, 21f))),
                WireSegment("w23", "pv3", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 15f), GridPoint(1f, 21f))),
                WireSegment("w24", "pv4", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 20f), GridPoint(1f, 21f))),
                WireSegment("w25", "inv1", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(32f, 21f))),
                WireSegment("w26", "inv1", "ac2", "gnd2", "gnd"),
                WireSegment("w27", "rl1", "p2", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_dc1", "PV STRINGS + gPV FUSES + BLOCKING DIODES", 3f, 0.8f),
                CircuitAnnotation("ann_dc2", "DC COMBINER BUS + SPD + 100A ISOLATOR -> INVERTER", 19f, 2f)
            )
        )
    }

    fun utility1500vDcCombinerDiagram(): CircuitProject {
        val pv1 = PlacedComponent("pv1", "pv_array", "ARRAY_A", customLabel = "Array A 30s2p", x = 3f, y = 4f, numericParams = mapOf("seriesCount" to 30.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))
        val pv2 = PlacedComponent("pv2", "pv_array", "ARRAY_B", customLabel = "Array B 30s2p", x = 3f, y = 9f, numericParams = mapOf("seriesCount" to 30.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))
        val pv3 = PlacedComponent("pv3", "pv_array", "ARRAY_C", customLabel = "Array C 30s2p", x = 3f, y = 14f, numericParams = mapOf("seriesCount" to 30.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))

        val f1 = PlacedComponent("f1", "fuse", "F_A", customLabel = "30A 1500V", x = 8f, y = 4f, numericParams = mapOf("ratedCurrent" to 30.0))
        val f2 = PlacedComponent("f2", "fuse", "F_B", customLabel = "30A 1500V", x = 8f, y = 9f, numericParams = mapOf("ratedCurrent" to 30.0))
        val f3 = PlacedComponent("f3", "fuse", "F_C", customLabel = "30A 1500V", x = 8f, y = 14f, numericParams = mapOf("ratedCurrent" to 30.0))

        val dcb = PlacedComponent("dcb1", "dc_combiner_box", "DCB_1500V", customLabel = "1500V Combiner", x = 14f, y = 9f, numericParams = mapOf("fuseRatingA" to 30.0, "maxSysV" to 1500.0, "spdClampV" to 1350.0, "closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_MAIN_DC", x = 19f, y = 9f)
        val mccb = PlacedComponent("cb1", "mccb", "DC_MCCB", customLabel = "250A DC CB", x = 24f, y = 9f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val inv = PlacedComponent("inv1", "central_inverter", "CINV_1MW", customLabel = "1MW Central Inv", x = 29f, y = 9f, numericParams = mapOf("ratedKw" to 1000.0, "acVrms" to 690.0, "frequency" to 50.0))
        val tx = PlacedComponent("tx1", "xfmr_1ph", "TX_690_33K", customLabel = "690V/33kV", x = 34f, y = 9f, numericParams = mapOf("primaryV" to 690.0, "secondaryV" to 33000.0, "ratedPower" to 1250.0, "windingR" to 0.35))
        val load = PlacedComponent("rl1", "resistor", "MV_GRID_33K", customLabel = "33kV Grid", x = 39f, y = 10f, rotationDeg = 90f, numericParams = mapOf("resistance" to 1000.0, "powerRating" to 1000000.0))

        val pe = PlacedComponent("pe1", "earthing_sys", "PE_ARRAY", x = 14f, y = 16f, numericParams = mapOf("earthR" to 1.0))
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 6f, y = 19f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_MV", x = 34f, y = 16f)

        return CircuitProject(
            id = "tpl_dc_combiner_1500v",
            name = "Utility 1500VDC Solar Combiner Box -> Central Inverter",
            description = "Utility-scale 1500VDC solar PV architecture: 3 high-voltage PV array sub-fields with 30A gPV fuses feeding a 1500VDC Combiner Box (blocking diodes, SPD & isolator) into a DC MCCB, 1MW Central Inverter, and 690V/33kV Step-Up Transformer.",
            folder = "DC Combiner Boxes",
            isTemplate = true,
            components = listOf(pv1, pv2, pv3, f1, f2, f3, dcb, amm, mccb, inv, tx, load, pe, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1"),
                WireSegment("w2", "pv2", "pos", "f2", "p1"),
                WireSegment("w3", "pv3", "pos", "f3", "p1"),
                WireSegment("w4", "f1", "p2", "dcb1", "pv1"),
                WireSegment("w5", "f2", "p2", "dcb1", "pv2"),
                WireSegment("w6", "f3", "p2", "dcb1", "pv3"),
                WireSegment("w7", "dcb1", "gnd", "pe1", "gnd"),
                WireSegment("w8", "dcb1", "out_p", "a1", "p1"),
                WireSegment("w9", "a1", "p2", "cb1", "p1"),
                WireSegment("w10", "cb1", "p2", "inv1", "dcp"),
                WireSegment("w11", "inv1", "ac1", "tx1", "p1"),
                WireSegment("w12", "tx1", "s1", "rl1", "p1"),
                WireSegment("w13", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 6f), GridPoint(1f, 18f))),
                WireSegment("w14", "pv2", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 11f), GridPoint(1f, 18f))),
                WireSegment("w15", "pv3", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 16f), GridPoint(1f, 18f))),
                WireSegment("w16", "inv1", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(27f, 18f))),
                WireSegment("w17", "inv1", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(31f, 15f))),
                WireSegment("w18", "tx1", "p2", "gnd2", "gnd"),
                WireSegment("w19", "tx1", "s2", "gnd2", "gnd"),
                WireSegment("w20", "rl1", "p2", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_udc1", "1500VDC PV SUB-ARRAYS + COMBINER BOX", 3f, 1.5f),
                CircuitAnnotation("ann_udc2", "DC MCCB -> 1MW CENTRAL INV -> 33kV STEP-UP", 22f, 4f)
            )
        )
    }

    fun solarDualMpptStringArray(): CircuitProject {
        val pv1 = PlacedComponent("pv1", "pv_array", "STR_EAST", customLabel = "East 12s1p", x = 3f, y = 4f, numericParams = mapOf("seriesCount" to 12.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv2 = PlacedComponent("pv2", "pv_array", "STR_WEST", customLabel = "West 12s1p", x = 3f, y = 13f, numericParams = mapOf("seriesCount" to 12.0, "parallelStrings" to 1.0, "irradiance" to 850.0))
        val f1 = PlacedComponent("f1", "fuse", "F_MPPT1", customLabel = "20A gPV", x = 8f, y = 4f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f2 = PlacedComponent("f2", "fuse", "F_MPPT2", customLabel = "20A gPV", x = 8f, y = 13f, numericParams = mapOf("ratedCurrent" to 20.0))
        val iso1 = PlacedComponent("iso1", "isolator", "DC_ISO1", customLabel = "63A DC Iso", x = 13f, y = 4f, numericParams = mapOf("closed" to 1.0))
        val iso2 = PlacedComponent("iso2", "isolator", "DC_ISO2", customLabel = "63A DC Iso", x = 13f, y = 13f, numericParams = mapOf("closed" to 1.0))
        val spd = PlacedComponent("spd1", "spd", "DC_SPD", customLabel = "1000VDC SPD", x = 13f, y = 8f, rotationDeg = 90f, numericParams = mapOf("clampV" to 1000.0))
        val pe = PlacedComponent("pe1", "earthing_sys", "PE_PV", x = 13f, y = 19f, numericParams = mapOf("earthR" to 1.0))
        val a1 = PlacedComponent("a1", "ammeter_dc", "I_STR1", x = 18f, y = 4f)
        val a2 = PlacedComponent("a2", "ammeter_dc", "I_STR2", x = 18f, y = 13f)
        val inv1 = PlacedComponent("inv1", "string_inverter", "MPPT1_5KW", customLabel = "MPPT1 5kW", x = 24f, y = 5f, numericParams = mapOf("ratedKw" to 5.0, "efficiency" to 98.0))
        val inv2 = PlacedComponent("inv2", "string_inverter", "MPPT2_5KW", customLabel = "MPPT2 5kW", x = 24f, y = 14f, numericParams = mapOf("ratedKw" to 5.0, "efficiency" to 98.0))
        val acBus = PlacedComponent("bus1", "busbar", "AC_SOLAR_BUS", customLabel = "AC Export Bus", x = 30f, y = 9f, numericParams = mapOf("ampacity" to 100.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_AC_GRID", x = 30f, y = 4f, rotationDeg = 90f)
        val netm = PlacedComponent("netm1", "bidirectional_meter", "NET_METER", customLabel = "Net kWh", x = 35f, y = 9f)
        val grid = PlacedComponent("grid1", "grid_connection", "GRID_230V", customLabel = "230V Grid", x = 40f, y = 10f, numericParams = mapOf("voltageRms" to 230.0, "frequency" to 50.0, "gridR" to 0.05))
        val gnd1 = PlacedComponent("gnd1", "ground", "DC_NEG", x = 6f, y = 19f)
        val gnd2 = PlacedComponent("gnd2", "ground", "AC_N", x = 35f, y = 17f)

        return CircuitProject(
            id = "tpl_solar_dual_mppt_string",
            name = "Dual-MPPT Solar String Array -> Net Metered Grid",
            description = "East/West dual-MPPT PV string installation: 2 × 12s1p strings with 20A gPV fuses, DC isolators, 1000VDC Type-2 SPD, DC shunt ammeters, dual 5kW string inverters, AC combiner busbar, and bidirectional net meter.",
            folder = "Solar & Hybrid Systems",
            isTemplate = true,
            components = listOf(pv1, pv2, f1, f2, iso1, iso2, spd, pe, a1, a2, inv1, inv2, acBus, vm, netm, grid, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1"),
                WireSegment("w2", "f1", "p2", "iso1", "p1"),
                WireSegment("w3", "iso1", "p2", "a1", "p1"),
                WireSegment("w4", "a1", "p2", "inv1", "dcp"),
                WireSegment("w5", "iso1", "p1", "spd1", "p1"),
                WireSegment("w6", "spd1", "p2", "pe1", "gnd"),
                WireSegment("w7", "pv2", "pos", "f2", "p1"),
                WireSegment("w8", "f2", "p2", "iso2", "p1"),
                WireSegment("w9", "iso2", "p2", "a2", "p1"),
                WireSegment("w10", "a2", "p2", "inv2", "dcp"),
                WireSegment("w11", "inv1", "ac1", "bus1", "b1", waypoints = listOf(GridPoint(27f, 4f), GridPoint(27f, 9f))),
                WireSegment("w12", "inv2", "ac1", "bus1", "b1", waypoints = listOf(GridPoint(27f, 13f), GridPoint(27f, 9f))),
                WireSegment("w13", "bus1", "b2", "vm1", "p1"),
                WireSegment("w14", "vm1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(32f, 4f), GridPoint(32f, 17f))),
                WireSegment("w15", "bus1", "b3", "netm1", "p1"),
                WireSegment("w16", "netm1", "p2", "grid1", "pos"),
                WireSegment("w17", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 6f), GridPoint(1f, 19f))),
                WireSegment("w18", "pv2", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 15f), GridPoint(1f, 19f))),
                WireSegment("w19", "inv1", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(21f, 19f))),
                WireSegment("w20", "inv2", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(21f, 19f))),
                WireSegment("w21", "inv1", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(26f, 17f))),
                WireSegment("w22", "inv2", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(26f, 17f))),
                WireSegment("w23", "grid1", "neg", "gnd2", "gnd", waypoints = listOf(GridPoint(40f, 17f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_dmppt1", "DUAL EAST/WEST PV STRINGS + DC ISOLATION", 3f, 1.2f),
                CircuitAnnotation("ann_dmppt2", "DUAL MPPT STRING INVERTERS -> NET METER", 24f, 1.2f)
            )
        )
    }

    fun solar6StringHybridDcCombiner(): CircuitProject {
        val pv1 = PlacedComponent("pv1", "pv_array", "PV_S1", customLabel = "Str1 10s1p", x = 3f, y = 2f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv2 = PlacedComponent("pv2", "pv_array", "PV_S2", customLabel = "Str2 10s1p", x = 3f, y = 6f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv3 = PlacedComponent("pv3", "pv_array", "PV_S3", customLabel = "Str3 10s1p", x = 3f, y = 10f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv4 = PlacedComponent("pv4", "pv_array", "PV_S4", customLabel = "Str4 10s1p", x = 3f, y = 14f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv5 = PlacedComponent("pv5", "pv_array", "PV_S5", customLabel = "Str5 10s1p", x = 3f, y = 18f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val pv6 = PlacedComponent("pv6", "pv_array", "PV_S6", customLabel = "Str6 10s1p", x = 3f, y = 22f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))

        val f1 = PlacedComponent("f1", "fuse", "F_S1", customLabel = "20A", x = 8f, y = 2f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f2 = PlacedComponent("f2", "fuse", "F_S2", customLabel = "20A", x = 8f, y = 6f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f3 = PlacedComponent("f3", "fuse", "F_S3", customLabel = "20A", x = 8f, y = 10f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f4 = PlacedComponent("f4", "fuse", "F_S4", customLabel = "20A", x = 8f, y = 14f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f5 = PlacedComponent("f5", "fuse", "F_S5", customLabel = "20A", x = 8f, y = 18f, numericParams = mapOf("ratedCurrent" to 20.0))
        val f6 = PlacedComponent("f6", "fuse", "F_S6", customLabel = "20A", x = 8f, y = 22f, numericParams = mapOf("ratedCurrent" to 20.0))

        val dcb1 = PlacedComponent("dcb1", "dc_combiner_box", "DCB_NORTH", customLabel = "Sub-Array A", x = 14f, y = 6f, numericParams = mapOf("fuseRatingA" to 20.0, "maxSysV" to 1000.0, "spdClampV" to 1000.0, "closed" to 1.0))
        val dcb2 = PlacedComponent("dcb2", "dc_combiner_box", "DCB_SOUTH", customLabel = "Sub-Array B", x = 14f, y = 18f, numericParams = mapOf("fuseRatingA" to 20.0, "maxSysV" to 1000.0, "spdClampV" to 1000.0, "closed" to 1.0))
        val bus = PlacedComponent("bus1", "busbar", "DC_MAIN_BUS", customLabel = "Main DC Bus", x = 20f, y = 12f, numericParams = mapOf("ampacity" to 160.0))
        val cbDc = PlacedComponent("cb_dc", "mccb", "DC_MCCB_125A", customLabel = "125A DC CB", x = 25f, y = 12f, numericParams = mapOf("ratedCurrent" to 125.0, "closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_PV_TOTAL", x = 30f, y = 12f)
        val inv = PlacedComponent("inv1", "hybrid_inverter", "HIV_15KW", customLabel = "Hybrid 15kW", x = 35f, y = 12f, numericParams = mapOf("ratedKw" to 15.0, "acVrms" to 230.0, "frequency" to 50.0), stringParams = mapOf("workMode" to "Backup UPS"))
        val bat = PlacedComponent("bat1", "li_ion_battery", "LFP_48V", customLabel = "48V 200Ah LFP", x = 35f, y = 19f, numericParams = mapOf("nominalV" to 48.0, "capacityAh" to 200.0))
        val rl = PlacedComponent("rl1", "resistor", "CRITICAL_AC", customLabel = "Load 12Ω", x = 41f, y = 12f, rotationDeg = 90f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 15000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_6STR", x = 41f, y = 5f)
        val pe = PlacedComponent("pe1", "earthing_sys", "PE_COMB", x = 14f, y = 25f, numericParams = mapOf("earthR" to 1.0))
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 7f, y = 26f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_AC", x = 38f, y = 24f)

        return CircuitProject(
            id = "tpl_dc_combiner_6str_hybrid",
            name = "6-String Solar DC Combiner -> 48V Hybrid Inverter",
            description = "6-string commercial solar combiner: Strings 1–3 and 4–6 protected by 20A fuses into dual DC Combiner Boxes with SPD, summed onto a 125A DC busbar feeding a 15kW Hybrid Inverter and 48V LFP battery bank.",
            folder = "DC Combiner Boxes",
            isTemplate = true,
            components = listOf(pv1, pv2, pv3, pv4, pv5, pv6, f1, f2, f3, f4, f5, f6, dcb1, dcb2, bus, cbDc, amm, inv, bat, rl, osc, pe, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1"),
                WireSegment("w2", "pv2", "pos", "f2", "p1"),
                WireSegment("w3", "pv3", "pos", "f3", "p1"),
                WireSegment("w4", "pv4", "pos", "f4", "p1"),
                WireSegment("w5", "pv5", "pos", "f5", "p1"),
                WireSegment("w6", "pv6", "pos", "f6", "p1"),
                WireSegment("w7", "f1", "p2", "dcb1", "pv1"),
                WireSegment("w8", "f2", "p2", "dcb1", "pv2"),
                WireSegment("w9", "f3", "p2", "dcb1", "pv3"),
                WireSegment("w10", "f4", "p2", "dcb2", "pv1"),
                WireSegment("w11", "f5", "p2", "dcb2", "pv2"),
                WireSegment("w12", "f6", "p2", "dcb2", "pv3"),
                WireSegment("w13", "dcb1", "gnd", "pe1", "gnd", waypoints = listOf(GridPoint(11.5f, 8f), GridPoint(11.5f, 25f))),
                WireSegment("w14", "dcb2", "gnd", "pe1", "gnd"),
                WireSegment("w15", "dcb1", "out_p", "bus1", "b1", waypoints = listOf(GridPoint(17f, 6f), GridPoint(17f, 12f))),
                WireSegment("w16", "dcb2", "out_p", "bus1", "b1", waypoints = listOf(GridPoint(17f, 18f), GridPoint(17f, 12f))),
                WireSegment("w17", "bus1", "b3", "cb_dc", "p1"),
                WireSegment("w18", "cb_dc", "p2", "a1", "p1"),
                WireSegment("w19", "a1", "p2", "inv1", "dcp"),
                WireSegment("w20", "bat1", "pos", "inv1", "batp"),
                WireSegment("w21", "inv1", "ac1", "rl1", "p1"),
                WireSegment("w22", "a1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(32f, 4f))),
                WireSegment("w23", "inv1", "ac1", "osc1", "ch2", waypoints = listOf(GridPoint(37f, 6f))),
                WireSegment("w24", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(43f, 7f), GridPoint(43f, 24f))),
                WireSegment("w25", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 3f), GridPoint(1f, 26f))),
                WireSegment("w26", "pv2", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 7f), GridPoint(1f, 26f))),
                WireSegment("w27", "pv3", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 11f), GridPoint(1f, 26f))),
                WireSegment("w28", "pv4", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 15f), GridPoint(1f, 26f))),
                WireSegment("w29", "pv5", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 19f), GridPoint(1f, 26f))),
                WireSegment("w30", "pv6", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 23f), GridPoint(1f, 26f))),
                WireSegment("w31", "inv1", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(33f, 26f))),
                WireSegment("w32", "bat1", "neg", "gnd2", "gnd"),
                WireSegment("w33", "inv1", "ac2", "gnd2", "gnd"),
                WireSegment("w34", "rl1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(41f, 24f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_6s1", "6 PV STRINGS -> DUAL DC COMBINERS + SPD", 3f, 0.5f),
                CircuitAnnotation("ann_6s2", "125A DC BUS -> HYBRID INVERTER + 48V LFP", 22f, 2f)
            )
        )
    }

    fun ledBayLightingPanel(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "MAINS_230V", customLabel = "230V Lighting", x = 3f, y = 6f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val cb = PlacedComponent("cb1", "mcb", "MCB_C16", customLabel = "C16A Lighting", x = 8f, y = 4f, numericParams = mapOf("ratedCurrent" to 16.0, "closed" to 1.0))
        val wm = PlacedComponent("wm1", "wattmeter", "W_BAY", customLabel = "Panel Watts", x = 13f, y = 4f)
        val km = PlacedComponent("km1", "contactor", "KM_LUX", customLabel = "Daylight KM", x = 19f, y = 8f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val vCtrl = PlacedComponent("vctrl", "dc_voltage", "TIMER_24V", customLabel = "24V Ctrl", x = 14f, y = 12f, numericParams = mapOf("voltage" to 24.0))
        val br = PlacedComponent("br1", "bridge_rectifier_ic", "DRV_BRIDGE", customLabel = "Rectifier Stage", x = 26f, y = 8f, numericParams = mapOf("vf" to 0.7, "ron" to 0.1))
        val cBus = PlacedComponent("c1", "polarized_capacitor", "DC_LINK", customLabel = "47µF 400V", x = 31f, y = 10f, rotationDeg = 90f, numericParams = mapOf("capacitance" to 47e-6, "voltageRating" to 400.0, "esr" to 0.1))

        val cr1 = PlacedComponent("cr1", "current_regulator", "DRV_CH1", customLabel = "700mA CC", x = 36f, y = 4f, numericParams = mapOf("current" to 0.7))
        val cr2 = PlacedComponent("cr2", "current_regulator", "DRV_CH2", customLabel = "700mA CC", x = 36f, y = 9f, numericParams = mapOf("current" to 0.7))
        val r1 = PlacedComponent("r1", "resistor", "BALLAST_1", customLabel = "22Ω", x = 41f, y = 4f, numericParams = mapOf("resistance" to 22.0, "powerRating" to 50.0))
        val r2 = PlacedComponent("r2", "resistor", "BALLAST_2", customLabel = "22Ω", x = 41f, y = 9f, numericParams = mapOf("resistance" to 22.0, "powerRating" to 50.0))
        val led1 = PlacedComponent("led1", "led", "BAY_ROW_A", customLabel = "High-Bay A", x = 46f, y = 4f, numericParams = mapOf("vf" to 3.2, "maxCurrent" to 1.0), stringParams = mapOf("color" to "White"))
        val led2 = PlacedComponent("led2", "led", "BAY_ROW_B", customLabel = "High-Bay B", x = 46f, y = 9f, numericParams = mapOf("vf" to 3.2, "maxCurrent" to 1.0), stringParams = mapOf("color" to "White"))

        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_DC_BUS", customLabel = "Driver DC V", x = 35f, y = 14f, rotationDeg = 90f)
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_LED", x = 43f, y = 14f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_MAINS", x = 14f, y = 18f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_DC", x = 49f, y = 18f)

        return CircuitProject(
            id = "tpl_led_bay_lighting_panel",
            name = "Commercial LED High-Bay & Constant-Current Driver Panel",
            description = "Commercial high-bay LED lighting circuit: 230V AC incomer -> C16 MCB -> Wattmeter -> Daylight Contactor -> Bridge Rectifier & DC link -> Dual 700mA Constant-Current Drivers -> High-Bay LED strings.",
            folder = "AC Distribution Boards",
            isTemplate = true,
            components = listOf(ac, cb, wm, km, vCtrl, br, cBus, cr1, cr2, r1, r2, led1, led2, vm, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "cb1", "p1"),
                WireSegment("w2", "cb1", "p2", "wm1", "in"),
                WireSegment("w3", "wm1", "ref", "ac1", "neg", waypoints = listOf(GridPoint(11f, 6f), GridPoint(11f, 15f), GridPoint(3f, 15f))),
                WireSegment("w4", "wm1", "out", "km1", "no", waypoints = listOf(GridPoint(21f, 4f))),
                WireSegment("w5", "vctrl", "pos", "km1", "c1", waypoints = listOf(GridPoint(14f, 7f))),
                WireSegment("w6", "vctrl", "neg", "gnd1", "gnd"),
                WireSegment("w7", "km1", "c2", "gnd1", "gnd", waypoints = listOf(GridPoint(17f, 16f), GridPoint(14f, 16f))),
                WireSegment("w8", "km1", "com", "br1", "ac1", waypoints = listOf(GridPoint(22f, 9f), GridPoint(22f, 7f))),
                WireSegment("w9", "ac1", "neg", "br1", "ac2", waypoints = listOf(GridPoint(3f, 15f), GridPoint(24f, 15f))),
                WireSegment("w10", "gnd1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(14f, 17f), GridPoint(49f, 17f))),
                WireSegment("w11", "br1", "pos", "c1", "pos", waypoints = listOf(GridPoint(31f, 7f))),
                WireSegment("w12", "br1", "neg", "gnd2", "gnd", waypoints = listOf(GridPoint(28f, 17f))),
                WireSegment("w13", "c1", "neg", "gnd2", "gnd", waypoints = listOf(GridPoint(31f, 17f))),
                WireSegment("w14", "c1", "pos", "cr1", "in", waypoints = listOf(GridPoint(32f, 8f), GridPoint(32f, 4f))),
                WireSegment("w15", "c1", "pos", "cr2", "in", waypoints = listOf(GridPoint(32f, 8f), GridPoint(32f, 9f))),
                WireSegment("w16", "cr1", "out", "r1", "p1"),
                WireSegment("w17", "cr2", "out", "r2", "p1"),
                WireSegment("w18", "r1", "p2", "led1", "anode"),
                WireSegment("w19", "r2", "p2", "led2", "anode"),
                WireSegment("w20", "led1", "cathode", "gnd2", "gnd", waypoints = listOf(GridPoint(49f, 4f))),
                WireSegment("w21", "led2", "cathode", "gnd2", "gnd", waypoints = listOf(GridPoint(49f, 9f))),
                WireSegment("w22", "c1", "pos", "vm1", "p1", waypoints = listOf(GridPoint(32f, 8f), GridPoint(32f, 12f))),
                WireSegment("w23", "vm1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(35f, 17f))),
                WireSegment("w24", "km1", "com", "osc1", "ch1", waypoints = listOf(GridPoint(22f, 9f), GridPoint(22f, 19f), GridPoint(39f, 19f), GridPoint(39f, 13f))),
                WireSegment("w25", "c1", "pos", "osc1", "ch2", waypoints = listOf(GridPoint(32f, 8f), GridPoint(32f, 11f), GridPoint(38f, 11f), GridPoint(38f, 15f))),
                WireSegment("w26", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(43f, 17f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_led1", "C16 LIGHTING MCB -> WATTMETER -> CONTACTOR", 3f, 1.8f),
                CircuitAnnotation("ann_led2", "700mA CONSTANT-CURRENT DRIVERS -> HIGH-BAY ARRAYS", 28f, 1.5f)
            )
        )
    }

    fun mpptBuckChargeControllerPanel(): CircuitProject {
        val pv = PlacedComponent(
            "pv1", "pv_array", "PV_3S2P",
            customLabel = "PV 3s2p 950W/m²",
            x = 4f, y = 8f,
            numericParams = mapOf("seriesCount" to 3.0, "parallelStrings" to 2.0, "irradiance" to 950.0)
        )
        val fuse = PlacedComponent(
            "f1", "fuse", "F_GPV_32A",
            customLabel = "32A gPV Fuse",
            x = 9f, y = 6f,
            numericParams = mapOf("ratedCurrent" to 32.0)
        )
        val iso = PlacedComponent(
            "iso1", "isolator", "DC_ISO",
            customLabel = "63A DC Iso",
            x = 15f, y = 6f,
            numericParams = mapOf("closed" to 1.0)
        )
        val vmPv = PlacedComponent(
            "vm1", "voltmeter_digital", "V_PV_IN",
            customLabel = "V_PV",
            x = 18f, y = 11f,
            rotationDeg = 90f
        )
        val aPv = PlacedComponent("a1", "ammeter_dc", "I_PV", customLabel = "I_PV", x = 21f, y = 6f)
        val mppt = PlacedComponent(
            "mppt1", "mppt_controller", "MPPT_48V",
            customLabel = "MPPT Buck 48V",
            x = 28f, y = 7f,
            numericParams = mapOf("vOutTarget" to 50.0, "efficiency" to 98.0)
        )
        val aBat = PlacedComponent("a2", "ammeter_dc", "I_CHG", customLabel = "I_CHG", x = 34f, y = 6f)
        val bat = PlacedComponent(
            "bat1", "lead_acid_battery", "BAT_48V",
            customLabel = "48V 200Ah Bank",
            x = 40f, y = 8f,
            numericParams = mapOf("nominalV" to 48.0, "capacityAh" to 200.0, "internalR" to 0.15, "socPercent" to 85.0)
        )
        val load = PlacedComponent(
            "r1", "resistor", "DC_LOAD",
            customLabel = "24Ω 250W Load",
            x = 46f, y = 8f,
            rotationDeg = 90f,
            numericParams = mapOf("resistance" to 24.0, "powerRating" to 250.0)
        )
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_MPPT", customLabel = "PV/Bat Scope", x = 52f, y = 10f)
        val gnd = PlacedComponent("gnd1", "ground", "DC_NEG_GND", x = 28f, y = 17f)

        return CircuitProject(
            id = "tpl_mppt_po_buck_charger",
            name = "MPPT Buck Charge Controller -> 48V Battery Bank",
            description = "Off-grid/hybrid PV MPPT buck charger: 3s2p solar array with 32A gPV fuse, DC isolator, PV voltmeter & ammeter, P&O MPPT buck controller, charge ammeter, 48V 200Ah battery bank, DC load, and 2-channel scope.",
            folder = "Solar & Hybrid Systems",
            isTemplate = true,
            components = listOf(pv, fuse, iso, vmPv, aPv, mppt, aBat, bat, load, osc, gnd),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1", waypoints = listOf(GridPoint(4f, 6f))),
                WireSegment("w2", "f1", "p2", "iso1", "p1"),
                WireSegment("w3", "iso1", "p2", "a1", "p1"),
                WireSegment("w4", "a1", "p1", "vm1", "p1", waypoints = listOf(GridPoint(18f, 6f))),
                WireSegment("w5", "a1", "p2", "mppt1", "pv_p"),
                WireSegment("w6", "mppt1", "bat_p", "a2", "p1"),
                WireSegment("w7", "a2", "p2", "bat1", "pos", waypoints = listOf(GridPoint(40f, 6f))),
                WireSegment("w8", "bat1", "pos", "r1", "p1", waypoints = listOf(GridPoint(46f, 6f))),
                WireSegment("w9", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(4f, 16f))),
                WireSegment("w10", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(18f, 16f))),
                WireSegment("w11", "mppt1", "gnd", "gnd1", "gnd"),
                WireSegment("w12", "bat1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(40f, 16f))),
                WireSegment("w13", "r1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(46f, 16f))),
                WireSegment("w14", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(52f, 16f))),
                WireSegment("w15", "mppt1", "pv_p", "osc1", "ch1", waypoints = listOf(GridPoint(25f, 6f), GridPoint(25f, 2f), GridPoint(50f, 2f))),
                WireSegment("w16", "r1", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(49f, 6f), GridPoint(49f, 11f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_mppt1", "3s2p PV ARRAY -> gPV FUSE -> DC ISOLATOR", 3f, 3.6f),
                CircuitAnnotation("ann_mppt2", "MPPT BUCK STAGE -> 48V BATTERY & DC LOAD", 26f, 3.6f)
            )
        )
    }
}
