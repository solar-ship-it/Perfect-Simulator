package com.example.domain.registry

import com.example.domain.model.*

internal object SemiAnalogDigitalComponents {
    private val diodePins = listOf(
        PinDefinition("anode", "A", -2f, 0f, PinElectricalType.PASSIVE),
        PinDefinition("cathode", "K", 2f, 0f, PinElectricalType.PASSIVE)
    )
    private val threePinTransistor = listOf(
        PinDefinition("b_g", "B/G", -2f, 0f, PinElectricalType.CONTROL),
        PinDefinition("c_d", "C/D", 1f, -2f, PinElectricalType.PASSIVE),
        PinDefinition("e_s", "E/S", 1f, 2f, PinElectricalType.PASSIVE)
    )
    private val opampPins = listOf(
        PinDefinition("vp", "+", -2f, -1f, PinElectricalType.INPUT),
        PinDefinition("vn", "-", -2f, 1f, PinElectricalType.INPUT),
        PinDefinition("out", "OUT", 2f, 0f, PinElectricalType.OUTPUT)
    )
    private val gate2In = listOf(
        PinDefinition("a", "A", -2f, -1f, PinElectricalType.INPUT),
        PinDefinition("b", "B", -2f, 1f, PinElectricalType.INPUT),
        PinDefinition("y", "Y", 2f, 0f, PinElectricalType.OUTPUT)
    )
    private val gate1In = listOf(
        PinDefinition("a", "A", -2f, 0f, PinElectricalType.INPUT),
        PinDefinition("y", "Y", 2f, 0f, PinElectricalType.OUTPUT)
    )

    fun all(): List<ComponentSpec> = listOf(
        // C. Semiconductor Components
        ComponentSpec(
            typeId = "pn_diode", name = "PN Junction Diode", refPrefix = "D",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.DIODE,
            description = "Silicon PN diode modeled with Shockley exponential equation & Newton-Raphson.",
            datasheetSummary = "1N4148 / 1N4007, Vf ~0.7V, Is=10nA, Vbr=1000V",
            pins = diodePins,
            parameters = listOf(
                ParameterDefinition("vf", "Forward Voltage", "V", 0.7, 0.2, 2.0),
                ParameterDefinition("ron", "Forward R", "Ω", 0.2, 0.001, 50.0),
                ParameterDefinition("vbr", "Breakdown V", "V", 100.0, 5.0, 2000.0),
                ParameterDefinition("model", "Device Model", "", 0.0, options = listOf("1N4007 (1A)", "1N4148 (Signal)", "Ideal Diode"), defaultOption = "1N4007 (1A)")
            )
        ),
        ComponentSpec(
            typeId = "zener_diode", name = "Zener Diode", refPrefix = "DZ",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.ZENER,
            description = "Reverse-breakdown voltage regulation diode.",
            datasheetSummary = "Vz 3.3V–47V, 0.5W–5W",
            pins = diodePins,
            parameters = listOf(
                ParameterDefinition("vz", "Zener Voltage", "V", 5.1, 1.8, 200.0),
                ParameterDefinition("vf", "Forward Voltage", "V", 0.7, 0.3, 1.5),
                ParameterDefinition("rz", "Zener Impedance", "Ω", 5.0, 0.1, 200.0)
            )
        ),
        ComponentSpec(
            typeId = "schottky_diode", name = "Schottky Diode", refPrefix = "DS",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.SCHOTTKY,
            description = "Low-Vf fast switching metal-semiconductor barrier diode.",
            datasheetSummary = "Vf ~0.32V, fast recovery, 1N5819",
            pins = diodePins,
            parameters = listOf(
                ParameterDefinition("vf", "Forward Voltage", "V", 0.32, 0.15, 0.7),
                ParameterDefinition("ron", "Forward R", "Ω", 0.08, 0.001, 10.0)
            )
        ),
        ComponentSpec(
            typeId = "led", name = "LED (Light Emitting Diode)", refPrefix = "LED",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.LED,
            description = "Illuminates proportionally to forward current; warns on overcurrent.",
            datasheetSummary = "Vf 1.8V–3.3V, If nominal 20mA",
            pins = diodePins,
            parameters = listOf(
                ParameterDefinition("vf", "Forward Voltage", "V", 2.1, 1.5, 4.0),
                ParameterDefinition("maxCurrent", "Max Forward I", "A", 0.03, 0.005, 1.0),
                ParameterDefinition("color", "LED Color", "", 0.0, options = listOf("Red", "Green", "Blue", "Amber", "White"), defaultOption = "Green")
            )
        ),
        ComponentSpec(
            typeId = "photodiode", name = "Photodiode", refPrefix = "PD",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.PHOTODIODE,
            description = "Light-sensing diode generating photocurrent proportional to irradiance.",
            datasheetSummary = "Responsivity 0.5A/W",
            pins = diodePins,
            parameters = listOf(
                ParameterDefinition("lux", "Light Level", "lux", 500.0, 0.0, 100000.0),
                ParameterDefinition("vf", "Forward Voltage", "V", 0.65, 0.3, 1.2)
            )
        ),
        ComponentSpec(
            typeId = "bridge_rectifier_ic", name = "Bridge Rectifier Module", refPrefix = "BR",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.BRIDGE_RECTIFIER,
            description = "Integrated 4-diode full-wave bridge rectifier package.",
            datasheetSummary = "KBPC3510, 35A 1000V, 2x Vf drop",
            pins = listOf(
                PinDefinition("ac1", "AC1", -2f, -1f),
                PinDefinition("ac2", "AC2", -2f, 1f),
                PinDefinition("pos", "+", 2f, -1f, PinElectricalType.POWER_POS),
                PinDefinition("neg", "-", 2f, 1f, PinElectricalType.POWER_NEG)
            ),
            parameters = listOf(
                ParameterDefinition("vf", "Diode Drop", "V", 0.7, 0.2, 1.5),
                ParameterDefinition("ron", "Forward R", "Ω", 0.05, 0.001, 5.0)
            )
        ),
        ComponentSpec(
            typeId = "scr", name = "SCR (Silicon Controlled Rectifier)", refPrefix = "SCR",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.SCR,
            description = "Gate-triggered latching thyristor conducting A->K until current drops below Ih.",
            datasheetSummary = "Vgt 0.8V, Ih 10mA, 600V 25A",
            pins = listOf(
                PinDefinition("anode", "A", -2f, 0f),
                PinDefinition("cathode", "K", 2f, 0f),
                PinDefinition("gate", "G", 0f, 2f, PinElectricalType.CONTROL)
            ),
            parameters = listOf(
                ParameterDefinition("vgt", "Gate Trigger V", "V", 0.8, 0.3, 5.0),
                ParameterDefinition("ih", "Holding Current", "A", 0.01, 0.001, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "triac", name = "TRIAC", refPrefix = "TR",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.TRIAC,
            description = "Bidirectional AC phase-control thyristor switch.",
            datasheetSummary = "MT1/MT2 bidirectional, BTA16-600B",
            pins = listOf(
                PinDefinition("mt1", "MT1", -2f, 0f),
                PinDefinition("mt2", "MT2", 2f, 0f),
                PinDefinition("gate", "G", 0f, 2f, PinElectricalType.CONTROL)
            ),
            parameters = listOf(
                ParameterDefinition("vgt", "Gate Trigger V", "V", 1.3, 0.5, 5.0),
                ParameterDefinition("firingAngle", "Firing Angle", "°", 30.0, 0.0, 175.0)
            )
        ),
        ComponentSpec(
            typeId = "diac", name = "DIAC", refPrefix = "DC",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.DIAC,
            description = "Bidirectional trigger diode conducting above breakover voltage Vbo.",
            datasheetSummary = "DB3, Vbo = 32V symmetrical",
            pins = diodePins,
            parameters = listOf(ParameterDefinition("vbo", "Breakover V", "V", 32.0, 15.0, 100.0))
        ),
        ComponentSpec(
            typeId = "gto", name = "GTO Thyristor", refPrefix = "GTO",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.SCR,
            description = "Gate turn-off high-power thyristor.",
            datasheetSummary = "4500V 2000A traction grade",
            pins = listOf(
                PinDefinition("anode", "A", -2f, 0f),
                PinDefinition("cathode", "K", 2f, 0f),
                PinDefinition("gate", "G", 0f, 2f, PinElectricalType.CONTROL)
            ),
            parameters = listOf(ParameterDefinition("vgt", "Gate Trigger V", "V", 1.2, 0.5, 10.0))
        ),
        ComponentSpec(
            typeId = "bjt_npn", name = "BJT NPN Transistor", refPrefix = "Q",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.BJT_NPN,
            description = "NPN bipolar junction transistor with active, saturation, and cutoff regions.",
            datasheetSummary = "2N2222 / BC547, β=150, Vbe=0.7V, Vce(sat)=0.2V",
            pins = threePinTransistor,
            parameters = listOf(
                ParameterDefinition("beta", "Current Gain β", "", 150.0, 10.0, 1000.0),
                ParameterDefinition("vbeOn", "Vbe(on)", "V", 0.7, 0.4, 1.2),
                ParameterDefinition("vceSat", "Vce(sat)", "V", 0.2, 0.05, 1.0),
                ParameterDefinition("maxIc", "Max Collector I", "A", 0.8, 0.05, 100.0),
                ParameterDefinition("model", "Model", "", 0.0, options = listOf("2N2222A", "BC547B", "2N3055 (Power)"), defaultOption = "2N2222A")
            )
        ),
        ComponentSpec(
            typeId = "bjt_pnp", name = "BJT PNP Transistor", refPrefix = "Q",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.BJT_PNP,
            description = "PNP bipolar junction transistor for high-side switching & push-pull stages.",
            datasheetSummary = "2N2907 / BC557, β=150, Veb=0.7V",
            pins = threePinTransistor,
            parameters = listOf(
                ParameterDefinition("beta", "Current Gain β", "", 150.0, 10.0, 1000.0),
                ParameterDefinition("vbeOn", "Veb(on)", "V", 0.7, 0.4, 1.2)
            )
        ),
        ComponentSpec(
            typeId = "mosfet_n", name = "MOSFET N-Channel", refPrefix = "M",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.MOSFET_N,
            description = "Enhancement N-channel power MOSFET with Vth, Rds(on), Cgs, and body diode.",
            datasheetSummary = "IRFZ44N / IRF540, Vth=3.0V, Rds(on)=17mΩ, 55V 49A",
            pins = threePinTransistor,
            parameters = listOf(
                ParameterDefinition("vth", "Threshold Vth", "V", 3.0, 0.5, 10.0),
                ParameterDefinition("rdsOn", "Rds(on)", "Ω", 0.02, 0.001, 20.0),
                ParameterDefinition("cgs", "Gate Capacitance", "F", 1.5e-9, 1e-12, 1e-6),
                ParameterDefinition("maxVds", "Max Vds", "V", 60.0, 10.0, 1500.0),
                ParameterDefinition("maxId", "Max Id", "A", 40.0, 0.1, 500.0),
                ParameterDefinition("model", "MOSFET Model", "", 0.0, options = listOf("IRFZ44N", "2N7000", "SiC C3M0065"), defaultOption = "IRFZ44N")
            )
        ),
        ComponentSpec(
            typeId = "mosfet_p", name = "MOSFET P-Channel", refPrefix = "M",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.MOSFET_P,
            description = "Enhancement P-channel MOSFET conducting when Vgs < -|Vth|.",
            datasheetSummary = "IRF9540, Vth=-3.5V, Rds(on)=0.11Ω",
            pins = threePinTransistor,
            parameters = listOf(
                ParameterDefinition("vth", "Threshold |Vth|", "V", 3.5, 0.5, 10.0),
                ParameterDefinition("rdsOn", "Rds(on)", "Ω", 0.11, 0.002, 20.0),
                ParameterDefinition("maxVds", "Max |Vds|", "V", 100.0, 10.0, 1200.0)
            )
        ),
        ComponentSpec(
            typeId = "igbt", name = "IGBT", refPrefix = "IGBT",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.IGBT,
            description = "Insulated-gate bipolar transistor for high-voltage inverters & motor drives.",
            datasheetSummary = "1200V 50A, Vge(th)=5.5V, Vce(sat)=1.7V",
            pins = threePinTransistor,
            parameters = listOf(
                ParameterDefinition("vth", "Gate Threshold", "V", 5.5, 2.0, 10.0),
                ParameterDefinition("vceSat", "Vce(sat)", "V", 1.7, 0.5, 4.0),
                ParameterDefinition("maxVce", "Max Vce", "V", 1200.0, 100.0, 6500.0)
            )
        ),
        ComponentSpec(
            typeId = "jfet", name = "JFET N-Channel", refPrefix = "J",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.JFET,
            description = "Depletion-mode junction FET controlled by reverse-biased gate.",
            datasheetSummary = "2N5457, Vp=-2.5V, Idss=5mA",
            pins = threePinTransistor,
            parameters = listOf(
                ParameterDefinition("vp", "Pinch-off Vp", "V", -2.5, -10.0, -0.5),
                ParameterDefinition("idss", "Idss", "A", 0.005, 0.0005, 0.1)
            )
        ),
        ComponentSpec(
            typeId = "ujt", name = "UJT (Unijunction Transistor)", refPrefix = "UJT",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.JFET,
            description = "Relaxation oscillator trigger transistor with intrinsic standoff ratio η.",
            datasheetSummary = "2N2646, η = 0.65",
            pins = threePinTransistor,
            parameters = listOf(ParameterDefinition("eta", "Intrinsic Ratio η", "", 0.65, 0.4, 0.85))
        ),
        ComponentSpec(
            typeId = "optocoupler", name = "Optocoupler", refPrefix = "OPTO",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.OPTOCOUPLER,
            description = "Galvanically isolated IR LED + phototransistor coupler with CTR.",
            datasheetSummary = "PC817, 5kVrms isolation, CTR 100%",
            pins = listOf(
                PinDefinition("led_a", "A", -2f, -1f),
                PinDefinition("led_k", "K", -2f, 1f),
                PinDefinition("col", "C", 2f, -1f),
                PinDefinition("emit", "E", 2f, 1f)
            ),
            parameters = listOf(ParameterDefinition("ctr", "CTR", "%", 100.0, 10.0, 600.0))
        ),
        ComponentSpec(
            typeId = "power_diode", name = "Power Diode", refPrefix = "DP",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.DIODE,
            description = "High-current stud/module rectifier diode.",
            datasheetSummary = "1200V 100A, Vf=1.1V",
            pins = diodePins,
            parameters = listOf(
                ParameterDefinition("vf", "Forward Voltage", "V", 1.0, 0.5, 2.0),
                ParameterDefinition("ron", "Forward R", "Ω", 0.01, 0.0005, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "tvs_diode", name = "TVS Surge Diode", refPrefix = "TVS",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.ZENER,
            description = "Transient voltage suppressor clamping fast ESD/load-dump spikes.",
            datasheetSummary = "SMBJ15A, 600W peak pulse",
            pins = diodePins,
            parameters = listOf(ParameterDefinition("vz", "Breakdown V", "V", 15.0, 3.3, 400.0))
        ),
        ComponentSpec(
            typeId = "thyristor_module", name = "Dual Thyristor Module", refPrefix = "TM",
            category = ComponentCategory.SEMICONDUCTORS, symbolShape = SymbolShape.SCR,
            description = "Industrial anti-parallel or series thyristor power block.",
            datasheetSummary = "1600V 150A phase-control block",
            pins = listOf(
                PinDefinition("anode", "A", -2f, 0f),
                PinDefinition("cathode", "K", 2f, 0f),
                PinDefinition("gate", "G", 0f, 2f, PinElectricalType.CONTROL)
            ),
            parameters = listOf(ParameterDefinition("vgt", "Gate Trigger V", "V", 1.5, 0.5, 5.0))
        ),

        // D. Analog Electronics
        ComponentSpec(
            typeId = "opamp", name = "Operational Amplifier", refPrefix = "U",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OPAMP,
            description = "High-gain differential operational amplifier with rail clamping.",
            datasheetSummary = "LM358 / TL072, Aol=100dB, ±15V rails",
            pins = opampPins,
            parameters = listOf(
                ParameterDefinition("aol", "Open-Loop Gain", "V/V", 1e5, 100.0, 1e7),
                ParameterDefinition("vRailPos", "+V Rail", "V", 15.0, 1.5, 100.0),
                ParameterDefinition("vRailNeg", "-V Rail", "V", -15.0, -100.0, 0.0),
                ParameterDefinition("gbwMHz", "GBW", "MHz", 3.0, 0.1, 500.0)
            )
        ),
        ComponentSpec(
            typeId = "comparator", name = "Analog Comparator", refPrefix = "CMP",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.COMPARATOR,
            description = "High-speed rail-to-rail comparator switching high when V+ > V-.",
            datasheetSummary = "LM393 / LM311, 200ns response",
            pins = opampPins,
            parameters = listOf(
                ParameterDefinition("vHigh", "Output High", "V", 5.0, 1.0, 36.0),
                ParameterDefinition("vLow", "Output Low", "V", 0.0, -15.0, 5.0)
            )
        ),
        ComponentSpec(
            typeId = "instrumentation_amp", name = "Instrumentation Amplifier", refPrefix = "INA",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OPAMP,
            description = "Precision 3-opamp differential bridge amplifier (INA128).",
            datasheetSummary = "CMRR 120dB, Gain = 1 + 50k/Rg",
            pins = opampPins,
            parameters = listOf(ParameterDefinition("gain", "Preset Gain", "V/V", 100.0, 1.0, 10000.0))
        ),
        ComponentSpec(
            typeId = "diff_amp", name = "Differential Amplifier", refPrefix = "DA",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OPAMP,
            description = "Fixed-gain differential analog stage.",
            datasheetSummary = "Gain = 1..1000",
            pins = opampPins,
            parameters = listOf(ParameterDefinition("gain", "Gain", "V/V", 10.0, 0.1, 1000.0))
        ),
        ComponentSpec(
            typeId = "integrator_blk", name = "Analog Integrator", refPrefix = "INT",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.FILTER_BLOCK,
            description = "Continuous-time RC integrator stage Vout = -(1/RC)∫Vin dt.",
            datasheetSummary = "Time constant RC configurable",
            pins = gate1In,
            parameters = listOf(ParameterDefinition("tau", "Time Constant RC", "s", 0.01, 1e-6, 100.0)),
            supportLevel = SimulationSupportLevel.BEHAVIORAL
        ),
        ComponentSpec(
            typeId = "differentiator_blk", name = "Analog Differentiator", refPrefix = "DIFF",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.FILTER_BLOCK,
            description = "Continuous-time differentiator Vout = -RC·dVin/dt.",
            datasheetSummary = "RC differentiator with HF roll-off",
            pins = gate1In,
            parameters = listOf(ParameterDefinition("tau", "Time Constant RC", "s", 0.001, 1e-6, 10.0)),
            supportLevel = SimulationSupportLevel.BEHAVIORAL
        ),
        ComponentSpec(
            typeId = "voltage_follower", name = "Voltage Follower (Buffer)", refPrefix = "BUF",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OPAMP,
            description = "Unity-gain high-Z input buffer.",
            datasheetSummary = "Gain = 1.000, Rin > 1GΩ",
            pins = gate1In,
            parameters = listOf(ParameterDefinition("vRailPos", "Max Output", "V", 15.0, 1.0, 50.0))
        ),
        ComponentSpec(
            typeId = "timer_555", name = "555 Timer IC", refPrefix = "IC",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.TIMER_555,
            description = "Classic NE555 astable/monostable oscillator & pulse timer.",
            datasheetSummary = "VCC 4.5–16V, Astable f = 1.44/((Ra+2Rb)C)",
            pins = listOf(
                PinDefinition("vcc", "VCC", 0f, -2f, PinElectricalType.POWER_POS),
                PinDefinition("gnd", "GND", 0f, 2f, PinElectricalType.GROUND),
                PinDefinition("trig", "TRIG", -2f, 0f, PinElectricalType.INPUT),
                PinDefinition("out", "OUT", 2f, 0f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("ra", "Resistor Ra", "Ω", 10000.0, 100.0, 1e7),
                ParameterDefinition("rb", "Resistor Rb", "Ω", 10000.0, 100.0, 1e7),
                ParameterDefinition("c", "Timing Cap C", "F", 10e-6, 1e-11, 1e-1)
            ),
            supportLevel = SimulationSupportLevel.BEHAVIORAL
        ),
        ComponentSpec(
            typeId = "voltage_regulator", name = "Voltage Regulator (78xx)", refPrefix = "VR",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.REGULATOR,
            description = "Fixed linear 3-terminal voltage regulator (7805/7812).",
            datasheetSummary = "Vout 5V/12V, 1.5A, 2V dropout",
            pins = listOf(
                PinDefinition("vin", "IN", -2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("gnd", "GND", 0f, 2f, PinElectricalType.GROUND),
                PinDefinition("vout", "OUT", 2f, 0f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("vout", "Regulated Vout", "V", 5.0, 1.2, 48.0),
                ParameterDefinition("dropout", "Dropout V", "V", 2.0, 0.1, 5.0)
            )
        ),
        ComponentSpec(
            typeId = "linear_regulator", name = "LDO Linear Regulator", refPrefix = "LDO",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.REGULATOR,
            description = "Low-dropout linear regulator (AMS1117 / LM1117).",
            datasheetSummary = "3.3V/5V, 1A, 1.1V dropout",
            pins = listOf(
                PinDefinition("vin", "IN", -2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("gnd", "GND", 0f, 2f, PinElectricalType.GROUND),
                PinDefinition("vout", "OUT", 2f, 0f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("vout", "Output V", "V", 3.3, 0.8, 24.0),
                ParameterDefinition("dropout", "Dropout V", "V", 0.4, 0.05, 3.0)
            )
        ),
        ComponentSpec(
            typeId = "adjustable_regulator", name = "Adjustable Regulator (LM317)", refPrefix = "VR",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.REGULATOR,
            description = "Adjustable positive voltage regulator Vout = 1.25·(1+R2/R1).",
            datasheetSummary = "1.25V–37V, 1.5A",
            pins = listOf(
                PinDefinition("vin", "IN", -2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("gnd", "ADJ", 0f, 2f, PinElectricalType.CONTROL),
                PinDefinition("vout", "OUT", 2f, 0f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(ParameterDefinition("vout", "Target Vout", "V", 9.0, 1.25, 37.0))
        ),
        ComponentSpec(
            typeId = "current_regulator", name = "Constant Current Regulator", refPrefix = "CR",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.REGULATOR,
            description = "Two-terminal constant current LED/bias regulator.",
            datasheetSummary = "20mA–1A regulated current",
            pins = listOf(
                PinDefinition("in", "IN", -2f, 0f),
                PinDefinition("out", "OUT", 2f, 0f)
            ),
            parameters = listOf(ParameterDefinition("current", "Regulated I", "A", 0.02, 0.001, 10.0))
        ),
        ComponentSpec(
            typeId = "signal_amp", name = "Signal Amplifier", refPrefix = "AMP",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OPAMP,
            description = "Low-noise small-signal voltage amplifier stage.",
            datasheetSummary = "Gain 20dB–60dB, BW 10MHz",
            pins = gate1In,
            parameters = listOf(ParameterDefinition("gain", "Gain", "V/V", 10.0, 1.0, 1000.0))
        ),
        ComponentSpec(
            typeId = "audio_amp", name = "Audio Power Amplifier", refPrefix = "AUD",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OPAMP,
            description = "Class-AB/D audio driver for 4Ω/8Ω speaker loads.",
            datasheetSummary = "LM386 / TDA2030, 20W 8Ω",
            pins = gate1In,
            parameters = listOf(ParameterDefinition("gain", "Gain", "V/V", 20.0, 1.0, 200.0))
        ),
        ComponentSpec(
            typeId = "oscillator", name = "RC/LC Oscillator", refPrefix = "OSC",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OSCILLATOR,
            description = "Self-sustained sinusoidal/square oscillator block.",
            datasheetSummary = "1Hz–50MHz reference",
            pins = listOf(
                PinDefinition("out", "OUT", 2f, 0f, PinElectricalType.OUTPUT),
                PinDefinition("gnd", "GND", 0f, 2f, PinElectricalType.GROUND)
            ),
            parameters = listOf(
                ParameterDefinition("frequency", "Frequency", "Hz", 10000.0, 1.0, 1e8),
                ParameterDefinition("amplitude", "Amplitude", "V", 5.0, 0.5, 24.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "crystal_osc", name = "Crystal Oscillator (XTAL)", refPrefix = "Y",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.OSCILLATOR,
            description = "High-Q quartz crystal clock reference (e.g., 16 MHz / 32.768 kHz).",
            datasheetSummary = "±20ppm stability, Q > 50,000",
            pins = listOf(
                PinDefinition("out", "OUT", 2f, 0f, PinElectricalType.OUTPUT),
                PinDefinition("gnd", "GND", 0f, 2f, PinElectricalType.GROUND)
            ),
            parameters = listOf(
                ParameterDefinition("frequency", "Frequency", "Hz", 16000000.0, 32768.0, 1e8),
                ParameterDefinition("amplitude", "Logic Swing", "V", 3.3, 1.2, 5.0),
                ParameterDefinition("enabled", "Source Output (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
            )
        ),
        ComponentSpec(
            typeId = "filter_active_passive", name = "Active / Passive Filter", refPrefix = "FLT",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.FILTER_BLOCK,
            description = "Configurable Low-Pass / High-Pass / Band-Pass 2nd-order filter.",
            datasheetSummary = "fc configurable, Butterworth response",
            pins = gate1In,
            parameters = listOf(
                ParameterDefinition("cutoffHz", "Cutoff Freq fc", "Hz", 1000.0, 1.0, 1e7),
                ParameterDefinition("filterType", "Filter Type", "", 0.0, options = listOf("Low-Pass", "High-Pass", "Band-Pass"), defaultOption = "Low-Pass")
            ),
            supportLevel = SimulationSupportLevel.BEHAVIORAL
        ),
        ComponentSpec(
            typeId = "voltage_reference", name = "Precision Voltage Reference", refPrefix = "VREF",
            category = ComponentCategory.ANALOG_ELECTRONICS, symbolShape = SymbolShape.ZENER,
            description = "Bandgap precision reference (TL431 / REF5025).",
            datasheetSummary = "2.500V ±0.05%, 5ppm/°C",
            pins = diodePins,
            parameters = listOf(ParameterDefinition("vref", "Reference V", "V", 2.5, 1.2, 10.0))
        ),

        // E. Digital Electronics
        ComponentSpec("and_gate", "AND Gate", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.GATE_AND, "2-input logical AND (Y = A · B).", "74HC08 CMOS 5V/3.3V", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("or_gate", "OR Gate", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.GATE_OR, "2-input logical OR (Y = A + B).", "74HC32 CMOS", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("not_gate", "NOT Gate (Inverter)", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.GATE_NOT, "Logical inverter (Y = !A).", "74HC04 Hex Inverter", gate1In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("nand_gate", "NAND Gate", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.GATE_NAND, "Universal 2-input NAND (Y = !(A · B)).", "74HC00 CMOS", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("nor_gate", "NOR Gate", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.GATE_NOR, "Universal 2-input NOR (Y = !(A + B)).", "74HC02 CMOS", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("xor_gate", "XOR Gate", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.GATE_XOR, "Exclusive-OR gate (Y = A ⊕ B).", "74HC86 CMOS", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("xnor_gate", "XNOR Gate", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.GATE_XNOR, "Equivalence gate (Y = !(A ⊕ B)).", "CD4077 CMOS", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("buffer_gate", "Digital Buffer", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.BUFFER, "Non-inverting digital driver buffer.", "74HC244", gate1In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("tristate_buffer", "Tri-State Buffer", "U", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.BUFFER, "Output-enabled bus buffer (Y=A when OE=1, Hi-Z otherwise).", "74HC125", listOf(PinDefinition("a","A",-2f,0f,PinElectricalType.INPUT), PinDefinition("oe","OE",0f,2f,PinElectricalType.CONTROL), PinDefinition("y","Y",2f,0f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("mux_2to1", "Multiplexer (2:1 / 4:1)", "MUX", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.MUX_DEMUX, "Data selector routing selected input to Y.", "74HC157", listOf(PinDefinition("a","D0",-2f,-1f,PinElectricalType.INPUT), PinDefinition("b","D1",-2f,1f,PinElectricalType.INPUT), PinDefinition("sel","SEL",0f,2f,PinElectricalType.CONTROL), PinDefinition("y","Y",2f,0f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("demux_1to2", "Demultiplexer (1:2)", "DMUX", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.MUX_DEMUX, "Routes single input line to Y0 or Y1 via SEL.", "74HC139", listOf(PinDefinition("d","IN",-2f,0f,PinElectricalType.INPUT), PinDefinition("sel","SEL",0f,2f,PinElectricalType.CONTROL), PinDefinition("y0","Y0",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("y1","Y1",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("encoder", "Priority Encoder", "ENC", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.MUX_DEMUX, "4-to-2 binary priority encoder.", "74HC148", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("decoder", "Binary Decoder", "DEC", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.MUX_DEMUX, "2-to-4 active-high binary decoder.", "74HC138", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("half_adder", "Half Adder", "HA", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.ADDER_ALU, "Computes Sum = A⊕B and Carry = A·B.", "Combinational 1-bit adder", listOf(PinDefinition("a","A",-2f,-1f,PinElectricalType.INPUT), PinDefinition("b","B",-2f,1f,PinElectricalType.INPUT), PinDefinition("s","SUM",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("c","COUT",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("full_adder", "Full Adder", "FA", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.ADDER_ALU, "3-input adder (A, B, Cin -> Sum, Cout).", "74HC283 bit slice", listOf(PinDefinition("a","A",-2f,-1f,PinElectricalType.INPUT), PinDefinition("b","B",-2f,0f,PinElectricalType.INPUT), PinDefinition("cin","CIN",-2f,1f,PinElectricalType.INPUT), PinDefinition("s","SUM",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("cout","COUT",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("half_subtractor", "Half Subtractor", "HS", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.ADDER_ALU, "Diff = A⊕B, Borrow = !A·B.", "1-bit subtractor", listOf(PinDefinition("a","A",-2f,-1f,PinElectricalType.INPUT), PinDefinition("b","B",-2f,1f,PinElectricalType.INPUT), PinDefinition("d","DIFF",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("bo","BOR",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("full_subtractor", "Full Subtractor", "FS", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.ADDER_ALU, "Full 3-input binary subtractor.", "Diff + Borrow out", listOf(PinDefinition("a","A",-2f,-1f,PinElectricalType.INPUT), PinDefinition("b","B",-2f,1f,PinElectricalType.INPUT), PinDefinition("d","DIFF",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("bo","BOR",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("flip_flop", "Flip-Flop (D / SR / JK / T)", "FF", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.FLIP_FLOP, "Edge-triggered synchronous flip-flop with Q and !Q.", "74HC74 / 74HC112", listOf(PinDefinition("d","D/J",-2f,-1f,PinElectricalType.INPUT), PinDefinition("clk","CLK",-2f,1f,PinElectricalType.INPUT), PinDefinition("q","Q",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("qn","!Q",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("ffType", "Type", "", 0.0, options = listOf("D", "JK", "SR", "T"), defaultOption = "D"), ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("d_latch", "Gated Latch", "LAT", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.FLIP_FLOP, "Level-sensitive transparent D latch.", "74HC75", listOf(PinDefinition("d","D",-2f,-1f,PinElectricalType.INPUT), PinDefinition("en","EN",-2f,1f,PinElectricalType.INPUT), PinDefinition("q","Q",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("qn","!Q",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("shift_register", "Shift Register (8-bit)", "SRG", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.COUNTER_REG, "Serial-in parallel/serial-out shift register.", "74HC595", listOf(PinDefinition("sin","DIN",-2f,-1f,PinElectricalType.INPUT), PinDefinition("clk","CLK",-2f,1f,PinElectricalType.INPUT), PinDefinition("sout","DOUT",2f,0f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("bits", "Bit Width", "bits", 8.0, 4.0, 32.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("counter_ic", "Binary Counter", "CNT", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.COUNTER_REG, "4-bit synchronous binary ripple counter.", "74HC163", listOf(PinDefinition("clk","CLK",-2f,0f,PinElectricalType.INPUT), PinDefinition("q0","Q0",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("q1","Q1",2f,1f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("modulus", "Modulus", "", 16.0, 2.0, 256.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("up_down_counter", "Up/Down Counter", "UDC", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.COUNTER_REG, "Reversible up/down synchronous counter.", "74HC193", listOf(PinDefinition("clk","CLK",-2f,-1f,PinElectricalType.INPUT), PinDefinition("ud","U/D",-2f,1f,PinElectricalType.CONTROL), PinDefinition("q","OUT",2f,0f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("modulus", "Modulus", "", 16.0, 2.0, 256.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("digital_comparator", "Magnitude Comparator", "DCMP", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.ADDER_ALU, "Compares binary inputs A and B (A>B, A=B, A<B).", "74HC85", gate2In, listOf(ParameterDefinition("vcc", "Logic High V", "V", 5.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("logic_converter", "Logic Level Shifter", "LVL", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.BUFFER, "Bidirectional 3.3V <-> 5V logic converter.", "TXB0108", gate1In, listOf(ParameterDefinition("vHighOut", "Output High V", "V", 3.3, 1.2, 5.5)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("clock_gen", "Digital Clock Generator", "CLK", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.CLOCK_GEN, "Square-wave digital clock source (0V / VCC).", "Configurable Hz & duty", listOf(PinDefinition("clk", "CLK", 2f, 0f, PinElectricalType.OUTPUT)), listOf(ParameterDefinition("frequency", "Clock Freq", "Hz", 10.0, 0.1, 1e8), ParameterDefinition("vcc", "Logic High V", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("ram_ic", "SRAM Memory Block", "RAM", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.MEMORY_MCU, "Static RAM read/write memory module.", "62256 32Kx8 SRAM", listOf(PinDefinition("addr","ADDR",-2f,-1f,PinElectricalType.INPUT), PinDefinition("we","WE",-2f,1f,PinElectricalType.CONTROL), PinDefinition("data","DATA",2f,0f,PinElectricalType.BIDIRECTIONAL)), listOf(ParameterDefinition("sizeKB", "Capacity", "KB", 32.0, 1.0, 4096.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("rom_ic", "ROM / EEPROM", "ROM", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.MEMORY_MCU, "Read-only lookup memory block.", "28C256 EEPROM", listOf(PinDefinition("addr","ADDR",-2f,0f,PinElectricalType.INPUT), PinDefinition("data","DATA",2f,0f,PinElectricalType.OUTPUT)), listOf(ParameterDefinition("sizeKB", "Capacity", "KB", 32.0, 1.0, 4096.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("digital_io", "Digital Toggle Input (0/1)", "DIN", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.CLOCK_GEN, "Manual 0/1 logic state toggle switch for testing gates.", "0V (LOW) or VCC (HIGH)", listOf(PinDefinition("out", "OUT", 2f, 0f, PinElectricalType.OUTPUT)), listOf(ParameterDefinition("state", "Logic State (0 or 1)", "", 1.0, 0.0, 1.0), ParameterDefinition("vcc", "High Voltage", "V", 5.0, 1.2, 15.0)), SimulationSupportLevel.DIGITAL_EVENT),
        ComponentSpec("microcontroller", "Microcontroller (MCU)", "MCU", ComponentCategory.DIGITAL_ELECTRONICS, SymbolShape.MEMORY_MCU, "Programmable PWM/GPIO microcontroller unit.", "ATmega328P / STM32 style PWM+GPIO", listOf(PinDefinition("vcc","VCC",-2f,-1f,PinElectricalType.POWER_POS), PinDefinition("gnd","GND",-2f,1f,PinElectricalType.GROUND), PinDefinition("pwm","PWM",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("gpio","GPIO",2f,1f,PinElectricalType.BIDIRECTIONAL)), listOf(ParameterDefinition("pwmFreq", "PWM Freq", "Hz", 1000.0, 1.0, 1e6), ParameterDefinition("duty", "PWM Duty", "%", 50.0, 0.0, 100.0), ParameterDefinition("vcc", "VCC", "V", 5.0, 1.8, 5.5)), SimulationSupportLevel.DIGITAL_EVENT)
    )
}
