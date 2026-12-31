package com.example.domain.reference

data class DictionaryLabLink(
    val toolKey: String,
    val label: String
)

object DictionaryLabLinks {

    private val exactLinks: Map<String, DictionaryLabLink> = mapOf(
        // Basics & Analog
        "ohms_law" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "voltage_divider" to DictionaryLabLink("calc:voltage_divider", "Open Voltage Divider"),
        "voltage_drop" to DictionaryLabLink("calc:voltage_drop", "Open Voltage Drop Calc"),
        "power_factor" to DictionaryLabLink("calc:power_factor_correction", "Open Power Factor Lab"),
        "three_phase_power" to DictionaryLabLink("calc:three_phase_power", "Open 3-Phase Power Calc"),
        "rc_time_constant" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open 555 & RC Lab"),
        "resonance" to DictionaryLabLink("calc:bode_plot_lab", "Open Bode & Resonance"),
        "impedance" to DictionaryLabLink("calc:tx_line_match_lab", "Open Tx Line & Z-Match"),
        "harmonics_thd" to DictionaryLabLink("calc:thd_spectrum_lab", "Open THD & Spectrum Lab"),
        "rms_voltage" to DictionaryLabLink("conv:special_ac_wave", "Open AC RMS / Peak Conv"),

        // Components
        "led" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open LED Resistor Lab"),
        "resistor_comp" to DictionaryLabLink("calc:resistor_code_lab", "Open Resistor Code Lab"),
        "capacitor_comp" to DictionaryLabLink("calc:smd_decoder_lab", "Open SMD Decoder Lab"),
        "inductor_comp" to DictionaryLabLink("calc:smd_decoder_lab", "Open SMD Decoder Lab"),
        "fuse" to DictionaryLabLink("calc:smd_decoder_lab", "Open SMD Decoder Lab"),
        "bjt" to DictionaryLabLink("calc:bjt_bias_lab", "Open BJT Bias Lab"),
        "transformer" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "isolation_transformer" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "voltage_regulator_ic" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "zener_diode" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Zener & LDO Lab"),
        "bess" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),
        "bms" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),
        "pcs_inverter" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),

        // Power Electronics & Converters
        "buck_converter" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "boost_converter" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "flyback_converter" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "dab_converter" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "llc_converter" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "pwm" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open 555 PWM Lab"),
        "duty_cycle" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Duty Cycle Lab"),
        "efficiency" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Converter Efficiency"),
        "active_pfc" to DictionaryLabLink("calc:power_factor_correction", "Open Power Factor Lab"),

        // Battery, UPS & Solar
        "c_rate" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Battery Runtime Lab"),
        "dod" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Battery Runtime Lab"),
        "soc" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Battery Runtime Lab"),
        "lfp_battery" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Battery Runtime Lab"),
        "round_trip_efficiency" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Battery Runtime Lab"),
        "ups" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Battery Runtime Lab"),
        "mppt" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "net_metering" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "voc_pv" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "grid_tied_inverter" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "hybrid_inverter" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "off_grid_inverter" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),

        // Filters, Bode, Op-Amps & Signals
        "low_pass_filter" to DictionaryLabLink("calc:analog_filter_lab", "Open Filter Design Lab"),
        "bode_plot" to DictionaryLabLink("calc:bode_plot_lab", "Open Bode Response Lab"),
        "phase_margin" to DictionaryLabLink("calc:bode_plot_lab", "Open Bode Response Lab"),
        "bandwidth" to DictionaryLabLink("calc:bode_plot_lab", "Open Bode Response Lab"),
        "fft" to DictionaryLabLink("calc:thd_spectrum_lab", "Open THD & FFT Lab"),
        "opamp" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open Op-Amp Gain Lab"),
        "cmrr" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open Op-Amp Gain Lab"),
        "slew_rate" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open Op-Amp Gain Lab"),
        "gbw" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open Op-Amp Gain Lab"),
        "shift_register" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "capacitive_reactance" to DictionaryLabLink("calc:analog_filter_lab", "Open Filter Design Lab"),
        "inductive_reactance" to DictionaryLabLink("calc:analog_filter_lab", "Open Filter Design Lab"),

        // Motors & Drives
        "induction_motor" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & VFD Lab"),
        "bldc_motor" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & VFD Lab"),
        "servo_motor" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & VFD Lab"),
        "stepper_motor" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & VFD Lab"),
        "vfd" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open VFD & Torque Lab"),
        "slip" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open VFD & Torque Lab"),
        "torque" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open VFD & Torque Lab"),
        "star_delta_starter" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor Starter Lab"),
        "back_emf" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & VFD Lab"),
        "rotor_stator" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & VFD Lab"),

        // Protection, Switchgear & Cabling
        "mcb_mccb" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Breaker & Cable Lab"),
        "acb" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Breaker & Cable Lab"),
        "vcb" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Breaker & Cable Lab"),
        "contactor" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & Breaker Lab"),
        "overload_relay" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & Breaker Lab"),
        "rccb_rcbo" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Breaker & Cable Lab"),
        "inrush_current" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor Starter Lab"),
        "short_circuit_current" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Breaker Sizing Lab"),
        "selectivity" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Breaker Sizing Lab"),
        "capacitor_bank" to DictionaryLabLink("calc:power_factor_correction", "Open Power Factor Lab"),
        "spd" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Protection Lab"),
        "bbt_busway" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Cable & V-Drop Lab"),
        "tap_off_box" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Cable & V-Drop Lab"),
        "current_density" to DictionaryLabLink("calc:ipc_2221_trace_lab", "Open PCB Trace Lab"),
        "resistivity" to DictionaryLabLink("calc:ipc_2221_trace_lab", "Open PCB Trace Lab")
    )

    fun findLabForEntry(entry: DictionaryEntry): DictionaryLabLink? {
        exactLinks[entry.id]?.let { return it }
        val text = "${entry.term} ${entry.symbolOrAbbr}".lowercase()
        return when {
            "motor" in text || "vfd" in text || "starter" in text || "breaker" in text || "contactor" in text ->
                DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor, VFD & Cable")
            "buck" in text || "boost" in text || "dc-dc" in text || "battery runtime" in text ->
                DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck, Boost & Battery")
            "555" in text || "op-amp" in text || "op amp" in text ->
                DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open 555 & Op-Amp Lab")
            "awg" in text || "wire gauge" in text ->
                DictionaryLabLink("conv:special_wire_gauge", "Open Wire Gauge Conv")
            "pcb" in text || "trace" in text || "gerber" in text || "copper weight" in text ->
                DictionaryLabLink("calc:ipc_2221_trace_lab", "Open PCB Trace Lab")
            "pinout" in text || "esp32" in text || "arduino" in text ->
                DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer")
            "solar" in text || "pv" in text ->
                DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab")
            "filter" in text || "bode" in text || "butterworth" in text || "chebyshev" in text ->
                DictionaryLabLink("calc:analog_filter_lab", "Open Filter Design Lab")
            "smd" in text || "eia-198" in text ->
                DictionaryLabLink("calc:smd_decoder_lab", "Open SMD Decoder Lab")
            "zener" in text || "ldo" in text || "heatsink" in text || "thermal" in text ->
                DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Zener, LDO & Thermal")
            else -> null
        }
    }
}
