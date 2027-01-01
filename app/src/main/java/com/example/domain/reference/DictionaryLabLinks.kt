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
        "ups" to DictionaryLabLink("calc:generator_ats_ups_lab", "Open Gen, ATS & UPS Lab"),
        "mppt" to DictionaryLabLink("calc:mppt_lab", "Open MPPT Suite Lab"),
        "net_metering" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "voc_pv" to DictionaryLabLink("calc:mppt_lab", "Open MPPT String Lab"),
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
        "short_circuit_current" to DictionaryLabLink("calc:earthing_fault_lightning_lab", "Open Fault Current Lab"),
        "selectivity" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Breaker Sizing Lab"),
        "capacitor_bank" to DictionaryLabLink("calc:apfc_reactor_lab", "Open APFC & Reactor Lab"),
        "spd" to DictionaryLabLink("calc:earthing_fault_lightning_lab", "Open Lightning & SPD Lab"),
        "bbt_busway" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Cable & V-Drop Lab"),
        "tap_off_box" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Cable & V-Drop Lab"),
        "current_density" to DictionaryLabLink("calc:ipc_2221_trace_lab", "Open PCB Trace Lab"),
        "resistivity" to DictionaryLabLink("calc:ipc_2221_trace_lab", "Open PCB Trace Lab"),

        // RLC, Earthing, APFC & RF/Instrumentation
        "inductance" to DictionaryLabLink("calc:rlc_transient_lab", "Open RL & RLC Lab"),
        "capacitance" to DictionaryLabLink("calc:rlc_transient_lab", "Open RC & RLC Lab"),
        "snubber" to DictionaryLabLink("calc:rlc_transient_lab", "Open RLC Damping Lab"),
        "magnetic_flux" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "earthing_system" to DictionaryLabLink("calc:earthing_fault_lightning_lab", "Open Earthing Grid Lab"),
        "neutral_pe" to DictionaryLabLink("calc:earthing_fault_lightning_lab", "Open Earthing Grid Lab"),
        "demand_factor" to DictionaryLabLink("calc:load_lab", "Open Load & Bill Calc"),
        "apparent_power" to DictionaryLabLink("calc:power_factor_correction", "Open APFC & PF Lab"),
        "reactive_power" to DictionaryLabLink("calc:power_factor_correction", "Open APFC & PF Lab"),
        "real_power" to DictionaryLabLink("calc:power_factor_correction", "Open APFC & PF Lab"),
        "susceptance_admittance" to DictionaryLabLink("calc:tx_line_match_lab", "Open Tx Line & Z-Match"),
        "decibel" to DictionaryLabLink("calc:bode_plot_lab", "Open Bode Response Lab"),
        "snr" to DictionaryLabLink("calc:thd_spectrum_lab", "Open THD & FFT Lab"),
        "oscilloscope" to DictionaryLabLink("calc:rlc_transient_lab", "Open Step Response Lab"),
        "dmm" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "dead_time" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "zvs_zcs" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "svpwm" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open VFD & Torque Lab"),

        // Remaining Power, Semiconductor, Switchgear & Energy Terms
        "bridge_rectifier" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Power & LDO Lab"),
        "rectifier" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Power & LDO Lab"),
        "diode" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Power & Zener Lab"),
        "schottky_diode" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "diac" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Power & Thermal Lab"),
        "triac" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Power & Thermal Lab"),
        "scr_thyristor" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Power & Thermal Lab"),
        "igbt" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Power Converter Lab"),
        "mosfet" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Buck / Boost Lab"),
        "gate_driver" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Power Converter Lab"),
        "h_bridge" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & VFD Lab"),
        "varistor_mov" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Protection Lab"),
        "potentiometer" to DictionaryLabLink("calc:voltage_divider", "Open Voltage Divider"),
        "relay" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & Contactor Lab"),
        "optocoupler" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "crystal_oscillator" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open Timer & Oscillator"),
        "alternator_gen" to DictionaryLabLink("calc:generator_ats_ups_lab", "Open Diesel Gen & ATS Lab"),
        "ems" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),
        "peak_shaving" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),
        "performance_ratio" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "irradiance" to DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab"),
        "rmu" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Switchgear & Breaker"),
        "switchgear" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Switchgear & Breaker"),
        "ats" to DictionaryLabLink("calc:generator_ats_ups_lab", "Open ATS & Gen Lab"),
        "current_transformer" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "potential_transformer" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),

        // Logic & Digital ICs
        "adc" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "cmos_logic" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "dac" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "flip_flop" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "i2c_bus" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "logic_gates" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "mcu" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "schmitt_trigger" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "spi_bus" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "uart" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "watchdog_timer" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "fpga" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "multiplexer" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "comparator" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open Op-Amp & Comp Lab"),

        // Sensors & Measurement
        "hall_sensor" to DictionaryLabLink("calc:motor_vfd_cable_lab", "Open Motor & Sensor Lab"),
        "thermistor" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Thermal Design Lab"),
        "ldr_photoresistor" to DictionaryLabLink("calc:voltage_divider", "Open Voltage Divider"),
        "wheatstone_bridge" to DictionaryLabLink("calc:monte_carlo_lab", "Open Monte Carlo Bridge"),
        "electric_field" to DictionaryLabLink("calc:ipc_2221_trace_lab", "Open PCB Trace Lab"),

        // Core Electrical Basics
        "ac_current" to DictionaryLabLink("conv:special_ac_wave", "Open AC RMS / Peak Conv"),
        "dc_current" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "ampere" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "coulomb" to DictionaryLabLink("calc:rlc_transient_lab", "Open RC & Charge Lab"),
        "voltage" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "emf" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "resistance" to DictionaryLabLink("calc:resistor_code_lab", "Open Resistor Code Lab"),
        "conductance" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "watt" to DictionaryLabLink("calc:ohms_law", "Open Power & Ohm's Law"),
        "energy_joule_kwh" to DictionaryLabLink("calc:load_lab", "Open Load & Bill Calc"),
        "joules_law" to DictionaryLabLink("calc:power_ldo_thermal_lab", "Open Power & Thermal Lab"),
        "faradays_law" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "lenzs_law" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "kcl" to DictionaryLabLink("calc:voltage_divider", "Open Circuit Basics Lab"),
        "kvl" to DictionaryLabLink("calc:voltage_divider", "Open Voltage Divider"),
        "thevenins_theorem" to DictionaryLabLink("calc:voltage_divider", "Open Divider / Thevenin"),
        "nortons_theorem" to DictionaryLabLink("calc:ohms_law", "Open Ohm's Law Calc"),
        "frequency" to DictionaryLabLink("calc:bode_plot_lab", "Open Bode & Frequency"),
        "period" to DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open 555 Timing Lab"),
        "phase_angle" to DictionaryLabLink("calc:apfc_reactor_lab", "Open APFC & PF Lab"),
        "supercapacitor" to DictionaryLabLink("calc:rlc_transient_lab", "Open RC Energy Lab"),

        // Expanded Power Distribution & Lighting Terms
        "busbar_ampacity" to DictionaryLabLink("calc:busbar_tray_lab", "Open Busbar & Tray Lab"),
        "cable_tray_fill" to DictionaryLabLink("calc:busbar_tray_lab", "Open Busbar & Tray Lab"),
        "grouping_derating" to DictionaryLabLink("calc:busbar_tray_lab", "Open Thermal Derating Lab"),
        "step_touch_potential" to DictionaryLabLink("calc:earthing_fault_lightning_lab", "Open Earthing Grid Lab"),
        "detuned_reactor" to DictionaryLabLink("calc:apfc_reactor_lab", "Open APFC & Reactor Lab"),
        "bus_coupler" to DictionaryLabLink("calc:generator_ats_ups_lab", "Open Gen, ATS & UPS Lab"),
        "luminous_flux" to DictionaryLabLink("calc:lighting_protection_lab", "Open Lighting & TCC Lab"),
        "illuminance_lux" to DictionaryLabLink("calc:lighting_protection_lab", "Open Lighting & TCC Lab"),
        "luminous_efficacy" to DictionaryLabLink("calc:lighting_protection_lab", "Open Lighting & TCC Lab"),
        "cri_lighting" to DictionaryLabLink("calc:lighting_protection_lab", "Open Lighting & TCC Lab"),
        "cct_kelvin" to DictionaryLabLink("calc:lighting_protection_lab", "Open Lighting & TCC Lab"),
        "led_driver_cc" to DictionaryLabLink("calc:lighting_protection_lab", "Open LED Driver Lab"),
        "lumen_method_uf" to DictionaryLabLink("calc:lighting_protection_lab", "Open Lighting Layout Lab"),
        "ugr_glare" to DictionaryLabLink("calc:lighting_protection_lab", "Open Lighting & UGR Lab"),
        "phase_unbalance" to DictionaryLabLink("calc:three_phase_unbalance_lab", "Open 3φ Unbalance Lab"),
        "neutral_current" to DictionaryLabLink("calc:three_phase_unbalance_lab", "Open Neutral Current Lab"),
        "triplen_harmonics" to DictionaryLabLink("calc:three_phase_unbalance_lab", "Open Neutral & Harmonics Lab"),
        "zero_sequence_current" to DictionaryLabLink("calc:three_phase_unbalance_lab", "Open 3φ Unbalance Lab"),
        "breaker_selectivity" to DictionaryLabLink("calc:lighting_protection_lab", "Open Breaker TCC Lab"),
        "tcc_curve" to DictionaryLabLink("calc:lighting_protection_lab", "Open Breaker TCC Lab"),
        "perturb_and_observe" to DictionaryLabLink("calc:mppt_lab", "Open MPPT Algorithm Lab"),
        "incremental_conductance" to DictionaryLabLink("calc:mppt_lab", "Open MPPT Algorithm Lab"),
        "global_mppt" to DictionaryLabLink("calc:mppt_lab", "Open GMPPT Shading Lab"),
        "fill_factor_pv" to DictionaryLabLink("calc:mppt_lab", "Open I-V / P-V Curve Lab"),
        "dc_ac_ratio" to DictionaryLabLink("calc:mppt_lab", "Open DC/AC Clipping Lab"),
        "clipping_loss_pv" to DictionaryLabLink("calc:mppt_lab", "Open DC/AC Clipping Lab"),
        "temp_coeff_voc" to DictionaryLabLink("calc:mppt_lab", "Open MPPT String Lab"),
        "bypass_diode_pv" to DictionaryLabLink("calc:mppt_lab", "Open I-V / P-V Shading Lab"),
        "evse_mode" to DictionaryLabLink("calc:ev_charger_lab", "Open EV Charger & DLM Lab"),
        "rcd_type_b" to DictionaryLabLink("calc:ev_charger_lab", "Open EV Protection Lab"),
        "dlm_ev" to DictionaryLabLink("calc:ev_charger_lab", "Open Site DLM Lab"),
        "tdh_pump" to DictionaryLabLink("calc:solar_pump_lab", "Open Solar Pump Lab"),
        "affinity_laws_pump" to DictionaryLabLink("calc:solar_pump_lab", "Open Pump Affinity Lab"),
        "ip_rating" to DictionaryLabLink("calc:iec_reference_lab", "Open IP / IK Table"),
        "conduit_fill" to DictionaryLabLink("calc:iec_reference_lab", "Open Conduit Fill Table"),
        "bms_balancing" to DictionaryLabLink("calc:buck_boost_battery_lab", "Open Battery & BMS Lab"),
        "solar_azimuth" to DictionaryLabLink("calc:bd_solar_shadow_lab", "Open BD Solar Shadow Lab"),
        "solar_elevation" to DictionaryLabLink("calc:bd_solar_shadow_lab", "Open BD Solar Shadow Lab"),
        "row_pitch_pv" to DictionaryLabLink("calc:bd_solar_shadow_lab", "Open Row Spacing Lab"),
        "inter_row_shading" to DictionaryLabLink("calc:bd_solar_shadow_lab", "Open Sun-Path & Row Lab"),
        "ghi_dni_dhi" to DictionaryLabLink("calc:bd_solar_shadow_lab", "Open Live Solar Weather"),
        "peak_sun_hours" to DictionaryLabLink("calc:bd_solar_shadow_lab", "Open BD Solar Calendar"),
        "sreda_net_metering" to DictionaryLabLink("calc:solar_datasheet_lab", "Open SREDA Datasheet Directory"),
        "topcon_hpdc" to DictionaryLabLink("calc:solar_datasheet_lab", "Open PV Panel Datasheets"),
        "bifacial_gain" to DictionaryLabLink("calc:solar_datasheet_lab", "Open PV Panel Datasheets"),
        "inverter_ip_grid_std" to DictionaryLabLink("calc:solar_datasheet_lab", "Open Inverter Datasheets"),
        "solar_boq_epc" to DictionaryLabLink("calc:solar_boq_lab", "Open Solar BOQ & PDF"),
        "battery_cycle_life" to DictionaryLabLink("calc:battery_bess_catalog_lab", "Open Battery & BESS Catalog"),
        "gpv_string_fuse" to DictionaryLabLink("calc:dc_combiner_spd_lab", "Open DC Combiner & SPD"),
        "commissioning_ir_test" to DictionaryLabLink("calc:solar_audit_lab", "Open Site Audit & Comm."),
        "transformer_protection_51" to DictionaryLabLink("calc:substation_protection_lab", "Open Substation & Relay Lab"),
        "net_metering_substation_sld" to DictionaryLabLink("calc:substation_protection_lab", "Open Substation & Relay Lab")
    )

    fun findLabForEntry(entry: DictionaryEntry): DictionaryLabLink? {
        exactLinks[entry.id]?.let { return it }
        val text = "${entry.term} ${entry.symbolOrAbbr}".lowercase()
        return when {
            "rlc" in text || "transient" in text || "damping" in text || "time constant" in text ->
                DictionaryLabLink("calc:rlc_transient_lab", "Open RC, RL & RLC Lab")
            "apfc" in text || "detuned" in text || "kvar" in text || "capacitor bank" in text ->
                DictionaryLabLink("calc:apfc_reactor_lab", "Open APFC & Reactor Lab")
            "reactive" in text || "power factor" in text ->
                DictionaryLabLink("calc:power_factor_correction", "Open Power Factor Lab")
            "generator" in text || "genset" in text || "changeover" in text || "uninterruptible" in text ->
                DictionaryLabLink("calc:generator_ats_ups_lab", "Open Gen, ATS & UPS Lab")
            "earth" in text || "ground" in text || "lightning" in text || "short circuit" in text || "fault current" in text ->
                DictionaryLabLink("calc:earthing_fault_lightning_lab", "Open Earthing, Fault & Lightning")
            "vswr" in text || "smith" in text || "impedance match" in text ->
                DictionaryLabLink("calc:tx_line_match_lab", "Open Tx Line & Z-Match")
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
