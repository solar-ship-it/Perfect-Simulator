package com.example.domain.calculators

data class ScadaTag(
    val address: Int,
    val name: String,
    val unit: String,
    val value: Double,
    val quality: String = "GOOD",
    val description: String
)

data class ScadaAlarm(
    val timestamp: String,
    val tagName: String,
    val message: String,
    val severity: String // "INFO", "WARNING", "ALARM"
)

data class ScadaSystemState(
    val holdingRegisters: List<ScadaTag>,
    val alarms: List<ScadaAlarm>,
    val vcbClosed: Boolean,
    val transformerTempC: Double,
    val busVoltageV: Double,
    val activePowerKw: Double,
    val frequencyHz: Double
)

object ScadaTelemetryEngine {

    fun pollState(tickCount: Int, vcbClosedCommand: Boolean): ScadaSystemState {
        val temp = 55.0 + (kotlin.math.sin(tickCount * 0.2) * 5.0)
        val voltage = 415.0 + (kotlin.math.cos(tickCount * 0.3) * 2.5)
        val power = if (vcbClosedCommand) 620.0 + (kotlin.math.sin(tickCount * 0.5) * 45.0) else 0.0
        val freq = 50.00 + (kotlin.math.sin(tickCount * 0.1) * 0.05)

        val registers = listOf(
            ScadaTag(40001, "HV_VCB_Status", "Status", if (vcbClosedCommand) 1.0 else 0.0, "GOOD", "11kV Vacuum Circuit Breaker position"),
            ScadaTag(40002, "TX_Winding_Temp", "°C", temp, "GOOD", "Dyn11 Transformer winding temperature"),
            ScadaTag(40003, "LT_Bus_Voltage", "V", voltage, "GOOD", "400V Low Tension busbar RMS voltage"),
            ScadaTag(40004, "Plant_Active_Power", "kW", power, "GOOD", "Total active power import/generation"),
            ScadaTag(40005, "Grid_Frequency", "Hz", freq, "GOOD", "Utility grid frequency (IEC 61727)")
        )

        val alarms = mutableListOf<ScadaAlarm>()
        if (temp > 58.0) {
            alarms += ScadaAlarm("10:45:12", "TX_Winding_Temp", "Transformer winding temperature elevated above 58°C", "WARNING")
        }
        if (voltage < 412.0) {
            alarms += ScadaAlarm("10:45:00", "LT_Bus_Voltage", "Low voltage sag detected on LT busbar", "INFO")
        }

        return ScadaSystemState(
            holdingRegisters = registers,
            alarms = alarms,
            vcbClosed = vcbClosedCommand,
            transformerTempC = temp,
            busVoltageV = voltage,
            activePowerKw = power,
            frequencyHz = freq
        )
    }
}
