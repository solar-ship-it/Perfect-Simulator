package com.example.domain.registry

import com.example.domain.model.*

object CircuitTemplates {

    fun getAllTemplates(): List<CircuitProject> = listOf(
        rcLowPassFilter(),
        fullWaveBridgeRectifier(),
        zenerRegulatorLed(),
        mosfetPwmSwitch(),
        dcMotorDrive(),
        solarBatterySystem(),
        digitalHalfAdderLab()
    )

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
                WireSegment("w7", "g1", "gnd", "osc1", "gnd")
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
                WireSegment("w2", "inA", "out", "and1", "a"),
                WireSegment("w3", "clkB", "clk", "xor1", "b"),
                WireSegment("w4", "clkB", "clk", "and1", "b"),
                WireSegment("w5", "xor1", "y", "la1", "d0"),
                WireSegment("w6", "and1", "y", "la1", "d1"),
                WireSegment("w7", "clkB", "clk", "la1", "d2")
            )
        )
    }
}
