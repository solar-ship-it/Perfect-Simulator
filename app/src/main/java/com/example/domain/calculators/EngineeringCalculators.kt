package com.example.domain.calculators

import kotlin.math.*

data class CalcInputField(
    val key: String,
    val label: String,
    val unit: String,
    val defaultValue: Double
)

data class CalcOutput(
    val resultSummary: String,
    val formula: String,
    val steps: List<String>
)

data class EngineeringCalculatorSpec(
    val id: String,
    val title: String,
    val category: String,
    val inputs: List<CalcInputField>,
    val compute: (Map<String, Double>) -> CalcOutput
)

object EngineeringCalculators {

    val all: List<EngineeringCalculatorSpec> = listOf(
        EngineeringCalculatorSpec(
            "ohms_law", "Ohm's Law & Power", "DC & Basics",
            listOf(CalcInputField("v", "Voltage (V)", "V", 12.0), CalcInputField("r", "Resistance (R)", "Ω", 100.0)),
            { m ->
                val v = m["v"] ?: 12.0; val r = (m["r"] ?: 100.0).coerceAtLeast(1e-6)
                val i = v / r; val p = v * i
                CalcOutput("I = ${fmt(i)} A  |  P = ${fmt(p)} W", "I = V / R,  P = V · I", listOf("I = $v / $r = ${fmt(i)} A", "P = $v × ${fmt(i)} = ${fmt(p)} W"))
            }
        ),
        EngineeringCalculatorSpec(
            "series_parallel_r", "Series & Parallel Resistors", "DC & Basics",
            listOf(CalcInputField("r1", "R1", "Ω", 1000.0), CalcInputField("r2", "R2", "Ω", 2200.0)),
            { m ->
                val r1 = (m["r1"] ?: 1000.0).coerceAtLeast(1e-6); val r2 = (m["r2"] ?: 2200.0).coerceAtLeast(1e-6)
                val rSer = r1 + r2; val rPar = (r1 * r2) / (r1 + r2)
                CalcOutput("R_ser = ${fmt(rSer)} Ω  |  R_par = ${fmt(rPar)} Ω", "Rs = R1+R2,  Rp = (R1·R2)/(R1+R2)", listOf("Series: $r1 + $r2 = ${fmt(rSer)} Ω", "Parallel: ($r1 × $r2) / ($r1 + $r2) = ${fmt(rPar)} Ω"))
            }
        ),
        EngineeringCalculatorSpec(
            "series_parallel_c", "Series & Parallel Capacitors", "DC & Basics",
            listOf(CalcInputField("c1", "C1", "µF", 100.0), CalcInputField("c2", "C2", "µF", 220.0)),
            { m ->
                val c1 = (m["c1"] ?: 100.0).coerceAtLeast(1e-9); val c2 = (m["c2"] ?: 220.0).coerceAtLeast(1e-9)
                val cPar = c1 + c2; val cSer = (c1 * c2) / (c1 + c2)
                CalcOutput("C_par = ${fmt(cPar)} µF  |  C_ser = ${fmt(cSer)} µF", "Cp = C1+C2,  Cs = (C1·C2)/(C1+C2)", listOf("Parallel: ${fmt(cPar)} µF", "Series: ${fmt(cSer)} µF"))
            }
        ),
        EngineeringCalculatorSpec(
            "inductor_calc", "Inductor Reactance & Energy", "AC & Magnetics",
            listOf(CalcInputField("l", "Inductance (L)", "mH", 10.0), CalcInputField("f", "Frequency (f)", "Hz", 50.0), CalcInputField("i", "Current (I)", "A", 5.0)),
            { m ->
                val lH = (m["l"] ?: 10.0) * 1e-3; val f = m["f"] ?: 50.0; val i = m["i"] ?: 5.0
                val xl = 2.0 * PI * f * lH; val e = 0.5 * lH * i * i
                CalcOutput("XL = ${fmt(xl)} Ω  |  E = ${fmt(e * 1000)} mJ", "XL = 2πfL,  E = ½LI²", listOf("XL = 2π×$f×${fmt(lH)} = ${fmt(xl)} Ω", "E = 0.5×${fmt(lH)}×$i² = ${fmt(e)} J"))
            }
        ),
        EngineeringCalculatorSpec(
            "ac_rlc_calc", "AC RLC Impedance & Resonance", "AC & Magnetics",
            listOf(CalcInputField("r", "R", "Ω", 10.0), CalcInputField("l", "L", "mH", 10.0), CalcInputField("c", "C", "µF", 100.0), CalcInputField("f", "f", "Hz", 50.0)),
            { m ->
                val r = m["r"] ?: 10.0; val l = (m["l"] ?: 10.0) * 1e-3; val c = ((m["c"] ?: 100.0) * 1e-6).coerceAtLeast(1e-12); val f = (m["f"] ?: 50.0).coerceAtLeast(0.1)
                val xl = 2 * PI * f * l; val xc = 1.0 / (2 * PI * f * c)
                val z = hypot(r, xl - xc); val fr = 1.0 / (2 * PI * sqrt(l * c))
                CalcOutput("|Z| = ${fmt(z)} Ω  |  fr = ${fmt(fr)} Hz", "Z = √(R² + (XL - XC)²),  fr = 1/(2π√LC)", listOf("XL = ${fmt(xl)} Ω, XC = ${fmt(xc)} Ω", "|Z| = ${fmt(z)} Ω, Resonance fr = ${fmt(fr)} Hz"))
            }
        ),
        EngineeringCalculatorSpec(
            "three_phase_power", "Three-Phase Power (P, Q, S)", "Power Systems",
            listOf(CalcInputField("vl", "Line Voltage VL", "V", 400.0), CalcInputField("il", "Line Current IL", "A", 30.0), CalcInputField("pf", "Power Factor", "", 0.85)),
            { m ->
                val v = m["vl"] ?: 400.0; val i = m["il"] ?: 30.0; val pf = (m["pf"] ?: 0.85).coerceIn(0.01, 1.0)
                val s = sqrt(3.0) * v * i; val p = s * pf; val q = s * sqrt(1.0 - pf * pf)
                CalcOutput("P = ${fmt(p / 1000)} kW | S = ${fmt(s / 1000)} kVA", "S = √3·VL·IL,  P = S·cosφ,  Q = S·sinφ", listOf("S = √3×$v×$i = ${fmt(s)} VA", "P = ${fmt(p)} W, Q = ${fmt(q)} VAr"))
            }
        ),
        EngineeringCalculatorSpec(
            "single_phase_power", "Single-Phase Power", "Power Systems",
            listOf(CalcInputField("v", "Voltage Vrms", "V", 230.0), CalcInputField("i", "Current Irms", "A", 10.0), CalcInputField("pf", "Power Factor", "", 0.9)),
            { m ->
                val v = m["v"] ?: 230.0; val i = m["i"] ?: 10.0; val pf = (m["pf"] ?: 0.9).coerceIn(0.01, 1.0)
                val s = v * i; val p = s * pf; val q = s * sqrt(1 - pf * pf)
                CalcOutput("P = ${fmt(p)} W | Q = ${fmt(q)} VAr", "S = V·I,  P = V·I·cosφ", listOf("Apparent S = ${fmt(s)} VA", "Active P = ${fmt(p)} W, Reactive Q = ${fmt(q)} VAr"))
            }
        ),
        EngineeringCalculatorSpec(
            "pf_correction", "Power Factor Correction Cap", "Power Systems",
            listOf(CalcInputField("pKw", "Active Load P", "kW", 50.0), CalcInputField("pf1", "Initial PF", "", 0.72), CalcInputField("pf2", "Target PF", "", 0.95), CalcInputField("v", "Voltage V", "V", 400.0)),
            { m ->
                val p = (m["pKw"] ?: 50.0) * 1000.0; val pf1 = (m["pf1"] ?: 0.72).coerceIn(0.1, 0.99); val pf2 = (m["pf2"] ?: 0.95).coerceIn(pf1, 1.0); val v = (m["v"] ?: 400.0).coerceAtLeast(10.0)
                val qc = p * (tan(acos(pf1)) - tan(acos(pf2)))
                val capUf = (qc / (2 * PI * 50.0 * v * v)) * 1e6
                CalcOutput("Qc = ${fmt(qc / 1000)} kVAr  |  C = ${fmt(capUf)} µF", "Qc = P·(tanφ1 - tanφ2),  C = Qc/(2πfV²)", listOf("Required Qc = ${fmt(qc / 1000)} kVAr", "Bank Capacitance @50Hz = ${fmt(capUf)} µF"))
            }
        ),
        EngineeringCalculatorSpec(
            "transformer_calc", "Transformer Ratio & Current", "Machines & Power",
            listOf(CalcInputField("v1", "Primary V1", "V", 11000.0), CalcInputField("v2", "Secondary V2", "V", 400.0), CalcInputField("kva", "Rating kVA", "kVA", 250.0)),
            { m ->
                val v1 = (m["v1"] ?: 11000.0).coerceAtLeast(1.0); val v2 = (m["v2"] ?: 400.0).coerceAtLeast(1.0); val kva = m["kva"] ?: 250.0
                val a = v1 / v2; val i1 = (kva * 1000.0) / (sqrt(3.0) * v1); val i2 = (kva * 1000.0) / (sqrt(3.0) * v2)
                CalcOutput("Ratio a = ${fmt(a)}  |  I2 = ${fmt(i2)} A", "a = V1/V2,  I = kVA×1000 / (√3·V)", listOf("Turns Ratio a = ${fmt(a)}:1", "3φ I1 = ${fmt(i1)} A, I2 = ${fmt(i2)} A"))
            }
        ),
        EngineeringCalculatorSpec(
            "motor_flc", "Motor Full-Load Current (3φ)", "Machines & Power",
            listOf(CalcInputField("kw", "Motor Power", "kW", 15.0), CalcInputField("v", "Line Voltage", "V", 400.0), CalcInputField("eff", "Efficiency %", "%", 91.0), CalcInputField("pf", "Power Factor", "", 0.86)),
            { m ->
                val w = (m["kw"] ?: 15.0) * 1000.0; val v = (m["v"] ?: 400.0).coerceAtLeast(10.0)
                val eff = ((m["eff"] ?: 91.0) / 100.0).coerceIn(0.1, 1.0); val pf = (m["pf"] ?: 0.86).coerceIn(0.1, 1.0)
                val flc = w / (sqrt(3.0) * v * eff * pf)
                CalcOutput("FLC = ${fmt(flc)} A", "FLC = P_mech / (√3 · V · η · PF)", listOf("Input Pin = ${fmt(w / eff)} W", "FLC = ${fmt(flc)} A"))
            }
        ),
        EngineeringCalculatorSpec(
            "cable_sizing", "Cable Sizing & Voltage Drop", "Protection & Wiring",
            listOf(CalcInputField("i", "Load Current", "A", 40.0), CalcInputField("len", "One-Way Length", "m", 45.0), CalcInputField("v", "System V", "V", 230.0)),
            { m ->
                val i = m["i"] ?: 40.0; val len = m["len"] ?: 45.0; val v = (m["v"] ?: 230.0).coerceAtLeast(12.0)
                // Copper rho = 0.0175 ohm*mm2/m, target max 3% drop
                val maxDv = 0.03 * v
                val minArea = (2.0 * i * len * 0.0175) / maxDv
                val stdSizes = listOf(1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0, 50.0, 70.0, 95.0, 120.0)
                val selected = stdSizes.firstOrNull { it >= minArea && it * 6.0 >= i } ?: 120.0
                val actualDv = (2.0 * i * len * 0.0175) / selected
                CalcOutput("Use ${selected} mm² Cu (ΔV = ${fmt(actualDv)} V)", "A_min = 2·I·L·ρ / ΔV_max", listOf("Min area for 3% drop = ${fmt(minArea)} mm²", "Selected standard Cu = $selected mm² (ΔV=${fmt(actualDv / v * 100)}%)"))
            }
        ),
        EngineeringCalculatorSpec(
            "voltage_drop", "Voltage Drop Calculator", "Protection & Wiring",
            listOf(CalcInputField("i", "Current", "A", 25.0), CalcInputField("len", "Length", "m", 50.0), CalcInputField("area", "Conductor Area", "mm²", 6.0)),
            { m ->
                val i = m["i"] ?: 25.0; val len = m["len"] ?: 50.0; val a = (m["area"] ?: 6.0).coerceAtLeast(0.5)
                val dv = 2.0 * i * len * 0.0175 / a
                CalcOutput("ΔV = ${fmt(dv)} V", "ΔV = 2 · I · L · ρ / A (Cu ρ=0.0175)", listOf("Loop R = ${fmt(2 * len * 0.0175 / a)} Ω", "ΔV = ${fmt(dv)} V"))
            }
        ),
        EngineeringCalculatorSpec(
            "short_circuit", "Short-Circuit Fault Current", "Protection & Wiring",
            listOf(CalcInputField("v", "Line Voltage", "V", 400.0), CalcInputField("z", "Loop Impedance Z", "Ω", 0.04)),
            { m ->
                val v = m["v"] ?: 400.0; val z = (m["z"] ?: 0.04).coerceAtLeast(1e-4)
                val isc = v / (sqrt(3.0) * z)
                CalcOutput("Isc = ${fmt(isc / 1000)} kA", "Isc = VL / (√3 · Z_total)", listOf("Isc = $v / (1.732 × $z) = ${fmt(isc)} A"))
            }
        ),
        EngineeringCalculatorSpec(
            "breaker_sizing", "Fuse & Breaker Sizing", "Protection & Wiring",
            listOf(CalcInputField("iLoad", "Continuous Load I", "A", 18.0)),
            { m ->
                val i = m["iLoad"] ?: 18.0
                val req = i * 1.25
                val std = listOf(6, 10, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250, 400)
                val pick = std.firstOrNull { it >= req } ?: 400
                CalcOutput("Select ${pick} A Breaker / Fuse", "In ≥ 1.25 × I_continuous", listOf("1.25 × $i = ${fmt(req)} A", "Next standard DIN rating = ${pick} A"))
            }
        ),
        EngineeringCalculatorSpec(
            "earthing_calc", "Earthing Conductor Sizing", "Protection & Wiring",
            listOf(CalcInputField("isc", "Fault Current If", "A", 6000.0), CalcInputField("t", "Fault Clearing t", "s", 0.4), CalcInputField("k", "Material k (Cu=143)", "", 143.0)),
            { m ->
                val isc = m["isc"] ?: 6000.0; val t = m["t"] ?: 0.4; val k = (m["k"] ?: 143.0).coerceAtLeast(10.0)
                val s = (isc * sqrt(t)) / k
                CalcOutput("Min Earth CSA = ${fmt(s)} mm²", "S = (I_fault · √t) / k  (IEC 60364)", listOf("S = ($isc × √$t) / $k = ${fmt(s)} mm²"))
            }
        ),
        EngineeringCalculatorSpec(
            "battery_capacity", "Battery Capacity Sizing", "Energy & Renewables",
            listOf(CalcInputField("loadW", "Load Power", "W", 500.0), CalcInputField("hours", "Backup Hours", "h", 8.0), CalcInputField("v", "Bank Voltage", "V", 48.0), CalcInputField("dod", "Max DoD %", "%", 80.0)),
            { m ->
                val wh = (m["loadW"] ?: 500.0) * (m["hours"] ?: 8.0)
                val v = (m["v"] ?: 48.0).coerceAtLeast(1.0); val dod = ((m["dod"] ?: 80.0) / 100.0).coerceIn(0.1, 1.0)
                val ah = wh / (v * dod * 0.9)
                CalcOutput("Required = ${fmt(ah)} Ah @ ${v}V", "Ah = (P·h) / (V · DoD · η_inv)", listOf("Energy needed = ${fmt(wh)} Wh", "Required Bank = ${fmt(ah)} Ah (${fmt(ah * v / 1000)} kWh)"))
            }
        ),
        EngineeringCalculatorSpec(
            "battery_backup", "Battery Backup Runtime", "Energy & Renewables",
            listOf(CalcInputField("ah", "Battery Ah", "Ah", 100.0), CalcInputField("v", "Voltage", "V", 12.0), CalcInputField("loadW", "Load Watts", "W", 200.0), CalcInputField("dod", "Usable DoD %", "%", 80.0)),
            { m ->
                val ah = m["ah"] ?: 100.0; val v = m["v"] ?: 12.0; val w = (m["loadW"] ?: 200.0).coerceAtLeast(1.0); val dod = ((m["dod"] ?: 80.0) / 100.0).coerceIn(0.1, 1.0)
                val hrs = (ah * v * dod * 0.9) / w
                CalcOutput("Runtime ≈ ${fmt(hrs)} hours", "t = (Ah · V · DoD · η) / P_load", listOf("Usable Energy = ${fmt(ah * v * dod * 0.9)} Wh", "Backup Time = ${fmt(hrs)} h"))
            }
        ),
        EngineeringCalculatorSpec(
            "solar_pv_sizing", "Solar PV Array Sizing", "Energy & Renewables",
            listOf(CalcInputField("kwhDay", "Daily Load", "kWh/d", 12.0), CalcInputField("psh", "Peak Sun Hours", "h", 5.0), CalcInputField("pr", "Perf. Ratio", "", 0.8)),
            { m ->
                val kwh = m["kwhDay"] ?: 12.0; val psh = (m["psh"] ?: 5.0).coerceAtLeast(0.5); val pr = (m["pr"] ?: 0.8).coerceIn(0.2, 1.0)
                val kwp = kwh / (psh * pr)
                val panels400w = ceil((kwp * 1000.0) / 400.0).toInt()
                CalcOutput("Array = ${fmt(kwp)} kWp ($panels400w × 400W)", "kWp = Daily_kWh / (PSH · PR)", listOf("Required PV = ${fmt(kwp)} kWp", "Equivalent to $panels400w panels of 400Wp"))
            }
        ),
        EngineeringCalculatorSpec(
            "inverter_sizing", "Inverter Sizing", "Energy & Renewables",
            listOf(CalcInputField("loadW", "Peak Load", "W", 3200.0), CalcInputField("pf", "Load PF", "", 0.85)),
            { m ->
                val w = m["loadW"] ?: 3200.0; val pf = (m["pf"] ?: 0.85).coerceIn(0.2, 1.0)
                val kva = (w / pf) * 1.25 / 1000.0
                CalcOutput("Recommended ≥ ${fmt(kva)} kVA", "S_inv = 1.25 × (P_peak / PF)", listOf("Continuous kVA = ${fmt(w / pf / 1000)} kVA", "With 25% headroom = ${fmt(kva)} kVA"))
            }
        ),
        EngineeringCalculatorSpec(
            "mppt_sizing", "MPPT String Voltage & Current", "Energy & Renewables",
            listOf(CalcInputField("voc", "Panel Voc", "V", 41.0), CalcInputField("ns", "Series Panels", "", 8.0), CalcInputField("isc", "String Isc", "A", 10.5)),
            { m ->
                val voc = m["voc"] ?: 41.0; val ns = m["ns"] ?: 8.0; val isc = m["isc"] ?: 10.5
                val vocCold = voc * ns * 1.12 // +12% cold temp Voc margin
                val iDesign = isc * 1.25
                CalcOutput("Max Voc = ${fmt(vocCold)} V  |  I_mppt ≥ ${fmt(iDesign)} A", "Voc_cold = 1.12·Ns·Voc,  I_req = 1.25·Isc", listOf("Cold-weather string Voc = ${fmt(vocCold)} V", "Min MPPT current rating = ${fmt(iDesign)} A"))
            }
        ),
        EngineeringCalculatorSpec(
            "energy_consumption", "Energy Consumption (kWh)", "Cost & Efficiency",
            listOf(CalcInputField("watts", "Appliance Power", "W", 1500.0), CalcInputField("hoursDay", "Hours / Day", "h", 4.0), CalcInputField("days", "Days", "d", 30.0)),
            { m ->
                val kwh = ((m["watts"] ?: 1500.0) * (m["hoursDay"] ?: 4.0) * (m["days"] ?: 30.0)) / 1000.0
                CalcOutput("Energy = ${fmt(kwh)} kWh", "E(kWh) = (W · h/day · days) / 1000", listOf("Total Energy = ${fmt(kwh)} kWh"))
            }
        ),
        EngineeringCalculatorSpec(
            "electricity_cost", "Electricity Bill Estimator", "Cost & Efficiency",
            listOf(CalcInputField("kwh", "Consumption", "kWh", 450.0), CalcInputField("rate", "Tariff Rate", "$/kWh", 0.16)),
            { m ->
                val cost = (m["kwh"] ?: 450.0) * (m["rate"] ?: 0.16)
                CalcOutput("Cost = $${fmt(cost)}", "Cost = Energy(kWh) × Rate", listOf("Total = $${fmt(cost)}"))
            }
        ),
        EngineeringCalculatorSpec(
            "power_loss", "Conductor I²R Power Loss", "Cost & Efficiency",
            listOf(CalcInputField("i", "Current", "A", 20.0), CalcInputField("r", "Resistance", "Ω", 0.35)),
            { m ->
                val i = m["i"] ?: 20.0; val r = m["r"] ?: 0.35
                val p = i * i * r
                CalcOutput("P_loss = ${fmt(p)} W", "P_loss = I² · R", listOf("P_loss = $i² × $r = ${fmt(p)} W"))
            }
        ),
        EngineeringCalculatorSpec(
            "efficiency_calc", "System Efficiency Calculator", "Cost & Efficiency",
            listOf(CalcInputField("pOut", "Output Power", "W", 920.0), CalcInputField("pIn", "Input Power", "W", 1000.0)),
            { m ->
                val po = m["pOut"] ?: 920.0; val pi = (m["pIn"] ?: 1000.0).coerceAtLeast(1e-6)
                val eff = (po / pi) * 100.0
                CalcOutput("η = ${fmt(eff)} % (Loss ${fmt(pi - po)} W)", "η = (P_out / P_in) × 100%", listOf("Loss = ${fmt(pi - po)} W, η = ${fmt(eff)}%"))
            }
        ),
        EngineeringCalculatorSpec(
            "rectifier_calc", "Bridge Rectifier DC Output", "Power Electronics",
            listOf(CalcInputField("vrms", "AC Input Vrms", "V", 24.0), CalcInputField("vf", "Diode Drop Vf", "V", 0.7)),
            { m ->
                val vrms = m["vrms"] ?: 24.0; val vf = m["vf"] ?: 0.7
                val vpk = vrms * sqrt(2.0); val vdcNoLoad = vpk - 2.0 * vf; val vdcAvg = (2.0 * vpk / PI) - 2.0 * vf
                CalcOutput("Vpk_dc = ${fmt(vdcNoLoad)} V | Vavg = ${fmt(vdcAvg)} V", "Vpk_dc = √2·Vrms - 2Vf,  Vavg = 2Vpk/π - 2Vf", listOf("Peak AC = ${fmt(vpk)} V", "Smoothed DC ≈ ${fmt(vdcNoLoad)} V, Unfiltered Avg = ${fmt(vdcAvg)} V"))
            }
        ),
        EngineeringCalculatorSpec(
            "dcdc_calc", "DC-DC Buck & Boost Converter", "Power Electronics",
            listOf(CalcInputField("vin", "Input Vin", "V", 24.0), CalcInputField("duty", "Duty Cycle %", "%", 40.0)),
            { m ->
                val vin = m["vin"] ?: 24.0; val d = ((m["duty"] ?: 40.0) / 100.0).coerceIn(0.01, 0.95)
                val vBuck = vin * d; val vBoost = vin / (1.0 - d)
                CalcOutput("Buck = ${fmt(vBuck)} V  |  Boost = ${fmt(vBoost)} V", "V_buck = D·Vin,  V_boost = Vin/(1-D)", listOf("Duty D = ${fmt(d)}", "Buck Vout = ${fmt(vBuck)} V, Boost Vout = ${fmt(vBoost)} V"))
            }
        ),
        EngineeringCalculatorSpec(
            "pwm_calc", "PWM Average & Period", "Power Electronics",
            listOf(CalcInputField("vHigh", "High Voltage", "V", 12.0), CalcInputField("duty", "Duty %", "%", 65.0), CalcInputField("freq", "Frequency", "Hz", 20000.0)),
            { m ->
                val vh = m["vHigh"] ?: 12.0; val d = (m["duty"] ?: 65.0) / 100.0; val f = (m["freq"] ?: 20000.0).coerceAtLeast(0.1)
                val vAvg = vh * d; val periodUs = 1e6 / f; val tOnUs = periodUs * d
                CalcOutput("Vavg = ${fmt(vAvg)} V  |  Ton = ${fmt(tOnUs)} µs", "Vavg = D·Vhigh,  T = 1/f", listOf("Period T = ${fmt(periodUs)} µs, Ton = ${fmt(tOnUs)} µs", "DC Average = ${fmt(vAvg)} V"))
            }
        ),
        EngineeringCalculatorSpec(
            "freq_wavelength", "Frequency & Wavelength", "RF & Signals",
            listOf(CalcInputField("freqMHz", "Frequency", "MHz", 100.0)),
            { m ->
                val fHz = ((m["freqMHz"] ?: 100.0) * 1e6).coerceAtLeast(1.0)
                val lambda = 299792458.0 / fHz
                val periodNs = 1e9 / fHz
                CalcOutput("λ = ${fmt(lambda)} m  |  T = ${fmt(periodNs)} ns", "λ = c / f,  T = 1 / f", listOf("Wavelength λ = ${fmt(lambda)} m", "Quarter-wave λ/4 = ${fmt(lambda / 4.0)} m"))
            }
        )
    )

    private fun fmt(v: Double): String = String.format("%.3f", v).trimEnd('0').trimEnd('.')
}
