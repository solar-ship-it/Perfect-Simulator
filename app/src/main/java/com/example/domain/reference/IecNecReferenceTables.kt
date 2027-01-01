package com.example.domain.reference

object IecNecReferenceTables {

    enum class RefTab(val label: String) {
        IP_IK("IP / IK"),
        WIRE_COLORS("Wire Colors"),
        CONDUIT_FILL("Conduit Fill"),
        BREAKERS_RCD("Breakers & RCD"),
        SOLAR_TILT("Solar Tilt")
    }

    data class IpCodeRow(val digit: String, val solidDesc: String, val liquidDesc: String)
    data class IkCodeRow(val code: String, val energyJ: String, val typicalUse: String)
    data class WireColorRow(val standard: String, val conductor: String, val colorName: String, val hex: Long)
    data class ConduitFillRow(
        val tradeSize: String,
        val mmDia: String,
        val areaMm2: Int,
        val max2p5mm2: Int,
        val max4mm2: Int,
        val max6mm2: Int,
        val max10mm2: Int,
        val max16mm2: Int,
        val max25mm2: Int
    )
    data class BreakerCurveRow(val curve: String, val magTrip: String, val typicalLoad: String)
    data class RcdTypeRow(val type: String, val detects: String, val typicalUse: String)
    data class TiltRow(val latitudeBand: String, val yearRoundDeg: String, val winterDeg: String, val summerDeg: String)

    val ipDigits = listOf(
        IpCodeRow("0", "No solid protection", "No water protection"),
        IpCodeRow("1", "Objects > 50 mm (hand)", "Vertical dripping water"),
        IpCodeRow("2", "Objects > 12.5 mm (finger)", "Dripping water tilted 15°"),
        IpCodeRow("3", "Tools > 2.5 mm", "Spraying water up to 60°"),
        IpCodeRow("4", "Wires > 1.0 mm", "Splashing water all directions"),
        IpCodeRow("5", "Dust-protected (limited ingress)", "Low-pressure water jets (6.3 mm)"),
        IpCodeRow("6", "Dust-tight (no ingress)", "Powerful water jets (12.5 mm)"),
        IpCodeRow("7", "—", "Temporary immersion (1 m, 30 min)"),
        IpCodeRow("8", "—", "Continuous immersion (> 1 m)"),
        IpCodeRow("9K", "—", "High-pressure steam washdown")
    )

    val ikRatings = listOf(
        IkCodeRow("IK04", "0.5 J", "Light indoor switches"),
        IkCodeRow("IK06", "1.0 J", "Indoor plastic distribution boards"),
        IkCodeRow("IK07", "2.0 J", "Commercial enclosures"),
        IkCodeRow("IK08", "5.0 J", "Outdoor street/industrial LED & EVSE"),
        IkCodeRow("IK09", "10.0 J", "Heavy-duty public EV chargers"),
        IkCodeRow("IK10", "20.0 J", "Vandal-resistant switchgear & kiosks")
    )

    val wireColors = listOf(
        WireColorRow("IEC 60446", "L1 (Phase A)", "Brown", 0xFF795548),
        WireColorRow("IEC 60446", "L2 (Phase B)", "Black", 0xFF212121),
        WireColorRow("IEC 60446", "L3 (Phase C)", "Grey", 0xFF757575),
        WireColorRow("IEC 60446", "Neutral (N)", "Blue", 0xFF1E88E5),
        WireColorRow("IEC 60446", "Earth (PE)", "Green / Yellow", 0xFF43A047),
        WireColorRow("IEC 60446", "DC Positive (+)", "Brown / Red", 0xFFD32F2F),
        WireColorRow("IEC 60446", "DC Negative (−)", "Grey / Blue / Black", 0xFF1565C0),
        WireColorRow("NEC 120/208V", "L1 / L2 / L3", "Black / Red / Blue", 0xFF212121),
        WireColorRow("NEC 277/480V", "L1 / L2 / L3", "Brown / Orange / Yellow", 0xFFFB8C00),
        WireColorRow("NEC (US)", "Neutral (N)", "White / Grey", 0xFFE0E0E0),
        WireColorRow("NEC (US)", "Ground (EGC)", "Green / Bare Cu", 0xFF2E7D32)
    )

    // Conservative IEC/NEC 40% fill limit for >2 insulated THHN/PVC conductors
    val conduitFills = listOf(
        ConduitFillRow("½\"", "16 mm", 196, 6, 4, 3, 1, 1, 0),
        ConduitFillRow("¾\"", "20 mm", 344, 10, 7, 5, 3, 2, 1),
        ConduitFillRow("1\"", "25 mm", 557, 16, 11, 8, 5, 3, 2),
        ConduitFillRow("1¼\"", "32 mm", 965, 28, 19, 14, 9, 6, 4),
        ConduitFillRow("1½\"", "40 mm", 1313, 38, 26, 20, 12, 8, 5),
        ConduitFillRow("2\"", "50 mm", 2164, 62, 43, 32, 20, 13, 9),
        ConduitFillRow("2½\"", "63 mm", 3089, 89, 62, 47, 29, 19, 13)
    )

    val breakerCurves = listOf(
        BreakerCurveRow("Type B", "3 – 5 × In", "Lighting, resistive heaters, residential sockets"),
        BreakerCurveRow("Type C", "5 – 10 × In", "General inductive loads, motors, AC, EV chargers"),
        BreakerCurveRow("Type D", "10 – 20 × In", "Transformers, X-ray, high-inrush compressors"),
        BreakerCurveRow("Type K", "8 – 12 × In", "Heavy motor starting & industrial controls"),
        BreakerCurveRow("Type Z", "2 – 3 × In", "Semiconductor & sensitive PLC electronics")
    )

    val rcdTypes = listOf(
        RcdTypeRow("Type AC", "Sinusoidal AC only", "Legacy resistive circuits (not for electronics)"),
        RcdTypeRow("Type A", "AC + pulsating DC", "LED drivers, appliances, EV with 6mA RDC-DD"),
        RcdTypeRow("Type F", "AC + mixed freq (up to 1kHz)", "1φ inverter AC, washing machines, VFD"),
        RcdTypeRow("Type B", "AC + pulsating + smooth DC", "EV chargers, 3φ VFDs, solar inverters, UPS")
    )

    val solarTilts = listOf(
        TiltRow("0° – 15° (Tropical)", "10° – 15° (cleaning)", "15° – 25°", "5° – 10°"),
        TiltRow("15° – 25° (e.g. Dhaka/Miami)", "Lat × 0.87 (18°–22°)", "Lat + 15°", "Lat − 15°"),
        TiltRow("25° – 35° (Subtropical)", "24° – 30°", "Lat + 15°", "Lat − 15°"),
        TiltRow("35° – 45° (Temperate)", "30° – 37°", "Lat + 15°", "Lat − 15°"),
        TiltRow("45° – 60° (High Lat)", "38° – 45°", "Lat + 15°", "Lat − 15°")
    )

    val albedoGuide = listOf(
        "Asphalt / Dark Roof" to "0.08 – 0.12",
        "Grass / Soil" to "0.18 – 0.25",
        "Weathered Concrete" to "0.25 – 0.35",
        "White TPO / Cool Roof" to "0.55 – 0.70",
        "Fresh Snow" to "0.75 – 0.85"
    )
}
