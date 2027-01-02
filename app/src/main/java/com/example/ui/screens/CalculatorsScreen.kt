package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.data.storage.LabChartSeries
import com.example.data.storage.LabReportExporter
import com.example.data.storage.LabReportPayload
import com.example.domain.calculators.EngineeringCalculatorSpec
import com.example.domain.calculators.EngineeringCalculators
import com.example.domain.model.AppCurrency
import com.example.domain.model.CircuitProject
import com.example.domain.registry.CircuitTemplates
import com.example.ui.theme.LocalLabColors

private sealed class CalculatorGridItem(
    val id: String,
    val title: String,
    val category: String,
    val subtitle: String,
    val isFeatured: Boolean
) {
    data object BessLab : CalculatorGridItem(
        id = "bess_lab",
        title = "BESS Sizing & PCS",
        category = "System Labs",
        subtitle = "Container, cabinet, xfmr & PV",
        isFeatured = true
    )

    data object SolarRoiLab : CalculatorGridItem(
        id = "solar_roi_lab",
        title = "Solar PV ROI (BDT)",
        category = "System Labs",
        subtitle = "Net metering, payback & CO2",
        isFeatured = true
    )

    data object LoadLab : CalculatorGridItem(
        id = "load_lab",
        title = "Load & Bill Calc (BDT)",
        category = "System Labs",
        subtitle = "Home, factory load & tariff",
        isFeatured = true
    )

    data object ThdSpectrumLab : CalculatorGridItem(
        id = "thd_spectrum_lab",
        title = "THD & Spectrum Analyzer",
        category = "System Labs",
        subtitle = "Harmonics H2-H11, FFT & IEEE 519",
        isFeatured = true
    )

    data object BodePlotLab : CalculatorGridItem(
        id = "bode_plot_lab",
        title = "Bode Frequency Response",
        category = "System Labs",
        subtitle = "Gain (dB), phase (°) & -3 dB cutoff",
        isFeatured = true
    )

    data object PcbGerberLab : CalculatorGridItem(
        id = "pcb_gerber_lab",
        title = "PCB Netlist & Gerber",
        category = "System Labs",
        subtitle = "RS-274X, Drill, KiCad & SPICE fab",
        isFeatured = true
    )

    data object MonteCarloLab : CalculatorGridItem(
        id = "monte_carlo_lab",
        title = "Monte Carlo Tolerance",
        category = "System Labs",
        subtitle = "Yield %, Cpk, σ & sensitivity",
        isFeatured = true
    )

    data object TransformerDesignLab : CalculatorGridItem(
        id = "transformer_design_lab",
        title = "Transformer & Coupled Lab",
        category = "System Labs",
        subtitle = "Turns ratio, M, k & Z-match",
        isFeatured = true
    )

    data object Ipc2221TraceLab : CalculatorGridItem(
        id = "ipc_2221_trace_lab",
        title = "PCB Trace Width (IPC-2221)",
        category = "System Labs",
        subtitle = "Ampacity, ΔT, R & voltage drop",
        isFeatured = true
    )

    data object AnalogFilterLab : CalculatorGridItem(
        id = "analog_filter_lab",
        title = "Analog Filter Design",
        category = "System Labs",
        subtitle = "Butterworth, Chebyshev & Sallen-Key",
        isFeatured = true
    )

    data object ResistorCodeLab : CalculatorGridItem(
        id = "resistor_code_lab",
        title = "Resistor Color & SMD",
        category = "System Labs",
        subtitle = "4-band, 5-band & EIA-96 SMD",
        isFeatured = true
    )

    data object BjtBiasLab : CalculatorGridItem(
        id = "bjt_bias_lab",
        title = "BJT Bias & DC Load Line",
        category = "System Labs",
        subtitle = "Q-point, divider & saturation",
        isFeatured = true
    )

    data object TransmissionLineLab : CalculatorGridItem(
        id = "tx_line_match_lab",
        title = "Tx Line & Z-Matching",
        category = "System Labs",
        subtitle = "Smith Chart, VSWR, L-Net & Stubs",
        isFeatured = true
    )

    data object IcPinoutLab : CalculatorGridItem(
        id = "ic_pinout_lab",
        title = "IC Pinout Viewer",
        category = "System Labs",
        subtitle = "NE555, Op-Amps, 74HC595 & ESP32",
        isFeatured = true
    )

    data object Analog555LedOpAmpLab : CalculatorGridItem(
        id = "analog_555_led_opamp_lab",
        title = "555, LED & Op-Amp Lab",
        category = "System Labs",
        subtitle = "Timer waveform, E12 LED & gain",
        isFeatured = true
    )

    data object SmdDecoderLab : CalculatorGridItem(
        id = "smd_decoder_lab",
        title = "SMD Cap, Ind & Fuse",
        category = "System Labs",
        subtitle = "EIA-198, R-code, fuse & custom presets",
        isFeatured = true
    )

    data object PowerThermalLab : CalculatorGridItem(
        id = "power_ldo_thermal_lab",
        title = "Zener, LDO & Thermal",
        category = "System Labs",
        subtitle = "Shunt Zener, LDO loss & heatsink Tj",
        isFeatured = true
    )

    data object BuckBoostBatteryLab : CalculatorGridItem(
        id = "buck_boost_battery_lab",
        title = "Buck, Boost & Battery",
        category = "System Labs",
        subtitle = "DC-DC L/C sizing, duty cycle & runtime",
        isFeatured = true
    )

    data object MotorVfdCableLab : CalculatorGridItem(
        id = "motor_vfd_cable_lab",
        title = "Motor, VFD & Cable",
        category = "System Labs",
        subtitle = "FLA, breaker, VFD torque & V-drop",
        isFeatured = true
    )

    data object RlcTransientLab : CalculatorGridItem(
        id = "rlc_transient_lab",
        title = "RC, RL & RLC Transient",
        category = "System Labs",
        subtitle = "Step curves, τ, ζ, Q & resonance",
        isFeatured = true
    )

    data object ApfcReactorLab : CalculatorGridItem(
        id = "apfc_reactor_lab",
        title = "APFC & Detuned Reactor",
        category = "System Labs",
        subtitle = "kVAR bank, 7%/14% reactor & resonance",
        isFeatured = true
    )

    data object EarthingFaultLightningLab : CalculatorGridItem(
        id = "earthing_fault_lightning_lab",
        title = "Earthing, Lightning & Fault",
        category = "System Labs",
        subtitle = "IEEE 80 grid, Isc kA & IEC 62305",
        isFeatured = true
    )

    data object GeneratorAtsUpsLab : CalculatorGridItem(
        id = "generator_ats_ups_lab",
        title = "Gen, ATS & UPS",
        category = "System Labs",
        subtitle = "DG kVA, ATS frame & UPS battery",
        isFeatured = true
    )

    data object BusbarTrayLab : CalculatorGridItem(
        id = "busbar_tray_lab",
        title = "Busbar & Cable Tray",
        category = "System Labs",
        subtitle = "Cu/Al ampacity, tray fill & thermal derating",
        isFeatured = true
    )

    data object LightingProtectionLab : CalculatorGridItem(
        id = "lighting_protection_lab",
        title = "Lighting & TCC Protection",
        category = "System Labs",
        subtitle = "Lumen/UGR layout, LED driver & breaker TCC",
        isFeatured = true
    )

    data object ThreePhaseUnbalanceLab : CalculatorGridItem(
        id = "three_phase_unbalance_lab",
        title = "3φ Unbalance & Neutral",
        category = "System Labs",
        subtitle = "R/Y/B phasors, 3rd harmonic & load balancer",
        isFeatured = true
    )

    data object MpptLab : CalculatorGridItem(
        id = "mppt_lab",
        title = "MPPT & Solar Tracking",
        category = "System Labs",
        subtitle = "String window, I-V/P-V, P&O, buck ctrl & clipping",
        isFeatured = true
    )

    data object EvChargerLab : CalculatorGridItem(
        id = "ev_charger_lab",
        title = "EV Charger & Site DLM",
        category = "System Labs",
        subtitle = "AC/DC fast sizing, load management & CC-CV",
        isFeatured = true
    )

    data object SolarPumpLab : CalculatorGridItem(
        id = "solar_pump_lab",
        title = "Solar Pump & VFD MPPT",
        category = "System Labs",
        subtitle = "TDH, Hazen-Williams, PV array & affinity curve",
        isFeatured = true
    )

    data object IecReferenceLab : CalculatorGridItem(
        id = "iec_reference_lab",
        title = "IEC / NEC Quick Tables",
        category = "System Labs",
        subtitle = "IP/IK, wire colors, conduit fill, RCD & tilt",
        isFeatured = true
    )

    data object BdSolarShadowLab : CalculatorGridItem(
        id = "bd_solar_shadow_lab",
        title = "BD Solar Shadow & Weather",
        category = "System Labs",
        subtitle = "Bangladesh sun-path, shade loss, calendar & live GHI",
        isFeatured = true
    )

    data object SolarDatasheetLab : CalculatorGridItem(
        id = "solar_datasheet_lab",
        title = "PV & Inverter Datasheets",
        category = "System Labs",
        subtitle = "SREDA BD list, 5 panel & 10 inverter brands + matcher",
        isFeatured = true
    )

    data object SolarBoqLab : CalculatorGridItem(
        id = "solar_boq_lab",
        title = "Solar BOQ & Proposal PDF",
        category = "System Labs",
        subtitle = "Turnkey pricing, VAT, margin & shareable A4 PDF",
        isFeatured = true
    )

    data object BatteryBessCatalogLab : CalculatorGridItem(
        id = "battery_bess_catalog_lab",
        title = "Battery & BESS Catalog",
        category = "System Labs",
        subtitle = "LFP wall/rack, C&I cabinet, container & runtime",
        isFeatured = true
    )

    data object SolarAuditLab : CalculatorGridItem(
        id = "solar_audit_lab",
        title = "Site Audit & Commissioning",
        category = "System Labs",
        subtitle = "Survey checklist, string Voc/IR log, history & PDF",
        isFeatured = true
    )

    data object DcCombinerSpdLab : CalculatorGridItem(
        id = "dc_combiner_spd_lab",
        title = "DC Combiner, SPD & Earth",
        category = "System Labs",
        subtitle = "gPV fuse, isolator, Cu/Al cable, SPD & Dwight pits",
        isFeatured = true
    )

    data object SubstationProtectionLab : CalculatorGridItem(
        id = "substation_protection_lab",
        title = "Substation & Protection Relay",
        category = "System Labs",
        subtitle = "11kV/400V TX FLA, fault kA, VCB/CT, 50/51 & solar check",
        isFeatured = true
    )

    data object BessDispatchLab : CalculatorGridItem(
        id = "bess_dispatch_lab",
        title = "Dynamic BESS Peak Shaving",
        category = "System Labs",
        subtitle = "24-hr microgrid load dispatch, SoC & tariff savings",
        isFeatured = true
    )

    data object SolarBoqTenderLab : CalculatorGridItem(
        id = "solar_boq_tender_lab",
        title = "Automated Tender BOQ Pricing",
        category = "System Labs",
        subtitle = "Itemized cost, VAT, contingency & net-metering PDF",
        isFeatured = true
    )

    data object SiteInspectionInspectorLab : CalculatorGridItem(
        id = "site_inspection_inspector_lab",
        title = "Site Photo Tag & Voice Inspector",
        category = "System Labs",
        subtitle = "Offline field evidence, voice memos & defect severity",
        isFeatured = true
    )

    data object ScadaTelemetryLab : CalculatorGridItem(
        id = "scada_telemetry_lab",
        title = "IEC 61850 & Modbus SCADA",
        category = "System Labs",
        subtitle = "Substation telemetry, holding registers & VCB control",
        isFeatured = true
    )

    data object CloudSyncMarkupLab : CalculatorGridItem(
        id = "cloud_sync_markup_lab",
        title = "Cloud Project Sync & Markups",
        category = "System Labs",
        subtitle = "Real-time multi-engineer project sync & team comments",
        isFeatured = true
    )

    data object Solar3dRooftopLab : CalculatorGridItem(
        id = "solar_3d_rooftop_lab",
        title = "3D Rooftop Solar Heatmap",
        category = "System Labs",
        subtitle = "Inter-row pitch, azimuth tilt & shading loss heatmap",
        isFeatured = true
    )

    data object ThermalDroneInspectorLab : CalculatorGridItem(
        id = "thermal_drone_inspector_lab",
        title = "Thermal Drone Thermography",
        category = "System Labs",
        subtitle = "Infrared hotspot inspection, delta-T & defect analysis",
        isFeatured = true
    )

    data object ReportToolsHub : CalculatorGridItem(
        id = "report_tools_hub",
        title = "Report Tools",
        category = "System Labs",
        subtitle = "All PDF, BOQ, audit, inspection & export tools",
        isFeatured = true
    )

    data object RccSolarLayoutLab : CalculatorGridItem(
        id = "rcc_solar_layout_lab",
        title = "RCC Roof Layout & Shade",
        category = "System Labs",
        subtitle = "Panel packing, parapet/tank shadows, slab load & ballast BOM",
        isFeatured = true
    )

    data object SolarDesignToolsHub : CalculatorGridItem(
        id = "solar_design_tools_hub",
        title = "Solar Design Tools",
        category = "System Labs",
        subtitle = "All 21 solar layout, shade, sizing, BESS, BOQ & audit tools",
        isFeatured = true
    )

    data object ClientJobsHub : CalculatorGridItem(
        id = "client_jobs_hub",
        title = "Client Job Folders",
        category = "System Labs",
        subtitle = "Unified client dossiers linking layout, ROI, BOQ, audit & review",
        isFeatured = true
    )

    data class FormulaSpec(val spec: EngineeringCalculatorSpec) : CalculatorGridItem(
        id = spec.id,
        title = spec.title.removeSuffix(" Calculator"),
        category = spec.category,
        subtitle = calculatorSubtitleFor(spec),
        isFeatured = false
    )
}

private fun calculatorSubtitleFor(spec: EngineeringCalculatorSpec): String {
    val inputHint = spec.inputs.take(2).joinToString(", ") {
        if (it.unit.isNotEmpty()) it.unit else it.label
    }
    return "${spec.inputs.size} inputs ($inputHint)"
}

private fun calculatorIconAndColor(
    category: String,
    id: String,
    primary: Color,
    voltage: Color,
    current: Color,
    warning: Color,
    logicHigh: Color
): Pair<ImageVector, Color> = when {
    id == "thd_spectrum_lab" -> Icons.Default.GraphicEq to logicHigh
    id == "bode_plot_lab" -> Icons.Default.Timeline to current
    id == "pcb_gerber_lab" -> Icons.Default.DeveloperBoard to logicHigh
    id == "monte_carlo_lab" -> Icons.Default.BarChart to warning
    id == "transformer_design_lab" -> Icons.Default.Transform to primary
    id == "ipc_2221_trace_lab" -> Icons.Default.Straighten to logicHigh
    id == "analog_filter_lab" -> Icons.Default.Tune to primary
    id == "resistor_code_lab" -> Icons.Default.ColorLens to warning
    id == "bjt_bias_lab" -> Icons.Default.Memory to current
    id == "tx_line_match_lab" -> Icons.Default.SettingsInputAntenna to logicHigh
    id == "report_tools_hub" -> Icons.Default.Assessment to primary
    id == "solar_design_tools_hub" -> Icons.Default.SolarPower to warning
    id == "client_jobs_hub" -> Icons.Default.FolderShared to primary
    id == "rcc_solar_layout_lab" -> Icons.Default.GridOn to logicHigh
    id == "scada_telemetry_lab" -> Icons.Default.Dns to voltage
    id == "cloud_sync_markup_lab" -> Icons.Default.FactCheck to logicHigh
    id == "solar_3d_rooftop_lab" -> Icons.Default.ViewInAr to warning
    id == "thermal_drone_inspector_lab" -> Icons.Default.Thermostat to warning
    id == "solar_boq_tender_lab" -> Icons.Default.RequestQuote to warning
    id == "site_inspection_inspector_lab" -> Icons.Default.PhotoCamera to current
    id == "bess_lab" || id.startsWith("bess") -> Icons.Default.BatteryChargingFull to voltage
    id == "solar_roi_lab" || id.contains("solar") || id == "mppt_sizing" -> Icons.Default.WbSunny to warning
    id == "load_lab" || category == "Cost & Efficiency" -> Icons.AutoMirrored.Filled.ReceiptLong to current
    category == "DC & Basics" -> Icons.Default.ElectricBolt to voltage
    category == "AC & Magnetics" -> Icons.Default.Waves to logicHigh
    category == "Power Systems" -> Icons.Default.Power to primary
    category == "Protection & Wiring" -> Icons.Default.Shield to warning
    category == "Energy & Renewables" -> Icons.Default.SolarPower to voltage
    category == "Power Electronics" -> Icons.Default.Transform to current
    category == "Machines & Power" -> Icons.Default.PrecisionManufacturing to primary
    id == "ic_pinout_lab" -> Icons.Default.DeveloperBoard to warning
    id == "analog_555_led_opamp_lab" -> Icons.Default.ElectricBolt to logicHigh
    id == "smd_decoder_lab" -> Icons.Default.QrCode2 to warning
    id == "power_ldo_thermal_lab" -> Icons.Default.Thermostat to voltage
    id == "buck_boost_battery_lab" -> Icons.Default.BatteryChargingFull to current
    id == "motor_vfd_cable_lab" -> Icons.Default.PrecisionManufacturing to primary
    id == "rlc_transient_lab" -> Icons.AutoMirrored.Filled.ShowChart to logicHigh
    id == "apfc_reactor_lab" -> Icons.Default.Power to voltage
    id == "earthing_fault_lightning_lab" -> Icons.Default.Shield to warning
    id == "generator_ats_ups_lab" -> Icons.Default.Power to voltage
    id == "busbar_tray_lab" -> Icons.Default.LinearScale to warning
    id == "lighting_protection_lab" -> Icons.Default.Lightbulb to warning
    id == "three_phase_unbalance_lab" -> Icons.Default.Balance to current
    id == "mppt_lab" -> Icons.Default.SolarPower to warning
    id == "ev_charger_lab" -> Icons.Default.ElectricBolt to current
    id == "solar_pump_lab" -> Icons.Default.WaterDrop to logicHigh
    id == "iec_reference_lab" -> Icons.Default.TableChart to primary
    id == "bd_solar_shadow_lab" -> Icons.Default.WbSunny to warning
    id == "solar_datasheet_lab" -> Icons.Default.Verified to logicHigh
    id == "solar_boq_lab" -> Icons.Default.PictureAsPdf to warning
    id == "battery_bess_catalog_lab" -> Icons.Default.BatteryChargingFull to voltage
    id == "solar_audit_lab" -> Icons.Default.FactCheck to logicHigh
    id == "dc_combiner_spd_lab" -> Icons.Default.ElectricalServices to warning
    id == "substation_protection_lab" -> Icons.Default.Transform to primary
    category == "RF & Signals" -> Icons.Default.GraphicEq to logicHigh
    else -> Icons.Default.Calculate to primary
}

@Composable
fun CalculatorsScreen(
    onOpenBessTemplate: (CircuitProject) -> Unit = {},
    onSwitchToConverters: () -> Unit = {},
    activeSimResult: com.example.simulation.SimulationResult? = null,
    activeProject: CircuitProject = CircuitTemplates.rcLowPassFilter(),
    currency: AppCurrency = AppCurrency.BDT,
    onSetCurrency: (AppCurrency) -> Unit = {},
    favoriteToolKeys: List<String> = emptyList(),
    onToggleFavoriteTool: (String) -> Unit = {},
    favoriteIcIds: Set<String> = emptySet(),
    onToggleFavoriteIc: (String) -> Unit = {},
    savedLabPresets: List<SavedLabPreset> = emptyList(),
    onSaveLabPreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeleteLabPreset: (String) -> Unit = {},
    onRecordRecentTool: (String, String) -> Unit = { _, _ -> },
    initialToolId: String? = null,
    onInitialToolConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val primaryColor = MaterialTheme.colorScheme.primary

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var handoffPrefill by remember { mutableStateOf<Pair<String, Map<String, String>>?>(null) }

    val navigateToLabWithPrefill: (String, Map<String, String>) -> Unit = { targetId, prefill ->
        handoffPrefill = targetId to prefill
        selectedId = targetId
    }

    LaunchedEffect(initialToolId) {
        if (!initialToolId.isNullOrBlank()) {
            handoffPrefill = null
            selectedId = initialToolId
            onInitialToolConsumed()
        }
    }

    val allItems = remember {
        val labs = listOf(
            CalculatorGridItem.ThdSpectrumLab,
            CalculatorGridItem.BodePlotLab,
            CalculatorGridItem.PcbGerberLab,
            CalculatorGridItem.BessLab,
            CalculatorGridItem.MonteCarloLab,
            CalculatorGridItem.TransformerDesignLab,
            CalculatorGridItem.Ipc2221TraceLab,
            CalculatorGridItem.AnalogFilterLab,
            CalculatorGridItem.ResistorCodeLab,
            CalculatorGridItem.BjtBiasLab,
            CalculatorGridItem.TransmissionLineLab,
            CalculatorGridItem.IcPinoutLab,
            CalculatorGridItem.Analog555LedOpAmpLab,
            CalculatorGridItem.SmdDecoderLab,
            CalculatorGridItem.PowerThermalLab,
            CalculatorGridItem.BuckBoostBatteryLab,
            CalculatorGridItem.MotorVfdCableLab,
            CalculatorGridItem.RlcTransientLab,
            CalculatorGridItem.ApfcReactorLab,
            CalculatorGridItem.EarthingFaultLightningLab,
            CalculatorGridItem.GeneratorAtsUpsLab,
            CalculatorGridItem.BusbarTrayLab,
            CalculatorGridItem.LightingProtectionLab,
            CalculatorGridItem.ThreePhaseUnbalanceLab,
            CalculatorGridItem.MpptLab,
            CalculatorGridItem.EvChargerLab,
            CalculatorGridItem.SolarPumpLab,
            CalculatorGridItem.IecReferenceLab,
            CalculatorGridItem.BdSolarShadowLab,
            CalculatorGridItem.SolarDatasheetLab,
            CalculatorGridItem.SolarBoqLab,
            CalculatorGridItem.BatteryBessCatalogLab,
            CalculatorGridItem.SolarAuditLab,
            CalculatorGridItem.DcCombinerSpdLab,
            CalculatorGridItem.SubstationProtectionLab,
            CalculatorGridItem.BessDispatchLab,
            CalculatorGridItem.SolarBoqTenderLab,
            CalculatorGridItem.SiteInspectionInspectorLab,
            CalculatorGridItem.ScadaTelemetryLab,
            CalculatorGridItem.CloudSyncMarkupLab,
            CalculatorGridItem.Solar3dRooftopLab,
            CalculatorGridItem.ThermalDroneInspectorLab,
            CalculatorGridItem.ClientJobsHub,
            CalculatorGridItem.ReportToolsHub,
            CalculatorGridItem.SolarDesignToolsHub,
            CalculatorGridItem.RccSolarLayoutLab,
            CalculatorGridItem.SolarRoiLab,
            CalculatorGridItem.LoadLab
        )
        val formulaItems = EngineeringCalculators.all
            .filter { it.category != "Electrical Conversions" }
            .map { CalculatorGridItem.FormulaSpec(it) }
        labs + formulaItems
    }

    val categories = remember(allItems, favoriteToolKeys) {
        val base = allItems.map { it.category }.distinct()
        val hasFavs = favoriteToolKeys.any { it.startsWith("calc:") }
        if (hasFavs) listOf("All", "Pinned") + base else listOf("All") + base
    }

    val filtered = remember(allItems, search, selectedCategory, favoriteToolKeys) {
        allItems.filter { item ->
            val catMatch = when (selectedCategory) {
                "All" -> true
                "Pinned" -> "calc:${item.id}" in favoriteToolKeys
                else -> item.category == selectedCategory
            }
            catMatch &&
                (search.isBlank() ||
                    item.title.contains(search, ignoreCase = true) ||
                    item.category.contains(search, ignoreCase = true) ||
                    item.subtitle.contains(search, ignoreCase = true))
        }
    }

    val selectedItem = remember(allItems, selectedId) {
        selectedId?.let { id -> allItems.firstOrNull { it.id == id } }
    }

    LaunchedEffect(selectedItem?.id) {
        selectedItem?.let { item ->
            val recTitle = when (item) {
                is CalculatorGridItem.SolarRoiLab -> "Solar PV ROI (${currency.code})"
                is CalculatorGridItem.LoadLab -> "Load & Bill Calc (${currency.code})"
                else -> item.title
            }
            onRecordRecentTool("calc:${item.id}", recTitle)
        }
    }

    if (selectedItem != null) {
        BackHandler { selectedId = null }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (selectedItem == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Calculators",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${allItems.size} engineering calculators • Tap one to open",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ToolsPageSwitcher(
                isConvertersPage = false,
                onSelectCalculators = {},
                onSelectConverters = onSwitchToConverters
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search Busbar, Tray, Gen, ATS, UPS...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("calculator_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("calc_cat_chip_$cat")
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No calculators match \"$search\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val cols = when {
                        maxWidth >= 840.dp -> 4
                        maxWidth >= 560.dp -> 3
                        else -> 2
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.fillMaxSize().testTag("calculators_grid")
                    ) {
                    items(filtered, key = { it.id }) { item ->
                        val (icon, accent) = calculatorIconAndColor(
                            category = item.category,
                            id = item.id,
                            primary = primaryColor,
                            voltage = labColors.voltagePositive,
                            current = labColors.currentFlow,
                            warning = labColors.warningColor,
                            logicHigh = labColors.logicHigh
                        )
                        EngineeringGridCard(
                            title = when (item.id) {
                                "solar_roi_lab" -> "Solar PV ROI (${currency.code})"
                                "load_lab" -> "Load & Bill Calc (${currency.code})"
                                else -> item.title
                            },
                            badge = item.category,
                            subtitle = item.subtitle,
                            icon = icon,
                            accentColor = accent,
                            isFeatured = item.isFeatured,
                            isFavorite = "calc:${item.id}" in favoriteToolKeys,
                            onClick = { selectedId = item.id },
                            modifier = Modifier.testTag("calc_grid_card_${item.id}")
                        )
                    }
                }
                }
            }
        } else {
            val context = LocalContext.current
            var showFormulaDialog by remember(selectedItem.id) { mutableStateOf(false) }
            var showInfoDialog by remember(selectedItem.id) { mutableStateOf(false) }
            var liveRows by remember(selectedItem.id) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
            var liveFormula by remember(selectedItem.id) { mutableStateOf("") }
            var liveChartTitle by remember(selectedItem.id) { mutableStateOf("") }
            var liveChartSeries by remember(selectedItem.id) { mutableStateOf<List<LabChartSeries>>(emptyList()) }

            val activeTitle = when (selectedItem) {
                is CalculatorGridItem.FormulaSpec -> selectedItem.spec.title
                is CalculatorGridItem.SolarRoiLab -> "Solar PV ROI (${currency.code})"
                is CalculatorGridItem.LoadLab -> "Load & Bill Calc (${currency.code})"
                else -> selectedItem.title
            }

            val toolKey = "calc:${selectedItem.id}"
            SingleToolHeaderBar(
                title = activeTitle,
                subtitle = selectedItem.category,
                onBack = {
                    handoffPrefill = null
                    selectedId = null
                },
                backTestTag = "calc_detail_back_btn",
                isFavorite = toolKey in favoriteToolKeys,
                onToggleFavorite = { onToggleFavoriteTool(toolKey) },
                onShowFormula = if (selectedItem is CalculatorGridItem.FormulaSpec) {
                    { showFormulaDialog = true }
                } else null,
                onShowInfo = { showInfoDialog = true },
                onShareReport = {
                    val keyValues = mutableListOf<Pair<String, String>>()
                    if (liveRows.isNotEmpty()) {
                        keyValues.addAll(liveRows)
                    } else {
                        keyValues.add("Category" to selectedItem.category)
                        keyValues.add("Currency" to currency.code)
                    }
                    if (activeSimResult != null) {
                        keyValues.add("Active Simulation" to activeSimResult.mode.displayName)
                        keyValues.add("Converged" to if (activeSimResult.converged) "Yes" else "No")
                    }
                    val formulaText = liveFormula.ifBlank {
                        when (selectedItem) {
                            is CalculatorGridItem.FormulaSpec -> {
                                val defaults = selectedItem.spec.inputs.associate { it.key to it.defaultValue }
                                selectedItem.spec.compute(defaults).formula
                            }
                            is CalculatorGridItem.TransmissionLineLab ->
                                "Γ = (ZL - Z0)/(ZL + Z0) | VSWR = (1+|Γ|)/(1-|Γ|) | RL = -20·log10(|Γ|)"
                            else -> ""
                        }
                    }
                    val fallbackChart = if (liveChartSeries.isEmpty() && activeSimResult != null && activeSimResult.timeSeries.size >= 2) {
                        val ts = activeSimResult.timeSeries
                        val step = (ts.size / 60).coerceAtLeast(1)
                        val sampled = ts.filterIndexed { i, _ -> i % step == 0 || i == ts.lastIndex }
                        listOf(
                            LabChartSeries(
                                "Node 1 (V)",
                                android.graphics.Color.rgb(37, 99, 235),
                                sampled.map { (it.timeSec * 1000.0) to (it.nodeVoltages[1] ?: 0.0) }
                            )
                        )
                    } else emptyList()
                    val finalSeries = liveChartSeries.ifEmpty { fallbackChart }
                    val finalChartTitle = if (liveChartSeries.isNotEmpty()) liveChartTitle else "Active Transient Waveform"
                    val finalXLabel = when (selectedItem) {
                        is CalculatorGridItem.TransmissionLineLab -> "Freq (MHz)"
                        else -> "Time (ms)"
                    }
                    val finalYUnit = when (selectedItem) {
                        is CalculatorGridItem.TransmissionLineLab -> " dB"
                        else -> " V"
                    }

                    LabReportExporter.shareLabPdf(
                        context = context,
                        payload = LabReportPayload(
                            id = selectedItem.id,
                            title = activeTitle,
                            category = selectedItem.category,
                            subtitle = selectedItem.subtitle,
                            formula = formulaText,
                            notes = "Active project: ${activeProject.name} (${activeProject.components.size} components, ${activeProject.wires.size} wires).",
                            keyValues = keyValues,
                            chartTitle = if (finalSeries.isNotEmpty()) finalChartTitle else "",
                            chartXLabel = finalXLabel,
                            chartYUnit = finalYUnit,
                            chartSeries = finalSeries
                        )
                    )
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (selectedItem) {
                is CalculatorGridItem.ThdSpectrumLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ThdSpectrumAnalyzerPane(
                        activeSimResult = activeSimResult,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BodePlotLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BodePlotAnalyzerPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.PcbGerberLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    PcbGerberGeneratorPane(
                        activeProject = activeProject,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.MonteCarloLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    MonteCarloAnalyzerPane(
                        activeProject = activeProject,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.TransformerDesignLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    TransformerDesignPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.Ipc2221TraceLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    Ipc2221TracePane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.AnalogFilterLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    AnalogFilterDesignPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.ResistorCodeLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ResistorCodePane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BjtBiasLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BjtBiasPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.TransmissionLineLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    TransmissionLinePane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula, cTitle, cSeries ->
                            liveRows = rows
                            liveFormula = formula
                            liveChartTitle = cTitle
                            liveChartSeries = cSeries
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.IcPinoutLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    IcPinoutLabPane(
                        favoriteIcIds = favoriteIcIds,
                        onToggleFavoriteIc = onToggleFavoriteIc,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.Analog555LedOpAmpLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    Analog555LedOpAmpLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SmdDecoderLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SmdComponentDecoderLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.PowerThermalLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    PowerThermalRegulatorLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BuckBoostBatteryLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BuckBoostBatteryLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.MotorVfdCableLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    MotorVfdCableLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "motor_vfd_cable_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.RlcTransientLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    RlcTransientLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.ApfcReactorLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ApfcReactorLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.EarthingFaultLightningLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    EarthingFaultLightningLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "earthing_fault_lightning_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.GeneratorAtsUpsLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    GeneratorAtsUpsLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "generator_ats_ups_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BusbarTrayLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BusbarTrayLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "busbar_tray_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.LightingProtectionLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    LightingProtectionLabPane(
                        currency = currency,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "lighting_protection_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.ThreePhaseUnbalanceLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ThreePhaseUnbalanceLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "three_phase_unbalance_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.MpptLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    MpptLabPane(
                        currency = currency,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "mppt_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.EvChargerLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    EvChargerLabPane(
                        currency = currency,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "ev_charger_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SolarPumpLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SolarPumpLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "solar_pump_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.IecReferenceLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    IecNecReferenceLabPane(
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "iec_reference_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BdSolarShadowLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BangladeshSolarShadowLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "bd_solar_shadow_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SolarDatasheetLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SolarDatasheetLabPane(
                        initialPrefill = if (handoffPrefill?.first == "solar_datasheet_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SolarBoqLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SolarBoqLabPane(
                        currency = currency,
                        onSelectCurrency = onSetCurrency,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "solar_boq_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BatteryBessCatalogLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BatteryBessCatalogLabPane(
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SolarAuditLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SolarAuditLabPane(
                        initialPrefill = if (handoffPrefill?.first == "solar_audit_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.DcCombinerSpdLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    DcCombinerSpdLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "dc_combiner_spd_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SubstationProtectionLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SubstationProtectionLabPane(
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        initialPrefill = if (handoffPrefill?.first == "substation_protection_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.ScadaTelemetryLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ScadaTelemetryLabPane(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.CloudSyncMarkupLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    CloudSyncMarkupPane(
                        initialPrefill = if (handoffPrefill?.first == "cloud_sync_markup_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.Solar3dRooftopLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    Solar3dRooftopHeatmapPane(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.ThermalDroneInspectorLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ThermalDroneInspectorPane(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.ClientJobsHub -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ClientJobsHubPane(
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.ReportToolsHub -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ReportToolsHubPane(
                        onOpenLab = { id -> selectedId = id },
                        onOpenDesigner = { onOpenBessTemplate(activeProject) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.RccSolarLayoutLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    RccSolarLayoutPane(
                        initialPrefill = if (handoffPrefill?.first == "rcc_solar_layout_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onHandoffToLab = navigateToLabWithPrefill,
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SolarDesignToolsHub -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SolarDesignToolsHubPane(
                        onOpenTool = { id -> selectedId = id },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BessDispatchLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BessDispatchLabPane(
                        currency = currency,
                        savedPresets = savedLabPresets,
                        onSavePreset = onSaveLabPreset,
                        onDeletePreset = onDeleteLabPreset,
                        initialPrefill = if (handoffPrefill?.first == "bess_dispatch_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        onReportSnapshot = { rows, formula ->
                            liveRows = rows
                            liveFormula = formula
                        },
                        onHandoffToLab = navigateToLabWithPrefill,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SolarBoqTenderLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SolarBoqTenderPane(
                        currency = currency,
                        initialPrefill = if (handoffPrefill?.first == "solar_boq_tender_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.SiteInspectionInspectorLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    SiteInspectionInspectorPane(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BessLab -> BessCalculatorPane(
                    onOpenBessTemplate = onOpenBessTemplate,
                    savedPresets = savedLabPresets,
                    onSavePreset = onSaveLabPreset,
                    onDeletePreset = onDeleteLabPreset,
                    modifier = Modifier.weight(1f)
                )
                is CalculatorGridItem.SolarRoiLab -> SolarRoiCalculatorPane(
                    onOpenSolarTemplate = onOpenBessTemplate,
                    currency = currency,
                    onSelectCurrency = onSetCurrency,
                    savedPresets = savedLabPresets,
                    onSavePreset = onSaveLabPreset,
                    onDeletePreset = onDeleteLabPreset,
                    initialPrefill = if (handoffPrefill?.first == "solar_roi_lab") handoffPrefill?.second.orEmpty() else emptyMap(),
                    onHandoffToLab = navigateToLabWithPrefill,
                    modifier = Modifier.weight(1f)
                )
                is CalculatorGridItem.LoadLab -> LoadCalculatorPane(
                    currency = currency,
                    onSelectCurrency = onSetCurrency,
                    savedPresets = savedLabPresets,
                    onSavePreset = onSaveLabPreset,
                    onDeletePreset = onDeleteLabPreset,
                    modifier = Modifier.weight(1f)
                )
                is CalculatorGridItem.FormulaSpec -> SingleFormulaCalculatorView(
                    spec = selectedItem.spec,
                    currency = currency,
                    onSetCurrency = onSetCurrency,
                    showFormulaDialog = showFormulaDialog,
                    onDismissFormulaDialog = { showFormulaDialog = false },
                    showInfoDialog = showInfoDialog,
                    onDismissInfoDialog = { showInfoDialog = false },
                    onReportSnapshot = { rows, formula ->
                        liveRows = rows
                        liveFormula = formula
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (showInfoDialog && selectedItem !is CalculatorGridItem.FormulaSpec) {
                AlertDialog(
                    onDismissRequest = { showInfoDialog = false },
                    title = { Text(selectedItem.title) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Category: ${selectedItem.category}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedItem.subtitle,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showInfoDialog = false }) { Text("OK") }
                    }
                )
            }
        }
    }
}
