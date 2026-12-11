package com.example.domain.registry

import com.example.domain.model.*

internal object BasicAndSourceComponents {
    private val twoPinH = listOf(
        PinDefinition("p1", "1", -2f, 0f, PinElectricalType.PASSIVE),
        PinDefinition("p2", "2", 2f, 0f, PinElectricalType.PASSIVE)
    )
    private val threePinPot = listOf(
        PinDefinition("p1", "A", -2f, 0f, PinElectricalType.PASSIVE),
        PinDefinition("p2", "B", 2f, 0f, PinElectricalType.PASSIVE),
        PinDefinition("wiper", "W", 0f, -2f, PinElectricalType.PASSIVE)
    )
    private val sourcePinsV = listOf(
        PinDefinition("pos", "+", 0f, -2f, PinElectricalType.POWER_POS),
        PinDefinition("neg", "-", 0f, 2f, PinElectricalType.POWER_NEG)
    )
    private val singlePinTop = listOf(
        PinDefinition("gnd", "GND", 0f, -1f, PinElectricalType.GROUND)
    )
    private val fourPinXfmr = listOf(
        PinDefinition("p1", "P+", -2f, -1f, PinElectricalType.PASSIVE),
        PinDefinition("p2", "P-", -2f, 1f, PinElectricalType.PASSIVE),
        PinDefinition("s1", "S+", 2f, -1f, PinElectricalType.PASSIVE),
        PinDefinition("s2", "S-", 2f, 1f, PinElectricalType.PASSIVE)
    )

    fun all(): List<ComponentSpec> = listOf(
        // A. Basic Electrical Components
        ComponentSpec(
            typeId = "resistor", name = "Resistor", refPrefix = "R",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.RESISTOR,
            description = "Linear axial/chip resistor obeying Ohm's Law (V = I·R) with thermal drift.",
            datasheetSummary = "1Ω–100MΩ, 0.25W–50W, ±1% tolerance, TCR 100 ppm/°C",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("resistance", "Resistance", "Ω", 1000.0, 0.001, 1e9),
                ParameterDefinition("powerRating", "Power Rating", "W", 0.5, 0.05, 10000.0),
                ParameterDefinition("tolerance", "Tolerance", "%", 1.0, 0.01, 20.0),
                ParameterDefinition("tcr", "Temp Coeff", "ppm/°C", 100.0, -5000.0, 5000.0),
                ParameterDefinition("tempC", "Initial Temp", "°C", 25.0, -55.0, 200.0),
                ParameterDefinition("model", "Component Model", "", 0.0, options = listOf("Realistic Thermal", "Ideal Linear"), defaultOption = "Realistic Thermal")
            )
        ),
        ComponentSpec(
            typeId = "var_resistor", name = "Variable Resistor (Rheostat)", refPrefix = "RV",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.VAR_RESISTOR,
            description = "Two-terminal adjustable rheostat with slider position control.",
            datasheetSummary = "10Ω–1MΩ, Slider 0–100%, 2W linear taper",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("maxResistance", "Max Resistance", "Ω", 10000.0, 1.0, 1e8),
                ParameterDefinition("wiperPos", "Wiper Position", "%", 50.0, 0.1, 100.0),
                ParameterDefinition("powerRating", "Power Rating", "W", 2.0, 0.1, 500.0)
            )
        ),
        ComponentSpec(
            typeId = "potentiometer", name = "Potentiometer", refPrefix = "POT",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.POTENTIOMETER,
            description = "Three-terminal resistive divider with adjustable wiper ratio.",
            datasheetSummary = "1kΩ–1MΩ, Linear/Log taper, 0.5W",
            pins = threePinPot,
            parameters = listOf(
                ParameterDefinition("resistance", "Total Resistance", "Ω", 10000.0, 10.0, 1e7),
                ParameterDefinition("wiperPos", "Wiper Ratio", "%", 50.0, 1.0, 99.0),
                ParameterDefinition("powerRating", "Power Rating", "W", 0.5, 0.05, 50.0)
            )
        ),
        ComponentSpec(
            typeId = "capacitor", name = "Capacitor", refPrefix = "C",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.CAPACITOR,
            description = "Non-polarized capacitor with ESR, leakage resistance, and dielectric selection.",
            datasheetSummary = "1pF–10mF, 6.3V–1000V, C0G/X7R/Film",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("capacitance", "Capacitance", "F", 100e-6, 1e-12, 100.0),
                ParameterDefinition("voltageRating", "Voltage Rating", "V", 50.0, 1.0, 10000.0),
                ParameterDefinition("esr", "ESR", "Ω", 0.05, 0.0, 1000.0),
                ParameterDefinition("leakageR", "Leakage R", "Ω", 1e8, 1e3, 1e12),
                ParameterDefinition("initialV", "Initial Voltage", "V", 0.0, -1000.0, 1000.0),
                ParameterDefinition("dielectric", "Dielectric", "", 0.0, options = listOf("Ceramic X7R", "Film Polypropylene", "Mica C0G", "Ideal"), defaultOption = "Ceramic X7R")
            )
        ),
        ComponentSpec(
            typeId = "var_capacitor", name = "Variable Capacitor", refPrefix = "CV",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.CAPACITOR,
            description = "Tunable air/trimmer capacitor for RF and resonant tank circuits.",
            datasheetSummary = "5pF–500pF tunable, Q > 1000",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("capacitance", "Tuned Capacitance", "F", 100e-12, 1e-12, 1e-6),
                ParameterDefinition("voltageRating", "Voltage Rating", "V", 250.0, 5.0, 5000.0),
                ParameterDefinition("esr", "ESR", "Ω", 0.02, 0.0, 50.0)
            )
        ),
        ComponentSpec(
            typeId = "polarized_capacitor", name = "Polarized Capacitor (Electrolytic)", refPrefix = "CE",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.POLARIZED_CAP,
            description = "High-capacitance aluminum/tantalum electrolytic capacitor; reverse voltage flagged by DRC.",
            datasheetSummary = "1µF–100mF, 6.3V–450V, Polarized + / -",
            pins = listOf(
                PinDefinition("pos", "+", -2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("neg", "-", 2f, 0f, PinElectricalType.POWER_NEG)
            ),
            parameters = listOf(
                ParameterDefinition("capacitance", "Capacitance", "F", 470e-6, 1e-7, 10.0),
                ParameterDefinition("voltageRating", "Voltage Rating", "V", 35.0, 2.5, 600.0),
                ParameterDefinition("esr", "ESR", "Ω", 0.12, 0.001, 50.0),
                ParameterDefinition("leakageR", "Leakage R", "Ω", 1e6, 1e3, 1e10),
                ParameterDefinition("initialV", "Initial Voltage", "V", 0.0, 0.0, 600.0)
            )
        ),
        ComponentSpec(
            typeId = "inductor", name = "Inductor", refPrefix = "L",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.INDUCTOR,
            description = "Magnetic energy storage coil (V = L·dI/dt) with DC winding resistance.",
            datasheetSummary = "1µH–10H, DCR 0.01Ω–50Ω, saturation rating",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("inductance", "Inductance", "H", 10e-3, 1e-9, 1000.0),
                ParameterDefinition("dcr", "Winding Resistance", "Ω", 0.2, 0.0, 1000.0),
                ParameterDefinition("currentRating", "Saturation Current", "A", 5.0, 0.01, 5000.0),
                ParameterDefinition("initialI", "Initial Current", "A", 0.0, -500.0, 500.0)
            )
        ),
        ComponentSpec(
            typeId = "var_inductor", name = "Variable Inductor", refPrefix = "LV",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.INDUCTOR,
            description = "Slug-tuned adjustable inductor for resonant matching.",
            datasheetSummary = "10µH–100mH adjustable ferrite core",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("inductance", "Inductance", "H", 1e-3, 1e-8, 10.0),
                ParameterDefinition("dcr", "Winding Resistance", "Ω", 0.5, 0.0, 200.0)
            )
        ),
        ComponentSpec(
            typeId = "transformer", name = "Transformer (Ideal/Realistic)", refPrefix = "T",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.TRANSFORMER,
            description = "Magnetically coupled two-winding transformer with turns ratio, core loss & leakage.",
            datasheetSummary = "Turns ratio Np:Ns, 50/60Hz–100kHz, galvanic isolation",
            pins = fourPinXfmr,
            parameters = listOf(
                ParameterDefinition("primaryV", "Primary Voltage", "V", 230.0, 1.0, 500000.0),
                ParameterDefinition("secondaryV", "Secondary Voltage", "V", 24.0, 0.5, 500000.0),
                ParameterDefinition("ratedPower", "Rated Power", "VA", 500.0, 1.0, 1e8),
                ParameterDefinition("frequency", "Frequency", "Hz", 50.0, 1.0, 1e6),
                ParameterDefinition("windingR", "Winding Resistance", "Ω", 0.5, 0.001, 1000.0),
                ParameterDefinition("efficiency", "Efficiency", "%", 96.0, 50.0, 99.9)
            )
        ),
        ComponentSpec(
            typeId = "autotransformer", name = "Autotransformer (Variac)", refPrefix = "AT",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.AUTOTRANSFORMER,
            description = "Single-winding tapped transformer with adjustable tap ratio.",
            datasheetSummary = "0–120% tap ratio, shared neutral",
            pins = listOf(
                PinDefinition("in", "IN", -2f, -1f),
                PinDefinition("tap", "TAP", 2f, 0f),
                PinDefinition("com", "COM", -2f, 1f)
            ),
            parameters = listOf(
                ParameterDefinition("tapRatio", "Tap Ratio", "%", 50.0, 1.0, 120.0),
                ParameterDefinition("ratedPower", "Rated Power", "VA", 1000.0, 10.0, 1e7)
            )
        ),
        ComponentSpec(
            typeId = "mutual_inductor", name = "Mutual Inductor", refPrefix = "K",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.TRANSFORMER,
            description = "Coupled pair of coils with coupling coefficient k (0..1).",
            datasheetSummary = "L1, L2, Coupling k = 0.98",
            pins = fourPinXfmr,
            parameters = listOf(
                ParameterDefinition("l1", "Primary L1", "H", 10e-3, 1e-7, 100.0),
                ParameterDefinition("l2", "Secondary L2", "H", 10e-3, 1e-7, 100.0),
                ParameterDefinition("couplingK", "Coupling k", "", 0.98, 0.0, 0.9999)
            )
        ),
        ComponentSpec(
            typeId = "fuse", name = "Fuse", refPrefix = "F",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.FUSE,
            description = "Overcurrent sacrificial link; opens automatically if |I| exceeds rated trip current.",
            datasheetSummary = "0.1A–400A Fast/Slow blow, I²t trip",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("ratedCurrent", "Rated Current", "A", 5.0, 0.01, 2000.0),
                ParameterDefinition("resistance", "Cold Resistance", "Ω", 0.02, 0.001, 10.0)
            )
        ),
        ComponentSpec(
            typeId = "circuit_breaker", name = "Circuit Breaker", refPrefix = "CB",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.BREAKER,
            description = "Resettable thermal-magnetic circuit breaker with trip diagnostics.",
            datasheetSummary = "6A–1600A, Curve B/C/D, Trip status",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("ratedCurrent", "Rated Current", "A", 16.0, 0.5, 5000.0),
                ParameterDefinition("closed", "State (1=Closed,0=Open)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "switch_spst", name = "Switch (SPST)", refPrefix = "SW",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.SWITCH,
            description = "Single-pole single-throw toggle switch controllable during simulation.",
            datasheetSummary = "Ron = 10mΩ, Roff = 100MΩ",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("closed", "Closed (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0),
                ParameterDefinition("ron", "ON Resistance", "Ω", 0.01, 0.0001, 10.0)
            )
        ),
        ComponentSpec(
            typeId = "switch_spdt", name = "Two-Way / SPDT Switch", refPrefix = "SW2",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.SWITCH,
            description = "Single-pole double-throw changeover / two-way staircase switch selecting between L1 and L2.",
            datasheetSummary = "16A 250VAC Two-Way / SPDT Changeover",
            pins = listOf(
                PinDefinition("com", "COM", -2f, 0f, PinElectricalType.PASSIVE),
                PinDefinition("n1", "L1", 2f, -1f, PinElectricalType.PASSIVE),
                PinDefinition("n2", "L2", 2f, 1f, PinElectricalType.PASSIVE)
            ),
            parameters = listOf(
                ParameterDefinition("position", "Throw (0=L1, 1=L2)", "", 0.0, 0.0, 1.0),
                ParameterDefinition("ron", "Contact R", "Ω", 0.01, 0.0001, 10.0)
            )
        ),
        ComponentSpec(
            typeId = "push_button", name = "Push Button (NO/NC)", refPrefix = "PB",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.PUSH_BUTTON,
            description = "Momentary normally-open or normally-closed pushbutton.",
            datasheetSummary = "Momentary tactile contact, 5A 250VAC",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("pressed", "Pressed (1=Yes, 0=No)", "", 0.0, 0.0, 1.0),
                ParameterDefinition("normallyClosed", "NC Mode (1=NC, 0=NO)", "", 0.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "relay", name = "Electromechanical Relay", refPrefix = "RLY",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.RELAY,
            description = "Coil-actuated switch closing load contacts when coil voltage exceeds pickup threshold.",
            datasheetSummary = "Coil 5V/12V/24V, Contact 10A 250VAC",
            pins = listOf(
                PinDefinition("c1", "COIL+", -2f, -1f, PinElectricalType.CONTROL),
                PinDefinition("c2", "COIL-", -2f, 1f, PinElectricalType.CONTROL),
                PinDefinition("no", "COM", 2f, -1f, PinElectricalType.PASSIVE),
                PinDefinition("com", "NO", 2f, 1f, PinElectricalType.PASSIVE)
            ),
            parameters = listOf(
                ParameterDefinition("coilVoltage", "Pickup Voltage", "V", 12.0, 1.0, 240.0),
                ParameterDefinition("coilResistance", "Coil Resistance", "Ω", 200.0, 5.0, 10000.0)
            )
        ),
        ComponentSpec(
            typeId = "contactor", name = "Power Contactor", refPrefix = "KM",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.RELAY,
            description = "Heavy-duty industrial motor contactor with magnetic arc-chute contacts.",
            datasheetSummary = "AC-3 400V 32A–400A, 24V/230V coil",
            pins = listOf(
                PinDefinition("c1", "A1", -2f, -1f, PinElectricalType.CONTROL),
                PinDefinition("c2", "A2", -2f, 1f, PinElectricalType.CONTROL),
                PinDefinition("no", "L1", 2f, -1f, PinElectricalType.PASSIVE),
                PinDefinition("com", "T1", 2f, 1f, PinElectricalType.PASSIVE)
            ),
            parameters = listOf(
                ParameterDefinition("coilVoltage", "Coil Voltage", "V", 24.0, 12.0, 400.0),
                ParameterDefinition("coilResistance", "Coil Resistance", "Ω", 150.0, 5.0, 5000.0)
            )
        ),
        ComponentSpec(
            typeId = "timer_relay", name = "Industrial Timer Relay (TON/TOF/Y-Δ)", refPrefix = "KT",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.RELAY,
            description = "Programmable On-Delay (TON), Off-Delay (TOF), or Star-Delta (Y-Δ) motor control timer relay.",
            datasheetSummary = "0.01s–300s timing, 24V/230V coil, 10A changeover contact",
            pins = listOf(
                PinDefinition("c1", "A1", -2f, -1f, PinElectricalType.CONTROL),
                PinDefinition("c2", "A2", -2f, 1f, PinElectricalType.CONTROL),
                PinDefinition("no", "15", 2f, -1f, PinElectricalType.PASSIVE),
                PinDefinition("com", "18", 2f, 1f, PinElectricalType.PASSIVE)
            ),
            parameters = listOf(
                ParameterDefinition("coilVoltage", "Coil Voltage", "V", 24.0, 5.0, 240.0),
                ParameterDefinition("coilResistance", "Coil Resistance", "Ω", 200.0, 10.0, 10000.0),
                ParameterDefinition("delaySec", "Time Delay", "s", 0.015, 0.0, 300.0),
                ParameterDefinition("mode", "Timer Mode", "", 0.0, options = listOf("On-Delay (TON)", "Off-Delay (TOF)", "Star-Delta (Y-Δ)"), defaultOption = "On-Delay (TON)")
            )
        ),
        ComponentSpec(
            typeId = "thermal_overload_relay", name = "Thermal Overload Relay", refPrefix = "OL",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.BREAKER,
            description = "Bimetallic motor overload protection relay tripping on sustained overcurrent.",
            datasheetSummary = "Adjustable 1A–100A trip class 10A",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("ratedCurrent", "Trip Current", "A", 10.0, 0.2, 500.0),
                ParameterDefinition("closed", "State (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "thermistor", name = "Thermistor (NTC/PTC)", refPrefix = "TH",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.THERMISTOR_LDR,
            description = "Temperature-dependent resistor with Beta equation R(T).",
            datasheetSummary = "R25 = 10kΩ, β = 3950K, -40°C..+150°C",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("r25", "R at 25°C", "Ω", 10000.0, 10.0, 1e7),
                ParameterDefinition("tempC", "Ambient Temp", "°C", 25.0, -50.0, 200.0),
                ParameterDefinition("beta", "Beta Constant", "K", 3950.0, 1000.0, 6000.0)
            )
        ),
        ComponentSpec(
            typeId = "ldr", name = "LDR (Photoresistor)", refPrefix = "LDR",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.THERMISTOR_LDR,
            description = "Light-dependent CdS resistor whose resistance falls with illuminance (lux).",
            datasheetSummary = "Dark 1MΩ, 1000 lux ~400Ω",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("lux", "Illuminance", "lux", 500.0, 0.1, 100000.0),
                ParameterDefinition("darkR", "Dark Resistance", "Ω", 1e6, 1e4, 1e8)
            )
        ),
        ComponentSpec(
            typeId = "mov", name = "MOV (Varistor)", refPrefix = "RV",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.MOV,
            description = "Metal-oxide varistor clamping transient overvoltages above Vclamp.",
            datasheetSummary = "Clamping 18V–1100V, 2kA surge",
            pins = twoPinH,
            parameters = listOf(
                ParameterDefinition("clampV", "Clamping Voltage", "V", 300.0, 5.0, 2000.0)
            )
        ),
        ComponentSpec(
            typeId = "ground", name = "Ground (0V Reference)", refPrefix = "GND",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.GROUND,
            description = "Circuit 0V reference node required for Nodal / MNA solving.",
            datasheetSummary = "0.000 V global reference potential",
            pins = singlePinTop,
            parameters = emptyList(),
            supportLevel = SimulationSupportLevel.FULL_MNA
        ),
        ComponentSpec(
            typeId = "earth", name = "Protective Earth (PE)", refPrefix = "PE",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.EARTH,
            description = "Protective safety earth grounding connection.",
            datasheetSummary = "0V earth electrode reference",
            pins = singlePinTop,
            parameters = listOf(ParameterDefinition("earthR", "Earth Impedance", "Ω", 0.1, 0.0, 100.0))
        ),
        ComponentSpec(
            typeId = "neutral", name = "Neutral Bus (N)", refPrefix = "N",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.NEUTRAL,
            description = "AC return neutral conductor reference.",
            datasheetSummary = "0V star-point neutral reference",
            pins = singlePinTop,
            parameters = emptyList()
        ),
        ComponentSpec(
            typeId = "junction", name = "Electrical Junction", refPrefix = "J",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.JUNCTION,
            description = "Explicit 4-way electrical tie point.",
            datasheetSummary = "0Ω common node",
            pins = listOf(PinDefinition("j", "J", 0f, 0f, PinElectricalType.PASSIVE)),
            parameters = emptyList(),
            supportLevel = SimulationSupportLevel.CONNECTIVITY
        ),
        ComponentSpec(
            typeId = "terminal_block", name = "Terminal Block", refPrefix = "TB",
            category = ComponentCategory.BASIC_ELECTRICAL, symbolShape = SymbolShape.TERMINAL_BLOCK,
            description = "Screw terminal field connection block.",
            datasheetSummary = "300V 20A pass-through terminal",
            pins = twoPinH,
            parameters = listOf(ParameterDefinition("resistance", "Contact R", "Ω", 0.002, 0.0, 1.0))
        ),

        // B. AC and DC Sources
        ComponentSpec(
            typeId = "dc_voltage", name = "DC Voltage Source", refPrefix = "V",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.DC_SOURCE,
            description = "Ideal or internal-resistance DC voltage source.",
            datasheetSummary = "0–1000V DC, configurable Rint",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("voltage", "DC Voltage", "V", 12.0, -10000.0, 10000.0),
                ParameterDefinition("internalR", "Internal R", "Ω", 0.01, 0.0, 1000.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "ac_voltage", name = "AC Voltage Source", refPrefix = "VAC",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.AC_SOURCE,
            description = "Sinusoidal AC voltage source (RMS/Peak, frequency, phase).",
            datasheetSummary = "Sine wave, 0.1Hz–10MHz, RMS or Peak",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("amplitude", "Peak Amplitude", "V", 12.0, 0.0, 500000.0),
                ParameterDefinition("frequency", "Frequency", "Hz", 50.0, 0.01, 1e7),
                ParameterDefinition("phaseDeg", "Phase Angle", "°", 0.0, -360.0, 360.0),
                ParameterDefinition("dcOffset", "DC Offset", "V", 0.0, -10000.0, 10000.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "three_phase_source", name = "Three-Phase AC Source", refPrefix = "V3P",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.THREE_PHASE_SOURCE,
            description = "Balanced 3-phase Y-connected source (L1 0°, L2 -120°, L3 +120°, N).",
            datasheetSummary = "400V L-L / 230V L-N, 50/60Hz",
            pins = listOf(
                PinDefinition("l1", "L1", 2f, -1f, PinElectricalType.POWER_POS),
                PinDefinition("l2", "L2", 2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("l3", "L3", 2f, 1f, PinElectricalType.POWER_POS),
                PinDefinition("n", "N", -2f, 0f, PinElectricalType.GROUND)
            ),
            parameters = listOf(
                ParameterDefinition("lineVoltageRms", "Line Voltage (RMS)", "V", 400.0, 10.0, 500000.0),
                ParameterDefinition("frequency", "Frequency", "Hz", 50.0, 1.0, 1000.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "current_source", name = "DC Current Source", refPrefix = "I",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.CURRENT_SOURCE,
            description = "Independent constant current source forcing I from - to +.",
            datasheetSummary = "1µA–1000A constant current",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("current", "Current", "A", 1.0, -10000.0, 10000.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "controlled_v_source", name = "Controlled Voltage Source (VCVS)", refPrefix = "E",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.CONTROLLED_SOURCE,
            description = "Voltage-controlled voltage source Vout = Gain · (Vin+ - Vin-).",
            datasheetSummary = "Linear dependent source VCVS",
            pins = listOf(
                PinDefinition("in_p", "IN+", -2f, -1f, PinElectricalType.INPUT),
                PinDefinition("in_n", "IN-", -2f, 1f, PinElectricalType.INPUT),
                PinDefinition("out_p", "OUT+", 2f, -1f, PinElectricalType.OUTPUT),
                PinDefinition("out_n", "OUT-", 2f, 1f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(ParameterDefinition("gain", "Voltage Gain", "V/V", 10.0, -1e6, 1e6))
        ),
        ComponentSpec(
            typeId = "controlled_i_source", name = "Controlled Current Source (VCCS)", refPrefix = "G",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.CONTROLLED_SOURCE,
            description = "Voltage-controlled current source Iout = gm · (Vin+ - Vin-).",
            datasheetSummary = "Linear transconductance VCCS",
            pins = listOf(
                PinDefinition("in_p", "IN+", -2f, -1f, PinElectricalType.INPUT),
                PinDefinition("in_n", "IN-", -2f, 1f, PinElectricalType.INPUT),
                PinDefinition("out_p", "OUT+", 2f, -1f, PinElectricalType.OUTPUT),
                PinDefinition("out_n", "OUT-", 2f, 1f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(ParameterDefinition("gm", "Transconductance", "A/V", 0.1, -1e4, 1e4))
        ),
        ComponentSpec(
            typeId = "pulse_source", name = "Pulse / PWM Source", refPrefix = "VPULSE",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.WAVE_GEN,
            description = "Rectangular pulse / PWM generator with duty cycle and frequency.",
            datasheetSummary = "Vlow..Vhigh, 1Hz–1MHz, Duty 1–99%",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("vHigh", "High Voltage", "V", 5.0, -1000.0, 1000.0),
                ParameterDefinition("vLow", "Low Voltage", "V", 0.0, -1000.0, 1000.0),
                ParameterDefinition("frequency", "Frequency", "Hz", 1000.0, 0.1, 1e7),
                ParameterDefinition("duty", "Duty Cycle", "%", 50.0, 1.0, 99.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "square_source", name = "Square-Wave Source", refPrefix = "VSQ",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.WAVE_GEN,
            description = "50% duty-cycle symmetrical square wave source.",
            datasheetSummary = "Amplitude ±V, f",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("amplitude", "Amplitude", "V", 5.0, 0.0, 1000.0),
                ParameterDefinition("frequency", "Frequency", "Hz", 1000.0, 0.1, 1e7),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "sine_source", name = "Sine-Wave Source", refPrefix = "VSIN",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.AC_SOURCE,
            description = "Precision signal-level sine generator.",
            datasheetSummary = "Vpk, f, DC offset",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("amplitude", "Peak Amplitude", "V", 5.0, 0.0, 1000.0),
                ParameterDefinition("frequency", "Frequency", "Hz", 1000.0, 0.1, 1e7),
                ParameterDefinition("dcOffset", "DC Offset", "V", 0.0, -1000.0, 1000.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "triangle_source", name = "Triangle-Wave Source", refPrefix = "VTRI",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.WAVE_GEN,
            description = "Linear ramp triangle/sawtooth waveform source.",
            datasheetSummary = "Vpk, f, symmetrical ramp",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("amplitude", "Peak Amplitude", "V", 5.0, 0.0, 1000.0),
                ParameterDefinition("frequency", "Frequency", "Hz", 1000.0, 0.1, 1e7),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "function_generator", name = "Function Generator", refPrefix = "FG",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.WAVE_GEN,
            description = "Multi-waveform lab signal generator (Sine/Square/Triangle/PWM).",
            datasheetSummary = "50Ω output impedance, 0.1Hz–10MHz",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("amplitude", "Peak Amplitude", "V", 5.0, 0.0, 100.0),
                ParameterDefinition("frequency", "Frequency", "Hz", 1000.0, 0.1, 1e7),
                ParameterDefinition("dcOffset", "DC Offset", "V", 0.0, -50.0, 50.0),
                ParameterDefinition("waveform", "Waveform", "", 0.0, options = listOf("Sine", "Square", "Triangle", "Pulse"), defaultOption = "Sine"),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "battery", name = "Battery Cell / Pack", refPrefix = "BAT",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.BATTERY,
            description = "Electrochemical battery with SOC-dependent OCV curve and internal resistance.",
            datasheetSummary = "Li-Ion / Lead-Acid / NiMH, Ah capacity, Rint, SOC",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("nominalV", "Nominal Voltage", "V", 12.0, 1.2, 1000.0),
                ParameterDefinition("capacityAh", "Capacity", "Ah", 10.0, 0.05, 10000.0),
                ParameterDefinition("internalR", "Internal R", "Ω", 0.05, 0.001, 50.0),
                ParameterDefinition("socPercent", "State of Charge", "%", 85.0, 0.0, 100.0),
                ParameterDefinition("chemistry", "Chemistry", "", 0.0, options = listOf("Lithium-Ion", "Lead-Acid", "LiFePO4", "NiMH"), defaultOption = "Lithium-Ion"),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "battery_bank", name = "Battery Bank", refPrefix = "BATB",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.BATTERY,
            description = "Series/parallel stationary storage battery bank.",
            datasheetSummary = "48V–800V DC bank, up to 500kWh",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("nominalV", "Bank Voltage", "V", 48.0, 12.0, 1500.0),
                ParameterDefinition("capacityAh", "Bank Capacity", "Ah", 200.0, 1.0, 50000.0),
                ParameterDefinition("internalR", "Internal R", "Ω", 0.02, 0.0005, 10.0),
                ParameterDefinition("socPercent", "Initial SOC", "%", 80.0, 0.0, 100.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "solar_pv_source", name = "Solar PV Source", refPrefix = "PV",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.SOLAR_PV,
            description = "Irradiance-driven photovoltaic I-V source with Voc, Isc, and MPPT curve.",
            datasheetSummary = "Irradiance W/m², Cell Temp °C, Voc, Isc",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("voc", "Open-Circuit Voc", "V", 21.6, 0.5, 1500.0),
                ParameterDefinition("isc", "Short-Circuit Isc", "A", 8.5, 0.01, 500.0),
                ParameterDefinition("irradiance", "Irradiance", "W/m²", 1000.0, 0.0, 1400.0),
                ParameterDefinition("tempC", "Cell Temp", "°C", 25.0, -20.0, 85.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "programmable_source", name = "Programmable Power Source", refPrefix = "PPS",
            category = ComponentCategory.AC_DC_SOURCES, symbolShape = SymbolShape.DC_SOURCE,
            description = "Current-limited programmable bench power supply.",
            datasheetSummary = "0–60V, CC/CV limit",
            pins = sourcePinsV,
            parameters = listOf(
                ParameterDefinition("voltage", "Set Voltage", "V", 24.0, 0.0, 1000.0),
                ParameterDefinition("currentLimit", "Current Limit", "A", 5.0, 0.01, 500.0),
                ParameterDefinition("internalR", "Output R", "Ω", 0.005, 0.0, 10.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        )
    )
}
