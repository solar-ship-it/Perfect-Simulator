package com.example.domain.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class SymbolStandard(val label: String) {
    ANSI("ANSI / IEEE"),
    IEC("IEC 60617")
}

enum class ComponentCategory(val code: String, val displayName: String) {
    BASIC_ELECTRICAL("A", "Basic Electrical"),
    AC_DC_SOURCES("B", "AC & DC Sources"),
    SEMICONDUCTORS("C", "Semiconductors"),
    ANALOG_ELECTRONICS("D", "Analog Electronics"),
    DIGITAL_ELECTRONICS("E", "Digital Electronics"),
    ELECTRICAL_MACHINES("F", "Electrical Machines"),
    POWER_ELECTRONICS("G", "Power Electronics"),
    PROTECTION_DISTRIBUTION("H", "Protection & Dist."),
    RENEWABLE_ENERGY("I", "Renewable Energy"),
    MEASUREMENT_INSTRUMENTS("J", "Instruments"),
    WIRING_CONNECTION("K", "Wiring & Nets")
}

enum class PinElectricalType {
    PASSIVE, POWER_POS, POWER_NEG, GROUND, INPUT, OUTPUT, BIDIRECTIONAL, CONTROL
}

enum class SimulationSupportLevel(val badge: String) {
    FULL_MNA("MNA + NR"),
    BEHAVIORAL("Behavioral"),
    DIGITAL_EVENT("Logic Sim"),
    ELECTROMECHANICAL("Machine Model"),
    CONVERTER_AVG_SW("Switching/Avg"),
    INSTRUMENT_PROBE("Live Probe"),
    CONNECTIVITY("Net/Bus")
}

enum class SymbolShape {
    RESISTOR, VAR_RESISTOR, POTENTIOMETER, CAPACITOR, POLARIZED_CAP, INDUCTOR,
    TRANSFORMER, AUTOTRANSFORMER, FUSE, BREAKER, SWITCH, PUSH_BUTTON, RELAY,
    THERMISTOR_LDR, MOV, GROUND, EARTH, NEUTRAL, JUNCTION, TERMINAL_BLOCK,
    DC_SOURCE, AC_SOURCE, THREE_PHASE_SOURCE, CURRENT_SOURCE, CONTROLLED_SOURCE,
    WAVE_GEN, BATTERY, SOLAR_PV,
    DIODE, ZENER, SCHOTTKY, LED, PHOTODIODE, BRIDGE_RECTIFIER, SCR, TRIAC, DIAC,
    BJT_NPN, BJT_PNP, MOSFET_N, MOSFET_P, IGBT, JFET, OPTOCOUPLER,
    OPAMP, COMPARATOR, TIMER_555, REGULATOR, OSCILLATOR, FILTER_BLOCK,
    GATE_AND, GATE_OR, GATE_NOT, GATE_NAND, GATE_NOR, GATE_XOR, GATE_XNOR,
    BUFFER, FLIP_FLOP, MUX_DEMUX, ADDER_ALU, COUNTER_REG, MEMORY_MCU, CLOCK_GEN,
    MOTOR_AC, MOTOR_DC, GENERATOR, STARTER,
    CONVERTER_RECTIFIER, CONVERTER_DCDC, CONVERTER_INVERTER, VFD_CONTROLLER,
    PROTECTION_BREAKER, PROTECTION_RELAY, SURGE_ARRESTER, BUSBAR,
    BBT_TRUNKING, BBT_TAPOFF, BBT_FEEDER,
    WIND_TURBINE, FUEL_CELL, ENERGY_METER, BESS_CONTAINER, BESS_CABINET,
    INSTRUMENT_METER, OSCILLOSCOPE, SPECTRUM_ANALYZER, LOGIC_ANALYZER,
    WIRE_LABEL, OFF_PAGE_CONN
}

data class GridPoint(val x: Float, val y: Float)

data class PinDefinition(
    val id: String,
    val name: String,
    val localX: Float, // relative to component center in grid units (1 unit = 24dp at 1x)
    val localY: Float,
    val type: PinElectricalType = PinElectricalType.PASSIVE
)

data class ParameterDefinition(
    val key: String,
    val label: String,
    val unit: String,
    val defaultValue: Double,
    val min: Double = 0.0,
    val max: Double = 1e9,
    val options: List<String> = emptyList(), // non-empty for discrete/model selection
    val defaultOption: String = ""
)

data class ComponentSpec(
    val typeId: String,
    val name: String,
    val refPrefix: String,
    val category: ComponentCategory,
    val symbolShape: SymbolShape,
    val description: String,
    val datasheetSummary: String,
    val pins: List<PinDefinition>,
    val parameters: List<ParameterDefinition>,
    val supportLevel: SimulationSupportLevel = SimulationSupportLevel.FULL_MNA,
    val isCustomPlugin: Boolean = false
)

data class PlacedComponent(
    val instanceId: String,
    val typeId: String,
    val refDes: String,
    val customLabel: String = "",
    val x: Float,
    val y: Float,
    val rotationDeg: Float = 0f,
    val mirrorX: Boolean = false,
    val mirrorY: Boolean = false,
    val customColorArgb: Long? = null,
    val groupId: String? = null,
    val sheetId: String = "main",
    val numericParams: Map<String, Double> = emptyMap(),
    val stringParams: Map<String, String> = emptyMap()
) {
    fun getPinWorldPosition(pin: PinDefinition): GridPoint {
        var px = if (mirrorX) -pin.localX else pin.localX
        var py = if (mirrorY) -pin.localY else pin.localY
        val rad = rotationDeg * PI / 180.0
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val rx = px * cosA - py * sinA
        val ry = px * sinA + py * cosA
        return GridPoint(
            x = ((x + rx) * 4f).roundToInt() / 4f,
            y = ((y + ry) * 4f).roundToInt() / 4f
        )
    }

    fun getParam(key: String, default: Double): Double = numericParams[key] ?: default
    fun getStringParam(key: String, default: String): String = stringParams[key] ?: default
}

data class WireSegment(
    val id: String,
    val startComponentId: String,
    val startPinId: String,
    val endComponentId: String,
    val endPinId: String,
    val waypoints: List<GridPoint> = emptyList(),
    val colorArgb: Long? = null,
    val netName: String = "",
    val sheetId: String = "main"
)

data class CircuitAnnotation(
    val id: String,
    val text: String,
    val x: Float,
    val y: Float,
    val colorArgb: Long? = null,
    val sheetId: String = "main"
)

data class CircuitSheet(
    val id: String,
    val name: String,
    val isSubSheet: Boolean = false
)

data class CircuitProject(
    val id: String,
    val name: String,
    val description: String = "",
    val folder: String = "General",
    val schemaVersion: Int = 1,
    val symbolStandard: SymbolStandard = SymbolStandard.ANSI,
    val sheets: List<CircuitSheet> = listOf(CircuitSheet("main", "Main Schematic")),
    val components: List<PlacedComponent> = emptyList(),
    val wires: List<WireSegment> = emptyList(),
    val annotations: List<CircuitAnnotation> = emptyList(),
    val isTemplate: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class CustomComponentPreset(
    val id: String,
    val name: String,
    val baseTypeId: String,
    val category: ComponentCategory,
    val numericParams: Map<String, Double>,
    val stringParams: Map<String, String>,
    val notes: String = ""
)
