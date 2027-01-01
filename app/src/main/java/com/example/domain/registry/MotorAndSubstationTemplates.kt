package com.example.domain.registry

import com.example.domain.model.*

internal object MotorAndSubstationTemplates {

    fun all(): List<CircuitProject> = listOf(
        dolMotorStarterWithTimer(),
        starDeltaStarterWithTimer(),
        forwardReverseMotorTimerControl(),
        sequentialDualMotorTimerStartup(),
        pumpMotorAutoOffDelayTimer(),
        primarySubstation33To11Kv(),
        packageSubstation11KvTo400V(),
        dualIncomerSwitchgearBusCoupler(),
        substationEarthingLightningPanel(),
        faultProtectionRelayFeeder(),
        substation11KvFactorySolarNetMetering()
    )

    // ── Motor Circuits with Timers ──────────────────────────────────────────

    fun dolMotorStarterWithTimer(): CircuitProject {
        // Power Circuit: 230VAC -> MCB -> Contactor KM1 -> Overload OL1 -> 1ph Induction Motor
        val ac = PlacedComponent("ac1", "ac_voltage", "MAINS_230V", customLabel = "230V 50Hz", x = 3f, y = 5f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val mcb = PlacedComponent("cb1", "mcb", "MCB_20A", customLabel = "20A Motor CB", x = 8f, y = 3f, numericParams = mapOf("ratedCurrent" to 20.0, "closed" to 1.0))
        val km1 = PlacedComponent("km1", "contactor", "KM1_MAIN", customLabel = "Contactor KM1", x = 14f, y = 5f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val ol = PlacedComponent("ol1", "thermal_overload_relay", "OL1_10A", customLabel = "Overload 10A", x = 20f, y = 6f, numericParams = mapOf("ratedCurrent" to 10.0))
        val mot = PlacedComponent("m1", "motor_1ph_ind", "M1_PUMP", customLabel = "2.2kW Motor", x = 26f, y = 6f, numericParams = mapOf("ratedV" to 230.0, "ratedPowerW" to 2200.0, "ra" to 3.5, "kt" to 0.14, "loadTorque" to 0.25, "inertia" to 0.015))
        val tach = PlacedComponent("tach1", "tachometer", "RPM_M1", x = 31f, y = 5f)

        // Control Circuit: 24VDC -> Start PB -> Timer Relay KT1 (TON 12ms) -> KM1 Coil
        val vCtrl = PlacedComponent("vctrl", "dc_voltage", "CTRL_24V", customLabel = "24VDC Ctrl", x = 3f, y = 14f, numericParams = mapOf("voltage" to 24.0))
        val pbStart = PlacedComponent("pb1", "push_button", "PB_START", customLabel = "Start PB", x = 8f, y = 12f, numericParams = mapOf("pressed" to 1.0, "normallyClosed" to 0.0))
        val timer = PlacedComponent("kt1", "timer_relay", "KT1_TON", customLabel = "On-Delay 12ms", x = 14f, y = 13f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 200.0, "delaySec" to 0.012), stringParams = mapOf("mode" to "On-Delay (TON)"))

        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_DOL", x = 26f, y = 13f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_PWR", x = 22f, y = 10f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_CTRL", x = 9f, y = 18f)

        return CircuitProject(
            id = "tpl_motor_dol_timer",
            name = "DOL Motor Starter with On-Delay Timer (TON)",
            description = "Direct-On-Line (DOL) induction motor starter combining 230VAC power path (MCB -> KM1 Contactor -> Thermal Overload -> Motor) and 24VDC control circuit with On-Delay Timer Relay (KT1) delayed engagement.",
            folder = "Motor & Timers",
            isTemplate = true,
            components = listOf(ac, mcb, km1, ol, mot, tach, vCtrl, pbStart, timer, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "cb1", "p1"),
                WireSegment("w2", "cb1", "p2", "km1", "no", waypoints = listOf(GridPoint(16f, 3f))),
                WireSegment("w3", "km1", "com", "ol1", "p1"),
                WireSegment("w4", "ol1", "p2", "m1", "p1"),
                WireSegment("w5", "m1", "p1", "tach1", "in", waypoints = listOf(GridPoint(24f, 4f), GridPoint(29f, 4f))),
                WireSegment("w6", "ac1", "neg", "gnd1", "gnd"),
                WireSegment("w7", "m1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(28f, 9f))),
                WireSegment("w8", "vctrl", "pos", "pb1", "p1"),
                WireSegment("w9", "pb1", "p2", "kt1", "c1"),
                WireSegment("w10", "pb1", "p2", "kt1", "no", waypoints = listOf(GridPoint(10f, 10.8f), GridPoint(16f, 10.8f))),
                WireSegment("w11", "kt1", "com", "km1", "c1", waypoints = listOf(GridPoint(18f, 14f), GridPoint(18f, 8.5f), GridPoint(11f, 8.5f), GridPoint(11f, 4f))),
                WireSegment("w12", "vctrl", "neg", "gnd2", "gnd"),
                WireSegment("w13", "kt1", "c2", "gnd2", "gnd"),
                WireSegment("w14", "km1", "c2", "gnd2", "gnd", waypoints = listOf(GridPoint(12f, 7.5f), GridPoint(5f, 7.5f), GridPoint(5f, 17f))),
                WireSegment("w15", "km1", "c1", "osc1", "ch1", waypoints = listOf(GridPoint(11f, 4f), GridPoint(11f, 11.5f), GridPoint(22.5f, 11.5f), GridPoint(22.5f, 12f))),
                WireSegment("w16", "m1", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(23.5f, 6f), GridPoint(23.5f, 14f))),
                WireSegment("w17", "osc1", "gnd", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_dol1", "POWER: 230VAC -> MCB -> KM1 -> OVERLOAD -> MOTOR", 3f, 1.5f),
                CircuitAnnotation("ann_dol2", "CONTROL: 24VDC -> START PB -> TON TIMER -> KM1 COIL", 3f, 10.5f)
            )
        )
    }

    fun starDeltaStarterWithTimer(): CircuitProject {
        val v3p = PlacedComponent("v3p", "three_phase_source", "GRID_400V", customLabel = "400V 3φ 50Hz", x = 3f, y = 7f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))
        val cb1 = PlacedComponent("cb1", "mccb", "MCCB_L1", customLabel = "63A L1", x = 8f, y = 4f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))
        val cb2 = PlacedComponent("cb2", "mccb", "MCCB_L2", customLabel = "63A L2", x = 8f, y = 7f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))
        val cb3 = PlacedComponent("cb3", "mccb", "MCCB_L3", customLabel = "63A L3", x = 8f, y = 10f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))

        val yd = PlacedComponent("yd1", "star_delta_starter", "YD_STARTER", customLabel = "Y-Δ Stage", x = 14f, y = 4f, numericParams = mapOf("transitionSec" to 5.0, "closed" to 1.0))
        val mot = PlacedComponent("m3", "motor_3ph_ind", "M3_15KW", customLabel = "15kW 3φ Motor", x = 22f, y = 7f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 15000.0))
        val tach = PlacedComponent("tach1", "tachometer", "RPM_3PH", x = 28f, y = 6f)

        // Control: 24VDC -> Timer Relay (Y-Delta Transition 15ms) -> Delta Contactor Coil
        val vCtrl = PlacedComponent("vctrl", "dc_voltage", "CTRL_24V", customLabel = "24VDC Ctrl", x = 3f, y = 16f, numericParams = mapOf("voltage" to 24.0))
        val timer = PlacedComponent("kt1", "timer_relay", "KT_YD", customLabel = "Y-Δ Timer 15ms", x = 9f, y = 16f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 200.0, "delaySec" to 0.015), stringParams = mapOf("mode" to "Star-Delta (Y-Δ)"))
        val kmStar = PlacedComponent("km_y", "contactor", "KM_STAR", customLabel = "Star Contactor", x = 16f, y = 16f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val pilot = PlacedComponent("r_ind", "resistor", "STAR_LAMP", customLabel = "Y Active Ind.", x = 22f, y = 17f, numericParams = mapOf("resistance" to 480.0, "powerRating" to 5.0))

        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_YD", x = 29f, y = 14f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_3PH", x = 3f, y = 11f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_CTRL", x = 14f, y = 20f)

        return CircuitProject(
            id = "tpl_motor_star_delta_timer",
            name = "3-Phase Star-Delta Motor Starter with Timer",
            description = "Reduced-voltage 400V 3-Phase Star-Delta (Y-Δ) starter with 3-pole MCCB, Star-Delta transition timer relay (KT_YD) energizing Star Contactor during startup, and 15kW 3φ Induction Motor.",
            folder = "Motor & Timers",
            isTemplate = true,
            components = listOf(v3p, cb1, cb2, cb3, yd, mot, tach, vCtrl, timer, kmStar, pilot, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "cb1", "p1"),
                WireSegment("w3", "v3p", "l2", "cb2", "p1"),
                WireSegment("w4", "v3p", "l3", "cb3", "p1"),
                WireSegment("w5", "cb1", "p2", "yd1", "p1"),
                WireSegment("w6", "yd1", "p2", "m3", "l1"),
                WireSegment("w7", "cb2", "p2", "m3", "l2"),
                WireSegment("w8", "cb3", "p2", "m3", "l3"),
                WireSegment("w9", "m3", "l1", "tach1", "in"),
                WireSegment("w10", "vctrl", "pos", "kt1", "c1"),
                WireSegment("w11", "vctrl", "pos", "kt1", "no", waypoints = listOf(GridPoint(3f, 13.5f), GridPoint(11f, 13.5f))),
                WireSegment("w12", "kt1", "com", "km_y", "c1"),
                WireSegment("w13", "vctrl", "pos", "km_y", "no", waypoints = listOf(GridPoint(3f, 13.5f), GridPoint(18f, 13.5f))),
                WireSegment("w14", "km_y", "com", "r_ind", "p1"),
                WireSegment("w15", "vctrl", "neg", "gnd2", "gnd"),
                WireSegment("w16", "kt1", "c2", "gnd2", "gnd", waypoints = listOf(GridPoint(7f, 19f))),
                WireSegment("w17", "km_y", "c2", "gnd2", "gnd"),
                WireSegment("w18", "r_ind", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(24f, 19f))),
                WireSegment("w19", "yd1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(18.5f, 4f), GridPoint(18.5f, 11.5f), GridPoint(26f, 11.5f), GridPoint(26f, 13f))),
                WireSegment("w20", "cb2", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(18f, 7f), GridPoint(18f, 12.2f), GridPoint(25.5f, 12.2f), GridPoint(25.5f, 14f))),
                WireSegment("w21", "cb3", "p2", "osc1", "ch3", waypoints = listOf(GridPoint(17.5f, 10f), GridPoint(17.5f, 12.8f), GridPoint(25f, 12.8f), GridPoint(25f, 15f))),
                WireSegment("w22", "r_ind", "p1", "osc1", "ch4", waypoints = listOf(GridPoint(20f, 15.5f), GridPoint(31f, 15.5f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_yd1", "3-PHASE 400V POWER -> STAR-DELTA -> 15kW MOTOR", 3f, 1.5f),
                CircuitAnnotation("ann_yd2", "Y-Δ TRANSITION TIMER CONTROL (STAR RUN -> DELTA)", 3f, 13f)
            )
        )
    }

    fun forwardReverseMotorTimerControl(): CircuitProject {
        val vPwr = PlacedComponent("v48", "dc_voltage", "BUS_48V", customLabel = "48VDC Power", x = 3f, y = 6f, numericParams = mapOf("voltage" to 48.0))
        val kmFwd = PlacedComponent("km_f", "contactor", "KM_FWD", customLabel = "Forward KM", x = 11f, y = 4f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val kmRev = PlacedComponent("km_r", "contactor", "KM_REV", customLabel = "Reverse KM", x = 11f, y = 10f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val amm = PlacedComponent("a1", "ammeter_dc", "I_ARM", x = 18f, y = 6f)
        val mot = PlacedComponent("m1", "motor_dc", "M_HOIST", customLabel = "48V Hoist Motor", x = 24f, y = 6f, numericParams = mapOf("ratedV" to 48.0, "ra" to 1.5, "kt" to 0.12, "loadTorque" to 0.3, "inertia" to 0.012))
        val tach = PlacedComponent("tach1", "tachometer", "RPM_HOIST", x = 30f, y = 5f)

        // Control: 24VDC Selector (0=FWD, 1=REV) + Dwell Timer Relay
        val vCtrl = PlacedComponent("v24", "dc_voltage", "CTRL_24V", customLabel = "24VDC Ctrl", x = 3f, y = 16f, numericParams = mapOf("voltage" to 24.0))
        val sel = PlacedComponent("sel1", "switch_spdt", "FWD_REV_SEL", customLabel = "0=FWD / 1=REV", x = 8f, y = 16f, numericParams = mapOf("position" to 0.0))
        val timer = PlacedComponent("kt_rev", "timer_relay", "KT_DWELL", customLabel = "Dead-Time 10ms", x = 15f, y = 17f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 200.0, "delaySec" to 0.010), stringParams = mapOf("mode" to "On-Delay (TON)"))

        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_REV", x = 26f, y = 14f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_PWR", x = 20f, y = 11f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_CTRL", x = 11f, y = 21f)

        return CircuitProject(
            id = "tpl_motor_fwd_rev_timer",
            name = "Forward / Reverse Motor Starter with Interlock Timer",
            description = "Interlocked Forward/Reverse motor control circuit with 0=FWD / 1=REV selector switch and anti-plugging dead-time On-Delay timer relay protecting reversing contactors.",
            folder = "Motor & Timers",
            isTemplate = true,
            components = listOf(vPwr, kmFwd, kmRev, amm, mot, tach, vCtrl, sel, timer, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "v48", "pos", "km_f", "no", waypoints = listOf(GridPoint(3f, 2f), GridPoint(13f, 2f))),
                WireSegment("w2", "v48", "pos", "km_r", "no", waypoints = listOf(GridPoint(5.5f, 4f), GridPoint(5.5f, 8.5f), GridPoint(13f, 8.5f))),
                WireSegment("w3", "km_f", "com", "a1", "p1"),
                WireSegment("w4", "km_r", "com", "a1", "p1"),
                WireSegment("w5", "a1", "p2", "m1", "p1"),
                WireSegment("w6", "m1", "p1", "tach1", "in", waypoints = listOf(GridPoint(22f, 4f), GridPoint(28f, 4f))),
                WireSegment("w7", "v48", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 12f), GridPoint(20f, 12f))),
                WireSegment("w8", "m1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(26f, 10f))),
                WireSegment("w9", "v24", "pos", "sel1", "com"),
                WireSegment("w10", "sel1", "n1", "km_f", "c1"),
                WireSegment("w11", "sel1", "n2", "kt_rev", "c1"),
                WireSegment("w12", "sel1", "n2", "kt_rev", "no", waypoints = listOf(GridPoint(11.5f, 17f), GridPoint(11.5f, 15f), GridPoint(17f, 15f))),
                WireSegment("w13", "kt_rev", "com", "km_r", "c1", waypoints = listOf(GridPoint(18f, 18f), GridPoint(18f, 13f), GridPoint(7f, 13f), GridPoint(7f, 9f))),
                WireSegment("w14", "v24", "neg", "gnd2", "gnd"),
                WireSegment("w15", "km_f", "c2", "gnd2", "gnd", waypoints = listOf(GridPoint(8f, 5f), GridPoint(8f, 11.5f), GridPoint(4.5f, 11.5f), GridPoint(4.5f, 20f))),
                WireSegment("w16", "km_r", "c2", "gnd2", "gnd", waypoints = listOf(GridPoint(5.2f, 11f), GridPoint(5.2f, 20f))),
                WireSegment("w17", "kt_rev", "c2", "gnd2", "gnd"),
                WireSegment("w18", "m1", "p1", "osc1", "ch1", waypoints = listOf(GridPoint(22f, 13f))),
                WireSegment("w19", "km_f", "c1", "osc1", "ch2", waypoints = listOf(GridPoint(8f, 3f), GridPoint(8f, 1.5f), GridPoint(21f, 1.5f), GridPoint(21f, 15f))),
                WireSegment("w20", "osc1", "gnd", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_fr1", "REVERSING POWER STAGE (KM_FWD / KM_REV)", 4f, 1.5f),
                CircuitAnnotation("ann_fr2", "SELECTOR + DEAD-TIME INTERLOCK TIMER", 3f, 13.2f)
            )
        )
    }

    fun sequentialDualMotorTimerStartup(): CircuitProject {
        val v24 = PlacedComponent("v24", "dc_voltage", "BUS_24V", customLabel = "24V DC Bus", x = 3f, y = 8f, numericParams = mapOf("voltage" to 24.0))
        val swRun = PlacedComponent("sw1", "switch_spst", "RUN_SW", customLabel = "Master Start", x = 8f, y = 8f, numericParams = mapOf("closed" to 1.0))

        val km1 = PlacedComponent("km1", "contactor", "KM1_CONV1", customLabel = "Stage 1 KM", x = 14f, y = 4f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val m1 = PlacedComponent("m1", "motor_dc", "MOTOR_1", customLabel = "Conveyor 1", x = 21f, y = 4f, numericParams = mapOf("ratedV" to 24.0, "ra" to 2.0, "kt" to 0.1, "loadTorque" to 0.15))

        val kt = PlacedComponent("kt1", "timer_relay", "KT_SEQ", customLabel = "Delay 15ms", x = 14f, y = 12f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 200.0, "delaySec" to 0.015), stringParams = mapOf("mode" to "On-Delay (TON)"))
        val km2 = PlacedComponent("km2", "contactor", "KM2_CONV2", customLabel = "Stage 2 KM", x = 21f, y = 12f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val m2 = PlacedComponent("m2", "motor_dc", "MOTOR_2", customLabel = "Conveyor 2", x = 28f, y = 12f, numericParams = mapOf("ratedV" to 24.0, "ra" to 2.0, "kt" to 0.1, "loadTorque" to 0.15))

        val tach = PlacedComponent("tach1", "tachometer", "RPM_M2", x = 33f, y = 11f)
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_SEQ", x = 28f, y = 5f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_SYS", x = 18f, y = 18f)

        return CircuitProject(
            id = "tpl_motor_seq_timer",
            name = "Sequential Dual-Motor Startup with TON Timer",
            description = "Staggered industrial conveyor startup: Motor 1 starts at t=0ms via KM1 while On-Delay Timer KT_SEQ delays Motor 2 startup to t=15ms, cutting peak combined inrush current.",
            folder = "Motor & Timers",
            isTemplate = true,
            components = listOf(v24, swRun, km1, m1, kt, km2, m2, tach, osc, gnd1),
            wires = listOf(
                WireSegment("w1", "v24", "pos", "sw1", "p1"),
                WireSegment("w2", "sw1", "p2", "km1", "c1"),
                WireSegment("w3", "sw1", "p2", "km1", "no", waypoints = listOf(GridPoint(10.5f, 8f), GridPoint(10.5f, 2f), GridPoint(16f, 2f))),
                WireSegment("w4", "km1", "com", "m1", "p1"),
                WireSegment("w5", "sw1", "p2", "kt1", "c1"),
                WireSegment("w6", "sw1", "p2", "kt1", "no", waypoints = listOf(GridPoint(10f, 8.5f), GridPoint(16f, 8.5f))),
                WireSegment("w7", "kt1", "com", "km2", "c1"),
                WireSegment("w8", "sw1", "p2", "km2", "no", waypoints = listOf(GridPoint(10f, 8.5f), GridPoint(23f, 8.5f))),
                WireSegment("w9", "km2", "com", "m2", "p1"),
                WireSegment("w10", "m2", "p1", "tach1", "in", waypoints = listOf(GridPoint(26f, 10f), GridPoint(31f, 10f))),
                WireSegment("w11", "m1", "p1", "osc1", "ch1", waypoints = listOf(GridPoint(19f, 2f), GridPoint(26f, 2f))),
                WireSegment("w12", "m2", "p1", "osc1", "ch2", waypoints = listOf(GridPoint(26f, 6f))),
                WireSegment("w13", "v24", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 17f))),
                WireSegment("w14", "km1", "c2", "gnd1", "gnd", waypoints = listOf(GridPoint(11.5f, 5f), GridPoint(11.5f, 17f))),
                WireSegment("w15", "m1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(23.5f, 4f), GridPoint(23.5f, 17f))),
                WireSegment("w16", "kt1", "c2", "gnd1", "gnd", waypoints = listOf(GridPoint(12f, 17f))),
                WireSegment("w17", "km2", "c2", "gnd1", "gnd", waypoints = listOf(GridPoint(19f, 17f))),
                WireSegment("w18", "m2", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(30f, 17f))),
                WireSegment("w19", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(24.5f, 7f), GridPoint(24.5f, 17f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_sq1", "STAGE 1: CONVEYOR MOTOR 1 (t = 0ms)", 13f, 1.5f),
                CircuitAnnotation("ann_sq2", "STAGE 2: TON TIMER -> MOTOR 2 (t = 15ms)", 13f, 9.5f)
            )
        )
    }

    fun pumpMotorAutoOffDelayTimer(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "MAINS_230V", customLabel = "230V 50Hz", x = 3f, y = 5f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val mcb = PlacedComponent("cb1", "mcb", "MCB_16A", customLabel = "16A CB", x = 8f, y = 3f, numericParams = mapOf("ratedCurrent" to 16.0, "closed" to 1.0))
        val dol = PlacedComponent("dol1", "motor_starter_dol", "DOL_PUMP", customLabel = "DOL Starter", x = 13f, y = 3f, numericParams = mapOf("ratedCurrent" to 10.0, "closed" to 1.0))
        val km = PlacedComponent("km1", "contactor", "KM_PUMP", customLabel = "Pump KM", x = 18f, y = 5f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 150.0))
        val kwh = PlacedComponent("m1", "energy_meter", "KWH_PUMP", x = 24f, y = 6f)
        val pump = PlacedComponent("p1", "motor_1ph_ind", "SUMP_PUMP", customLabel = "1.5kW Pump", x = 29f, y = 6f, numericParams = mapOf("ratedV" to 230.0, "ratedPowerW" to 1500.0, "ra" to 4.0, "kt" to 0.12))

        val vCtrl = PlacedComponent("v24", "dc_voltage", "CTRL_24V", customLabel = "24VDC", x = 3f, y = 14f, numericParams = mapOf("voltage" to 24.0))
        val flt = PlacedComponent("sw1", "switch_spst", "FLOAT_SW", customLabel = "Tank Float", x = 8f, y = 14f, numericParams = mapOf("closed" to 1.0))
        val kt = PlacedComponent("kt_tof", "timer_relay", "KT_TOF", customLabel = "Off-Delay 20ms", x = 15f, y = 14f, numericParams = mapOf("coilVoltage" to 24.0, "coilResistance" to 200.0, "delaySec" to 0.020), stringParams = mapOf("mode" to "Off-Delay (TOF)"))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_PUMP", x = 28f, y = 13f)

        val gnd1 = PlacedComponent("gnd1", "ground", "GND_PWR", x = 24f, y = 11f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_CTRL", x = 11f, y = 18f)

        return CircuitProject(
            id = "tpl_motor_off_delay_pump",
            name = "Pump Motor with Off-Delay Run-On Timer (TOF)",
            description = "Automated tank/cooling water pump controlled by Float Switch and Off-Delay (TOF) Timer Relay keeping the pump running for a preset post-purge window after the float opens.",
            folder = "Motor & Timers",
            isTemplate = true,
            components = listOf(ac, mcb, dol, km, kwh, pump, vCtrl, flt, kt, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "cb1", "p1"),
                WireSegment("w2", "cb1", "p2", "dol1", "p1"),
                WireSegment("w3", "dol1", "p2", "km1", "no", waypoints = listOf(GridPoint(20f, 3f))),
                WireSegment("w4", "km1", "com", "m1", "p1"),
                WireSegment("w5", "m1", "p2", "p1", "p1"),
                WireSegment("w6", "ac1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 10f))),
                WireSegment("w7", "p1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(31f, 10f))),
                WireSegment("w8", "v24", "pos", "sw1", "p1"),
                WireSegment("w9", "sw1", "p2", "kt_tof", "c1"),
                WireSegment("w10", "v24", "pos", "kt_tof", "no", waypoints = listOf(GridPoint(3f, 11.5f), GridPoint(17f, 11.5f))),
                WireSegment("w11", "kt_tof", "com", "km1", "c1", waypoints = listOf(GridPoint(18f, 15f), GridPoint(18f, 9f), GridPoint(15f, 9f), GridPoint(15f, 4f))),
                WireSegment("w12", "v24", "neg", "gnd2", "gnd"),
                WireSegment("w13", "kt_tof", "c2", "gnd2", "gnd"),
                WireSegment("w14", "km1", "c2", "gnd2", "gnd", waypoints = listOf(GridPoint(14f, 6f), GridPoint(14f, 17f))),
                WireSegment("w15", "km1", "c1", "osc1", "ch1", waypoints = listOf(GridPoint(15.5f, 4f), GridPoint(15.5f, 8.2f), GridPoint(22f, 8.2f), GridPoint(22f, 12f))),
                WireSegment("w16", "p1", "p1", "osc1", "ch2"),
                WireSegment("w17", "osc1", "gnd", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_pm1", "230VAC PUMP FEED: MCB -> DOL -> KM -> kWh -> PUMP", 3f, 1.5f),
                CircuitAnnotation("ann_pm2", "FLOAT SWITCH + OFF-DELAY (TOF) RUN-ON TIMER", 3f, 11f)
            )
        )
    }

    // ── Substations & Switchgear ────────────────────────────────────────────

    fun primarySubstation33To11Kv(): CircuitProject {
        val grid = PlacedComponent("ac1", "ac_voltage", "GRID_33KV", customLabel = "33kV Incomer", x = 3f, y = 7f, numericParams = mapOf("amplitude" to 46669.0, "frequency" to 50.0))
        val la = PlacedComponent("la1", "lightning_arrester", "LA_33KV", customLabel = "33kV Arrester", x = 7f, y = 12f, rotationDeg = 90f, numericParams = mapOf("clampV" to 48000.0))
        val iso = PlacedComponent("iso1", "isolator", "ISO_33KV", customLabel = "33kV Isolator", x = 10f, y = 6f, numericParams = mapOf("closed" to 1.0))
        val vcb1 = PlacedComponent("vcb1", "vcb", "VCB_33KV", customLabel = "33kV VCB", x = 15f, y = 6f, numericParams = mapOf("ratedCurrent" to 1250.0, "closed" to 1.0))
        val pt = PlacedComponent("pt1", "pt_sensor", "PT_33KV", customLabel = "33kV/110V PT", x = 19f, y = 11f, numericParams = mapOf("primaryV" to 33000.0, "secondaryV" to 110.0))
        val vmPt = PlacedComponent("vm1", "voltmeter_digital", "V_110V_PT", x = 24f, y = 11f)
        val ct = PlacedComponent("ct1", "ct_sensor", "CT_400_5", customLabel = "CT 400:5A", x = 20f, y = 6f, numericParams = mapOf("ratio" to 80.0))
        val ocr = PlacedComponent("oc1", "overcurrent_relay", "REL_51", customLabel = "ANSI 50/51", x = 25f, y = 2f, numericParams = mapOf("pickupA" to 400.0, "closed" to 1.0))

        val tx = PlacedComponent("tx1", "xfmr_1ph", "TX_20MVA", customLabel = "33kV/11kV", x = 26f, y = 6f, numericParams = mapOf("primaryV" to 33000.0, "secondaryV" to 11000.0, "ratedPower" to 20000.0, "windingR" to 0.5))
        val swg = PlacedComponent("swg1", "switchgear", "SWG_11KV", customLabel = "11kV Cubicle", x = 31f, y = 6f, numericParams = mapOf("ratedV" to 11000.0, "closed" to 1.0))
        val vcb2 = PlacedComponent("vcb2", "vcb", "VCB_11KV", customLabel = "11kV Out VCB", x = 36f, y = 6f, numericParams = mapOf("ratedCurrent" to 1250.0, "closed" to 1.0))
        val load = PlacedComponent("rl1", "resistor", "FEEDER_11KV", customLabel = "11kV Load", x = 40f, y = 9f, rotationDeg = 90f, numericParams = mapOf("resistance" to 220.0, "powerRating" to 1000000.0))

        val ear1 = PlacedComponent("ear1", "earthing_sys", "EAR_GRID", x = 7f, y = 17f, numericParams = mapOf("earthR" to 0.5))
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_HV", x = 15f, y = 16f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_MV", x = 34f, y = 15f)

        return CircuitProject(
            id = "tpl_substation_33_11kv",
            name = "33kV / 11kV Primary Grid Substation & Protection",
            description = "Primary 33kV/11kV substation bay featuring ZnO Lightning Arrester, HV Isolator, 33kV VCB, PT (110V instrumentation), CT + ANSI 50/51 Overcurrent Relay, 20MVA Power Transformer, and 11kV Metal-Clad Switchgear.",
            folder = "Substations & Switchgear",
            isTemplate = true,
            components = listOf(grid, la, iso, vcb1, pt, vmPt, ct, ocr, tx, swg, vcb2, load, ear1, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "la1", "p1"),
                WireSegment("w2", "la1", "p2", "ear1", "gnd"),
                WireSegment("w3", "ac1", "pos", "iso1", "p1"),
                WireSegment("w4", "iso1", "p2", "vcb1", "p1"),
                WireSegment("w5", "vcb1", "p2", "pt1", "p1"),
                WireSegment("w6", "pt1", "s1", "vm1", "p1"),
                WireSegment("w7", "pt1", "s2", "gnd1", "gnd"),
                WireSegment("w8", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(26f, 15f))),
                WireSegment("w9", "pt1", "p2", "gnd1", "gnd"),
                WireSegment("w10", "vcb1", "p2", "ct1", "p1"),
                WireSegment("w11", "ct1", "s1", "oc1", "p1", waypoints = listOf(GridPoint(22f, 2f))),
                WireSegment("w12", "oc1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(27f, 3.5f), GridPoint(23f, 3.5f), GridPoint(23f, 15.5f), GridPoint(15f, 15.5f))),
                WireSegment("w13", "ct1", "s2", "gnd1", "gnd", waypoints = listOf(GridPoint(22.5f, 7f), GridPoint(22.5f, 14.5f), GridPoint(15f, 14.5f))),
                WireSegment("w14", "ct1", "p2", "tx1", "p1", waypoints = listOf(GridPoint(18f, 8.5f), GridPoint(23.5f, 8.5f), GridPoint(23.5f, 5f))),
                WireSegment("w15", "tx1", "s1", "swg1", "p1"),
                WireSegment("w16", "swg1", "p2", "vcb2", "p1"),
                WireSegment("w17", "vcb2", "p2", "rl1", "p1"),
                WireSegment("w18", "ac1", "neg", "gnd1", "gnd"),
                WireSegment("w19", "tx1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(25f, 7f), GridPoint(25f, 15f))),
                WireSegment("w20", "tx1", "s2", "gnd2", "gnd"),
                WireSegment("w21", "rl1", "p2", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_sub1", "33kV BAY: ARRESTER -> ISO -> VCB -> CT/PT -> 50/51", 4f, 1.2f),
                CircuitAnnotation("ann_sub2", "11kV SWITCHGEAR & OUTGOING VCB", 28f, 3.2f)
            )
        )
    }

    fun packageSubstation11KvTo400V(): CircuitProject {
        val mv = PlacedComponent("v3p", "three_phase_source", "GRID_11KV", customLabel = "11kV 3φ 50Hz", x = 3f, y = 8f, numericParams = mapOf("lineVoltageRms" to 11000.0, "frequency" to 50.0))
        val swg1 = PlacedComponent("swg1", "switchgear", "RMU_L1", customLabel = "11kV L1", x = 8f, y = 4f, numericParams = mapOf("ratedV" to 11000.0, "closed" to 1.0))
        val swg2 = PlacedComponent("swg2", "switchgear", "RMU_L2", customLabel = "11kV L2", x = 8f, y = 8f, numericParams = mapOf("ratedV" to 11000.0, "closed" to 1.0))
        val swg3 = PlacedComponent("swg3", "switchgear", "RMU_L3", customLabel = "11kV L3", x = 8f, y = 12f, numericParams = mapOf("ratedV" to 11000.0, "closed" to 1.0))

        val tx = PlacedComponent("tx3p", "xfmr_3ph", "TX_1000KVA", customLabel = "11kV/400V Dyn11", x = 14f, y = 8f, numericParams = mapOf("primaryV" to 11000.0, "secondaryV" to 400.0, "zPercent" to 5.0))
        val acb1 = PlacedComponent("acb1", "acb", "ACB_1600_A", customLabel = "1600A L1", x = 20f, y = 4f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val acb2 = PlacedComponent("acb2", "acb", "ACB_1600_B", customLabel = "1600A L2", x = 20f, y = 8f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val acb3 = PlacedComponent("acb3", "acb", "ACB_1600_C", customLabel = "1600A L3", x = 20f, y = 12f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))

        val spd = PlacedComponent("spd1", "spd", "LV_SPD_400V", x = 24f, y = 1f, rotationDeg = 90f, numericParams = mapOf("clampV" to 500.0))
        val mot = PlacedComponent("m3", "motor_3ph_ind", "PLANT_M3", customLabel = "45kW Motor", x = 33f, y = 5f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 45000.0))
        val rl1 = PlacedComponent("rl1", "resistor", "LV_L1", customLabel = "L1 10Ω", x = 27f, y = 10f, numericParams = mapOf("resistance" to 10.0, "powerRating" to 25000.0))
        val rl2 = PlacedComponent("rl2", "resistor", "LV_L2", customLabel = "L2 10Ω", x = 27f, y = 13f, numericParams = mapOf("resistance" to 10.0, "powerRating" to 25000.0))
        val rl3 = PlacedComponent("rl3", "resistor", "LV_L3", customLabel = "L3 10Ω", x = 27f, y = 16f, numericParams = mapOf("resistance" to 10.0, "powerRating" to 25000.0))

        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_PKG", x = 34f, y = 15f)
        val ear = PlacedComponent("ear1", "earthing_sys", "EAR_SUB", x = 24f, y = 19f, numericParams = mapOf("earthR" to 0.5))
        val gnd = PlacedComponent("gnd1", "ground", "GND_MV", x = 3f, y = 14f)

        return CircuitProject(
            id = "tpl_substation_11kv_400v",
            name = "11kV / 400V 3-Phase Package Substation & Switchgear",
            description = "Compact industrial 1000kVA Package Substation: 11kV RMU switchgear bays feeding an 11kV/400V Dyn11 3-phase transformer, 1600A LV Air Circuit Breaker lineup, LV SPD, and 45kW 3-phase industrial motor.",
            folder = "Substations & Switchgear",
            isTemplate = true,
            components = listOf(mv, swg1, swg2, swg3, tx, acb1, acb2, acb3, spd, mot, rl1, rl2, rl3, osc, ear, gnd),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "swg1", "p1"),
                WireSegment("w3", "v3p", "l2", "swg2", "p1"),
                WireSegment("w4", "v3p", "l3", "swg3", "p1"),
                WireSegment("w5", "swg1", "p2", "tx3p", "p1"),
                WireSegment("w6", "swg2", "p2", "tx3p", "p2"),
                WireSegment("w7", "swg3", "p2", "tx3p", "p3"),
                WireSegment("w8", "tx3p", "s1", "acb1", "p1"),
                WireSegment("w9", "tx3p", "s2", "acb2", "p1"),
                WireSegment("w10", "tx3p", "s3", "acb3", "p1"),
                WireSegment("w11", "acb1", "p2", "spd1", "p1", waypoints = listOf(GridPoint(22.5f, 4f), GridPoint(22.5f, -1f))),
                WireSegment("w12", "spd1", "p2", "ear1", "gnd"),
                WireSegment("w13", "acb1", "p2", "m3", "l1"),
                WireSegment("w14", "acb2", "p2", "m3", "l2", waypoints = listOf(GridPoint(23f, 8f), GridPoint(23f, 5f))),
                WireSegment("w15", "acb3", "p2", "m3", "l3", waypoints = listOf(GridPoint(23.5f, 12f), GridPoint(23.5f, 6f))),
                WireSegment("w16", "acb1", "p2", "rl1", "p1", waypoints = listOf(GridPoint(22.5f, 4f), GridPoint(22.5f, 10f))),
                WireSegment("w17", "acb2", "p2", "rl2", "p1", waypoints = listOf(GridPoint(23f, 8f), GridPoint(23f, 13f))),
                WireSegment("w18", "acb3", "p2", "rl3", "p1", waypoints = listOf(GridPoint(23.5f, 12f), GridPoint(23.5f, 16f))),
                WireSegment("w19", "rl1", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(29.5f, 10f), GridPoint(29.5f, 18f))),
                WireSegment("w20", "rl2", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(29.5f, 13f), GridPoint(29.5f, 18f))),
                WireSegment("w21", "rl3", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(29.5f, 16f), GridPoint(29.5f, 18f))),
                WireSegment("w22", "acb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(30f, 4f), GridPoint(30f, 14f))),
                WireSegment("w23", "acb2", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(23f, 8f), GridPoint(23f, 5f), GridPoint(30.5f, 5f), GridPoint(30.5f, 15f))),
                WireSegment("w24", "acb3", "p2", "osc1", "ch3", waypoints = listOf(GridPoint(23.5f, 12f), GridPoint(23.5f, 17f), GridPoint(31f, 17f), GridPoint(31f, 16f))),
                WireSegment("w25", "ear1", "gnd", "osc1", "ch4", waypoints = listOf(GridPoint(24f, 19.5f), GridPoint(36f, 19.5f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_pkg1", "11kV RMU SWITCHGEAR -> 1000kVA Dyn11 XFMR", 3f, 1.5f),
                CircuitAnnotation("ann_pkg2", "1600A LV ACB LINEUP -> 400V PLANT LOADS", 20f, 1.5f)
            )
        )
    }

    fun dualIncomerSwitchgearBusCoupler(): CircuitProject {
        val grid = PlacedComponent("grid1", "grid_connection", "TX_INCOMER_1", customLabel = "Xfmr Incomer 1", x = 3f, y = 5f, numericParams = mapOf("voltageRms" to 400.0, "frequency" to 50.0, "gridR" to 0.04))
        val acb1 = PlacedComponent("acb1", "acb", "ACB_INC1", customLabel = "2000A Incomer", x = 8f, y = 5f, numericParams = mapOf("ratedCurrent" to 2000.0, "closed" to 1.0))
        val rel87 = PlacedComponent("rel87", "diff_relay", "ANSI_87B", customLabel = "87B Diff Prot", x = 13f, y = 5f, numericParams = mapOf("pickupA" to 50.0, "closed" to 1.0))
        val busA = PlacedComponent("busA", "busbar", "BUS_SEC_A", customLabel = "Section A Bus", x = 18f, y = 5f, numericParams = mapOf("ampacity" to 2000.0))

        val coupler = PlacedComponent("bc1", "switchgear", "BUS_COUPLER", customLabel = "Bus Coupler", x = 18f, y = 10f, rotationDeg = 90f, numericParams = mapOf("ratedV" to 400.0, "closed" to 1.0))

        val gen = PlacedComponent("dg1", "diesel_generator", "GEN_INCOMER_2", customLabel = "1MVA Genset", x = 3f, y = 15f, numericParams = mapOf("ratedKva" to 1000.0, "voltage" to 400.0, "frequency" to 50.0, "enabled" to 0.0))
        val acb2 = PlacedComponent("acb2", "acb", "ACB_INC2", customLabel = "2000A Gen CB", x = 8f, y = 15f, numericParams = mapOf("ratedCurrent" to 2000.0, "closed" to 0.0))
        val rel51 = PlacedComponent("rel51", "overcurrent_relay", "ANSI_51G", customLabel = "51G Overcurr", x = 13f, y = 15f, numericParams = mapOf("pickupA" to 1600.0, "closed" to 1.0))
        val busB = PlacedComponent("busB", "busbar", "BUS_SEC_B", customLabel = "Section B Bus", x = 18f, y = 15f, numericParams = mapOf("ampacity" to 2000.0))

        val swgA = PlacedComponent("swgA", "switchgear", "FEEDER_A", customLabel = "Bay A1 MCCB", x = 29f, y = 5f, numericParams = mapOf("ratedV" to 400.0, "closed" to 1.0))
        val loadA = PlacedComponent("rlA", "resistor", "CRITICAL_A", customLabel = "Bus A 8Ω", x = 34f, y = 5f, numericParams = mapOf("resistance" to 8.0, "powerRating" to 50000.0))
        val swgB = PlacedComponent("swgB", "switchgear", "FEEDER_B", customLabel = "Bay B1 MCCB", x = 29f, y = 15f, numericParams = mapOf("ratedV" to 400.0, "closed" to 1.0))
        val loadB = PlacedComponent("rlB", "resistor", "GENERAL_B", customLabel = "Bus B 10Ω", x = 34f, y = 15f, numericParams = mapOf("resistance" to 10.0, "powerRating" to 40000.0))

        val uvov = PlacedComponent("uv1", "uv_ov_relay", "ANSI_27_59", customLabel = "27/59 Monitor", x = 24f, y = 5f, numericParams = mapOf("vMin" to 360.0, "vMax" to 440.0, "closed" to 1.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_SWG", x = 29f, y = 10f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_INC", x = 3f, y = 19f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_BAY", x = 38f, y = 10f)

        return CircuitProject(
            id = "tpl_switchgear_bus_coupler",
            name = "Dual-Incomer Switchgear Lineup with Bus-Coupler",
            description = "2-Incomer + Bus-Coupler industrial switchgear lineup: Transformer Incomer 1 (ACB + 87B Differential Relay) and Standby Generator Incomer 2 (ACB + 51G Relay) joined by a closed Bus-Coupler bay.",
            folder = "Substations & Switchgear",
            isTemplate = true,
            components = listOf(grid, acb1, rel87, busA, coupler, gen, acb2, rel51, busB, swgA, loadA, swgB, loadB, uvov, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "grid1", "pos", "acb1", "p1"),
                WireSegment("w2", "acb1", "p2", "rel87", "p1"),
                WireSegment("w3", "rel87", "p2", "busA", "b1"),
                WireSegment("w4", "busA", "b2", "bc1", "p1"),
                WireSegment("w5", "bc1", "p2", "busB", "b2"),
                WireSegment("w6", "dg1", "out", "acb2", "p1"),
                WireSegment("w7", "acb2", "p2", "rel51", "p1"),
                WireSegment("w8", "rel51", "p2", "busB", "b1"),
                WireSegment("w9", "busA", "b3", "uv1", "p1"),
                WireSegment("w10", "uv1", "p2", "swgA", "p1"),
                WireSegment("w11", "swgA", "p2", "rlA", "p1"),
                WireSegment("w12", "busB", "b3", "swgB", "p1"),
                WireSegment("w13", "swgB", "p2", "rlB", "p1"),
                WireSegment("w14", "busA", "b3", "osc1", "ch1", waypoints = listOf(GridPoint(20f, 9f))),
                WireSegment("w15", "busB", "b3", "osc1", "ch2", waypoints = listOf(GridPoint(20f, 11f))),
                WireSegment("w16", "grid1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(0.4f, 7f), GridPoint(0.4f, 18f))),
                WireSegment("w17", "dg1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(1f, 18f))),
                WireSegment("w18", "rlA", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(38f, 5f))),
                WireSegment("w19", "rlB", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(38f, 15f))),
                WireSegment("w20", "osc1", "gnd", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_swg1", "INCOMER 1 (87B) -> SECTION A <-> BUS-COUPLER <-> SECTION B", 3f, 1.5f),
                CircuitAnnotation("ann_swg2", "GEN INCOMER 2 (INTERLOCKED OPEN BY DEFAULT)", 3f, 18.2f)
            )
        )
    }

    fun substationEarthingLightningPanel(): CircuitProject {
        val src = PlacedComponent("v3p", "three_phase_source", "LV_BUS_400V", customLabel = "400V 3φ 50Hz", x = 3f, y = 8f, numericParams = mapOf("lineVoltageRms" to 400.0, "frequency" to 50.0))
        val spd1 = PlacedComponent("spd1", "spd", "SPD_L1_T12", customLabel = "Type 1/2 L1", x = 10f, y = 4f, numericParams = mapOf("clampV" to 500.0))
        val spd2 = PlacedComponent("spd2", "spd", "SPD_L2_T12", customLabel = "Type 1/2 L2", x = 10f, y = 8f, numericParams = mapOf("clampV" to 500.0))
        val spd3 = PlacedComponent("spd3", "spd", "SPD_L3_T12", customLabel = "Type 1/2 L3", x = 10f, y = 12f, numericParams = mapOf("clampV" to 500.0))

        val meb = PlacedComponent("meb1", "busbar", "MEB_COPPER", customLabel = "Main Earth Bar", x = 17f, y = 8f, numericParams = mapOf("ampacity" to 1200.0))
        val earMat = PlacedComponent("ear1", "earthing_sys", "EAR_MAT_05", customLabel = "Mat Grid 0.5Ω", x = 24f, y = 5f, numericParams = mapOf("earthR" to 0.5))
        val earRod = PlacedComponent("ear2", "earthing_sys", "EAR_ROD_12", customLabel = "Lightning Pit 1.2Ω", x = 24f, y = 11f, numericParams = mapOf("earthR" to 1.2))
        val earBody = PlacedComponent("ear3", "earthing_sys", "EAR_BODY_08", customLabel = "Body Earth 0.8Ω", x = 24f, y = 17f, numericParams = mapOf("earthR" to 0.8))

        val load = PlacedComponent("rl1", "resistor", "PROT_REF", customLabel = "100Ω Ref", x = 17f, y = 16f, numericParams = mapOf("resistance" to 100.0, "powerRating" to 5000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_EAR", x = 31f, y = 8f)
        val gnd = PlacedComponent("gnd1", "ground", "TRUE_EARTH", x = 3f, y = 14f)

        return CircuitProject(
            id = "tpl_substation_earthing_lightning",
            name = "Substation Earthing Grid & Lightning SPD Panel",
            description = "IEEE 80 / IEC 62305 earthing and surge protection topology: 400V 3-phase bus with Type 1/2 SPDs on L1-L3 bonded to a Main Earth Bar (MEB), parallel grid mat, lightning pit, and equipment body earth.",
            folder = "Substations & Switchgear",
            isTemplate = true,
            components = listOf(src, spd1, spd2, spd3, meb, earMat, earRod, earBody, load, osc, gnd),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "spd1", "p1"),
                WireSegment("w3", "v3p", "l2", "spd2", "p1"),
                WireSegment("w4", "v3p", "l3", "spd3", "p1"),
                WireSegment("w5", "spd1", "p2", "meb1", "b1"),
                WireSegment("w6", "spd2", "p2", "meb1", "b2"),
                WireSegment("w7", "spd3", "p2", "meb1", "b3"),
                WireSegment("w8", "meb1", "b1", "ear1", "gnd"),
                WireSegment("w9", "meb1", "b2", "ear2", "gnd"),
                WireSegment("w10", "meb1", "b3", "ear3", "gnd"),
                WireSegment("w11", "meb1", "b3", "rl1", "p1"),
                WireSegment("w12", "rl1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(17f, 19f), GridPoint(3f, 19f))),
                WireSegment("w13", "v3p", "l1", "osc1", "ch1", waypoints = listOf(GridPoint(6f, 1.5f), GridPoint(29f, 1.5f), GridPoint(29f, 7f))),
                WireSegment("w14", "meb1", "b2", "osc1", "ch2"),
                WireSegment("w15", "osc1", "gnd", "gnd1", "gnd", waypoints = listOf(GridPoint(31f, 20f), GridPoint(3f, 20f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_el1", "TYPE 1/2 SPD ARRAY -> MAIN EARTH BAR (MEB)", 3f, 1.5f),
                CircuitAnnotation("ann_el2", "IEEE 80 PARALLEL EARTHING GRID, PIT & BODY EARTH", 17f, 2.5f)
            )
        )
    }

    fun faultProtectionRelayFeeder(): CircuitProject {
        val mv = PlacedComponent("v3p", "three_phase_source", "GRID_11KV", customLabel = "11kV 3φ Source", x = 3f, y = 7f, numericParams = mapOf("lineVoltageRms" to 11000.0, "frequency" to 50.0))
        val tx = PlacedComponent("tx3p", "xfmr_3ph", "TX_1000KVA", customLabel = "1000kVA 5%Z", x = 10f, y = 7f, numericParams = mapOf("primaryV" to 11000.0, "secondaryV" to 400.0, "zPercent" to 5.0))
        val acb = PlacedComponent("acb1", "acb", "ACB_36KA", customLabel = "1600A 36kA", x = 17f, y = 4f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))
        val rel51 = PlacedComponent("rel51", "overcurrent_relay", "ANSI_50_51", customLabel = "50/51 Fault Relay", x = 23f, y = 4f, numericParams = mapOf("pickupA" to 1600.0, "closed" to 1.0))
        val rel87 = PlacedComponent("rel87", "diff_relay", "ANSI_87T", customLabel = "87T Diff Relay", x = 29f, y = 4f, numericParams = mapOf("pickupA" to 60.0, "closed" to 1.0))
        val uvov = PlacedComponent("uv1", "uv_ov_relay", "ANSI_27_59", customLabel = "27/59 Monitor", x = 23f, y = 10f, numericParams = mapOf("vMin" to 360.0, "vMax" to 440.0, "closed" to 1.0))
        val spd = PlacedComponent("spd1", "spd", "LV_SPD", customLabel = "SPD 400V", x = 17f, y = 12f, numericParams = mapOf("clampV" to 500.0))
        val load = PlacedComponent("rl1", "resistor", "FEEDER_LOAD", customLabel = "12Ω Fault Test", x = 35f, y = 6f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 30000.0))
        val ear = PlacedComponent("ear1", "earthing_sys", "EAR_SYS", customLabel = "Sub Earth 0.5Ω", x = 23f, y = 16f, numericParams = mapOf("earthR" to 0.5))
        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_FLT", x = 34f, y = 14f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_SRC", x = 3f, y = 13f)

        return CircuitProject(
            id = "tpl_substation_fault_relay_feeder",
            name = "11kV/400V Fault Protection & Relay Feeder",
            description = "Short-circuit protection coordination feeder pairing an 11kV/400V 1000kVA 5%Z transformer with a 36kA ACB, ANSI 50/51 Overcurrent Relay, 87T Differential Relay, 27/59 Voltage Monitor, SPD, and earthing pit.",
            folder = "Substations & Switchgear",
            isTemplate = true,
            components = listOf(mv, tx, acb, rel51, rel87, uvov, spd, load, ear, osc, gnd),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "tx3p", "p1"),
                WireSegment("w3", "v3p", "l2", "tx3p", "p2"),
                WireSegment("w4", "v3p", "l3", "tx3p", "p3"),
                WireSegment("w5", "tx3p", "s1", "acb1", "p1"),
                WireSegment("w6", "acb1", "p2", "rel51", "p1"),
                WireSegment("w7", "rel51", "p2", "rel87", "p1"),
                WireSegment("w8", "rel87", "p2", "rl1", "p1"),
                WireSegment("w9", "tx3p", "s2", "uv1", "p1"),
                WireSegment("w10", "tx3p", "s3", "spd1", "p1"),
                WireSegment("w11", "spd1", "p2", "ear1", "gnd"),
                WireSegment("w12", "rl1", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(38f, 6f), GridPoint(38f, 18f), GridPoint(23f, 18f))),
                WireSegment("w13", "acb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(20f, 12.5f), GridPoint(31f, 12.5f))),
                WireSegment("w14", "rel51", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(26f, 13.5f), GridPoint(31f, 13.5f))),
                WireSegment("w15", "uv1", "p2", "osc1", "ch3"),
                WireSegment("w16", "ear1", "gnd", "osc1", "ch4")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_fl1", "11kV/400V 1000kVA 5%Z -> 36kA ACB -> 50/51 & 87T", 3f, 1.5f),
                CircuitAnnotation("ann_fl2", "IEC 60909 SHORT-CIRCUIT & EARTHING COORDINATION", 15f, 18.2f)
            )
        )
    }

    fun substation11KvFactorySolarNetMetering(): CircuitProject {
        val mv = PlacedComponent("v3p", "three_phase_source", "GRID_11KV", customLabel = "11kV 3φ Grid", x = 3f, y = 7f, numericParams = mapOf("lineVoltageRms" to 11000.0, "frequency" to 50.0))
        val la = PlacedComponent("la1", "lightning_arrester", "LA_11KV", customLabel = "11kV ZnO LA", x = 6f, y = 3f, numericParams = mapOf("clampV" to 12000.0))
        val vcb = PlacedComponent("vcb1", "vcb", "VCB_11KV", customLabel = "11kV 630A 25kA VCB", x = 10f, y = 5f, numericParams = mapOf("ratedCurrent" to 630.0, "closed" to 1.0))
        val tx = PlacedComponent("tx3p", "xfmr_3ph", "TX_1000KVA", customLabel = "1000kVA Dyn11 5%", x = 17f, y = 7f, numericParams = mapOf("primaryV" to 11000.0, "secondaryV" to 400.0, "zPercent" to 5.0))
        val netm = PlacedComponent("netm1", "bidirectional_meter", "NET_METER", customLabel = "0.2S Net Meter", x = 24f, y = 5f)
        val acb = PlacedComponent("acb1", "acb", "ACB_1600A", customLabel = "1600A 50kA Incomer", x = 29f, y = 5f, numericParams = mapOf("ratedCurrent" to 1600.0, "closed" to 1.0))

        val pv = PlacedComponent("pv1", "pv_array", "PV_500KWP", customLabel = "500kWp Array", x = 21f, y = 14f, numericParams = mapOf("seriesCount" to 18.0, "parallelStrings" to 48.0, "irradiance" to 1000.0))
        val inv = PlacedComponent("inv1", "solar_ongrid_3ph", "GTI_500KW", customLabel = "500kW 3φ Inverter", x = 27f, y = 14f, numericParams = mapOf("ratedKw" to 500.0, "acVll" to 400.0, "efficiency" to 98.6))
        val cbPv = PlacedComponent("cb_pv", "mccb", "MCCB_800A", customLabel = "800A Solar Feeder", x = 33f, y = 14f, numericParams = mapOf("ratedCurrent" to 800.0, "closed" to 1.0))

        val pfi = PlacedComponent("pfi1", "capacitor", "APFC_300KVAR", customLabel = "300 kVAR PFI", x = 35f, y = 5f, numericParams = mapOf("capacitance" to 0.002))
        val load = PlacedComponent("rl1", "resistor", "FACTORY_LOAD", customLabel = "400V 600kW Plant", x = 41f, y = 7f, numericParams = mapOf("resistance" to 0.27, "powerRating" to 600000.0))
        val ear = PlacedComponent("ear1", "earthing_sys", "SUB_EARTH", customLabel = "Earth Mesh 0.8Ω", x = 17f, y = 18f, numericParams = mapOf("earthR" to 0.8))
        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_SUB", x = 39f, y = 15f)
        val gnd = PlacedComponent("gnd1", "ground", "GND_SRC", x = 3f, y = 12f)

        return CircuitProject(
            id = "tpl_substation_11kv_net_metering",
            name = "11kV Factory Substation with Solar Net-Metering & VCB",
            description = "Industrial 11kV/400V 1000kVA Dyn11 factory substation featuring 11kV VCB, 0.2S Class bidirectional net-metering, 1600A LT ACB, 500kWp rooftop solar PV string inverter, 300kVAR APFC, and substation earthing mesh.",
            folder = "Substations & Switchgear",
            isTemplate = true,
            components = listOf(mv, la, vcb, tx, netm, acb, pv, inv, cbPv, pfi, load, ear, osc, gnd),
            wires = listOf(
                WireSegment("w1", "v3p", "n", "gnd1", "gnd"),
                WireSegment("w2", "v3p", "l1", "la1", "p1"),
                WireSegment("w3", "la1", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(6f, 18f))),
                WireSegment("w4", "v3p", "l1", "vcb1", "p1"),
                WireSegment("w5", "vcb1", "p2", "tx3p", "p1"),
                WireSegment("w6", "v3p", "l2", "tx3p", "p2"),
                WireSegment("w7", "v3p", "l3", "tx3p", "p3"),
                WireSegment("w8", "tx3p", "s1", "netm1", "p1"),
                WireSegment("w9", "netm1", "p2", "acb1", "p1"),
                WireSegment("w10", "acb1", "p2", "pfi1", "p1"),
                WireSegment("w11", "pfi1", "p2", "rl1", "p1"),
                WireSegment("w12", "pv1", "pos", "inv1", "dcp"),
                WireSegment("w13", "pv1", "neg", "inv1", "dcn"),
                WireSegment("w14", "inv1", "u", "cb_pv", "p1"),
                WireSegment("w15", "cb_pv", "p2", "acb1", "p2", waypoints = listOf(GridPoint(33f, 10f), GridPoint(32f, 10f), GridPoint(32f, 5f))),
                WireSegment("w16", "rl1", "p2", "ear1", "gnd", waypoints = listOf(GridPoint(44f, 7f), GridPoint(44f, 18f))),
                WireSegment("w17", "acb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(32f, 5f), GridPoint(32f, 12f), GridPoint(38f, 12f))),
                WireSegment("w18", "inv1", "u", "osc1", "ch2", waypoints = listOf(GridPoint(30f, 16f))),
                WireSegment("w19", "tx3p", "s2", "osc1", "ch3", waypoints = listOf(GridPoint(20f, 12f), GridPoint(37f, 12f))),
                WireSegment("w20", "ear1", "gnd", "osc1", "ch4")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_sub1", "11kV GRID -> 11kV VCB -> 1000kVA DYN11 TRANSFORMER -> 1600A ACB", 3f, 1.5f),
                CircuitAnnotation("ann_sub2", "500kWp ROOFTOP SOLAR PV + 3-PHASE INVERTER TIED TO LT BUS", 21f, 12.5f),
                CircuitAnnotation("ann_sub3", "BI-DIRECTIONAL NET METERING & SUBSTATION EARTH PIT MESH < 1Ω", 15f, 20f)
            )
        )
    }
}
