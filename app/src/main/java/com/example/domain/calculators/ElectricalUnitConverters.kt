package com.example.domain.calculators

import kotlin.math.*

data class UnitDef(
    val id: String,
    val symbol: String,
    val name: String,
    val toBase: (Double) -> Double,
    val fromBase: (Double) -> Double
) {
    companion object {
        fun linear(id: String, symbol: String, name: String, factorToBase: Double): UnitDef =
            UnitDef(
                id = id,
                symbol = symbol,
                name = name,
                toBase = { v -> v * factorToBase },
                fromBase = { b -> b / factorToBase }
            )
    }
}

data class UnitCategorySpec(
    val id: String,
    val title: String,
    val baseUnitSymbol: String,
    val description: String,
    val units: List<UnitDef>
) {
    fun convert(value: Double, fromUnitId: String, toUnitId: String): Double {
        val from = units.firstOrNull { it.id == fromUnitId } ?: units.first()
        val to = units.firstOrNull { it.id == toUnitId } ?: units.first()
        val base = from.toBase(value)
        return to.fromBase(base)
    }

    fun convertToAll(value: Double, fromUnitId: String): List<Pair<UnitDef, Double>> {
        val from = units.firstOrNull { it.id == fromUnitId } ?: units.first()
        val base = from.toBase(value)
        return units.map { u -> u to u.fromBase(base) }
    }
}

data class WireGaugeEntry(
    val awgLabel: String,
    val areaMm2: Double,
    val kcmil: Double,
    val ohmPerKmCu: Double,
    val ampacity75C: Int
)

enum class AcWaveformType(val label: String) {
    SINE("Sine Wave"),
    SQUARE("Square Wave (50%)"),
    TRIANGLE("Triangle / Sawtooth"),
    HALF_WAVE("Half-Wave Rectified Sine"),
    FULL_WAVE("Full-Wave Rectified Sine")
}

data class AcWaveformValues(
    val vRms: Double,
    val vPeak: Double,
    val vPp: Double,
    val vAvgDc: Double,
    val crestFactor: Double,
    val formFactor: Double
)

object ElectricalUnitConverters {

    val categories: List<UnitCategorySpec> = listOf(
        UnitCategorySpec(
            id = "voltage",
            title = "Voltage (EMF)",
            baseUnitSymbol = "V",
            description = "SI, metric prefix & CGS electric potential units",
            units = listOf(
                UnitDef.linear("v", "V", "Volt", 1.0),
                UnitDef.linear("mv", "mV", "Millivolt", 1e-3),
                UnitDef.linear("uv", "µV", "Microvolt", 1e-6),
                UnitDef.linear("nv", "nV", "Nanovolt", 1e-9),
                UnitDef.linear("kv", "kV", "Kilovolt", 1e3),
                UnitDef.linear("megv", "MV", "Megavolt", 1e6),
                UnitDef.linear("abv", "abV", "Abvolt (EMU)", 1e-8),
                UnitDef.linear("statv", "statV", "Statvolt (ESU)", 299.792458)
            )
        ),
        UnitCategorySpec(
            id = "current",
            title = "Current",
            baseUnitSymbol = "A",
            description = "Electric current from nanoamperes to mega-amperes",
            units = listOf(
                UnitDef.linear("a", "A", "Ampere", 1.0),
                UnitDef.linear("ma", "mA", "Milliampere", 1e-3),
                UnitDef.linear("ua", "µA", "Microampere", 1e-6),
                UnitDef.linear("na", "nA", "Nanoampere", 1e-9),
                UnitDef.linear("ka", "kA", "Kiloampere", 1e3),
                UnitDef.linear("mega", "MA", "Megaampere", 1e6),
                UnitDef.linear("aba", "abA", "Abampere (Biot)", 10.0),
                UnitDef.linear("stata", "statA", "Statampere", 3.33564e-10)
            )
        ),
        UnitCategorySpec(
            id = "resistance",
            title = "Resistance",
            baseUnitSymbol = "Ω",
            description = "Ohmic resistance across micro-ohm shunts to giga-ohm insulation",
            units = listOf(
                UnitDef.linear("ohm", "Ω", "Ohm", 1.0),
                UnitDef.linear("mohm", "mΩ", "Milliohm", 1e-3),
                UnitDef.linear("uohm", "µΩ", "Microohm", 1e-6),
                UnitDef.linear("kohm", "kΩ", "Kilohm", 1e3),
                UnitDef.linear("megohm", "MΩ", "Megohm", 1e6),
                UnitDef.linear("gohm", "GΩ", "Gigaohm", 1e9)
            )
        ),
        UnitCategorySpec(
            id = "conductance",
            title = "Conductance",
            baseUnitSymbol = "S",
            description = "Electrical conductance & admittance magnitude",
            units = listOf(
                UnitDef.linear("s", "S", "Siemens", 1.0),
                UnitDef.linear("ms", "mS", "Millisiemens", 1e-3),
                UnitDef.linear("us", "µS", "Microsiemens", 1e-6),
                UnitDef.linear("ns", "nS", "Nanosiemens", 1e-9),
                UnitDef.linear("ks", "kS", "Kilosiemens", 1e3),
                UnitDef.linear("mho", "℧", "Mho", 1.0)
            )
        ),
        UnitCategorySpec(
            id = "capacitance",
            title = "Capacitance",
            baseUnitSymbol = "F",
            description = "Capacitor values from femtofarads to supercapacitors",
            units = listOf(
                UnitDef.linear("f", "F", "Farad", 1.0),
                UnitDef.linear("mf", "mF", "Millifarad", 1e-3),
                UnitDef.linear("uf", "µF", "Microfarad", 1e-6),
                UnitDef.linear("nf", "nF", "Nanofarad", 1e-9),
                UnitDef.linear("pf", "pF", "Picofarad", 1e-12),
                UnitDef.linear("ff", "fF", "Femtofarad", 1e-15)
            )
        ),
        UnitCategorySpec(
            id = "inductance",
            title = "Inductance",
            baseUnitSymbol = "H",
            description = "Chokes, RF coils, and power transformer inductances",
            units = listOf(
                UnitDef.linear("h", "H", "Henry", 1.0),
                UnitDef.linear("mh", "mH", "Millihenry", 1e-3),
                UnitDef.linear("uh", "µH", "Microhenry", 1e-6),
                UnitDef.linear("nh", "nH", "Nanohenry", 1e-9),
                UnitDef.linear("ph", "pH", "Picohenry", 1e-12),
                UnitDef.linear("wba", "Wb/A", "Weber per Ampere", 1.0)
            )
        ),
        UnitCategorySpec(
            id = "power",
            title = "Power (W, HP, dBm)",
            baseUnitSymbol = "W",
            description = "Electrical, apparent/reactive scale, mechanical HP, BTU/h & RF dBm",
            units = listOf(
                UnitDef.linear("w", "W", "Watt (or VA / VAr)", 1.0),
                UnitDef.linear("mw", "mW", "Milliwatt", 1e-3),
                UnitDef.linear("uw", "µW", "Microwatt", 1e-6),
                UnitDef.linear("kw", "kW", "Kilowatt (or kVA / kVAr)", 1e3),
                UnitDef.linear("megw", "MW", "Megawatt (or MVA)", 1e6),
                UnitDef.linear("gw", "GW", "Gigawatt", 1e9),
                UnitDef.linear("hp_mech", "hp", "Horsepower (Mechanical)", 745.699872),
                UnitDef.linear("hp_metric", "PS", "Horsepower (Metric PS)", 735.49875),
                UnitDef.linear("btuh", "BTU/h", "BTU per hour", 0.29307107),
                UnitDef(
                    id = "dbm", symbol = "dBm", name = "Decibel-milliwatt",
                    toBase = { dbm -> 1e-3 * 10.0.pow(dbm / 10.0) },
                    fromBase = { w -> if (w > 1e-30) 10.0 * log10(w * 1000.0) else -300.0 }
                ),
                UnitDef(
                    id = "dbw", symbol = "dBW", name = "Decibel-watt",
                    toBase = { dbw -> 10.0.pow(dbw / 10.0) },
                    fromBase = { w -> if (w > 1e-30) 10.0 * log10(w) else -300.0 }
                )
            )
        ),
        UnitCategorySpec(
            id = "energy",
            title = "Energy & Work",
            baseUnitSymbol = "J",
            description = "Joules, Watt-hours, utility kWh/MWh, thermal & eV",
            units = listOf(
                UnitDef.linear("j", "J", "Joule (W·s)", 1.0),
                UnitDef.linear("kj", "kJ", "Kilojoule", 1e3),
                UnitDef.linear("mj", "MJ", "Megajoule", 1e6),
                UnitDef.linear("wh", "Wh", "Watt-hour", 3600.0),
                UnitDef.linear("mwh_small", "mWh", "Milliwatt-hour", 3.6),
                UnitDef.linear("kwh", "kWh", "Kilowatt-hour", 3.6e6),
                UnitDef.linear("mwh", "MWh", "Megawatt-hour", 3.6e9),
                UnitDef.linear("gwh", "GWh", "Gigawatt-hour", 3.6e12),
                UnitDef.linear("btu", "BTU", "British Thermal Unit", 1055.05585),
                UnitDef.linear("kcal", "kcal", "Kilocalorie", 4184.0),
                UnitDef.linear("ev", "eV", "Electronvolt", 1.602176634e-19)
            )
        ),
        UnitCategorySpec(
            id = "charge",
            title = "Charge & Battery Ah",
            baseUnitSymbol = "C",
            description = "Coulombs, Ampere-hours, milliamp-hours & Faradays",
            units = listOf(
                UnitDef.linear("c", "C", "Coulomb (A·s)", 1.0),
                UnitDef.linear("mc", "mC", "Millicoulomb", 1e-3),
                UnitDef.linear("uc", "µC", "Microcoulomb", 1e-6),
                UnitDef.linear("nc", "nC", "Nanocoulomb", 1e-9),
                UnitDef.linear("pc", "pC", "Picocoulomb", 1e-12),
                UnitDef.linear("ah", "Ah", "Ampere-hour", 3600.0),
                UnitDef.linear("mah", "mAh", "Milliampere-hour", 3.6),
                UnitDef.linear("faraday", "F (ch)", "Faraday Constant", 96485.33212)
            )
        ),
        UnitCategorySpec(
            id = "frequency",
            title = "Frequency & Speed",
            baseUnitSymbol = "Hz",
            description = "Hertz, radians per second (ω = 2πf) & mechanical RPM",
            units = listOf(
                UnitDef.linear("hz", "Hz", "Hertz", 1.0),
                UnitDef.linear("mhz_low", "mHz", "Millihertz", 1e-3),
                UnitDef.linear("khz", "kHz", "Kilohertz", 1e3),
                UnitDef.linear("mhz", "MHz", "Megahertz", 1e6),
                UnitDef.linear("ghz", "GHz", "Gigahertz", 1e9),
                UnitDef.linear("rads", "rad/s", "Radians per second", 1.0 / (2.0 * PI)),
                UnitDef.linear("rpm", "RPM", "Revolutions per min (2-pole)", 1.0 / 60.0)
            )
        ),
        UnitCategorySpec(
            id = "mag_flux",
            title = "Magnetic Flux",
            baseUnitSymbol = "Wb",
            description = "Webers & Maxwells for transformer core flux",
            units = listOf(
                UnitDef.linear("wb", "Wb", "Weber (V·s)", 1.0),
                UnitDef.linear("mwb", "mWb", "Milliweber", 1e-3),
                UnitDef.linear("uwb", "µWb", "Microweber", 1e-6),
                UnitDef.linear("nwb", "nWb", "Nanoweber", 1e-9),
                UnitDef.linear("mx", "Mx", "Maxwell", 1e-8)
            )
        ),
        UnitCategorySpec(
            id = "mag_density",
            title = "Flux Density (B)",
            baseUnitSymbol = "T",
            description = "Tesla & Gauss magnetic core saturation density",
            units = listOf(
                UnitDef.linear("t", "T", "Tesla (Wb/m²)", 1.0),
                UnitDef.linear("mt", "mT", "Millitesla", 1e-3),
                UnitDef.linear("ut", "µT", "Microtesla", 1e-6),
                UnitDef.linear("nt", "nT", "Nanotesla", 1e-9),
                UnitDef.linear("g", "G", "Gauss", 1e-4),
                UnitDef.linear("kg", "kG", "Kilogauss", 0.1)
            )
        ),
        UnitCategorySpec(
            id = "mag_field",
            title = "Magnetic Field (H)",
            baseUnitSymbol = "A/m",
            description = "Magnetizing field intensity in SI & CGS",
            units = listOf(
                UnitDef.linear("am", "A/m", "Ampere-turn per meter", 1.0),
                UnitDef.linear("kam", "kA/m", "Kiloampere per meter", 1e3),
                UnitDef.linear("acm", "A/cm", "Ampere per cm", 100.0),
                UnitDef.linear("oe", "Oe", "Oersted", 1000.0 / (4.0 * PI))
            )
        ),
        UnitCategorySpec(
            id = "elec_field",
            title = "Electric Field (E)",
            baseUnitSymbol = "V/m",
            description = "Dielectric breakdown & electric field intensity",
            units = listOf(
                UnitDef.linear("vm", "V/m", "Volt per meter", 1.0),
                UnitDef.linear("kvm", "kV/m", "Kilovolt per meter", 1e3),
                UnitDef.linear("vcm", "V/cm", "Volt per centimeter", 100.0),
                UnitDef.linear("vmm", "V/mm", "Volt per millimeter", 1000.0),
                UnitDef.linear("kvmm", "kV/mm", "Kilovolt per millimeter", 1e6)
            )
        ),
        UnitCategorySpec(
            id = "torque",
            title = "Motor Torque",
            baseUnitSymbol = "N·m",
            description = "Electromechanical shaft torque units",
            units = listOf(
                UnitDef.linear("nm", "N·m", "Newton-meter", 1.0),
                UnitDef.linear("mnm", "mN·m", "Millinewton-meter", 1e-3),
                UnitDef.linear("knm", "kN·m", "Kilonewton-meter", 1e3),
                UnitDef.linear("lbft", "lb·ft", "Pound-foot", 1.35581795),
                UnitDef.linear("lbin", "lb·in", "Pound-inch", 0.11298483),
                UnitDef.linear("kgfcm", "kgf·cm", "Kilogram-force cm", 0.0980665),
                UnitDef.linear("ozin", "oz·in", "Ounce-inch", 0.00706155)
            )
        ),
        UnitCategorySpec(
            id = "temperature",
            title = "Temperature",
            baseUnitSymbol = "°C",
            description = "Thermal junction, ambient & winding temperature",
            units = listOf(
                UnitDef("c", "°C", "Celsius", { it }, { it }),
                UnitDef("f", "°F", "Fahrenheit", { (it - 32.0) * 5.0 / 9.0 }, { it * 9.0 / 5.0 + 32.0 }),
                UnitDef("k", "K", "Kelvin", { it - 273.15 }, { it + 273.15 })
            )
        ),
        UnitCategorySpec(
            id = "data_storage_dec",
            title = "Data Storage (SI Decimal)",
            baseUnitSymbol = "B",
            description = "Bits, bytes & decimal storage sizes (base 1000)",
            units = listOf(
                UnitDef.linear("bit", "b", "Bit", 0.125),
                UnitDef.linear("byte", "B", "Byte", 1.0),
                UnitDef.linear("kb", "KB", "Kilobyte (10³)", 1e3),
                UnitDef.linear("mb", "MB", "Megabyte (10⁶)", 1e6),
                UnitDef.linear("gb", "GB", "Gigabyte (10⁹)", 1e9),
                UnitDef.linear("tb", "TB", "Terabyte (10¹²)", 1e12),
                UnitDef.linear("pb", "PB", "Petabyte (10¹⁵)", 1e15),
                UnitDef.linear("eb", "EB", "Exabyte (10¹⁸)", 1e18)
            )
        ),
        UnitCategorySpec(
            id = "data_storage_bin",
            title = "Data Storage (IEC Binary)",
            baseUnitSymbol = "B",
            description = "Binary memory & OS file sizes (base 1024)",
            units = listOf(
                UnitDef.linear("bit", "b", "Bit", 0.125),
                UnitDef.linear("byte", "B", "Byte", 1.0),
                UnitDef.linear("kib", "KiB", "Kibibyte (2¹⁰)", 1024.0),
                UnitDef.linear("mib", "MiB", "Mebibyte (2²⁰)", 1048576.0),
                UnitDef.linear("gib", "GiB", "Gibibyte (2³⁰)", 1073741824.0),
                UnitDef.linear("tib", "TiB", "Tebibyte (2⁴⁰)", 1099511627776.0),
                UnitDef.linear("pib", "PiB", "Pebibyte (2⁵⁰)", 1125899906842624.0),
                UnitDef.linear("eib", "EiB", "Exbibyte (2⁶⁰)", 1152921504606846976.0)
            )
        ),
        UnitCategorySpec(
            id = "network_bandwidth",
            title = "Network Bandwidth & Bitrate",
            baseUnitSymbol = "bps",
            description = "Throughput across bits/sec and bytes/sec",
            units = listOf(
                UnitDef.linear("bps", "bps", "Bits per second", 1.0),
                UnitDef.linear("kbps", "kbps", "Kilobits/sec", 1e3),
                UnitDef.linear("mbps", "Mbps", "Megabits/sec", 1e6),
                UnitDef.linear("gbps", "Gbps", "Gigabits/sec", 1e9),
                UnitDef.linear("tbps", "Tbps", "Terabits/sec", 1e12),
                UnitDef.linear("b_s", "B/s", "Bytes/sec", 8.0),
                UnitDef.linear("kb_s", "KB/s", "Kilobytes/sec", 8e3),
                UnitDef.linear("mb_s", "MB/s", "Megabytes/sec", 8e6),
                UnitDef.linear("gb_s", "GB/s", "Gigabytes/sec", 8e9)
            )
        ),
        UnitCategorySpec(
            id = "compute_time",
            title = "Latency & Compute Time",
            baseUnitSymbol = "s",
            description = "Gate delay, RTT, frame time & execution duration",
            units = listOf(
                UnitDef.linear("ps", "ps", "Picosecond", 1e-12),
                UnitDef.linear("ns", "ns", "Nanosecond", 1e-9),
                UnitDef.linear("us", "µs", "Microsecond", 1e-6),
                UnitDef.linear("ms", "ms", "Millisecond", 1e-3),
                UnitDef.linear("s", "s", "Second", 1.0),
                UnitDef.linear("min", "min", "Minute", 60.0),
                UnitDef.linear("hr", "hr", "Hour", 3600.0)
            )
        ),
        UnitCategorySpec(
            id = "clock_rate",
            title = "CPU Clock & Bus Rate",
            baseUnitSymbol = "Hz",
            description = "Processor clock, DRAM & serial bus frequencies",
            units = listOf(
                UnitDef.linear("hz", "Hz", "Hertz", 1.0),
                UnitDef.linear("khz", "kHz", "Kilohertz", 1e3),
                UnitDef.linear("mhz", "MHz", "Megahertz", 1e6),
                UnitDef.linear("ghz", "GHz", "Gigahertz", 1e9),
                UnitDef.linear("thz", "THz", "Terahertz", 1e12)
            )
        ),
        UnitCategorySpec(
            id = "data_rate_packets",
            title = "Packet & Request Rate",
            baseUnitSymbol = "ops/s",
            description = "Router PPS, API RPS, database QPS & TPS",
            units = listOf(
                UnitDef.linear("pps", "pps", "Packets / sec", 1.0),
                UnitDef.linear("kpps", "kpps", "Kilopackets / sec", 1e3),
                UnitDef.linear("mpps", "Mpps", "Megapackets / sec", 1e6),
                UnitDef.linear("rps", "RPS", "Requests / sec", 1.0),
                UnitDef.linear("qps", "QPS", "Queries / sec", 1.0),
                UnitDef.linear("tps", "TPS", "Transactions / sec", 1.0)
            )
        )
    )

    val wireGaugeTable: List<WireGaugeEntry> = listOf(
        WireGaugeEntry("4/0 AWG", 107.2, 211.6, 0.161, 230),
        WireGaugeEntry("3/0 AWG", 85.0, 167.8, 0.203, 200),
        WireGaugeEntry("2/0 AWG", 67.4, 133.1, 0.256, 175),
        WireGaugeEntry("1/0 AWG", 53.5, 105.5, 0.323, 150),
        WireGaugeEntry("1 AWG", 42.4, 83.69, 0.407, 130),
        WireGaugeEntry("2 AWG", 33.6, 66.36, 0.513, 115),
        WireGaugeEntry("4 AWG", 21.2, 41.74, 0.815, 85),
        WireGaugeEntry("6 AWG", 13.3, 26.24, 1.296, 65),
        WireGaugeEntry("8 AWG", 8.37, 16.51, 2.061, 50),
        WireGaugeEntry("10 AWG", 5.26, 10.38, 3.277, 35),
        WireGaugeEntry("12 AWG", 3.31, 6.53, 5.211, 25),
        WireGaugeEntry("14 AWG", 2.08, 4.11, 8.286, 20),
        WireGaugeEntry("16 AWG", 1.31, 2.58, 13.17, 15),
        WireGaugeEntry("18 AWG", 0.823, 1.62, 20.95, 10),
        WireGaugeEntry("20 AWG", 0.518, 1.02, 33.31, 5),
        WireGaugeEntry("22 AWG", 0.326, 0.642, 52.96, 3),
        WireGaugeEntry("24 AWG", 0.205, 0.404, 84.22, 2),
        WireGaugeEntry("26 AWG", 0.129, 0.254, 133.9, 1),
        WireGaugeEntry("28 AWG", 0.081, 0.160, 212.9, 1),
        WireGaugeEntry("30 AWG", 0.0509, 0.100, 338.6, 1)
    )

    fun areaMm2ToAwgNumeric(areaMm2: Double): Double {
        val safeArea = areaMm2.coerceAtLeast(1e-4)
        // Standard ASTM B258 formula: d(mm) = 0.127 * 92^((36 - n)/39), A = pi/4 * d^2
        val dMm = sqrt(4.0 * safeArea / PI)
        return 36.0 - 39.0 * ln(dMm / 0.127) / ln(92.0)
    }

    fun areaMm2ToKcmil(areaMm2: Double): Double = areaMm2 * 1.97352524

    fun kcmilToAreaMm2(kcmil: Double): Double = kcmil / 1.97352524

    fun convertAcWaveformFromVrms(vRms: Double, waveform: AcWaveformType): AcWaveformValues {
        val rms = abs(vRms)
        return when (waveform) {
            AcWaveformType.SINE -> {
                val vp = rms * sqrt(2.0)
                val vavg = (2.0 * vp) / PI
                AcWaveformValues(rms, vp, 2.0 * vp, vavg, sqrt(2.0), rms / vavg.coerceAtLeast(1e-12))
            }
            AcWaveformType.SQUARE -> {
                AcWaveformValues(rms, rms, 2.0 * rms, rms, 1.0, 1.0)
            }
            AcWaveformType.TRIANGLE -> {
                val vp = rms * sqrt(3.0)
                val vavg = vp / 2.0
                AcWaveformValues(rms, vp, 2.0 * vp, vavg, sqrt(3.0), rms / vavg.coerceAtLeast(1e-12))
            }
            AcWaveformType.HALF_WAVE -> {
                val vp = rms * 2.0
                val vavg = vp / PI
                AcWaveformValues(rms, vp, vp, vavg, 2.0, PI / 2.0)
            }
            AcWaveformType.FULL_WAVE -> {
                val vp = rms * sqrt(2.0)
                val vavg = (2.0 * vp) / PI
                AcWaveformValues(rms, vp, vp, vavg, sqrt(2.0), PI / (2.0 * sqrt(2.0)))
            }
        }
    }

    fun convertAcWaveformFromVpeak(vPeak: Double, waveform: AcWaveformType): AcWaveformValues {
        val vp = abs(vPeak)
        val vRms = when (waveform) {
            AcWaveformType.SINE -> vp / sqrt(2.0)
            AcWaveformType.SQUARE -> vp
            AcWaveformType.TRIANGLE -> vp / sqrt(3.0)
            AcWaveformType.HALF_WAVE -> vp / 2.0
            AcWaveformType.FULL_WAVE -> vp / sqrt(2.0)
        }
        return convertAcWaveformFromVrms(vRms, waveform)
    }

    fun formatValue(value: Double): String {
        if (!value.isFinite()) return "—"
        val absV = abs(value)
        return when {
            absV == 0.0 -> "0"
            absV >= 1e7 || absV < 1e-4 -> String.format("%.4e", value)
            absV >= 1000.0 -> String.format("%.3f", value).trimEnd('0').trimEnd('.')
            absV >= 1.0 -> String.format("%.5f", value).trimEnd('0').trimEnd('.')
            else -> String.format("%.6f", value).trimEnd('0').trimEnd('.')
        }
    }
}
