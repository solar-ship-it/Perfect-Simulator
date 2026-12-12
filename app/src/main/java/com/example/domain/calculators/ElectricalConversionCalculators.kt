package com.example.domain.calculators

import kotlin.math.*

/**
 * Dedicated electrical conversion, power factor, voltage divider, Ohm's wheel,
 * and energy cost calculators (v5.6.9).
 */
object ElectricalConversionCalculators {

    private const val ELEMENTARY_CHARGE = 1.602176634e-19

    private fun fmt(v: Double): String {
        if (!v.isFinite()) return "0"
        val av = abs(v)
        return when {
            av == 0.0 -> "0"
            av < 1e-4 || av >= 1e7 -> String.format("%.4e", v)
            else -> String.format("%.4f", v).trimEnd('0').trimEnd('.')
        }
    }

    private fun phaseFactor(phase: Double): Double = if (phase.roundToInt() == 3) sqrt(3.0) else 1.0

    private fun effectivePf(phase: Double, pf: Double): Double =
        if (phase.roundToInt() == 1) 1.0 else pf.coerceIn(0.05, 1.0)

    private fun phaseLabel(phase: Double): String = when (phase.roundToInt()) {
        1 -> "DC"
        3 -> "3φ AC (L-L)"
        else -> "1φ AC"
    }

    val all: List<EngineeringCalculatorSpec> = listOf(
        // 1. Amps to kW
        EngineeringCalculatorSpec(
            "amps_to_kw", "Amps to kW Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("i", "Current (I)", "A", 20.0),
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("pf", "Power Factor", "", 0.9),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val i = (m["i"] ?: 20.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 230.0).coerceAtLeast(0.0)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 0.9)
                val k = phaseFactor(ph)
                val kw = (k * v * i * pf) / 1000.0
                CalcOutput(
                    "P = ${fmt(kw)} kW (${fmt(kw * 1000.0)} W)",
                    "DC: P(kW)=V·I/1000 | 1φ: V·I·PF/1000 | 3φ: √3·V·I·PF/1000",
                    listOf("${phaseLabel(ph)}: ${fmt(k)} × $v V × $i A × $pf / 1000 = ${fmt(kw)} kW")
                )
            }
        ),
        // 2. Amps to kVA
        EngineeringCalculatorSpec(
            "amps_to_kva", "Amps to kVA Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("i", "Current (I)", "A", 50.0),
                CalcInputField("v", "Voltage (V)", "V", 400.0),
                CalcInputField("phase", "2=1φ, 3=3φ", "", 3.0)
            ),
            { m ->
                val i = (m["i"] ?: 50.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 400.0).coerceAtLeast(0.0)
                val ph = if ((m["phase"] ?: 3.0).roundToInt() == 3) 3.0 else 2.0
                val k = phaseFactor(ph)
                val kva = (k * v * i) / 1000.0
                CalcOutput(
                    "S = ${fmt(kva)} kVA (${fmt(kva * 1000.0)} VA)",
                    "1φ: S(kVA)=V·I/1000 | 3φ: √3·V·I/1000",
                    listOf("${phaseLabel(ph)}: ${fmt(k)} × $v V × $i A / 1000 = ${fmt(kva)} kVA")
                )
            }
        ),
        // 3. Amps to VA
        EngineeringCalculatorSpec(
            "amps_to_va", "Amps to VA Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("i", "Current (I)", "A", 10.0),
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("phase", "2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val i = (m["i"] ?: 10.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 230.0).coerceAtLeast(0.0)
                val ph = if ((m["phase"] ?: 2.0).roundToInt() == 3) 3.0 else 2.0
                val k = phaseFactor(ph)
                val va = k * v * i
                CalcOutput(
                    "S = ${fmt(va)} VA (${fmt(va / 1000.0)} kVA)",
                    "1φ: S(VA)=V·I | 3φ: √3·V·I",
                    listOf("${phaseLabel(ph)}: ${fmt(k)} × $v V × $i A = ${fmt(va)} VA")
                )
            }
        ),
        // 4. Amps to Volts
        EngineeringCalculatorSpec(
            "amps_to_volts", "Amps to Volts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("i", "Current (I)", "A", 10.0),
                CalcInputField("w", "Power (W)", "W", 2300.0),
                CalcInputField("pf", "Power Factor", "", 1.0),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val i = (m["i"] ?: 10.0).coerceAtLeast(1e-6)
                val w = (m["w"] ?: 2300.0).coerceAtLeast(0.0)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 1.0)
                val k = phaseFactor(ph)
                val volts = w / (k * i * pf)
                CalcOutput(
                    "V = ${fmt(volts)} V",
                    "V = P(W) / (k · I · PF),  (Ohm's Law: V = I · R)",
                    listOf("${phaseLabel(ph)}: $w W / (${fmt(k)} × $i A × $pf) = ${fmt(volts)} V")
                )
            }
        ),
        // 5. Amps to Watts
        EngineeringCalculatorSpec(
            "amps_to_watts", "Amps to Watts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("i", "Current (I)", "A", 12.0),
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("pf", "Power Factor", "", 0.9),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val i = (m["i"] ?: 12.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 230.0).coerceAtLeast(0.0)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 0.9)
                val k = phaseFactor(ph)
                val watts = k * v * i * pf
                CalcOutput(
                    "P = ${fmt(watts)} W (${fmt(watts / 1000.0)} kW)",
                    "DC: P=V·I | 1φ: V·I·PF | 3φ: √3·V·I·PF",
                    listOf("${phaseLabel(ph)}: ${fmt(k)} × $v V × $i A × $pf = ${fmt(watts)} W")
                )
            }
        ),
        // 6. eV to Volts
        EngineeringCalculatorSpec(
            "ev_to_volts", "eV to Volts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("ev", "Energy (eV)", "eV", 500.0),
                CalcInputField("q", "Charge (e)", "e", 1.0)
            ),
            { m ->
                val ev = m["ev"] ?: 500.0
                val q = (m["q"] ?: 1.0).let { if (abs(it) < 1e-9) 1.0 else it }
                val volts = ev / q
                val joules = ev * ELEMENTARY_CHARGE
                CalcOutput(
                    "V = ${fmt(volts)} V",
                    "V = E(eV) / q(e)  [1 eV = 1.602×10⁻¹⁹ J]",
                    listOf("Potential V = $ev eV / $q e = ${fmt(volts)} V", "Equivalent Energy = ${fmt(joules)} J")
                )
            }
        ),
        // 7. Joules to Watts
        EngineeringCalculatorSpec(
            "joules_to_watts", "Joules to Watts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("j", "Energy (E)", "J", 3600.0),
                CalcInputField("t", "Time (t)", "s", 60.0)
            ),
            { m ->
                val j = m["j"] ?: 3600.0
                val t = (m["t"] ?: 60.0).coerceAtLeast(1e-6)
                val w = j / t
                CalcOutput(
                    "P = ${fmt(w)} W (${fmt(w / 1000.0)} kW)",
                    "P(W) = E(J) / t(s)",
                    listOf("$j J / $t s = ${fmt(w)} W")
                )
            }
        ),
        // 8. Joules to Volts
        EngineeringCalculatorSpec(
            "joules_to_volts", "Joules to Volts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("j", "Energy (E)", "J", 240.0),
                CalcInputField("q", "Charge (Q)", "C", 20.0)
            ),
            { m ->
                val j = m["j"] ?: 240.0
                val q = (m["q"] ?: 20.0).let { if (abs(it) < 1e-9) 1e-9 else it }
                val v = j / q
                CalcOutput(
                    "V = ${fmt(v)} V",
                    "V = E(J) / Q(C)",
                    listOf("$j J / $q C = ${fmt(v)} V")
                )
            }
        ),
        // 9. kVA to Amps
        EngineeringCalculatorSpec(
            "kva_to_amps", "kVA to Amps Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kva", "Apparent Power", "kVA", 100.0),
                CalcInputField("v", "Voltage (V)", "V", 400.0),
                CalcInputField("phase", "2=1φ, 3=3φ", "", 3.0)
            ),
            { m ->
                val kva = (m["kva"] ?: 100.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 400.0).coerceAtLeast(1e-3)
                val ph = if ((m["phase"] ?: 3.0).roundToInt() == 3) 3.0 else 2.0
                val k = phaseFactor(ph)
                val amps = (kva * 1000.0) / (k * v)
                CalcOutput(
                    "I = ${fmt(amps)} A",
                    "1φ: I = (1000·kVA)/V | 3φ: I = (1000·kVA)/(√3·V)",
                    listOf("${phaseLabel(ph)}: ($kva × 1000) / (${fmt(k)} × $v V) = ${fmt(amps)} A")
                )
            }
        ),
        // 10. kVA to Watts
        EngineeringCalculatorSpec(
            "kva_to_watts", "kVA to Watts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kva", "Apparent Power", "kVA", 10.0),
                CalcInputField("pf", "Power Factor", "", 0.85)
            ),
            { m ->
                val kva = (m["kva"] ?: 10.0).coerceAtLeast(0.0)
                val pf = (m["pf"] ?: 0.85).coerceIn(0.0, 1.0)
                val watts = kva * 1000.0 * pf
                CalcOutput(
                    "P = ${fmt(watts)} W (${fmt(watts / 1000.0)} kW)",
                    "P(W) = 1000 × S(kVA) × PF",
                    listOf("1000 × $kva kVA × $pf = ${fmt(watts)} W")
                )
            }
        ),
        // 11. kVA to kW
        EngineeringCalculatorSpec(
            "kva_to_kw", "kVA to kW Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kva", "Apparent Power", "kVA", 50.0),
                CalcInputField("pf", "Power Factor", "", 0.85)
            ),
            { m ->
                val kva = (m["kva"] ?: 50.0).coerceAtLeast(0.0)
                val pf = (m["pf"] ?: 0.85).coerceIn(0.0, 1.0)
                val kw = kva * pf
                val kvar = kva * sqrt((1.0 - pf * pf).coerceAtLeast(0.0))
                CalcOutput(
                    "P = ${fmt(kw)} kW (Q = ${fmt(kvar)} kVAr)",
                    "P(kW) = S(kVA) × PF",
                    listOf("$kva kVA × $pf = ${fmt(kw)} kW, Reactive Q = ${fmt(kvar)} kVAr")
                )
            }
        ),
        // 12. kVA to VA
        EngineeringCalculatorSpec(
            "kva_to_va", "kVA to VA Calculator", "Electrical Conversions",
            listOf(CalcInputField("kva", "Apparent Power", "kVA", 15.0)),
            { m ->
                val kva = m["kva"] ?: 15.0
                val va = kva * 1000.0
                CalcOutput("S = ${fmt(va)} VA", "S(VA) = S(kVA) × 1000", listOf("$kva kVA × 1000 = ${fmt(va)} VA"))
            }
        ),
        // 13. kW to Amps
        EngineeringCalculatorSpec(
            "kw_to_amps", "kW to Amps Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kw", "Active Power", "kW", 15.0),
                CalcInputField("v", "Voltage (V)", "V", 400.0),
                CalcInputField("pf", "Power Factor", "", 0.85),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 3.0)
            ),
            { m ->
                val kw = (m["kw"] ?: 15.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 400.0).coerceAtLeast(1e-3)
                val ph = m["phase"] ?: 3.0
                val pf = effectivePf(ph, m["pf"] ?: 0.85)
                val k = phaseFactor(ph)
                val amps = (kw * 1000.0) / (k * v * pf)
                CalcOutput(
                    "I = ${fmt(amps)} A",
                    "I = (1000·kW) / (k · V · PF)",
                    listOf("${phaseLabel(ph)}: ($kw × 1000) / (${fmt(k)} × $v V × $pf) = ${fmt(amps)} A")
                )
            }
        ),
        // 14. kW to kWh
        EngineeringCalculatorSpec(
            "kw_to_kwh", "kW to kWh Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kw", "Power (kW)", "kW", 5.0),
                CalcInputField("hrs", "Duration", "h", 6.0)
            ),
            { m ->
                val kw = (m["kw"] ?: 5.0).coerceAtLeast(0.0)
                val hrs = (m["hrs"] ?: 6.0).coerceAtLeast(0.0)
                val kwh = kw * hrs
                CalcOutput(
                    "E = ${fmt(kwh)} kWh (${fmt(kwh * 1000.0)} Wh)",
                    "E(kWh) = P(kW) × t(hours)",
                    listOf("$kw kW × $hrs h = ${fmt(kwh)} kWh")
                )
            }
        ),
        // 15. kW to VA
        EngineeringCalculatorSpec(
            "kw_to_va", "kW to VA Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kw", "Active Power", "kW", 4.0),
                CalcInputField("pf", "Power Factor", "", 0.85)
            ),
            { m ->
                val kw = (m["kw"] ?: 4.0).coerceAtLeast(0.0)
                val pf = (m["pf"] ?: 0.85).coerceIn(0.05, 1.0)
                val va = (kw * 1000.0) / pf
                CalcOutput(
                    "S = ${fmt(va)} VA (${fmt(va / 1000.0)} kVA)",
                    "S(VA) = (1000 × P(kW)) / PF",
                    listOf("(1000 × $kw kW) / $pf = ${fmt(va)} VA")
                )
            }
        ),
        // 16. kW to kVA
        EngineeringCalculatorSpec(
            "kw_to_kva", "kW to kVA Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kw", "Active Power", "kW", 40.0),
                CalcInputField("pf", "Power Factor", "", 0.8)
            ),
            { m ->
                val kw = (m["kw"] ?: 40.0).coerceAtLeast(0.0)
                val pf = (m["pf"] ?: 0.8).coerceIn(0.05, 1.0)
                val kva = kw / pf
                CalcOutput(
                    "S = ${fmt(kva)} kVA (${fmt(kva * 1000.0)} VA)",
                    "S(kVA) = P(kW) / PF",
                    listOf("$kw kW / $pf = ${fmt(kva)} kVA")
                )
            }
        ),
        // 17. kWh to kW
        EngineeringCalculatorSpec(
            "kwh_to_kw", "kWh to kW Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kwh", "Energy (kWh)", "kWh", 24.0),
                CalcInputField("hrs", "Duration", "h", 8.0)
            ),
            { m ->
                val kwh = (m["kwh"] ?: 24.0).coerceAtLeast(0.0)
                val hrs = (m["hrs"] ?: 8.0).coerceAtLeast(1e-6)
                val kw = kwh / hrs
                CalcOutput(
                    "P = ${fmt(kw)} kW (${fmt(kw * 1000.0)} W)",
                    "P(kW) = E(kWh) / t(hours)",
                    listOf("$kwh kWh / $hrs h = ${fmt(kw)} kW")
                )
            }
        ),
        // 18. kWh to Watts
        EngineeringCalculatorSpec(
            "kwh_to_watts", "kWh to Watts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("kwh", "Energy (kWh)", "kWh", 3.6),
                CalcInputField("hrs", "Duration", "h", 2.0)
            ),
            { m ->
                val kwh = (m["kwh"] ?: 3.6).coerceAtLeast(0.0)
                val hrs = (m["hrs"] ?: 2.0).coerceAtLeast(1e-6)
                val w = (kwh * 1000.0) / hrs
                CalcOutput(
                    "P = ${fmt(w)} W (${fmt(w / 1000.0)} kW)",
                    "P(W) = (1000 × E(kWh)) / t(hours)",
                    listOf("(1000 × $kwh kWh) / $hrs h = ${fmt(w)} W")
                )
            }
        ),
        // 19. mAh to Wh
        EngineeringCalculatorSpec(
            "mah_to_wh", "mAh to Wh Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("mah", "Capacity", "mAh", 5000.0),
                CalcInputField("v", "Battery Voltage", "V", 3.7)
            ),
            { m ->
                val mah = (m["mah"] ?: 5000.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 3.7).coerceAtLeast(0.0)
                val wh = (mah * v) / 1000.0
                CalcOutput(
                    "E = ${fmt(wh)} Wh (${fmt(wh * 3600.0)} J)",
                    "E(Wh) = (mAh × V) / 1000",
                    listOf("($mah mAh × $v V) / 1000 = ${fmt(wh)} Wh")
                )
            }
        ),
        // 20. VA to Amps
        EngineeringCalculatorSpec(
            "va_to_amps", "VA to Amps Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("va", "Apparent Power", "VA", 2300.0),
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("phase", "2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val va = (m["va"] ?: 2300.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 230.0).coerceAtLeast(1e-3)
                val ph = if ((m["phase"] ?: 2.0).roundToInt() == 3) 3.0 else 2.0
                val k = phaseFactor(ph)
                val amps = va / (k * v)
                CalcOutput(
                    "I = ${fmt(amps)} A",
                    "1φ: I = VA / V | 3φ: I = VA / (√3·V)",
                    listOf("${phaseLabel(ph)}: $va VA / (${fmt(k)} × $v V) = ${fmt(amps)} A")
                )
            }
        ),
        // 21. VA to Watts
        EngineeringCalculatorSpec(
            "va_to_watts", "VA to Watts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("va", "Apparent Power", "VA", 1500.0),
                CalcInputField("pf", "Power Factor", "", 0.85)
            ),
            { m ->
                val va = (m["va"] ?: 1500.0).coerceAtLeast(0.0)
                val pf = (m["pf"] ?: 0.85).coerceIn(0.0, 1.0)
                val w = va * pf
                CalcOutput(
                    "P = ${fmt(w)} W (${fmt(w / 1000.0)} kW)",
                    "P(W) = S(VA) × PF",
                    listOf("$va VA × $pf = ${fmt(w)} W")
                )
            }
        ),
        // 22. VA to kW
        EngineeringCalculatorSpec(
            "va_to_kw", "VA to kW Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("va", "Apparent Power", "VA", 5000.0),
                CalcInputField("pf", "Power Factor", "", 0.85)
            ),
            { m ->
                val va = (m["va"] ?: 5000.0).coerceAtLeast(0.0)
                val pf = (m["pf"] ?: 0.85).coerceIn(0.0, 1.0)
                val kw = (va * pf) / 1000.0
                CalcOutput(
                    "P = ${fmt(kw)} kW",
                    "P(kW) = (S(VA) × PF) / 1000",
                    listOf("($va VA × $pf) / 1000 = ${fmt(kw)} kW")
                )
            }
        ),
        // 23. VA to kVA
        EngineeringCalculatorSpec(
            "va_to_kva", "VA to kVA Calculator", "Electrical Conversions",
            listOf(CalcInputField("va", "Apparent Power", "VA", 2500.0)),
            { m ->
                val va = m["va"] ?: 2500.0
                val kva = va / 1000.0
                CalcOutput("S = ${fmt(kva)} kVA", "S(kVA) = S(VA) / 1000", listOf("$va VA / 1000 = ${fmt(kva)} kVA"))
            }
        ),
        // 24. Volts to Amps
        EngineeringCalculatorSpec(
            "volts_to_amps", "Volts to Amps Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("w", "Power (W)", "W", 1150.0),
                CalcInputField("pf", "Power Factor", "", 1.0),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val v = (m["v"] ?: 230.0).coerceAtLeast(1e-3)
                val w = (m["w"] ?: 1150.0).coerceAtLeast(0.0)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 1.0)
                val k = phaseFactor(ph)
                val amps = w / (k * v * pf)
                CalcOutput(
                    "I = ${fmt(amps)} A",
                    "I = P(W) / (k · V · PF)  [Ohm's Law: I = V / R]",
                    listOf("${phaseLabel(ph)}: $w W / (${fmt(k)} × $v V × $pf) = ${fmt(amps)} A")
                )
            }
        ),
        // 25. Volts to Watts
        EngineeringCalculatorSpec(
            "volts_to_watts", "Volts to Watts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("i", "Current (I)", "A", 5.0),
                CalcInputField("pf", "Power Factor", "", 1.0),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val v = (m["v"] ?: 230.0).coerceAtLeast(0.0)
                val i = (m["i"] ?: 5.0).coerceAtLeast(0.0)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 1.0)
                val k = phaseFactor(ph)
                val watts = k * v * i * pf
                CalcOutput(
                    "P = ${fmt(watts)} W",
                    "P(W) = k · V · I · PF",
                    listOf("${phaseLabel(ph)}: ${fmt(k)} × $v V × $i A × $pf = ${fmt(watts)} W")
                )
            }
        ),
        // 26. Volts to kW
        EngineeringCalculatorSpec(
            "volts_to_kw", "Volts to kW Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("v", "Voltage (V)", "V", 400.0),
                CalcInputField("i", "Current (I)", "A", 25.0),
                CalcInputField("pf", "Power Factor", "", 0.9),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 3.0)
            ),
            { m ->
                val v = (m["v"] ?: 400.0).coerceAtLeast(0.0)
                val i = (m["i"] ?: 25.0).coerceAtLeast(0.0)
                val ph = m["phase"] ?: 3.0
                val pf = effectivePf(ph, m["pf"] ?: 0.9)
                val k = phaseFactor(ph)
                val kw = (k * v * i * pf) / 1000.0
                CalcOutput(
                    "P = ${fmt(kw)} kW (${fmt(kw * 1000.0)} W)",
                    "P(kW) = (k · V · I · PF) / 1000",
                    listOf("${phaseLabel(ph)}: (${fmt(k)} × $v V × $i A × $pf) / 1000 = ${fmt(kw)} kW")
                )
            }
        ),
        // 27. Volts to Joules
        EngineeringCalculatorSpec(
            "volts_to_joules", "Volts to Joules Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("v", "Voltage (V)", "V", 12.0),
                CalcInputField("q", "Charge (Q)", "C", 10.0)
            ),
            { m ->
                val v = m["v"] ?: 12.0
                val q = m["q"] ?: 10.0
                val j = v * q
                CalcOutput(
                    "E = ${fmt(j)} J",
                    "E(J) = V × Q(C)",
                    listOf("$v V × $q C = ${fmt(j)} J")
                )
            }
        ),
        // 28. Volts to eV
        EngineeringCalculatorSpec(
            "volts_to_ev", "Volts to eV Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("v", "Voltage (V)", "V", 12.0),
                CalcInputField("q", "Charge (e)", "e", 1.0)
            ),
            { m ->
                val v = m["v"] ?: 12.0
                val q = m["q"] ?: 1.0
                val ev = v * q
                val joules = ev * ELEMENTARY_CHARGE
                CalcOutput(
                    "E = ${fmt(ev)} eV",
                    "E(eV) = V × q(e)",
                    listOf("$v V × $q e = ${fmt(ev)} eV", "Equivalent = ${fmt(joules)} J")
                )
            }
        ),
        // 29. Watts-Volts-Amps-Ohms (Ohm's Law Wheel)
        EngineeringCalculatorSpec(
            "watts_volts_amps_ohms", "Watts-Volts-Amps-Ohms Calculator", "DC & Basics",
            listOf(
                CalcInputField("v", "Voltage (V, 0=solve)", "V", 12.0),
                CalcInputField("i", "Current (I, 0=solve)", "A", 0.0),
                CalcInputField("r", "Resistance (R, 0=solve)", "Ω", 6.0),
                CalcInputField("p", "Power (P, 0=solve)", "W", 0.0)
            ),
            { m ->
                val vIn = (m["v"] ?: 0.0).coerceAtLeast(0.0)
                val iIn = (m["i"] ?: 0.0).coerceAtLeast(0.0)
                val rIn = (m["r"] ?: 0.0).coerceAtLeast(0.0)
                val pIn = (m["p"] ?: 0.0).coerceAtLeast(0.0)

                val solved = when {
                    vIn > 0 && iIn > 0 -> listOf(vIn, iIn, vIn / iIn, vIn * iIn, 1.0)
                    vIn > 0 && rIn > 0 -> listOf(vIn, vIn / rIn, rIn, (vIn * vIn) / rIn, 2.0)
                    vIn > 0 && pIn > 0 -> listOf(vIn, pIn / vIn, (vIn * vIn) / pIn, pIn, 3.0)
                    iIn > 0 && rIn > 0 -> listOf(iIn * rIn, iIn, rIn, iIn * iIn * rIn, 4.0)
                    iIn > 0 && pIn > 0 -> listOf(pIn / iIn, iIn, pIn / (iIn * iIn), pIn, 5.0)
                    rIn > 0 && pIn > 0 -> listOf(sqrt(pIn * rIn), sqrt(pIn / rIn), rIn, pIn, 6.0)
                    else -> emptyList()
                }
                if (solved.isEmpty()) {
                    CalcOutput(
                        "Enter any 2 non-zero values",
                        "V = I·R,  P = V·I = I²R = V²/R",
                        listOf("Provide any 2 of Voltage (V), Current (I), Resistance (R), or Power (W) and leave the other 2 as 0.")
                    )
                } else {
                    val v = solved[0]; val i = solved[1]; val r = solved[2]; val p = solved[3]
                    CalcOutput(
                        "V=${fmt(v)}V | I=${fmt(i)}A | R=${fmt(r)}Ω | P=${fmt(p)}W",
                        "V = I·R = √(P·R) = P/I,  P = V·I = I²R = V²/R",
                        listOf(
                            "Voltage V = ${fmt(v)} V, Current I = ${fmt(i)} A",
                            "Resistance R = ${fmt(r)} Ω, Power P = ${fmt(p)} W"
                        )
                    )
                }
            }
        ),
        // 30. Watts to Amps
        EngineeringCalculatorSpec(
            "watts_to_amps", "Watts to Amps Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("w", "Power (W)", "W", 2200.0),
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("pf", "Power Factor", "", 0.9),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val w = (m["w"] ?: 2200.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 230.0).coerceAtLeast(1e-3)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 0.9)
                val k = phaseFactor(ph)
                val amps = w / (k * v * pf)
                CalcOutput(
                    "I = ${fmt(amps)} A",
                    "I = P(W) / (k · V · PF)",
                    listOf("${phaseLabel(ph)}: $w W / (${fmt(k)} × $v V × $pf) = ${fmt(amps)} A")
                )
            }
        ),
        // 31. Watts to Joules
        EngineeringCalculatorSpec(
            "watts_to_joules", "Watts to Joules Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("w", "Power (W)", "W", 100.0),
                CalcInputField("t", "Time (s)", "s", 60.0)
            ),
            { m ->
                val w = (m["w"] ?: 100.0).coerceAtLeast(0.0)
                val t = (m["t"] ?: 60.0).coerceAtLeast(0.0)
                val j = w * t
                CalcOutput(
                    "E = ${fmt(j)} J (${fmt(j / 1000.0)} kJ)",
                    "E(J) = P(W) × t(s)",
                    listOf("$w W × $t s = ${fmt(j)} J")
                )
            }
        ),
        // 32. Watts to kWh
        EngineeringCalculatorSpec(
            "watts_to_kwh", "Watts to kWh Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("w", "Power (W)", "W", 1500.0),
                CalcInputField("hrs", "Time (hours)", "h", 5.0)
            ),
            { m ->
                val w = (m["w"] ?: 1500.0).coerceAtLeast(0.0)
                val hrs = (m["hrs"] ?: 5.0).coerceAtLeast(0.0)
                val kwh = (w * hrs) / 1000.0
                CalcOutput(
                    "E = ${fmt(kwh)} kWh (${fmt(w * hrs)} Wh)",
                    "E(kWh) = (P(W) × t(h)) / 1000",
                    listOf("($w W × $hrs h) / 1000 = ${fmt(kwh)} kWh")
                )
            }
        ),
        // 33. Watts to Volts
        EngineeringCalculatorSpec(
            "watts_to_volts", "Watts to Volts Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("w", "Power (W)", "W", 1200.0),
                CalcInputField("i", "Current (I)", "A", 10.0),
                CalcInputField("pf", "Power Factor", "", 1.0),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val w = (m["w"] ?: 1200.0).coerceAtLeast(0.0)
                val i = (m["i"] ?: 10.0).coerceAtLeast(1e-6)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 1.0)
                val k = phaseFactor(ph)
                val volts = w / (k * i * pf)
                CalcOutput(
                    "V = ${fmt(volts)} V",
                    "V = P(W) / (k · I · PF)",
                    listOf("${phaseLabel(ph)}: $w W / (${fmt(k)} × $i A × $pf) = ${fmt(volts)} V")
                )
            }
        ),
        // 34. Watts to VA
        EngineeringCalculatorSpec(
            "watts_to_va", "Watts to VA Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("w", "Active Power", "W", 1000.0),
                CalcInputField("pf", "Power Factor", "", 0.85)
            ),
            { m ->
                val w = (m["w"] ?: 1000.0).coerceAtLeast(0.0)
                val pf = (m["pf"] ?: 0.85).coerceIn(0.05, 1.0)
                val va = w / pf
                CalcOutput(
                    "S = ${fmt(va)} VA (${fmt(va / 1000.0)} kVA)",
                    "S(VA) = P(W) / PF",
                    listOf("$w W / $pf = ${fmt(va)} VA")
                )
            }
        ),
        // 35. Watts to mAh
        EngineeringCalculatorSpec(
            "watts_to_mah", "Watts to mAh Calculator", "Electrical Conversions",
            listOf(
                CalcInputField("w", "Load Power", "W", 10.0),
                CalcInputField("hrs", "Duration", "h", 3.0),
                CalcInputField("v", "Battery Voltage", "V", 3.7)
            ),
            { m ->
                val w = (m["w"] ?: 10.0).coerceAtLeast(0.0)
                val hrs = (m["hrs"] ?: 3.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 3.7).coerceAtLeast(0.1)
                val wh = w * hrs
                val mah = (wh * 1000.0) / v
                CalcOutput(
                    "Q = ${fmt(mah)} mAh (${fmt(mah / 1000.0)} Ah)",
                    "mAh = (P(W) × t(h) × 1000) / V",
                    listOf("Energy = ${fmt(wh)} Wh", "($wh Wh × 1000) / $v V = ${fmt(mah)} mAh")
                )
            }
        ),
        // 36. Power Factor Calculator
        EngineeringCalculatorSpec(
            "power_factor_calc", "Power Factor Calculator", "Power Systems",
            listOf(
                CalcInputField("pW", "Active Power P", "W", 8500.0),
                CalcInputField("v", "Voltage (V)", "V", 400.0),
                CalcInputField("i", "Current (I)", "A", 14.5),
                CalcInputField("phase", "2=1φ, 3=3φ", "", 3.0)
            ),
            { m ->
                val p = (m["pW"] ?: 8500.0).coerceAtLeast(0.0)
                val v = (m["v"] ?: 400.0).coerceAtLeast(1e-3)
                val i = (m["i"] ?: 14.5).coerceAtLeast(1e-6)
                val ph = if ((m["phase"] ?: 3.0).roundToInt() == 3) 3.0 else 2.0
                val s = phaseFactor(ph) * v * i
                val pf = (p / s).coerceIn(0.0, 1.0)
                val angleDeg = acos(pf) * 180.0 / PI
                val q = sqrt((s * s - p * p).coerceAtLeast(0.0))
                CalcOutput(
                    "PF = ${fmt(pf)} (φ = ${fmt(angleDeg)}°)",
                    "PF = P / S,  S = k·V·I,  Q = √(S² - P²)",
                    listOf("Apparent S = ${fmt(s)} VA (${fmt(s / 1000.0)} kVA)", "PF = ${fmt(pf)}, Phase Angle = ${fmt(angleDeg)}°, Reactive Q = ${fmt(q)} VAr")
                )
            }
        ),
        // 37. Voltage Divider Calculator
        EngineeringCalculatorSpec(
            "voltage_divider", "Voltage Divider Calculator", "DC & Basics",
            listOf(
                CalcInputField("vin", "Input Vin", "V", 12.0),
                CalcInputField("r1", "Top R1", "Ω", 10000.0),
                CalcInputField("r2", "Bottom R2", "Ω", 4700.0)
            ),
            { m ->
                val vin = m["vin"] ?: 12.0
                val r1 = (m["r1"] ?: 10000.0).coerceAtLeast(0.0)
                val r2 = (m["r2"] ?: 4700.0).coerceAtLeast(0.0)
                val rTot = (r1 + r2).coerceAtLeast(1e-6)
                val vout = vin * (r2 / rTot)
                val iMa = (vin / rTot) * 1000.0
                CalcOutput(
                    "Vout = ${fmt(vout)} V (Ratio ${fmt(r2 / rTot)})",
                    "Vout = Vin × R2 / (R1 + R2)",
                    listOf("Vout = $vin × $r2 / (${fmt(rTot)}) = ${fmt(vout)} V", "Divider Current = ${fmt(iMa)} mA")
                )
            }
        ),
        // 38. Power Calculator (DC / 1φ / 3φ)
        EngineeringCalculatorSpec(
            "power_calc", "Power Calculator (DC / 1φ / 3φ)", "Power Systems",
            listOf(
                CalcInputField("v", "Voltage (V)", "V", 230.0),
                CalcInputField("i", "Current (I)", "A", 16.0),
                CalcInputField("pf", "Power Factor", "", 0.9),
                CalcInputField("phase", "1=DC, 2=1φ, 3=3φ", "", 2.0)
            ),
            { m ->
                val v = (m["v"] ?: 230.0).coerceAtLeast(0.0)
                val i = (m["i"] ?: 16.0).coerceAtLeast(0.0)
                val ph = m["phase"] ?: 2.0
                val pf = effectivePf(ph, m["pf"] ?: 0.9)
                val k = phaseFactor(ph)
                val s = k * v * i
                val p = s * pf
                val q = sqrt((s * s - p * p).coerceAtLeast(0.0))
                CalcOutput(
                    "P = ${fmt(p)} W (${fmt(p / 1000.0)} kW) | S = ${fmt(s)} VA",
                    "P = k·V·I·PF,  S = k·V·I,  Q = S·sinφ",
                    listOf("${phaseLabel(ph)}: Active P = ${fmt(p)} W, Apparent S = ${fmt(s)} VA, Reactive Q = ${fmt(q)} VAr")
                )
            }
        ),
        // 39. Energy Cost Calculator
        EngineeringCalculatorSpec(
            "energy_cost_calc", "Energy Cost Calculator", "Cost & Efficiency",
            listOf(
                CalcInputField("watts", "Power (W)", "W", 1500.0),
                CalcInputField("hrsDay", "Hours / Day", "h/d", 6.0),
                CalcInputField("days", "Days", "d", 30.0),
                CalcInputField("rate", "Tariff Rate", "৳/kWh", 8.5)
            ),
            { m ->
                val cur = com.example.domain.model.AppCurrency.fromOrdinalOrNull(m["currencyOrdinal"]?.toInt())
                    ?: com.example.domain.model.AppCurrency.BDT
                val w = (m["watts"] ?: 1500.0).coerceAtLeast(0.0)
                val hrs = (m["hrsDay"] ?: 6.0).coerceAtLeast(0.0)
                val days = (m["days"] ?: 30.0).coerceAtLeast(0.0)
                val rate = (m["rate"] ?: cur.defaultTariffPerKwh).coerceAtLeast(0.0)
                val dailyKwh = (w * hrs) / 1000.0
                val totalKwh = dailyKwh * days
                val totalCost = totalKwh * rate
                CalcOutput(
                    "Cost = ${cur.prefixSymbol}${fmt(totalCost)} ${cur.code} (${fmt(totalKwh)} kWh)",
                    "Cost = (W · h/day · days / 1000) × Tariff (${cur.code})",
                    listOf(
                        "Daily Energy = ${fmt(dailyKwh)} kWh (${cur.prefixSymbol}${fmt(dailyKwh * rate)}/day)",
                        "Total for ${days.toInt()} days = ${fmt(totalKwh)} kWh = ${cur.prefixSymbol}${fmt(totalCost)} ${cur.code}"
                    )
                )
            }
        )
    )
}
