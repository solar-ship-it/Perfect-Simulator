package com.example.domain.reference

/**
 * Comprehensive Electrical & Electronics Engineering Dictionary (v5.7.9).
 * Covers fundamentals, components, power systems, protection, solar PV & BESS,
 * power/analog electronics, digital logic, electric machines, and test instrumentation.
 */
enum class DictionaryCategory(val label: String) {
    FUNDAMENTALS("Fundamentals & Laws"),
    COMPONENTS("Components & Devices"),
    POWER_SYSTEMS("Power & Protection"),
    SOLAR_BESS("Solar PV & BESS"),
    ELECTRONICS("Analog & Power Electronics"),
    DIGITAL("Digital & Embedded"),
    MACHINES("Motors & Machines"),
    INSTRUMENTS("Measurement & Signals")
}

data class DictionaryEntry(
    val id: String,
    val term: String,
    val symbolOrAbbr: String,
    val unit: String = "",
    val category: DictionaryCategory,
    val definition: String,
    val formula: String = "",
    val practicalNote: String = "",
    val relatedTerms: List<String> = emptyList()
)

object ElectricalDictionary {

    val entries: List<DictionaryEntry> by lazy {
        rawEntries.sortedBy { it.term.lowercase() }
    }

    fun search(
        query: String,
        category: DictionaryCategory? = null,
        startsWithLetter: Char? = null
    ): List<DictionaryEntry> {
        val q = query.trim()
        return entries.filter { entry ->
            val catOk = category == null || entry.category == category
            val letterOk = startsWithLetter == null ||
                entry.term.firstOrNull()?.uppercaseChar() == startsWithLetter.uppercaseChar()
            val queryOk = q.isEmpty() ||
                entry.term.contains(q, ignoreCase = true) ||
                entry.symbolOrAbbr.contains(q, ignoreCase = true) ||
                entry.unit.contains(q, ignoreCase = true) ||
                entry.definition.contains(q, ignoreCase = true) ||
                entry.formula.contains(q, ignoreCase = true) ||
                entry.category.label.contains(q, ignoreCase = true)
            catOk && letterOk && queryOk
        }
    }

    fun availableLetters(category: DictionaryCategory? = null): List<Char> {
        return entries
            .asSequence()
            .filter { category == null || it.category == category }
            .mapNotNull { it.term.firstOrNull()?.uppercaseChar() }
            .filter { it in 'A'..'Z' }
            .distinct()
            .sorted()
            .toList()
    }

    private val rawEntries: List<DictionaryEntry> = listOf(
        // =====================================================================
        // FUNDAMENTALS & LAWS
        // =====================================================================
        DictionaryEntry(
            id = "ac_current",
            term = "Alternating Current",
            symbolOrAbbr = "AC",
            unit = "A / V",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Electric current that periodically reverses direction and changes amplitude continuously over time, usually as a 50 Hz or 60 Hz sine wave in utility grids.",
            formula = "v(t) = Vpk · sin(2πft + φ)",
            practicalNote = "Bangladesh utility grid operates at 230 V phase-to-neutral, 400 V line-to-line, 50 Hz.",
            relatedTerms = listOf("Direct Current", "Frequency", "Root Mean Square (RMS)")
        ),
        DictionaryEntry(
            id = "ampere",
            term = "Ampere",
            symbolOrAbbr = "I / A",
            unit = "A",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "SI base unit of electric current, equal to one coulomb of electric charge flowing past a conductor cross-section per second.",
            formula = "I = Q / t = V / R",
            practicalNote = "Conductor cross-section and MCB ratings are selected primarily from continuous ampere load.",
            relatedTerms = listOf("Coulomb", "Ohm's Law", "Current Density")
        ),
        DictionaryEntry(
            id = "apparent_power",
            term = "Apparent Power",
            symbolOrAbbr = "S",
            unit = "VA / kVA",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Total AC power supplied to a circuit, equal to the vector sum of active (real) power and reactive power, or the product of RMS voltage and RMS current.",
            formula = "S = V·I (1Φ) | S = √3·V_LL·I (3Φ) = √(P² + Q²)",
            practicalNote = "Transformers, generators, and UPS units are rated in kVA because heating depends on total RMS current.",
            relatedTerms = listOf("Real Power", "Reactive Power", "Power Factor")
        ),
        DictionaryEntry(
            id = "capacitance",
            term = "Capacitance",
            symbolOrAbbr = "C",
            unit = "F (μF, nF, pF)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Ability of two separated conductors (or a component) to store energy in an electric field when a voltage difference exists across them.",
            formula = "C = Q / V | I = C · (dV/dt) | E = ½CV²",
            practicalNote = "Capacitors oppose sudden changes in voltage and pass AC while blocking steady-state DC.",
            relatedTerms = listOf("Capacitive Reactance", "Capacitor", "RC Time Constant")
        ),
        DictionaryEntry(
            id = "capacitive_reactance",
            term = "Capacitive Reactance",
            symbolOrAbbr = "Xc",
            unit = "Ω",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Opposition offered by a capacitor to alternating current flow; it decreases inversely as signal frequency and capacitance rise.",
            formula = "Xc = 1 / (2πfC)",
            practicalNote = "Capacitor current leads voltage by 90° in an ideal capacitor.",
            relatedTerms = listOf("Inductive Reactance", "Impedance", "Resonance")
        ),
        DictionaryEntry(
            id = "conductance",
            term = "Conductance",
            symbolOrAbbr = "G",
            unit = "S (Siemens)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Ease with which electric current flows through a material or branch; the reciprocal of electrical resistance.",
            formula = "G = 1 / R = I / V",
            practicalNote = "Modified Nodal Analysis (MNA) builds conductance matrices (G·V = I) to solve node voltages.",
            relatedTerms = listOf("Resistance", "Susceptance", "Admittance")
        ),
        DictionaryEntry(
            id = "coulomb",
            term = "Coulomb",
            symbolOrAbbr = "Q / C",
            unit = "C",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "SI unit of electric charge transported by a steady current of one ampere in one second (~6.2415 × 10¹⁸ elementary charges).",
            formula = "Q = I · t = C · V",
            practicalNote = "1 Ah of battery capacity equals 3,600 coulombs of charge.",
            relatedTerms = listOf("Ampere", "Capacitance")
        ),
        DictionaryEntry(
            id = "current_density",
            term = "Current Density",
            symbolOrAbbr = "J",
            unit = "A/mm² or A/m²",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Amount of electric current flowing per unit cross-sectional area of a conductor or busbar.",
            formula = "J = I / A",
            practicalNote = "Typical copper busbar design limits current density to 1.2–1.6 A/mm² for safe thermal rise.",
            relatedTerms = listOf("Ampere", "Busbar Trunking System (BBT)")
        ),
        DictionaryEntry(
            id = "dc_current",
            term = "Direct Current",
            symbolOrAbbr = "DC",
            unit = "A / V",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Unidirectional flow of electric charge where polarity remains constant, typical of batteries, solar PV modules, and digital electronics rails.",
            formula = "P_dc = V · I",
            practicalNote = "DC arcs do not have natural zero-crossings like AC, so DC breakers require specialized arc chutes.",
            relatedTerms = listOf("Alternating Current", "BESS", "Photovoltaic (PV)")
        ),
        DictionaryEntry(
            id = "duty_cycle",
            term = "Duty Cycle",
            symbolOrAbbr = "D",
            unit = "% (or 0..1)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Fraction of one switching period in which a periodic pulse or switch remains in the active ON state.",
            formula = "D = Ton / (Ton + Toff) = Ton · f_sw",
            practicalNote = "In a buck converter, ideal Vout ≈ D · Vin.",
            relatedTerms = listOf("PWM (Pulse Width Modulation)", "Buck Converter", "Boost Converter")
        ),
        DictionaryEntry(
            id = "efficiency",
            term = "Electrical Efficiency",
            symbolOrAbbr = "η",
            unit = "%",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Ratio of useful output power to total input power, capturing losses from copper heating, core hysteresis, and semiconductor switching.",
            formula = "η = (Pout / Pin) × 100% = Pout / (Pout + Ploss)",
            practicalNote = "Modern solar/BESS PCS inverters reach 97%–99% peak efficiency.",
            relatedTerms = listOf("Real Power", "Round-Trip Efficiency (RTE)")
        ),
        DictionaryEntry(
            id = "emf",
            term = "Electromotive Force",
            symbolOrAbbr = "EMF / E",
            unit = "V",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Open-circuit potential energy per unit charge generated by an energy source such as a battery cell, solar cell, or rotating alternator.",
            formula = "E = V_terminal + I · r_internal",
            practicalNote = "Under load, terminal voltage drops below EMF due to internal source impedance.",
            relatedTerms = listOf("Voltage", "Thevenin's Theorem")
        ),
        DictionaryEntry(
            id = "energy_joule_kwh",
            term = "Electrical Energy",
            symbolOrAbbr = "E / W",
            unit = "J / Wh / kWh",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Total work performed or energy transferred by electrical power over a duration of time.",
            formula = "E(J) = P(W) · t(s) | E(kWh) = P(kW) · t(h) | 1 kWh = 3.6 MJ",
            practicalNote = "Electricity utility bills in Bangladesh are metered in kWh (Units).",
            relatedTerms = listOf("Real Power", "Net Metering")
        ),
        DictionaryEntry(
            id = "faradays_law",
            term = "Faraday's Law of Induction",
            symbolOrAbbr = "ε = -N dΦ/dt",
            unit = "V",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "States that a time-varying magnetic flux linkage through a coil induces an electromotive force proportional to the rate of change of flux.",
            formula = "e = -N · (dΦ_B / dt)",
            practicalNote = "Fundamental operating principle of transformers, inductors, generators, and induction motors.",
            relatedTerms = listOf("Lenz's Law", "Transformer", "Inductance")
        ),
        DictionaryEntry(
            id = "frequency",
            term = "Frequency",
            symbolOrAbbr = "f",
            unit = "Hz (kHz, MHz)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Number of complete periodic cycles completed per second by an AC waveform, clock signal, or electromagnetic wave.",
            formula = "f = 1 / T | ω = 2πf",
            practicalNote = "Grid frequency stability (50.00 Hz ±0.2 Hz) indicates real-time balance between generation and load.",
            relatedTerms = listOf("Period", "Alternating Current", "Resonance")
        ),
        DictionaryEntry(
            id = "impedance",
            term = "Impedance",
            symbolOrAbbr = "Z",
            unit = "Ω",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Total complex opposition to alternating current flow combining resistance and frequency-dependent reactance.",
            formula = "Z = R + jX = R + j(XL - Xc) | |Z| = √(R² + X²)",
            practicalNote = "Matched source and load impedances maximize power transfer and minimize RF signal reflections.",
            relatedTerms = listOf("Resistance", "Capacitive Reactance", "Inductive Reactance")
        ),
        DictionaryEntry(
            id = "inductance",
            term = "Inductance",
            symbolOrAbbr = "L",
            unit = "H (mH, μH)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Property of a conductor or coil whereby a change in electric current induces an opposing electromotive force proportional to the rate of current change.",
            formula = "V = L · (dI/dt) | E = ½LI²",
            practicalNote = "Inductors oppose sudden changes in current, causing inductive flyback spikes when switches open.",
            relatedTerms = listOf("Inductive Reactance", "Inductor", "Snubber Circuit")
        ),
        DictionaryEntry(
            id = "inductive_reactance",
            term = "Inductive Reactance",
            symbolOrAbbr = "XL",
            unit = "Ω",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Opposition presented by an inductor to alternating current; increases linearly with frequency and inductance.",
            formula = "XL = 2πfL",
            practicalNote = "Current lags voltage by 90° in an ideal inductor.",
            relatedTerms = listOf("Inductance", "Capacitive Reactance", "Impedance")
        ),
        DictionaryEntry(
            id = "joules_law",
            term = "Joule's Law (I²R Heating)",
            symbolOrAbbr = "Q_heat",
            unit = "J / W",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Heat energy dissipated in a resistive conductor is proportional to the square of the current, the resistance, and the time elapsed.",
            formula = "P_heat = I² · R | E_heat = I² · R · t",
            practicalNote = "Transmission lines use high voltages to cut current I, slashing I²R distribution losses.",
            relatedTerms = listOf("Resistance", "Voltage Drop", "Real Power")
        ),
        DictionaryEntry(
            id = "kcl",
            term = "Kirchhoff's Current Law",
            symbolOrAbbr = "KCL",
            unit = "A",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Conservation of electric charge at any circuit junction: the algebraic sum of currents entering a node equals the sum of currents leaving it.",
            formula = "Σ I_in = Σ I_out (or Σ I_k = 0)",
            practicalNote = "Core equation used in Modified Nodal Analysis (MNA) circuit simulators.",
            relatedTerms = listOf("Kirchhoff's Voltage Law", "Node Analysis")
        ),
        DictionaryEntry(
            id = "kvl",
            term = "Kirchhoff's Voltage Law",
            symbolOrAbbr = "KVL",
            unit = "V",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Conservation of energy around any closed circuit loop: the directed algebraic sum of all branch voltages around a closed path equals zero.",
            formula = "Σ V_loop = 0",
            practicalNote = "Used to analyze series loops, voltage drops across cables, and mesh currents.",
            relatedTerms = listOf("Kirchhoff's Current Law", "Voltage Divider")
        ),
        DictionaryEntry(
            id = "lenzs_law",
            term = "Lenz's Law",
            symbolOrAbbr = "ε = -dΦ/dt",
            unit = "V",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Direction of an induced current always creates a magnetic field that opposes the change in magnetic flux that produced it.",
            formula = "EMF opposes ΔΦ_B",
            practicalNote = "Explains back-EMF in DC motors and why opening an inductive relay coil needs a flyback diode.",
            relatedTerms = listOf("Faraday's Law of Induction", "Back EMF")
        ),
        DictionaryEntry(
            id = "nortons_theorem",
            term = "Norton's Theorem",
            symbolOrAbbr = "IN // RN",
            unit = "A, Ω",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Any linear two-terminal network can be replaced by an equivalent parallel combination of a single current source IN and an equivalent resistance RN.",
            formula = "IN = I_short_circuit | RN = R_th = V_oc / I_sc",
            practicalNote = "Useful for analyzing current-divider branches and short-circuit MVA studies.",
            relatedTerms = listOf("Thevenin's Theorem", "Ohm's Law")
        ),
        DictionaryEntry(
            id = "ohms_law",
            term = "Ohm's Law",
            symbolOrAbbr = "V = I·R",
            unit = "V, A, Ω",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "States that the electric current through a linear conductor between two points is directly proportional to the voltage across them and inversely proportional to resistance.",
            formula = "V = I · R | I = V / R | R = V / I",
            practicalNote = "Applies instantaneously to linear resistors and generalizes to V = I·Z in steady-state AC phasor analysis.",
            relatedTerms = listOf("Resistance", "Impedance", "Real Power")
        ),
        DictionaryEntry(
            id = "period",
            term = "Period",
            symbolOrAbbr = "T",
            unit = "s (ms, μs)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Duration of time required for one complete cycle of a repeating waveform.",
            formula = "T = 1 / f",
            practicalNote = "A 50 Hz mains waveform has a period T = 20 ms (10 ms per half-cycle).",
            relatedTerms = listOf("Frequency", "Duty Cycle")
        ),
        DictionaryEntry(
            id = "phase_angle",
            term = "Phase Angle",
            symbolOrAbbr = "φ / θ",
            unit = "° or rad",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Angular displacement between two periodic waveforms of the same frequency, commonly the angle between AC voltage and current.",
            formula = "φ = arctan(X / R) | PF = cos(φ)",
            practicalNote = "Three-phase balanced lines have phase angles separated by 120°.",
            relatedTerms = listOf("Power Factor", "Three-Phase Power")
        ),
        DictionaryEntry(
            id = "power_factor",
            term = "Power Factor",
            symbolOrAbbr = "PF / cos φ",
            unit = "Unitless (0..1)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Ratio of real active power (kW) doing useful work to apparent power (kVA) drawn from the supply; measures both phase displacement and harmonic distortion.",
            formula = "PF = P / S = cos(φ) · PF_distortion",
            practicalNote = "Industrial tariffs penalize PF < 0.90–0.95; corrected using automatic capacitor banks (PFI panels).",
            relatedTerms = listOf("Real Power", "Reactive Power", "Capacitor Bank")
        ),
        DictionaryEntry(
            id = "rc_time_constant",
            term = "Time Constant (RC / RL)",
            symbolOrAbbr = "τ",
            unit = "s (ms, μs)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Time required for a first-order RC or RL transient response to reach 63.2% of its final step value (or decay to 36.8%).",
            formula = "τ = R · C (RC) | τ = L / R (RL)",
            practicalNote = "Settling within <1% of steady state takes approximately 5·τ.",
            relatedTerms = listOf("Capacitance", "Inductance", "Low-Pass Filter")
        ),
        DictionaryEntry(
            id = "reactive_power",
            term = "Reactive Power",
            symbolOrAbbr = "Q",
            unit = "VAR / kVAR",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Oscillating power exchanged back and forth each half-cycle between source and inductive/capacitive magnetic or electric fields, performing zero net work.",
            formula = "Q = V · I · sin(φ) = √(S² - P²)",
            practicalNote = "Motors and transformers absorb inductive +kVAR, while capacitors inject -kVAR to support grid voltage.",
            relatedTerms = listOf("Apparent Power", "Power Factor", "Capacitor Bank")
        ),
        DictionaryEntry(
            id = "real_power",
            term = "Real (Active) Power",
            symbolOrAbbr = "P",
            unit = "W / kW / MW",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Average rate at which electrical energy is irreversibly converted into mechanical work, heat, light, or chemical storage.",
            formula = "P = V·I·cos(φ) (1Φ) | P = √3·V_LL·I·cos(φ) (3Φ)",
            practicalNote = "Only real power drives turbine/engine prime-mover fuel consumption and residential kWh meters.",
            relatedTerms = listOf("Apparent Power", "Reactive Power", "Watt")
        ),
        DictionaryEntry(
            id = "resistance",
            term = "Resistance",
            symbolOrAbbr = "R",
            unit = "Ω (kΩ, MΩ)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Opposition to steady electric current flow within a material, converting electrical energy directly into thermal heat.",
            formula = "R = ρ · L / A = V / I",
            practicalNote = "Metallic conductor resistance rises with temperature: R(T) = R0·[1 + α(T - T0)].",
            relatedTerms = listOf("Ohm's Law", "Resistivity", "Joule's Law")
        ),
        DictionaryEntry(
            id = "resistivity",
            term = "Electrical Resistivity",
            symbolOrAbbr = "ρ",
            unit = "Ω·m",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Intrinsic material property measuring how strongly a substance opposes electric current independent of geometry.",
            formula = "ρ = R · A / L",
            practicalNote = "At 20 °C, annealed copper ρ ≈ 1.724×10⁻⁸ Ω·m and aluminum ρ ≈ 2.82×10⁻⁸ Ω·m.",
            relatedTerms = listOf("Resistance", "Busbar Trunking System (BBT)")
        ),
        DictionaryEntry(
            id = "resonance",
            term = "Electrical Resonance",
            symbolOrAbbr = "f0 / fr",
            unit = "Hz",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Condition in an RLC network where inductive and capacitive reactances cancel (XL = Xc), producing purely resistive impedance and sharp gain or impedance peaks.",
            formula = "f0 = 1 / (2π√(LC))",
            practicalNote = "Essential in LLC converters, tuned RF filters, and detuned harmonic PFI banks.",
            relatedTerms = listOf("Capacitive Reactance", "Inductive Reactance", "LLC Resonant Converter")
        ),
        DictionaryEntry(
            id = "rms_voltage",
            term = "Root Mean Square (RMS)",
            symbolOrAbbr = "Vrms / Irms",
            unit = "V / A",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Effective DC-equivalent value of an AC waveform that delivers the exact same average heating power into a resistive load.",
            formula = "Vrms = Vpk / √2 ≈ 0.7071 · Vpk (pure sine)",
            practicalNote = "Non-sinusoidal VFD/rectifier currents require True-RMS meters because crest factor differs from √2.",
            relatedTerms = listOf("Alternating Current", "True-RMS / DMM")
        ),
        DictionaryEntry(
            id = "thevenins_theorem",
            term = "Thevenin's Theorem",
            symbolOrAbbr = "Vth + Rth",
            unit = "V, Ω",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Any linear two-terminal network of sources and resistors can be modeled as a single open-circuit voltage source Vth in series with an equivalent impedance Rth.",
            formula = "Vth = V_open_circuit | Rth = V_oc / I_sc",
            practicalNote = "Simplifies load-line analysis and battery/grid fault impedance modeling.",
            relatedTerms = listOf("Norton's Theorem", "Voltage Divider")
        ),
        DictionaryEntry(
            id = "three_phase_power",
            term = "Three-Phase Power",
            symbolOrAbbr = "3Φ (L1, L2, L3)",
            unit = "V / kW / kVA",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Polyphase AC distribution using three sinusoidal conductors offset by 120° electrically, delivering constant instantaneous power with lower conductor mass.",
            formula = "V_LL = √3 · V_LN | P = √3 · V_LL · I_L · cos(φ)",
            practicalNote = "In 400V/230V 3-phase systems, 400 V is measured phase-to-phase and 230 V phase-to-neutral.",
            relatedTerms = listOf("Alternating Current", "Busbar Trunking System (BBT)", "Induction Motor")
        ),
        DictionaryEntry(
            id = "voltage",
            term = "Voltage (Potential Difference)",
            symbolOrAbbr = "V / U",
            unit = "V (mV, kV)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Electric potential energy difference per unit charge between two circuit points that drives current through a closed path.",
            formula = "V = W / Q = I · R",
            practicalNote = "Always measured in parallel across two nodes (one often being Ground/0V reference).",
            relatedTerms = listOf("Ohm's Law", "Electromotive Force", "Voltage Drop")
        ),
        DictionaryEntry(
            id = "voltage_divider",
            term = "Voltage Divider",
            symbolOrAbbr = "Vout = Vin·R2/(R1+R2)",
            unit = "V",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Passive series network of two impedances that scales an input voltage down into a proportional fraction at the midpoint node.",
            formula = "Vout = Vin · [R2 / (R1 + R2)]",
            practicalNote = "Load resistance connected to Vout must be >> R2 (10x rule) to avoid loading error.",
            relatedTerms = listOf("Potentiometer", "Kirchhoff's Voltage Law")
        ),
        DictionaryEntry(
            id = "voltage_drop",
            term = "Voltage Drop",
            symbolOrAbbr = "ΔV / Vd",
            unit = "V or %",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Reduction in electrical potential along a conductor or feeder caused by cable resistance and inductive reactance carrying load current.",
            formula = "ΔV ≈ 2·I·L·(R·cosφ + X·sinφ)/1000 (1Φ) | √3·I·L·(R·cosφ + X·sinφ)/1000 (3Φ)",
            practicalNote = "IEC/BNBC standards generally limit branch voltage drop to ≤3%–5% to prevent motor overheating.",
            relatedTerms = listOf("Joule's Law", "Busbar Trunking System (BBT)")
        ),
        DictionaryEntry(
            id = "watt",
            term = "Watt",
            symbolOrAbbr = "W",
            unit = "W (mW, kW, MW)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "SI derived unit of power equal to one joule of energy transferred or dissipated per second.",
            formula = "1 W = 1 J/s = 1 V · 1 A (DC / Unity PF)",
            practicalNote = "1 mechanical horsepower (hp) equals 745.7 watts.",
            relatedTerms = listOf("Real Power", "Electrical Energy", "Apparent Power")
        ),

        // =====================================================================
        // COMPONENTS & DEVICES
        // =====================================================================
        DictionaryEntry(
            id = "bjt",
            term = "Bipolar Junction Transistor",
            symbolOrAbbr = "BJT (NPN / PNP)",
            unit = "Ic (A), hFE",
            category = DictionaryCategory.COMPONENTS,
            definition = "Three-terminal current-controlled semiconductor device (Base, Collector, Emitter) where a small base current modulates a larger collector-emitter current.",
            formula = "Ic = β · Ib | Ie = Ib + Ic",
            practicalNote = "Used in analog amplifiers and small-signal drivers; saturation Vce(sat) ≈ 0.1–0.3 V.",
            relatedTerms = listOf("MOSFET", "IGBT")
        ),
        DictionaryEntry(
            id = "bridge_rectifier",
            term = "Bridge Rectifier",
            symbolOrAbbr = "DB / B4",
            unit = "Vdc, PIV",
            category = DictionaryCategory.COMPONENTS,
            definition = "Four-diode diamond topology converting both positive and negative AC half-cycles into pulsating unidirectional DC without needing a center-tapped transformer.",
            formula = "Vdc_avg ≈ (2·Vpk / π) - 2·Vf | Vripple ≈ Iload / (2·f·C)",
            practicalNote = "Each diode drops ~0.7 V (total ~1.4 V loss in conduction path).",
            relatedTerms = listOf("Diode", "Rectifier", "Schottky Diode")
        ),
        DictionaryEntry(
            id = "bbt_busway",
            term = "Busbar Trunking System",
            symbolOrAbbr = "BBT / Busway",
            unit = "A (400A–6300A)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Modular, factory-assembled power distribution system housing insulated copper or aluminum bars in a protective metal enclosure with plug-in tap-off boxes.",
            formula = "ΔV_3Φ = √3 · I · L · (R·cosφ + X·sinφ)",
            practicalNote = "Sandwich-type BBT has ultra-low reactance, better heat dissipation, and easy floor tap-offs vs parallel cables.",
            relatedTerms = listOf("Tap-Off Box", "Switchgear", "Three-Phase Power")
        ),
        DictionaryEntry(
            id = "capacitor_comp",
            term = "Capacitor",
            symbolOrAbbr = "C",
            unit = "F (μF, nF, pF), Vdc",
            category = DictionaryCategory.COMPONENTS,
            definition = "Passive two-terminal component storing energy electrostatically across dielectric-separated plates; used for DC-link filtering, decoupling, timing, and PFI.",
            formula = "I = C · dV/dt | ESR = tan(δ) / (2πfC)",
            practicalNote = "Observe polarity strictly on aluminum electrolytic and tantalum capacitors to prevent venting.",
            relatedTerms = listOf("Capacitance", "Supercapacitor", "Capacitor Bank")
        ),
        DictionaryEntry(
            id = "crystal_oscillator",
            term = "Crystal Oscillator",
            symbolOrAbbr = "XTAL / Y",
            unit = "Hz (kHz, MHz)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Piezoelectric quartz resonator maintaining highly accurate, temperature-stable clock frequencies for microcontrollers and RF synthesizers.",
            formula = "Stability typically ±10 to ±50 ppm",
            practicalNote = "Requires matched load capacitors (typically 12–22 pF) to oscillate cleanly at fundamental frequency.",
            relatedTerms = listOf("Microcontroller (MCU)", "Clock Signal")
        ),
        DictionaryEntry(
            id = "diode",
            term = "PN Junction Diode",
            symbolOrAbbr = "D (A → K)",
            unit = "Vf (V), If (A)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Two-terminal semiconductor allowing current flow in forward bias (Anode to Cathode) once threshold ~0.7 V is exceeded while blocking reverse current.",
            formula = "I = Is · (exp(V / (n·Vt)) - 1)",
            practicalNote = "Always rate reverse peak repetitive voltage (VRRM) ≥ 2× peak circuit voltage.",
            relatedTerms = listOf("Bridge Rectifier", "Schottky Diode", "Zener Diode")
        ),
        DictionaryEntry(
            id = "fuse",
            term = "Fuse",
            symbolOrAbbr = "F",
            unit = "A, I²t",
            category = DictionaryCategory.COMPONENTS,
            definition = "Sacrificial overcurrent protection element containing a calibrated metal link that melts cleanly when excessive current exceeds its I²t let-through curve.",
            formula = "Energy to clear = ∫ i²(t) dt",
            practicalNote = "HRC (High Rupturing Capacity) fuses safely interrupt massive short-circuit currents >80–120 kA.",
            relatedTerms = listOf("Circuit Breaker (MCB / MCCB)", "Short-Circuit Current")
        ),
        DictionaryEntry(
            id = "hall_sensor",
            term = "Hall Effect Sensor",
            symbolOrAbbr = "Hall / ACS",
            unit = "mV/A or T",
            category = DictionaryCategory.COMPONENTS,
            definition = "Transducer producing a transverse voltage proportional to magnetic flux density perpendicular to a current-carrying semiconductor strip.",
            formula = "V_H = (I · B) / (n · q · d)",
            practicalNote = "Provides galvanically isolated DC + AC current sensing in inverters, BMS, and motor drives.",
            relatedTerms = listOf("Current Transformer (CT)", "BLDC Motor")
        ),
        DictionaryEntry(
            id = "igbt",
            term = "Insulated-Gate Bipolar Transistor",
            symbolOrAbbr = "IGBT",
            unit = "Vce (600V–3.3kV), Ic",
            category = DictionaryCategory.COMPONENTS,
            definition = "Three-terminal power semiconductor merging high-impedance MOSFET gate voltage drive with low high-current BJT saturation drop.",
            formula = "P_cond ≈ Vce(sat) · Ic · D",
            practicalNote = "Workhorse switch for 3-phase VFDs, industrial UPS, solar string inverters, and BESS PCS.",
            relatedTerms = listOf("MOSFET", "Gate Driver", "Bidirectional PCS")
        ),
        DictionaryEntry(
            id = "inductor_comp",
            term = "Inductor / Choke",
            symbolOrAbbr = "L",
            unit = "H (μH, mH), Isat",
            category = DictionaryCategory.COMPONENTS,
            definition = "Wire coil wound around air, ferrite, or laminated iron core storing magnetic energy and filtering high-frequency current ripple.",
            formula = "V = L · (dI/dt)",
            practicalNote = "Never exceed core saturation current Isat; inductance collapses sharply once magnetic core saturates.",
            relatedTerms = listOf("Inductance", "Buck Converter", "Common-Mode Choke")
        ),
        DictionaryEntry(
            id = "led",
            term = "Light-Emitting Diode",
            symbolOrAbbr = "LED",
            unit = "Vf (1.8–3.4V), If",
            category = DictionaryCategory.COMPONENTS,
            definition = "Semiconductor p-n junction that emits narrow-spectrum photons via electroluminescence when forward biased.",
            formula = "R_limit = (Vs - Vf) / If",
            practicalNote = "Always limit LED current with a series resistor or constant-current driver.",
            relatedTerms = listOf("PN Junction Diode", "Optocoupler")
        ),
        DictionaryEntry(
            id = "mosfet",
            term = "MOSFET",
            symbolOrAbbr = "Q / M (G, D, S)",
            unit = "Rds(on) mΩ, Vds",
            category = DictionaryCategory.COMPONENTS,
            definition = "Voltage-controlled Metal-Oxide-Semiconductor Field-Effect Transistor using gate electric field to modulate channel conduction between Drain and Source.",
            formula = "P_cond = Id² · Rds(on) · D",
            practicalNote = "Ultra-fast switching (50 kHz–1 MHz+) with SiC MOSFETs dominating high-voltage EV and BESS systems.",
            relatedTerms = listOf("IGBT", "Gate Driver", "Body Diode")
        ),
        DictionaryEntry(
            id = "optocoupler",
            term = "Optocoupler / Optoisolator",
            symbolOrAbbr = "OK / PC817",
            unit = "Viso (kV), CTR %",
            category = DictionaryCategory.COMPONENTS,
            definition = "Component transferring electrical signals between isolated circuits using an internal infrared LED coupled optically to a phototransistor or triac.",
            formula = "CTR = (Ic / If) × 100%",
            practicalNote = "Provides 2.5–5 kV galvanic isolation across SMPS feedback loops and PLC digital inputs.",
            relatedTerms = listOf("Isolation Transformer", "Feedback Loop")
        ),
        DictionaryEntry(
            id = "potentiometer",
            term = "Potentiometer",
            symbolOrAbbr = "POT / RV",
            unit = "Ω",
            category = DictionaryCategory.COMPONENTS,
            definition = "Three-terminal variable resistor with a sliding or rotating wiper contact forming an adjustable voltage divider.",
            formula = "Vwiper = Vtop · α (0 ≤ α ≤ 1)",
            practicalNote = "Connect one end to wiper for a two-terminal rheostat (variable resistance).",
            relatedTerms = listOf("Voltage Divider", "Resistance")
        ),
        DictionaryEntry(
            id = "relay",
            term = "Electromechanical Relay",
            symbolOrAbbr = "K / RLY",
            unit = "Vcoil, A_contact",
            category = DictionaryCategory.COMPONENTS,
            definition = "Electrically operated switch using a magnetic solenoid coil to mechanically actuate isolated NO (Normally Open) and NC (Normally Closed) contacts.",
            formula = "Place anti-parallel flyback diode across DC coil",
            practicalNote = "Contact ratings differ sharply between resistive AC and inductive DC loads.",
            relatedTerms = listOf("Contactor", "Lenz's Law", "Solid-State Relay")
        ),
        DictionaryEntry(
            id = "resistor_comp",
            term = "Resistor",
            symbolOrAbbr = "R",
            unit = "Ω, W",
            category = DictionaryCategory.COMPONENTS,
            definition = "Passive two-terminal component implementing controlled electrical resistance to limit current, divide voltages, or sense current via shunt voltage.",
            formula = "P_max > I² · R · safety_factor",
            practicalNote = "Standard SMD resistors follow E24 (5%) and E96 (1%) preferred value series.",
            relatedTerms = listOf("Ohm's Law", "Voltage Divider", "Thermistor")
        ),
        DictionaryEntry(
            id = "schottky_diode",
            term = "Schottky Diode",
            symbolOrAbbr = "Ds",
            unit = "Vf (0.2–0.45V)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Metal-semiconductor junction diode exhibiting ultra-low forward voltage drop and near-zero reverse recovery time.",
            formula = "P_loss = Vf · If · (1 - D)",
            practicalNote = "Boosts efficiency as freewheeling or OR-ing diode in low-voltage high-frequency converters.",
            relatedTerms = listOf("PN Junction Diode", "Buck Converter")
        ),
        DictionaryEntry(
            id = "scr_thyristor",
            term = "Silicon Controlled Rectifier (Thyristor)",
            symbolOrAbbr = "SCR / Q",
            unit = "A, Vdrm",
            category = DictionaryCategory.COMPONENTS,
            definition = "Four-layer PNPN latching power switch triggered into conduction by a gate pulse and remaining ON until anode current falls below holding current.",
            formula = "V_avg = Vpk·(1 + cos α) / π (half-wave controlled)",
            practicalNote = "Used in soft starters, HVDC converters, and crowbar overvoltage protection.",
            relatedTerms = listOf("TRIAC", "DIAC")
        ),
        DictionaryEntry(
            id = "supercapacitor",
            term = "Supercapacitor (EDLC)",
            symbolOrAbbr = "SC / EDLC",
            unit = "F (1F–3000F)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Electrochemical double-layer capacitor delivering extreme capacitance and power density with hundreds of thousands of rapid charge/discharge cycles.",
            formula = "E = ½C(Vmax² - Vmin²)",
            practicalNote = "Individual cells sit near 2.7 V–3.0 V and require active/passive balancing when stacked in series.",
            relatedTerms = listOf("Capacitance", "BESS")
        ),
        DictionaryEntry(
            id = "thermistor",
            term = "Thermistor (NTC / PTC)",
            symbolOrAbbr = "NTC / PTC",
            unit = "Ω @ 25°C, β (K)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Temperature-sensitive resistor: NTC resistance drops with heat (inrush limiting & temp sensing), while PTC resistance surges above trip temperature.",
            formula = "R(T) = R25 · exp[β · (1/T - 1/298.15)]",
            practicalNote = "NTC limiters are widely placed in series with AC mains input to curb capacitor charging surge.",
            relatedTerms = listOf("Inrush Current", "Resistance")
        ),
        DictionaryEntry(
            id = "transformer",
            term = "Transformer",
            symbolOrAbbr = "T / TX",
            unit = "VA / kVA / MVA, V1:V2",
            category = DictionaryCategory.COMPONENTS,
            definition = "Static electromagnetic machine transferring AC energy between magnetically coupled windings while stepping voltage up/down and providing galvanic isolation.",
            formula = "V1 / V2 = N1 / N2 = I2 / I1",
            practicalNote = "Distribution transformers (e.g., 11 kV / 0.4 kV Dyn11) use Delta primary and Wye-grounded secondary.",
            relatedTerms = listOf("Faraday's Law of Induction", "Isolation Transformer", "Current Transformer (CT)")
        ),
        DictionaryEntry(
            id = "triac",
            term = "TRIAC",
            symbolOrAbbr = "TR / Q",
            unit = "A, Vdrm",
            category = DictionaryCategory.COMPONENTS,
            definition = "Bidirectional three-terminal thyristor capable of conducting AC current in both positive and negative half-cycles when triggered at the Gate.",
            formula = "Phase-angle firing α ∈ [0°, 180°]",
            practicalNote = "Standard solid-state control element in AC dimmers, fan speed regulators, and heaters.",
            relatedTerms = listOf("Silicon Controlled Rectifier (Thyristor)", "Snubber Circuit")
        ),
        DictionaryEntry(
            id = "varistor_mov",
            term = "Varistor (MOV)",
            symbolOrAbbr = "MOV / RV",
            unit = "V_clamp, J",
            category = DictionaryCategory.COMPONENTS,
            definition = "Metal-Oxide Varistor exhibiting nonlinear symmetric resistance that stays high-impedance at normal voltage and clamps sharply during transient surges.",
            formula = "I = k · V^α (α ≈ 20..50)",
            practicalNote = "Core surge suppression element inside Type 2 SPDs and power strips; pair with thermal fuse.",
            relatedTerms = listOf("Surge Protective Device (SPD)", "Zener Diode")
        ),
        DictionaryEntry(
            id = "voltage_regulator_ic",
            term = "Linear Voltage Regulator (78xx / LDO)",
            symbolOrAbbr = "U / VREG",
            unit = "Vout, Iout, Vdrop",
            category = DictionaryCategory.COMPONENTS,
            definition = "Monolithic IC regulating a steady DC output voltage by dynamically adjusting internal pass-transistor series resistance.",
            formula = "P_diss = (Vin - Vout) · Iout",
            practicalNote = "LDOs operate with <0.3 V headroom; use buck converters when (Vin - Vout)·Iout causes excessive heat.",
            relatedTerms = listOf("Buck Converter", "Feedback Loop")
        ),
        DictionaryEntry(
            id = "zener_diode",
            term = "Zener Diode",
            symbolOrAbbr = "DZ",
            unit = "Vz (2.4V–200V), Pz",
            category = DictionaryCategory.COMPONENTS,
            definition = "Specially doped silicon diode engineered to conduct reliably in reverse breakdown at a precise reference clamping voltage Vz.",
            formula = "R_series = (Vin - Vz) / (Iz_min + Iload_max)",
            practicalNote = "Used for voltage references, shunt regulation, and transient gate protection.",
            relatedTerms = listOf("PN Junction Diode", "Varistor (MOV)")
        ),

        // =====================================================================
        // POWER & PROTECTION SYSTEMS
        // =====================================================================
        DictionaryEntry(
            id = "acb",
            term = "Air Circuit Breaker",
            symbolOrAbbr = "ACB",
            unit = "800A–6300A, Icu (kA)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Heavy-duty main low-voltage switchgear breaker extinguishing high fault arcs in open air arc-chutes, with microprocessor LSI/LSIG protection trips.",
            formula = "Icu = Ultimate short-circuit breaking capacity (50–100 kA)",
            practicalNote = "Installed on transformer main LT incomers, bus couplers, and 1600A+ BBT risers.",
            relatedTerms = listOf("Circuit Breaker (MCB / MCCB)", "Selectivity / Discrimination", "Switchgear")
        ),
        DictionaryEntry(
            id = "ats",
            term = "Automatic Transfer Switch",
            symbolOrAbbr = "ATS",
            unit = "A, Poles (3P/4P)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Interlocked dual-source switching assembly automatically transferring load from failed grid mains to standby diesel generator or BESS and back.",
            formula = "Mechanical + Electrical Interlock prevents parallel backfeed",
            practicalNote = "Uses 4-pole switching when utility neutral and generator neutral require isolation.",
            relatedTerms = listOf("Switchgear", "BESS", "Uninterruptible Power Supply (UPS)")
        ),
        DictionaryEntry(
            id = "capacitor_bank",
            term = "Capacitor Bank (PFI Panel)",
            symbolOrAbbr = "PFI / APFC",
            unit = "kVAR",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Stepped array of power capacitors controlled by an APFC relay to supply leading reactive current, improving facility power factor toward unity.",
            formula = "Qc(kVAR) = P(kW) · [tan(arccos PF1) - tan(arccos PF2)]",
            practicalNote = "Add 7% or 14% detuning reactors where VFDs/rectifiers introduce 5th/7th harmonics.",
            relatedTerms = listOf("Power Factor", "Reactive Power", "Harmonic Distortion (THD)")
        ),
        DictionaryEntry(
            id = "mcb_mccb",
            term = "Circuit Breaker (MCB / MCCB)",
            symbolOrAbbr = "MCB / MCCB",
            unit = "In (A), Icu (kA)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Resettable protective switch interrupting both thermal overloads (bimetal/electronic) and magnetic short circuits automatically.",
            formula = "Trip Curves: Type B (3–5·In), C (5–10·In), D (10–20·In)",
            practicalNote = "MCBs handle ≤125 A branch circuits; MCCBs serve 100 A–1600 A feeders with adjustable trip settings.",
            relatedTerms = listOf("Air Circuit Breaker", "Fuse", "Earth Leakage Breaker (RCCB / RCBO)")
        ),
        DictionaryEntry(
            id = "contactor",
            term = "Magnetic Contactor",
            symbolOrAbbr = "KM / MC",
            unit = "AC-3 Amps",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Heavy-duty electromagnetic power relay engineered for frequent motor starting and resistive load switching with arc-suppression chambers.",
            formula = "Pair with Thermal Overload Relay (TOR) for motor protection",
            practicalNote = "Utilization categories: AC-1 (resistive heaters) vs AC-3 (squirrel-cage motors).",
            relatedTerms = listOf("Overload Relay", "Star-Delta Starter", "Electromechanical Relay")
        ),
        DictionaryEntry(
            id = "current_transformer",
            term = "Current Transformer",
            symbolOrAbbr = "CT",
            unit = "Ratio (e.g. 400/5 A), VA",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Instrument transformer producing a scaled-down, isolated secondary current (typically 5 A or 1 A) proportional to high primary AC busbar current.",
            formula = "I_sec = I_pri / N_ratio",
            practicalNote = "CRITICAL SAFETY: Never open-circuit the secondary of an energized CT; lethal high voltages develop.",
            relatedTerms = listOf("Potential Transformer (PT)", "Transformer", "Net Metering")
        ),
        DictionaryEntry(
            id = "demand_factor",
            term = "Demand & Diversity Factor",
            symbolOrAbbr = "DF / Kd",
            unit = "0..1 (%)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Demand factor = Max demand / Connected load (≤1); Diversity factor = Sum of individual max demands / Coincident system max demand (≥1).",
            formula = "P_demand = P_connected × Demand Factor",
            practicalNote = "Prevents costly oversizing of transformers, generators, and main feeders.",
            relatedTerms = listOf("Real Power", "Three-Phase Power")
        ),
        DictionaryEntry(
            id = "earthing_system",
            term = "Earthing / Grounding System (TN-S, TT, IT)",
            symbolOrAbbr = "PE / Earth",
            unit = "Ω (Earth Resistance)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Intentional low-impedance connection of exposed conductive frames and system neutral to earth mass to clear faults rapidly and cap touch voltage.",
            formula = "V_touch = I_fault × R_earth ≤ 50 V AC",
            practicalNote = "TN-S carries separate Neutral (N) and Protective Earth (PE); TT uses local earth electrodes + mandatory RCCB.",
            relatedTerms = listOf("Earth Leakage Breaker (RCCB / RCBO)", "Switchgear")
        ),
        DictionaryEntry(
            id = "rccb_rcbo",
            term = "Earth Leakage Breaker (RCCB / RCBO)",
            symbolOrAbbr = "RCCB / RCBO",
            unit = "IΔn (30mA / 300mA)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Residual-current device tripping within ~30 ms if phase and neutral currents differ due to leakage to earth; RCBO combines overload + short-circuit + residual protection.",
            formula = "|I_L - I_N| ≥ IΔn → Instant Trip",
            practicalNote = "Use 30 mA for personal shock protection and 300 mA for building fire protection; Type B handles DC leakage from VFDs/EVs.",
            relatedTerms = listOf("Earthing / Grounding System (TN-S, TT, IT)", "Circuit Breaker (MCB / MCCB)")
        ),
        DictionaryEntry(
            id = "harmonics_thd",
            term = "Total Harmonic Distortion",
            symbolOrAbbr = "THD",
            unit = "%",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Measure of waveform distortion caused by non-linear power electronics loads, expressed as RMS sum of harmonics relative to fundamental frequency.",
            formula = "THD = √(V2² + V3² + V4² + ...) / V1 × 100%",
            practicalNote = "IEEE 519 recommends voltage THD ≤ 5% at PCC; triple harmonics (3rd, 9th) stack dangerously in neutral conductors.",
            relatedTerms = listOf("Fast Fourier Transform (FFT)", "Active PFC", "Capacitor Bank")
        ),
        DictionaryEntry(
            id = "inrush_current",
            term = "Inrush Current",
            symbolOrAbbr = "I_inrush",
            unit = "A",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Brief high-amplitude surge drawn at power-on by discharged DC-link capacitors, cold incandescent filaments, or transformer core magnetization.",
            formula = "I_peak ≈ V_pk / ESR_total",
            practicalNote = "Mitigated using NTC thermistors, pre-charge resistors, or soft-start contactors.",
            relatedTerms = listOf("Thermistor (NTC / PTC)", "Transformer")
        ),
        DictionaryEntry(
            id = "isolation_transformer",
            term = "Isolation Transformer",
            symbolOrAbbr = "1:1 Iso TX",
            unit = "VA / kVA",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Transformer with equal primary/secondary turns and reinforced inter-winding insulation, decoupling secondary circuits from earth-referenced mains.",
            formula = "V_out = V_in (electrically floating secondary)",
            practicalNote = "Protects lab technicians when probing mains-powered oscilloscopes and suppresses common-mode noise.",
            relatedTerms = listOf("Transformer", "Optocoupler")
        ),
        DictionaryEntry(
            id = "overload_relay",
            term = "Thermal / Electronic Overload Relay",
            symbolOrAbbr = "OLR / TOR",
            unit = "A (Trip Class 10/20)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Inverse-time protective device modeling motor winding heating (I²t) to allow safe startup surges while tripping on sustained overload or phase loss.",
            formula = "Set dial = Motor FLA (Full Load Amps)",
            practicalNote = "Does NOT clear short circuits; always back up with a downstream MCCB or fuse.",
            relatedTerms = listOf("Magnetic Contactor", "Induction Motor")
        ),
        DictionaryEntry(
            id = "potential_transformer",
            term = "Potential (Voltage) Transformer",
            symbolOrAbbr = "PT / VT",
            unit = "Ratio (e.g. 11kV / 110V)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "High-accuracy step-down instrument transformer safely scaling medium/high voltages down to standardized 110 V or 100 V for metering and relays.",
            formula = "V_sec = V_pri / Ratio",
            practicalNote = "Unlike a CT, a PT secondary must never be short-circuited and requires secondary fusing.",
            relatedTerms = listOf("Current Transformer", "Switchgear")
        ),
        DictionaryEntry(
            id = "rmu",
            term = "Ring Main Unit",
            symbolOrAbbr = "RMU",
            unit = "11kV / 33kV, 630A",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Compact sealed metal-enclosed MV switchgear featuring load-break switches and VCB/fuse tee-off for looping 11 kV–33 kV utility distribution rings.",
            formula = "Typical config: 2 Load-Break Incomers + 1 VCB Transformer Feeder",
            practicalNote = "SF6-free clean-air RMUs allow feeding a facility from either side during cable maintenance.",
            relatedTerms = listOf("Vacuum Circuit Breaker", "Transformer")
        ),
        DictionaryEntry(
            id = "selectivity",
            term = "Protection Selectivity (Discrimination)",
            symbolOrAbbr = "TCC Coordination",
            unit = "ms / A",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Time-current coordination ensuring only the protective breaker immediately upstream of a fault trips, keeping all healthy parallel feeders energized.",
            formula = "t_upstream(I_f) > t_downstream(I_f) + Δt_margin",
            practicalNote = "Achieved via current selectivity, time-step grading (LSI), or zone-selective interlocking (ZSI).",
            relatedTerms = listOf("Air Circuit Breaker", "Circuit Breaker (MCB / MCCB)")
        ),
        DictionaryEntry(
            id = "short_circuit_current",
            term = "Prospective Short-Circuit Current",
            symbolOrAbbr = "Isc / Ik''",
            unit = "kA",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Maximum fault current that would flow if a bolted zero-impedance fault occurred at a busbar or panelboard.",
            formula = "Isc = V_phase / Z_source_total ≈ (S_tx / (√3·V)) / (%Z / 100)",
            practicalNote = "Every breaker and BBT busway on that bus must have breaking/withstand kA ≥ local Isc.",
            relatedTerms = listOf("Air Circuit Breaker", "Busbar Trunking System (BBT)")
        ),
        DictionaryEntry(
            id = "spd",
            term = "Surge Protective Device",
            symbolOrAbbr = "SPD",
            unit = "Uc (V), Imax (kA)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Transient voltage clamping assembly (MOV + GDT) diverting lightning-induced or switching surges safely to ground within nanoseconds.",
            formula = "Type 1 (10/350 μs lightning) → Type 2 (8/20 μs panel) → Type 3 (load)",
            practicalNote = "Keep SPD connecting leads as short and straight as possible (<0.5 m total) to minimize inductive let-through.",
            relatedTerms = listOf("Varistor (MOV)", "Earthing / Grounding System (TN-S, TT, IT)")
        ),
        DictionaryEntry(
            id = "switchgear",
            term = "Switchgear (LT / HT Panel)",
            symbolOrAbbr = "MDB / LT / HT",
            unit = "400V / 11kV / 33kV",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Integrated assembly of disconnectors, circuit breakers, busbars, PTs/CTs, and protective relays controlling, isolating, and protecting power feeders.",
            formula = "Forms 1 to 4b internal compartmentalization per IEC 61439",
            practicalNote = "Main Distribution Boards (MDB) often feed downstream sub-DBs via armored cables or BBT risers.",
            relatedTerms = listOf("Air Circuit Breaker", "Busbar Trunking System (BBT)", "Ring Main Unit")
        ),
        DictionaryEntry(
            id = "tap_off_box",
            term = "Tap-Off Box (Plug-In Unit)",
            symbolOrAbbr = "TOB",
            unit = "16A–800A",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Enclosed MCCB/fuse distribution unit clamped or plugged directly onto energized or de-energized busbar trunking outlets to feed local machinery or floors.",
            formula = "Includes interlocked cover preventing removal while breaker is ON",
            practicalNote = "Eliminates long parallel sub-main cable runs from main switchboard to distant factory machines.",
            relatedTerms = listOf("Busbar Trunking System (BBT)", "Circuit Breaker (MCB / MCCB)")
        ),
        DictionaryEntry(
            id = "ups",
            term = "Uninterruptible Power Supply",
            symbolOrAbbr = "UPS",
            unit = "kVA, Back-up min",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Power electronics system providing zero-transfer-time (online double conversion) or millisecond backup AC power to critical IT, medical, and control loads.",
            formula = "Rectifier (AC→DC) + Battery Bank + Inverter (DC→AC)",
            practicalNote = "True online double-conversion UPS continuously isolates sensitive loads from sags, spikes, and frequency drift.",
            relatedTerms = listOf("BESS", "Bidirectional PCS", "Automatic Transfer Switch")
        ),
        DictionaryEntry(
            id = "vcb",
            term = "Vacuum Circuit Breaker",
            symbolOrAbbr = "VCB",
            unit = "11kV–36kV, 25–40 kA",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Medium-voltage breaker whose contacts open inside a sealed high-vacuum interrupter bottle where metallic arc plasma extinguishes cleanly at first current zero.",
            formula = "Dielectric recovery within microseconds in <10⁻⁵ Torr vacuum",
            practicalNote = "Virtually maintenance-free for 10,000+ operations; standard on 11 kV/33 kV BESS & factory substations.",
            relatedTerms = listOf("Ring Main Unit", "Switchgear", "Air Circuit Breaker")
        ),

        // =====================================================================
        // SOLAR PV & BESS
        // =====================================================================
        DictionaryEntry(
            id = "bms",
            term = "Battery Management System",
            symbolOrAbbr = "BMS",
            unit = "SoC %, Cell mV",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Embedded controller monitoring individual battery cell voltages, string currents, and temperatures to enforce safety limits, active balancing, and SoC estimation.",
            formula = "Communicates via CAN / Modbus RTU with PCS & EMS",
            practicalNote = "Opens DC rack contactors immediately upon over-voltage, under-voltage, over-temp, or over-current.",
            relatedTerms = listOf("BESS", "State of Charge (SoC)", "LFP Battery")
        ),
        DictionaryEntry(
            id = "bess",
            term = "Battery Energy Storage System",
            symbolOrAbbr = "BESS",
            unit = "kW / kWh / MWh",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Containerized or cabinet electrochemical storage plant pairing LFP battery racks, BMS, thermal management, bidirectional PCS, and step-up transformer.",
            formula = "Usable kWh = Nominal kWh × DoD × η_PCS",
            practicalNote = "Provides peak shaving, solar time-shifting, backup microgrid forming, and grid frequency support.",
            relatedTerms = listOf("Bidirectional PCS", "Battery Management System", "Peak Shaving")
        ),
        DictionaryEntry(
            id = "pcs_inverter",
            term = "Bidirectional Power Conversion System",
            symbolOrAbbr = "PCS",
            unit = "kW / kVA, 1500VDC",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Four-quadrant bidirectional inverter/rectifier connecting DC battery banks to AC grid/load, handling both charging (AC→DC) and discharging (DC→AC).",
            formula = "Supports Grid-Following (P/Q) & Grid-Forming (V/f) modes",
            practicalNote = "1500 V DC container PCS achieves lower DC copper loss and higher power density than 800 V racks.",
            relatedTerms = listOf("BESS", "Grid-Tied Inverter", "Hybrid Solar Inverter")
        ),
        DictionaryEntry(
            id = "c_rate",
            term = "C-Rate",
            symbolOrAbbr = "C",
            unit = "h⁻¹ (e.g. 0.5C, 1C)",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Normalized charge or discharge current rate relative to battery capacity; 1C empties nominal capacity in 1 hour, 0.5C in 2 hours.",
            formula = "I(A) = C_rate × Ah_rated | Duration(h) = 1 / C_rate",
            practicalNote = "Utility LFP BESS typically operates at 0.25C–0.5C for maximum cycle life (>6000 cycles).",
            relatedTerms = listOf("BESS", "LFP Battery", "Depth of Discharge (DoD)")
        ),
        DictionaryEntry(
            id = "dod",
            term = "Depth of Discharge",
            symbolOrAbbr = "DoD",
            unit = "%",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Percentage of total nominal battery capacity discharged relative to full charge; inverse complement of State of Charge (DoD = 100% − SoC).",
            formula = "E_usable = E_nominal × DoD_max",
            practicalNote = "Modern LFP racks permit 85%–90% DoD daily, whereas lead-acid banks should stay ≤50% DoD.",
            relatedTerms = listOf("State of Charge (SoC)", "LFP Battery")
        ),
        DictionaryEntry(
            id = "ems",
            term = "Energy Management System",
            symbolOrAbbr = "EMS",
            unit = "kW dispatch",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Supervisory site controller coordinating PV inverters, BESS PCS, diesel generators, and utility meter targets to optimize tariff savings and microgrid stability.",
            formula = "Optimizes P_grid = P_load - P_pv ± P_bess - P_gen",
            practicalNote = "Supports zero-export control, TOU tariff arbitrage, and generator fuel-saver minimum loading.",
            relatedTerms = listOf("BESS", "Net Metering", "Peak Shaving")
        ),
        DictionaryEntry(
            id = "grid_tied_inverter",
            term = "Grid-Tied (On-Grid) Solar Inverter",
            symbolOrAbbr = "On-Grid Inv",
            unit = "kW, 230V / 400V",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "MPPT solar inverter synchronizing phase and frequency to utility mains (IEEE 1547 / VDE 4105) to inject PV power directly into local loads and grid.",
            formula = "Shuts down automatically on grid loss (Anti-Islanding)",
            practicalNote = "Requires no batteries and delivers fastest payback ROI under Net Metering tariffs.",
            relatedTerms = listOf("Hybrid Solar Inverter", "Net Metering", "MPPT")
        ),
        DictionaryEntry(
            id = "hybrid_inverter",
            term = "Hybrid Solar Inverter",
            symbolOrAbbr = "Hybrid Inv",
            unit = "kW, 48V / HV DC",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Multi-port power converter integrating MPPT solar inputs, bidirectional battery charger/inverter, utility grid tie, and critical UPS backup output.",
            formula = "Operates seamlessly in Self-Use, Backup, Peak-Shave, or Net-Meter modes",
            practicalNote = "Switches critical loads to battery backup in <10 ms during utility blackouts.",
            relatedTerms = listOf("Grid-Tied (On-Grid) Solar Inverter", "Off-Grid Inverter", "BESS")
        ),
        DictionaryEntry(
            id = "irradiance",
            term = "Solar Irradiance",
            symbolOrAbbr = "G",
            unit = "W/m²",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Instantaneous solar radiant power incident per square meter of PV module plane; Standard Test Conditions define 1000 W/m².",
            formula = "P_pv ≈ P_stc · (G / 1000) · [1 + γ(T_cell - 25°C)]",
            practicalNote = "Peak Sun Hours (PSH) expresses daily insolation (kWh/m²/day) as equivalent hours at 1000 W/m².",
            relatedTerms = listOf("Performance Ratio (PR)", "MPPT")
        ),
        DictionaryEntry(
            id = "lfp_battery",
            term = "LFP Battery (LiFePO4)",
            symbolOrAbbr = "LFP",
            unit = "3.2V/cell, Wh/kg",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Lithium Iron Phosphate battery chemistry featuring exceptional thermal runaway stability, flat 3.2 V discharge plateau, and 4,000–8,000+ deep cycles.",
            formula = "16S ≈ 51.2 V nominal (LV) | 240S–468S ≈ 768–1500 V (HV)",
            practicalNote = "Dominant chemistry for residential hybrid storage and utility-scale BESS containers.",
            relatedTerms = listOf("BESS", "Battery Management System", "C-Rate")
        ),
        DictionaryEntry(
            id = "mppt",
            term = "Maximum Power Point Tracking",
            symbolOrAbbr = "MPPT",
            unit = "Vmp, Imp, >99% track",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Dynamic DC-DC control algorithm continuously adjusting PV operating voltage to hold the solar string at peak Vmp × Imp power despite changing sun and temperature.",
            formula = "dP / dV = 0 at Maximum Power Point (Pmp = Vmp · Imp)",
            practicalNote = "Harvests 15%–30% more energy than legacy PWM charge controllers in cold/cloudy conditions.",
            relatedTerms = listOf("Open-Circuit Voltage (Voc)", "Grid-Tied (On-Grid) Solar Inverter")
        ),
        DictionaryEntry(
            id = "net_metering",
            term = "Net Metering",
            symbolOrAbbr = "NEM",
            unit = "kWh Import / Export",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Bi-directional utility billing mechanism crediting surplus rooftop solar kWh exported to the grid against kWh imported during night or peak hours.",
            formula = "Net Bill = (kWh_import × Tariff_in) - (kWh_export × Tariff_out)",
            practicalNote = "In Bangladesh (NEM Policy), eligible 3-phase/1-phase consumers export surplus solar generation via bidirectional smart meters.",
            relatedTerms = listOf("Grid-Tied (On-Grid) Solar Inverter", "Energy Management System")
        ),
        DictionaryEntry(
            id = "off_grid_inverter",
            term = "Off-Grid Inverter",
            symbolOrAbbr = "Off-Grid Inv",
            unit = "kW, Pure Sine",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Standalone DC-to-AC inverter generating an independent 230V/400V grid-forming voltage reference directly from battery banks without utility mains.",
            formula = "Forms V/f independently; never backfeeds utility lines",
            practicalNote = "Size inverter surge rating (2x nominal) carefully for pumps, compressors, and induction motors.",
            relatedTerms = listOf("Hybrid Solar Inverter", "BESS")
        ),
        DictionaryEntry(
            id = "voc_pv",
            term = "Open-Circuit Voltage (PV)",
            symbolOrAbbr = "Voc",
            unit = "V",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Maximum voltage across an unloaded solar panel or string; rises significantly in cold morning ambient temperatures.",
            formula = "Voc(Tmin) = Voc_stc · [1 + β_voc · (Tmin - 25°C)] (β < 0)",
            practicalNote = "NEVER let cold-weather string Voc exceed the inverter maximum DC input rating (e.g., 1000 V or 1500 V).",
            relatedTerms = listOf("Maximum Power Point Tracking", "Short-Circuit Current (Isc)")
        ),
        DictionaryEntry(
            id = "peak_shaving",
            term = "Peak Shaving",
            symbolOrAbbr = "BESS Dispatch",
            unit = "kW demand cap",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Discharging BESS power during brief high-demand intervals to cap utility grid import kW and slash monthly maximum-demand charges.",
            formula = "P_bess = max(0, P_facility - P_grid_limit)",
            practicalNote = "Often pays back commercial BESS investments faster than simple energy arbitrage.",
            relatedTerms = listOf("BESS", "Energy Management System")
        ),
        DictionaryEntry(
            id = "performance_ratio",
            term = "Performance Ratio (PV)",
            symbolOrAbbr = "PR",
            unit = "% (typically 75–84%)",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Dimensionless solar plant quality metric comparing actual AC energy yield to theoretical STC yield under measured plane-of-array irradiation.",
            formula = "PR = E_ac_kwh / (P_dc_kwp × H_poa_kwh_m2)",
            practicalNote = "Accounts for temperature derating, soiling, wiring loss, inverter efficiency, and clipping.",
            relatedTerms = listOf("Solar Irradiance", "Grid-Tied (On-Grid) Solar Inverter")
        ),
        DictionaryEntry(
            id = "round_trip_efficiency",
            term = "Round-Trip Efficiency",
            symbolOrAbbr = "RTE",
            unit = "% (85%–92%)",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Ratio of AC energy delivered back out of a storage system during discharge to total AC energy consumed while charging.",
            formula = "RTE = (E_discharged_ac / E_charged_ac) × 100%",
            practicalNote = "Includes PCS bidirectional losses, battery internal I²R losses, and HVAC/BMS auxiliary power.",
            relatedTerms = listOf("BESS", "Electrical Efficiency")
        ),
        DictionaryEntry(
            id = "soc",
            term = "State of Charge",
            symbolOrAbbr = "SoC",
            unit = "% (0–100%)",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Remaining usable charge stored in a battery bank expressed as a percentage of its current full-charge capacity.",
            formula = "SoC(t) = SoC(0) - (1 / C_eff) ∫ I(t) dt",
            practicalNote = "Estimated by BMS using coulomb counting fused with OCV/EKF voltage calibration.",
            relatedTerms = listOf("Battery Management System", "Depth of Discharge (DoD)")
        ),

        // =====================================================================
        // ANALOG & POWER ELECTRONICS
        // =====================================================================
        DictionaryEntry(
            id = "active_pfc",
            term = "Active Power Factor Correction",
            symbolOrAbbr = "Active PFC",
            unit = "PF > 0.98",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Front-end boost converter stage shaping AC input current into a smooth sine wave in phase with line voltage to achieve PF ~0.99 and low THD.",
            formula = "V_bus_dc ≈ 380–400 V from 85–265 VAC universal input",
            practicalNote = "Required above 75 W in most SMPS power supplies to meet IEC 61000-3-2 harmonic limits.",
            relatedTerms = listOf("Power Factor", "Boost Converter", "Total Harmonic Distortion")
        ),
        DictionaryEntry(
            id = "bode_plot",
            term = "Bode Plot",
            symbolOrAbbr = "|H(jω)|, ∠H(jω)",
            unit = "dB vs log(Hz)",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Pair of semi-logarithmic frequency-response graphs displaying magnitude gain (dB) and phase shift (degrees) across frequency.",
            formula = "Gain(dB) = 20 · log10(|Vout / Vin|)",
            practicalNote = "Standard tool for checking RC filter cutoffs (-3 dB) and op-amp/SMPS stability margins.",
            relatedTerms = listOf("Phase Margin", "Low-Pass Filter", "Decibel (dB / dBm)")
        ),
        DictionaryEntry(
            id = "boost_converter",
            term = "Boost Converter (Step-Up)",
            symbolOrAbbr = "Boost DC-DC",
            unit = "Vout > Vin",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Non-isolated switching converter storing energy in an input inductor during switch ON-time and releasing it at elevated voltage into output capacitor.",
            formula = "Vout = Vin / (1 - D) (Continuous Conduction Mode)",
            practicalNote = "Widely used in solar MPPT stages and active PFC front-ends.",
            relatedTerms = listOf("Buck Converter", "Duty Cycle", "Active Power Factor Correction")
        ),
        DictionaryEntry(
            id = "buck_converter",
            term = "Buck Converter (Step-Down)",
            symbolOrAbbr = "Buck DC-DC",
            unit = "Vout < Vin",
            category = DictionaryCategory.ELECTRONICS,
            definition = "High-efficiency switching step-down regulator chopping DC input into PWM pulses smoothed by an LC low-pass filter.",
            formula = "Vout = D · Vin | ΔIL = Vout·(1 - D) / (f_sw · L)",
            practicalNote = "Synchronous buck replaces the catch diode with a second low-Rds(on) MOSFET for >95% efficiency.",
            relatedTerms = listOf("Boost Converter", "Duty Cycle", "PWM (Pulse Width Modulation)")
        ),
        DictionaryEntry(
            id = "cmrr",
            term = "Common-Mode Rejection Ratio",
            symbolOrAbbr = "CMRR",
            unit = "dB",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Ability of a differential amplifier or instrumentation op-amp to amplify differential signals while rejecting noise appearing equally on both inputs.",
            formula = "CMRR(dB) = 20 · log10(Ad / Acm)",
            practicalNote = "Precision current-shunt monitors require CMRR > 80–120 dB.",
            relatedTerms = listOf("Operational Amplifier (Op-Amp)", "Differential Signal")
        ),
        DictionaryEntry(
            id = "dab_converter",
            term = "Dual Active Bridge Converter",
            symbolOrAbbr = "DAB",
            unit = "kW, Isolated Bi-dir",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Symmetric bidirectional isolated DC-DC topology pairing two full-bridge stages across a high-frequency transformer controlled by phase shift.",
            formula = "P = (n·V1·V2·φ·(π - |φ|)) / (2·π²·f_sw·L)",
            practicalNote = "Enables zero-voltage switching (ZVS) in EV chargers and solid-state BESS transformers.",
            relatedTerms = listOf("LLC Resonant Converter", "ZVS / ZCS (Soft Switching)")
        ),
        DictionaryEntry(
            id = "dead_time",
            term = "Dead Time",
            symbolOrAbbr = "t_dead",
            unit = "ns – μs",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Intentional brief off-time inserted between turning OFF one half-bridge switch and turning ON its complementary partner.",
            formula = "Prevents shoot-through short across DC bus",
            practicalNote = "Excessive dead time hurts efficiency via body-diode conduction and waveform distortion.",
            relatedTerms = listOf("H-Bridge Inverter", "Gate Driver", "IGBT")
        ),
        DictionaryEntry(
            id = "flyback_converter",
            term = "Flyback Converter",
            symbolOrAbbr = "Flyback SMPS",
            unit = "5W–150W Isolated",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Isolated buck-boost derivative storing energy in a gapped coupled inductor during primary conduction and transferring it to secondary during switch OFF-time.",
            formula = "Vout = Vin · (Ns/Np) · [D / (1 - D)]",
            practicalNote = "Most economical isolated topology for phone adapters, auxiliary bias rails, and TV PSUs.",
            relatedTerms = listOf("Snubber Circuit", "Optocoupler")
        ),
        DictionaryEntry(
            id = "gate_driver",
            term = "Gate Driver",
            symbolOrAbbr = "DRV / IR2110",
            unit = "±A peak, Vgs",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Dedicated high-current buffer IC charging and discharging MOSFET/IGBT gate capacitance cleanly within nanoseconds, often via isolated bootstrap or transformer.",
            formula = "I_gate ≈ Qg / t_rise | Rg_ext damps gate ringing",
            practicalNote = "Bootstrap supply allows driving a high-side N-MOSFET in half-bridge and H-bridge stages.",
            relatedTerms = listOf("MOSFET", "IGBT", "Dead Time")
        ),
        DictionaryEntry(
            id = "h_bridge",
            term = "H-Bridge Inverter",
            symbolOrAbbr = "H-Bridge",
            unit = "DC → AC / Motor",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Four-switch topology arranged in an 'H' around a load allowing polarity reversal, bipolar/unipolar SPWM AC synthesis, and four-quadrant motor braking.",
            formula = "V_ab = ±V_dc (full bridge) vs ±V_dc/2 (half bridge)",
            practicalNote = "Followed by an LC filter to produce pure-sine 230 V AC in single-phase inverters.",
            relatedTerms = listOf("SPWM / SVPWM", "Dead Time", "Off-Grid Inverter")
        ),
        DictionaryEntry(
            id = "llc_converter",
            term = "LLC Resonant Converter",
            symbolOrAbbr = "LLC",
            unit = "kHz–MHz, >96% η",
            category = DictionaryCategory.ELECTRONICS,
            definition = "High-efficiency resonant isolated DC-DC converter regulating output via switching frequency modulation near its series/magnetizing tank resonance.",
            formula = "fr1 = 1 / (2π√(Lr · Cr))",
            practicalNote = "Achieves ZVS on primary MOSFETs and ZCS on secondary rectifiers with minimal EMI.",
            relatedTerms = listOf("Electrical Resonance", "ZVS / ZCS (Soft Switching)", "Dual Active Bridge Converter")
        ),
        DictionaryEntry(
            id = "low_pass_filter",
            term = "Low-Pass / High-Pass Filter",
            symbolOrAbbr = "LPF / HPF",
            unit = "fc (Hz), dB/dec",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Frequency-selective passive or active network passing signals below (LPF) or above (HPF) its -3 dB cutoff frequency fc.",
            formula = "fc = 1 / (2πRC) (1st-order roll-off -20 dB/decade)",
            practicalNote = "LC low-pass output filters convert high-frequency inverter PWM into clean 50 Hz sine waves.",
            relatedTerms = listOf("Bode Plot", "Time Constant (RC / RL)")
        ),
        DictionaryEntry(
            id = "opamp",
            term = "Operational Amplifier",
            symbolOrAbbr = "Op-Amp",
            unit = "Aol (dB), GBW (MHz)",
            category = DictionaryCategory.ELECTRONICS,
            definition = "High-gain differential voltage amplifier building block configured via negative feedback into precision gain stages, active filters, integrators, or comparators.",
            formula = "Non-Inv: Av = 1 + Rf/Rin | Inv: Av = -Rf/Rin",
            practicalNote = "Golden rules with negative feedback: V+ ≈ V- and practically zero input bias current.",
            relatedTerms = listOf("Common-Mode Rejection Ratio", "Gain Bandwidth Product", "Slew Rate")
        ),
        DictionaryEntry(
            id = "phase_margin",
            term = "Phase Margin",
            symbolOrAbbr = "PM",
            unit = "° (Target 45°–75°)",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Safety margin in degrees between open-loop phase shift and -180° at the unity-gain (0 dB) crossover frequency in a feedback control loop.",
            formula = "PM = 180° + ∠G(jω_gc)",
            practicalNote = "PM < 30° causes ringing and overshoot; PM ≤ 0° turns the converter into an oscillator.",
            relatedTerms = listOf("Bode Plot", "Operational Amplifier (Op-Amp)")
        ),
        DictionaryEntry(
            id = "pwm",
            term = "Pulse Width Modulation",
            symbolOrAbbr = "PWM / SPWM",
            unit = "% Duty, f_sw",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Digital modulation technique encoding analog voltage amplitude or sinusoidal waveforms into fixed-frequency variable-width rectangular pulses.",
            formula = "V_avg = D · V_bus",
            practicalNote = "Enables power switches to stay either fully ON or fully OFF, slashing linear heat dissipation.",
            relatedTerms = listOf("Duty Cycle", "Buck Converter", "H-Bridge Inverter")
        ),
        DictionaryEntry(
            id = "slew_rate",
            term = "Slew Rate",
            symbolOrAbbr = "SR",
            unit = "V/μs",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Maximum rate of change of an amplifier's output voltage per unit time in response to a large step input.",
            formula = "f_full_power = SR / (2π · Vpk)",
            practicalNote = "Exceeding slew rate turns high-amplitude sine waves into triangle-shaped distortion.",
            relatedTerms = listOf("Operational Amplifier (Op-Amp)", "Bandwidth")
        ),
        DictionaryEntry(
            id = "snubber",
            term = "Snubber Circuit (RC / RCD)",
            symbolOrAbbr = "RC / RCD",
            unit = "Ω, nF",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Damping and clamping network placed across switching transistors, diodes, or relays to absorb parasitic inductive voltage spikes and ringing.",
            formula = "R_snub ≈ √(L_stray / C_par) | C_snub ≈ 2..3 × Coss",
            practicalNote = "Protects switches from exceeding Vds(max) during fast turn-off transients.",
            relatedTerms = listOf("Inductance", "Flyback Converter")
        ),
        DictionaryEntry(
            id = "svpwm",
            term = "Space Vector PWM",
            symbolOrAbbr = "SVPWM",
            unit = "+15.5% DC Bus Util.",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Three-phase modulation strategy synthesizing rotating voltage vectors from six active and two zero inverter switch states.",
            formula = "Max V_LL_rms = V_dc / √2 ≈ 0.707 · V_dc",
            practicalNote = "Increases maximum AC output voltage by 15.47% over sinusoidal PWM with lower THD.",
            relatedTerms = listOf("Pulse Width Modulation", "Variable Frequency Drive (VFD)")
        ),
        DictionaryEntry(
            id = "zvs_zcs",
            term = "ZVS / ZCS (Soft Switching)",
            symbolOrAbbr = "ZVS / ZCS",
            unit = "≈0 Switching Loss",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Resonant transition techniques forcing switch voltage (ZVS) or current (ZCS) to zero prior to gate transition so V×I overlap loss vanishes.",
            formula = "Eliminates ½·Coss·V²·f_sw capacitive turn-on loss",
            practicalNote = "Enables pushing power converters into multi-hundred-kHz compactness without thermal runaway.",
            relatedTerms = listOf("LLC Resonant Converter", "Dual Active Bridge Converter")
        ),

        // =====================================================================
        // DIGITAL & EMBEDDED
        // =====================================================================
        DictionaryEntry(
            id = "adc",
            term = "Analog-to-Digital Converter",
            symbolOrAbbr = "ADC",
            unit = "Bits (10–24), MSPS",
            category = DictionaryCategory.DIGITAL,
            definition = "Mixed-signal peripheral sampling and quantizing continuous analog voltages into discrete binary integers for MCU or DSP processing.",
            formula = "LSB Step = Vref / 2^N | SNR_ideal ≈ 6.02·N + 1.76 dB",
            practicalNote = "Use an anti-aliasing RC filter before ADC inputs to suppress frequencies above Nyquist (fs/2).",
            relatedTerms = listOf("Digital-to-Analog Converter", "Microcontroller (MCU)")
        ),
        DictionaryEntry(
            id = "cmos_logic",
            term = "CMOS Logic",
            symbolOrAbbr = "CMOS",
            unit = "1.8V / 3.3V / 5V",
            category = DictionaryCategory.DIGITAL,
            definition = "Complementary MOSFET digital circuit family pairing P-channel pull-up and N-channel pull-down networks so static DC current draw is virtually zero.",
            formula = "P_dynamic = C_load · Vdd² · f_clk",
            practicalNote = "Always terminate unused CMOS input pins; floating gates pick up noise and cause shoot-through heating.",
            relatedTerms = listOf("MOSFET", "Logic Gates")
        ),
        DictionaryEntry(
            id = "dac",
            term = "Digital-to-Analog Converter",
            symbolOrAbbr = "DAC",
            unit = "Bits, Vout",
            category = DictionaryCategory.DIGITAL,
            definition = "Mixed-signal circuit converting binary codes into proportional continuous analog voltages or currents via R-2R ladders or delta-sigma modulators.",
            formula = "Vout = Vref · (Code / 2^N)",
            practicalNote = "Used for programmable power supply references, audio synthesis, and waveform generation.",
            relatedTerms = listOf("Analog-to-Digital Converter", "Voltage Divider")
        ),
        DictionaryEntry(
            id = "flip_flop",
            term = "Flip-Flop (D / JK / SR)",
            symbolOrAbbr = "FF / DFF",
            unit = "1-Bit Memory",
            category = DictionaryCategory.DIGITAL,
            definition = "Edge-triggered bistable sequential logic element capturing and holding one binary bit synchronously on a rising or falling clock edge.",
            formula = "Q(next) = D on ↑CLK (D Flip-Flop)",
            practicalNote = "Observe setup time (tsu) and hold time (th) before/after clock edges to avoid metastability.",
            relatedTerms = listOf("Shift Register", "Logic Gates", "Clock Signal")
        ),
        DictionaryEntry(
            id = "i2c_bus",
            term = "I²C Serial Bus",
            symbolOrAbbr = "I2C (SDA/SCL)",
            unit = "100kHz / 400kHz",
            category = DictionaryCategory.DIGITAL,
            definition = "Two-wire open-drain synchronous multi-peripheral communication bus using addressed packets over shared SDA data and SCL clock lines.",
            formula = "Requires external pull-up resistors (2.2 kΩ–10 kΩ) to Vdd",
            practicalNote = "Widely used for BMS fuel gauges, EEPROMs, OLED displays, and temperature sensors.",
            relatedTerms = listOf("SPI Bus", "UART")
        ),
        DictionaryEntry(
            id = "logic_gates",
            term = "Digital Logic Gates",
            symbolOrAbbr = "AND/OR/XOR/NAND",
            unit = "Boolean 0 / 1",
            category = DictionaryCategory.DIGITAL,
            definition = "Fundamental Boolean combinational circuits implementing AND, OR, NOT, NAND, NOR, XOR, and XNOR truth tables; NAND and NOR are functionally complete.",
            formula = "Half Adder: Sum = A ⊕ B, Carry = A · B",
            practicalNote = "XOR gates act as modulo-2 adders and phase detectors in PLLs.",
            relatedTerms = listOf("CMOS Logic", "Flip-Flop (D / JK / SR)")
        ),
        DictionaryEntry(
            id = "mcu",
            term = "Microcontroller Unit",
            symbolOrAbbr = "MCU",
            unit = "MHz, Flash/RAM",
            category = DictionaryCategory.DIGITAL,
            definition = "Single-chip embedded computer integrating CPU core, Flash memory, SRAM, timers, ADCs, PWM generators, and serial interfaces.",
            formula = "Handles closed-loop MPPT, BMS telemetry, and inverter control",
            practicalNote = "Place 100 nF ceramic decoupling capacitors right across every VDD/GND pin pair.",
            relatedTerms = listOf("Analog-to-Digital Converter", "Watchdog Timer")
        ),
        DictionaryEntry(
            id = "schmitt_trigger",
            term = "Schmitt Trigger",
            symbolOrAbbr = "Hysteresis Buffer",
            unit = "V_T+ / V_T-",
            category = DictionaryCategory.DIGITAL,
            definition = "Comparator or logic buffer employing positive feedback to create two distinct switching thresholds, debouncing noisy analog or switch edges.",
            formula = "V_hysteresis = V_T+ - V_T-",
            practicalNote = "Prevents multiple false counts when reading slow RC ramps or mechanical pushbuttons.",
            relatedTerms = listOf("Operational Amplifier (Op-Amp)", "Logic Gates")
        ),
        DictionaryEntry(
            id = "spi_bus",
            term = "SPI Serial Bus",
            symbolOrAbbr = "SPI (MOSI/MISO/SCK/CS)",
            unit = "1–50 MHz",
            category = DictionaryCategory.DIGITAL,
            definition = "Full-duplex four-wire synchronous serial protocol supporting high-speed push-pull clock rates with per-device Chip Select (CS) lines.",
            formula = "CPOL / CPHA define clock polarity and sampling edge",
            practicalNote = "Preferred over I2C for high-rate ADC streaming, SD cards, and TFT displays.",
            relatedTerms = listOf("I²C Serial Bus", "UART")
        ),
        DictionaryEntry(
            id = "uart",
            term = "UART / RS-485 Serial",
            symbolOrAbbr = "UART / TX-RX",
            unit = "Baud (9600–115200+)",
            category = DictionaryCategory.DIGITAL,
            definition = "Asynchronous frame-based serial interface (Start, Data, Parity, Stop bits) transmitting data without a separate clock wire.",
            formula = "Convert to differential RS-485 for industrial Modbus (>1000 m)",
            practicalNote = "Solar inverters, BESS BMS racks, and smart energy meters communicate primarily via RS-485 Modbus RTU.",
            relatedTerms = listOf("I²C Serial Bus", "SPI Bus")
        ),
        DictionaryEntry(
            id = "watchdog_timer",
            term = "Watchdog Timer",
            symbolOrAbbr = "WDT",
            unit = "ms – s timeout",
            category = DictionaryCategory.DIGITAL,
            definition = "Independent hardware countdown timer that forces an automatic system reset if firmware hangs and fails to refresh ('kick') it in time.",
            formula = "Independent RC oscillator keeps running even if main crystal stalls",
            practicalNote = "Mandatory safety feature in safety-critical BMS, inverters, and industrial relays.",
            relatedTerms = listOf("Microcontroller (MCU)")
        ),

        // =====================================================================
        // MOTORS & MACHINES
        // =====================================================================
        DictionaryEntry(
            id = "back_emf",
            term = "Back Electromotive Force",
            symbolOrAbbr = "Eb / Back-EMF",
            unit = "V",
            category = DictionaryCategory.MACHINES,
            definition = "Opposing voltage generated inside a spinning motor armature that increases linearly with rotor speed and limits steady-state running current.",
            formula = "Eb = Ke · ω | I_arm = (V_supply - Eb) / R_arm",
            practicalNote = "At locked-rotor startup (ω = 0, Eb = 0), motor current peaks to V/R — requiring soft start or VFD.",
            relatedTerms = listOf("Lenz's Law", "BLDC Motor", "Induction Motor")
        ),
        DictionaryEntry(
            id = "bldc_motor",
            term = "Brushless DC Motor",
            symbolOrAbbr = "BLDC",
            unit = "KV (RPM/V), W",
            category = DictionaryCategory.MACHINES,
            definition = "Permanent-magnet synchronous electric motor electronically commutated by a 3-phase MOSFET inverter guided by Hall sensors or sensorless back-EMF.",
            formula = "No carbon brushes → zero commutator arcing & high efficiency",
            practicalNote = "Used in drones, EV traction, precision cooling fans, and solar water pumps.",
            relatedTerms = listOf("Hall Effect Sensor", "Back Electromotive Force", "Variable Frequency Drive (VFD)")
        ),
        DictionaryEntry(
            id = "induction_motor",
            term = "Three-Phase Induction Motor",
            symbolOrAbbr = "IM / SCIM",
            unit = "kW / HP, RPM",
            category = DictionaryCategory.MACHINES,
            definition = "Rugged AC motor whose rotating stator magnetic field induces rotor currents across an air gap, producing torque without brushes or slip rings.",
            formula = "N_sync = (120 · f) / P_poles | N_rotor = N_sync · (1 - s)",
            practicalNote = "4-pole 50 Hz synchronous speed is 1500 RPM; loaded shaft runs around 1440–1470 RPM.",
            relatedTerms = listOf("Slip", "Star-Delta Starter", "Variable Frequency Drive (VFD)")
        ),
        DictionaryEntry(
            id = "slip",
            term = "Motor Slip",
            symbolOrAbbr = "s",
            unit = "% (typically 2%–5%)",
            category = DictionaryCategory.MACHINES,
            definition = "Fractional lag between synchronous stator field speed and actual mechanical rotor shaft speed required to induce rotor torque currents.",
            formula = "s = (N_sync - N_rotor) / N_sync",
            practicalNote = "At zero slip, no rotor voltage is induced and electromagnetic torque drops to zero.",
            relatedTerms = listOf("Three-Phase Induction Motor", "Torque")
        ),
        DictionaryEntry(
            id = "star_delta_starter",
            term = "Star-Delta (Y-Δ) Starter",
            symbolOrAbbr = "Y / Δ",
            unit = "1/3 Starting Current",
            category = DictionaryCategory.MACHINES,
            definition = "Electromechanical motor starter applying Star connection during startup (reducing phase voltage by 1/√3 and line current to 1/3) before transitioning to Delta.",
            formula = "I_start_star = I_start_delta / 3 | T_start_star = T_start_delta / 3",
            practicalNote = "Motor must be rated for Delta operation at line voltage (e.g., 400 V Δ) with 6 terminal leads.",
            relatedTerms = listOf("Magnetic Contactor", "Three-Phase Induction Motor")
        ),
        DictionaryEntry(
            id = "stepper_motor",
            term = "Stepper Motor",
            symbolOrAbbr = "1.8° / step",
            unit = "Steps/rev, N·m",
            category = DictionaryCategory.MACHINES,
            definition = "Brushless synchronous motor dividing a full rotation into precise discrete angular steps (typically 200 steps/rev) for open-loop position control.",
            formula = "θ_step = 360° / Steps_per_rev (microstepping divides further)",
            practicalNote = "Driven by constant-current chopper H-bridges in CNC, 3D printers, and solar trackers.",
            relatedTerms = listOf("H-Bridge Inverter", "BLDC Motor")
        ),
        DictionaryEntry(
            id = "torque",
            term = "Mechanical Torque",
            symbolOrAbbr = "T / τ",
            unit = "N·m",
            category = DictionaryCategory.MACHINES,
            definition = "Rotational twisting force produced at a motor shaft, directly proportional to motor power divided by angular speed.",
            formula = "T(N·m) = P(W) / ω(rad/s) = (9550 · P_kW) / RPM",
            practicalNote = "VFDs maintain rated torque from low Hz up to base speed by holding constant Volts/Hz ratio.",
            relatedTerms = listOf("Variable Frequency Drive (VFD)", "Three-Phase Induction Motor")
        ),
        DictionaryEntry(
            id = "vfd",
            term = "Variable Frequency Drive",
            symbolOrAbbr = "VFD / ASD",
            unit = "Hz (0–400Hz), kW",
            category = DictionaryCategory.MACHINES,
            definition = "Power electronic motor controller rectifying AC mains to DC and synthesizing variable-frequency, variable-voltage AC to control AC motor speed and torque.",
            formula = "N ≈ 120·f / P (keep V/f constant below base frequency)",
            practicalNote = "Affinity laws: reducing centrifugal pump/fan speed by 20% cuts power draw nearly in half (~51%).",
            relatedTerms = listOf("Space Vector PWM", "IGBT", "Three-Phase Induction Motor")
        ),

        // =====================================================================
        // MEASUREMENT & SIGNALS
        // =====================================================================
        DictionaryEntry(
            id = "bandwidth",
            term = "Bandwidth (-3 dB)",
            symbolOrAbbr = "BW",
            unit = "Hz / MHz",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Frequency span over which an amplifier, filter, or oscilloscope maintains gain within -3 dB (70.7% amplitude) of its passband reference.",
            formula = "t_rise ≈ 0.35 / BW (single-pole system)",
            practicalNote = "Choose oscilloscope bandwidth ≥ 5× the fastest clock frequency or edge rate being inspected.",
            relatedTerms = listOf("Oscilloscope", "Bode Plot", "Low-Pass Filter")
        ),
        DictionaryEntry(
            id = "decibel",
            term = "Decibel (dB / dBV / dBm)",
            symbolOrAbbr = "dB / dBm",
            unit = "Logarithmic ratio",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Logarithmic scale compressing wide power or voltage ratios: +3 dB doubles power, +20 dB multiplies voltage 10x; dBm references 1 mW.",
            formula = "dB_V = 20·log10(V2/V1) | dBm = 10·log10(P_mW / 1mW)",
            practicalNote = "0 dBm into 50 Ω equals 0.2236 Vrms; Bode plots express transfer gains in dB.",
            relatedTerms = listOf("Bode Plot", "Signal-to-Noise Ratio (SNR)")
        ),
        DictionaryEntry(
            id = "dmm",
            term = "Digital Multimeter (True-RMS)",
            symbolOrAbbr = "DMM",
            unit = "CAT II/III/IV",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Portable diagnostic instrument measuring AC/DC voltage, current, resistance, continuity, capacitance, and diode forward drops.",
            formula = "Check CAT III 600V / CAT IV 600V safety rating before panel work",
            practicalNote = "Never connect a DMM in Ammeter/Current mode directly across a voltage source—use series insertion.",
            relatedTerms = listOf("Root Mean Square (RMS)", "Voltage", "Ampere")
        ),
        DictionaryEntry(
            id = "fft",
            term = "Fast Fourier Transform",
            symbolOrAbbr = "FFT",
            unit = "Magnitude vs Hz",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Efficient algorithm decomposing any time-domain waveform into its constituent frequency sinusoids, magnitudes, and harmonic spectrum.",
            formula = "Frequency bin Δf = f_sample / N_fft",
            practicalNote = "Used in Perfect Simulator Scope & FFT to measure fundamental frequency and THD%.",
            relatedTerms = listOf("Total Harmonic Distortion", "Oscilloscope")
        ),
        DictionaryEntry(
            id = "oscilloscope",
            term = "Oscilloscope",
            symbolOrAbbr = "DSO / MSO",
            unit = "GS/s, MHz, V/div",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Time-domain waveform analyzer plotting real-time node voltages versus time to visualize switching edges, ripple, phase lag, and transient glitches.",
            formula = "Set probe attenuation (1X / 10X) to match compensation trimmer",
            practicalNote = "Probe ground clip connects directly to circuit earth; use differential probes or isolation TX for mains hot nodes.",
            relatedTerms = listOf("Bandwidth (-3 dB)", "Fast Fourier Transform", "Isolation Transformer")
        ),
        DictionaryEntry(
            id = "snr",
            term = "Signal-to-Noise Ratio",
            symbolOrAbbr = "SNR",
            unit = "dB",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Ratio of desired signal power to background thermal, quantization, and electromagnetic noise floor power.",
            formula = "SNR(dB) = 10·log10(P_signal / P_noise) = 20·log10(V_signal / V_noise)",
            practicalNote = "Twisted-pair differential routing and clean star grounding significantly lift measurement SNR.",
            relatedTerms = listOf("Decibel (dB / dBm)", "Analog-to-Digital Converter")
        ),
        DictionaryEntry(
            id = "wheatstone_bridge",
            term = "Wheatstone Bridge",
            symbolOrAbbr = "R1·R4 = R2·R3",
            unit = "mV / Ω",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Precision four-resistor diamond bridge measuring small unknown resistance changes from load cells, strain gauges, and RTDs via null differential voltage.",
            formula = "Balanced when V_bridge = 0 → Rx = R3 · (R2 / R1)",
            practicalNote = "Eliminates common-mode excitation drift when paired with an instrumentation amplifier.",
            relatedTerms = listOf("Common-Mode Rejection Ratio", "Voltage Divider")
        ),
        DictionaryEntry(
            id = "electric_field",
            term = "Electric Field",
            symbolOrAbbr = "E",
            unit = "V/m or N/C",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Vector force field surrounding electric charges that exerts force on other charges and defines the spatial gradient of electric potential.",
            formula = "E = -∇V = V / d (uniform field between parallel plates)",
            practicalNote = "Exceeding air dielectric breakdown (~3 kV/mm) initiates corona discharge or arc flash.",
            relatedTerms = listOf("Capacitance", "Coulomb", "Voltage")
        ),
        DictionaryEntry(
            id = "magnetic_flux",
            term = "Magnetic Flux & Density",
            symbolOrAbbr = "Φ / B",
            unit = "Wb (Weber) / T (Tesla)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Total magnetic field passing through a given surface area (Φ in Webers), while flux density B measures Webers per square meter (Tesla).",
            formula = "Φ = B · A · cos(θ) | 1 T = 1 Wb/m² = 10,000 Gauss",
            practicalNote = "Silicon steel transformer cores typically operate around 1.4–1.7 Tesla peak flux density.",
            relatedTerms = listOf("Faraday's Law of Induction", "Inductance", "Transformer")
        ),
        DictionaryEntry(
            id = "susceptance_admittance",
            term = "Admittance & Susceptance",
            symbolOrAbbr = "Y = G + jB",
            unit = "S (Siemens)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Admittance Y is the reciprocal of AC impedance (how easily AC flows), composed of real Conductance G and imaginary Susceptance B.",
            formula = "Y = 1 / Z = G + jB",
            practicalNote = "Simplifies parallel AC branch calculations because parallel admittances add directly.",
            relatedTerms = listOf("Impedance", "Conductance")
        ),
        DictionaryEntry(
            id = "diac",
            term = "DIAC",
            symbolOrAbbr = "DIAC (DB3)",
            unit = "Vbo (~32V)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Bidirectional two-terminal trigger diode remaining non-conductive until applied AC voltage exceeds breakover threshold Vbo in either polarity.",
            formula = "Conducts symmetrically when |V| ≥ Vbo (~28–36 V)",
            practicalNote = "Commonly triggers TRIAC gates reliably in AC phase-angle lamp dimmers and speed controls.",
            relatedTerms = listOf("TRIAC", "Silicon Controlled Rectifier (Thyristor)")
        ),
        DictionaryEntry(
            id = "ldr_photoresistor",
            term = "Photoresistor (LDR)",
            symbolOrAbbr = "LDR / CdS",
            unit = "kΩ (light) – MΩ (dark)",
            category = DictionaryCategory.COMPONENTS,
            definition = "Light-Dependent Resistor whose semiconductor bulk resistance drops dramatically as incident visible light intensity increases.",
            formula = "Pair with fixed resistor in a voltage divider for dawn/dusk switching",
            practicalNote = "Responds slower than photodiodes (~10–50 ms), making it ideal for automatic streetlighting.",
            relatedTerms = listOf("Voltage Divider", "Light-Emitting Diode")
        ),
        DictionaryEntry(
            id = "neutral_pe",
            term = "Neutral & Protective Earth",
            symbolOrAbbr = "N / PE",
            unit = "0 V ref",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Neutral (N) provides the normal current return path from single-phase loads to transformer star point, while Protective Earth (PE) carries fault current safely to ground.",
            formula = "Bond N-PE once only at main service incomer/source (TN-S)",
            practicalNote = "Never swap N and PE or fuse the PE conductor; open neutral on 3-phase systems causes severe overvoltage.",
            relatedTerms = listOf("Earthing / Grounding System (TN-S, TT, IT)", "Three-Phase Power")
        ),
        DictionaryEntry(
            id = "comparator",
            term = "Voltage Comparator",
            symbolOrAbbr = "COMP (LM393)",
            unit = "Open-Collector / Push-Pull",
            category = DictionaryCategory.ELECTRONICS,
            definition = "High-speed analog IC comparing two input voltages and driving its digital output HIGH or LOW cleanly based on which input is greater.",
            formula = "V+ > V- → Output HIGH | V+ < V- → Output LOW",
            practicalNote = "Always add small positive hysteresis feedback to avoid output chatter near threshold.",
            relatedTerms = listOf("Schmitt Trigger", "Operational Amplifier (Op-Amp)")
        ),
        DictionaryEntry(
            id = "rectifier",
            term = "Rectifier (Half / Full / Controlled)",
            symbolOrAbbr = "AC → DC",
            unit = "Vdc, Ripple",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Power conversion stage converting alternating AC waveforms into unidirectional DC using diodes, SCRs, or active synchronous MOSFET bridges.",
            formula = "3Φ 6-Pulse Bridge: Vdc_avg = (3·√2 / π) · V_LL ≈ 1.35 · V_LL",
            practicalNote = "3-phase 6-pulse rectifiers produce 300 Hz ripple (at 50 Hz mains), needing far less capacitance than 1Φ.",
            relatedTerms = listOf("Bridge Rectifier", "Active Power Factor Correction")
        ),
        DictionaryEntry(
            id = "gbw",
            term = "Gain Bandwidth Product",
            symbolOrAbbr = "GBW / fT",
            unit = "MHz",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Constant product of closed-loop voltage gain and -3 dB bandwidth for a dominant-pole compensated op-amp.",
            formula = "Closed-Loop Bandwidth = GBW / |Closed-Loop Gain|",
            practicalNote = "Configuring a 10 MHz GBW op-amp for gain = 100 limits flat bandwidth to 100 kHz.",
            relatedTerms = listOf("Operational Amplifier (Op-Amp)", "Bandwidth (-3 dB)")
        ),
        DictionaryEntry(
            id = "fpga",
            term = "Field-Programmable Gate Array",
            symbolOrAbbr = "FPGA",
            unit = "LUTs, Flip-Flops",
            category = DictionaryCategory.DIGITAL,
            definition = "Reconfigurable integrated circuit of programmable logic blocks and routing matrices executing true parallel digital hardware architectures.",
            formula = "Configured via Hardware Description Languages (VHDL / Verilog)",
            practicalNote = "Used in nanosecond-latency digital oscilloscopes, SDR, and multi-level converter PWM controllers.",
            relatedTerms = listOf("Digital Logic Gates", "Flip-Flop (D / JK / SR)")
        ),
        DictionaryEntry(
            id = "multiplexer",
            term = "Multiplexer",
            symbolOrAbbr = "MUX (2:1 / 8:1)",
            unit = "Select bits N → 2^N inputs",
            category = DictionaryCategory.DIGITAL,
            definition = "Combinational data selector routing one of multiple digital or analog input channels onto a single shared output line based on binary select inputs.",
            formula = "Y = S'·I0 + S·I1 (2-to-1 MUX)",
            practicalNote = "Analog multiplexers allow one ADC channel to scan 8 or 16 battery cell/thermistor voltages.",
            relatedTerms = listOf("Analog-to-Digital Converter", "Digital Logic Gates")
        ),
        DictionaryEntry(
            id = "shift_register",
            term = "Shift Register",
            symbolOrAbbr = "SIPO / PISO",
            unit = "8 / 16-bit Chain",
            category = DictionaryCategory.DIGITAL,
            definition = "Cascaded chain of flip-flops shifting stored bits serially by one stage on each clock pulse for serial-to-parallel or parallel-to-serial conversion.",
            formula = "Example: 74HC595 expands 3 MCU pins into 8+ daisy-chained outputs",
            practicalNote = "Simplifies LED matrix, 7-segment display, and relay driver pin expansion.",
            relatedTerms = listOf("Flip-Flop (D / JK / SR)", "SPI Serial Bus")
        ),
        DictionaryEntry(
            id = "alternator_gen",
            term = "Alternator / Synchronous Generator",
            symbolOrAbbr = "GEN / DG",
            unit = "kVA, 400V / 11kV",
            category = DictionaryCategory.MACHINES,
            definition = "Rotating electromechanical machine converting mechanical prime-mover torque (diesel, gas, hydro, turbine) into regulated 3-phase AC electricity.",
            formula = "f = (P · N) / 120 | AVR regulates excitation for constant V",
            practicalNote = "Standby diesel generators commonly carry 0.8 PF rating (e.g., 100 kVA = 80 kW continuous).",
            relatedTerms = listOf("Automatic Transfer Switch", "Three-Phase Power", "Apparent Power")
        ),
        DictionaryEntry(
            id = "rotor_stator",
            term = "Rotor & Stator",
            symbolOrAbbr = "Stator / Rotor",
            unit = "Air-Gap Flux",
            category = DictionaryCategory.MACHINES,
            definition = "Stator is the stationary outer laminated magnetic core and winding frame; Rotor is the rotating inner shaft assembly carrying induced bars or magnets.",
            formula = "Electromagnetic torque results from stator-rotor field interaction",
            practicalNote = "Stator windings connect directly to the terminal box and VFD/starter power cables.",
            relatedTerms = listOf("Three-Phase Induction Motor", "BLDC Motor")
        ),
        DictionaryEntry(
            id = "servo_motor",
            term = "Servo Motor",
            symbolOrAbbr = "Servo + Encoder",
            unit = "N·m, RPM, Closed-Loop",
            category = DictionaryCategory.MACHINES,
            definition = "Precision rotary/linear actuator integrating a permanent-magnet motor, high-resolution position/velocity encoder, and PID servo drive amplifier.",
            formula = "Closed-loop PID tracks torque, velocity, and shaft angle simultaneously",
            practicalNote = "Delivers high dynamic acceleration and zero steady-state position error in robotics and CNC.",
            relatedTerms = listOf("BLDC Motor", "Stepper Motor", "Mechanical Torque")
        ),
        // =====================================================================
        // EXPANDED POWER DISTRIBUTION & LIGHTING ENGINEERING TERMS
        // =====================================================================
        DictionaryEntry(
            id = "busbar_ampacity",
            term = "Busbar Ampacity (DIN 43671)",
            symbolOrAbbr = "I_bus / Cu-Al",
            unit = "A / mm²",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Continuous RMS current rating of solid rectangular copper or aluminum busbars for a defined ambient-to-conductor temperature rise inside open or enclosed switchboards.",
            formula = "I_rated ∝ k_mat · W^0.72 · t^0.42 · k_bars · (ΔT / 35)^0.54",
            practicalNote = "Multi-bar phases suffer proximity and skin shading (2 bars ≈ 1.72× single-bar capacity, not 2.0×).",
            relatedTerms = listOf("Busbar Trunking System (BBT)", "Current Density", "Cable Tray Fill Factor")
        ),
        DictionaryEntry(
            id = "cable_tray_fill",
            term = "Cable Tray Fill Factor",
            symbolOrAbbr = "Fill % (NEC 392)",
            unit = "%",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Percentage of usable cable tray cross-sectional area occupied by bundled power and control cables, capped at 40%–50% to preserve heat dissipation and installation clearance.",
            formula = "Fill% = [N · π · (OD / 2)² / (W_tray · H_tray)] × 100%",
            practicalNote = "Power cables spaced one cable diameter apart retain near free-air ampacity without heavy grouping derating.",
            relatedTerms = listOf("Thermal Grouping Derating", "Busbar Ampacity (DIN 43671)")
        ),
        DictionaryEntry(
            id = "grouping_derating",
            term = "Thermal Grouping Derating",
            symbolOrAbbr = "Kg / Kt (IEC 60364)",
            unit = "Multiplier (0.35–1.0)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Combined ampacity reduction factors accounting for mutual heating between adjacent loaded circuits (Kg), elevated ambient air/soil temperature (Kt), and installation method.",
            formula = "I_derated = I_nominal · Kt · Kg · K_method · K_soil",
            practicalNote = "Six touching circuits in a 40°C plant tray typically derate an XLPE cable to roughly 50% of its 30°C free-air rating.",
            relatedTerms = listOf("Cable Tray Fill Factor", "Voltage Drop")
        ),
        DictionaryEntry(
            id = "step_touch_potential",
            term = "Step & Touch Potential",
            symbolOrAbbr = "E_step / E_touch",
            unit = "V (IEEE 80)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Voltage differences developed during an earth fault across 1 m foot spacing (Step) or between a grounded structure and a person's feet 1 m away (Touch).",
            formula = "E_touch,50 = (1000 + 1.5·Cs·ρs) · 0.116 / √t_f",
            practicalNote = "Adding a high-resistivity crushed-rock surface layer (ρs ≈ 2500–3000 Ω·m) safely raises tolerable touch and step limits.",
            relatedTerms = listOf("Earthing / Grounding System (TN-S, TT, IT)", "Short-Circuit Current (Isc)")
        ),
        DictionaryEntry(
            id = "detuned_reactor",
            term = "Detuned Filter Reactor",
            symbolOrAbbr = "p = 7% / 14%",
            unit = "mH, f_r (Hz)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Iron-core series inductor paired with APFC capacitor steps to shift series resonance below the 5th harmonic (189 Hz for 7% @ 50 Hz, or 134 Hz for 14%).",
            formula = "f_r = f_grid / √p | V_cap = V_grid / (1 - p)",
            practicalNote = "Detuned capacitors require a higher voltage rating (e.g., 440V/480V cans on 400V mains) due to reactor voltage boost.",
            relatedTerms = listOf("APFC Capacitor Bank", "Total Harmonic Distortion")
        ),
        DictionaryEntry(
            id = "bus_coupler",
            term = "Bus Coupler / Tie Breaker",
            symbolOrAbbr = "BC / 2-out-of-3",
            unit = "ACB / VCB",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Interlocked circuit breaker connecting two main switchboard busbar sections to allow split transformer operation normally or single-source backup during maintenance.",
            formula = "Interlock logic: Allow ≤ 2 of {Incomer A, Incomer B, Bus Coupler} closed",
            practicalNote = "Reduces fault level on each half-bus when open and enables rapid restoration on utility feeder loss.",
            relatedTerms = listOf("Automatic Transfer Switch", "Air Circuit Breaker")
        ),
        DictionaryEntry(
            id = "luminous_flux",
            term = "Luminous Flux (Lumen)",
            symbolOrAbbr = "Φ_v",
            unit = "lm (Lumens)",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Total perceived visible light power emitted by a lamp or luminaire in all directions, weighted by the human photopic eye sensitivity curve V(λ).",
            formula = "Φ_v = P_elec(W) · Efficacy(lm/W)",
            practicalNote = "Always size lighting layouts by total lumens rather than wattage alone when replacing fluorescent/metal-halide with LED.",
            relatedTerms = listOf("Illuminance (Lux)", "Luminous Efficacy", "Lumen Method & Utilization Factor")
        ),
        DictionaryEntry(
            id = "illuminance_lux",
            term = "Illuminance (Lux)",
            symbolOrAbbr = "E_v",
            unit = "lx (lm/m²)",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Luminous flux incident per square meter of work-plane surface area, governing visual comfort and workplace task visibility.",
            formula = "E = Φ_received / Area | Point source: E = (I · cos θ) / d²",
            practicalNote = "Typical targets: 100 lx corridors, 300–500 lx offices & control rooms, 750+ lx electronics assembly benches.",
            relatedTerms = listOf("Luminous Flux (Lumen)", "Lumen Method & Utilization Factor")
        ),
        DictionaryEntry(
            id = "luminous_efficacy",
            term = "Luminous Efficacy",
            symbolOrAbbr = "η_v / LPW",
            unit = "lm/W",
            category = DictionaryCategory.COMPONENTS,
            definition = "Ratio of emitted luminous flux in lumens to total electrical input power in watts consumed by the lamp and driver.",
            formula = "Efficacy = Φ_v (lm) / P_in (W)",
            practicalNote = "Commercial LED luminaires achieve 120–170 lm/W compared to 15 lm/W incandescent and 70–90 lm/W fluorescent.",
            relatedTerms = listOf("Luminous Flux (Lumen)", "LED Constant-Current Driver")
        ),
        DictionaryEntry(
            id = "cri_lighting",
            term = "Color Rendering Index",
            symbolOrAbbr = "CRI / Ra",
            unit = "0–100 scale",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Quantitative measure of how accurately a light source reveals true object colors compared with an ideal blackbody or daylight reference.",
            formula = "Ra = average score across R1–R8 pastel test swatches (R9 covers deep red)",
            practicalNote = "Specify CRI ≥ 80 for offices/factories and CRI ≥ 90 for inspection benches, retail, and clinical labs.",
            relatedTerms = listOf("Correlated Color Temperature (CCT)", "Light-Emitting Diode")
        ),
        DictionaryEntry(
            id = "cct_kelvin",
            term = "Correlated Color Temperature",
            symbolOrAbbr = "CCT",
            unit = "K (Kelvin)",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Temperature of an ideal Planckian blackbody radiator whose perceived light hue (warm amber to cool daylight) most closely matches the lamp.",
            formula = "Warm 2700–3000K | Neutral 4000K | Cool Daylight 5000–6500K",
            practicalNote = "4000 K neutral white is standard for labs and industrial bays; 5000–6500 K suits outdoor floodlighting.",
            relatedTerms = listOf("Color Rendering Index", "Luminous Efficacy")
        ),
        DictionaryEntry(
            id = "led_driver_cc",
            term = "LED Constant-Current Driver",
            symbolOrAbbr = "CC Driver",
            unit = "mA / V_compliance",
            category = DictionaryCategory.ELECTRONICS,
            definition = "Switched-mode or linear power supply regulating steady DC output current (e.g., 350 mA, 700 mA, 1050 mA) across series LED strings regardless of Vf temperature drift.",
            formula = "P_driver = I_out · ΣVf / η | Check V_min ≤ ΣVf ≤ V_max",
            practicalNote = "High-bay and architectural drivers include 0–10 V or DALI dimming and >0.95 active PFC.",
            relatedTerms = listOf("Light-Emitting Diode", "Luminous Efficacy", "Active Power Factor Correction")
        ),
        DictionaryEntry(
            id = "lumen_method_uf",
            term = "Lumen Method & Utilization Factor",
            symbolOrAbbr = "UF / MF",
            unit = "N luminaires",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Indoor lighting design equation determining luminaire quantity from target illuminance, room geometry (Room Index), wall reflectance (UF), and lamp depreciation (MF).",
            formula = "N = (E_target · Area) / (Φ_luminaire · UF · MF)",
            practicalNote = "Typical Maintenance Factor (MF) is 0.80 in clean offices and 0.65–0.70 in dusty industrial halls.",
            relatedTerms = listOf("Illuminance (Lux)", "Luminous Flux (Lumen)", "Unified Glare Rating (UGR)")
        ),
        DictionaryEntry(
            id = "ugr_glare",
            term = "Unified Glare Rating",
            symbolOrAbbr = "UGR",
            unit = "10–30 index",
            category = DictionaryCategory.INSTRUMENTS,
            definition = "Standardized psychological discomfort glare metric evaluating luminaire luminance against room background brightness along the observer's line of sight.",
            formula = "UGR = 8 · log10[(0.25 / Lb) · Σ(L² · ω / p²)]",
            practicalNote = "EN 12464 limits offices and CAD drafting rooms to UGR ≤ 19 using micro-prismatic diffusers or deep louvers.",
            relatedTerms = listOf("Illuminance (Lux)", "Lumen Method & Utilization Factor")
        ),
        DictionaryEntry(
            id = "phase_unbalance",
            term = "Three-Phase Load Unbalance",
            symbolOrAbbr = "% Unbalance (NEMA/IEC)",
            unit = "%",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Deviation of individual R, Y, and B phase currents or kW loads from the 3-phase mean, causing neutral current, transformer derating, and negative-sequence rotor heating.",
            formula = "Unbalance % = (max |I_ph - I_avg| / I_avg) × 100%",
            practicalNote = "Keep commercial sub-main phase unbalance below 10%–15% by redistributing single-phase branch breakers across R, Y, and B.",
            relatedTerms = listOf("Neutral Current", "Three-Phase Power", "Zero-Sequence Current")
        ),
        DictionaryEntry(
            id = "neutral_current",
            term = "Neutral Current (Phasor Sum)",
            symbolOrAbbr = "I_N",
            unit = "A (RMS)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Vector sum of the three 120°-displaced phase currents returning through the star-point neutral conductor, zero only when linear R, Y, B loads are identical.",
            formula = "I_N = |I_R∠0° + I_Y∠-120° + I_B∠+120°| (plus additive triplens)",
            practicalNote = "Purely balanced linear 3-phase loads yield I_N = 0 A, whereas non-linear SMPS/LED loads can push I_N above phase current.",
            relatedTerms = listOf("Three-Phase Load Unbalance", "Triplen Harmonics (3rd, 9th)")
        ),
        DictionaryEntry(
            id = "triplen_harmonics",
            term = "Triplen Harmonics (3rd, 9th, 15th)",
            symbolOrAbbr = "h = 3n / Zero-Seq",
            unit = "% I_1",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Odd multiples of the 3rd harmonic whose 120° phase shifts multiply by 3 to 0° mod 360°, causing all three phases' triplen currents to add arithmetically in the neutral.",
            formula = "I_N,triplen = I_R3 + I_Y3 + I_B3 ≈ 3 × I_phase,3rd",
            practicalNote = "LED drivers, PC SMPS, and 1-phase VFDs generate high 3rd harmonic currents requiring oversized (200%) neutral conductors.",
            relatedTerms = listOf("Neutral Current (Phasor Sum)", "Zero-Sequence Current", "Total Harmonic Distortion")
        ),
        DictionaryEntry(
            id = "zero_sequence_current",
            term = "Zero-Sequence Current",
            symbolOrAbbr = "I_0 = I_N / 3",
            unit = "A",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Symmetrical component representing equal-magnitude, co-phasal currents flowing identically in all three phases and returning via neutral or earth.",
            formula = "I_0 = (I_R + I_Y + I_B) / 3 = I_N / 3",
            practicalNote = "Used by 51N/64N earth-fault relays and Delta-Wye transformers to isolate triplen harmonics inside Delta windings.",
            relatedTerms = listOf("Triplen Harmonics (3rd, 9th)", "Neutral Current (Phasor Sum)")
        ),
        DictionaryEntry(
            id = "breaker_selectivity",
            term = "Breaker Selectivity / Discrimination",
            symbolOrAbbr = "IEC 60947-2",
            unit = "kA Limit (Is)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Coordinated tripping hierarchy ensuring that during a downstream fault only the nearest protective device opens, leaving upstream main breakers and healthy feeders energized.",
            formula = "Maintain Δt ≥ 100–200 ms margin and I_inst(up) > I_fault(down) for full selectivity",
            practicalNote = "Thermal-magnetic MCCB/MCB coordination hits a magnetic pickup overlap limit unless upstream ACB uses short-time delay (lsd).",
            relatedTerms = listOf("Time-Current Curve (TCC)", "Short-Circuit Current (Isc)")
        ),
        DictionaryEntry(
            id = "tcc_curve",
            term = "Time-Current Curve (TCC)",
            symbolOrAbbr = "t vs I / I_n",
            unit = "Log-Log (s vs A)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Log-log plot of protective device operating time versus fault current showing thermal overload (I²t), short-time delay (Isd), and instantaneous magnetic trip regions.",
            formula = "Thermal region: t ∝ k / ((I / I_n)² - 1) | Magnetic trip: I ≥ k_mag · I_n",
            practicalNote = "Overlaying upstream and downstream TCC curves immediately reveals crossing or insufficient time-margin bands.",
            relatedTerms = listOf("Breaker Selectivity / Discrimination", "Overcurrent Relay (ANSI 50/51)")
        ),
        DictionaryEntry(
            id = "perturb_and_observe",
            term = "Perturb & Observe (P&O)",
            symbolOrAbbr = "P&O MPPT",
            unit = "ΔV / ΔP Step",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Iterative MPPT algorithm that perturbs the PV operating voltage by a small step ΔV and observes the resulting change in power ΔP to climb toward the peak power point.",
            formula = "If ΔP / ΔV > 0: increase V | If ΔP / ΔV < 0: decrease V",
            practicalNote = "Large step sizes speed up transient response but increase steady-state power oscillation around MPP; P&O can also confuse rapid cloud ramps for step changes.",
            relatedTerms = listOf("Incremental Conductance", "Maximum Power Point Tracking (MPPT)")
        ),
        DictionaryEntry(
            id = "incremental_conductance",
            term = "Incremental Conductance",
            symbolOrAbbr = "IncCond",
            unit = "dI / dV (S)",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Gradient-based MPPT algorithm comparing instantaneous PV array conductance (I/V) against incremental conductance (dI/dV) to pinpoint MPP with lower oscillation than P&O.",
            formula = "At MPP: dP/dV = 0 ⇒ dI/dV = -I/V",
            practicalNote = "Provides cleaner steady-state settling and better tracking during fast irradiance transitions when paired with a calibrated deadband.",
            relatedTerms = listOf("Perturb & Observe (P&O)", "Global MPPT (GMPPT)")
        ),
        DictionaryEntry(
            id = "global_mppt",
            term = "Global MPPT (GMPPT)",
            symbolOrAbbr = "GMPPT",
            unit = "Multi-Peak Scan",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Enhanced tracking method that periodically sweeps the full P-V curve under partial shading to escape local power maxima (LMPP) and lock onto the true global peak (GMPP).",
            formula = "P_GMPP = max_V { V · I(V) } across full inverter MPPT window",
            practicalNote = "Essential on rooftops with chimneys, dormers, or nearby trees where bypass diodes create stepped I-V curves and multiple P-V peaks.",
            relatedTerms = listOf("Bypass Diode", "Perturb & Observe (P&O)")
        ),
        DictionaryEntry(
            id = "fill_factor_pv",
            term = "Fill Factor (PV)",
            symbolOrAbbr = "FF",
            unit = "Ratio (0–1)",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Dimensionless indicator of PV cell/module quality measuring how closely the maximum power rectangle approaches the theoretical product of Voc and Isc.",
            formula = "FF = (Vmp · Imp) / (Voc · Isc) = Pmax / (Voc · Isc)",
            practicalNote = "Modern monocrystalline PERC/TOPCon panels typically achieve FF = 0.78–0.84 at STC; falling FF signals elevated series resistance or cell degradation.",
            relatedTerms = listOf("Open-Circuit Voltage (Solar PV)", "Maximum Power Point Tracking (MPPT)")
        ),
        DictionaryEntry(
            id = "dc_ac_ratio",
            term = "DC/AC Ratio (Oversizing / ILR)",
            symbolOrAbbr = "ILR",
            unit = "kWp / kWac",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Ratio of installed DC PV array nameplate power (kWp) to inverter rated AC output power (kWac), used to boost morning, evening, and cloudy-day inverter utilization.",
            formula = "ILR = P_DC(STC) / P_AC(rated)",
            practicalNote = "Typical commercial designs use 1.15–1.35 to optimize annual LCOE while keeping peak-noon clipping losses around 1–3%.",
            relatedTerms = listOf("Inverter Clipping Loss", "Maximum Power Point Tracking (MPPT)")
        ),
        DictionaryEntry(
            id = "clipping_loss_pv",
            term = "Inverter Clipping Loss",
            symbolOrAbbr = "P_clip",
            unit = "% or kWh/yr",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Energy curtailed when available DC array power exceeds the inverter's maximum AC rating, causing the MPPT to intentionally shift right toward Voc to cap input power.",
            formula = "E_clip = ∫ max(0, P_dc_avail(t) - P_ac_max) dt",
            practicalNote = "Modest clipping on clear spring/cool middays is often economically preferable to oversizing an inverter that runs lightly loaded most hours.",
            relatedTerms = listOf("DC/AC Ratio (Oversizing / ILR)", "Grid-Tied Inverter")
        ),
        DictionaryEntry(
            id = "temp_coeff_voc",
            term = "Voc Temperature Coefficient",
            symbolOrAbbr = "β_Voc",
            unit = "%/°C",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Rate at which a solar module's open-circuit voltage shifts per degree Celsius away from STC (25 °C); always negative for crystalline silicon PV.",
            formula = "Voc(Tmin) = Voc_STC · [1 + β_Voc · (Tmin - 25)]",
            practicalNote = "Cold-morning Voc is the single most critical safety check when sizing series string length Ns against an inverter's absolute maximum DC voltage.",
            relatedTerms = listOf("Open-Circuit Voltage (Solar PV)", "Global MPPT (GMPPT)")
        ),
        DictionaryEntry(
            id = "bypass_diode_pv",
            term = "Bypass Diode (PV Module)",
            symbolOrAbbr = "D_bp",
            unit = "Schottky Diode",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Low-drop Schottky diode wired across sub-strings inside a solar module to route full string current around shaded or cracked cells and prevent hotspot overheating.",
            formula = "Conduction drop ≈ 0.45–0.70 V per active sub-string",
            practicalNote = "Bypass activation prevents catastrophic thermal damage but splits the string P-V curve into multiple peaks that require GMPPT scanning.",
            relatedTerms = listOf("Global MPPT (GMPPT)", "Fill Factor (PV)")
        ),
        DictionaryEntry(
            id = "evse_mode",
            term = "EVSE Charging Modes (1–4)",
            symbolOrAbbr = "IEC 61851",
            unit = "AC / DC Levels",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "International charging mode classification: Mode 2 uses portable in-cable protection, Mode 3 is dedicated wallbox AC Type 2 with control pilot, and Mode 4 is off-board DC fast charging (CCS2/CHAdeMO).",
            formula = "P_AC(3φ) = √3 · V_LL · I · PF | P_DC = V_bat · I_dc",
            practicalNote = "Commercial and residential installations should use Mode 3 (dedicated circuit + 125% continuous rating) or Mode 4 for fast public hubs.",
            relatedTerms = listOf("Type B RCD", "Dynamic Load Management (EV)")
        ),
        DictionaryEntry(
            id = "rcd_type_b",
            term = "Type B RCD (EV / VFD)",
            symbolOrAbbr = "IEC 62423",
            unit = "30 mA IΔn",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Residual current device sensitive to sinusoidal AC, pulsating DC, and smooth DC fault currents above 6 mA, preventing magnetic blinding of upstream protection.",
            formula = "Trips for IΔn ≥ 30 mA AC / smooth DC",
            practicalNote = "Required by IEC 61851 on EV chargers lacking built-in 6 mA RDC-DD protection, as well as 3-phase VFDs and transformerless inverters.",
            relatedTerms = listOf("EVSE Charging Modes (1–4)", "Breaker Selectivity / Discrimination")
        ),
        DictionaryEntry(
            id = "dlm_ev",
            term = "Dynamic Load Management (EV)",
            symbolOrAbbr = "DLM",
            unit = "kW / A Limit",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Smart site controller that continuously meters building base load, solar PV surplus, and BESS discharge to throttle EV charging bays without overloading the main transformer.",
            formula = "P_EV_avail = P_site_limit - P_base + P_PV + P_BESS",
            practicalNote = "Supports Equal Share or Priority FIFO strategies and adheres to the IEC 61851 6 A minimum current floor per active session.",
            relatedTerms = listOf("EVSE Charging Modes (1–4)", "Maximum Power Point Tracking (MPPT)")
        ),
        DictionaryEntry(
            id = "tdh_pump",
            term = "Total Dynamic Head (TDH)",
            symbolOrAbbr = "TDH",
            unit = "m (meters)",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Total equivalent vertical lift a pump must overcome, summing static well depth, pumping drawdown, delivery tank height, pipe friction loss, and fitting losses.",
            formula = "TDH = H_stat + hf + h_fittings | P_hyd = ρ·g·Q·TDH / 1000",
            practicalNote = "Using oversized HDPE pipe dramatically cuts Hazen-Williams friction head loss and reduces required solar PV wattage.",
            relatedTerms = listOf("Pump Affinity Laws", "Maximum Power Point Tracking (MPPT)")
        ),
        DictionaryEntry(
            id = "affinity_laws_pump",
            term = "Pump Affinity Laws",
            symbolOrAbbr = "Q-H-P Laws",
            unit = "f / f² / f³",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Centrifugal pump scaling relationships showing how flow (Q), head (H), and shaft power (P) vary with rotational speed or VFD output frequency.",
            formula = "Q₂/Q₁ = f₂/f₁ | H₂/H₁ = (f₂/f₁)² | P₂/P₁ = (f₂/f₁)³",
            practicalNote = "Slowing a pump from 50 Hz to 40 Hz trims flow by 20% while cutting power consumption nearly in half (49%).",
            relatedTerms = listOf("Total Dynamic Head (TDH)", "Variable Frequency Drive (VFD)")
        ),
        DictionaryEntry(
            id = "ip_rating",
            term = "IP / IK Enclosure Ratings",
            symbolOrAbbr = "IEC 60529",
            unit = "IPXX / IKXX",
            category = DictionaryCategory.FUNDAMENTALS,
            definition = "Standardized protection codes specifying enclosure resistance against solid dust ingress (first IP digit), water ingress (second IP digit), and mechanical impact energy in Joules (IK).",
            formula = "Outdoor EV/PV typical spec: IP65 / IP66 + IK08–IK10",
            practicalNote = "Always specify UV-stabilized gaskets and breather drains on outdoor IP65 combiner boxes to prevent internal condensation.",
            relatedTerms = listOf("Conduit Fill Ratio", "Cable Tray Fill Ratio")
        ),
        DictionaryEntry(
            id = "conduit_fill",
            term = "Conduit Fill Ratio",
            symbolOrAbbr = "NEC Ch. 9",
            unit = "% Area",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Maximum permitted fraction of internal conduit cross-sectional area occupied by insulated conductors to prevent overheating and pulling damage.",
            formula = "53% (1 wire) | 31% (2 wires) | 40% (3+ wires)",
            practicalNote = "Leave spare fill margin when pulling future EV or solar expansion feeders and apply grouping derating factors per IEC 60364.",
            relatedTerms = listOf("Cable Tray Fill Ratio", "IP / IK Enclosure Ratings")
        ),
        DictionaryEntry(
            id = "bms_balancing",
            term = "BMS Cell Balancing",
            symbolOrAbbr = "BMS",
            unit = "mV ΔV",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Battery Management System function that equalizes state of charge across series-connected cells (e.g., 16S LiFePO4) using passive bleed resistors or active charge transfer.",
            formula = "V_pack = Σ V_cell(i); ΔV_cell target < 15–30 mV",
            practicalNote = "Balancing is most effective at the top knee of LFP cells (> 3.45 V/cell) where voltage diverges clearly with small SoC differences.",
            relatedTerms = listOf("Lithium Iron Phosphate (LFP)", "State of Charge (SOC)")
        ),
        DictionaryEntry(
            id = "solar_azimuth",
            term = "Solar Azimuth Angle",
            symbolOrAbbr = "γ_s",
            unit = "°",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Compass bearing of the sun projected onto the horizontal plane, measured clockwise from true North (0°=N, 90°=E, 180°=S, 270°=W). Obstacles cast shadows directly opposite the solar azimuth.",
            formula = "Shadow Bearing = (γ_s + 180°) mod 360°",
            practicalNote = "In Bangladesh (21°N–26°N), the sun stays predominantly in the southern sky in winter and sweeps slightly north of zenith around the June solstice.",
            relatedTerms = listOf("Solar Elevation Angle", "Inter-Row Shading")
        ),
        DictionaryEntry(
            id = "solar_elevation",
            term = "Solar Elevation (Altitude)",
            symbolOrAbbr = "α_s",
            unit = "°",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Angular height of the sun above the local horizon. Lower elevation angles produce dramatically longer shadows behind parapet walls, tanks, trees, and adjacent PV rows.",
            formula = "sin(α_s) = sin(φ)·sin(δ) + cos(φ)·cos(δ)·cos(ω)",
            practicalNote = "At Dhaka (23.8°N), solar noon reaches ~89.6° on June 21 and drops to ~42.8° on December 21 — the critical date for shadow clearance checks.",
            relatedTerms = listOf("Solar Azimuth Angle", "PV Row Pitch")
        ),
        DictionaryEntry(
            id = "row_pitch_pv",
            term = "PV Row Pitch & GCR",
            symbolOrAbbr = "P / GCR",
            unit = "m",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Center-to-center (or front-edge-to-front-edge) spacing between consecutive tilted solar array rows. Ground Coverage Ratio (GCR) divides module slope length by row pitch.",
            formula = "P = L·cos(β) + L·sin(β)·cos(γ−180°)/tan(α_s)",
            practicalNote = "Sizing pitch for zero shading at 09:00–15:00 BST on December 21 balances rooftop density against winter inter-row mismatch loss in Bangladesh.",
            relatedTerms = listOf("Inter-Row Shading", "Solar Elevation (Altitude)")
        ),
        DictionaryEntry(
            id = "inter_row_shading",
            term = "Inter-Row Shading",
            symbolOrAbbr = "IRS",
            unit = "% loss",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Self-shading cast by the upper edge of one tilted PV row onto the bottom cells of the row directly behind it when solar elevation is low.",
            formula = "S_NS = (H_row / tan(α_s)) · |cos(γ_s − 180°)|",
            practicalNote = "Mount panels in landscape orientation where feasible so bypass diodes isolate only the bottom cell substring instead of cutting the full string current.",
            relatedTerms = listOf("PV Row Pitch & GCR", "Bypass Diode (PV)")
        ),
        DictionaryEntry(
            id = "ghi_dni_dhi",
            term = "GHI, DNI & DHI Irradiance",
            symbolOrAbbr = "GHI/DNI",
            unit = "W/m²",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Global Horizontal Irradiance (GHI) is the total solar power on a flat surface, combining Direct Normal Irradiance (DNI) beam light and Diffuse Horizontal Irradiance (DHI) scattered by clouds and humidity.",
            formula = "GHI = DNI · sin(α_s) + DHI",
            practicalNote = "During Bangladesh's monsoon season (Jun–Aug), DHI dominates due to heavy cloud cover, making flatter tilt angles (10°–15°) collect more diffuse energy.",
            relatedTerms = listOf("Peak Sun Hours (PSH)", "Maximum Power Point Tracking")
        ),
        DictionaryEntry(
            id = "peak_sun_hours",
            term = "Peak Sun Hours (PSH)",
            symbolOrAbbr = "PSH",
            unit = "kWh/m²/d",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Equivalent number of hours per day with solar irradiance equal to standard test condition 1,000 W/m². Numerically equal to daily solar insolation in kWh/m²/day.",
            formula = "PSH = H_daily (MJ/m²) ÷ 3.6",
            practicalNote = "Bangladesh ranges from ~3.3 PSH in Sylhet during July monsoon to ~6.4 PSH in Rajshahi during April dry summer, averaging ~4.6–5.1 PSH annually.",
            relatedTerms = listOf("GHI, DNI & DHI Irradiance", "DC/AC Ratio (Inverter Sizing)")
        ),
        DictionaryEntry(
            id = "sreda_net_metering",
            term = "SREDA Net Metering Enlistment",
            symbolOrAbbr = "SREDA",
            unit = "BDS IEC",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Official approval list maintained by Bangladesh's Sustainable and Renewable Energy Development Authority (SREDA) for solar panels and grid-tied inverters permitted under utility net-metering (BPDB, DESCO, DPDC, NESCO, REB, WZPDCL).",
            formula = "PV: BDS IEC 61215 / 61730 | Inv: 61727 / 62116 / 62109",
            practicalNote = "Always confirm the exact manufacturer model number on sreda.gov.bd before purchasing; non-enlisted inverter models can delay bi-directional meter approval.",
            relatedTerms = listOf("Net Metering", "Inverter Grid Standards (BDS IEC)")
        ),
        DictionaryEntry(
            id = "topcon_hpdc",
            term = "N-Type TOPCon / HPDC / HPBC",
            symbolOrAbbr = "N-Type",
            unit = "% η",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Modern high-efficiency N-type silicon solar cell architectures featuring lower light-induced degradation (LID), better temperature coefficient (-0.28% to -0.30%/°C), and module efficiencies above 22%.",
            formula = "P_hot = P_STC × [1 + γ_Pmp × (T_cell − 25°C)]",
            practicalNote = "N-type modules (e.g., LONGi Hi-MO 7, Jinko Tiger Neo, TW TNC, JA DeepBlue 4.0, Omera N-TOPCon) yield more energy in Bangladesh's hot 35°C+ summer afternoons than older P-type PERC panels.",
            relatedTerms = listOf("Bifacial Gain", "Temperature Coefficient of Voc")
        ),
        DictionaryEntry(
            id = "bifacial_gain",
            term = "Bifacial Solar Gain",
            symbolOrAbbr = "BF",
            unit = "% gain",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Additional electrical power generated by the rear side of a dual-glass PV module capturing reflected ground/roof irradiance (albedo) and diffuse sky light.",
            formula = "P_eff = P_front × (1 + Albedo × ViewFactor × Bifaciality)",
            practicalNote = "White-painted RCC rooftops in Bangladesh can deliver ~5–12% bifacial rear gain when panels are mounted with sufficient clearance above the deck.",
            relatedTerms = listOf("N-Type TOPCon / HPDC / HPBC", "Peak Sun Hours (PSH)")
        ),
        DictionaryEntry(
            id = "inverter_ip_grid_std",
            term = "Inverter Grid Standards (BDS IEC)",
            symbolOrAbbr = "IEC 61727",
            unit = "IP / Std",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Key interconnection and safety standards required for grid-tied solar inverters: IEC 61727 (utility interface), IEC 62116 (anti-islanding), and IEC 62109-1/2 (electrical safety). Outdoor rooftops typically require IP65/IP66.",
            formula = "Anti-islanding trip < 2.0 s | THD_I < 5%",
            practicalNote = "Off-grid IP20/IP21 backup inverters lack anti-islanding interconnection certification and should not export directly to the utility grid.",
            relatedTerms = listOf("SREDA Net Metering Enlistment", "IP / IK Enclosure Ratings")
        ),
        DictionaryEntry(
            id = "solar_boq_epc",
            term = "Solar BOQ & Cost per Wp",
            symbolOrAbbr = "BOQ / $/Wp",
            unit = "BDT/Wp",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Itemized Bill of Quantities separating solar equipment (PV modules, inverters, batteries), Balance of System (mounting structure, DC/AC cables, SPD, earthing), and EPC services (installation, commissioning, net-metering fees).",
            formula = "Cost/Wp = Grand Total ÷ (System kWp × 1,000)",
            practicalNote = "Always include VAT, DC/AC surge protection, and earthing pits explicitly in client proposals to prevent scope gaps during utility inspection.",
            relatedTerms = listOf("Net Metering", "Performance Ratio (PR)")
        ),
        DictionaryEntry(
            id = "battery_cycle_life",
            term = "Battery Cycle Life & Usable DoD",
            symbolOrAbbr = "Cycles / DoD",
            unit = "cycles",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Total full charge-discharge cycles a battery delivers before retaining ~80% of rated capacity at a specified Depth of Discharge (DoD). LFP cells typically deliver 6,000+ cycles at 90% DoD versus ~1,200 cycles at 50% DoD for tubular lead-acid.",
            formula = "Usable kWh = Rated kWh × (DoD % / 100)",
            practicalNote = "For daily solar cycling and load-shedding backup, LiFePO4 (LFP) generally yields lower lifetime cost per kWh than flooded tubular batteries despite higher upfront price.",
            relatedTerms = listOf("Lithium Iron Phosphate (LFP)", "BMS Cell Balancing")
        ),
        DictionaryEntry(
            id = "gpv_string_fuse",
            term = "gPV String Fuse & Combiner Box",
            symbolOrAbbr = "gPV / DCDB",
            unit = "1.56×Isc, VDC",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Fast-acting full-range DC photovoltaic fuse (IEC 60269-6) protecting parallel solar strings from reverse fault current inside a DC Combiner Box (DCDB) alongside a load-break isolator and SPD.",
            formula = "I_fuse ≥ 1.56 × Isc  |  I_isolator ≥ 1.25 × Np × Isc",
            practicalNote = "Always rate fuses and isolators above cold-morning string Voc (e.g., 1000 V or 1500 V DC) and install gPV fuses whenever 3 or more strings operate in parallel.",
            relatedTerms = listOf("Surge Protective Device", "Open-Circuit Voltage (PV)")
        ),
        DictionaryEntry(
            id = "commissioning_ir_test",
            term = "PV Commissioning & Insulation Test (IEC 62446)",
            symbolOrAbbr = "IEC 62446",
            unit = "MΩ, ΔVoc %",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Mandatory field verification before energizing a rooftop PV plant: polarity check, open-circuit voltage matching across strings, Isc verification, DC insulation resistance (IR), earth pit resistance, and RCD trip timing.",
            formula = "ΔVoc ≤ 5% across identical strings  |  IR ≥ 1.0 MΩ  |  R_earth < 5 Ω",
            practicalNote = "Archive signed commissioning test sheets with inverter and net-meter serial numbers for utility inspection and warranty claims.",
            relatedTerms = listOf("SREDA Net Metering Enlistment", "Earthing / Grounding System (TN-S, TT, IT)")
        ),
        DictionaryEntry(
            id = "transformer_protection_51",
            term = "Transformer Overcurrent & Earth Fault Relay (ANSI 50/51/51N)",
            symbolOrAbbr = "ANSI 50/51/51N",
            unit = "A, TMS, kA",
            category = DictionaryCategory.POWER_SYSTEMS,
            definition = "Numerical or electromechanical protection relay scheme coordinating instantaneous (50/50N) and inverse definite minimum time (51/51N IDMT) tripping curves for substation transformers and HT/LT switchgear against overloads and ground faults.",
            formula = "t = TMS × [0.14 / ((I / I_pickup)^0.02 - 1)]  (IEC Normal Inverse)",
            practicalNote = "Coordinate HT 11kV relay pickup at 120–130% FLA with TMS ~0.15–0.25 to grade cleanly with downstream LT 400V Air Circuit Breaker (ACB) short-time delay.",
            relatedTerms = listOf("Vacuum Circuit Breaker (VCB)", "Current Transformer (CT)", "Air Circuit Breaker (ACB)")
        ),
        DictionaryEntry(
            id = "net_metering_substation_sld",
            term = "Single Line Diagram (SLD) CAD Utility Interconnection",
            symbolOrAbbr = "SLD / CAD",
            unit = "BDS IEC 61439",
            category = DictionaryCategory.SOLAR_BESS,
            definition = "Official engineered single line electrical schematic required by utility distribution companies (e.g., BPDB, DESCO, DPDC, BREB, WZPDCL, NESCO) showing demarcation points, 11kV HT switchgear, 0.2S bidirectional net meter, transformer, and solar plant incomers.",
            formula = "Solar kWp ≤ 70% × Transformer kVA (SREDA Net Metering Cap)",
            practicalNote = "Utility approval packages require coordinate grid references (1..8, A..D), certified CT/PT ratios, breaking capacities (e.g. 25kA VCB, 50kA ACB), and explicit BDS IEC 61439 & IEC 61727 compliance notes.",
            relatedTerms = listOf("SREDA Net Metering Enlistment", "Transformer Overcurrent & Earth Fault Relay (ANSI 50/51/51N)", "gPV String Fuse & Combiner Box")
        )
    )
}
