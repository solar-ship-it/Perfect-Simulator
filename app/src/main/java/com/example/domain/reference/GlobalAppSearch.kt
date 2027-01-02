package com.example.domain.reference

import com.example.domain.calculators.ElectricalConversionCalculators
import com.example.domain.calculators.ElectricalUnitConverters
import com.example.domain.calculators.EngineeringCalculators
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry

enum class GlobalSearchKind(val label: String) {
    CALCULATOR("Calculator"),
    CONVERTER("Converter"),
    TEMPLATE("Template"),
    DICTIONARY("Dictionary"),
    COMPONENT("Part")
}

data class GlobalSearchHit(
    val key: String,
    val title: String,
    val subtitle: String,
    val kind: GlobalSearchKind,
    val payloadId: String
)

object GlobalAppSearch {

    private val featuredCalculators = listOf(
        Triple("client_jobs_hub", "Client Job Folders", "Unified client project folders linking RCC layout, ROI, BOQ, site audits, review markups, copy & email dossiers"),
        Triple("report_tools_hub", "Report Tools", "All PDF proposals, tender BOQ, site audits, inspections, thermography, CAD exports & analysis reports in one hub"),
        Triple("solar_design_tools_hub", "Solar Design Tools", "All 21 solar layout, shade, RCC roof, MPPT, datasheets, pump, BESS, BOQ, ROI & audit tools in one hub"),
        Triple("rcc_solar_layout_lab", "RCC Roof Layout & Shade", "RCC flat building solar panel layout calculator, parapet & water tank shadows, wind uplift ballast load & mounting BOM"),
        Triple("scada_telemetry_lab", "IEC 61850 & Modbus SCADA", "Substation automation telemetry, Modbus TCP holding registers 40001-40005, alarms and remote 11kV VCB control"),
        Triple("cloud_sync_markup_lab", "Project Review & Markup Log", "Engineering review markups, blockers, resolution notes, branded Sign-Off PDF export, copy summary & email share"),
        Triple("solar_3d_rooftop_lab", "3D Rooftop Solar Heatmap", "Interactive rooftop geometry, tilt, azimuth, inter-row pitch, shading loss and PR yield estimation"),
        Triple("thermal_drone_inspector_lab", "Thermal Drone Thermography", "Infrared hotspot inspection, bypass diode fault detection, delta-T analysis and corrective actions"),
        Triple("bess_dispatch_lab", "Dynamic BESS Peak Shaving", "24-hr microgrid load dispatch, battery SoC, peak shaving reduction & monthly tariff savings in BDT/USD"),
        Triple("solar_boq_tender_lab", "Automated Tender BOQ Pricing", "Itemized equipment, VAT, contingency, EPC margin, unit cost/Wp & net-metering application PDF"),
        Triple("site_inspection_inspector_lab", "Site Photo Tag & Voice Inspector", "Offline field evidence photo tagging, voice memo transcripts and defect severity logging"),
        Triple("bd_solar_shadow_lab", "BD Solar Shadow & Weather", "Bangladesh 10-city shadow analysis, sun-path, solar calendar & live Open-Meteo GHI"),
        Triple("solar_datasheet_lab", "PV & Inverter Datasheets", "SREDA BD enlisted LONGi, Jinko, TW, JA, Omera, Trina, Canadian Solar, Astronergy, Risen, Yingli, GCL, Sunman, Solis, Growatt, Deye, GoodWe, SolaX, Gospower, Huawei, Hopetrek, Lesso, Crown, Sungrow, Sofar, SMA, Fronius, Sunways, SAJ, Chint Power, KACO, Inhenergy"),
        Triple("solar_boq_lab", "Solar BOQ & Proposal PDF", "Turnkey solar pricing, BDT/USD/EUR bill of quantities, VAT, margin & A4 PDF proposal"),
        Triple("solar_audit_lab", "Site Audit & Commissioning", "Solar site survey checklist, IEC 62446 PV string Voc/Isc/IR test log, earthing, RCD, local history & branded PDF"),
        Triple("dc_combiner_spd_lab", "DC Combiner, SPD & Earth", "gPV string fuse 1.56x Isc, DC isolator, Cu/Al cable V-drop, Type I+II SPD, PE bonding & Dwight earth pits"),
        Triple("substation_protection_lab", "Substation & Protection Relay", "11kV/400V transformer FLA, symmetrical fault kA, 50/51 overcurrent, 51N earth fault, VCB/CT, ACB & solar net-metering limit"),
        Triple("battery_bess_catalog_lab", "Battery & BESS Catalog", "Pylontech, Dyness, Huawei LUNA, Deye, Growatt, BYD, Felicity, CATL, Sungrow & tubular runtime"),
        Triple("ev_charger_lab", "EV Charger & Site DLM", "AC Type 2 & DC CCS2 fast sizing, dynamic load management & CC-CV taper"),
        Triple("solar_pump_lab", "Solar Pump & VFD MPPT", "TDH, Hazen-Williams friction, PV array/VFD sizing & affinity curves"),
        Triple("iec_reference_lab", "IEC / NEC Quick Tables", "IP/IK ratings, wire colors, 40% conduit fill, MCB/RCD & solar tilt"),
        Triple("mppt_lab", "MPPT & Solar Tracking", "String sizing, I-V/P-V shading, P&O/IncCond, buck charge ctrl & DC/AC clipping"),
        Triple("lighting_protection_lab", "Lighting & TCC Protection", "Room lumen method, UGR glare, LED driver & breaker TCC selectivity"),
        Triple("three_phase_unbalance_lab", "3φ Unbalance & Neutral", "R/Y/B phasor neutral current, 3rd harmonic triplens & phase balancer"),
        Triple("busbar_tray_lab", "Busbar & Cable Tray", "Cu/Al busbar DIN 43671 ampacity, cable tray fill & IEC 60364 thermal derating"),
        Triple("generator_ats_ups_lab", "Gen, ATS & UPS", "Diesel generator kVA & fuel, ATS changeover frame & Online UPS battery"),
        Triple("earthing_fault_lightning_lab", "Earthing, Lightning & Fault", "IEEE 80 earthing grid/rod, IEC 60909 short-circuit fault kA & IEC 62305 lightning"),
        Triple("apfc_reactor_lab", "APFC & Detuned Reactor", "APFC capacitor bank kVAR steps, 7%/14% detuned reactor & harmonic resonance"),
        Triple("rlc_transient_lab", "RC, RL & RLC Transient", "RC/RL step response, time constant tau, damping zeta, Q factor & resonance"),
        Triple("motor_vfd_cable_lab", "Motor, VFD & Cable", "3-phase motor FLA, breaker, contactor, VFD speed/torque & cable voltage drop"),
        Triple("buck_boost_battery_lab", "Buck, Boost & Battery", "DC-DC step-down/step-up inductor, capacitor, duty cycle & battery runtime"),
        Triple("power_ldo_thermal_lab", "Zener, LDO & Thermal", "Shunt Zener regulator, LDO dropout & heatsink junction temp Tj"),
        Triple("smd_decoder_lab", "SMD Cap, Ind & Fuse", "104, 4R7, EIA-198 capacitor, inductor & fuse code decoder"),
        Triple("analog_555_led_opamp_lab", "555, LED & Op-Amp Lab", "Astable/monostable 555 timer, LED E12/E24 resistor & op-amp gain"),
        Triple("ic_pinout_lab", "IC Pinout Viewer", "NE555, LM358, LM741, TL072, LM7805, 74HC595, L293D, ESP32 & Arduino"),
        Triple("thd_spectrum_lab", "THD & Spectrum Analyzer", "Harmonics H2-H11, FFT & IEEE 519"),
        Triple("bode_plot_lab", "Bode Frequency Response", "Gain (dB), phase & -3 dB cutoff"),
        Triple("pcb_gerber_lab", "PCB Netlist & Gerber", "RS-274X, Drill, KiCad & SPICE fab"),
        Triple("monte_carlo_lab", "Monte Carlo Tolerance", "Yield %, Cpk & sensitivity"),
        Triple("transformer_design_lab", "Transformer & Coupled Lab", "Turns ratio, M, k & Z-match"),
        Triple("ipc_2221_trace_lab", "PCB Trace Width (IPC-2221)", "Ampacity, ΔT, R & voltage drop"),
        Triple("analog_filter_lab", "Analog Filter Design", "Butterworth, Chebyshev & Sallen-Key"),
        Triple("resistor_code_lab", "Resistor Color & SMD", "4-band, 5-band & EIA-96 SMD"),
        Triple("bjt_bias_lab", "BJT Bias & DC Load Line", "Q-point, divider & saturation"),
        Triple("tx_line_match_lab", "Tx Line & Z-Matching", "Smith Chart, VSWR, L-Net & Stubs"),
        Triple("bess_lab", "BESS Sizing & PCS", "Container, cabinet, xfmr & PV"),
        Triple("solar_roi_lab", "Solar PV ROI", "Net metering, payback & CO2"),
        Triple("load_lab", "Load & Bill Calc", "Home, factory load & tariff")
    )

    private val featuredConverters = listOf(
        Triple("special_wire_gauge", "Wire Gauge (AWG / mm²)", "AWG, kcmil, Ω/km & ampacity"),
        Triple("special_ac_wave", "AC RMS / Peak / Avg", "Sine, Square, Triangle & Rectified")
    )

    fun search(rawQuery: String, limitPerKind: Int = 4): List<GlobalSearchHit> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return emptyList()
        val hits = mutableListOf<GlobalSearchHit>()

        // 1. Calculators (featured + formulas)
        val calcHits = buildList {
            featuredCalculators.forEach { (id, title, sub) ->
                if (title.contains(q, true) || sub.contains(q, true) || id.contains(q, true)) {
                    add(GlobalSearchHit("calc:$id", title, sub, GlobalSearchKind.CALCULATOR, id))
                }
            }
            EngineeringCalculators.all
                .filter { it.category != "Electrical Conversions" }
                .forEach { spec ->
                    if (spec.title.contains(q, true) || spec.category.contains(q, true)) {
                        add(
                            GlobalSearchHit(
                                key = "calc:${spec.id}",
                                title = spec.title.removeSuffix(" Calculator"),
                                subtitle = spec.category,
                                kind = GlobalSearchKind.CALCULATOR,
                                payloadId = spec.id
                            )
                        )
                    }
                }
        }.distinctBy { it.key }.take(limitPerKind)
        hits.addAll(calcHits)

        // 2. Converters (special + electrical + SI categories)
        val convHits = buildList {
            featuredConverters.forEach { (id, title, sub) ->
                if (title.contains(q, true) || sub.contains(q, true)) {
                    add(GlobalSearchHit("conv:$id", title, sub, GlobalSearchKind.CONVERTER, id))
                }
            }
            ElectricalConversionCalculators.all
                .filter { it.category == "Electrical Conversions" }
                .forEach { spec ->
                    if (spec.title.contains(q, true)) {
                        add(
                            GlobalSearchHit(
                                key = "conv:${spec.id}",
                                title = spec.title.removeSuffix(" Calculator"),
                                subtitle = "Electrical conversion",
                                kind = GlobalSearchKind.CONVERTER,
                                payloadId = spec.id
                            )
                        )
                    }
                }
            ElectricalUnitConverters.categories.forEach { cat ->
                if (cat.title.contains(q, true) || cat.description.contains(q, true) ||
                    cat.units.any { it.symbol.equals(q, true) || it.name.contains(q, true) }
                ) {
                    add(
                        GlobalSearchHit(
                            key = "conv:unit_${cat.id}",
                            title = cat.title,
                            subtitle = "${cat.units.size} units • ${cat.description}",
                            kind = GlobalSearchKind.CONVERTER,
                            payloadId = "unit_${cat.id}"
                        )
                    )
                }
            }
        }.distinctBy { it.key }.take(limitPerKind)
        hits.addAll(convHits)

        // 3. Circuit Templates
        val tplHits = CircuitTemplates.getAllTemplates()
            .filter { it.name.contains(q, true) || it.folder.contains(q, true) || it.description.contains(q, true) }
            .take(limitPerKind)
            .map { tpl ->
                GlobalSearchHit(
                    key = "tpl:${tpl.id}",
                    title = tpl.name,
                    subtitle = "${tpl.folder} • ${tpl.components.size} parts",
                    kind = GlobalSearchKind.TEMPLATE,
                    payloadId = tpl.id
                )
            }
        hits.addAll(tplHits)

        // 4. Dictionary Terms
        val dictHits = ElectricalDictionary.search(q)
            .take(limitPerKind)
            .map { entry ->
                GlobalSearchHit(
                    key = "dict:${entry.id}",
                    title = entry.term,
                    subtitle = "${entry.symbolOrAbbr} • ${entry.category.label}",
                    kind = GlobalSearchKind.DICTIONARY,
                    payloadId = entry.term
                )
            }
        hits.addAll(dictHits)

        // 5. Component Library Parts
        val partHits = ComponentLibraryRegistry.search(q)
            .take(limitPerKind)
            .map { spec ->
                GlobalSearchHit(
                    key = "part:${spec.typeId}",
                    title = spec.name,
                    subtitle = "${spec.refPrefix} • ${spec.category.displayName}",
                    kind = GlobalSearchKind.COMPONENT,
                    payloadId = spec.name
                )
            }
        hits.addAll(partHits)

        return hits
    }
}
