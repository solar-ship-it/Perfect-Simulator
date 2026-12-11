package com.example.domain.registry

import com.example.domain.model.*

internal object MachinesPowerProtectionComponents {
    private val twoPinH = listOf(
        PinDefinition("p1", "1", -2f, 0f, PinElectricalType.PASSIVE),
        PinDefinition("p2", "2", 2f, 0f, PinElectricalType.PASSIVE)
    )
    private val threePhaseIn = listOf(
        PinDefinition("l1", "L1", -2f, -1f, PinElectricalType.POWER_POS),
        PinDefinition("l2", "L2", -2f, 0f, PinElectricalType.POWER_POS),
        PinDefinition("l3", "L3", -2f, 1f, PinElectricalType.POWER_POS)
    )
    private val motorParams = listOf(
        ParameterDefinition("ratedV", "Rated Voltage", "V", 400.0, 12.0, 13800.0),
        ParameterDefinition("ratedPowerW", "Rated Power", "W", 2200.0, 10.0, 1e7),
        ParameterDefinition("frequency", "Frequency", "Hz", 50.0, 5.0, 400.0),
        ParameterDefinition("poles", "Poles", "", 4.0, 2.0, 24.0),
        ParameterDefinition("powerFactor", "Power Factor", "", 0.85, 0.2, 1.0),
        ParameterDefinition("efficiency", "Efficiency", "%", 89.0, 30.0, 99.0),
        ParameterDefinition("loadTorque", "Load Torque", "N·m", 10.0, 0.0, 50000.0),
        ParameterDefinition("inertia", "Inertia J", "kg·m²", 0.05, 0.001, 500.0)
    )

    fun all(): List<ComponentSpec> = listOf(
        // F. Electrical Machines
        ComponentSpec("motor_1ph_ind", "Single-Phase Induction Motor", "M1", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_AC, "Split-phase / capacitor-run AC induction motor with torque-slip curve.", "230V 50Hz, 4-pole, PF 0.82", twoPinH, motorParams.map { if (it.key == "ratedV") it.copy(defaultValue = 230.0) else it }, SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_3ph_ind", "Three-Phase Induction Motor", "M3", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_AC, "Squirrel-cage 3-phase induction motor with starting transient & slip dynamics.", "400V 50Hz, 2.2kW–500kW, DOL/VFD", threePhaseIn, motorParams, SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_sync", "Synchronous Motor", "MS", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_AC, "Constant-speed synchronous motor with excitation power factor control.", "Ns = 120·f/P, adjustable PF", threePhaseIn, motorParams, SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("gen_sync", "Synchronous Generator", "GS", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.GENERATOR, "Three-phase AC alternator producing regulated terminal voltage & frequency.", "400V 50Hz, 10kVA–100MVA", listOf(PinDefinition("l1","L1",2f,-1f,PinElectricalType.OUTPUT), PinDefinition("l2","L2",2f,0f,PinElectricalType.OUTPUT), PinDefinition("l3","L3",2f,1f,PinElectricalType.OUTPUT), PinDefinition("n","N",-2f,0f,PinElectricalType.GROUND)), motorParams + ParameterDefinition("enabled","Online (1=ON, 0=OFF)","",1.0,0.0,1.0), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_dc", "DC Motor (PM / Shunt)", "MDC", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_DC, "Armature-controlled DC motor (Va = Ia·Ra + Ke·ω, T = Kt·Ia).", "12V–400V DC, back-EMF speed tracking", twoPinH, listOf(
            ParameterDefinition("ratedV", "Rated Voltage", "V", 24.0, 1.5, 1000.0),
            ParameterDefinition("ra", "Armature R", "Ω", 1.2, 0.01, 100.0),
            ParameterDefinition("kt", "Torque Const Kt", "N·m/A", 0.08, 0.001, 10.0),
            ParameterDefinition("loadTorque", "Load Torque", "N·m", 0.2, 0.0, 5000.0),
            ParameterDefinition("inertia", "Inertia J", "kg·m²", 0.01, 0.0001, 100.0)
        ), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("gen_dc", "DC Generator (Dynamo)", "GDC", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.GENERATOR, "Electromechanical DC generator converting shaft RPM into terminal voltage.", "E = Ke·ω, Rint", twoPinH, listOf(
            ParameterDefinition("rpm", "Shaft Speed", "RPM", 1500.0, 0.0, 20000.0),
            ParameterDefinition("ke", "EMF Constant", "V/krpm", 16.0, 0.5, 500.0),
            ParameterDefinition("ra", "Armature R", "Ω", 0.5, 0.01, 50.0),
            ParameterDefinition("enabled", "Online (1=ON, 0=OFF)", "", 1.0, 0.0, 1.0)
        ), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_bldc", "BLDC Motor", "BLDC", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_DC, "Brushless DC permanent-magnet motor.", "24V–96V, 3-phase trapezoidal", threePhaseIn, motorParams.take(4), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_stepper", "Stepper Motor", "STP", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_DC, "Bipolar 2-phase 1.8°/step precision positioning motor.", "NEMA 17/23, 200 steps/rev", twoPinH, listOf(ParameterDefinition("stepAngle", "Step Angle", "°", 1.8, 0.1, 15.0), ParameterDefinition("ratedI", "Phase Current", "A", 1.5, 0.1, 10.0)), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_servo", "Servo Motor", "SRV", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_DC, "Closed-loop position/velocity servo actuator.", "PWM / 0–10V command", listOf(PinDefinition("vcc","VCC",-2f,-1f), PinDefinition("gnd","GND",-2f,1f), PinDefinition("sig","SIG",0f,2f,PinElectricalType.CONTROL)), listOf(ParameterDefinition("ratedV", "Supply V", "V", 6.0, 4.5, 48.0), ParameterDefinition("targetAngle", "Target Angle", "°", 90.0, 0.0, 360.0)), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_universal", "Universal AC/DC Motor", "MU", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.MOTOR_AC, "High-speed series-wound motor operating on AC or DC.", "230V AC/DC, 12000 RPM", twoPinH, motorParams.take(4), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("xfmr_1ph", "Single-Phase Transformer", "T1P", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.TRANSFORMER, "Distribution/control 1-phase step-up or step-down transformer.", "230V/24V or 11kV/230V", listOf(PinDefinition("p1","H1",-2f,-1f), PinDefinition("p2","H2",-2f,1f), PinDefinition("s1","X1",2f,-1f), PinDefinition("s2","X2",2f,1f)), listOf(ParameterDefinition("primaryV","Primary V","V",230.0,1.0,500000.0), ParameterDefinition("secondaryV","Secondary V","V",24.0,1.0,500000.0), ParameterDefinition("ratedPower","Rated kVA","kVA",1.0,0.01,100000.0)), SimulationSupportLevel.FULL_MNA),
        ComponentSpec("xfmr_3ph", "Three-Phase Transformer (Dyn11)", "T3P", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.TRANSFORMER, "3-phase power transformer (Delta/Wye) with rated MVA and %Z impedance.", "11kV/400V Dyn11, %Z = 5%", listOf(PinDefinition("p1","A",-2f,-1f), PinDefinition("p2","B",-2f,0f), PinDefinition("p3","C",-2f,1f), PinDefinition("s1","a",2f,-1f), PinDefinition("s2","b",2f,0f), PinDefinition("s3","c",2f,1f)), listOf(ParameterDefinition("primaryV","Primary L-L","V",11000.0,100.0,500000.0), ParameterDefinition("secondaryV","Secondary L-L","V",400.0,10.0,100000.0), ParameterDefinition("zPercent","Impedance %Z","%",5.0,1.0,20.0)), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("ct_sensor", "Current Transformer (CT)", "CT", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.TRANSFORMER, "Instrumentation current transformer (e.g., 100A:5A).", "Burden 5VA, Class 0.5", listOf(PinDefinition("p1","P1",-2f,-1f), PinDefinition("p2","P2",-2f,1f), PinDefinition("s1","S1",2f,-1f), PinDefinition("s2","S2",2f,1f)), listOf(ParameterDefinition("ratio","CT Ratio (Ip/Is)","",20.0,1.0,1000.0)), SimulationSupportLevel.FULL_MNA),
        ComponentSpec("pt_sensor", "Potential Transformer (PT/VT)", "PT", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.TRANSFORMER, "High-voltage measurement transformer stepping down to 110V.", "11kV/110V Class 0.2", listOf(PinDefinition("p1","A",-2f,-1f), PinDefinition("p2","N",-2f,1f), PinDefinition("s1","a",2f,-1f), PinDefinition("s2","n",2f,1f)), listOf(ParameterDefinition("primaryV","Primary V","V",11000.0,100.0,500000.0), ParameterDefinition("secondaryV","Secondary V","V",110.0,10.0,500.0)), SimulationSupportLevel.FULL_MNA),
        ComponentSpec("alternator", "Alternator (Auto/Genset)", "ALT", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.GENERATOR, "Brushless synchronous alternator with AVR.", "400V 50Hz / 14.4V DC rectified", listOf(PinDefinition("out","OUT",2f,0f,PinElectricalType.OUTPUT), PinDefinition("gnd","GND",-2f,0f,PinElectricalType.GROUND)), listOf(ParameterDefinition("voltage","Output V","V",230.0,12.0,13800.0), ParameterDefinition("frequency","Frequency","Hz",50.0,50.0,400.0), ParameterDefinition("enabled","Online (1=ON, 0=OFF)","",1.0,0.0,1.0)), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("diesel_generator", "Backup Diesel/Gas Generator", "DG", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.GENERATOR, "Standby/prime diesel or gas synchronous genset with AVR & droop impedance for BESS backup.", "400V/230V 50Hz, 20kVA–3MVA", listOf(PinDefinition("out","AC+",2f,0f,PinElectricalType.OUTPUT), PinDefinition("gnd","N/GND",-2f,0f,PinElectricalType.GROUND)), listOf(ParameterDefinition("ratedKva","Rated Power","kVA",500.0,5.0,5000.0), ParameterDefinition("voltage","Output Vrms","V",400.0,110.0,13800.0), ParameterDefinition("frequency","Frequency","Hz",50.0,50.0,60.0), ParameterDefinition("internalR","Droop Impedance","Ω",0.2,0.01,10.0), ParameterDefinition("enabled","Online (1/0)","",1.0,0.0,1.0)), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("motor_starter_dol", "DOL Motor Starter", "DOL", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.STARTER, "Direct-on-line contactor + overload starter.", "Start/Stop + O/L trip", twoPinH, listOf(ParameterDefinition("ratedCurrent","FLC Setting","A",10.0,0.5,500.0), ParameterDefinition("closed","State (1=ON, 0=OFF)","",1.0,0.0,1.0)), SimulationSupportLevel.ELECTROMECHANICAL),
        ComponentSpec("star_delta_starter", "Star-Delta Starter", "YD", ComponentCategory.ELECTRICAL_MACHINES, SymbolShape.STARTER, "Reduced-voltage Wye-Delta motor starter cutting starting current by 1/3.", "Transition timer 3–10s", twoPinH, listOf(ParameterDefinition("transitionSec","Y->Δ Delay","s",5.0,0.5,30.0), ParameterDefinition("closed","State (1=ON, 0=OFF)","",1.0,0.0,1.0)), SimulationSupportLevel.ELECTROMECHANICAL),

        // G. Power Electronics and Converters
        ComponentSpec("half_wave_rect", "Half-Wave Rectifier", "HWR", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_RECTIFIER, "Single-diode AC-to-DC pulsating rectifier.", "Vdc ≈ 0.318·Vpk - Vf", twoPinH, listOf(ParameterDefinition("vf","Diode Drop","V",0.7,0.1,2.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("full_wave_rect", "Full-Wave Center-Tap Rectifier", "FWR", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_RECTIFIER, "Full-wave rectifier doubling ripple frequency to 2·f.", "Vdc ≈ 0.637·Vpk - Vf", twoPinH, listOf(ParameterDefinition("vf","Diode Drop","V",0.7,0.1,2.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("rect_1ph_bridge", "Single-Phase Bridge Rectifier", "BR1", ComponentCategory.POWER_ELECTRONICS, SymbolShape.BRIDGE_RECTIFIER, "4-diode 1-phase AC-DC converter.", "Vdc ≈ 0.637·Vpk - 2Vf", listOf(PinDefinition("ac1","AC1",-2f,-1f), PinDefinition("ac2","AC2",-2f,1f), PinDefinition("pos","DC+",2f,-1f), PinDefinition("neg","DC-",2f,1f)), listOf(ParameterDefinition("vf","Diode Drop","V",0.7,0.1,2.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("rect_3ph_bridge", "Three-Phase 6-Pulse Rectifier", "BR3", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_RECTIFIER, "6-diode B6U 3-phase bridge rectifier (Vdc ≈ 1.35·Vll).", "Low ripple 6·f", listOf(PinDefinition("l1","L1",-2f,-1f), PinDefinition("l2","L2",-2f,0f), PinDefinition("l3","L3",-2f,1f), PinDefinition("pos","DC+",2f,-1f), PinDefinition("neg","DC-",2f,1f)), listOf(ParameterDefinition("vf","Diode Drop","V",0.8,0.1,2.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("controlled_rectifier", "Controlled SCR Rectifier", "CRCT", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_RECTIFIER, "Phase-controlled thyristor rectifier (Vdc = Vd0·cos α).", "Firing angle α 0–170°", listOf(PinDefinition("ac1","AC1",-2f,-1f), PinDefinition("ac2","AC2",-2f,1f), PinDefinition("pos","DC+",2f,-1f), PinDefinition("neg","DC-",2f,1f)), listOf(ParameterDefinition("alphaDeg","Firing Angle α","°",30.0,0.0,170.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("buck_converter", "DC-DC Buck Converter", "BUCK", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Step-down synchronous buck converter (Vout = D · Vin).", "Duty D, fsw, η = 95%", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",50.0,5.0,95.0), ParameterDefinition("fsw","Switching Freq","kHz",50.0,1.0,2000.0), ParameterDefinition("efficiency","Efficiency","%",95.0,60.0,99.5)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("boost_converter", "DC-DC Boost Converter", "BOOST", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Step-up boost converter (Vout = Vin / (1 - D)).", "Duty D, fsw, η = 94%", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",50.0,5.0,90.0), ParameterDefinition("fsw","Switching Freq","kHz",50.0,1.0,2000.0), ParameterDefinition("efficiency","Efficiency","%",94.0,60.0,99.5)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("buck_boost_conv", "Buck-Boost Converter", "BB", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Inverting/non-inverting buck-boost stage |Vout| = Vin·D/(1-D).", "Wide Vin range", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",45.0,5.0,90.0), ParameterDefinition("efficiency","Efficiency","%",92.0,60.0,99.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("sepic_conv", "SEPIC Converter", "SEPIC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Non-inverting step-up/down converter with coupled capacitor.", "Vout = Vin·D/(1-D)", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",50.0,5.0,90.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("cuk_conv", "Ćuk Converter", "CUK", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Low-ripple capacitive energy transfer DC-DC converter.", "Continuous Iin & Iout", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",50.0,5.0,90.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("flyback_conv", "Flyback Converter", "FLY", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Isolated offline SMPS flyback topology with turns ratio n.", "Vout = Vin·(Ns/Np)·D/(1-D)", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",40.0,5.0,75.0), ParameterDefinition("turnsRatio","Ns/Np Ratio","",0.2,0.02,10.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("forward_conv", "Forward Converter", "FWD", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Isolated buck-derived forward converter.", "Vout = Vin·(Ns/Np)·D", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",40.0,5.0,48.0), ParameterDefinition("turnsRatio","Ns/Np Ratio","",0.5,0.05,10.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("push_pull_conv", "Push-Pull Converter", "PP", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Center-tapped dual-switch isolated converter.", "Vout = 2·Vin·(Ns/Np)·D", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",40.0,5.0,48.0), ParameterDefinition("turnsRatio","Ns/Np Ratio","",0.5,0.05,10.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("half_bridge_conv", "Half-Bridge Converter", "HB", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Split-capacitor half-bridge isolated DC-DC converter.", "100W–1kW SMPS", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",42.0,5.0,48.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("full_bridge_conv", "Full-Bridge Converter", "FB", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "4-switch H-bridge high-power isolated DC-DC converter.", "1kW–50kW industrial", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",45.0,5.0,49.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("inverter_1ph", "Single-Phase DC-AC Inverter", "INV1", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Converts DC bus to regulated 1-phase AC sine/SPWM output.", "Vrms = ma·Vdc/√2, 50/60Hz", listOf(PinDefinition("dcp","DC+",-2f,-1f), PinDefinition("dcn","DC-",-2f,1f), PinDefinition("ac1","AC1",2f,-1f), PinDefinition("ac2","AC2",2f,1f)), listOf(ParameterDefinition("modIndex","Modulation Index ma","",0.85,0.1,1.15), ParameterDefinition("frequency","Output Freq","Hz",50.0,1.0,400.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("inverter_3ph", "Three-Phase PWM/SVPWM Inverter", "INV3", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "6-switch 3-phase inverter (SPWM / SVPWM modulation).", "Vll_rms = 0.612·ma·Vdc (SPWM) or 0.707·ma·Vdc (SVPWM)", listOf(PinDefinition("dcp","DC+",-2f,-1f), PinDefinition("dcn","DC-",-2f,1f), PinDefinition("u","U",2f,-1f), PinDefinition("v","V",2f,0f), PinDefinition("w","W",2f,1f)), listOf(ParameterDefinition("modIndex","Modulation ma","",0.9,0.1,1.15), ParameterDefinition("frequency","Output Freq","Hz",50.0,1.0,400.0), ParameterDefinition("scheme","Modulation","",0.0,options=listOf("SVPWM","SPWM"), defaultOption="SVPWM")), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("cycloconverter", "Cycloconverter", "CYC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Direct AC-to-AC low-frequency variable speed converter.", "fout = fin / 3..10", twoPinH, listOf(ParameterDefinition("outFreq","Output Freq","Hz",16.67,1.0,50.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("ac_v_controller", "AC Voltage Controller", "AVC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Phase-angle TRIAC/anti-parallel SCR AC dimmer/controller.", "Vrms vs α", twoPinH, listOf(ParameterDefinition("alphaDeg","Firing Angle α","°",45.0,0.0,175.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("vfd_drive", "Variable Frequency Drive (VFD)", "VFD", ComponentCategory.POWER_ELECTRONICS, SymbolShape.VFD_CONTROLLER, "V/f controlled AC motor drive (Rectifier + DC link + SVPWM inverter).", "0.5Hz–400Hz V/f scalar control", listOf(PinDefinition("in1","L1",-2f,-1f), PinDefinition("in2","L2",-2f,1f), PinDefinition("u","U",2f,-1f), PinDefinition("v","V",2f,0f), PinDefinition("w","W",2f,1f)), listOf(ParameterDefinition("targetFreq","Target Freq","Hz",50.0,1.0,400.0), ParameterDefinition("baseV","Base Voltage","V",400.0,110.0,690.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("soft_starter", "Electronic Soft Starter", "SS", ComponentCategory.POWER_ELECTRONICS, SymbolShape.VFD_CONTROLLER, "Thyristor ramp-up motor starter limiting inrush current.", "Ramp 1–30s", twoPinH, listOf(ParameterDefinition("rampSec","Ramp Time","s",5.0,0.5,60.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("battery_charger", "CC/CV Battery Charger", "CHG", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Constant-current / constant-voltage smart battery charger.", "CC limit + CV float", twoPinH, listOf(ParameterDefinition("chargeV","Charge Voltage","V",14.4,3.6,800.0), ParameterDefinition("maxI","Charge Current","A",10.0,0.1,500.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("mppt_controller", "MPPT Charge Controller", "MPPT", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Maximum Power Point Tracking DC-DC solar optimizer (Perturb & Observe).", "98% tracking efficiency", listOf(PinDefinition("pv_p","PV+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("bat_p","OUT+",2f,-1f)), listOf(ParameterDefinition("vOutTarget","Bus/Bat V","V",48.0,12.0,800.0), ParameterDefinition("efficiency","Efficiency","%",98.0,70.0,99.5)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("pfc_circuit", "Active PFC Boost Stage", "PFC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Power Factor Correction stage achieving PF > 0.99.", "Boosts rectified AC to 400VDC", twoPinH, listOf(ParameterDefinition("vBus","DC Bus Target","V",400.0,100.0,800.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("zeta_conv", "Zeta Converter", "ZETA", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Non-inverting buck-boost DC-DC converter with continuous output current.", "Vout = Vin·D/(1-D)", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",50.0,5.0,90.0), ParameterDefinition("efficiency","Efficiency","%",92.0,60.0,99.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("llc_resonant_conv", "LLC Resonant Converter", "LLC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Zero-voltage switching isolated resonant DC-DC converter.", "High efficiency 96–98%, 50–300kHz", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("gainRatio","Resonant Gain M","",1.0,0.4,1.6), ParameterDefinition("turnsRatio","Np/Ns Ratio","",4.0,0.1,50.0), ParameterDefinition("fsw","Switching Freq","kHz",100.0,20.0,1000.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("dab_conv", "Dual Active Bridge (DAB)", "DAB", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Bidirectional isolated phase-shift DC-DC converter for EV & BESS.", "ZVS bidirectional, phase shift φ", listOf(PinDefinition("vin","V1+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","V2+",2f,-1f)), listOf(ParameterDefinition("turnsRatio","Ns/Np Ratio","",1.0,0.1,20.0), ParameterDefinition("phaseShiftDeg","Phase Shift φ","°",30.0,-85.0,85.0), ParameterDefinition("efficiency","Efficiency","%",96.0,70.0,99.5)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("phase_shifted_fb", "Phase-Shifted Full-Bridge (PSFB)", "PSFB", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "High-power isolated ZVS step-down DC-DC converter.", "500W–10kW server/EV charger", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Effective Duty D","%",70.0,5.0,95.0), ParameterDefinition("turnsRatio","Ns/Np Ratio","",0.2,0.02,5.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("interleaved_buck", "Interleaved Multi-Phase Buck", "IBK", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Multi-phase interleaved step-down converter reducing input/output ripple.", "2–6 phases, high di/dt", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",35.0,5.0,95.0), ParameterDefinition("phases","Phase Count","",2.0,2.0,8.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("interleaved_boost", "Interleaved Boost Converter", "IBT", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Multi-phase boost converter cancelling inductor ripple for PV/FC.", "2–4 phases, high power", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("duty","Duty Cycle D","%",55.0,5.0,88.0), ParameterDefinition("phases","Phase Count","",2.0,2.0,6.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("bidirectional_dcdc", "Bidirectional Buck/Boost DC-DC", "BDDC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Half-bridge synchronous bidirectional DC-DC for battery & supercap.", "Buck/Boost charge-discharge", listOf(PinDefinition("vin","HV+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","LV+",2f,-1f)), listOf(ParameterDefinition("duty","Buck Duty D","%",50.0,5.0,95.0), ParameterDefinition("vOutTarget","Regulated V","V",48.0,12.0,800.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("charge_pump_conv", "Charge Pump / Voltage Doubler", "CP", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_DCDC, "Inductorless switched-capacitor voltage doubler or inverter.", "Vout ≈ 2·Vin or -Vin", listOf(PinDefinition("vin","VIN+",-2f,-1f), PinDefinition("gnd","GND",0f,2f), PinDefinition("vout","VOUT+",2f,-1f)), listOf(ParameterDefinition("multiplier","Gain Factor","",2.0,-2.0,4.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("vienna_rectifier", "Vienna 3-Phase PFC Rectifier", "VNA", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_RECTIFIER, "3-phase 3-level unidirectional PFC rectifier with low THD.", "400VAC -> 700–800VDC, PF > 0.99", listOf(PinDefinition("l1","L1",-2f,-1f), PinDefinition("l2","L2",-2f,0f), PinDefinition("l3","L3",-2f,1f), PinDefinition("pos","DC+",2f,-1f), PinDefinition("neg","DC-",2f,1f)), listOf(ParameterDefinition("vBus","DC Bus Target","V",750.0,400.0,1000.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("active_front_end", "Active Front-End (AFE) Converter", "AFE", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_RECTIFIER, "4-quadrant regenerative PWM rectifier / grid-tie converter.", "Bidirectional, unity PF, THD < 3%", listOf(PinDefinition("l1","L1",-2f,-1f), PinDefinition("l2","L2",-2f,0f), PinDefinition("l3","L3",-2f,1f), PinDefinition("pos","DC+",2f,-1f), PinDefinition("neg","DC-",2f,1f)), listOf(ParameterDefinition("vBus","DC Bus Target","V",700.0,300.0,1500.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("matrix_conv", "Three-Phase Matrix Converter", "MTX", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Direct AC-to-AC converter with 9 bidirectional switches and no DC link.", "Max voltage gain 0.866", listOf(PinDefinition("in1","L1",-2f,-1f), PinDefinition("in2","L2",-2f,1f), PinDefinition("u","U",2f,-1f), PinDefinition("v","V",2f,0f), PinDefinition("w","W",2f,1f)), listOf(ParameterDefinition("outFreq","Output Freq","Hz",30.0,1.0,400.0), ParameterDefinition("gain","Voltage Transfer","",0.8,0.1,0.866)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("npc_3level_inv", "3-Level NPC Inverter", "NPC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Neutral-Point-Clamped 3-level inverter reducing dv/dt and harmonics.", "1500VDC -> 690VAC industrial", listOf(PinDefinition("dcp","DC+",-2f,-1f), PinDefinition("dcn","DC-",-2f,1f), PinDefinition("u","U",2f,-1f), PinDefinition("v","V",2f,0f), PinDefinition("w","W",2f,1f)), listOf(ParameterDefinition("modIndex","Modulation ma","",0.92,0.1,1.15), ParameterDefinition("frequency","Output Freq","Hz",50.0,1.0,400.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("mmc_inverter", "Modular Multilevel Converter (MMC)", "MMC", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Submodule-based HVDC / MV drive multilevel power converter.", "Ultra-low THD, scalable kV", listOf(PinDefinition("dcp","DC+",-2f,-1f), PinDefinition("dcn","DC-",-2f,1f), PinDefinition("u","U",2f,-1f), PinDefinition("v","V",2f,0f), PinDefinition("w","W",2f,1f)), listOf(ParameterDefinition("submodules","Submodules/Arm","",12.0,2.0,400.0), ParameterDefinition("modIndex","Modulation ma","",0.9,0.1,1.1), ParameterDefinition("frequency","Output Freq","Hz",50.0,1.0,100.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("microinverter_pv", "Solar PV Microinverter", "uINV", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Module-level PV DC-AC inverter with integrated MPPT (250–800W).", "25–60VDC -> 230VAC 50/60Hz", listOf(PinDefinition("dcp","PV+",-2f,-1f), PinDefinition("dcn","PV-",-2f,1f), PinDefinition("ac1","AC_L",2f,-1f), PinDefinition("ac2","AC_N",2f,1f)), listOf(ParameterDefinition("acVrms","Grid Vrms","V",230.0,110.0,250.0), ParameterDefinition("frequency","Frequency","Hz",50.0,50.0,60.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("ups_double_conv", "Double-Conversion Online UPS", "UPS", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "AC-DC-AC zero-transfer-time uninterruptible power supply converter.", "Pure sine output, PF 0.99", listOf(PinDefinition("dcp","IN_L",-2f,-1f), PinDefinition("dcn","IN_N",-2f,1f), PinDefinition("ac1","OUT_L",2f,-1f), PinDefinition("ac2","OUT_N",2f,1f)), listOf(ParameterDefinition("acVrms","Output Vrms","V",230.0,100.0,240.0), ParameterDefinition("frequency","Output Freq","Hz",50.0,50.0,60.0)), SimulationSupportLevel.CONVERTER_AVG_SW),
        ComponentSpec("statcom_conv", "STATCOM Reactive Converter", "STAT", ComponentCategory.POWER_ELECTRONICS, SymbolShape.CONVERTER_INVERTER, "Voltage-source shunt converter injecting leading/lagging VAr.", "Dynamic PF & voltage support", listOf(PinDefinition("l1","L1",-2f,-1f), PinDefinition("l2","L2",-2f,0f), PinDefinition("l3","L3",-2f,1f)), listOf(ParameterDefinition("qKvar","Reactive Output","kVAr",100.0,-5000.0,5000.0)), SimulationSupportLevel.CONVERTER_AVG_SW),

        // H. Protection and Distribution
        ComponentSpec("mcb", "MCB (Miniature Circuit Breaker)", "MCB", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "6A–63A Type B/C/D thermal-magnetic DIN breaker.", "IEC 60898, 6kA–10kA", twoPinH, listOf(ParameterDefinition("ratedCurrent","Rated In","A",16.0,1.0,125.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("mccb", "MCCB (Molded Case Breaker)", "MCCB", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "Industrial adjustable thermal-magnetic breaker 100A–1600A.", "IEC 60947-2, 50kA", twoPinH, listOf(ParameterDefinition("ratedCurrent","Trip Current","A",250.0,16.0,3200.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("acb", "ACB (Air Circuit Breaker)", "ACB", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "Main LV incomer air circuit breaker up to 6300A.", "LSIG electronic trip", twoPinH, listOf(ParameterDefinition("ratedCurrent","Rated In","A",1600.0,400.0,6300.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("vcb", "VCB (Vacuum Circuit Breaker)", "VCB", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "Medium-voltage 11kV/33kV vacuum interrupter.", "IEC 62271-100", twoPinH, listOf(ParameterDefinition("ratedCurrent","Rated In","A",1250.0,400.0,4000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("rccb", "RCCB / RCD (Residual Current)", "RCCB", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "Trips if earth-leakage differential current > 30mA/300mA.", "IΔn = 30mA human protection", twoPinH, listOf(ParameterDefinition("idnMa","Trip IΔn","mA",30.0,10.0,1000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("rcbo", "RCBO (Overcurrent + RCD)", "RCBO", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "Combined MCB + RCCB protection.", "16A + 30mA", twoPinH, listOf(ParameterDefinition("ratedCurrent","Rated In","A",16.0,6.0,63.0), ParameterDefinition("idnMa","IΔn","mA",30.0,10.0,300.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("elcb", "ELCB (Earth Leakage Breaker)", "ELCB", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "Earth-fault voltage/current protection.", "Trips on ground fault", twoPinH, listOf(ParameterDefinition("ratedCurrent","Rated In","A",32.0,6.0,200.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("fuse_switch", "Fuse Switch Disconnector", "FSD", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.FUSE, "NH blade fuse-switch isolator.", "63A–630A", twoPinH, listOf(ParameterDefinition("ratedCurrent","Fuse Rating","A",100.0,2.0,1000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("isolator", "Isolator / Disconnect Switch", "ISO", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.SWITCH, "No-load mechanical isolation switch.", "Visible break", twoPinH, listOf(ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("spd", "Surge Protection Device (SPD)", "SPD", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.SURGE_ARRESTER, "Type 1+2 lightning/switching surge arrester.", "Uc 275VAC, In 20kA", twoPinH, listOf(ParameterDefinition("clampV","Clamping V","V",450.0,50.0,5000.0))),
        ComponentSpec("earthing_sys", "Earthing Grid System", "EAR", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.EARTH, "Substation/building earthing electrode resistance.", "Re < 1Ω–5Ω", listOf(PinDefinition("gnd","PE",0f,-1f,PinElectricalType.GROUND)), listOf(ParameterDefinition("earthR","Earth R","Ω",1.0,0.05,100.0))),
        ComponentSpec("overcurrent_relay", "Overcurrent Relay (50/51)", "51", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_RELAY, "ANSI 50/51 definite/IDMT overcurrent protection relay.", "Pickup Iset, TMS", twoPinH, listOf(ParameterDefinition("pickupA","Pickup Iset","A",100.0,1.0,10000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("earth_fault_relay", "Earth Fault Relay (50N/51N)", "51N", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_RELAY, "Zero-sequence ground fault relay.", "I0 pickup", twoPinH, listOf(ParameterDefinition("pickupA","Earth Pickup","A",5.0,0.05,1000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("diff_relay", "Differential Relay (87)", "87", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_RELAY, "Transformer/busbar differential current protection.", "Slope 25%", twoPinH, listOf(ParameterDefinition("pickupA","Diff Pickup","A",2.0,0.1,500.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("uv_ov_relay", "Under/Overvoltage Relay (27/59)", "27/59", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_RELAY, "Trips on voltage sag (<Vmin) or swell (>Vmax).", "±10% nominal", twoPinH, listOf(ParameterDefinition("vMin","Undervoltage V","V",195.0,10.0,100000.0), ParameterDefinition("vMax","Overvoltage V","V",253.0,10.0,100000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("motor_prot_relay", "Motor Protection Relay (49/50)", "MPR", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_RELAY, "Locked-rotor, phase-loss & thermal image protection.", "FLC + stall", twoPinH, listOf(ParameterDefinition("ratedCurrent","Motor FLC","A",15.0,0.5,1000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("lightning_arrester", "Lightning Arrester", "LA", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.SURGE_ARRESTER, "HV gapless ZnO surge arrester to ground.", "11kV–400kV", twoPinH, listOf(ParameterDefinition("clampV","MCOV / Clamp","V",12000.0,250.0,500000.0))),
        ComponentSpec("busbar", "Busbar", "BUS", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.BUSBAR, "Low-impedance copper/aluminum distribution busbar.", "100A–5000A common bus", listOf(PinDefinition("b1","1",-2f,0f), PinDefinition("b2","2",0f,0f), PinDefinition("b3","3",2f,0f)), listOf(ParameterDefinition("ampacity","Ampacity","A",800.0,50.0,10000.0)), SimulationSupportLevel.FULL_MNA),
        ComponentSpec(
            typeId = "bbt_trunking",
            name = "Busbar Trunking System (BBT)",
            refPrefix = "BBT",
            category = ComponentCategory.PROTECTION_DISTRIBUTION,
            symbolShape = SymbolShape.BBT_TRUNKING,
            description = "Modular factory-assembled electrical distribution busway carrying power through insulated Copper or Aluminum bars inside a protective metal enclosure with plug-in tap-off outlet.",
            datasheetSummary = "400V–1000V, 250A–6300A, Cu/Al bars, IP54/IP66, tap-off ready",
            pins = listOf(
                PinDefinition("in", "IN", -2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("out", "OUT", 2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("tap", "TAP", 0f, 1f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("ratedCurrent", "Busbar Rating", "A", 1600.0, 100.0, 6300.0),
                ParameterDefinition("lengthM", "Section Length", "m", 3.0, 0.5, 50.0),
                ParameterDefinition("conductor", "Conductor Bars", "", 0.0, options = listOf("Copper (Cu)", "Aluminum (Al)"), defaultOption = "Copper (Cu)"),
                ParameterDefinition("enclosureIp", "Metal Housing", "", 0.0, options = listOf("IP54 Indoor Steel", "IP66 Outdoor Al", "IP68 Cast-Resin"), defaultOption = "IP54 Indoor Steel"),
                ParameterDefinition("systemV", "Rated Voltage", "V", 400.0, 110.0, 1000.0),
                ParameterDefinition("barR", "Base Section R", "Ω", 0.004, 0.0002, 1.0)
            ),
            supportLevel = SimulationSupportLevel.FULL_MNA
        ),
        ComponentSpec(
            typeId = "bbt_tapoff",
            name = "BBT Tap-Off Box (Plug-In)",
            refPrefix = "TAP",
            category = ComponentCategory.PROTECTION_DISTRIBUTION,
            symbolShape = SymbolShape.BBT_TAPOFF,
            description = "Plug-in/bolt-on tap-off box clamping onto the BBT busway to distribute protected power via integral MCCB or HRC fuse to local machinery and sub-panels.",
            datasheetSummary = "32A–800A BBT tap-off box, interlocked enclosure, IP54",
            pins = listOf(
                PinDefinition("p1", "BUS", -2f, 0f, PinElectricalType.INPUT),
                PinDefinition("p2", "LOAD", 2f, 0f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("ratedCurrent", "Tap Rating In", "A", 160.0, 16.0, 1250.0),
                ParameterDefinition("closed", "Closed (1/0)", "", 1.0, 0.0, 1.0),
                ParameterDefinition("protection", "Tap Protection", "", 0.0, options = listOf("MCCB Thermal-Mag", "HRC Fuse Switch", "RCBO Earth-Fault"), defaultOption = "MCCB Thermal-Mag"),
                ParameterDefinition("ron", "Contact R", "Ω", 0.005, 0.0002, 1.0)
            ),
            supportLevel = SimulationSupportLevel.FULL_MNA
        ),
        ComponentSpec(
            typeId = "bbt_end_feed",
            name = "BBT End-Feed Unit",
            refPrefix = "FEED",
            category = ComponentCategory.PROTECTION_DISTRIBUTION,
            symbolShape = SymbolShape.BBT_FEEDER,
            description = "Factory-assembled incoming cable/transformer flange box connecting main switchgear to the enclosed BBT busbar trunking run.",
            datasheetSummary = "Up to 6300A incoming feeder housing, Cu/Al bars",
            pins = listOf(
                PinDefinition("p1", "LINE", -2f, 0f, PinElectricalType.INPUT),
                PinDefinition("p2", "BBT", 2f, 0f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("ratedCurrent", "Feeder Rating", "A", 2000.0, 100.0, 6300.0),
                ParameterDefinition("conductor", "Terminal Bars", "", 0.0, options = listOf("Copper (Cu)", "Aluminum (Al)"), defaultOption = "Copper (Cu)"),
                ParameterDefinition("ron", "Joint R", "Ω", 0.002, 0.0002, 0.5)
            ),
            supportLevel = SimulationSupportLevel.FULL_MNA
        ),
        ComponentSpec(
            typeId = "bbt_tee",
            name = "BBT Tee / Riser Junction Box",
            refPrefix = "BBTT",
            category = ComponentCategory.PROTECTION_DISTRIBUTION,
            symbolShape = SymbolShape.BBT_TRUNKING,
            description = "Enclosed 3-way busway tee / vertical riser expansion block branching insulated Copper/Aluminum bars without thick parallel cable bundles.",
            datasheetSummary = "400A–5000A modular T-junction & riser expansion unit",
            pins = listOf(
                PinDefinition("in", "IN", -2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("out", "OUT", 2f, 0f, PinElectricalType.POWER_POS),
                PinDefinition("b1", "BR1", 0f, -1f, PinElectricalType.OUTPUT),
                PinDefinition("b2", "BR2", 0f, 1f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("ratedCurrent", "Rating In", "A", 1600.0, 100.0, 6300.0),
                ParameterDefinition("conductor", "Conductor Bars", "", 0.0, options = listOf("Copper (Cu)", "Aluminum (Al)"), defaultOption = "Copper (Cu)"),
                ParameterDefinition("barR", "Joint Resistance", "Ω", 0.003, 0.0002, 1.0)
            ),
            supportLevel = SimulationSupportLevel.FULL_MNA
        ),
        ComponentSpec("dist_board", "Distribution Board (DB)", "DB", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.BUSBAR, "Main/sub-distribution feeder panel.", "Multi-way feeder", twoPinH, listOf(ParameterDefinition("ratedCurrent","Main Rating","A",100.0,16.0,1600.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec("switchgear", "MV/LV Switchgear Cubicle", "SWG", ComponentCategory.PROTECTION_DISTRIBUTION, SymbolShape.PROTECTION_BREAKER, "Metal-clad switchgear bay.", "IEC 62271", twoPinH, listOf(ParameterDefinition("ratedV","Rated Voltage","V",11000.0,400.0,36000.0), ParameterDefinition("closed","Closed (1/0)","",1.0,0.0,1.0))),
        ComponentSpec(
            typeId = "ats_changeover",
            name = "ATS / Changeover Switch (Mains-Gen)",
            refPrefix = "ATS",
            category = ComponentCategory.PROTECTION_DISTRIBUTION,
            symbolShape = SymbolShape.SWITCH,
            description = "Automatic Transfer Switch (4-pole/2-source changeover) transferring load between Utility Mains and Standby Generator.",
            datasheetSummary = "100A–3200A IEC 60947-6-1, mechanically & electrically interlocked",
            pins = listOf(
                PinDefinition("n1", "MAINS", -2f, -1f, PinElectricalType.INPUT),
                PinDefinition("n2", "GEN", -2f, 1f, PinElectricalType.INPUT),
                PinDefinition("com", "LOAD", 2f, 0f, PinElectricalType.OUTPUT)
            ),
            parameters = listOf(
                ParameterDefinition("sourceSelect", "Source (0=Mains, 1=Gen)", "", 0.0, 0.0, 1.0),
                ParameterDefinition("ron", "Contact R", "Ω", 0.005, 0.0002, 1.0)
            ),
            supportLevel = SimulationSupportLevel.FULL_MNA
        )
    )
}
