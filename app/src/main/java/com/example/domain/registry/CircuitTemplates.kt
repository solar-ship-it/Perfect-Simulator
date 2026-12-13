package com.example.domain.registry

import com.example.domain.model.*

object CircuitTemplates {

    fun getAllTemplates(): List<CircuitProject> = listOf(
        // Regular & Everyday Circuits
        rcLowPassFilter(),
        voltageDividerPot(),
        wheatstoneBridgeSensor(),
        zenerRegulatorLed(),
        npnTransistorLedDriver(),
        rlcSeriesResonance(),
        fullWaveBridgeRectifier(),
        regulated7805LinearPsu(),
        // Power Electronics, Machines, Analog, Digital & Complex Systems
        mosfetPwmSwitch(),
        opampNonInvertingAmp(),
        dcDcConverterLab(),
        boostBuckDualRail(),
        inverterAcLoadLab(),
        dcMotorDrive(),
        relayMotorStarter(),
        threePhaseVfdMotor(),
        solarBatterySystem(),
        solarHybridAcMicrogrid(),
        solarOnGridSystem(),
        solarOffGridSystem(),
        solarHybridSystem(),
        solarNetMeteringDiagram(),
        threePhaseHybridSolarSystem(),
        bessContainerUtilitySystem(),
        bessCabinetCommercialSystem(),
        bessBatteryBankMicrogrid(),
        bbtFactoryDistribution(),
        bbtVerticalRiserSystem(),
        digitalHalfAdderLab(),
        digitalFullAdderCounter()
    ) + HouseAndBoardTemplates.all() + MotorAndSubstationTemplates.all() + PanelsAndBatteryTemplates.all()

    fun rcLowPassFilter(): CircuitProject {
        val v1 = PlacedComponent("v1", "ac_voltage", "VAC1", x = 4f, y = 8f, numericParams = mapOf("amplitude" to 10.0, "frequency" to 50.0, "phaseDeg" to 0.0, "dcOffset" to 0.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 10f, y = 4f, numericParams = mapOf("resistance" to 1000.0, "powerRating" to 1.0))
        val c1 = PlacedComponent("c1", "capacitor", "C1", x = 15f, y = 8f, rotationDeg = 90f, numericParams = mapOf("capacitance" to 10e-6, "voltageRating" to 50.0, "esr" to 0.05, "leakageR" to 1e8, "initialV" to 0.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 10f, y = 13f)
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC1", x = 20f, y = 8f)
        return CircuitProject(
            id = "tpl_rc_lpf",
            name = "RC Low-Pass Filter & Bode",
            description = "1kΩ + 10µF RC filter (fc ≈ 15.9 Hz) ready for Transient & AC Bode sweep.",
            folder = "Analog & Filters",
            isTemplate = true,
            components = listOf(v1, r1, c1, g1, osc),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "c1", "p1"),
                WireSegment("w3", "v1", "neg", "g1", "gnd"),
                WireSegment("w4", "c1", "p2", "g1", "gnd"),
                WireSegment("w5", "v1", "pos", "osc1", "ch1"),
                WireSegment("w6", "c1", "p1", "osc1", "ch2"),
                WireSegment("w7", "g1", "gnd", "osc1", "gnd", waypoints = listOf(GridPoint(10f, 12f), GridPoint(20f, 12f)))
            )
        )
    }

    fun fullWaveBridgeRectifier(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "VAC1", x = 4f, y = 8f, numericParams = mapOf("amplitude" to 16.0, "frequency" to 50.0))
        val br = PlacedComponent("br1", "bridge_rectifier_ic", "BR1", x = 11f, y = 8f, numericParams = mapOf("vf" to 0.7, "ron" to 0.1))
        val c1 = PlacedComponent("c1", "polarized_capacitor", "CE1", x = 17f, y = 8f, rotationDeg = 90f, numericParams = mapOf("capacitance" to 470e-6, "voltageRating" to 35.0, "esr" to 0.1, "leakageR" to 1e6, "initialV" to 0.0))
        val r1 = PlacedComponent("r1", "resistor", "RL1", x = 21f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 220.0, "powerRating" to 5.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 17f, y = 13f)
        return CircuitProject(
            id = "tpl_bridge_rect",
            name = "Full-Wave Bridge Rectifier",
            description = "AC 16Vpk -> 4-diode bridge rectifier with 470µF smoothing capacitor and 220Ω load.",
            folder = "Power Electronics",
            isTemplate = true,
            components = listOf(ac, br, c1, r1, g1),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "br1", "ac1"),
                WireSegment("w2", "ac1", "neg", "br1", "ac2"),
                WireSegment("w3", "br1", "pos", "c1", "pos"),
                WireSegment("w4", "c1", "pos", "r1", "p1"),
                WireSegment("w5", "br1", "neg", "g1", "gnd"),
                WireSegment("w6", "c1", "neg", "g1", "gnd"),
                WireSegment("w7", "r1", "p2", "g1", "gnd")
            )
        )
    }

    fun zenerRegulatorLed(): CircuitProject {
        val v1 = PlacedComponent("v1", "dc_voltage", "V1", x = 4f, y = 8f, numericParams = mapOf("voltage" to 12.0, "internalR" to 0.01))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 9f, y = 5f, numericParams = mapOf("resistance" to 220.0, "powerRating" to 1.0))
        val dz = PlacedComponent("dz1", "zener_diode", "DZ1", x = 14f, y = 8f, rotationDeg = -90f, numericParams = mapOf("vz" to 5.1, "vf" to 0.7, "rz" to 2.0))
        val r2 = PlacedComponent("r2", "resistor", "R2", x = 18f, y = 5f, numericParams = mapOf("resistance" to 180.0, "powerRating" to 0.5))
        val led = PlacedComponent("led1", "led", "LED1", x = 22f, y = 8f, rotationDeg = 90f, numericParams = mapOf("vf" to 2.1, "maxCurrent" to 0.03), stringParams = mapOf("color" to "Green"))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 14f, y = 13f)
        return CircuitProject(
            id = "tpl_zener_led",
            name = "5.1V Zener Regulator + LED",
            description = "12V DC regulated to 5.1V via Zener diode driving a current-limited indicator LED.",
            folder = "Analog & Semiconductors",
            isTemplate = true,
            components = listOf(v1, r1, dz, r2, led, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "dz1", "cathode"),
                WireSegment("w3", "dz1", "cathode", "r2", "p1"),
                WireSegment("w4", "r2", "p2", "led1", "anode"),
                WireSegment("w5", "v1", "neg", "g1", "gnd"),
                WireSegment("w6", "dz1", "anode", "g1", "gnd"),
                WireSegment("w7", "led1", "cathode", "g1", "gnd")
            )
        )
    }

    fun mosfetPwmSwitch(): CircuitProject {
        val vdd = PlacedComponent("vdd", "dc_voltage", "VDD", x = 16f, y = 4f, numericParams = mapOf("voltage" to 24.0))
        val rLoad = PlacedComponent("rl", "resistor", "RL", x = 16f, y = 7f, rotationDeg = 90f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 60.0))
        val mos = PlacedComponent("m1", "mosfet_n", "M1", x = 15f, y = 11f, numericParams = mapOf("vth" to 3.0, "rdsOn" to 0.02))
        val pwm = PlacedComponent("vp", "pulse_source", "PWM1", x = 5f, y = 11f, numericParams = mapOf("vHigh" to 10.0, "vLow" to 0.0, "frequency" to 100.0, "duty" to 60.0))
        val rg = PlacedComponent("rg", "resistor", "RG", x = 10f, y = 11f, numericParams = mapOf("resistance" to 100.0, "powerRating" to 0.5))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 12f, y = 15f)
        return CircuitProject(
            id = "tpl_mosfet_pwm",
            name = "MOSFET PWM Low-Side Driver",
            description = "100Hz 60%-duty PWM gate drive switching 24V 12Ω power load through N-MOSFET.",
            folder = "Power Electronics",
            isTemplate = true,
            components = listOf(vdd, rLoad, mos, pwm, rg, g1),
            wires = listOf(
                WireSegment("w1", "vdd", "pos", "rl", "p1"),
                WireSegment("w2", "rl", "p2", "m1", "c_d"),
                WireSegment("w3", "vp", "pos", "rg", "p1"),
                WireSegment("w4", "rg", "p2", "m1", "b_g"),
                WireSegment("w5", "m1", "e_s", "g1", "gnd"),
                WireSegment("w6", "vdd", "neg", "g1", "gnd"),
                WireSegment("w7", "vp", "neg", "g1", "gnd")
            )
        )
    }

    fun dcMotorDrive(): CircuitProject {
        val bat = PlacedComponent("bat", "dc_voltage", "V24", x = 5f, y = 8f, numericParams = mapOf("voltage" to 24.0))
        val sw = PlacedComponent("sw", "switch_spst", "SW1", x = 10f, y = 5f, numericParams = mapOf("closed" to 1.0, "ron" to 0.01))
        val amp = PlacedComponent("a1", "ammeter_dc", "A1", x = 15f, y = 5f)
        val mot = PlacedComponent("m1", "motor_dc", "MDC1", x = 20f, y = 8f, rotationDeg = 90f, numericParams = mapOf("ratedV" to 24.0, "ra" to 1.2, "kt" to 0.1, "loadTorque" to 0.15, "inertia" to 0.015))
        val tac = PlacedComponent("t1", "tachometer", "RPM1", x = 24f, y = 8f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 12f, y = 13f)
        return CircuitProject(
            id = "tpl_dc_motor",
            name = "24V DC Motor & Tachometer",
            description = "Armature back-EMF transient simulation showing startup inrush, torque, and RPM ramp.",
            folder = "Electrical Machines",
            isTemplate = true,
            components = listOf(bat, sw, amp, mot, tac, g1),
            wires = listOf(
                WireSegment("w1", "bat", "pos", "sw", "p1"),
                WireSegment("w2", "sw", "p2", "a1", "p1"),
                WireSegment("w3", "a1", "p2", "m1", "p1"),
                WireSegment("w4", "m1", "p1", "t1", "in"),
                WireSegment("w5", "bat", "neg", "g1", "gnd"),
                WireSegment("w6", "m1", "p2", "g1", "gnd")
            )
        )
    }

    fun solarBatterySystem(): CircuitProject {
        val pv = PlacedComponent("pv1", "solar_pv_source", "PV1", x = 5f, y = 8f, numericParams = mapOf("voc" to 42.0, "isc" to 9.5, "irradiance" to 950.0, "tempC" to 28.0))
        val mppt = PlacedComponent("mppt1", "mppt_controller", "MPPT1", x = 12f, y = 7f, numericParams = mapOf("vOutTarget" to 24.0, "efficiency" to 98.0))
        val load = PlacedComponent("rl", "resistor", "LOAD1", x = 19f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 24.0, "powerRating" to 100.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 12f, y = 13f)
        return CircuitProject(
            id = "tpl_solar_mppt",
            name = "Solar PV + MPPT DC Microgrid",
            description = "42V solar panel feeding MPPT converter into 24Ω DC microgrid load.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(pv, mppt, load, g1),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "mppt1", "pv_p"),
                WireSegment("w2", "mppt1", "bat_p", "rl", "p1"),
                WireSegment("w3", "pv1", "neg", "g1", "gnd"),
                WireSegment("w4", "mppt1", "gnd", "g1", "gnd"),
                WireSegment("w5", "rl", "p2", "g1", "gnd")
            )
        )
    }

    fun digitalHalfAdderLab(): CircuitProject {
        val inA = PlacedComponent("inA", "digital_io", "A_IN", x = 4f, y = 5f, numericParams = mapOf("state" to 1.0, "vcc" to 5.0))
        val clkB = PlacedComponent("clkB", "clock_gen", "B_CLK", x = 4f, y = 10f, numericParams = mapOf("frequency" to 4.0, "vcc" to 5.0))
        val xorG = PlacedComponent("xor1", "xor_gate", "U1_XOR", x = 12f, y = 6f, numericParams = mapOf("vcc" to 5.0))
        val andG = PlacedComponent("and1", "and_gate", "U2_AND", x = 12f, y = 11f, numericParams = mapOf("vcc" to 5.0))
        val la = PlacedComponent("la1", "logic_analyzer", "LA1", x = 20f, y = 8f)
        return CircuitProject(
            id = "tpl_half_adder",
            name = "Digital Half-Adder Logic Lab",
            description = "XOR + AND half-adder driven by Digital Input A and Clock B, monitored on Logic Analyzer.",
            folder = "Digital Electronics",
            isTemplate = true,
            components = listOf(inA, clkB, xorG, andG, la),
            wires = listOf(
                WireSegment("w1", "inA", "out", "xor1", "a"),
                WireSegment("w2", "inA", "out", "and1", "a", waypoints = listOf(GridPoint(8.5f, 5f), GridPoint(8.5f, 10f))),
                WireSegment("w3", "clkB", "clk", "xor1", "b", waypoints = listOf(GridPoint(7.5f, 10f), GridPoint(7.5f, 7f))),
                WireSegment("w4", "clkB", "clk", "and1", "b"),
                WireSegment("w5", "xor1", "y", "la1", "d0"),
                WireSegment("w6", "and1", "y", "la1", "d1"),
                WireSegment("w7", "clkB", "clk", "la1", "d2", waypoints = listOf(GridPoint(7.5f, 10f), GridPoint(7.5f, 14f), GridPoint(16.5f, 14f), GridPoint(16.5f, 9f)))
            )
        )
    }

    fun dcDcConverterLab(): CircuitProject {
        val vin = PlacedComponent("vin1", "dc_voltage", "VIN", x = 4f, y = 8f, numericParams = mapOf("voltage" to 24.0, "internalR" to 0.01))
        val buck = PlacedComponent("buck1", "buck_converter", "BUCK1", x = 11f, y = 7f, numericParams = mapOf("duty" to 50.0, "fsw" to 50.0, "efficiency" to 95.0))
        val rl = PlacedComponent("rl1", "resistor", "RL1", x = 18f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 50.0))
        val dmm = PlacedComponent("vm1", "voltmeter_digital", "VOUT", x = 22f, y = 8f, rotationDeg = 90f)
        val gnd = PlacedComponent("g1", "ground", "GND1", x = 11f, y = 13f)
        return CircuitProject(
            id = "tpl_dcdc_buck",
            name = "24V->12V DC-DC Buck Converter",
            description = "50% duty synchronous buck converter stepping 24V DC down to 12V DC across 12Ω load.",
            folder = "Power Electronics",
            isTemplate = true,
            components = listOf(vin, buck, rl, dmm, gnd),
            wires = listOf(
                WireSegment("w1", "vin1", "pos", "buck1", "vin"),
                WireSegment("w2", "buck1", "vout", "rl1", "p1"),
                WireSegment("w3", "buck1", "vout", "vm1", "p1", waypoints = listOf(GridPoint(15f, 6f), GridPoint(15f, 4f), GridPoint(22f, 4f))),
                WireSegment("w4", "vin1", "neg", "g1", "gnd"),
                WireSegment("w5", "buck1", "gnd", "g1", "gnd"),
                WireSegment("w6", "rl1", "p2", "g1", "gnd"),
                WireSegment("w7", "vm1", "p2", "g1", "gnd", waypoints = listOf(GridPoint(22f, 12f)))
            )
        )
    }

    fun inverterAcLoadLab(): CircuitProject {
        val vdc = PlacedComponent("bat1", "battery_bank", "DCBUS", x = 4f, y = 8f, numericParams = mapOf("nominalV" to 48.0, "capacityAh" to 100.0, "internalR" to 0.01, "socPercent" to 90.0))
        val inv = PlacedComponent("inv1", "offgrid_inverter", "INV1", x = 11f, y = 8f, numericParams = mapOf("acVrms" to 230.0, "frequency" to 50.0))
        val load = PlacedComponent("rl1", "resistor", "AC_LOAD", x = 18f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 100.0, "powerRating" to 1000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC1", x = 22f, y = 8f)
        val gnd = PlacedComponent("g1", "ground", "GND1", x = 11f, y = 13f)
        return CircuitProject(
            id = "tpl_inverter_ac",
            name = "48V DC to 230V AC Pure-Sine Inverter",
            description = "Off-grid DC-AC inverter converting 48VDC battery bus into 230Vrms 50Hz AC output.",
            folder = "Power Electronics",
            isTemplate = true,
            components = listOf(vdc, inv, load, osc, gnd),
            wires = listOf(
                WireSegment("w1", "bat1", "pos", "inv1", "dcp"),
                WireSegment("w2", "bat1", "neg", "inv1", "dcn"),
                WireSegment("w3", "inv1", "dcn", "g1", "gnd"),
                WireSegment("w4", "inv1", "ac1", "rl1", "p1"),
                WireSegment("w5", "inv1", "ac2", "rl1", "p2"),
                WireSegment("w6", "inv1", "ac2", "g1", "gnd"),
                WireSegment("w7", "inv1", "ac1", "osc1", "ch1"),
                WireSegment("w8", "bat1", "pos", "osc1", "ch2", waypoints = listOf(GridPoint(4f, 3.5f), GridPoint(19.5f, 3.5f), GridPoint(19.5f, 9f))),
                WireSegment("w9", "g1", "gnd", "osc1", "gnd", waypoints = listOf(GridPoint(11f, 12f), GridPoint(22f, 12f)))
            )
        )
    }

    fun voltageDividerPot(): CircuitProject {
        val v1 = PlacedComponent("v1", "dc_voltage", "V1", x = 4f, y = 8f, numericParams = mapOf("voltage" to 12.0, "internalR" to 0.01))
        val pot = PlacedComponent("pot1", "potentiometer", "POT1", x = 11f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 10000.0, "wiperPos" to 50.0))
        val rl = PlacedComponent("rl1", "resistor", "RL1", x = 18f, y = 9f, rotationDeg = 90f, numericParams = mapOf("resistance" to 100000.0, "powerRating" to 0.5))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "VOUT", x = 22f, y = 9f, rotationDeg = 90f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 11f, y = 14f)
        return CircuitProject(
            id = "tpl_voltage_divider_pot",
            name = "Potentiometer Voltage Divider",
            description = "Regular 12V adjustable potentiometer divider with high-Z load and live voltmeter.",
            folder = "DC & Basics",
            isTemplate = true,
            components = listOf(v1, pot, rl, vm, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "pot1", "p1"),
                WireSegment("w2", "pot1", "wiper", "rl1", "p1"),
                WireSegment("w3", "pot1", "wiper", "vm1", "p1", waypoints = listOf(GridPoint(15f, 8f), GridPoint(15f, 5f), GridPoint(22f, 5f))),
                WireSegment("w4", "v1", "neg", "g1", "gnd"),
                WireSegment("w5", "pot1", "p2", "g1", "gnd"),
                WireSegment("w6", "rl1", "p2", "g1", "gnd"),
                WireSegment("w7", "vm1", "p2", "g1", "gnd", waypoints = listOf(GridPoint(22f, 13f)))
            )
        )
    }

    fun wheatstoneBridgeSensor(): CircuitProject {
        val v1 = PlacedComponent("v1", "dc_voltage", "V5", x = 3f, y = 8f, numericParams = mapOf("voltage" to 5.0, "internalR" to 0.01))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 9f, y = 5f, rotationDeg = 90f, numericParams = mapOf("resistance" to 10000.0))
        val r2 = PlacedComponent("r2", "resistor", "R2", x = 9f, y = 11f, rotationDeg = 90f, numericParams = mapOf("resistance" to 10000.0))
        val r3 = PlacedComponent("r3", "resistor", "R3", x = 16f, y = 5f, rotationDeg = 90f, numericParams = mapOf("resistance" to 10000.0))
        val th = PlacedComponent("th1", "thermistor", "NTC1", x = 16f, y = 11f, rotationDeg = 90f, numericParams = mapOf("r25" to 10000.0, "tempC" to 45.0, "beta" to 3950.0))
        val dmm = PlacedComponent("dmm1", "dmm", "BRIDGE_V", x = 12.5f, y = 8f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 12.5f, y = 15f)
        return CircuitProject(
            id = "tpl_wheatstone_bridge",
            name = "Wheatstone Bridge NTC Sensor",
            description = "Balanced 5V Wheatstone bridge measuring differential voltage across 10kΩ NTC thermistor.",
            folder = "DC & Sensors",
            isTemplate = true,
            components = listOf(v1, r1, r2, r3, th, dmm, g1),
            wires = listOf(
                WireSegment("w1", "v1", "pos", "r1", "p1"),
                WireSegment("w2", "v1", "pos", "r3", "p1"),
                WireSegment("w3", "r1", "p2", "r2", "p1"),
                WireSegment("w4", "r3", "p2", "th1", "p1"),
                WireSegment("w5", "r1", "p2", "dmm1", "p1"),
                WireSegment("w6", "r3", "p2", "dmm1", "p2"),
                WireSegment("w7", "r2", "p2", "g1", "gnd"),
                WireSegment("w8", "th1", "p2", "g1", "gnd"),
                WireSegment("w9", "v1", "neg", "g1", "gnd")
            )
        )
    }

    fun npnTransistorLedDriver(): CircuitProject {
        val vcc = PlacedComponent("vcc", "dc_voltage", "VCC12", x = 12f, y = 3f, numericParams = mapOf("voltage" to 12.0))
        val vin = PlacedComponent("vin", "dc_voltage", "VIN5", x = 4f, y = 11f, numericParams = mapOf("voltage" to 5.0))
        val rb = PlacedComponent("rb", "resistor", "RB", x = 9f, y = 11f, numericParams = mapOf("resistance" to 10000.0, "powerRating" to 0.5))
        val q1 = PlacedComponent("q1", "bjt_npn", "Q1", x = 15f, y = 11f, numericParams = mapOf("beta" to 150.0, "vbeOn" to 0.7))
        val rc = PlacedComponent("rc", "resistor", "RC", x = 16f, y = 5f, rotationDeg = 90f, numericParams = mapOf("resistance" to 470.0, "powerRating" to 1.0))
        val led = PlacedComponent("led1", "led", "LED1", x = 19f, y = 7f, rotationDeg = 90f, numericParams = mapOf("vf" to 2.1, "maxCurrent" to 0.03))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 12f, y = 15f)
        return CircuitProject(
            id = "tpl_npn_led_switch",
            name = "BJT NPN Transistor LED Switch",
            description = "Regular 2N2222 NPN low-side switching stage driving a 20mA indicator LED from 5V logic.",
            folder = "Analog & Semiconductors",
            isTemplate = true,
            components = listOf(vcc, vin, rb, q1, rc, led, g1),
            wires = listOf(
                WireSegment("w1", "vin", "pos", "rb", "p1"),
                WireSegment("w2", "rb", "p2", "q1", "b_g"),
                WireSegment("w3", "vcc", "pos", "rc", "p1", waypoints = listOf(GridPoint(16f, 1f))),
                WireSegment("w4", "rc", "p2", "led1", "anode", waypoints = listOf(GridPoint(17.5f, 7f), GridPoint(17.5f, 5f))),
                WireSegment("w5", "led1", "cathode", "q1", "c_d"),
                WireSegment("w6", "q1", "e_s", "g1", "gnd", waypoints = listOf(GridPoint(16f, 14f))),
                WireSegment("w7", "vcc", "neg", "g1", "gnd"),
                WireSegment("w8", "vin", "neg", "g1", "gnd", waypoints = listOf(GridPoint(4f, 14f)))
            )
        )
    }

    fun rlcSeriesResonance(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "VAC1", x = 4f, y = 8f, numericParams = mapOf("amplitude" to 10.0, "frequency" to 503.0))
        val r1 = PlacedComponent("r1", "resistor", "R1", x = 9f, y = 4f, numericParams = mapOf("resistance" to 10.0, "powerRating" to 5.0))
        val l1 = PlacedComponent("l1", "inductor", "L1", x = 14f, y = 4f, numericParams = mapOf("inductance" to 10e-3, "dcr" to 0.2))
        val c1 = PlacedComponent("c1", "capacitor", "C1", x = 19f, y = 8f, rotationDeg = 90f, numericParams = mapOf("capacitance" to 10e-6, "esr" to 0.05))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC1", x = 23f, y = 8f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 12f, y = 13f)
        return CircuitProject(
            id = "tpl_rlc_series_resonance",
            name = "Series RLC Resonance (fr ≈ 503 Hz)",
            description = "10Ω + 10mH + 10µF resonant tank demonstrating Bode resonant peak and transient ringing.",
            folder = "Analog & Filters",
            isTemplate = true,
            components = listOf(ac, r1, l1, c1, osc, g1),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "r1", "p1"),
                WireSegment("w2", "r1", "p2", "l1", "p1"),
                WireSegment("w3", "l1", "p2", "c1", "p1"),
                WireSegment("w4", "c1", "p2", "g1", "gnd"),
                WireSegment("w5", "ac1", "neg", "g1", "gnd"),
                WireSegment("w6", "ac1", "pos", "osc1", "ch1"),
                WireSegment("w7", "c1", "p1", "osc1", "ch2"),
                WireSegment("w8", "g1", "gnd", "osc1", "gnd", waypoints = listOf(GridPoint(12f, 12f), GridPoint(23f, 12f)))
            )
        )
    }

    fun regulated7805LinearPsu(): CircuitProject {
        val ac = PlacedComponent("ac1", "ac_voltage", "MAINS", x = 3f, y = 8f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0))
        val tr = PlacedComponent("tr1", "xfmr_1ph", "T1", x = 8f, y = 8f, numericParams = mapOf("primaryV" to 230.0, "secondaryV" to 12.0, "windingR" to 0.2))
        val br = PlacedComponent("br1", "bridge_rectifier_ic", "BR1", x = 13f, y = 8f, numericParams = mapOf("vf" to 0.7, "ron" to 0.08))
        val c1 = PlacedComponent("c1", "polarized_capacitor", "CFILT", x = 17f, y = 8f, rotationDeg = 90f, numericParams = mapOf("capacitance" to 1000e-6, "voltageRating" to 35.0, "esr" to 0.05))
        val reg = PlacedComponent("reg1", "voltage_regulator", "LM7805", x = 21f, y = 5f, numericParams = mapOf("vout" to 5.0, "dropout" to 2.0))
        val rl = PlacedComponent("rl1", "resistor", "LOAD5V", x = 25f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 50.0, "powerRating" to 2.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V5_OUT", x = 28f, y = 8f, rotationDeg = 90f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 17f, y = 13f)
        return CircuitProject(
            id = "tpl_7805_linear_psu",
            name = "230VAC -> 5V Regulated Power Supply",
            description = "Complete transformer + bridge rectifier + 1000µF filter + LM7805 regulated 5V DC power supply.",
            folder = "Power Electronics",
            isTemplate = true,
            components = listOf(ac, tr, br, c1, reg, rl, vm, g1),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "tr1", "p1"),
                WireSegment("w2", "ac1", "neg", "tr1", "p2"),
                WireSegment("w3", "tr1", "p2", "g1", "gnd", waypoints = listOf(GridPoint(6f, 12f))),
                WireSegment("w4", "tr1", "s1", "br1", "ac1"),
                WireSegment("w5", "tr1", "s2", "br1", "ac2"),
                WireSegment("w6", "br1", "pos", "c1", "pos"),
                WireSegment("w7", "c1", "pos", "reg1", "vin"),
                WireSegment("w8", "reg1", "vout", "rl1", "p1"),
                WireSegment("w9", "reg1", "vout", "vm1", "p1"),
                WireSegment("w10", "br1", "neg", "g1", "gnd"),
                WireSegment("w11", "c1", "neg", "g1", "gnd"),
                WireSegment("w12", "reg1", "gnd", "g1", "gnd"),
                WireSegment("w13", "rl1", "p2", "g1", "gnd"),
                WireSegment("w14", "vm1", "p2", "g1", "gnd", waypoints = listOf(GridPoint(28f, 12f)))
            )
        )
    }

    fun opampNonInvertingAmp(): CircuitProject {
        val sig = PlacedComponent("sig1", "sine_source", "VIN_1V", x = 4f, y = 6f, numericParams = mapOf("amplitude" to 1.0, "frequency" to 250.0))
        val u1 = PlacedComponent("u1", "opamp", "U1", x = 11f, y = 7f, numericParams = mapOf("vRailPos" to 15.0, "vRailNeg" to -15.0))
        val rf = PlacedComponent("rf", "resistor", "RF_9K", x = 11f, y = 11f, numericParams = mapOf("resistance" to 9000.0))
        val rg = PlacedComponent("rg", "resistor", "RG_1K", x = 6f, y = 11f, rotationDeg = 90f, numericParams = mapOf("resistance" to 1000.0))
        val rl = PlacedComponent("rl1", "resistor", "RL_2K", x = 18f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 2000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC1", x = 22f, y = 7f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 11f, y = 15f)
        return CircuitProject(
            id = "tpl_opamp_diff_amp",
            name = "Op-Amp 10x Non-Inverting Amplifier",
            description = "250Hz 1Vpk sine amplified 10× (Rf=9kΩ, Rg=1kΩ, Gain = 1 + Rf/Rg = 10 V/V) on dual scope.",
            folder = "Analog & Semiconductors",
            isTemplate = true,
            components = listOf(sig, u1, rf, rg, rl, osc, g1),
            wires = listOf(
                WireSegment("w1", "sig1", "pos", "u1", "vp"),
                WireSegment("w2", "sig1", "neg", "g1", "gnd", waypoints = listOf(GridPoint(4f, 14f))),
                WireSegment("w3", "u1", "out", "rf", "p2"),
                WireSegment("w4", "rf", "p1", "u1", "vn"),
                WireSegment("w5", "u1", "vn", "rg", "p1"),
                WireSegment("w6", "rg", "p2", "g1", "gnd"),
                WireSegment("w7", "u1", "out", "rl1", "p1"),
                WireSegment("w8", "rl1", "p2", "g1", "gnd", waypoints = listOf(GridPoint(18f, 14f))),
                WireSegment("w9", "sig1", "pos", "osc1", "ch1", waypoints = listOf(GridPoint(4f, 2.5f), GridPoint(19.5f, 2.5f), GridPoint(19.5f, 6f))),
                WireSegment("w10", "u1", "out", "osc1", "ch2", waypoints = listOf(GridPoint(15f, 7f), GridPoint(15f, 12f), GridPoint(19.5f, 12f), GridPoint(19.5f, 8f))),
                WireSegment("w11", "g1", "gnd", "osc1", "gnd")
            )
        )
    }

    fun boostBuckDualRail(): CircuitProject {
        val bat = PlacedComponent("bat1", "battery", "BAT12V", x = 4f, y = 8f, numericParams = mapOf("nominalV" to 12.0, "capacityAh" to 20.0, "socPercent" to 90.0))
        val bst = PlacedComponent("bst1", "boost_converter", "BOOST_48V", x = 10f, y = 7f, numericParams = mapOf("duty" to 75.0, "fsw" to 100.0, "efficiency" to 97.5))
        val rl48 = PlacedComponent("rl48", "resistor", "LOAD_48V", x = 15f, y = 10f, rotationDeg = 90f, numericParams = mapOf("resistance" to 48.0, "powerRating" to 100.0))
        val bck = PlacedComponent("bck1", "buck_converter", "BUCK_12V", x = 19f, y = 7f, numericParams = mapOf("duty" to 25.0, "fsw" to 100.0, "efficiency" to 95.0))
        val rl12 = PlacedComponent("rl12", "resistor", "LOAD_12V", x = 25f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 12.0, "powerRating" to 30.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V12_OUT", x = 29f, y = 8f, rotationDeg = 90f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 15f, y = 14f)
        return CircuitProject(
            id = "tpl_boost_pfc_dc_bus",
            name = "Cascaded Boost (48V) + Buck (12V) Bus",
            description = "Complex dual-stage DC-DC power distribution stepping 12V battery up to 48V bus and down to 12V.",
            folder = "Power Electronics",
            isTemplate = true,
            components = listOf(bat, bst, rl48, bck, rl12, vm, g1),
            wires = listOf(
                WireSegment("w1", "bat1", "pos", "bst1", "vin"),
                WireSegment("w2", "bst1", "vout", "rl48", "p1"),
                WireSegment("w3", "bst1", "vout", "bck1", "vin"),
                WireSegment("w4", "bck1", "vout", "rl12", "p1"),
                WireSegment("w5", "bck1", "vout", "vm1", "p1", waypoints = listOf(GridPoint(23f, 6f), GridPoint(23f, 4f), GridPoint(29f, 4f))),
                WireSegment("w6", "bat1", "neg", "g1", "gnd"),
                WireSegment("w7", "bst1", "gnd", "g1", "gnd"),
                WireSegment("w8", "rl48", "p2", "g1", "gnd"),
                WireSegment("w9", "bck1", "gnd", "g1", "gnd"),
                WireSegment("w10", "rl12", "p2", "g1", "gnd"),
                WireSegment("w11", "vm1", "p2", "g1", "gnd", waypoints = listOf(GridPoint(29f, 13f)))
            )
        )
    }

    fun relayMotorStarter(): CircuitProject {
        val v24 = PlacedComponent("v24", "dc_voltage", "PWR24", x = 4f, y = 8f, numericParams = mapOf("voltage" to 24.0))
        val sw = PlacedComponent("sw1", "switch_spst", "START_SW", x = 8f, y = 11f, numericParams = mapOf("closed" to 1.0))
        val rly = PlacedComponent("rly1", "relay", "KM1", x = 13f, y = 8f, numericParams = mapOf("coilVoltage" to 12.0, "coilResistance" to 200.0))
        val fuse = PlacedComponent("f1", "fuse", "F1_15A", x = 18f, y = 5f, numericParams = mapOf("ratedCurrent" to 15.0))
        val amp = PlacedComponent("a1", "ammeter_dc", "A1", x = 22f, y = 5f)
        val mot = PlacedComponent("m1", "motor_dc", "MTR1", x = 26f, y = 8f, rotationDeg = 90f, numericParams = mapOf("ratedV" to 24.0, "ra" to 1.5, "kt" to 0.12, "loadTorque" to 0.2))
        val tac = PlacedComponent("t1", "tachometer", "RPM1", x = 30f, y = 8f)
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 16f, y = 14f)
        return CircuitProject(
            id = "tpl_relay_motor_control",
            name = "Relay-Contactor Protected Motor Starter",
            description = "Industrial 24V relay control circuit switching fused DC motor power with ammeter and tachometer.",
            folder = "Electrical Machines",
            isTemplate = true,
            components = listOf(v24, sw, rly, fuse, amp, mot, tac, g1),
            wires = listOf(
                WireSegment("w1", "v24", "pos", "sw1", "p1"),
                WireSegment("w2", "sw1", "p2", "rly1", "c1", waypoints = listOf(GridPoint(10f, 7f))),
                WireSegment("w3", "rly1", "c2", "g1", "gnd"),
                WireSegment("w4", "v24", "pos", "rly1", "no", waypoints = listOf(GridPoint(4f, 4f), GridPoint(15f, 4f))),
                WireSegment("w5", "rly1", "com", "f1", "p1"),
                WireSegment("w6", "f1", "p2", "a1", "p1"),
                WireSegment("w7", "a1", "p2", "m1", "p1"),
                WireSegment("w8", "m1", "p1", "t1", "in"),
                WireSegment("w9", "m1", "p2", "g1", "gnd"),
                WireSegment("w10", "v24", "neg", "g1", "gnd", waypoints = listOf(GridPoint(4f, 13f)))
            )
        )
    }

    fun threePhaseVfdMotor(): CircuitProject {
        val bus = PlacedComponent("vdc", "dc_voltage", "DC_560V", x = 4f, y = 8f, numericParams = mapOf("voltage" to 560.0))
        val vfd = PlacedComponent("vfd1", "vfd_drive", "VFD1", x = 11f, y = 8f, numericParams = mapOf("targetFreq" to 50.0, "baseV" to 400.0))
        val m3 = PlacedComponent("m3", "motor_3ph_ind", "M3PH", x = 19f, y = 8f, numericParams = mapOf("ratedV" to 400.0, "ratedPowerW" to 2200.0, "frequency" to 50.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 7f, y = 13f)
        return CircuitProject(
            id = "tpl_3phase_ind_motor",
            name = "3-Phase 400V VFD + Induction Motor",
            description = "Industrial 560VDC bus feeding scalar V/f Variable Frequency Drive into 2.2kW 3φ induction motor.",
            folder = "Electrical Machines",
            isTemplate = true,
            components = listOf(bus, vfd, m3, g1),
            wires = listOf(
                WireSegment("w1", "vdc", "pos", "vfd1", "in1"),
                WireSegment("w2", "vdc", "neg", "vfd1", "in2"),
                WireSegment("w3", "vdc", "neg", "g1", "gnd"),
                WireSegment("w4", "vfd1", "u", "m3", "l1"),
                WireSegment("w5", "vfd1", "v", "m3", "l2"),
                WireSegment("w6", "vfd1", "w", "m3", "l3")
            )
        )
    }

    fun solarHybridAcMicrogrid(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_ARR", x = 4f, y = 8f, numericParams = mapOf("seriesCount" to 4.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))
        val mppt = PlacedComponent("mppt1", "mppt_controller", "MPPT1", x = 10f, y = 7f, numericParams = mapOf("vOutTarget" to 48.0, "efficiency" to 98.0))
        val inv = PlacedComponent("inv1", "offgrid_inverter", "INV_AC", x = 17f, y = 8f, numericParams = mapOf("acVrms" to 230.0, "frequency" to 50.0))
        val watt = PlacedComponent("w1", "wattmeter", "W_AC", x = 23f, y = 7f)
        val rl = PlacedComponent("rl1", "resistor", "HOME_AC", x = 28f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 53.0, "powerRating" to 2000.0))
        val g1 = PlacedComponent("g1", "ground", "GND1", x = 14f, y = 14f)
        return CircuitProject(
            id = "tpl_solar_hybrid_grid",
            name = "Solar PV -> MPPT -> 230VAC Microgrid",
            description = "Complete renewable energy chain: Solar PV Array -> MPPT 48V Bus -> 230V AC Inverter -> Wattmeter -> Load.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(pv, mppt, inv, watt, rl, g1),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "mppt1", "pv_p"),
                WireSegment("w2", "mppt1", "bat_p", "inv1", "dcp"),
                WireSegment("w3", "inv1", "ac1", "w1", "in"),
                WireSegment("w4", "w1", "out", "rl1", "p1"),
                WireSegment("w5", "pv1", "neg", "g1", "gnd"),
                WireSegment("w6", "mppt1", "gnd", "g1", "gnd"),
                WireSegment("w7", "inv1", "dcn", "g1", "gnd"),
                WireSegment("w8", "inv1", "ac2", "g1", "gnd"),
                WireSegment("w9", "rl1", "p2", "g1", "gnd"),
                WireSegment("w10", "w1", "ref", "g1", "gnd", waypoints = listOf(GridPoint(23f, 13f)))
            )
        )
    }

    fun digitalFullAdderCounter(): CircuitProject {
        val clk = PlacedComponent("clk1", "clock_gen", "CLK", x = 4f, y = 5f, numericParams = mapOf("frequency" to 8.0, "vcc" to 5.0))
        val din = PlacedComponent("din1", "digital_io", "CIN_EN", x = 4f, y = 11f, numericParams = mapOf("state" to 1.0, "vcc" to 5.0))
        val cnt = PlacedComponent("cnt1", "counter_ic", "CNT4", x = 10f, y = 5f, numericParams = mapOf("modulus" to 16.0))
        val fa = PlacedComponent("fa1", "full_adder", "FA1", x = 16f, y = 8f)
        val ff = PlacedComponent("ff1", "flip_flop", "DFF1", x = 22f, y = 5f, stringParams = mapOf("ffType" to "D"))
        val la = PlacedComponent("la1", "logic_analyzer", "LA1", x = 27f, y = 8f)
        return CircuitProject(
            id = "tpl_digital_full_adder_counter",
            name = "Binary Counter + Full Adder + D-FF Lab",
            description = "Complex sequential + combinational digital pipeline driving Sum/Carry through D flip-flop to Logic Analyzer.",
            folder = "Digital Electronics",
            isTemplate = true,
            components = listOf(clk, din, cnt, fa, ff, la),
            wires = listOf(
                WireSegment("w1", "clk1", "clk", "cnt1", "clk"),
                WireSegment("w2", "cnt1", "q0", "fa1", "a", waypoints = listOf(GridPoint(13.5f, 4f), GridPoint(13.5f, 7f))),
                WireSegment("w3", "cnt1", "q1", "fa1", "b", waypoints = listOf(GridPoint(12.5f, 6f), GridPoint(12.5f, 8f))),
                WireSegment("w4", "din1", "out", "fa1", "cin"),
                WireSegment("w5", "fa1", "s", "ff1", "d", waypoints = listOf(GridPoint(19.5f, 7f), GridPoint(19.5f, 4f))),
                WireSegment("w6", "clk1", "clk", "ff1", "clk", waypoints = listOf(GridPoint(7f, 5f), GridPoint(7f, 2f), GridPoint(19f, 2f), GridPoint(19f, 6f))),
                WireSegment("w7", "ff1", "q", "la1", "d0"),
                WireSegment("w8", "fa1", "cout", "la1", "d1", waypoints = listOf(GridPoint(21f, 9f), GridPoint(21f, 8f))),
                WireSegment("w9", "cnt1", "q0", "la1", "d2", waypoints = listOf(GridPoint(13.5f, 4f), GridPoint(13.5f, 3f), GridPoint(18.5f, 3f), GridPoint(18.5f, 11.5f), GridPoint(24f, 11.5f), GridPoint(24f, 9f)))
            )
        )
    }

    fun bessContainerUtilitySystem(): CircuitProject {
        val container = PlacedComponent("besc1", "bess_container", "BESC1", customLabel = "40ft Container 3.44MWh", x = 4f, y = 6f, numericParams = mapOf("nominalV" to 1500.0, "capacityKwh" to 3440.0, "capacityAh" to 2290.0, "internalR" to 0.015, "socPercent" to 85.0, "hvacKw" to 25.0))
        val bms = PlacedComponent("bms1", "bms", "BMS1", x = 9f, y = 5f, numericParams = mapOf("maxI" to 2000.0))
        val pcs = PlacedComponent("pcs1", "bess_pcs", "PCS1", customLabel = "500kW PCS", x = 14f, y = 6f, numericParams = mapOf("ratedKw" to 500.0, "acVrms" to 400.0, "frequency" to 50.0, "efficiency" to 97.5))
        val cbPcs = PlacedComponent("cb1", "mccb", "CB_PCS", x = 19f, y = 5f, numericParams = mapOf("ratedCurrent" to 800.0, "closed" to 1.0))

        val pv = PlacedComponent("pv1", "pv_array", "PVA1", customLabel = "PV 300kWp", x = 4f, y = 13f, numericParams = mapOf("seriesCount" to 20.0, "parallelStrings" to 12.0, "irradiance" to 950.0))
        val pvInv = PlacedComponent("sinv1", "string_inverter", "PV_INV", customLabel = "PV Inv 250kW", x = 11f, y = 13f, numericParams = mapOf("ratedKw" to 250.0, "acVrms" to 400.0, "frequency" to 50.0, "efficiency" to 98.0))
        val cbPv = PlacedComponent("cb2", "mccb", "CB_PV", x = 17f, y = 12f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))

        val gen = PlacedComponent("dg1", "diesel_generator", "GEN1", customLabel = "500kVA Genset", x = 14f, y = 20f, numericParams = mapOf("ratedKva" to 500.0, "voltage" to 400.0, "frequency" to 50.0, "internalR" to 0.2, "enabled" to 1.0))
        val cbGen = PlacedComponent("cb3", "mccb", "CB_GEN", x = 19f, y = 20f, numericParams = mapOf("ratedCurrent" to 800.0, "closed" to 1.0))

        val bus = PlacedComponent("bus1", "busbar", "AC_BUS_400V", x = 24f, y = 11f, numericParams = mapOf("ampacity" to 2500.0))
        val tx = PlacedComponent("tx1", "xfmr_1ph", "TX_MV", customLabel = "400V/11kV", x = 29f, y = 11f, numericParams = mapOf("primaryV" to 400.0, "secondaryV" to 11000.0, "ratedPower" to 1250.0, "windingR" to 0.3))
        val vcb = PlacedComponent("vcb1", "vcb", "VCB_11K", x = 34f, y = 10f, numericParams = mapOf("ratedCurrent" to 630.0, "closed" to 1.0))
        val load = PlacedComponent("load1", "resistor", "MV_GRID", x = 39f, y = 12f, rotationDeg = 90f, numericParams = mapOf("resistance" to 500.0, "powerRating" to 500000.0))

        val vmDc = PlacedComponent("vm1", "voltmeter_digital", "V_BESS_DC", x = 9f, y = 9f, rotationDeg = 90f)
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_BUS", x = 34f, y = 16f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_BESS", x = 12f, y = 9f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_PV", x = 9f, y = 17f)
        val gnd3 = PlacedComponent("gnd3", "ground", "GND_GEN", x = 11f, y = 23f)
        val gnd4 = PlacedComponent("gnd4", "ground", "GND_MV", x = 31f, y = 20f)

        return CircuitProject(
            id = "tpl_bess_container_system",
            name = "BESS Container System (PV + PCS + Xfmr + Gen)",
            description = "Complete utility containerized BESS (1500VDC, 3.44MWh) with BMS, 500kW PCS, PV array & inverter, 500kVA backup generator, 400V/11kV step-up transformer, and MV VCB.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(container, bms, pcs, cbPcs, pv, pvInv, cbPv, gen, cbGen, bus, tx, vcb, load, vmDc, osc, gnd1, gnd2, gnd3, gnd4),
            wires = listOf(
                WireSegment("w1", "besc1", "pos", "bms1", "p1"),
                WireSegment("w2", "bms1", "p2", "pcs1", "dcp"),
                WireSegment("w3", "pcs1", "ac1", "cb1", "p1"),
                WireSegment("w4", "cb1", "p2", "bus1", "b1"),
                WireSegment("w5", "pv1", "pos", "sinv1", "dcp"),
                WireSegment("w6", "sinv1", "ac1", "cb2", "p1"),
                WireSegment("w7", "cb2", "p2", "bus1", "b2", waypoints = listOf(GridPoint(20.5f, 12f), GridPoint(20.5f, 13.5f), GridPoint(24f, 13.5f))),
                WireSegment("w8", "dg1", "out", "cb3", "p1"),
                WireSegment("w9", "cb3", "p2", "bus1", "b2", waypoints = listOf(GridPoint(24f, 20f))),
                WireSegment("w10", "bus1", "b3", "tx1", "p1"),
                WireSegment("w11", "tx1", "s1", "vcb1", "p1"),
                WireSegment("w12", "vcb1", "p2", "load1", "p1"),
                WireSegment("w13", "besc1", "pos", "vm1", "p1", waypoints = listOf(GridPoint(5.5f, 4f), GridPoint(5.5f, 7f))),
                WireSegment("w14", "bus1", "b3", "osc1", "ch1", waypoints = listOf(GridPoint(26f, 16f), GridPoint(31.5f, 16f), GridPoint(31.5f, 15f))),
                WireSegment("w15", "vcb1", "p2", "osc1", "ch2"),
                WireSegment("w16", "besc1", "neg", "gnd1", "gnd"),
                WireSegment("w17", "pcs1", "dcn", "gnd1", "gnd"),
                WireSegment("w18", "pcs1", "ac2", "gnd1", "gnd"),
                WireSegment("w19", "vm1", "p2", "gnd1", "gnd"),
                WireSegment("w20", "pv1", "neg", "gnd2", "gnd"),
                WireSegment("w21", "sinv1", "dcn", "gnd2", "gnd"),
                WireSegment("w22", "sinv1", "ac2", "gnd2", "gnd"),
                WireSegment("w23", "dg1", "gnd", "gnd3", "gnd"),
                WireSegment("w24", "tx1", "p2", "gnd4", "gnd", waypoints = listOf(GridPoint(27f, 19f))),
                WireSegment("w25", "tx1", "s2", "gnd4", "gnd"),
                WireSegment("w26", "load1", "p2", "gnd4", "gnd", waypoints = listOf(GridPoint(39f, 19f))),
                WireSegment("w27", "osc1", "gnd", "gnd4", "gnd", waypoints = listOf(GridPoint(34f, 19f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_c1", "CONTAINER BESS (1500VDC / 3.44MWh)", 4f, 2f),
                CircuitAnnotation("ann_c2", "SOLAR PV + STRING INVERTER", 4f, 10f),
                CircuitAnnotation("ann_c3", "400VAC BUS -> 11kV STEP-UP XFMR", 24f, 7f)
            )
        )
    }

    fun bessCabinetCommercialSystem(): CircuitProject {
        val cab1 = PlacedComponent("cab1", "bess_cabinet", "CAB1", customLabel = "Rack 1 (215kWh)", x = 4f, y = 5f, numericParams = mapOf("nominalV" to 768.0, "capacityKwh" to 215.0, "capacityAh" to 280.0, "internalR" to 0.025, "socPercent" to 88.0))
        val cab2 = PlacedComponent("cab2", "bess_cabinet", "CAB2", customLabel = "Rack 2 (215kWh)", x = 4f, y = 11f, numericParams = mapOf("nominalV" to 768.0, "capacityKwh" to 215.0, "capacityAh" to 280.0, "internalR" to 0.025, "socPercent" to 88.0))
        val f1 = PlacedComponent("f1", "fuse", "F_CAB1", x = 8f, y = 4f, numericParams = mapOf("ratedCurrent" to 500.0))
        val f2 = PlacedComponent("f2", "fuse", "F_CAB2", x = 8f, y = 10f, numericParams = mapOf("ratedCurrent" to 500.0))
        val pcs = PlacedComponent("pcs1", "bess_pcs", "PCS_200K", customLabel = "Cabinet PCS", x = 14f, y = 7f, numericParams = mapOf("ratedKw" to 200.0, "acVrms" to 400.0, "frequency" to 50.0, "efficiency" to 97.5))
        val cbPcs = PlacedComponent("cb1", "mccb", "CB_PCS", x = 19f, y = 6f, numericParams = mapOf("ratedCurrent" to 400.0, "closed" to 1.0))

        val pv = PlacedComponent("pv1", "pv_array", "PV_ROOF", x = 4f, y = 18f, numericParams = mapOf("seriesCount" to 16.0, "parallelStrings" to 6.0, "irradiance" to 900.0))
        val pvInv = PlacedComponent("pinv1", "ongrid_inverter", "PV_INV", customLabel = "100kW PV Inv", x = 11f, y = 18f, numericParams = mapOf("ratedKw" to 100.0, "acVrms" to 400.0, "frequency" to 50.0))
        val gen = PlacedComponent("dg1", "diesel_generator", "GEN_250", customLabel = "250kVA Standby", x = 14f, y = 24f, numericParams = mapOf("ratedKva" to 250.0, "voltage" to 400.0, "frequency" to 50.0, "internalR" to 0.25, "enabled" to 1.0))
        val ats = PlacedComponent("ats1", "switch_spst", "ATS_GEN", x = 19f, y = 24f, numericParams = mapOf("closed" to 1.0, "ron" to 0.01))

        val bus = PlacedComponent("bus1", "busbar", "LV_BUS_400V", x = 24f, y = 12f, numericParams = mapOf("ampacity" to 1000.0))
        val tx = PlacedComponent("tx1", "xfmr_1ph", "TX_ISO", customLabel = "400V/230V", x = 29f, y = 12f, numericParams = mapOf("primaryV" to 400.0, "secondaryV" to 230.0, "ratedPower" to 250.0, "windingR" to 0.25))
        val watt = PlacedComponent("w1", "wattmeter", "W_FAC", x = 34f, y = 11f)
        val load = PlacedComponent("rl1", "resistor", "FAC_LOAD", x = 38f, y = 13f, rotationDeg = 90f, numericParams = mapOf("resistance" to 25.0, "powerRating" to 50000.0))
        val vm = PlacedComponent("vm1", "voltmeter_digital", "V_CAB_DC", x = 12f, y = 2f)
        val gnd0 = PlacedComponent("gnd0", "ground", "GND_VM", x = 16f, y = 3f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_CAB", x = 10f, y = 14f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_PV", x = 8f, y = 21f)
        val gnd3 = PlacedComponent("gnd3", "ground", "GND_GEN", x = 11f, y = 27f)
        val gnd4 = PlacedComponent("gnd4", "ground", "GND_FAC", x = 34f, y = 18f)

        return CircuitProject(
            id = "tpl_bess_cabinet_system",
            name = "BESS Cabinet System (Dual Rack + PV + Gen)",
            description = "Commercial modular BESS Cabinet cluster (2×215kWh = 430kWh, 768VDC) with DC rack fuses, 200kW PCS, rooftop PV inverter, 250kVA generator ATS, and 400V/230V isolation transformer.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(cab1, cab2, f1, f2, pcs, cbPcs, pv, pvInv, gen, ats, bus, tx, watt, load, vm, gnd0, gnd1, gnd2, gnd3, gnd4),
            wires = listOf(
                WireSegment("w1", "cab1", "pos", "f1", "p1"),
                WireSegment("w2", "f1", "p2", "pcs1", "dcp"),
                WireSegment("w3", "cab2", "pos", "f2", "p1"),
                WireSegment("w4", "f2", "p2", "pcs1", "dcp", waypoints = listOf(GridPoint(10.5f, 10f), GridPoint(10.5f, 6f))),
                WireSegment("w5", "f1", "p2", "vm1", "p1"),
                WireSegment("w6", "pcs1", "ac1", "cb1", "p1"),
                WireSegment("w7", "cb1", "p2", "bus1", "b1"),
                WireSegment("w8", "pv1", "pos", "pinv1", "dcp"),
                WireSegment("w9", "pinv1", "ac1", "bus1", "b2", waypoints = listOf(GridPoint(19f, 17f), GridPoint(19f, 14f), GridPoint(24f, 14f))),
                WireSegment("w10", "dg1", "out", "ats1", "p1"),
                WireSegment("w11", "ats1", "p2", "bus1", "b2"),
                WireSegment("w12", "bus1", "b3", "tx1", "p1"),
                WireSegment("w13", "tx1", "s1", "w1", "in"),
                WireSegment("w14", "w1", "out", "rl1", "p1"),
                WireSegment("w15", "cab1", "neg", "gnd1", "gnd"),
                WireSegment("w16", "cab2", "neg", "gnd1", "gnd"),
                WireSegment("w17", "pcs1", "dcn", "gnd1", "gnd"),
                WireSegment("w18", "pcs1", "ac2", "gnd1", "gnd"),
                WireSegment("w19", "vm1", "p2", "gnd0", "gnd"),
                WireSegment("w20", "pv1", "neg", "gnd2", "gnd"),
                WireSegment("w21", "pinv1", "dcn", "gnd2", "gnd"),
                WireSegment("w22", "pinv1", "ac2", "gnd2", "gnd"),
                WireSegment("w23", "dg1", "gnd", "gnd3", "gnd"),
                WireSegment("w24", "tx1", "p2", "gnd4", "gnd", waypoints = listOf(GridPoint(27f, 17f))),
                WireSegment("w25", "tx1", "s2", "gnd4", "gnd"),
                WireSegment("w26", "w1", "ref", "gnd4", "gnd"),
                WireSegment("w27", "rl1", "p2", "gnd4", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_cab1", "MODULAR BESS CABINETS (2x215kWh)", 3f, 2f),
                CircuitAnnotation("ann_cab2", "ROOFTOP PV + BACKUP GENSET", 4f, 15.5f),
                CircuitAnnotation("ann_cab3", "400V BUS -> 230V FACILITY XFMR", 24f, 8.5f)
            )
        )
    }

    fun bessBatteryBankMicrogrid(): CircuitProject {
        val bat = PlacedComponent("bat1", "battery_bank", "BAT_BANK", customLabel = "400V 500Ah Bank", x = 4f, y = 6f, numericParams = mapOf("nominalV" to 400.0, "capacityAh" to 500.0, "internalR" to 0.02, "socPercent" to 85.0))
        val bms = PlacedComponent("bms1", "bms", "BMS1", x = 9f, y = 5f, numericParams = mapOf("maxI" to 800.0))
        val pcs = PlacedComponent("pcs1", "bess_pcs", "PCS1", customLabel = "150kW PCS", x = 14f, y = 6f, numericParams = mapOf("ratedKw" to 150.0, "acVrms" to 400.0, "frequency" to 50.0, "efficiency" to 97.5))
        val pv = PlacedComponent("pv1", "pv_array", "PVA1", x = 4f, y = 13f, numericParams = mapOf("seriesCount" to 14.0, "parallelStrings" to 8.0, "irradiance" to 1000.0))
        val pvInv = PlacedComponent("sinv1", "string_inverter", "PV_INV", x = 12f, y = 13f, numericParams = mapOf("ratedKw" to 120.0, "acVrms" to 400.0, "frequency" to 50.0))
        val gen = PlacedComponent("dg1", "diesel_generator", "GEN1", x = 14f, y = 20f, numericParams = mapOf("ratedKva" to 200.0, "voltage" to 400.0, "frequency" to 50.0, "internalR" to 0.25, "enabled" to 1.0))
        val bus = PlacedComponent("bus1", "busbar", "AC_BUS", x = 21f, y = 11f, numericParams = mapOf("ampacity" to 1200.0))
        val tx = PlacedComponent("tx1", "xfmr_1ph", "TX_STEP", customLabel = "400V/11kV", x = 26f, y = 11f, numericParams = mapOf("primaryV" to 400.0, "secondaryV" to 11000.0, "ratedPower" to 500.0, "windingR" to 0.35))
        val load = PlacedComponent("load1", "resistor", "GRID_LOAD", x = 31f, y = 12f, rotationDeg = 90f, numericParams = mapOf("resistance" to 1000.0, "powerRating" to 500000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC1", x = 31f, y = 18f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 11f, y = 9f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_PV", x = 9f, y = 17f)
        val gnd3 = PlacedComponent("gnd3", "ground", "GND_GEN", x = 11f, y = 23f)
        val gnd4 = PlacedComponent("gnd4", "ground", "GND_MV", x = 26f, y = 19f)

        return CircuitProject(
            id = "tpl_bess_pv_gen_microgrid",
            name = "BESS Battery Bank + PCS + PV + Xfmr + Gen",
            description = "Integrated BESS schematic combining Battery Bank, BMS, bidirectional PCS, PV Array + Inverter, Diesel Generator, and Step-Up Transformer.",
            folder = "Power Electronics",
            isTemplate = true,
            components = listOf(bat, bms, pcs, pv, pvInv, gen, bus, tx, load, osc, gnd1, gnd2, gnd3, gnd4),
            wires = listOf(
                WireSegment("w1", "bat1", "pos", "bms1", "p1"),
                WireSegment("w2", "bms1", "p2", "pcs1", "dcp"),
                WireSegment("w3", "pcs1", "ac1", "bus1", "b1"),
                WireSegment("w4", "pv1", "pos", "sinv1", "dcp"),
                WireSegment("w5", "sinv1", "ac1", "bus1", "b2", waypoints = listOf(GridPoint(17.5f, 12f), GridPoint(17.5f, 13.5f), GridPoint(21f, 13.5f))),
                WireSegment("w6", "dg1", "out", "bus1", "b2", waypoints = listOf(GridPoint(21f, 20f))),
                WireSegment("w7", "bus1", "b3", "tx1", "p1"),
                WireSegment("w8", "tx1", "s1", "load1", "p1"),
                WireSegment("w9", "bus1", "b3", "osc1", "ch1", waypoints = listOf(GridPoint(23f, 17f))),
                WireSegment("w10", "tx1", "s1", "osc1", "ch2", waypoints = listOf(GridPoint(28.5f, 10f), GridPoint(28.5f, 19f))),
                WireSegment("w11", "bat1", "neg", "gnd1", "gnd"),
                WireSegment("w12", "pcs1", "dcn", "gnd1", "gnd"),
                WireSegment("w13", "pcs1", "ac2", "gnd1", "gnd"),
                WireSegment("w14", "pv1", "neg", "gnd2", "gnd"),
                WireSegment("w15", "sinv1", "dcn", "gnd2", "gnd"),
                WireSegment("w16", "sinv1", "ac2", "gnd2", "gnd"),
                WireSegment("w17", "dg1", "gnd", "gnd3", "gnd"),
                WireSegment("w18", "tx1", "p2", "gnd4", "gnd"),
                WireSegment("w19", "tx1", "s2", "gnd4", "gnd"),
                WireSegment("w20", "load1", "p2", "gnd4", "gnd", waypoints = listOf(GridPoint(31f, 15.5f), GridPoint(27.5f, 15.5f), GridPoint(27.5f, 18f))),
                WireSegment("w21", "osc1", "gnd", "gnd4", "gnd", waypoints = listOf(GridPoint(25f, 20f), GridPoint(25f, 18f)))
            )
        )
    }

    fun bbtFactoryDistribution(): CircuitProject {
        val ac1 = PlacedComponent("ac1", "ac_voltage", "MAINS_400V", customLabel = "400V Feeder", x = 3f, y = 8f, numericParams = mapOf("amplitude" to 325.0, "frequency" to 50.0, "phaseDeg" to 0.0, "dcOffset" to 0.0))
        val acb = PlacedComponent("acb1", "acb", "ACB_MAIN", customLabel = "2000A ACB", x = 8f, y = 6f, numericParams = mapOf("ratedCurrent" to 2000.0, "closed" to 1.0, "ron" to 0.002))
        val feed = PlacedComponent("feed1", "bbt_end_feed", "FEED1", customLabel = "2000A End-Feed", x = 13f, y = 6f, numericParams = mapOf("ratedCurrent" to 2000.0, "ron" to 0.002), stringParams = mapOf("conductor" to "Copper (Cu)"))

        val bbt1 = PlacedComponent("bbt1", "bbt_trunking", "BBT_SEC1", customLabel = "Cu 1600A 12m", x = 18f, y = 6f, numericParams = mapOf("ratedCurrent" to 1600.0, "lengthM" to 12.0, "systemV" to 400.0, "barR" to 0.004), stringParams = mapOf("conductor" to "Copper (Cu)", "enclosureIp" to "IP54 Indoor Steel"))
        val bbt2 = PlacedComponent("bbt2", "bbt_trunking", "BBT_SEC2", customLabel = "Cu 1600A 12m", x = 24f, y = 6f, numericParams = mapOf("ratedCurrent" to 1600.0, "lengthM" to 12.0, "systemV" to 400.0, "barR" to 0.004), stringParams = mapOf("conductor" to "Copper (Cu)", "enclosureIp" to "IP54 Indoor Steel"))
        val bbt3 = PlacedComponent("bbt3", "bbt_trunking", "BBT_SEC3", customLabel = "Cu 1600A 12m", x = 30f, y = 6f, numericParams = mapOf("ratedCurrent" to 1600.0, "lengthM" to 12.0, "systemV" to 400.0, "barR" to 0.004), stringParams = mapOf("conductor" to "Copper (Cu)", "enclosureIp" to "IP54 Indoor Steel"))

        val tap1 = PlacedComponent("tap1", "bbt_tapoff", "TAP_CNC", customLabel = "MCCB 250A", x = 18f, y = 10f, rotationDeg = 90f, numericParams = mapOf("ratedCurrent" to 250.0, "closed" to 1.0, "ron" to 0.005), stringParams = mapOf("protection" to "MCCB Thermal-Mag"))
        val tap2 = PlacedComponent("tap2", "bbt_tapoff", "TAP_HVAC", customLabel = "MCCB 160A", x = 24f, y = 10f, rotationDeg = 90f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0, "ron" to 0.005), stringParams = mapOf("protection" to "MCCB Thermal-Mag"))
        val tap3 = PlacedComponent("tap3", "bbt_tapoff", "TAP_LIGHT", customLabel = "HRC 63A", x = 30f, y = 10f, rotationDeg = 90f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0, "ron" to 0.005), stringParams = mapOf("protection" to "HRC Fuse Switch"))

        val load1 = PlacedComponent("rl1", "resistor", "CNC_LINE", customLabel = "CNC 4Ω", x = 18f, y = 15f, rotationDeg = 90f, numericParams = mapOf("resistance" to 4.0, "powerRating" to 50000.0))
        val load2 = PlacedComponent("rl2", "resistor", "HVAC_CHILLER", customLabel = "Chiller 8Ω", x = 24f, y = 15f, rotationDeg = 90f, numericParams = mapOf("resistance" to 8.0, "powerRating" to 25000.0))
        val load3 = PlacedComponent("rl3", "resistor", "LED_LIGHTING", customLabel = "Lights 20Ω", x = 30f, y = 15f, rotationDeg = 90f, numericParams = mapOf("resistance" to 20.0, "powerRating" to 10000.0))

        val vm1 = PlacedComponent("vm1", "voltmeter_digital", "V_BUS_END", x = 35f, y = 9f, rotationDeg = 90f)
        val osc1 = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_BBT", x = 35f, y = 15f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_SRC", x = 3f, y = 14f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_LOADS", x = 24f, y = 20f)

        return CircuitProject(
            id = "tpl_bbt_factory_dist",
            name = "BBT Busbar Trunking Factory Distribution",
            description = "Modular enclosed 1600A Copper Busbar Trunking System (BBT) fed via 2000A ACB + End-Feed unit with 3 plug-in tap-off boxes supplying CNC, HVAC, and lighting loads.",
            folder = "Power Systems",
            isTemplate = true,
            components = listOf(ac1, acb, feed, bbt1, bbt2, bbt3, tap1, tap2, tap3, load1, load2, load3, vm1, osc1, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "acb1", "p1"),
                WireSegment("w2", "acb1", "p2", "feed1", "p1"),
                WireSegment("w3", "feed1", "p2", "bbt1", "in"),
                WireSegment("w4", "bbt1", "out", "bbt2", "in"),
                WireSegment("w5", "bbt2", "out", "bbt3", "in"),
                WireSegment("w6", "bbt1", "tap", "tap1", "p1"),
                WireSegment("w7", "tap1", "p2", "rl1", "p1"),
                WireSegment("w8", "bbt2", "tap", "tap2", "p1"),
                WireSegment("w9", "tap2", "p2", "rl2", "p1"),
                WireSegment("w10", "bbt3", "tap", "tap3", "p1"),
                WireSegment("w11", "tap3", "p2", "rl3", "p1"),
                WireSegment("w12", "bbt3", "out", "vm1", "p1"),
                WireSegment("w13", "feed1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(15f, 3.8f), GridPoint(33f, 3.8f), GridPoint(33f, 14f))),
                WireSegment("w14", "bbt3", "out", "osc1", "ch2", waypoints = listOf(GridPoint(32f, 16f))),
                WireSegment("w15", "ac1", "neg", "gnd1", "gnd"),
                WireSegment("w16", "rl1", "p2", "gnd2", "gnd"),
                WireSegment("w17", "rl2", "p2", "gnd2", "gnd"),
                WireSegment("w18", "rl3", "p2", "gnd2", "gnd"),
                WireSegment("w19", "vm1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(37.5f, 11f), GridPoint(37.5f, 19f))),
                WireSegment("w20", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(35f, 19f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_bbt1", "MODULAR ENCLOSED 1600A COPPER BUSBAR TRUNKING (IP54)", 14f, 2.5f),
                CircuitAnnotation("ann_bbt2", "PLUG-IN MCCB / HRC TAP-OFF BOXES", 18f, 12.2f)
            )
        )
    }

    fun bbtVerticalRiserSystem(): CircuitProject {
        val ac1 = PlacedComponent("ac1", "ac_voltage", "MV_11KV", customLabel = "11kV Grid", x = 3f, y = 8f, numericParams = mapOf("amplitude" to 15556.0, "frequency" to 50.0))
        val tx1 = PlacedComponent("tx1", "xfmr_1ph", "TX_SUB", customLabel = "11kV/400V", x = 8f, y = 8f, numericParams = mapOf("primaryV" to 11000.0, "secondaryV" to 400.0, "ratedPower" to 1600.0, "windingR" to 0.2))
        val feed1 = PlacedComponent("feed1", "bbt_end_feed", "RISER_FEED", customLabel = "2500A Flange", x = 14f, y = 7f, numericParams = mapOf("ratedCurrent" to 2500.0, "ron" to 0.002), stringParams = mapOf("conductor" to "Copper (Cu)"))
        val tee1 = PlacedComponent("tee1", "bbt_tee", "RISER_TEE", customLabel = "Riser Tee", x = 20f, y = 7f, numericParams = mapOf("ratedCurrent" to 2000.0, "barR" to 0.003), stringParams = mapOf("conductor" to "Copper (Cu)"))

        val bbtF1 = PlacedComponent("bbt_f1", "bbt_trunking", "FL1_CU_BBT", customLabel = "Fl.1 Cu 1000A", x = 26f, y = 4f, numericParams = mapOf("ratedCurrent" to 1000.0, "lengthM" to 15.0, "systemV" to 400.0, "barR" to 0.004), stringParams = mapOf("conductor" to "Copper (Cu)", "enclosureIp" to "IP54 Indoor Steel"))
        val tapF1 = PlacedComponent("tap_f1", "bbt_tapoff", "TAP_FL1", customLabel = "200A Tap", x = 26f, y = 8f, rotationDeg = 90f, numericParams = mapOf("ratedCurrent" to 200.0, "closed" to 1.0, "ron" to 0.005))
        val loadF1 = PlacedComponent("rl_f1", "resistor", "FL1_PANEL", customLabel = "Floor 1 DB", x = 31f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 5.0, "powerRating" to 50000.0))

        val bbtF2 = PlacedComponent("bbt_f2", "bbt_trunking", "FL2_AL_BBT", customLabel = "Fl.2 Al 800A", x = 26f, y = 13f, numericParams = mapOf("ratedCurrent" to 800.0, "lengthM" to 24.0, "systemV" to 400.0, "barR" to 0.004), stringParams = mapOf("conductor" to "Aluminum (Al)", "enclosureIp" to "IP66 Outdoor Al"))
        val tapF2 = PlacedComponent("tap_f2", "bbt_tapoff", "TAP_FL2", customLabel = "160A Tap", x = 26f, y = 17f, rotationDeg = 90f, numericParams = mapOf("ratedCurrent" to 160.0, "closed" to 1.0, "ron" to 0.005))
        val loadF2 = PlacedComponent("rl_f2", "resistor", "FL2_PANEL", customLabel = "Floor 2 DB", x = 31f, y = 17f, rotationDeg = 90f, numericParams = mapOf("resistance" to 6.0, "powerRating" to 40000.0))

        val vm1 = PlacedComponent("vm1", "voltmeter_digital", "V_RISER", x = 23f, y = 10f, rotationDeg = 90f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_PRI", x = 4f, y = 13f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_SEC", x = 14f, y = 13f)
        val gnd3 = PlacedComponent("gnd3", "ground", "GND_FL", x = 31f, y = 22f)

        return CircuitProject(
            id = "tpl_bbt_vertical_riser",
            name = "BBT Vertical Riser & Floor Busway System",
            description = "11kV/400V substation transformer feeding a BBT riser tee that branches into Floor 1 Copper (1000A) and Floor 2 Aluminum (800A) enclosed busbar runs with tap-off panels.",
            folder = "Power Systems",
            isTemplate = true,
            components = listOf(ac1, tx1, feed1, tee1, bbtF1, tapF1, loadF1, bbtF2, tapF2, loadF2, vm1, gnd1, gnd2, gnd3),
            wires = listOf(
                WireSegment("w1", "ac1", "pos", "tx1", "p1"),
                WireSegment("w2", "ac1", "neg", "gnd1", "gnd"),
                WireSegment("w3", "tx1", "p2", "gnd1", "gnd"),
                WireSegment("w4", "tx1", "s1", "feed1", "p1"),
                WireSegment("w5", "tx1", "s2", "gnd2", "gnd"),
                WireSegment("w6", "feed1", "p2", "tee1", "in"),
                WireSegment("w7", "tee1", "b1", "bbt_f1", "in"),
                WireSegment("w8", "bbt_f1", "tap", "tap_f1", "p1"),
                WireSegment("w9", "tap_f1", "p2", "rl_f1", "p1"),
                WireSegment("w10", "tee1", "b2", "bbt_f2", "in"),
                WireSegment("w11", "bbt_f2", "tap", "tap_f2", "p1"),
                WireSegment("w12", "tap_f2", "p2", "rl_f2", "p1"),
                WireSegment("w13", "tee1", "out", "vm1", "p1"),
                WireSegment("w14", "vm1", "p2", "gnd2", "gnd"),
                WireSegment("w15", "rl_f1", "p2", "gnd3", "gnd", waypoints = listOf(GridPoint(34f, 10f), GridPoint(34f, 21f))),
                WireSegment("w16", "rl_f2", "p2", "gnd3", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_vr1", "SUBSTATION FEED -> RISER TEE", 8f, 2.5f),
                CircuitAnnotation("ann_vr2", "FLOOR 1 (CU) & FLOOR 2 (AL) BUSWAYS", 24f, 1.8f)
            )
        )
    }

    fun threePhaseHybridSolarSystem(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_STRING", customLabel = "16s2p PV 640V", x = 4f, y = 7f, numericParams = mapOf("seriesCount" to 16.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))
        val bat = PlacedComponent("bat1", "li_ion_battery", "HV_BAT", customLabel = "400V Li-Ion", x = 11f, y = 14f, numericParams = mapOf("nominalV" to 400.0, "capacityAh" to 150.0, "internalR" to 0.03, "socPercent" to 88.0))
        val inv = PlacedComponent("inv1", "solar_hybrid_3ph", "HIV3_25K", customLabel = "25kW 3φ Hybrid", x = 11f, y = 7f, numericParams = mapOf("ratedKw" to 25.0, "acVll" to 400.0, "frequency" to 50.0, "efficiency" to 97.5))
        val rL1 = PlacedComponent("rl1", "resistor", "LOAD_L1", x = 19f, y = 4f, numericParams = mapOf("resistance" to 20.0, "powerRating" to 5000.0))
        val rL2 = PlacedComponent("rl2", "resistor", "LOAD_L2", x = 19f, y = 7f, numericParams = mapOf("resistance" to 20.0, "powerRating" to 5000.0))
        val rL3 = PlacedComponent("rl3", "resistor", "LOAD_L3", x = 19f, y = 10f, numericParams = mapOf("resistance" to 20.0, "powerRating" to 5000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_4ch", "OSC_3PH", x = 25f, y = 13f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 7f, y = 17f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_WYE", x = 24f, y = 7f)

        return CircuitProject(
            id = "tpl_3ph_hybrid_solar",
            name = "3-Phase Hybrid Solar + Battery Microgrid",
            description = "Commercial 25kW 3-Phase Hybrid Solar Inverter (400V L-L, 50Hz) fed by PV string array and 400V Li-Ion battery supplying balanced 3φ Wye loads with 4-channel oscilloscope.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(pv, bat, inv, rL1, rL2, rL3, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "inv1", "dcp"),
                WireSegment("w2", "bat1", "pos", "inv1", "batp"),
                WireSegment("w3", "pv1", "neg", "gnd1", "gnd"),
                WireSegment("w4", "bat1", "neg", "gnd1", "gnd"),
                WireSegment("w5", "inv1", "dcn", "gnd1", "gnd"),
                WireSegment("w6", "inv1", "u", "rl1", "p1"),
                WireSegment("w7", "inv1", "v", "rl2", "p1"),
                WireSegment("w8", "inv1", "w", "rl3", "p1"),
                WireSegment("w9", "rl1", "p2", "gnd2", "gnd"),
                WireSegment("w10", "rl2", "p2", "gnd2", "gnd"),
                WireSegment("w11", "rl3", "p2", "gnd2", "gnd"),
                WireSegment("w12", "inv1", "u", "osc1", "ch1", waypoints = listOf(GridPoint(14f, 6f), GridPoint(14f, 12f))),
                WireSegment("w13", "inv1", "v", "osc1", "ch2", waypoints = listOf(GridPoint(14.5f, 7f), GridPoint(14.5f, 13f))),
                WireSegment("w14", "inv1", "w", "osc1", "ch3", waypoints = listOf(GridPoint(15f, 8f), GridPoint(15f, 14f))),
                WireSegment("w15", "inv1", "dcp", "osc1", "ch4", waypoints = listOf(GridPoint(9f, 2f), GridPoint(27f, 2f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_3ph1", "PV STRING + 400V HV BATTERY", 4f, 3f),
                CircuitAnnotation("ann_3ph2", "3φ 400V L-L BALANCED WYE OUTPUT", 17f, 2f)
            )
        )
    }

    fun solarOnGridSystem(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_5KW", customLabel = "12s1p PV Array", x = 3f, y = 7f, numericParams = mapOf("seriesCount" to 12.0, "parallelStrings" to 1.0, "irradiance" to 1000.0))
        val iso = PlacedComponent("iso1", "isolator", "DC_ISO", x = 8f, y = 6f, numericParams = mapOf("closed" to 1.0, "ron" to 0.005))
        val inv = PlacedComponent("inv1", "ongrid_inverter", "GTI_5KW", customLabel = "5kW 1φ On-Grid", x = 13f, y = 7f, numericParams = mapOf("ratedKw" to 5.0, "acVrms" to 232.0, "frequency" to 50.0, "efficiency" to 97.8))
        val mcbPv = PlacedComponent("cb1", "mcb", "AC_MCB_PV", x = 18f, y = 6f, numericParams = mapOf("ratedCurrent" to 32.0, "closed" to 1.0))
        val bus = PlacedComponent("bus1", "busbar", "AC_MAIN_DB", x = 23f, y = 7f, numericParams = mapOf("ampacity" to 100.0))
        val load = PlacedComponent("rl1", "resistor", "HOME_LOAD", x = 23f, y = 13f, rotationDeg = 90f, numericParams = mapOf("resistance" to 26.0, "powerRating" to 5000.0))
        val mcbGrid = PlacedComponent("cb2", "mcb", "GRID_MCB", x = 28f, y = 7f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))
        val grid = PlacedComponent("grid1", "grid_connection", "UTILITY_GRID", customLabel = "230V 50Hz Grid", x = 33f, y = 8f, numericParams = mapOf("voltageRms" to 230.0, "frequency" to 50.0, "gridR" to 0.05))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_GTI", x = 29f, y = 14f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 8f, y = 12f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_AC", x = 28f, y = 18f)

        return CircuitProject(
            id = "tpl_solar_ongrid_system",
            name = "On-Grid Solar PV System (Grid-Tied)",
            description = "Complete 5kW single-phase grid-tied solar PV system with DC isolator, MPPT on-grid inverter, AC breakers, distribution busbar, home load, and 230V utility grid tie.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(pv, iso, inv, mcbPv, bus, load, mcbGrid, grid, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "iso1", "p1"),
                WireSegment("w2", "iso1", "p2", "inv1", "dcp"),
                WireSegment("w3", "inv1", "ac1", "cb1", "p1"),
                WireSegment("w4", "cb1", "p2", "bus1", "b1"),
                WireSegment("w5", "bus1", "b2", "rl1", "p1"),
                WireSegment("w6", "bus1", "b3", "cb2", "p1"),
                WireSegment("w7", "cb2", "p2", "grid1", "pos"),
                WireSegment("w8", "bus1", "b1", "osc1", "ch1", waypoints = listOf(GridPoint(21f, 16f), GridPoint(26f, 16f), GridPoint(26f, 13f))),
                WireSegment("w9", "grid1", "pos", "osc1", "ch2", waypoints = listOf(GridPoint(35f, 6f), GridPoint(35f, 19.5f), GridPoint(26.5f, 19.5f), GridPoint(26.5f, 15f))),
                WireSegment("w10", "pv1", "neg", "gnd1", "gnd"),
                WireSegment("w11", "inv1", "dcn", "gnd1", "gnd"),
                WireSegment("w12", "inv1", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(15f, 17f))),
                WireSegment("w13", "rl1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(23f, 17f))),
                WireSegment("w14", "grid1", "neg", "gnd2", "gnd", waypoints = listOf(GridPoint(33f, 17f))),
                WireSegment("w15", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(29f, 17f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_og1", "PV ARRAY + DC ISOLATOR -> ON-GRID INVERTER", 3f, 3f),
                CircuitAnnotation("ann_og2", "MAIN DB -> HOME LOAD & UTILITY GRID TIE", 21f, 3f)
            )
        )
    }

    fun solarOffGridSystem(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_OFF", customLabel = "4s2p PV 190V", x = 3f, y = 6f, numericParams = mapOf("seriesCount" to 4.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))
        val iso = PlacedComponent("iso1", "isolator", "PV_ISO", x = 8f, y = 5f, numericParams = mapOf("closed" to 1.0, "ron" to 0.005))
        val mppt = PlacedComponent("mppt1", "mppt_controller", "MPPT_48V", x = 13f, y = 6f, numericParams = mapOf("vOutTarget" to 48.0, "efficiency" to 98.0))
        val bat = PlacedComponent("bat1", "li_ion_battery", "BAT_48V", customLabel = "48V 200Ah LFP", x = 13f, y = 13f, numericParams = mapOf("nominalV" to 48.0, "capacityAh" to 200.0, "internalR" to 0.02, "socPercent" to 90.0))
        val fuse = PlacedComponent("f1", "fuse", "F_BAT", x = 17f, y = 11f, numericParams = mapOf("ratedCurrent" to 150.0))
        val inv = PlacedComponent("inv1", "offgrid_inverter", "OGI_5KW", customLabel = "5kW Off-Grid", x = 20f, y = 7f, numericParams = mapOf("ratedKw" to 5.0, "acVrms" to 230.0, "frequency" to 50.0, "efficiency" to 94.5))
        val mcb = PlacedComponent("cb1", "mcb", "AC_MCB", x = 24f, y = 6f, numericParams = mapOf("ratedCurrent" to 32.0, "closed" to 1.0))
        val watt = PlacedComponent("w1", "wattmeter", "W_OFF", x = 29f, y = 6f)
        val load = PlacedComponent("rl1", "resistor", "OFFGRID_LOAD", x = 33f, y = 8f, rotationDeg = 90f, numericParams = mapOf("resistance" to 26.5, "powerRating" to 5000.0))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_OGI", x = 27f, y = 13f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 10f, y = 17f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_AC", x = 29f, y = 17f)

        return CircuitProject(
            id = "tpl_solar_offgrid_system",
            name = "Off-Grid Solar PV + Battery System",
            description = "Stand-alone off-grid solar PV system with MPPT charge controller, fused 48V Li-Ion battery bank, 5kW pure-sine off-grid inverter, AC breaker, and wattmeter-monitored load.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(pv, iso, mppt, bat, fuse, inv, mcb, watt, load, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "iso1", "p1"),
                WireSegment("w2", "iso1", "p2", "mppt1", "pv_p"),
                WireSegment("w3", "mppt1", "bat_p", "inv1", "dcp"),
                WireSegment("w4", "bat1", "pos", "f1", "p1"),
                WireSegment("w5", "f1", "p2", "inv1", "dcp"),
                WireSegment("w6", "inv1", "ac1", "cb1", "p1"),
                WireSegment("w7", "cb1", "p2", "w1", "in"),
                WireSegment("w8", "w1", "out", "rl1", "p1"),
                WireSegment("w9", "cb1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(26f, 10f), GridPoint(23.5f, 10f), GridPoint(23.5f, 12f))),
                WireSegment("w10", "bat1", "pos", "osc1", "ch2", waypoints = listOf(GridPoint(13f, 9.5f), GridPoint(21f, 9.5f), GridPoint(21f, 14f))),
                WireSegment("w11", "pv1", "neg", "gnd1", "gnd"),
                WireSegment("w12", "mppt1", "gnd", "gnd1", "gnd"),
                WireSegment("w13", "bat1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(13f, 16f))),
                WireSegment("w14", "inv1", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(14.5f, 8f), GridPoint(14.5f, 16f))),
                WireSegment("w15", "inv1", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(22f, 16f))),
                WireSegment("w16", "w1", "ref", "gnd2", "gnd"),
                WireSegment("w17", "rl1", "p2", "gnd2", "gnd"),
                WireSegment("w18", "osc1", "gnd", "gnd2", "gnd")
            ),
            annotations = listOf(
                CircuitAnnotation("ann_ofg1", "PV + MPPT + 48V FUSED BATTERY BANK", 3f, 2.5f),
                CircuitAnnotation("ann_ofg2", "STAND-ALONE 230VAC PURE SINE OUTPUT", 20f, 2.5f)
            )
        )
    }

    fun solarHybridSystem(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_HYB", customLabel = "10s2p PV Array", x = 3f, y = 6f, numericParams = mapOf("seriesCount" to 10.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))
        val iso = PlacedComponent("iso1", "isolator", "PV_ISO", x = 8f, y = 5f, numericParams = mapOf("closed" to 1.0))
        val bat = PlacedComponent("bat1", "li_ion_battery", "BAT_48V", customLabel = "48V Hybrid Bat", x = 5f, y = 14f, numericParams = mapOf("nominalV" to 48.0, "capacityAh" to 200.0, "internalR" to 0.02, "socPercent" to 85.0))
        val fuse = PlacedComponent("f1", "fuse", "F_BAT", x = 9f, y = 12f, numericParams = mapOf("ratedCurrent" to 200.0))
        val inv = PlacedComponent("inv1", "hybrid_inverter", "HIV_8KW", customLabel = "8kW 1φ Hybrid", x = 13f, y = 6f, numericParams = mapOf("ratedKw" to 8.0, "acVrms" to 230.0, "frequency" to 50.0, "efficiency" to 96.5))
        val mcbOut = PlacedComponent("cb1", "mcb", "UPS_MCB", x = 19f, y = 5f, numericParams = mapOf("ratedCurrent" to 40.0, "closed" to 1.0))
        val bus = PlacedComponent("bus1", "busbar", "BACKUP_BUS", x = 24f, y = 6f, numericParams = mapOf("ampacity" to 125.0))
        val load = PlacedComponent("rl1", "resistor", "CRITICAL_LOAD", x = 24f, y = 12f, rotationDeg = 90f, numericParams = mapOf("resistance" to 18.0, "powerRating" to 8000.0))
        val mcbGrid = PlacedComponent("cb2", "mcb", "GRID_TIE_CB", x = 29f, y = 6f, numericParams = mapOf("ratedCurrent" to 63.0, "closed" to 1.0))
        val grid = PlacedComponent("grid1", "grid_connection", "UTILITY_GRID", customLabel = "230V 50Hz Grid", x = 34f, y = 7f, numericParams = mapOf("voltageRms" to 230.0, "frequency" to 50.0, "gridR" to 0.05))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_HYB", x = 30f, y = 13f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 8f, y = 18f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_AC", x = 29f, y = 18f)

        return CircuitProject(
            id = "tpl_solar_hybrid_system",
            name = "Hybrid Solar PV + Battery + Grid Backup",
            description = "8kW single-phase Hybrid Solar Inverter combining PV string, fused 48V Li-Ion storage, critical backup UPS bus, and 230V utility grid tie.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(pv, iso, bat, fuse, inv, mcbOut, bus, load, mcbGrid, grid, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "iso1", "p1"),
                WireSegment("w2", "iso1", "p2", "inv1", "dcp"),
                WireSegment("w3", "bat1", "pos", "f1", "p1"),
                WireSegment("w4", "f1", "p2", "inv1", "batp", waypoints = listOf(GridPoint(13f, 12f))),
                WireSegment("w5", "inv1", "ac1", "cb1", "p1"),
                WireSegment("w6", "cb1", "p2", "bus1", "b1"),
                WireSegment("w7", "bus1", "b2", "rl1", "p1"),
                WireSegment("w8", "bus1", "b3", "cb2", "p1"),
                WireSegment("w9", "cb2", "p2", "grid1", "pos"),
                WireSegment("w10", "bus1", "b1", "osc1", "ch1", waypoints = listOf(GridPoint(21f, 6f), GridPoint(21f, 15.5f), GridPoint(27f, 15.5f), GridPoint(27f, 12f))),
                WireSegment("w11", "bat1", "pos", "osc1", "ch2", waypoints = listOf(GridPoint(5f, 10f), GridPoint(19.5f, 10f), GridPoint(19.5f, 16f), GridPoint(27.5f, 16f), GridPoint(27.5f, 14f))),
                WireSegment("w12", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 17f))),
                WireSegment("w13", "bat1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(5f, 17f))),
                WireSegment("w14", "inv1", "dcn", "gnd1", "gnd", waypoints = listOf(GridPoint(11f, 9f), GridPoint(14f, 9f), GridPoint(14f, 17f))),
                WireSegment("w15", "inv1", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(15f, 17f))),
                WireSegment("w16", "rl1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(24f, 17f))),
                WireSegment("w17", "grid1", "neg", "gnd2", "gnd", waypoints = listOf(GridPoint(34f, 17f))),
                WireSegment("w18", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(30f, 17f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_hyb1", "PV ARRAY + FUSED 48V BATTERY -> HYBRID INV", 3f, 2.5f),
                CircuitAnnotation("ann_hyb2", "CRITICAL BACKUP BUS <-> UTILITY GRID", 22f, 2.5f)
            )
        )
    }

    fun solarNetMeteringDiagram(): CircuitProject {
        val pv = PlacedComponent("pv1", "pv_array", "PV_ROOF", customLabel = "12s2p Roof PV", x = 3f, y = 7f, numericParams = mapOf("seriesCount" to 12.0, "parallelStrings" to 2.0, "irradiance" to 1000.0))
        val iso = PlacedComponent("iso1", "isolator", "DC_DISCO", x = 8f, y = 6f, numericParams = mapOf("closed" to 1.0))
        val vmDc = PlacedComponent("vm1", "voltmeter_digital", "V_PV_DC", x = 8f, y = 11f, rotationDeg = 90f)
        val inv = PlacedComponent("inv1", "ongrid_inverter", "SOLAR_GTI", customLabel = "10kW On-Grid", x = 13f, y = 7f, numericParams = mapOf("ratedKw" to 10.0, "acVrms" to 234.0, "frequency" to 50.0, "efficiency" to 98.0))
        val pvMtr = PlacedComponent("pmtr1", "energy_meter", "PV_GEN_KWH", customLabel = "Solar kWh", x = 18f, y = 6f)
        val bus = PlacedComponent("bus1", "busbar", "MAIN_DB", customLabel = "Main AC Panel", x = 23f, y = 7f, numericParams = mapOf("ampacity" to 200.0))
        val load = PlacedComponent("rl1", "resistor", "HOUSE_LOAD", x = 23f, y = 13f, rotationDeg = 90f, numericParams = mapOf("resistance" to 20.0, "powerRating" to 10000.0))
        val netMtr = PlacedComponent("netm1", "bidirectional_meter", "NET_METER", customLabel = "Bi-Dir Import/Export", x = 28f, y = 7f)
        val gridCb = PlacedComponent("cb1", "mcb", "MAIN_CB", x = 33f, y = 7f, numericParams = mapOf("ratedCurrent" to 100.0, "closed" to 1.0))
        val grid = PlacedComponent("grid1", "grid_connection", "UTILITY_GRID", customLabel = "230V Utility", x = 38f, y = 8f, numericParams = mapOf("voltageRms" to 230.0, "frequency" to 50.0, "gridR" to 0.05))
        val osc = PlacedComponent("osc1", "oscilloscope_2ch", "OSC_NETM", x = 33f, y = 14f)
        val gnd1 = PlacedComponent("gnd1", "ground", "GND_DC", x = 11f, y = 16f)
        val gnd2 = PlacedComponent("gnd2", "ground", "GND_AC", x = 30f, y = 18f)

        return CircuitProject(
            id = "tpl_solar_net_metering",
            name = "Solar Net Metering System Diagram",
            description = "Full solar net-metering single-line schematic: Roof PV Array -> DC Disconnect -> On-Grid Inverter -> Solar Generation Meter -> Main AC Panel -> Home Load & Bidirectional Import/Export Net Meter -> Utility Grid.",
            folder = "Renewable Energy",
            isTemplate = true,
            components = listOf(pv, iso, vmDc, inv, pvMtr, bus, load, netMtr, gridCb, grid, osc, gnd1, gnd2),
            wires = listOf(
                WireSegment("w1", "pv1", "pos", "iso1", "p1"),
                WireSegment("w2", "iso1", "p2", "inv1", "dcp"),
                WireSegment("w3", "iso1", "p2", "vm1", "p1"),
                WireSegment("w4", "inv1", "ac1", "pmtr1", "p1"),
                WireSegment("w5", "pmtr1", "p2", "bus1", "b1"),
                WireSegment("w6", "bus1", "b2", "rl1", "p1"),
                WireSegment("w7", "bus1", "b3", "netm1", "p1"),
                WireSegment("w8", "netm1", "p2", "cb1", "p1"),
                WireSegment("w9", "cb1", "p2", "grid1", "pos"),
                WireSegment("w10", "pmtr1", "p2", "osc1", "ch1", waypoints = listOf(GridPoint(20f, 9.5f), GridPoint(29f, 9.5f), GridPoint(29f, 13f))),
                WireSegment("w11", "netm1", "p2", "osc1", "ch2", waypoints = listOf(GridPoint(30f, 11f), GridPoint(29.5f, 11f), GridPoint(29.5f, 15f))),
                WireSegment("w12", "pv1", "neg", "gnd1", "gnd", waypoints = listOf(GridPoint(3f, 15f))),
                WireSegment("w13", "vm1", "p2", "gnd1", "gnd", waypoints = listOf(GridPoint(8f, 15f))),
                WireSegment("w14", "inv1", "dcn", "gnd1", "gnd"),
                WireSegment("w15", "inv1", "ac2", "gnd2", "gnd", waypoints = listOf(GridPoint(15f, 17f))),
                WireSegment("w16", "rl1", "p2", "gnd2", "gnd", waypoints = listOf(GridPoint(23f, 17f))),
                WireSegment("w17", "grid1", "neg", "gnd2", "gnd", waypoints = listOf(GridPoint(38f, 17f))),
                WireSegment("w18", "osc1", "gnd", "gnd2", "gnd", waypoints = listOf(GridPoint(33f, 17f)))
            ),
            annotations = listOf(
                CircuitAnnotation("ann_nm1", "1. PV + ON-GRID INVERTER + PV kWh METER", 3f, 2.5f),
                CircuitAnnotation("ann_nm2", "2. MAIN PANEL & HOME LOAD", 21f, 2.5f),
                CircuitAnnotation("ann_nm3", "3. BIDIRECTIONAL NET METER <-> GRID", 29f, 4f)
            )
        )
    }
}
