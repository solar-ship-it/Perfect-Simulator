package com.example.domain.registry

import com.example.domain.model.*

internal object PanelsAndBatteryTemplates {

    fun all(): List<CircuitProject> = listOf(
        htSwitchgearPanel11Kv(),
        ht3PhaseRmuVcbPanel11Kv(),
        ltMainSwitchboard400V(),
        ltDualIncomerAtsMccPanel(),
        dieselGenAtsOnlineUpsCriticalPanel(),
        lvSwitchgear3PhBusCoupler(),
        breakerTccSelectivityPanel(),
        pfiApfcCapacitorPanel1Ph(),
        pfi3PhaseCapacitorBank100Kvar(),
        batterySeries48VConnection(),
        batteryParallel12VConnection(),
        batterySeriesParallel2S2PBank(),
        evChargerDlmPanel(),
        solarPumpVfdMpptPanel(),
        lfpBmsBatteryPackPanel(),
        bdNetMeteringSolarPanel(),
        hybridSolarLfpBackupPanel()
    )

    // ── HT Panels (11kV Medium Voltage Switchgear) ──────────────────────────

    fun htSwitchgearPanel11Kv(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "INCOMER_11KV", customLabel = "11kV 50Hz", x = 3f, y = 8f, numericParams = mapOf("amplitude" to 15556.0, "frequency" to 50.0))
        val la = PlacedComponent("la1", "lightning_arrester", "LA_11KV", customLabel = "11kV ZnO LA", x = 7f, y = 13f, rotationDeg = 90f, numericParams = mapOf("clampV" to 15000.0))
        val ear = PlacedComponent("ear1", "earthing_sys", "EAR_HT", x = 7f, y = 18f, numericParams = mapOf("earthR" to 0.5))
        val iso = PlacedComponent("iso1", "isolator", "ISO_11KV", customLabel = "11kV Isolator", x = 9f, y = 6f, numericParams = mapOf("closed" to 1.0))
        val vcb1 = PlacedComponent("vcb1", "vcb", "VCB_INC", customLabel = "1250A VCB", x = 15f, y = 6f, numericParams = mapOf("ratedCurrent" to 1250.0, "closed" to 1.0))
        val pt = PlacedComponent("pt1", "pt_sensor", "PT_11KV", customLabel = "11kV/110V PT", x = 16f, y = 12f, numericParams = mapOf("primaryV" to 11000.0, "secondaryV" to 110.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_110V_PT", customLabel = "110V Meter", x = 22f, y = 11f)
        val ct = PlacedComponent("ct1", "ct_sensor", "CT_300_5", customLabel = "CT 300:5A", x = 21f, y = 6f, numericParams = mapOf("ratio" to 60.0))
        val oc51 = PlacedComponent("oc1", "overcurrent_relay", "REL_50_51", customLabel = "ANSI 50/51", x = 26f, y = 2f, numericParams = mapOf("pickupA" to 300.0, "closed" to 1.0))
        val ef51n = PlacedComponent("ef1", "earth_fault_relay", "REL_51N", customLabel = "ANSI 51N E/F", x = 26f, y = 15f, numericParams = mapOf("pickupA" to 10.0, "closed" to 1.0))
        val bus = PlacedComponent("bus1", "busbar", "HT_BUS_11KV", customLabel = "11kV Cu Bus", x = 27f, y = 7f, numericParams = mapOf("ampacity" to 1600.0))
        val vcb2 = PlacedComponent("vcb2", "vcb", "VCB_TX1", customLabel = "630A Bay 1", x = 34f, y = 4f, numericParams = mapOf("ratedCurrent" to 630.0, "closed" to 1.0))
        val vcb3 = PlacedComponent("vcb3", "vcb", "VCB_TX2", customLabel = "630A Bay 2", x = 34f, y = 10f, numericParams = mapOf("ratedCurrent" to 630.0, "closed" to 1.0))
        val rl1 = PlacedComponent("rl1", "resistor", "XFMR_BAY1", customLabel = "Bay 1 200Ω", x = 40f, y = 4f, numericParams = mapOf("resistance" to 200.0, "powerRating" to 1000000.0))
        val rl2 = PlacedComponent("rl2", "resistor", "XFMR_BAY2", customLabel = "Bay 2 250Ω", x = 40f, y = 10f, numericParams = mapOf("resistance" to 250.0, "powerRating" to 1000000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_HT", x = 34f, y = 16f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_HT", x = 14f, y = 18f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_OUT", x = 44f, y = 14f)

        return CircuitProject(
            id = "tpl_ht_panel_11kv",
            name = "11kV HT Switchgear Panel (VCB, PT/CT, 50/51 & 51N)",
            description = "11kV High-Tension (HT) Vacuum Circuit Breaker panel featuring ZnO Lightning Arrester, HT Isolator, 1250A VCB Incomer, 11kV/110V PT metering, CT 300:5A feeding ANSI 50/51 Overcurrent & 51N Earth-Fault relays, 11kV Copper Busbar, and two outgoing VCB feeder bays.",
            folder = "HT & LT Panels",
            isTemplate = true,
            components = listOf(ac, la, ear, iso, vcb1, pt, vm, ct, oc51, ef51n, bus, vcb2, vcb3, rl1, rl2, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "iso1", "p1"),
                WireSegment("w2", "iso1", "p1", "la1", "p1"),
                WireSegment("w3", "la1", "p2", "ear1", "gnd"),
                WireSegment("w4", "iso1", "p2", "vcb1", "p1"),
                WireSegment("w5", "vcb1", "p2", "pt1", "p1", waypoints = listOf(GridPoint(17f, 9f), GridPoint(14f, 9f))),
                WireSegment("w6", "pt1", "s1", "vm1", "p1"),
                WireSegment("w7", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(24f, 12f), GridPoint(22.5f, 12f), GridPoint(22.5f, 17f))),
                WireSegment("w8", "pt1", "p2", "gnd1", "gnd"),
                WireSegment("w9", "pt1", "s2", "gnd1", "gnd", waypoints = listOf(GridPoint(18f, 17f))),
                WireSegment("w10", "vcb1", "p2", "ct1", "p1", waypoints = listOf(GridPoint(17f, 5f))),
                WireSegment("w11", "ct1", "p2", "bus1", "b1", waypoints = listOf(GridPoint(19f, 9f), GridPoint(24.5f, 9f), GridPoint(24.5f, 7f))),
                WireSegment("w12", "ct1", "s1", "oc1", "p1", waypoints = listOf(GridPoint(23f, 2f))),
                WireSegment("w13", "oc1", "p2", "ef1", "p1", waypoints = listOf(GridPoint(30f, 2f), GridPoint(30f, 13.5f), GridPoint(24f, 13.5f))),
                WireSegment("w14", "ct1", "s2", "ef1", "p2", waypoints = listOf(GridPoint(23f, 10f), GridPoint(29.5f, 10f), GridPoint(29.5f, 15f))),
                WireSegment("w15", "ef1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(28f, 17f))),
                WireSegment("w16", "bus1", "b3", "vcb2", "p1", waypoints = listOf(GridPoint(30.5f, 7f), GridPoint(30.5f, 4f))),
                WireSegment("w17", "bus1", "b3", "vcb3", "p1", waypoints = listOf(GridPoint(30.5f, 7f), GridPoint(30.5f, 10f))),
                WireSegment("w18", "bus1", "b2", "osc1", "ch1", waypoints = listOf(GridPoint(27f, 12f), GridPoint(31f, 12f), GridPoint(31f, 15f))),
                WireSegment("w19", "vcb2", "p2", "rl1", "p1"),
                WireSegment("w20", "vcb3", "p2", "rl2", "p1"),
                WireSegment("w21", "vcb3", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(36f, 17f))),
                WireSegment("w22", "rl1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(44f, 4f))),
                WireSegment("w23", "rl2", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(44f, 10f))),
                WireSegment("w24", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(44f, 18f))),
                WireSegment("w25", "ac1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 19f), GridPoint(14f, 19f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_ht1", "11kV HT INCOMER: LA -> ISO -> VCB -> CT/PT -> 50/51 & 51N", 3f, 1f),
                CircuitAnnotation("ann_ht2", "11kV BUSBAR & OUTGOING VCB FEEDERS", 26f, 1.5f)
            )
        )
    }

    fun ht3PhaseRmuVcbPanel11Kv(): CircuitProject {
        val v3p = PlacedComponent("v3p", "three_phase_source", "GRID_11KV", customLabel = "11kV 3φ 50Hz", x = 3f, y = 8f, numericParams = mapOf("lineVoltageRms" to 11000.0, "frequency" to 50.0))
        val swg1 = PlacedComponent("swg1", "switchgear", "RMU_L1", customLabel = "RMU L1", x = 10f, y = 4f, numericParams = mapOf("ratedV" to 11000.0, "closed" to 1.0))
        val swg2 = PlacedComponent("swg2", "switchgear", "RMU_L2", customLabel = "RMU L2", x = 10f, y = 8f, numericParams = mapOf("ratedV" to 11000.0, "closed" to 1.0))
        val swg3 = PlacedComponent("swg3", "switchgear", "RMU_L3", customLabel = "RMU L3", x = 10f, y = 12f, numericParams = mapOf("ratedV" to 11000.0, "closed" to 1.0))
        val vcb1 = PlacedComponent("vcb1", "vcb", "HT_VCB_A", customLabel = "VCB L1", x = 16f, y = 4f, numericParams = mapOf("ratedCurrent" to 630.0, "closed" to 1.0))
        val vcb2 = PlacedComponent("vcb2", "vcb", "HT_VCB_B", customLabel = "VCB L2", x = 16f, y = 8f, numericParams = mapOf("ratedCurrent" to 630.0, "closed" to 1.0))
        val vcb3 = PlacedComponent("vcb3", "vcb", "HT_VCB_C", customLabel = "VCB L3", x = 16f, y = 12f, numericParams = mapOf("ratedCurrent" to 630.0, "closed" to 1.0))
        val pt = PlacedComponent("pt1", "pt_sensor", "PT_11KV", customLabel = "11kV/110V PT", x = 16f, y = 17f, numericParams = mapOf("primaryV" to 11000.0, "secondaryV" to 110.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_HT_110V", customLabel = "HT Bus PT V", x = 23f, y = 16f)
        val tx = PlacedComponent("tx3p", "xfmr_3ph", "TX_11KV_400V", customLabel = "11kV/400V Dyn11", x = 23f, y = 8f, numericParams = mapOf("primaryV" to 11000.0, "secondaryV" to 400.0, "zPercent" to 5.0))
        val acb1 = PlacedComponent("acb1", "acb", "LV_ACB_A", customLabel = "1600A L1", x = 30f, y = 4f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val acb2 = PlacedComponent("acb2", "acb", "LV_ACB_B", customLabel = "1600A L2", x = 30f, y = 8f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val acb3 = PlacedComponent("acb3", "acb", "LV_ACB_C", customLabel = "1600A L3", x = 30f, y = 12f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val mot = PlacedComponent("m3", "motor_3ph_ind", "PLANT_M3", customLabel = "30kW 3φ Load", x = 37f, y = 8f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 30000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_HT_3PH", x = 37f, y = 15f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_HT", x = 1f, y = 13f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_PT", x = 25f, y = 20f)

        return CircuitProject(
            id = "tpl_ht_panel_3ph_rmu",
            name = "11kV 3-Phase HT RMU & VCB Incomer Panel (11kV / 400V)",
            description = "Three-phase 11kV HT Ring Main Unit (RMU) and Vacuum Circuit Breaker (VCB) lineup with 11kV/110V PT instrumentation, stepping down via Dyn11 transformer to 400V LV ACB incomer and 3-phase plant load.",
            folder = "HT & LT Panels",
            isTemplate = true,
            components = listOf(v3p, swg1, swg2, swg3, vcb1, vcb2, vcb3, pt, vm, tx, acb1, acb2, acb3, mot, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "swg1", "p1", waypoints = listOf(GridPoint(6f, 7f), GridPoint(6f, 4f))),
                WireSegment("w3", "v3p", "l2", "swg2", "p1"),
                WireSegment("w4", "v3p", "l3", "swg3", "p1", waypoints = listOf(GridPoint(6f, 9f), GridPoint(6f, 12f))),
                WireSegment("w5", "swg1", "p2", "vcb1", "p1"),
                WireSegment("w6", "swg2", "p2", "vcb2", "p1"),
                WireSegment("w7", "swg3", "p2", "vcb3", "p1"),
                WireSegment("w8", "vcb1", "p2", "tx3p", "p1", waypoints = listOf(GridPoint(19.5f, 4f), GridPoint(19.5f, 7f))),
                WireSegment("w9", "vcb2", "p2", "tx3p", "p2"),
                WireSegment("w10", "vcb3", "p2", "tx3p", "p3", waypoints = listOf(GridPoint(19.5f, 12f), GridPoint(19.5f, 9f))),
                WireSegment("w11", "vcb1", "p2", "pt1", "p1", waypoints = listOf(GridPoint(19f, 4f), GridPoint(19f, 14f), GridPoint(14f, 14f))),
                WireSegment("w12", "pt1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(14f, 19f))),
                WireSegment("w13", "pt1", "s1", "vm1", "p1"),
                WireSegment("w14", "pt1", "s2", "gnd2", "gnd", waypoints = listOf(GridPoint(18f, 19f))),
                WireSegment("w15", "vm1", "p2", "gnd2", "gnd"),
                WireSegment("w16", "tx3p", "s1", "acb1", "p1", waypoints = listOf(GridPoint(26.5f, 7f), GridPoint(26.5f, 4f))),
                WireSegment("w17", "tx3p", "s2", "acb2", "p1"),
                WireSegment("w18", "tx3p", "s3", "acb3", "p1", waypoints = listOf(GridPoint(26.5f, 9f), GridPoint(26.5f, 12f))),
                WireSegment("w19", "acb1", "p2", "m3", "l1", waypoints = listOf(GridPoint(33.5f, 4f), GridPoint(33.5f, 7f))),
                WireSegment("w20", "acb2", "p2", "m3", "l2"),
                WireSegment("w21", "acb3", "p2", "m3", "l3", waypoints = listOf(GridPoint(33.5f, 12f), GridPoint(33.5f, 9f))),
                WireSegment("w22", "acb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(33f, 4f), GridPoint(33f, 14f))),
                WireSegment("w23", "acb2", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(32.5f, 8f), GridPoint(32.5f, 15f))),
                WireSegment("w24", "acb3", "p2", "osc1", "ch3", waypoints = listOf(GridPoint(32f, 12f), GridPoint(32f, 16f))),
                WireSegment("w25", "vm1", "p1", "osc1", "ch4", waypoints = listOf(GridPoint(21f, 18f), GridPoint(39f, 18f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_rmu1", "11kV 3-PHASE HT RMU & VCB BAYS", 4f, 1.5f),
                CircuitAnnotation("ann_rmu2", "11kV/400V Dyn11 & LV ACB INCOMER", 22f, 1.5f)
            )
        )
    }

    // ── LT Panels (400V Low Tension Switchboard & MCC) ──────────────────────

    fun ltMainSwitchboard400V(): CircuitProject {
        val v3p = PlacedComponent("v3p", "three_phase_source", "XFMR_400V", customLabel = "400V 3φ 50Hz", x = 3f, y = 10f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))
        val acb1 = PlacedComponent("acb1", "acb", "ACB_1600_A", customLabel = "1600A L1", x = 10f, y = 6f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val acb2 = PlacedComponent("acb2", "acb", "ACB_1600_B", customLabel = "1600A L2", x = 10f, y = 10f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val acb3 = PlacedComponent("acb3", "acb", "ACB_1600_C", customLabel = "1600A L3", x = 10f, y = 14f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val ct1 = PlacedComponent("ct1", "ct_sensor", "CT_1600_5", customLabel = "CT 1600:5A", x = 16f, y = 6f, numericParams = mapOf("ratio" to 320.0))
        val oc = PlacedComponent("oc1", "overcurrent_relay", "LSIG_51", customLabel = "LSIG Trip", x = 16f, y = 2f, numericParams = mapOf("pickupA" to 1600.0, "closed" to 1.0))
        val busA = PlacedComponent("busA", "busbar", "LT_BUS_L1", customLabel = "L1 Bus", x = 22f, y = 6f, numericParams = mapOf("ampacity" to 1600.0))
        val busB = PlacedComponent("busB", "busbar", "LT_BUS_L2", customLabel = "L2 Bus", x = 22f, y = 10f, numericParams = mapOf("ampacity" to 1600.0))
        val busC = PlacedComponent("busC", "busbar", "LT_BUS_L3", customLabel = "L3 Bus", x = 22f, y = 14f, numericParams = mapOf("ampacity" to 1600.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_LT_L1", customLabel = "L1-N Voltmeter", x = 22f, y = 2f)
        val spd = PlacedComponent("spd1", "spd", "LT_SPD_T2", customLabel = "400V SPD", x = 22f, y = 18f, rotationDeg = 90f, numericParams = mapOf("clampV" to 500.0))
        val cb1 = PlacedComponent("cb1", "mccb", "MCCB_400_A", customLabel = "400A Fdr L1", x = 29f, y = 6f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val cb2 = PlacedComponent("cb2", "mccb", "MCCB_400_B", customLabel = "400A Fdr L2", x = 29f, y = 10f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val cb3 = PlacedComponent("cb3", "mccb", "MCCB_400_C", customLabel = "400A Fdr L3", x = 29f, y = 14f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val mot = PlacedComponent("m3", "motor_3ph_ind", "CHILLER_45KW", customLabel = "45kW Chiller", x = 37f, y = 8f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 45000.0))
        val rl1 = PlacedComponent("rl1", "resistor", "LT_FDR_A", customLabel = "L1 Load 8Ω", x = 37f, y = 13f, numericParams = mapOf("resistance" to 8.0, "powerRating" to 25000.0))
        val rl2 = PlacedComponent("rl2", "resistor", "LT_FDR_B", customLabel = "L2 Load 8Ω", x = 37f, y = 16f, numericParams = mapOf("resistance" to 8.0, "powerRating" to 25000.0))
        val rl3 = PlacedComponent("rl3", "resistor", "LT_FDR_C", customLabel = "L3 Load 8Ω", x = 37f, y = 19f, numericParams = mapOf("resistance" to 8.0, "powerRating" to 25000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_LT_PCC", x = 44f, y = 9f)
        val ear = PlacedComponent("ear1", "earthing_sys", "PE_LT_BAR", x = 22f, y = 23f, numericParams = mapOf("earthR" to 0.5))
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_LT_N", x = 1f, y = 15f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_CT", x = 16f, y = 18f)

        return CircuitProject(
            id = "tpl_lt_panel_400v",
            name = "400V 3-Phase LT Main Switchboard (PCC / 1600A ACB)",
            description = "Industrial 400V Low-Tension (LT) Main Switchboard / PCC panel: 1600A 3-pole ACB incomer, CT + LSIG overcurrent trip relay, 1600A L1/L2/L3 copper busbars, Type-2 SPD, outgoing 400A MCCB feeders, and 45kW 3-phase motor.",
            folder = "HT & LT Panels",
            isTemplate = true,
            components = listOf(v3p, acb1, acb2, acb3, ct1, oc, busA, busB, busC, vm, spd, cb1, cb2, cb3, mot, rl1, rl2, rl3, osc, ear, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "acb1", "p1", waypoints = listOf(GridPoint(6.5f, 9f), GridPoint(6.5f, 6f))),
                WireSegment("w3", "v3p", "l2", "acb2", "p1"),
                WireSegment("w4", "v3p", "l3", "acb3", "p1", waypoints = listOf(GridPoint(6.5f, 11f), GridPoint(6.5f, 14f))),
                WireSegment("w5", "acb1", "p2", "ct1", "p1", waypoints = listOf(GridPoint(12.5f, 6f), GridPoint(12.5f, 5f))),
                WireSegment("w6", "ct1", "p2", "busA", "b1", waypoints = listOf(GridPoint(14f, 8.8f), GridPoint(19f, 8.8f), GridPoint(19f, 6f))),
                WireSegment("w7", "ct1", "s1", "oc1", "p1", waypoints = listOf(GridPoint(18f, 4f), GridPoint(14f, 4f), GridPoint(14f, 2f))),
                WireSegment("w8", "oc1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(18.5f, 2f), GridPoint(18.5f, 17f))),
                WireSegment("w9", "ct1", "s2", "gnd2", "gnd", waypoints = listOf(GridPoint(18f, 8f), GridPoint(18f, 17f))),
                WireSegment("w10", "acb2", "p2", "busB", "b1"),
                WireSegment("w11", "acb3", "p2", "busC", "b1"),
                WireSegment("w12", "busA", "b2", "vm1", "p1", waypoints = listOf(GridPoint(22f, 4f), GridPoint(20f, 4f))),
                WireSegment("w13", "vm1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(25f, 2f), GridPoint(25f, 17f))),
                WireSegment("w14", "busB", "b2", "osc1", "ch2", waypoints = listOf(GridPoint(22f, 11.5f), GridPoint(39.5f, 11.5f), GridPoint(39.5f, 9f))),
                WireSegment("w15", "busC", "b2", "spd1", "p1"),
                WireSegment("w16", "spd1", "p2", "ear1", "gnd"),
                WireSegment("w17", "busA", "b3", "cb1", "p1"),
                WireSegment("w18", "busB", "b3", "cb2", "p1"),
                WireSegment("w19", "busC", "b3", "cb3", "p1"),
                WireSegment("w20", "cb1", "p2", "m3", "l1", waypoints = listOf(GridPoint(31.5f, 6f), GridPoint(31.5f, 7f))),
                WireSegment("w21", "cb2", "p2", "m3", "l2", waypoints = listOf(GridPoint(32f, 10f), GridPoint(32f, 8f))),
                WireSegment("w22", "cb3", "p2", "m3", "l3", waypoints = listOf(GridPoint(32.5f, 14f), GridPoint(32.5f, 9f))),
                WireSegment("w23", "cb1", "p2", "rl1", "p1", waypoints = listOf(GridPoint(33f, 6f), GridPoint(33f, 13f))),
                WireSegment("w24", "cb2", "p2", "rl2", "p1", waypoints = listOf(GridPoint(33.5f, 10f), GridPoint(33.5f, 16f))),
                WireSegment("w25", "cb3", "p2", "rl3", "p1", waypoints = listOf(GridPoint(34f, 14f), GridPoint(34f, 19f))),
                WireSegment("w26", "rl1", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(40f, 13f), GridPoint(40f, 22f))),
                WireSegment("w27", "rl2", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(40f, 16f), GridPoint(40f, 22f))),
                WireSegment("w28", "rl3", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(40f, 19f), GridPoint(40f, 22f))),
                WireSegment("w29", "cb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(31.5f, 6f), GridPoint(31.5f, 4f), GridPoint(40.5f, 4f), GridPoint(40.5f, 8f))),
                WireSegment("w30", "cb3", "p2", "osc1", "ch3", waypoints = listOf(GridPoint(31.5f, 14f), GridPoint(31.5f, 21f), GridPoint(40.5f, 21f), GridPoint(40.5f, 10f))),
                WireSegment("w31", "ear1", "gnd", "osc1", "ch4", waypoints = listOf(GridPoint(46f, 22f), GridPoint(46f, 9f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_lt1", "LT MAIN INCOMER: 1600A ACB + LSIG + 1600A BUSBAR", 4f, 0.8f),
                CircuitAnnotation("ann_lt2", "OUTGOING 400A MCCB FEEDERS & PLANT LOAD", 28f, 2f)
            )
        )
    }

    fun ltDualIncomerAtsMccPanel(): CircuitProject {
        val grid = PlacedComponent("grid1", "grid_connection", "GRID_400V", customLabel = "Utility 400V", x = 3f, y = 5f, numericParams = mapOf("voltageRms" to 400.0, "frequency" to 50.0, "gridR" to 0.05))
        val acb1 = PlacedComponent("acb1", "acb", "ACB_MAINS", customLabel = "1250A Grid CB", x = 8f, y = 3f, numericParams = mapOf("ratedCurrent" to 1250.0, "closed" to 1.0))
        val dg = PlacedComponent("dg1", "diesel_generator", "GEN_500KVA", customLabel = "500kVA Genset", x = 3f, y = 13f, numericParams = mapOf("ratedKva" to 500.0, "voltage" to 400.0, "frequency" to 50.0, "enabled" to 1.0))
        val acb2 = PlacedComponent("acb2", "acb", "ACB_GEN", customLabel = "1000A Gen CB", x = 8f, y = 13f, numericParams = mapOf("ratedCurrent" to 1000.0, "closed" to 1.0))
        val ats = PlacedComponent("ats1", "ats_changeover", "ATS_1250A", customLabel = "ATS 0=Grid/1=Gen", x = 14f, y = 8f, numericParams = mapOf("sourceSelect" to 0.0))
        val bus = PlacedComponent("bus1", "busbar", "MCC_BUS_400V", customLabel = "MCC Busbar", x = 20f, y = 8f, numericParams = mapOf("ampacity" to 1250.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_MCC_BUS", customLabel = "MCC Bus V", x = 20f, y = 3f)
        val cb1 = PlacedComponent("cb1", "mccb", "MCCB_PUMP", customLabel = "100A Pump CB", x = 27f, y = 4f, numericParams = mapOf("ratedCurrent" to 100.0, "closed" to 1.0))
        val dol = PlacedComponent("dol1", "motor_starter_dol", "DOL_PUMP", customLabel = "DOL Starter", x = 32f, y = 4f, numericParams = mapOf("ratedCurrent" to 32.0, "closed" to 1.0))
        val m1 = PlacedComponent("m1", "motor_1ph_ind", "PUMP_7_5KW", customLabel = "7.5kW Pump", x = 37f, y = 4f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 7500.0, "ra" to 3.0))
        val cb2 = PlacedComponent("cb2", "mccb", "MCCB_FAN", customLabel = "63A Blower CB", x = 27f, y = 9f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))
        val yd = PlacedComponent("yd1", "star_delta_starter", "YD_BLOWER", customLabel = "Y-Δ Starter", x = 32f, y = 9f, numericParams = mapOf("closed" to 1.0))
        val m2 = PlacedComponent("m2", "motor_1ph_ind", "BLOWER_5_5KW", customLabel = "5.5kW Fan", x = 37f, y = 9f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 5500.0, "ra" to 4.0))
        val cb3 = PlacedComponent("cb3", "mccb", "MCCB_AUX", customLabel = "160A Aux CB", x = 27f, y = 14f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))
        val rl3 = PlacedComponent("rl3", "resistor", "MCC_AUX_LD", customLabel = "Aux Load 12Ω", x = 34f, y = 14f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 20000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_MCC", x = 32f, y = 18f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_SUP", x = 3f, y = 17f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_LOAD", x = 42f, y = 11f)

        return CircuitProject(
            id = "tpl_lt_panel_ats_mcc",
            name = "400V LT Dual-Incomer ATS & MCC Feeder Panel",
            description = "LT Motor Control Center (MCC) & Auto-Transfer Switch (ATS) panel: Utility Grid + Standby 500kVA Diesel Generator via dual ACBs into interlocked ATS changeover, feeding MCC busbar and DOL / Star-Delta motor starters.",
            folder = "HT & LT Panels",
            isTemplate = true,
            components = listOf(grid, acb1, dg, acb2, ats, bus, vm, cb1, dol, m1, cb2, yd, m2, cb3, rl3, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "grid1", "pos", "acb1", "p1"),
                WireSegment("w2", "acb1", "p2", "ats1", "n1", waypoints = listOf(GridPoint(11f, 3f), GridPoint(11f, 7f))),
                WireSegment("w3", "dg1", "out", "acb2", "p1"),
                WireSegment("w4", "acb2", "p2", "ats1", "n2", waypoints = listOf(GridPoint(11f, 13f), GridPoint(11f, 9f))),
                WireSegment("w5", "ats1", "com", "bus1", "b1"),
                WireSegment("w6", "bus1", "b2", "vm1", "p1", waypoints = listOf(GridPoint(20f, 5f), GridPoint(18f, 5f))),
                WireSegment("w7", "vm1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(23f, 3f), GridPoint(23f, 1.5f), GridPoint(42f, 1.5f))),
                WireSegment("w8", "bus1", "b3", "cb1", "p1", waypoints = listOf(GridPoint(23.5f, 8f), GridPoint(23.5f, 4f))),
                WireSegment("w9", "bus1", "b3", "cb2", "p1", waypoints = listOf(GridPoint(23.5f, 8f), GridPoint(23.5f, 9f))),
                WireSegment("w10", "bus1", "b3", "cb3", "p1", waypoints = listOf(GridPoint(23.5f, 8f), GridPoint(23.5f, 14f))),
                WireSegment("w11", "cb1", "p2", "dol1", "p1"),
                WireSegment("w12", "dol1", "p2", "m1", "p1"),
                WireSegment("w13", "cb2", "p2", "yd1", "p1"),
                WireSegment("w14", "yd1", "p2", "m2", "p1"),
                WireSegment("w15", "cb3", "p2", "rl3", "p1"),
                WireSegment("w16", "m1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(42f, 4f))),
                WireSegment("w17", "m2", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(42f, 9f))),
                WireSegment("w18", "rl3", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(42f, 14f))),
                WireSegment("w19", "bus1", "b3", "osc1", "ch1", waypoints = listOf(GridPoint(23.5f, 8f), GridPoint(23.5f, 17f))),
                WireSegment("w20", "cb2", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(24.5f, 9f), GridPoint(24.5f, 19f))),
                WireSegment("w21", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(42f, 20f))),
                WireSegment("w22", "grid1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1.5f, 7f), GridPoint(1.5f, 16f))),
                WireSegment("w23", "dg1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 13f), GridPoint(1f, 16f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_mcc1", "DUAL INCOMER ATS (GRID + GEN)", 3f, 0.8f),
                CircuitAnnotation("ann_mcc2", "LT MCC BUSBAR & MOTOR STARTER FEEDERS", 20f, 0.8f)
            )
        )
    }

    // ── PFI Panels (Power Factor Improvement / APFC Capacitor Banks) ────────

    fun pfiApfcCapacitorPanel1Ph(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "MAINS_230V", customLabel = "230V 50Hz", x = 3f, y = 6f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val cbMain = PlacedComponent("cb_main", "mccb", "MCCB_250A", customLabel = "250A Main", x = 8f, y = 5f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_ac", "I_LINE", customLabel = "Line Current", x = 13f, y = 5f)
        val pfm = PlacedComponent("pf1", "pf_meter", "APFC_PF", customLabel = "Power Factor", x = 18f, y = 5f)
        val bus = PlacedComponent("bus1", "busbar", "PFI_BUS", customLabel = "PFI Busbar", x = 23f, y = 5f, numericParams = mapOf("ampacity" to 400.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_PFI_BUS", customLabel = "Bus Voltage", x = 23f, y = 1.5f)
        val rLoad = PlacedComponent("rl1", "resistor", "PLANT_KW", customLabel = "Plant R 12Ω", x = 29f, y = 5f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 10000.0))
        val lLoad = PlacedComponent("ll1", "inductor", "PLANT_KVAR", customLabel = "Plant L 45mH", x = 34f, y = 5f, numericParams = mapOf("inductance" to 0.045, "dcr" to 0.1, "currentRating" to 50.0))

        // Step 1: Base Capacitor Stage (Fixed MCB + 7% Detuning Reactor + Film Cap)
        val cb1 = PlacedComponent("cb1", "mcb", "MCB_STEP1", customLabel = "Step 1 MCB", x = 15f, y = 10f, numericParams = mapOf("ratedCurrent" to 32.0, "closed" to 1.0))
        val l1 = PlacedComponent("l1", "inductor", "DETUNE_1", customLabel = "7% Reactor", x = 21f, y = 10f, numericParams = mapOf("inductance" to 0.002, "dcr" to 0.1, "currentRating" to 50.0))
        val c1 = PlacedComponent("c1", "capacitor", "CAP_STEP1", customLabel = "60µF 450V", x = 27f, y = 10f, numericParams = mapOf("capacitance" to 60e-6, "voltageRating" to 450.0, "esr" to 0.05))

        // Step 2: Contactor-Switched Capacitor Stage (-90 deg so coil is at bottom, no/com at top)
        val km2 = PlacedComponent("km2", "contactor", "KM_STEP2", customLabel = "Step 2 KM", x = 15f, y = 14f, rotationDeg = -90f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val l2 = PlacedComponent("l2", "inductor", "DETUNE_2", customLabel = "7% Reactor", x = 21f, y = 14f, numericParams = mapOf("inductance" to 0.002, "dcr" to 0.1, "currentRating" to 50.0))
        val c2 = PlacedComponent("c2", "capacitor", "CAP_STEP2", customLabel = "60µF 450V", x = 27f, y = 14f, numericParams = mapOf("capacitance" to 60e-6, "voltageRating" to 450.0, "esr" to 0.05))

        // Step 3: APFC Timer-Delayed Capacitor Stage
        val kt3 = PlacedComponent("kt3", "timer_relay", "KT_STEP3", customLabel = "APFC Stage 3", x = 15f, y = 20f, rotationDeg = -90f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 200.0, "delaySec" to 0.015), stringParams = mapOf("mode" to "On-Delay (TON)"))
        val l3 = PlacedComponent("l3", "inductor", "DETUNE_3", customLabel = "7% Reactor", x = 21f, y = 19f, numericParams = mapOf("inductance" to 0.002, "dcr" to 0.1, "currentRating" to 50.0))
        val c3 = PlacedComponent("c3", "capacitor", "CAP_STEP3", customLabel = "60µF 450V", x = 27f, y = 19f, numericParams = mapOf("capacitance" to 60e-6, "voltageRating" to 450.0, "esr" to 0.05))

        val vCtrl = PlacedComponent("vctrl", "dc_voltage", "APFC_24V", customLabel = "APFC 24VDC", x = 5f, y = 18f, numericParams = mapOf("voltage" to 24.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_PFI", x = 35f, y = 14f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_PWR", x = 33f, y = 22f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_CTRL", x = 8f, y = 24f)

        return CircuitProject(
            id = "tpl_pfi_panel_1ph_apfc",
            name = "APFC / PFI Capacitor Bank Panel (3-Step Detuned + Timer)",
            description = "Automatic Power Factor Improvement (APFC / PFI) panel compensating an inductive factory load: Power Factor meter, 3 detuned capacitor stages (Step 1 Base MCB, Step 2 Contactor, Step 3 Timer-Delayed APFC stage) with 7% detuning reactors.",
            folder = "PFI Panels",
            isTemplate = true,
            components = listOf(ac, cbMain, amm, pfm, bus, vm, rLoad, lLoad, cb1, l1, c1, km2, l2, c2, kt3, l3, c3, vCtrl, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "cb_main", "p1"),
                WireSegment("w2", "cb_main", "p2", "a1", "p1"),
                WireSegment("w3", "a1", "p2", "pf1", "p1"),
                WireSegment("w4", "pf1", "p2", "bus1", "b1"),
                WireSegment("w5", "bus1", "b2", "vm1", "p1", waypoints = listOf(GridPoint(23f, 3f), GridPoint(21f, 3f))),
                WireSegment("w6", "bus1", "b3", "rl1", "p1"),
                WireSegment("w7", "rl1", "p2", "ll1", "p1"),
                WireSegment("w8", "ll1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(37f, 5f), GridPoint(37f, 21f))),
                WireSegment("w9", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(25f, 1.5f), GridPoint(39f, 1.5f), GridPoint(39f, 21f))),
                // PFI Step 1..3 taps down x=12f
                WireSegment("w10", "bus1", "b3", "cb1", "p1", waypoints = listOf(GridPoint(25f, 7.5f), GridPoint(12f, 7.5f), GridPoint(12f, 10f))),
                WireSegment("w11", "cb1", "p1", "km2", "no", waypoints = listOf(GridPoint(12f, 10f), GridPoint(12f, 12f))),
                WireSegment("w12", "km2", "no", "kt3", "no", waypoints = listOf(GridPoint(12f, 12f), GridPoint(12f, 18f))),
                // Step outputs -> reactors -> capacitors -> ground
                WireSegment("w13", "cb1", "p2", "l1", "p1"),
                WireSegment("w14", "l1", "p2", "c1", "p1"),
                WireSegment("w15", "c1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(31f, 10f), GridPoint(31f, 21f))),
                WireSegment("w16", "km2", "com", "l2", "p1", waypoints = listOf(GridPoint(17.5f, 12f), GridPoint(17.5f, 14f))),
                WireSegment("w17", "l2", "p2", "c2", "p1"),
                WireSegment("w18", "c2", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(31f, 14f), GridPoint(31f, 21f))),
                WireSegment("w19", "kt3", "com", "l3", "p1", waypoints = listOf(GridPoint(17.5f, 18f), GridPoint(17.5f, 19f))),
                WireSegment("w20", "l3", "p2", "c3", "p1"),
                WireSegment("w21", "c3", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(31f, 19f), GridPoint(31f, 21f))),
                // 24VDC APFC Relay Control Circuit
                WireSegment("w22", "vctrl", "pos", "km2", "c1"),
                WireSegment("w23", "vctrl", "pos", "kt3", "c1", waypoints = listOf(GridPoint(8f, 16f), GridPoint(8f, 22f))),
                WireSegment("w24", "vctrl", "neg", "gnd2", "gnd", waypoints = listOf(GridPoint(5f, 23f))),
                WireSegment("w25", "km2", "c2", "gnd2", "gnd", waypoints = listOf(GridPoint(16f, 17f), GridPoint(10f, 17f), GridPoint(10f, 23f))),
                WireSegment("w26", "kt3", "c2", "gnd2", "gnd", waypoints = listOf(GridPoint(16f, 23f))),
                // Scope & AC return
                WireSegment("w27", "bus1", "b3", "osc1", "ch1", waypoints = listOf(GridPoint(25f, 7.5f), GridPoint(38f, 7.5f), GridPoint(38f, 13f))),
                WireSegment("w28", "c3", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(25f, 22f), GridPoint(32f, 22f), GridPoint(32f, 15f))),
                WireSegment("w29", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(35f, 21f))),
                WireSegment("w30", "ac1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 25f), GridPoint(33f, 25f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_pfi1", "MAINS -> PF METER -> BUSBAR -> INDUCTIVE PLANT LOAD", 3f, 0.8f),
                CircuitAnnotation("ann_pfi2", "3-STEP DETUNED PFI CAPACITOR BANK (BASE + KM + APFC TIMER)", 11f, 8.2f)
            )
        )
    }

    fun pfi3PhaseCapacitorBank100Kvar(): CircuitProject {
        val v3p = PlacedComponent("v3p", "three_phase_source", "GRID_400V", customLabel = "400V 3φ 50Hz", x = 3f, y = 8f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))
        val cb1 = PlacedComponent("cb1", "mccb", "MCCB_L1", customLabel = "250A L1", x = 10f, y = 4f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val cb2 = PlacedComponent("cb2", "mccb", "MCCB_L2", customLabel = "250A L2", x = 10f, y = 8f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val cb3 = PlacedComponent("cb3", "mccb", "MCCB_L3", customLabel = "250A L3", x = 10f, y = 12f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0))
        val pfm = PlacedComponent("pf1", "pf_meter", "PFI_PF_L1", customLabel = "L1 PF Meter", x = 16f, y = 4f)
        val amm = PlacedComponent("a1", "ammeter_ac", "I_L2_RMS", customLabel = "L2 Ammeter", x = 16f, y = 8f)
        val mot = PlacedComponent("m3", "motor_3ph_ind", "IND_LOAD_45KW", customLabel = "45kW 3φ Load", x = 34f, y = 8f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 45000.0))

        // 3-Phase Switched PFI Capacitor Bank (100kVAr Bank)
        val cbPfiA = PlacedComponent("pfi_cbA", "mccb", "PFI_CB_L1", customLabel = "160A L1 Cap", x = 16f, y = 16f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))
        val cbPfiB = PlacedComponent("pfi_cbB", "mccb", "PFI_CB_L2", customLabel = "160A L2 Cap", x = 16f, y = 20f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))
        val cbPfiC = PlacedComponent("pfi_cbC", "mccb", "PFI_CB_L3", customLabel = "160A L3 Cap", x = 16f, y = 24f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))
        val lA = PlacedComponent("lA", "inductor", "DETUNE_L1", customLabel = "L1 2mH", x = 22f, y = 16f, numericParams = mapOf("inductance" to 0.002, "dcr" to 0.08, "currentRating" to 160.0))
        val lB = PlacedComponent("lB", "inductor", "DETUNE_L2", customLabel = "L2 2mH", x = 22f, y = 20f, numericParams = mapOf("inductance" to 0.002, "dcr" to 0.08, "currentRating" to 160.0))
        val lC = PlacedComponent("lC", "inductor", "DETUNE_L3", customLabel = "L3 2mH", x = 22f, y = 24f, numericParams = mapOf("inductance" to 0.002, "dcr" to 0.08, "currentRating" to 160.0))
        val cA = PlacedComponent("cA", "capacitor", "CAP_100KVAR_A", customLabel = "80µF 450V", x = 28f, y = 16f, numericParams = mapOf("capacitance" to 80e-6, "voltageRating" to 450.0, "esr" to 0.04))
        val cB = PlacedComponent("cB", "capacitor", "CAP_100KVAR_B", customLabel = "80µF 450V", x = 28f, y = 20f, numericParams = mapOf("capacitance" to 80e-6, "voltageRating" to 450.0, "esr" to 0.04))
        val cC = PlacedComponent("cC", "capacitor", "CAP_100KVAR_C", customLabel = "80µF 450V", x = 28f, y = 24f, numericParams = mapOf("capacitance" to 80e-6, "voltageRating" to 450.0, "esr" to 0.04))

        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_PFI_3PH", x = 35f, y = 17f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_STAR", x = 3f, y = 14f)
        val gndCap = PlacedComponent("gnd2", "ground", "GND_CAP_N", x = 31f, y = 28f)

        return CircuitProject(
            id = "tpl_pfi_panel_3ph_kvar",
            name = "400V 3-Phase 100kVAr PFI Capacitor Bank Panel",
            description = "Three-phase 400V 100kVAr Power Factor Improvement (PFI) capacitor bank panel featuring 3-pole MCCB incomer, PF & AC current metering, 7% detuned L1/L2/L3 capacitor bank stages, and 45kW 3-phase plant motor load.",
            folder = "PFI Panels",
            isTemplate = true,
            components = listOf(v3p, cb1, cb2, cb3, pfm, amm, mot, cbPfiA, cbPfiB, cbPfiC, lA, lB, lC, cA, cB, cC, osc, gnd, gndCap),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "cb1", "p1", waypoints = listOf(GridPoint(6f, 7f), GridPoint(6f, 4f))),
                WireSegment("w3", "v3p", "l2", "cb2", "p1"),
                WireSegment("w4", "v3p", "l3", "cb3", "p1", waypoints = listOf(GridPoint(6f, 9f), GridPoint(6f, 12f))),
                WireSegment("w5", "cb1", "p2", "pf1", "p1"),
                WireSegment("w6", "cb2", "p2", "a1", "p1"),
                WireSegment("w7", "pf1", "p2", "m3", "l1", waypoints = listOf(GridPoint(21f, 4f), GridPoint(21f, 7f))),
                WireSegment("w8", "a1", "p2", "m3", "l2"),
                WireSegment("w9", "cb3", "p2", "m3", "l3", waypoints = listOf(GridPoint(21f, 12f), GridPoint(21f, 9f))),
                // PFI 3-Phase Capacitor Bank taps
                WireSegment("w10", "pf1", "p2", "pfi_cbA", "p1", waypoints = listOf(GridPoint(20.5f, 4f), GridPoint(20.5f, 14.5f), GridPoint(13.5f, 14.5f), GridPoint(13.5f, 16f))),
                WireSegment("w11", "a1", "p2", "pfi_cbB", "p1", waypoints = listOf(GridPoint(19.5f, 8f), GridPoint(19.5f, 18.5f), GridPoint(13.5f, 18.5f), GridPoint(13.5f, 20f))),
                WireSegment("w12", "cb3", "p2", "pfi_cbC", "p1", waypoints = listOf(GridPoint(12.5f, 12f), GridPoint(12.5f, 24f))),
                WireSegment("w13", "pfi_cbA", "p2", "lA", "p1"),
                WireSegment("w14", "pfi_cbB", "p2", "lB", "p1"),
                WireSegment("w15", "pfi_cbC", "p2", "lC", "p1"),
                WireSegment("w16", "lA", "p2", "cA", "p1"),
                WireSegment("w17", "lB", "p2", "cB", "p1"),
                WireSegment("w18", "lC", "p2", "cC", "p1"),
                WireSegment("w19", "cA", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(31f, 16f))),
                WireSegment("w20", "cB", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(31f, 20f))),
                WireSegment("w21", "cC", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(31f, 24f))),
                WireSegment("w22", "pf1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(29.5f, 4f), GridPoint(29.5f, 14.5f), GridPoint(31.5f, 14.5f), GridPoint(31.5f, 16f))),
                WireSegment("w23", "a1", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(28f, 8f), GridPoint(28f, 13f), GridPoint(32.5f, 13f), GridPoint(32.5f, 17f))),
                WireSegment("w24", "cb3", "p2", "osc1", "ch3", waypoints = listOf(GridPoint(24f, 12f), GridPoint(24f, 14f), GridPoint(32f, 14f), GridPoint(32f, 18f))),
                WireSegment("w25", "cA", "p1", "osc1", "ch4", waypoints = listOf(GridPoint(26f, 13.5f), GridPoint(37f, 13.5f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_pfi3_1", "400V 3-PHASE MAINS -> PF METER -> 45kW LOAD", 3f, 1.5f),
                CircuitAnnotation("ann_pfi3_2", "100kVAr 3-PHASE DETUNED PFI CAPACITOR BANK", 14f, 14f)
            )
        )
    }

    // ── Battery Series & Parallel Connection Templates ──────────────────────

    fun batterySeries48VConnection(): CircuitProject {
        val b1 = PlacedComponent("bat1", "lead_acid_battery", "BAT1_12V", customLabel = "12V 100Ah", x = 6f, y = 6f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b2 = PlacedComponent("bat2", "lead_acid_battery", "BAT2_12V", customLabel = "12V 100Ah", x = 12f, y = 6f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b3 = PlacedComponent("bat3", "lead_acid_battery", "BAT3_12V", customLabel = "12V 100Ah", x = 18f, y = 6f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b4 = PlacedComponent("bat4", "lead_acid_battery", "BAT4_12V", customLabel = "12V 100Ah", x = 24f, y = 6f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val f1 = PlacedComponent("f1", "fuse", "FUSE_100A", customLabel = "100A Fuse", x = 29f, y = 6f, numericParams = mapOf("ratedCurrent" to 100.0, "resistance" to 0.02))
        val cb = PlacedComponent("cb1", "circuit_breaker", "DC_MCB_100A", customLabel = "100A DC CB", x = 34f, y = 6f, numericParams = mapOf("ratedCurrent" to 100.0, "closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_SERIES_48V", customLabel = "String Amps", x = 39f, y = 6f)
        val rl = PlacedComponent("rl1", "resistor", "LOAD_48V", customLabel = "48V 4.8Ω Load", x = 43f, y = 10f, rotationDeg = 90f, numericParams = mapOf("resistance" to 4.8, "powerRating" to 1000.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_BANK_48V", customLabel = "Bank 48V", x = 48f, y = 10f, rotationDeg = 90f)
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_SER", x = 24f, y = 11f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_BAT", x = 24f, y = 15f)

        return CircuitProject(
            id = "tpl_battery_series_48v",
            name = "Battery Series Connection (4 × 12V 100Ah -> 48V 100Ah)",
            description = "Four 12V 100Ah batteries wired in strict Series (+ to − daisy-chain): voltages add (4 × 12V = 48V DC nominal) while Ah capacity remains 100Ah (4.8kWh). Includes 100A string fuse, DC breaker, ammeter, and 48V load.",
            folder = "Battery Connections",
            isTemplate = true,
            components = listOf(b1, b2, b3, b4, f1, cb, amm, rl, vm, osc, gnd),
            wires = listOf(
                WireSegment("w1", "bat1", "pos", "bat2", "neg"),
                WireSegment("w2", "bat2", "pos", "bat3", "neg"),
                WireSegment("w3", "bat3", "pos", "bat4", "neg"),
                WireSegment("w4", "bat4", "pos", "f1", "p1"),
                WireSegment("w5", "f1", "p2", "cb1", "p1"),
                WireSegment("w6", "cb1", "p2", "a1", "p1"),
                WireSegment("w7", "a1", "p2", "rl1", "p1", waypoints = listOf(GridPoint(43f, 6f))),
                WireSegment("w8", "a1", "p2", "vm1", "p1", waypoints = listOf(GridPoint(48f, 6f))),
                WireSegment("w9", "bat1", "pos", "osc1", "ch1", waypoints = listOf(GridPoint(8f, 10f))),
                WireSegment("w10", "a1", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(41f, 12f), GridPoint(22f, 12f))),
                WireSegment("w11", "osc1", "gnd", "gnd1", "gnd"),
                WireSegment("w12", "bat1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(4f, 14f))),
                WireSegment("w13", "rl1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(43f, 14f))),
                WireSegment("w14", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(48f, 14f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_ser1", "SERIES STRING: V_TOTAL = V1 + V2 + V3 + V4 = 48V (100Ah)", 4f, 2f),
                CircuitAnnotation("ann_ser2", "OSC CH1 = 12V TAP  |  CH2 = 48V BANK OUTPUT", 18f, 16.5f)
            )
        )
    }

    fun batteryParallel12VConnection(): CircuitProject {
        val b1 = PlacedComponent("bat1", "lead_acid_battery", "BAT1_12V", customLabel = "12V 100Ah #1", x = 6f, y = 4f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b2 = PlacedComponent("bat2", "lead_acid_battery", "BAT2_12V", customLabel = "12V 100Ah #2", x = 6f, y = 9f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b3 = PlacedComponent("bat3", "lead_acid_battery", "BAT3_12V", customLabel = "12V 100Ah #3", x = 6f, y = 14f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b4 = PlacedComponent("bat4", "lead_acid_battery", "BAT4_12V", customLabel = "12V 100Ah #4", x = 6f, y = 19f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))

        val f1 = PlacedComponent("f1", "fuse", "FUSE_1_125A", customLabel = "125A Fuse 1", x = 12f, y = 4f, numericParams = mapOf("ratedCurrent" to 125.0, "resistance" to 0.02))
        val f2 = PlacedComponent("f2", "fuse", "FUSE_2_125A", customLabel = "125A Fuse 2", x = 12f, y = 9f, numericParams = mapOf("ratedCurrent" to 125.0, "resistance" to 0.02))
        val f3 = PlacedComponent("f3", "fuse", "FUSE_3_125A", customLabel = "125A Fuse 3", x = 12f, y = 14f, numericParams = mapOf("ratedCurrent" to 125.0, "resistance" to 0.02))
        val f4 = PlacedComponent("f4", "fuse", "FUSE_4_125A", customLabel = "125A Fuse 4", x = 12f, y = 19f, numericParams = mapOf("ratedCurrent" to 125.0, "resistance" to 0.02))

        val bus = PlacedComponent("bus1", "busbar", "DC_POS_BUS_12V", customLabel = "400Ah 12V Bus", x = 21f, y = 11f, numericParams = mapOf("ampacity" to 600.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_12V_BANK", customLabel = "Bank 12V", x = 21f, y = 4f)
        val cb = PlacedComponent("cb1", "mccb", "DC_MCCB_400A", customLabel = "400A DC CB", x = 27f, y = 11f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_TOTAL_12V", customLabel = "Total Amps", x = 33f, y = 11f)
        val rl = PlacedComponent("rl1", "resistor", "LOAD_12V_1_0", customLabel = "12V 1.0Ω Load", x = 38f, y = 15f, rotationDeg = 90f, numericParams = mapOf("resistance" to 1.0, "powerRating" to 500.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_PAR", x = 39f, y = 5f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_12V_NEG", x = 23f, y = 24f)

        return CircuitProject(
            id = "tpl_battery_parallel_12v",
            name = "Battery Parallel Connection (4 × 12V 100Ah -> 12V 400Ah)",
            description = "Four 12V 100Ah batteries wired in Parallel through individual 125A string fuses onto a common copper DC busbar: voltage remains 12V DC while capacity multiplies to 400Ah (4.8kWh) and load current shares equally across all 4 strings.",
            folder = "Battery Connections",
            isTemplate = true,
            components = listOf(b1, b2, b3, b4, f1, f2, f3, f4, bus, vm, cb, amm, rl, osc, gnd),
            wires = listOf(
                WireSegment("w1", "bat1", "pos", "f1", "p1"),
                WireSegment("w2", "bat2", "pos", "f2", "p1"),
                WireSegment("w3", "bat3", "pos", "f3", "p1"),
                WireSegment("w4", "bat4", "pos", "f4", "p1"),
                WireSegment("w5", "f1", "p2", "bus1", "b1", waypoints = listOf(GridPoint(16f, 4f), GridPoint(16f, 11f))),
                WireSegment("w6", "f2", "p2", "bus1", "b1", waypoints = listOf(GridPoint(16f, 9f), GridPoint(16f, 11f))),
                WireSegment("w7", "f3", "p2", "bus1", "b1", waypoints = listOf(GridPoint(16f, 14f), GridPoint(16f, 11f))),
                WireSegment("w8", "f4", "p2", "bus1", "b1", waypoints = listOf(GridPoint(16f, 19f), GridPoint(16f, 11f))),
                WireSegment("w9", "bus1", "b2", "vm1", "p1", waypoints = listOf(GridPoint(21f, 7f), GridPoint(19f, 7f))),
                WireSegment("w10", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(24f, 4f), GridPoint(24f, 23f))),
                WireSegment("w11", "bus1", "b3", "cb1", "p1"),
                WireSegment("w12", "cb1", "p2", "a1", "p1"),
                WireSegment("w13", "a1", "p2", "rl1", "p1", waypoints = listOf(GridPoint(38f, 11f))),
                WireSegment("w14", "bat1", "pos", "osc1", "ch1", waypoints = listOf(GridPoint(8f, 1.5f), GridPoint(37f, 1.5f))),
                WireSegment("w15", "a1", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(35f, 6f))),
                WireSegment("w16", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(41f, 7f), GridPoint(41f, 23f))),
                WireSegment("w17", "rl1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(38f, 23f))),
                WireSegment("w18", "bat1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(2f, 4f), GridPoint(2f, 23f))),
                WireSegment("w19", "bat2", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(2f, 9f), GridPoint(2f, 23f))),
                WireSegment("w20", "bat3", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(2f, 14f), GridPoint(2f, 23f))),
                WireSegment("w21", "bat4", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(2f, 19f), GridPoint(2f, 23f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_par1", "4 PARALLEL 12V STRINGS + STRING FUSES -> 12V 400Ah", 4f, 0.8f),
                CircuitAnnotation("ann_par2", "EQUAL CURRENT SHARING (~25% PER BATTERY)", 22f, 18.5f)
            )
        )
    }

    fun batterySeriesParallel2S2PBank(): CircuitProject {
        // String A: 2x 12V in Series -> 24V 100Ah
        val b1 = PlacedComponent("bat1", "lead_acid_battery", "BAT_A1", customLabel = "A1 12V 100Ah", x = 6f, y = 5f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b2 = PlacedComponent("bat2", "lead_acid_battery", "BAT_A2", customLabel = "A2 12V 100Ah", x = 12f, y = 5f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val f1 = PlacedComponent("f1", "fuse", "FUSE_A", customLabel = "125A Str A", x = 18f, y = 5f, numericParams = mapOf("ratedCurrent" to 125.0, "resistance" to 0.02))

        // String B: 2x 12V in Series -> 24V 100Ah
        val b3 = PlacedComponent("bat3", "lead_acid_battery", "BAT_B1", customLabel = "B1 12V 100Ah", x = 6f, y = 12f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val b4 = PlacedComponent("bat4", "lead_acid_battery", "BAT_B2", customLabel = "B2 12V 100Ah", x = 12f, y = 12f, rotationDeg = 90f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 100.0, "internalR" to 0.02, "socPercent" to 60.0))
        val f2 = PlacedComponent("f2", "fuse", "FUSE_B", customLabel = "125A Str B", x = 18f, y = 12f, numericParams = mapOf("ratedCurrent" to 125.0, "resistance" to 0.02))

        val bus = PlacedComponent("bus1", "busbar", "DC_BUS_24V", customLabel = "24V 200Ah Bus", x = 24f, y = 8f, numericParams = mapOf("ampacity" to 400.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_24V_BANK", customLabel = "24V Bank V", x = 24f, y = 3f)
        val bms = PlacedComponent("bms1", "bms", "BMS_24V", customLabel = "24V 200A BMS", x = 30f, y = 8f, numericParams = mapOf("maxI" to 200.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_24V_BANK", customLabel = "Total Amps", x = 36f, y = 8f)
        val rl = PlacedComponent("rl1", "resistor", "LOAD_24V", customLabel = "24V 2.4Ω Load", x = 41f, y = 12f, rotationDeg = 90f, numericParams = mapOf("resistance" to 2.4, "powerRating" to 600.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_2S2P", x = 36f, y = 3f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_24V", x = 24f, y = 18f)

        return CircuitProject(
            id = "tpl_battery_series_parallel_24v",
            name = "Battery Series-Parallel Bank (2S2P: 24V 200Ah + BMS)",
            description = "2S2P hybrid Battery Bank (two parallel strings of two 12V 100Ah batteries in series): yields 24V DC nominal and 200Ah capacity (4.8kWh), protected by per-string fuses and main 200A BMS cutoff.",
            folder = "Battery Connections",
            isTemplate = true,
            components = listOf(b1, b2, f1, b3, b4, f2, bus, vm, bms, amm, rl, osc, gnd),
            wires = listOf(
                WireSegment("w1", "bat1", "pos", "bat2", "neg"),
                WireSegment("w2", "bat2", "pos", "f1", "p1"),
                WireSegment("w3", "bat3", "pos", "bat4", "neg"),
                WireSegment("w4", "bat4", "pos", "f2", "p1"),
                WireSegment("w5", "f1", "p2", "bus1", "b1", waypoints = listOf(GridPoint(21f, 5f), GridPoint(21f, 8f))),
                WireSegment("w6", "f2", "p2", "bus1", "b1", waypoints = listOf(GridPoint(21f, 12f), GridPoint(21f, 8f))),
                WireSegment("w7", "bus1", "b2", "vm1", "p1", waypoints = listOf(GridPoint(24f, 5f), GridPoint(22f, 5f))),
                WireSegment("w8", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(27f, 3f), GridPoint(27f, 17f))),
                WireSegment("w9", "bus1", "b3", "bms1", "p1"),
                WireSegment("w10", "bms1", "p2", "a1", "p1"),
                WireSegment("w11", "a1", "p2", "rl1", "p1", waypoints = listOf(GridPoint(41f, 8f))),
                WireSegment("w12", "bat1", "pos", "osc1", "ch1", waypoints = listOf(GridPoint(8f, 1f), GridPoint(33f, 1f), GridPoint(33f, 2f))),
                WireSegment("w13", "a1", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(38f, 6f), GridPoint(33f, 6f), GridPoint(33f, 4f))),
                WireSegment("w14", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(36f, 6.8f), GridPoint(38.5f, 6.8f), GridPoint(38.5f, 17f))),
                WireSegment("w15", "rl1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(41f, 17f))),
                WireSegment("w16", "bat1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 5f), GridPoint(3f, 17f))),
                WireSegment("w17", "bat3", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 12f), GridPoint(3f, 17f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_2s2p_1", "STRING A & B: 2 × 12V SERIES = 24V EACH  |  2 PARALLEL STRINGS = 200Ah", 4f, 0.4f),
                CircuitAnnotation("ann_2s2p_2", "CH1 = 12V CELL MIDPOINT  |  CH2 = 24V BANK BUS", 18f, 15.5f)
            )
        )
    }

    fun dieselGenAtsOnlineUpsCriticalPanel(): CircuitProject {
        val grid = PlacedComponent("grid1", "grid_connection", "UTIL_230V", customLabel = "Utility 230V", x = 3f, y = 4f, numericParams = mapOf("voltageRms" to 230.0, "frequency" to 50.0, "gridR" to 0.05))
        val acb1 = PlacedComponent("acb1", "mccb", "CB_GRID_160A", customLabel = "160A Grid CB", x = 8f, y = 4f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))
        val dg = PlacedComponent("dg1", "diesel_generator", "DG_100KVA", customLabel = "100kVA Genset", x = 3f, y = 13f, numericParams = mapOf("ratedKva" to 100.0, "voltage" to 230.0, "frequency" to 50.0, "enabled" to 1.0))
        val cbDg = PlacedComponent("cb_dg", "mccb", "CB_DG_160A", customLabel = "160A Gen CB", x = 8f, y = 13f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0))
        val ats = PlacedComponent("ats1", "ats_changeover", "ATS_160A_4P", customLabel = "160A 4P ATS", x = 14f, y = 8f, numericParams = mapOf("sourceSelect" to 0.0, "ron" to 0.005))
        val bus = PlacedComponent("bus1", "busbar", "ESS_BUS", customLabel = "Essential Bus", x = 20f, y = 8f, numericParams = mapOf("ampacity" to 250.0))
        val cbHvac = PlacedComponent("cb_hvac", "mcb", "MCB_HVAC_40A", customLabel = "40A Essential", x = 26f, y = 4f, numericParams = mapOf("ratedCurrent" to 40.0, "closed" to 1.0))
        val rlHvac = PlacedComponent("rl_hvac", "resistor", "HVAC_LOAD", customLabel = "Essential 15Ω", x = 33f, y = 4f, numericParams = mapOf("resistance" to 15.0, "powerRating" to 6000.0))
        val cbUps = PlacedComponent("cb_ups", "mcb", "MCB_UPS_63A", customLabel = "63A UPS In", x = 25f, y = 11f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))
        val ups = PlacedComponent("ups1", "ups_double_conv", "UPS_10KVA", customLabel = "10kVA Online UPS", x = 31f, y = 11f, numericParams = mapOf("acVrms" to 230.0, "frequency" to 50.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_UPS_OUT", customLabel = "Clean 230V", x = 37f, y = 7f, rotationDeg = 90f)
        val rlIt = PlacedComponent("rl_it", "resistor", "IDC_SERVER_LD", customLabel = "IT Rack 8Ω", x = 39f, y = 11f, rotationDeg = 90f, numericParams = mapOf("resistance" to 8.0, "powerRating" to 10000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_ATS_UPS", x = 28f, y = 17f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_SRC", x = 3f, y = 18f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_OUT", x = 39f, y = 18f)

        return CircuitProject(
            id = "tpl_dg_ats_ups_critical",
            name = "Diesel Generator -> 4P ATS -> Online UPS Critical Power",
            description = "Critical facility backup architecture: Utility Grid + 100kVA Standby Diesel Generator routed via 160A 4P ATS changeover to an Essential Bus, feeding HVAC loads directly and Mission-Critical IT Racks through a 10kVA Double-Conversion Online UPS.",
            folder = "HT & LT Panels",
            isTemplate = true,
            components = listOf(grid, acb1, dg, cbDg, ats, bus, cbHvac, rlHvac, cbUps, ups, vm, rlIt, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "grid1", "pos", "acb1", "p1"),
                WireSegment("w2", "acb1", "p2", "ats1", "n1", waypoints = listOf(GridPoint(11f, 4f), GridPoint(11f, 7f))),
                WireSegment("w3", "dg1", "out", "cb_dg", "p1"),
                WireSegment("w4", "cb_dg", "p2", "ats1", "n2", waypoints = listOf(GridPoint(11f, 13f), GridPoint(11f, 9f))),
                WireSegment("w5", "ats1", "com", "bus1", "b1"),
                WireSegment("w6", "bus1", "b3", "cb_hvac", "p1", waypoints = listOf(GridPoint(23f, 8f), GridPoint(23f, 4f))),
                WireSegment("w7", "cb_hvac", "p2", "rl_hvac", "p1"),
                WireSegment("w8", "rl_hvac", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(39f, 4f))),
                WireSegment("w9", "bus1", "b2", "cb_ups", "p1", waypoints = listOf(GridPoint(20f, 11f))),
                WireSegment("w10", "cb_ups", "p2", "ups1", "dcp"),
                WireSegment("w11", "ups1", "ac1", "vm1", "p1"),
                WireSegment("w12", "ups1", "ac1", "rl_it", "p1"),
                WireSegment("w13", "vm1", "p2", "gnd2", "gnd"),
                WireSegment("w14", "rl_it", "p2", "gnd2", "gnd"),
                WireSegment("w15", "bus1", "b3", "osc1", "ch1", waypoints = listOf(GridPoint(23f, 16f))),
                WireSegment("w16", "ups1", "ac1", "osc1", "ch2", waypoints = listOf(GridPoint(34f, 16f))),
                WireSegment("w17", "osc1", "gnd", "gnd2", "gnd"),
                WireSegment("w18", "grid1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(1.5f, 6f), GridPoint(1.5f, 18f))),
                WireSegment("w19", "dg1", "gnd", "gnd1", "gnd"),
                WireSegment("w20", "ups1", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(27f, 19f))),
                WireSegment("w21", "ups1", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(35f, 18f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_dg_ats", "UTILITY + 100kVA DG -> 160A 4P ATS", 3f, 1.2f),
                CircuitAnnotation("ann_dg_ups", "ESSENTIAL BUS -> ONLINE UPS -> IT RACK", 22f, 1.2f)
            )
        )
    }

    fun lvSwitchgear3PhBusCoupler(): CircuitProject {
        val srcA = PlacedComponent("v3pA", "three_phase_source", "TX_A_400V", customLabel = "Xfmr A 400V", x = 3f, y = 6f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))
        val srcB = PlacedComponent("v3pB", "three_phase_source", "TX_B_400V", customLabel = "Xfmr B 400V", x = 3f, y = 18f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))

        val incA1 = PlacedComponent("acbA1", "acb", "ACB_A_L1", customLabel = "1600A A-L1", x = 9f, y = 3f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val incA2 = PlacedComponent("acbA2", "acb", "ACB_A_L2", customLabel = "1600A A-L2", x = 9f, y = 6f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val incA3 = PlacedComponent("acbA3", "acb", "ACB_A_L3", customLabel = "1600A A-L3", x = 9f, y = 9f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))

        val incB1 = PlacedComponent("acbB1", "acb", "ACB_B_L1", customLabel = "1600A B-L1", x = 9f, y = 15f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 0.0))
        val incB2 = PlacedComponent("acbB2", "acb", "ACB_B_L2", customLabel = "1600A B-L2", x = 9f, y = 18f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 0.0))
        val incB3 = PlacedComponent("acbB3", "acb", "ACB_B_L3", customLabel = "1600A B-L3", x = 9f, y = 21f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 0.0))

        val busA = PlacedComponent("busA", "busbar", "BUS_SEC_A", customLabel = "Sec A Bus", x = 16f, y = 6f, numericParams = mapOf("ampacity" to 1600.0))
        val busB = PlacedComponent("busB", "busbar", "BUS_SEC_B", customLabel = "Sec B Bus", x = 16f, y = 18f, numericParams = mapOf("ampacity" to 1600.0))
        val coupler = PlacedComponent("bc1", "switchgear", "BUS_COUPLER", customLabel = "Tie Coupler", x = 16f, y = 12f, rotationDeg = 90f, numericParams = mapOf("ratedV" to 400.0, "closed" to 1.0))

        val cbA = PlacedComponent("cbA", "mccb", "MCCB_CHILLER", customLabel = "400A Sec A", x = 23f, y = 6f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val cbB = PlacedComponent("cbB", "mccb", "MCCB_PROCESS", customLabel = "400A Sec B", x = 23f, y = 18f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val loadA = PlacedComponent("rlA", "resistor", "LOAD_SEC_A", customLabel = "Sec A 10Ω", x = 29f, y = 6f, numericParams = mapOf("resistance" to 10.0, "powerRating" to 30000.0))
        val loadB = PlacedComponent("rlB", "resistor", "LOAD_SEC_B", customLabel = "Sec B 12Ω", x = 29f, y = 18f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 25000.0))
        val vmA = PlacedComponent("vmA", "voltmeter_digital", "V_BUS_A", customLabel = "Bus A V", x = 23f, y = 2f)
        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_SWG", x = 36f, y = 12f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_SRC", x = 2f, y = 25f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_LOAD", x = 39f, y = 22f)

        return CircuitProject(
            id = "tpl_lv_switchgear_3ph_bus_coupler",
            name = "400V 3-Phase Dual-Incomer Switchgear & Bus-Coupler",
            description = "2-out-of-3 interlocked 400V 3-phase main LV switchboard: Incomer A ACB (closed), Incomer B ACB (standby open), Bus-Coupler tie switch (closed) feeding Section A and Section B MCCB outgoing bays.",
            folder = "HT & LT Panels",
            isTemplate = true,
            components = listOf(srcA, srcB, incA1, incA2, incA3, incB1, incB2, incB3, busA, busB, coupler, cbA, cbB, loadA, loadB, vmA, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "v3pA", "n", "gnd1", "gnd", waypoints = listOf(GridPoint(0.5f, 6f), GridPoint(0.5f, 24f))),
                WireSegment("w2", "v3pB", "n", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 24f))),
                WireSegment("w3", "v3pA", "l1", "acbA1", "p1", waypoints = listOf(GridPoint(6f, 5f), GridPoint(6f, 3f))),
                WireSegment("w4", "v3pA", "l2", "acbA2", "p1"),
                WireSegment("w5", "v3pA", "l3", "acbA3", "p1", waypoints = listOf(GridPoint(6f, 7f), GridPoint(6f, 9f))),
                WireSegment("w6", "v3pB", "l1", "acbB1", "p1", waypoints = listOf(GridPoint(6f, 17f), GridPoint(6f, 15f))),
                WireSegment("w7", "v3pB", "l2", "acbB2", "p1"),
                WireSegment("w8", "v3pB", "l3", "acbB3", "p1", waypoints = listOf(GridPoint(6f, 19f), GridPoint(6f, 21f))),
                WireSegment("w9", "acbA1", "p2", "busA", "b1", waypoints = listOf(GridPoint(13f, 3f), GridPoint(13f, 6f))),
                WireSegment("w10", "acbA2", "p2", "busA", "b1"),
                WireSegment("w11", "acbA3", "p2", "busA", "b1", waypoints = listOf(GridPoint(13f, 9f), GridPoint(13f, 6f))),
                WireSegment("w12", "acbB1", "p2", "busB", "b1", waypoints = listOf(GridPoint(13f, 15f), GridPoint(13f, 18f))),
                WireSegment("w13", "acbB2", "p2", "busB", "b1"),
                WireSegment("w14", "acbB3", "p2", "busB", "b1", waypoints = listOf(GridPoint(13f, 21f), GridPoint(13f, 18f))),
                WireSegment("w15", "busA", "b2", "bc1", "p1"),
                WireSegment("w16", "bc1", "p2", "busB", "b2"),
                WireSegment("w17", "busA", "b3", "cbA", "p1"),
                WireSegment("w18", "busB", "b3", "cbB", "p1"),
                WireSegment("w19", "cbA", "p2", "rlA", "p1"),
                WireSegment("w20", "cbB", "p2", "rlB", "p1"),
                WireSegment("w21", "busA", "b2", "vmA", "p1", waypoints = listOf(GridPoint(16f, 2f))),
                WireSegment("w22", "vmA", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(39f, 2f))),
                WireSegment("w23", "rlA", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(39f, 6f))),
                WireSegment("w24", "rlB", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(39f, 18f))),
                WireSegment("w25", "busA", "b3", "osc1", "ch1", waypoints = listOf(GridPoint(19.5f, 6f), GridPoint(19.5f, 11f))),
                WireSegment("w26", "busB", "b3", "osc1", "ch2", waypoints = listOf(GridPoint(19.5f, 18f), GridPoint(19.5f, 12f))),
                WireSegment("w27", "cbA", "p2", "osc1", "ch3", waypoints = listOf(GridPoint(26f, 6f), GridPoint(26f, 13f))),
                WireSegment("w28", "cbB", "p2", "osc1", "ch4", waypoints = listOf(GridPoint(26f, 18f), GridPoint(26f, 15f), GridPoint(38f, 15f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_3p_bc1", "2-OUT-OF-3 INTERLOCK: INC-A CLOSED, INC-B OPEN, TIE CLOSED", 3f, 0.8f),
                CircuitAnnotation("ann_3p_bc2", "SECTION A & B BUSBARS + OUTGOING MCCB BAYS", 16f, 1.2f)
            )
        )
    }

    fun breakerTccSelectivityPanel(): CircuitProject {
        val src = PlacedComponent("v3p", "three_phase_source", "TX_400V", customLabel = "1000kVA 400V", x = 3f, y = 7f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))
        val acb = PlacedComponent("acb1", "acb", "ACB_MAIN_1600", customLabel = "1600A Main ACB", x = 9f, y = 6f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val rL2 = PlacedComponent("rl2", "resistor", "FDR_L2", customLabel = "L2 22Ω", x = 9f, y = 9f, numericParams = mapOf("resistance" to 22.0, "powerRating" to 5000.0))
        val rL3 = PlacedComponent("rl3", "resistor", "FDR_L3", customLabel = "L3 22Ω", x = 9f, y = 12f, numericParams = mapOf("resistance" to 22.0, "powerRating" to 5000.0))
        val ct = PlacedComponent("ct1", "ct_sensor", "CT_1600_5", customLabel = "CT 1600:5A", x = 15f, y = 7f, numericParams = mapOf("ratio" to 320.0))
        val rel = PlacedComponent("oc1", "overcurrent_relay", "LSIG_TCC", customLabel = "50/51 TCC Relay", x = 21f, y = 2f, numericParams = mapOf("pickupA" to 1600.0, "closed" to 1.0))
        val bus = PlacedComponent("bus1", "busbar", "MAIN_PCC_BUS", customLabel = "1600A Busbar", x = 21f, y = 6f, numericParams = mapOf("ampacity" to 1600.0))
        val mccb = PlacedComponent("cb1", "mccb", "MCCB_400A", customLabel = "400A Sub-Main", x = 26f, y = 6f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val db = PlacedComponent("db1", "dist_board", "SUB_DB_400A", customLabel = "Floor Sub-DB", x = 31f, y = 6f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))
        val mcb = PlacedComponent("mcb1", "mcb", "MCB_C32", customLabel = "C32A Final", x = 37f, y = 5f, numericParams = mapOf("ratedCurrent" to 32.0, "closed" to 1.0))
        val rcbo = PlacedComponent("rcbo1", "rcbo", "RCBO_B16", customLabel = "B16A 30mA", x = 37f, y = 11f, numericParams = mapOf("ratedCurrent" to 16.0, "closed" to 1.0))
        val r1 = PlacedComponent("r1", "resistor", "FDR_HVAC", customLabel = "HVAC 16Ω", x = 42f, y = 5f, numericParams = mapOf("resistance" to 16.0, "powerRating" to 5000.0))
        val r2 = PlacedComponent("r2", "resistor", "FDR_LIGHTS", customLabel = "LED Bay 36Ω", x = 42f, y = 11f, numericParams = mapOf("resistance" to 36.0, "powerRating" to 2500.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_SUB_DB", customLabel = "Sub-DB V", x = 35f, y = 2f)
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_TCC", x = 31f, y = 13f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_SYS", x = 3f, y = 16f)
        val neu = PlacedComponent("n1", "neutral", "N_RETURN", x = 45f, y = 9f)

        return CircuitProject(
            id = "tpl_breaker_tcc_selectivity",
            name = "Main-Sub-Final Breaker Selectivity & Overcurrent Coordination",
            description = "Cascaded 3-tier IEC 60947 protection chain for TCC selectivity verification: Main 1600A ACB + CT + 50/51 Relay -> 400A Sub-Main MCCB -> Sub-DB -> Final C32 MCB & B16 RCBO circuits.",
            folder = "HT & LT Panels",
            isTemplate = true,
            components = listOf(src, acb, rL2, rL3, ct, rel, bus, mccb, db, mcb, rcbo, r1, r2, vm, osc, gnd, neu),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 15f))),
                WireSegment("w2", "v3p", "l1", "acb1", "p1"),
                WireSegment("w3", "v3p", "l2", "rl2", "p1", waypoints = listOf(GridPoint(6f, 7f), GridPoint(6f, 9f))),
                WireSegment("w4", "v3p", "l3", "rl3", "p1", waypoints = listOf(GridPoint(5.5f, 8f), GridPoint(5.5f, 12f))),
                WireSegment("w5", "rl2", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(12f, 9f), GridPoint(12f, 15f))),
                WireSegment("w6", "rl3", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(12f, 12f), GridPoint(12f, 15f))),
                WireSegment("w7", "acb1", "p2", "ct1", "p1"),
                WireSegment("w8", "ct1", "s1", "oc1", "p1", waypoints = listOf(GridPoint(17f, 2f))),
                WireSegment("w9", "ct1", "s2", "gnd1", "gnd", waypoints = listOf(GridPoint(17f, 15f))),
                WireSegment("w10", "oc1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(25f, 2f), GridPoint(25f, 15f))),
                WireSegment("w11", "ct1", "p2", "bus1", "b1", waypoints = listOf(GridPoint(14f, 8f), GridPoint(14f, 10f), GridPoint(19f, 10f))),
                WireSegment("w12", "bus1", "b3", "cb1", "p1"),
                WireSegment("w13", "cb1", "p2", "db1", "p1"),
                WireSegment("w14", "db1", "p2", "vm1", "p1"),
                WireSegment("w15", "vm1", "p2", "n1", "gnd", waypoints = listOf(GridPoint(45f, 2f))),
                WireSegment("w16", "db1", "p2", "mcb1", "p1", waypoints = listOf(GridPoint(34f, 6f), GridPoint(34f, 5f))),
                WireSegment("w17", "db1", "p2", "rcbo1", "p1", waypoints = listOf(GridPoint(34f, 6f), GridPoint(34f, 11f))),
                WireSegment("w18", "mcb1", "p2", "r1", "p1"),
                WireSegment("w19", "rcbo1", "p2", "r2", "p1"),
                WireSegment("w20", "r1", "p2", "n1", "gnd", waypoints = listOf(GridPoint(45f, 5f))),
                WireSegment("w21", "r2", "p2", "n1", "gnd", waypoints = listOf(GridPoint(45f, 11f))),
                WireSegment("w22", "bus1", "b2", "osc1", "ch1", waypoints = listOf(GridPoint(21f, 12f))),
                WireSegment("w23", "db1", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(33f, 9f), GridPoint(28f, 9f), GridPoint(28f, 14f))),
                WireSegment("w24", "osc1", "gnd", "gnd1", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_tcc1", "UPSTREAM 1600A ACB + LSIG -> 400A SUB-MAIN MCCB", 4f, 0.8f),
                CircuitAnnotation("ann_tcc2", "FINAL C32A MCB & B16A RCBO SELECTIVE BRANCHES", 32f, 0.8f)
            )
        )
    }

    fun evChargerDlmPanel(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "EV_GRID_230V", customLabel = "230V/400V AC", x = 4f, y = 8f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val mcb = PlacedComponent("mcb1", "mcb", "C40_EV_MCB", customLabel = "40A C-Curve", x = 10f, y = 6f, numericParams = mapOf("ratedCurrent" to 40.0, "closed" to 1.0))
        val rccb = PlacedComponent("rccb1", "rccb", "RCCB_TYPE_B", customLabel = "30mA Type B", x = 16f, y = 6f, numericParams = mapOf("idnMa" to 30.0, "closed" to 1.0))
        val kwh = PlacedComponent("m1", "energy_meter", "EV_KWH", customLabel = "kWh Meter", x = 22f, y = 6f)
        val amm = PlacedComponent("a1", "ammeter_ac", "I_EV_TOTAL", customLabel = "DLM CT", x = 28f, y = 6f)
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_EV_BUS", customLabel = "V_BUS", x = 32f, y = 11f, rotationDeg = 90f)
        val ev1 = PlacedComponent("r1", "resistor", "EV_BAY_1", customLabel = "7.4kW Bay 1", x = 38f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 7.2, "powerRating" to 10000.0))
        val ev2 = PlacedComponent("r2", "resistor", "EV_BAY_2", customLabel = "DLM Bay 2", x = 44f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 14.4, "powerRating" to 5000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_EV", customLabel = "EV Scope", x = 50f, y = 10f)
        val gnd = PlacedComponent("gnd1", "ground", "PE_N_EV", x = 28f, y = 17f)

        return CircuitProject(
            id = "tpl_ev_charger_dlm_panel",
            name = "EV Charger AC Type 2 & Dynamic Load Management",
            description = "EVSE distribution panel with C40A MCB, Type-B 30mA RCD, kWh billing meter, DLM current monitoring, primary & throttled EV charging bays, and waveform probe.",
            folder = "Protection & Switchgear",
            isTemplate = true,
            components = listOf(ac, mcb, rccb, kwh, amm, vm, ev1, ev2, osc, gnd),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "mcb1", "p1", waypoints = listOf(GridPoint(4f, 6f))),
                WireSegment("w2", "mcb1", "p2", "rccb1", "p1"),
                WireSegment("w3", "rccb1", "p2", "m1", "p1"),
                WireSegment("w4", "m1", "p2", "a1", "p1"),
                WireSegment("w5", "a1", "p2", "r1", "p1", waypoints = listOf(GridPoint(38f, 6f))),
                WireSegment("w6", "a1", "p2", "vm1", "p1", waypoints = listOf(GridPoint(32f, 6f))),
                WireSegment("w7", "r1", "p1", "r2", "p1", waypoints = listOf(GridPoint(44f, 6f))),
                WireSegment("w8", "ac1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(4f, 16f))),
                WireSegment("w9", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(32f, 16f))),
                WireSegment("w10", "r1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(38f, 16f))),
                WireSegment("w11", "r2", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(44f, 16f))),
                WireSegment("w12", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(50f, 16f))),
                WireSegment("w13", "r1", "p1", "osc1", "ch1", waypoints = listOf(GridPoint(35f, 6f), GridPoint(35f, 2f), GridPoint(48f, 2f))),
                WireSegment("w14", "r2", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(47f, 6f), GridPoint(47f, 11f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_ev1", "C40 MCB -> 30mA TYPE-B RCD -> kWh & DLM CT", 4f, 3.6f),
                CircuitAnnotation("ann_ev2", "EVSE BAYS WITH DYNAMIC LOAD SHARING", 35f, 3.6f)
            )
        )
    }

    fun solarPumpVfdMpptPanel(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_PUMP_14S", customLabel = "PV 14s1p 950W/m²", x = 4f, y = 8f, numericParams = mapOf("seriesCount" to 14.0, "parallelStrings" to 1.0, "irradiance" to 950.0))
        val fuse = PlacedComponent("f1", "fuse", "F_GPV_25A", customLabel = "25A gPV", x = 10f, y = 6f, numericParams = mapOf("ratedCurrent" to 25.0))
        val iso = PlacedComponent("iso1", "isolator", "DC_ISO_PUMP", customLabel = "DC Isolator", x = 16f, y = 6f, numericParams = mapOf("closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_PV_PUMP", customLabel = "I_PV", x = 22f, y = 6f)
        val mppt = PlacedComponent("mppt1", "mppt_controller", "VFD_MPPT", customLabel = "MPPT Pump Ctrl", x = 28f, y = 7f, numericParams = mapOf("vOutTarget" to 220.0, "efficiency" to 98.5))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_DC_BUS", customLabel = "V_BUS", x = 34f, y = 11f, rotationDeg = 90f)
        val pump = PlacedComponent("r1", "resistor", "PUMP_MOTOR", customLabel = "1.6kW DC Pump", x = 40f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 30.0, "powerRating" to 2500.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_PUMP", customLabel = "Pump Scope", x = 46f, y = 10f)
        val gnd = PlacedComponent("gnd1", "ground", "PUMP_GND", x = 28f, y = 17f)

        return CircuitProject(
            id = "tpl_solar_pump_vfd_mppt",
            name = "Solar Water Pump MPPT / VFD Controller",
            description = "Agricultural/deep-well solar pumping schematic: 14s1p PV string, 25A gPV fuse, DC isolator, MPPT DC bus controller, submersible pump equivalent load, metering & scope.",
            folder = "Solar & Hybrid Systems",
            isTemplate = true,
            components = listOf(pv, fuse, iso, amm, mppt, vm, pump, osc, gnd),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1", waypoints = listOf(GridPoint(4f, 6f))),
                WireSegment("w2", "f1", "p2", "iso1", "p1"),
                WireSegment("w3", "iso1", "p2", "a1", "p1"),
                WireSegment("w4", "a1", "p2", "mppt1", "pv_p"),
                WireSegment("w5", "mppt1", "bat_p", "vm1", "p1", waypoints = listOf(GridPoint(34f, 6f))),
                WireSegment("w6", "mppt1", "bat_p", "r1", "p1", waypoints = listOf(GridPoint(40f, 6f))),
                WireSegment("w7", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(4f, 16f))),
                WireSegment("w8", "mppt1", "gnd", "gnd1", "gnd"),
                WireSegment("w9", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(34f, 16f))),
                WireSegment("w10", "r1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(40f, 16f))),
                WireSegment("w11", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(46f, 16f))),
                WireSegment("w12", "mppt1", "pv_p", "osc1", "ch1", waypoints = listOf(GridPoint(25f, 6f), GridPoint(25f, 2f), GridPoint(44f, 2f))),
                WireSegment("w13", "r1", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(43f, 6f), GridPoint(43f, 11f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_sp1", "14s1p PV STRING -> gPV FUSE -> ISOLATOR", 4f, 3.6f),
                CircuitAnnotation("ann_sp2", "MPPT DC BUS -> 5.5kW PUMP LOAD", 26f, 3.6f)
            )
        )
    }

    fun lfpBmsBatteryPackPanel(): CircuitProject {
        val bat = PlacedComponent("bat1", "li_ion_battery", "LFP_16S_280AH", customLabel = "51.2V 280Ah LFP", x = 4f, y = 8f, numericParams = mapOf("nominalV" to 51.2, "capacityAh" to 280.0, "internalR" to 0.05, "socPercent" to 85.0))
        val fuse = PlacedComponent("f1", "fuse", "F_NH_200A", customLabel = "200A Class-T", x = 10f, y = 6f, numericParams = mapOf("ratedCurrent" to 200.0))
        val bms = PlacedComponent("bms1", "bms", "SMART_BMS", customLabel = "16S 250A BMS", x = 16f, y = 6f, numericParams = mapOf("maxI" to 250.0))
        val iso = PlacedComponent("iso1", "isolator", "DC_DISCO", customLabel = "250A DC Iso", x = 22f, y = 6f, numericParams = mapOf("closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_PACK", customLabel = "I_PACK", x = 28f, y = 6f)
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_PACK", customLabel = "V_PACK", x = 34f, y = 11f, rotationDeg = 90f)
        val load = PlacedComponent("r1", "resistor", "DC_RACK_LOAD", customLabel = "5.2Ω 1kW Load", x = 40f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 5.2, "powerRating" to 1000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_BMS", customLabel = "BMS Scope", x = 46f, y = 10f)
        val gnd = PlacedComponent("gnd1", "ground", "BAT_NEG", x = 28f, y = 17f)

        return CircuitProject(
            id = "tpl_lfp_bms_battery_pack",
            name = "LFP 51.2V 280Ah Battery Pack with Smart BMS",
            description = "Rack-mount 16S LiFePO4 battery module with 200A Class-T fuse, Smart BMS over-current protection, DC disconnect, shunt metering, load, and scope probe.",
            folder = "Battery Systems",
            isTemplate = true,
            components = listOf(bat, fuse, bms, iso, amm, vm, load, osc, gnd),
            wires = listOf(
                WireSegment("w1", "bat1", "pos", "f1", "p1", waypoints = listOf(GridPoint(4f, 6f))),
                WireSegment("w2", "f1", "p2", "bms1", "p1"),
                WireSegment("w3", "bms1", "p2", "iso1", "p1"),
                WireSegment("w4", "iso1", "p2", "a1", "p1"),
                WireSegment("w5", "a1", "p2", "vm1", "p1", waypoints = listOf(GridPoint(34f, 6f))),
                WireSegment("w6", "a1", "p2", "r1", "p1", waypoints = listOf(GridPoint(40f, 6f))),
                WireSegment("w7", "bat1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(4f, 16f))),
                WireSegment("w8", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(34f, 16f))),
                WireSegment("w9", "r1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(40f, 16f))),
                WireSegment("w10", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(46f, 16f))),
                WireSegment("w11", "bms1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(19f, 6f), GridPoint(19f, 2f), GridPoint(44f, 2f))),
                WireSegment("w12", "r1", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(43f, 6f), GridPoint(43f, 11f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_bms1", "16S 280Ah LFP -> CLASS-T FUSE -> SMART BMS", 4f, 3.6f),
                CircuitAnnotation("ann_bms2", "DC ISOLATOR -> SHUNT METER -> LOAD BUS", 22f, 3.6f)
            )
        )
    }

    fun bdNetMeteringSolarPanel(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_NM_12S", customLabel = "12s1p 580W TOPCon", x = 4f, y = 8f, numericParams = mapOf("seriesCount" to 12.0, "parallelStrings" to 1.0, "irradiance" to 900.0))
        val fuse = PlacedComponent("f1", "fuse", "F_GPV_20A", customLabel = "20A gPV Fuse", x = 10f, y = 6f, numericParams = mapOf("ratedCurrent" to 20.0))
        val iso = PlacedComponent("iso1", "isolator", "DC_ISO_NM", customLabel = "DC Isolator", x = 16f, y = 6f, numericParams = mapOf("closed" to 1.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_PV_NM", customLabel = "I_PV", x = 22f, y = 6f)
        val mppt = PlacedComponent("mppt1", "mppt_controller", "INV_MPPT", customLabel = "SREDA MPPT Stage", x = 28f, y = 7f, numericParams = mapOf("vOutTarget" to 230.0, "efficiency" to 98.2))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_NET_BUS", customLabel = "V_BUS", x = 34f, y = 11f, rotationDeg = 90f)
        val load = PlacedComponent("r1", "resistor", "NET_METER_LOAD", customLabel = "Site + Export Bus", x = 40f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 26.0, "powerRating" to 2500.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_NM", customLabel = "Net-Meter Scope", x = 46f, y = 10f)
        val gnd = PlacedComponent("gnd1", "ground", "NM_GND", x = 28f, y = 17f)

        return CircuitProject(
            id = "tpl_bd_net_metering_3ph",
            name = "BD Net-Metering Solar Array & Metering Bus",
            description = "SREDA net-metering rooftop PV schematic: 12s1p 580W N-Type string, 20A gPV fuse, DC isolator, string ammeter, MPPT stage, bidirectional metering bus, and scope.",
            folder = "Solar & Hybrid Systems",
            isTemplate = true,
            components = listOf(pv, fuse, iso, amm, mppt, vm, load, osc, gnd),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1", waypoints = listOf(GridPoint(4f, 6f))),
                WireSegment("w2", "f1", "p2", "iso1", "p1"),
                WireSegment("w3", "iso1", "p2", "a1", "p1"),
                WireSegment("w4", "a1", "p2", "mppt1", "pv_p"),
                WireSegment("w5", "mppt1", "bat_p", "vm1", "p1", waypoints = listOf(GridPoint(34f, 6f))),
                WireSegment("w6", "mppt1", "bat_p", "r1", "p1", waypoints = listOf(GridPoint(40f, 6f))),
                WireSegment("w7", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(4f, 16f))),
                WireSegment("w8", "mppt1", "gnd", "gnd1", "gnd"),
                WireSegment("w9", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(34f, 16f))),
                WireSegment("w10", "r1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(40f, 16f))),
                WireSegment("w11", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(46f, 16f))),
                WireSegment("w12", "mppt1", "pv_p", "osc1", "ch1", waypoints = listOf(GridPoint(25f, 6f), GridPoint(25f, 2f), GridPoint(44f, 2f))),
                WireSegment("w13", "r1", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(43f, 6f), GridPoint(43f, 11f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_nm1", "12s1p 580W TOPCon -> gPV FUSE -> DC ISO", 4f, 3.6f),
                CircuitAnnotation("ann_nm2", "MPPT -> NET-METER EXPORT BUS", 26f, 3.6f)
            )
        )
    }

    fun hybridSolarLfpBackupPanel(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_HYB_6S", customLabel = "6s1p 580W PV", x = 4f, y = 8f, numericParams = mapOf("seriesCount" to 6.0, "parallelStrings" to 1.0, "irradiance" to 920.0))
        val fuse = PlacedComponent("f1", "fuse", "F_HYB_20A", customLabel = "20A gPV", x = 10f, y = 6f, numericParams = mapOf("ratedCurrent" to 20.0))
        val mppt = PlacedComponent("mppt1", "mppt_controller", "HYB_MPPT", customLabel = "48V Hybrid MPPT", x = 16f, y = 7f, numericParams = mapOf("vOutTarget" to 51.2, "efficiency" to 97.5))
        val bms = PlacedComponent("bms1", "bms", "BMS_48V", customLabel = "16S 100A BMS", x = 22f, y = 6f, numericParams = mapOf("maxI" to 100.0))
        val iso = PlacedComponent("iso1", "isolator", "DC_SW_BAT", customLabel = "Battery Iso", x = 28f, y = 6f, numericParams = mapOf("closed" to 1.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_HYB_BUS", customLabel = "V_48V", x = 34f, y = 11f, rotationDeg = 90f)
        val crit = PlacedComponent("r1", "resistor", "CRIT_LOAD", customLabel = "Critical Backup", x = 40f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 6.0, "powerRating" to 600.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_HYB", customLabel = "Hybrid Scope", x = 46f, y = 10f)
        val gnd = PlacedComponent("gnd1", "ground", "HYB_GND", x = 16f, y = 17f)

        return CircuitProject(
            id = "tpl_hybrid_solar_lfp_backup",
            name = "Hybrid Solar + 48V LFP Critical Backup",
            description = "Load-shedding hybrid backup architecture: 6s1p rooftop PV array, 20A gPV fuse, 48V MPPT charger stage, 16S Smart BMS, isolator, metering, and critical backup bus.",
            folder = "Solar & Hybrid Systems",
            isTemplate = true,
            components = listOf(pv, fuse, mppt, bms, iso, vm, crit, osc, gnd),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "f1", "p1", waypoints = listOf(GridPoint(4f, 6f))),
                WireSegment("w2", "f1", "p2", "mppt1", "pv_p"),
                WireSegment("w3", "mppt1", "bat_p", "bms1", "p1"),
                WireSegment("w4", "bms1", "p2", "iso1", "p1"),
                WireSegment("w5", "iso1", "p2", "vm1", "p1", waypoints = listOf(GridPoint(34f, 6f))),
                WireSegment("w6", "iso1", "p2", "r1", "p1", waypoints = listOf(GridPoint(40f, 6f))),
                WireSegment("w7", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(4f, 16f))),
                WireSegment("w8", "mppt1", "gnd", "gnd1", "gnd"),
                WireSegment("w9", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(34f, 16f))),
                WireSegment("w10", "r1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(40f, 16f))),
                WireSegment("w11", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(46f, 16f))),
                WireSegment("w12", "mppt1", "pv_p", "osc1", "ch1", waypoints = listOf(GridPoint(13f, 6f), GridPoint(13f, 2f), GridPoint(44f, 2f))),
                WireSegment("w13", "r1", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(43f, 6f), GridPoint(43f, 11f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_hyb1", "PV 6s1p -> 48V HYBRID MPPT -> BMS", 4f, 3.6f),
                CircuitAnnotation("ann_hyb2", "ESSENTIAL / BACKUP LOAD BUS", 28f, 3.6f)
            )
        )
    }
}
