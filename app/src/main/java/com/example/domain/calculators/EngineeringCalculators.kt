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
            "ohms_law", "Ohm's Law Calculator", "DC & Basics",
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
            "solar_roi", "Solar PV ROI & Net-Metering Payback", "Energy & Renewables",
            listOf(
                CalcInputField("systemKw", "System Size", "kWp", 10.0),
                CalcInputField("installCost", "Install Cost", "৳", 850000.0),
                CalcInputField("psh", "Peak Sun Hours", "h/d", 4.8),
                CalcInputField("importRate", "Grid Tariff", "৳/kWh", 8.5),
                CalcInputField("exportRate", "Net Export Rate", "৳/kWh", 6.0),
                CalcInputField("selfPct", "Self-Use %", "%", 50.0)
            ),
            { m ->
                val cur = com.example.domain.model.AppCurrency.fromOrdinalOrNull(m["currencyOrdinal"]?.toInt())
                    ?: com.example.domain.model.AppCurrency.BDT
                val res = SolarRoiCalculatorEngine.calculate(
                    SolarRoiInput(
                        systemKw = m["systemKw"] ?: 10.0,
                        totalInstallCost = m["installCost"] ?: 850000.0,
                        peakSunHours = m["psh"] ?: 4.8,
                        importTariffPerKwh = m["importRate"] ?: cur.defaultTariffPerKwh,
                        exportTariffPerKwh = m["exportRate"] ?: cur.defaultExportTariffPerKwh,
                        selfConsumePct = m["selfPct"] ?: 50.0
                    )
                )
                CalcOutput(
                    "Payback = ${fmt(res.paybackYears)} yrs | 25y ROI = ${fmt(res.roiPercent)}%",
                    "Payback = CAPEX / Net_Annual_Savings,  ROI = (Net_Profit / CAPEX) × 100%",
                    listOf(
                        "Year-1 Output = ${fmt(res.year1GenerationKwh)} kWh (Savings ${cur.prefixSymbol}${fmt(res.year1NetSavings)}/yr)",
                        "25-Yr Net Profit = ${cur.prefixSymbol}${fmt(res.lifetimeNetProfit)} | LCOE = ${cur.prefixSymbol}${fmt(res.lcoePerKwh)}/kWh | ${fmt(res.co2OffsetTonsYear)} t CO2/yr"
                    )
                )
            }
        ),
        EngineeringCalculatorSpec(
            "energy_consumption", "Energy Consumption Calculator (kWh)", "Cost & Efficiency",
            listOf(CalcInputField("watts", "Appliance Power", "W", 1500.0), CalcInputField("hoursDay", "Hours / Day", "h", 4.0), CalcInputField("days", "Days", "d", 30.0)),
            { m ->
                val kwh = ((m["watts"] ?: 1500.0) * (m["hoursDay"] ?: 4.0) * (m["days"] ?: 30.0)) / 1000.0
                CalcOutput("Energy = ${fmt(kwh)} kWh", "E(kWh) = (W · h/day · days) / 1000", listOf("Total Energy = ${fmt(kwh)} kWh"))
            }
        ),
        EngineeringCalculatorSpec(
            "electricity_cost", "Electricity Bill Calculator", "Cost & Efficiency",
            listOf(CalcInputField("kwh", "Consumption", "kWh", 450.0), CalcInputField("rate", "Tariff Rate", "৳/kWh", 8.5)),
            { m ->
                val cur = com.example.domain.model.AppCurrency.fromOrdinalOrNull(m["currencyOrdinal"]?.toInt())
                    ?: com.example.domain.model.AppCurrency.BDT
                val cost = (m["kwh"] ?: 450.0) * (m["rate"] ?: cur.defaultTariffPerKwh)
                CalcOutput(
                    "Cost = ${cur.prefixSymbol}${fmt(cost)} ${cur.code}",
                    "Cost = Energy(kWh) × Rate (${cur.code})",
                    listOf("Total = ${cur.prefixSymbol}${fmt(cost)} ${cur.code}")
                )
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
            "buck_design", "Buck Converter L & Cout Design", "Power Electronics",
            listOf(
                CalcInputField("vin", "Input Vin", "V", 24.0),
                CalcInputField("vout", "Output Vout", "V", 5.0),
                CalcInputField("iout", "Load Iout", "A", 4.0),
                CalcInputField("fswKhz", "f_sw", "kHz", 100.0)
            ),
            { m ->
                val vin = (m["vin"] ?: 24.0).coerceAtLeast(1.0)
                val vout = (m["vout"] ?: 5.0).coerceIn(0.1, vin * 0.98)
                val iout = (m["iout"] ?: 4.0).coerceAtLeast(0.05)
                val fsw = ((m["fswKhz"] ?: 100.0) * 1000.0).coerceAtLeast(100.0)
                val d = vout / vin
                val dI = 0.30 * iout // 30% inductor ripple
                val lUh = ((vin - vout) * d / (fsw * dI)) * 1e6
                val dV = 0.01 * vout // 1% output voltage ripple
                val cUf = (dI / (8.0 * fsw * dV)) * 1e6
                CalcOutput(
                    "D = ${fmt(d * 100)}% | L ≥ ${fmt(lUh)} µH | C ≥ ${fmt(cUf)} µF",
                    "L = (Vin - Vout)·D / (fsw·ΔIL),  C = ΔIL / (8·fsw·ΔV)",
                    listOf("Duty D = ${fmt(d)} (${fmt(d * 100)}%)", "ΔIL (30%) = ${fmt(dI)} A, I_pk = ${fmt(iout + dI / 2.0)} A", "Min L = ${fmt(lUh)} µH, Min Cout = ${fmt(cUf)} µF")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "boost_design", "Boost Converter L & Stress Design", "Power Electronics",
            listOf(
                CalcInputField("vin", "Input Vin", "V", 12.0),
                CalcInputField("vout", "Target Vout", "V", 48.0),
                CalcInputField("iout", "Load Iout", "A", 2.0),
                CalcInputField("fswKhz", "f_sw", "kHz", 100.0)
            ),
            { m ->
                val vin = (m["vin"] ?: 12.0).coerceAtLeast(0.5)
                val vout = (m["vout"] ?: 48.0).coerceAtLeast(vin + 0.5)
                val iout = (m["iout"] ?: 2.0).coerceAtLeast(0.05)
                val fsw = ((m["fswKhz"] ?: 100.0) * 1000.0).coerceAtLeast(100.0)
                val d = 1.0 - (vin / vout)
                val iIn = iout / (1.0 - d)
                val dI = 0.30 * iIn
                val lUh = ((vin * d) / (fsw * dI)) * 1e6
                val cUf = ((iout * d) / (fsw * 0.01 * vout)) * 1e6
                CalcOutput(
                    "D = ${fmt(d * 100)}% | L = ${fmt(lUh)} µH | Iin = ${fmt(iIn)} A",
                    "D = 1 - Vin/Vout,  L = Vin·D / (fsw·ΔIL)",
                    listOf("Duty D = ${fmt(d * 100)}%, Input Current = ${fmt(iIn)} A", "L = ${fmt(lUh)} µH, Cout = ${fmt(cUf)} µF, Vsw_max = ${fmt(vout)} V")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "sepic_cuk_zeta_design", "Buck-Boost / SEPIC / Ćuk / Zeta", "Power Electronics",
            listOf(
                CalcInputField("vin", "Input Vin", "V", 18.0),
                CalcInputField("vout", "Target |Vout|", "V", 12.0),
                CalcInputField("iout", "Load Iout", "A", 3.0),
                CalcInputField("fswKhz", "f_sw", "kHz", 150.0)
            ),
            { m ->
                val vin = (m["vin"] ?: 18.0).coerceAtLeast(0.5)
                val vout = (m["vout"] ?: 12.0).coerceAtLeast(0.5)
                val iout = (m["iout"] ?: 3.0).coerceAtLeast(0.05)
                val fsw = ((m["fswKhz"] ?: 150.0) * 1000.0).coerceAtLeast(100.0)
                val d = vout / (vin + vout)
                val vSwMax = vin + vout
                val iL1 = iout * (vout / vin)
                val lUh = ((vin * d) / (fsw * 0.3 * iL1.coerceAtLeast(0.1))) * 1e6
                CalcOutput(
                    "D = ${fmt(d * 100)}% | Vds_max = ${fmt(vSwMax)} V | L ≈ ${fmt(lUh)} µH",
                    "D = Vout / (Vin + Vout),  Vsw = Vin + Vout",
                    listOf("Duty Cycle D = ${fmt(d * 100)}%", "Switch/Diode Peak Stress = ${fmt(vSwMax)} V, Avg Input Inductor I = ${fmt(iL1)} A")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "flyback_forward_design", "Flyback & Forward SMPS Design", "Power Electronics",
            listOf(
                CalcInputField("vin", "DC Bus Vin", "V", 320.0),
                CalcInputField("vout", "Output Vout", "V", 24.0),
                CalcInputField("ratioNpNs", "Turns Np/Ns", "", 8.0),
                CalcInputField("vf", "Diode Vf", "V", 0.6)
            ),
            { m ->
                val vin = (m["vin"] ?: 320.0).coerceAtLeast(5.0)
                val vout = (m["vout"] ?: 24.0).coerceAtLeast(0.5)
                val n = (m["ratioNpNs"] ?: 8.0).coerceAtLeast(0.1)
                val vf = m["vf"] ?: 0.6
                val vReflected = n * (vout + vf)
                val dFlyback = vReflected / (vin + vReflected)
                val dForward = vReflected / vin
                val vdsFlyback = vin + vReflected
                CalcOutput(
                    "Flyback D = ${fmt(dFlyback * 100)}% (Vds=${fmt(vdsFlyback)}V) | Forward D = ${fmt(dForward * 100)}%",
                    "Vrefl = (Np/Ns)(Vout+Vf),  D_fly = Vrefl/(Vin+Vrefl),  D_fwd = Vrefl/Vin",
                    listOf("Reflected Primary Vrefl = ${fmt(vReflected)} V", "Flyback Switch Stress (excl. spike) = ${fmt(vdsFlyback)} V")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "llc_resonant_design", "LLC Resonant Converter Tank", "Power Electronics",
            listOf(
                CalcInputField("lrUh", "Resonant Lr", "µH", 35.0),
                CalcInputField("crNf", "Resonant Cr", "nF", 68.0),
                CalcInputField("lmUh", "Magnetizing Lm", "µH", 180.0),
                CalcInputField("rAc", "Reflected Rac", "Ω", 40.0)
            ),
            { m ->
                val lr = (m["lrUh"] ?: 35.0) * 1e-6
                val cr = (m["crNf"] ?: 68.0) * 1e-9
                val lm = (m["lmUh"] ?: 180.0) * 1e-6
                val rac = (m["rAc"] ?: 40.0).coerceAtLeast(0.1)
                val fr1Khz = (1.0 / (2.0 * PI * sqrt(lr * cr))) / 1000.0
                val fr2Khz = (1.0 / (2.0 * PI * sqrt((lr + lm) * cr))) / 1000.0
                val zr = sqrt(lr / cr)
                val q = zr / rac
                val kRatio = lm / lr
                CalcOutput(
                    "fr1 = ${fmt(fr1Khz)} kHz | fr2 = ${fmt(fr2Khz)} kHz | Q = ${fmt(q)}",
                    "fr1 = 1/(2π√(Lr·Cr)),  Zr = √(Lr/Cr),  Q = Zr/Rac",
                    listOf("Series Resonance fr1 = ${fmt(fr1Khz)} kHz, Lower fr2 = ${fmt(fr2Khz)} kHz", "Characteristic Zr = ${fmt(zr)} Ω, Inductance Ratio Ln = ${fmt(kRatio)}")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "dab_power_transfer", "Dual Active Bridge (DAB) Power", "Power Electronics",
            listOf(
                CalcInputField("v1", "Primary V1", "V", 400.0),
                CalcInputField("v2", "Secondary V2", "V", 48.0),
                CalcInputField("nRatio", "Ratio Np/Ns", "", 8.33),
                CalcInputField("phiDeg", "Phase Shift φ", "°", 30.0),
                CalcInputField("fswKhz", "f_sw", "kHz", 100.0),
                CalcInputField("lLkUh", "Leakage L", "µH", 25.0)
            ),
            { m ->
                val v1 = m["v1"] ?: 400.0; val v2 = m["v2"] ?: 48.0; val n = m["nRatio"] ?: 8.33
                val phi = ((m["phiDeg"] ?: 30.0) * PI / 180.0).coerceIn(-PI / 2, PI / 2)
                val fsw = ((m["fswKhz"] ?: 100.0) * 1000.0).coerceAtLeast(100.0)
                val l = ((m["lLkUh"] ?: 25.0) * 1e-6).coerceAtLeast(1e-9)
                val p = (n * v1 * v2 * phi * (PI - abs(phi))) / (2.0 * PI * PI * fsw * l)
                val pMax = (n * v1 * v2) / (8.0 * fsw * l)
                CalcOutput(
                    "P_transfer = ${fmt(p)} W (Pmax = ${fmt(pMax)} W)",
                    "P = n·V1·V2·φ·(π - |φ|) / (2π²·fs·L)",
                    listOf("Transferred Power = ${fmt(p)} W (${if (p >= 0) "V1 -> V2" else "V2 -> V1"})", "Max Theoretical @ 90° = ${fmt(pMax)} W")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "interleaved_ripple", "Interleaved Multi-Phase Ripple", "Power Electronics",
            listOf(
                CalcInputField("phases", "Phases N", "", 4.0),
                CalcInputField("dutyPct", "Duty Cycle %", "%", 35.0),
                CalcInputField("fswKhz", "Per-Phase fsw", "kHz", 200.0)
            ),
            { m ->
                val n = (m["phases"] ?: 4.0).roundToInt().coerceIn(1, 12)
                val d = ((m["dutyPct"] ?: 35.0) / 100.0).coerceIn(0.01, 0.99)
                val fswKhz = m["fswKhz"] ?: 200.0
                val fEffKhz = n * fswKhz
                val k = floor(n * d).toInt()
                val num = (d - k.toDouble() / n) * ((k + 1).toDouble() / n - d)
                val cancelFactor = if (d * (1.0 - d) > 1e-9) (n * num) / (d * (1.0 - d)) else 0.0
                CalcOutput(
                    "f_eff = ${fmt(fEffKhz)} kHz | Ripple Scale = ${fmt(cancelFactor * 100)}%",
                    "f_out = N·fsw,  K_cancel = N·(D - m/N)((m+1)/N - D) / (D(1-D))",
                    listOf("Effective Output Ripple Freq = ${fmt(fEffKhz)} kHz", "Normalized Capacitor Ripple Current = ${fmt(cancelFactor * 100)}% of 1-phase")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "scr_controlled_rect", "Controlled SCR Rectifier (1φ/3φ)", "Power Electronics",
            listOf(
                CalcInputField("vLrms", "AC Line Vrms", "V", 400.0),
                CalcInputField("alphaDeg", "Firing Angle α", "°", 30.0)
            ),
            { m ->
                val vrms = m["vLrms"] ?: 400.0
                val alphaRad = ((m["alphaDeg"] ?: 30.0).coerceIn(0.0, 175.0)) * PI / 180.0
                val vdc1Ph = (2.0 * sqrt(2.0) * vrms / PI) * cos(alphaRad)
                val vdc3Ph = (3.0 * sqrt(2.0) * vrms / PI) * cos(alphaRad)
                CalcOutput(
                    "3φ Vdc = ${fmt(vdc3Ph)} V | 1φ Vdc = ${fmt(vdc1Ph)} V",
                    "1φ: (2√2·V/π)·cosα,  3φ: (3√2·Vll/π)·cosα",
                    listOf("3-Phase 6-Pulse B6C Vdc = ${fmt(vdc3Ph)} V (Ripple 6f)", "1-Phase Full-Bridge B2C Vdc = ${fmt(vdc1Ph)} V (Ripple 2f)")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "inverter_svpwm_calc", "3φ SPWM & SVPWM Inverter", "Power Electronics",
            listOf(
                CalcInputField("vdc", "DC Bus Vdc", "V", 650.0),
                CalcInputField("ma", "Modulation ma", "", 0.95)
            ),
            { m ->
                val vdc = m["vdc"] ?: 650.0
                val ma = (m["ma"] ?: 0.95).coerceIn(0.05, 1.15)
                val vLlSpwm = 0.61237 * ma.coerceAtMost(1.0) * vdc
                val vLlSvpwm = (ma / sqrt(2.0)) * vdc // SVPWM max linear = Vdc/sqrt(2) = 0.707*Vdc
                val vPhSvpwm = vLlSvpwm / sqrt(3.0)
                CalcOutput(
                    "SVPWM Vll = ${fmt(vLlSvpwm)} V | SPWM Vll = ${fmt(vLlSpwm)} V",
                    "SPWM: 0.612·ma·Vdc,  SVPWM: 0.707·ma·Vdc (15.5% higher)",
                    listOf("SVPWM Line-Line RMS = ${fmt(vLlSvpwm)} V (Phase ${fmt(vPhSvpwm)} V)", "Sinusoidal PWM Line-Line RMS = ${fmt(vLlSpwm)} V")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "pfc_stage_calc", "Active PFC Boost Stage Design", "Power Electronics",
            listOf(
                CalcInputField("pOutW", "Output Power", "W", 1000.0),
                CalcInputField("vacMin", "Min AC Line Vrms", "V", 85.0),
                CalcInputField("vBus", "DC Bus Vout", "V", 400.0),
                CalcInputField("fswKhz", "f_sw", "kHz", 65.0)
            ),
            { m ->
                val p = (m["pOutW"] ?: 1000.0).coerceAtLeast(10.0)
                val vac = (m["vacMin"] ?: 85.0).coerceAtLeast(20.0)
                val vBus = (m["vBus"] ?: 400.0).coerceAtLeast(vac * 1.5)
                val fsw = ((m["fswKhz"] ?: 65.0) * 1000.0).coerceAtLeast(1000.0)
                val vPkMin = vac * sqrt(2.0)
                val iPkIn = (p / 0.95) * sqrt(2.0) / vac
                val dPeak = 1.0 - (vPkMin / vBus)
                val lUh = ((vPkMin * dPeak) / (fsw * 0.25 * iPkIn)) * 1e6
                val cBulkUf = ((2.0 * p * 0.020) / (vBus * vBus - (vBus * 0.85).pow(2))) * 1e6
                CalcOutput(
                    "L_pfc = ${fmt(lUh)} µH | C_bus ≥ ${fmt(cBulkUf)} µF (20ms hold)",
                    "I_in_pk = √2·P/(η·Vac_min),  L = Vpk·D/(fsw·ΔI)",
                    listOf("Peak Line Current = ${fmt(iPkIn)} A, Max Duty @ Peak = ${fmt(dPeak * 100)}%", "Boost Inductor = ${fmt(lUh)} µH, Bulk Cap (20ms holdup) = ${fmt(cBulkUf)} µF")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "vfd_vf_calc", "VFD V/f Control & Motor Speed", "Power Electronics",
            listOf(
                CalcInputField("baseV", "Rated Voltage", "V", 400.0),
                CalcInputField("baseHz", "Base Freq", "Hz", 50.0),
                CalcInputField("targetHz", "Target Freq", "Hz", 35.0),
                CalcInputField("poles", "Motor Poles", "", 4.0)
            ),
            { m ->
                val vBase = m["baseV"] ?: 400.0
                val fBase = (m["baseHz"] ?: 50.0).coerceAtLeast(1.0)
                val fTarget = (m["targetHz"] ?: 35.0).coerceAtLeast(0.5)
                val poles = (m["poles"] ?: 4.0).coerceAtLeast(2.0)
                val vfRatio = vBase / fBase
                val vOut = (vfRatio * fTarget).coerceAtMost(vBase)
                val syncRpm = (120.0 * fTarget) / poles
                val region = if (fTarget <= fBase) "Constant Torque" else "Field Weakening"
                CalcOutput(
                    "Vout = ${fmt(vOut)} V | Ns = ${fmt(syncRpm)} RPM ($region)",
                    "V/f = Vbase/fbase,  Ns = 120·f / Poles",
                    listOf("V/f Slope = ${fmt(vfRatio)} V/Hz -> Output ${fmt(vOut)} V", "Synchronous Speed Ns = ${fmt(syncRpm)} RPM ($region)")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "rectifier_ripple", "Rectifier Filter Cap & Ripple", "Power Electronics",
            listOf(
                CalcInputField("iLoad", "Load Current", "A", 2.0),
                CalcInputField("fLine", "Line Freq", "Hz", 50.0),
                CalcInputField("cUf", "Filter Cap", "µF", 2200.0),
                CalcInputField("fullWave", "1=Full, 0=Half", "", 1.0)
            ),
            { m ->
                val i = m["iLoad"] ?: 2.0
                val f = (m["fLine"] ?: 50.0).coerceAtLeast(1.0)
                val cF = ((m["cUf"] ?: 2200.0) * 1e-6).coerceAtLeast(1e-9)
                val fRipple = if ((m["fullWave"] ?: 1.0) >= 0.5) 2.0 * f else f
                val vRipplePp = i / (fRipple * cF)
                val vRippleRms = vRipplePp / (2.0 * sqrt(3.0))
                CalcOutput(
                    "V_ripple(pp) = ${fmt(vRipplePp)} V | RMS = ${fmt(vRippleRms)} V",
                    "ΔVpp ≈ I_load / (f_ripple · C)",
                    listOf("Ripple Frequency = ${fmt(fRipple)} Hz", "Peak-to-Peak Ripple = ${fmt(vRipplePp)} Vpp, RMS = ${fmt(vRippleRms)} Vrms")
                )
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
        ),
        EngineeringCalculatorSpec(
            "bess_energy_sizing", "BESS Energy & Battery Bank Sizing", "Power Systems",
            listOf(
                CalcInputField("loadKw", "Load Power", "kW", 500.0),
                CalcInputField("hours", "Backup Hours", "h", 4.0),
                CalcInputField("dod", "DoD %", "%", 90.0),
                CalcInputField("rte", "Round-Trip Eff %", "%", 88.0),
                CalcInputField("dcV", "DC Bus Voltage", "V", 1500.0)
            ),
            { m ->
                val kw = (m["loadKw"] ?: 500.0).coerceAtLeast(1.0)
                val hrs = (m["hours"] ?: 4.0).coerceAtLeast(0.25)
                val dod = ((m["dod"] ?: 90.0) / 100.0).coerceIn(0.2, 1.0)
                val rte = ((m["rte"] ?: 88.0) / 100.0).coerceIn(0.4, 1.0)
                val dcV = (m["dcV"] ?: 1500.0).coerceAtLeast(48.0)
                val usable = kw * hrs
                val gross = usable / (dod * sqrt(rte))
                val bankAh = (gross * 1000.0) / dcV
                val iDcMax = (kw * 1000.0) / (dcV * 0.97)
                CalcOutput(
                    "Gross = ${fmt(gross)} kWh | Bank = ${fmt(bankAh)} Ah",
                    "E_gross = (P · t) / (DoD · √RTE),  Ah = Wh / Vdc",
                    listOf("Usable = ${fmt(usable)} kWh -> Gross Installed = ${fmt(gross)} kWh", "Battery Bank @ ${dcV.toInt()}V = ${fmt(bankAh)} Ah, Max DC = ${fmt(iDcMax)} A")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "bess_pcs_xfmr_sizing", "BESS PCS & Step-Up Transformer", "Power Systems",
            listOf(
                CalcInputField("pcsKw", "PCS Active Power", "kW", 1000.0),
                CalcInputField("pf", "PCS Power Factor", "", 0.9),
                CalcInputField("vLv", "LV Bus Vrms", "V", 400.0),
                CalcInputField("vHvKv", "MV Grid kV", "kV", 11.0),
                CalcInputField("zPct", "Xfmr %Z", "%", 5.0)
            ),
            { m ->
                val kw = (m["pcsKw"] ?: 1000.0).coerceAtLeast(1.0)
                val pf = (m["pf"] ?: 0.9).coerceIn(0.5, 1.0)
                val vLv = (m["vLv"] ?: 400.0).coerceAtLeast(100.0)
                val vHv = (m["vHvKv"] ?: 11.0).coerceAtLeast(0.4) * 1000.0
                val z = ((m["zPct"] ?: 5.0) / 100.0).coerceIn(0.01, 0.25)
                val pcsKva = (kw / pf) * 1.1
                val xfmrKva = pcsKva * 1.15
                val iLv = (xfmrKva * 1000.0) / (sqrt(3.0) * vLv)
                val iHv = (xfmrKva * 1000.0) / (sqrt(3.0) * vHv)
                val iscLvKa = (iLv / z) / 1000.0
                CalcOutput(
                    "PCS ≥ ${fmt(pcsKva)} kVA | Xfmr ≥ ${fmt(xfmrKva)} kVA",
                    "S_pcs = 1.1·P/PF,  S_tx = 1.15·S_pcs,  Isc = I_lv / Zpu",
                    listOf("PCS = ${fmt(pcsKva)} kVA, Recommended Transformer ≥ ${fmt(xfmrKva)} kVA", "LV Current = ${fmt(iLv)} A, HV Current = ${fmt(iHv)} A, LV Fault Isc = ${fmt(iscLvKa)} kA")
                )
            }
        ),
        EngineeringCalculatorSpec(
            "bbt_voltage_drop", "Busbar Trunking (BBT) Voltage Drop", "Power Systems",
            listOf(
                CalcInputField("currentA", "Load Current I", "A", 800.0),
                CalcInputField("lengthM", "Busway Length L", "m", 60.0),
                CalcInputField("voltageV", "Line Voltage V", "V", 400.0),
                CalcInputField("pf", "Power Factor", "", 0.85),
                CalcInputField("ratingA", "BBT Rating In", "A", 1600.0),
                CalcInputField("isAl", "0=Cu, 1=Aluminum", "", 0.0)
            ),
            { m ->
                val iLoad = (m["currentA"] ?: 800.0).coerceAtLeast(1.0)
                val lenM = (m["lengthM"] ?: 60.0).coerceAtLeast(1.0)
                val vLine = (m["voltageV"] ?: 400.0).coerceAtLeast(100.0)
                val pf = (m["pf"] ?: 0.85).coerceIn(0.1, 1.0)
                val ratingA = (m["ratingA"] ?: 1600.0).coerceAtLeast(100.0)
                val isAl = (m["isAl"] ?: 0.0) >= 0.5
                val baseRPerKm = if (isAl) 0.044 else 0.028
                val rPerM = (baseRPerKm * (1600.0 / ratingA)) / 1000.0
                val xPerM = 0.016 / 1000.0
                val sinPhi = sqrt((1.0 - pf * pf).coerceAtLeast(0.0))
                val dv = sqrt(3.0) * iLoad * lenM * (rPerM * pf + xPerM * sinPhi)
                val dvPct = (dv / vLine) * 100.0
                val lossKw = (3.0 * iLoad * iLoad * rPerM * lenM) / 1000.0
                val matName = if (isAl) "Aluminum (Al)" else "Copper (Cu)"
                val loadPct = (iLoad / ratingA) * 100.0
                CalcOutput(
                    "ΔV = ${fmt(dv)} V (${fmt(dvPct)}%) | Loss = ${fmt(lossKw)} kW",
                    "ΔV₃φ = √3 · I · L · (R·cosφ + X·sinφ)",
                    listOf(
                        "$matName ${ratingA.toInt()}A BBT @ ${fmt(loadPct)}% loading",
                        "Voltage Drop = ${fmt(dv)} V (${fmt(dvPct)}%), I²R Heat Loss = ${fmt(lossKw)} kW"
                    )
                )
            }
        )
    ) + ElectricalConversionCalculators.all + CseNetworkingCalculators.all

    private fun fmt(v: Double): String = String.format("%.3f", v).trimEnd('0').trimEnd('.')
}
