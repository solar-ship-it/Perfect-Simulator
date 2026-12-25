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
        "bjt" to DictionaryLabLink("calc:bjt_bias_lab", "Open BJT Bias Lab"),
        "transformer" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "isolation_transformer" to DictionaryLabLink("calc:transformer_design_lab", "Open Transformer Lab"),
        "voltage_regulator_ic" to DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer"),
        "bess" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),
        "bms" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),
        "pcs_inverter" to DictionaryLabLink("calc:bess_lab", "Open BESS Sizing Lab"),

        // CSE & Algorithms
        "cse_ieee754" to DictionaryLabLink("calc:cse_base_bitwise_lab", "Open Base & IEEE 754 Lab"),
        "cse_twos_complement" to DictionaryLabLink("calc:cse_base_bitwise_lab", "Open Base & Bitwise Lab"),
        "cse_bitwise" to DictionaryLabLink("calc:cse_base_bitwise_lab", "Open Base & Bitwise Lab"),
        "cse_base64" to DictionaryLabLink("conv:special_ascii_text", "Open ASCII & Base64 Conv"),
        "cse_endianness" to DictionaryLabLink("calc:cse_base_bitwise_lab", "Open Base & Bitwise Lab"),
        "cse_shannon_entropy" to DictionaryLabLink("calc:cse_network_link_lab", "Open Link & BDP Lab"),

        // Networking
        "net_cidr" to DictionaryLabLink("calc:cse_subnet_vlsm_lab", "Open Subnet & CIDR Lab"),
        "net_vlsm" to DictionaryLabLink("calc:cse_subnet_vlsm_lab", "Open VLSM Planner"),
        "net_ipv6" to DictionaryLabLink("calc:cse_ipv6_ports_lab", "Open IPv6 & Ports Lab"),
        "net_bdp" to DictionaryLabLink("calc:cse_network_link_lab", "Open Bandwidth & BDP Lab"),
        "net_tcp" to DictionaryLabLink("calc:cse_ipv6_ports_lab", "Open TCP/UDP Ports Lab"),
        "net_udp" to DictionaryLabLink("calc:cse_ipv6_ports_lab", "Open TCP/UDP Ports Lab"),
        "net_dns" to DictionaryLabLink("calc:cse_ipv6_ports_lab", "Open Ports Cheat Sheet"),
        "net_tls" to DictionaryLabLink("calc:cse_ipv6_ports_lab", "Open Ports Cheat Sheet"),
        "net_fspl" to DictionaryLabLink("calc:cse_network_link_lab", "Open RF Link & FSPL Lab"),
        "net_fiber_budget" to DictionaryLabLink("calc:cse_network_link_lab", "Open Link Budget Lab"),
        "net_shannon_hartley" to DictionaryLabLink("calc:cse_network_link_lab", "Open Link & BDP Lab")
    )

    fun findLabForEntry(entry: DictionaryEntry): DictionaryLabLink? {
        exactLinks[entry.id]?.let { return it }
        val text = "${entry.term} ${entry.symbolOrAbbr}".lowercase()
        return when {
            "555" in text || "op-amp" in text || "op amp" in text ->
                DictionaryLabLink("calc:analog_555_led_opamp_lab", "Open 555 & Op-Amp Lab")
            "k-map" in text || "karnaugh" in text || "boolean" in text || "truth table" in text ->
                DictionaryLabLink("calc:boolean_kmap_lab", "Open Boolean & K-Map Lab")
            "regex" in text || "json" in text || "cron" in text ->
                DictionaryLabLink("calc:cse_dev_utils_lab", "Open Regex, JSON & Cron")
            "awg" in text || "wire gauge" in text ->
                DictionaryLabLink("conv:special_wire_gauge", "Open Wire Gauge Conv")
            "pcb" in text || "trace" in text || "gerber" in text ->
                DictionaryLabLink("calc:ipc_2221_trace_lab", "Open PCB Trace Lab")
            "pinout" in text || "esp32" in text || "arduino" in text ->
                DictionaryLabLink("calc:ic_pinout_lab", "Open IC Pinout Viewer")
            "solar" in text || "pv" in text ->
                DictionaryLabLink("calc:solar_roi_lab", "Open Solar PV ROI Lab")
            "filter" in text || "bode" in text ->
                DictionaryLabLink("calc:analog_filter_lab", "Open Filter Design Lab")
            "subnet" in text || "ipv4" in text ->
                DictionaryLabLink("calc:cse_subnet_vlsm_lab", "Open Subnet & CIDR Lab")
            else -> null
        }
    }
}
