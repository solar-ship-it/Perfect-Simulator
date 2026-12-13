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
        solar4StringDcCombinerBox(),
        utility1500vDcCombinerDiagram()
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
}
