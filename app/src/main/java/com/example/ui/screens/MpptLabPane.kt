package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.MpptLabEngine
import com.example.domain.calculators.MpptLabEngine.MpptAlgorithm
import com.example.domain.calculators.MpptLabEngine.MpptTab
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val MPPT_LAB_KEY = "mppt_lab"

@Composable
fun MpptLabPane(
    @Suppress("UNUSED_PARAMETER") currency: AppCurrency = AppCurrency.BDT,
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(MpptTab.STRING_WINDOW.name) }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && MpptTab.entries.any { it.name == hint }) {
            tabName = hint
        }
    }
    val activeTab = MpptTab.entries.firstOrNull { it.name == tabName } ?: MpptTab.STRING_WINDOW
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == MPPT_LAB_KEY } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("mppt_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MpptTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("mppt_tab_${tab.name.lowercase()}")
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                MpptTab.STRING_WINDOW -> StringWindowSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("MPPT_STR|") },
                    initialPrefill = initialPrefill,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                MpptTab.IV_PV_CURVE -> IvPvCurveSubPane(
                    onReportSnapshot = onReportSnapshot
                )
                MpptTab.TRACKING_ALGO -> TrackingAlgoSubPane(
                    onReportSnapshot = onReportSnapshot
                )
                MpptTab.CONTROLLER_SIZING -> ChargeControllerSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("MPPT_CTRL|") },
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                MpptTab.CLIPPING_LOSS -> ClippingLossSubPane(
                    savedPresets = labPresets.filter { it.data.startsWith("MPPT_CLIP|") },
                    initialPrefill = initialPrefill,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
            }
        }
    }
}

@Composable
private fun StringWindowSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    val context = LocalContext.current
    var modVoc by rememberSaveable { mutableStateOf("49.8") }
    var modVmp by rememberSaveable { mutableStateOf("41.6") }
    var modIsc by rememberSaveable { mutableStateOf("13.9") }
    var modImp by rememberSaveable { mutableStateOf("13.2") }
    var modPmax by rememberSaveable { mutableStateOf("550") }
    var betaVoc by rememberSaveable { mutableStateOf("-0.27") }
    var gammaPmp by rememberSaveable { mutableStateOf("-0.34") }
    var minAmb by rememberSaveable { mutableStateOf("5") }
    var maxCell by rememberSaveable { mutableStateOf("65") }
    var ns by rememberSaveable { mutableStateOf("12") }
    var np by rememberSaveable { mutableStateOf("2") }
    var invStart by rememberSaveable { mutableStateOf("180") }
    var invMin by rememberSaveable { mutableStateOf("200") }
    var invMax by rememberSaveable { mutableStateOf("850") }
    var invAbsMax by rememberSaveable { mutableStateOf("1000") }
    var invMaxI by rememberSaveable { mutableStateOf("32") }
    var invKw by rememberSaveable { mutableStateOf("10") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var handoffBanner by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            val kw = initialPrefill["arrayKw"]?.toDoubleOrNull()
            val wp = initialPrefill["panelWatts"]?.toDoubleOrNull() ?: 585.0
            val modCnt = initialPrefill["moduleCount"]?.toIntOrNull() ?: 0
            val needsAutoPlan = kw != null && (initialPrefill["ns"].isNullOrBlank() || initialPrefill["invMin"].isNullOrBlank())
            if (needsAutoPlan && kw != null) {
                val plan = com.example.domain.reference.SolarEquipmentCatalog.recommendStringAndInverterForArray(
                    targetKwp = kw,
                    panelWatts = wp,
                    moduleCount = modCnt
                )
                modVoc = fmt(plan.panel.vocV, 1)
                modVmp = fmt(plan.panel.vmpV, 1)
                modIsc = fmt(plan.panel.iscA, 1)
                modImp = fmt(plan.panel.impA, 1)
                modPmax = fmt(plan.panel.pmaxW, 0)
                betaVoc = fmt(plan.panel.tempCoeffVocPctPerC, 2)
                gammaPmp = fmt(plan.panel.tempCoeffPmpPctPerC, 2)
                invStart = fmt(plan.inverter.startupV, 0)
                invMin = fmt(plan.inverter.mpptMinV, 0)
                invMax = fmt(plan.inverter.mpptMaxV, 0)
                invAbsMax = fmt(plan.inverter.maxDcInputV, 0)
                invMaxI = fmt(plan.inverter.maxInputCurrentPerMpptA, 1)
                invKw = fmt(plan.inverter.ratedAcKw, 1)
                ns = plan.nsPerString.toString()
                np = plan.stringsPerInverter.toString()
            } else if (kw != null) {
                invKw = fmt(kw / 1.15, 1)
            }
            initialPrefill["modVoc"]?.takeIf { it.isNotBlank() }?.let { modVoc = it }
            initialPrefill["modVmp"]?.takeIf { it.isNotBlank() }?.let { modVmp = it }
            initialPrefill["modIsc"]?.takeIf { it.isNotBlank() }?.let { modIsc = it }
            initialPrefill["modImp"]?.takeIf { it.isNotBlank() }?.let { modImp = it }
            initialPrefill["modPmax"]?.takeIf { it.isNotBlank() }?.let { modPmax = it }
            initialPrefill["betaVoc"]?.takeIf { it.isNotBlank() }?.let { betaVoc = it }
            initialPrefill["gammaPmp"]?.takeIf { it.isNotBlank() }?.let { gammaPmp = it }
            initialPrefill["invStart"]?.takeIf { it.isNotBlank() }?.let { invStart = it }
            initialPrefill["invMin"]?.takeIf { it.isNotBlank() }?.let { invMin = it }
            initialPrefill["invMax"]?.takeIf { it.isNotBlank() }?.let { invMax = it }
            initialPrefill["invAbsMax"]?.takeIf { it.isNotBlank() }?.let { invAbsMax = it }
            initialPrefill["invMaxI"]?.takeIf { it.isNotBlank() }?.let { invMaxI = it }
            initialPrefill["invKw"]?.takeIf { it.isNotBlank() }?.let { invKw = it }
            initialPrefill["ns"]?.takeIf { it.isNotBlank() }?.let { ns = it }
            initialPrefill["np"]?.takeIf { it.isNotBlank() }?.let { np = it }
            val src = initialPrefill["source"]?.takeIf { it.isNotBlank() }
                ?: initialPrefill["jobCode"]?.takeIf { it.isNotBlank() }
                ?: "RCC / Job Handoff"
            val invLbl = initialPrefill["invModel"]?.takeIf { it.isNotBlank() } ?: "${invKw} kW Inverter"
            handoffBanner = buildString {
                append("Auto-loaded from $src: ")
                kw?.let { append("${fmt(it, 1)} kWp · ") }
                append("$invLbl · ${ns}S × ${np}P")
            }
        }
    }

    val result = remember(
        modVoc, modVmp, modIsc, modImp, modPmax, betaVoc, gammaPmp, minAmb, maxCell,
        ns, np, invStart, invMin, invMax, invAbsMax, invMaxI, invKw
    ) {
        MpptLabEngine.computeStringWindow(
            modVocV = modVoc.toDoubleOrNull() ?: 0.0,
            modVmpV = modVmp.toDoubleOrNull() ?: 0.0,
            modIscA = modIsc.toDoubleOrNull() ?: 0.0,
            modImpA = modImp.toDoubleOrNull() ?: 0.0,
            modPmaxW = modPmax.toDoubleOrNull() ?: 0.0,
            betaVocPctPerC = betaVoc.toDoubleOrNull() ?: -0.27,
            gammaPmpPctPerC = gammaPmp.toDoubleOrNull() ?: -0.34,
            minAmbientC = minAmb.toDoubleOrNull() ?: 5.0,
            maxCellC = maxCell.toDoubleOrNull() ?: 65.0,
            seriesCount = ns.toIntOrNull() ?: 0,
            parallelStrings = np.toIntOrNull() ?: 0,
            invStartV = invStart.toDoubleOrNull() ?: 150.0,
            invMpptMinV = invMin.toDoubleOrNull() ?: 200.0,
            invMpptMaxV = invMax.toDoubleOrNull() ?: 850.0,
            invAbsMaxV = invAbsMax.toDoubleOrNull() ?: 1000.0,
            invMaxIa = invMaxI.toDoubleOrNull() ?: 30.0,
            invAcKw = invKw.toDoubleOrNull() ?: 10.0
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "Verdict" to result.overallVerdict,
                    "Voc(cold)" to "${fmt(result.vocColdV, 1)} V",
                    "Vmp(hot–cold)" to "${fmt(result.vmpHotV, 0)}–${fmt(result.vmpColdV, 0)} V",
                    "Range Ns" to "${result.nsMin}–${result.nsMax} (Opt ${result.nsOptimal})",
                    "DC/AC Ratio" to "${fmt(result.dcAcRatio, 2)} (${fmt(result.arrayDcKw, 2)} kWp)"
                ),
                "Voc_cold = Voc_stc·Ns·(1 + β·(Tmin - 25)); Isc_des = 1.25·Np·Isc"
            )
        }
    }

    if (handoffBanner.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("mppt_handoff_banner")
        ) {
            Text(
                handoffBanner,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }

    PresetChipsRow(
        presets = listOf(
            "10kW 550W" to {
                modVoc = "49.8"; modVmp = "41.6"; modIsc = "13.9"; modImp = "13.2"; modPmax = "550"
                minAmb = "5"; maxCell = "65"; ns = "12"; np = "2"; invStart = "180"; invMin = "200"
                invMax = "850"; invAbsMax = "1000"; invMaxI = "32"; invKw = "10"
            },
            "Cold Over-Voc" to {
                modVoc = "50.5"; modVmp = "42.1"; modIsc = "13.8"; modImp = "13.1"; modPmax = "550"
                minAmb = "-15"; maxCell = "60"; ns = "19"; np = "1"; invStart = "180"; invMin = "200"
                invMax = "850"; invAbsMax = "1000"; invMaxI = "26"; invKw = "10"
            },
            "Utility 1500V" to {
                modVoc = "53.2"; modVmp = "44.5"; modIsc = "15.2"; modImp = "14.4"; modPmax = "640"
                minAmb = "0"; maxCell = "70"; ns = "24"; np = "4"; invStart = "550"; invMin = "580"
                invMax = "1300"; invAbsMax = "1500"; invMaxI = "80"; invKw = "50"
            }
        ),
        tagPrefix = "mppt_str_preset"
    )

    if (savedPresets.isNotEmpty()) {
        SavedPresetChipsRow(
            presets = savedPresets,
            onApply = { p ->
                val parts = p.data.split("|")
                if (parts.size >= 11) {
                    modVoc = parts[1]; modVmp = parts[2]; modIsc = parts[3]; modPmax = parts[4]
                    minAmb = parts[5]; ns = parts[6]; np = parts[7]; invMin = parts[8]
                    invMax = parts[9]; invAbsMax = parts[10]
                }
            },
            onDelete = onDeletePreset
        )
    }

    if (!result.isValid) {
        MpptWarningCard(result.warning)
    } else {
        val verdictColor = when (result.overallVerdict) {
            "PASS" -> lab.logicHigh
            "WARN" -> lab.warningColor
            else -> lab.faultColor
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = verdictColor.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("mppt_string_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("String & Window Verdict", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusBadge(result.overallVerdict, verdictColor)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Voc (Min °C)", "${fmt(result.vocColdV, 1)} V", result.vocStatus, Modifier.weight(1f))
                    MetricTile("Vmp (Hot–Cold)", "${fmt(result.vmpHotV, 0)}–${fmt(result.vmpColdV, 0)} V", result.vmpWindowStatus, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Safe Series Ns", "${result.nsMin}–${result.nsMax} (Opt ${result.nsOptimal})", "Max Np ${result.npMax}", Modifier.weight(1f))
                    MetricTile("Array DC / Ratio", "${fmt(result.arrayDcKw, 2)} kWp", "DC/AC ${fmt(result.dcAcRatio, 2)}", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("gPV Fuse", "${result.recommendedFuseA} A", "DC Brk ${result.recommendedDcBreakerA} A", Modifier.weight(1f))
                    MetricTile("PV Cable", "${fmt(result.recommendedCableMm2, 0)} mm²", "Isc×1.25 ${fmt(result.iscDesignA, 1)} A", Modifier.weight(1f))
                }
            }
        }

        MpptVoltageWindowChart(result)

        MpptActionRow(
            onCopy = {
                val summary = "MPPT String: ${ns}s${np}p (${fmt(result.arrayDcKw, 2)} kWp) | Voc_cold=${fmt(result.vocColdV, 1)}V | Vmp=${fmt(result.vmpHotV, 0)}-${fmt(result.vmpColdV, 0)}V | Verdict=${result.overallVerdict} | gPV=${result.recommendedFuseA}A"
                copyText(context, "MPPT String Summary", summary)
            },
            onSave = { showSave = true },
            saveTag = "mppt_save_string_preset_btn"
        )

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HandoffButton("Send to DC Combiner", "mppt_handoff_dc_combiner") {
                onHandoffToLab(
                    "dc_combiner_spd_lab",
                    mapOf(
                        "source" to "MPPT & String Sizing",
                        "ns" to ns,
                        "np" to np,
                        "voc" to modVoc,
                        "isc" to modIsc,
                        "betaVoc" to betaVoc,
                        "minTemp" to minAmb,
                        "arrayKw" to fmt(result.arrayDcKw, 2),
                        "panelWatts" to modPmax
                    )
                )
            }
            HandoffButton("AC Breaker & Cable", "mppt_handoff_ac_cable") {
                val acKw = invKw.toDoubleOrNull() ?: result.arrayDcKw.coerceAtLeast(1.0)
                val is3p = acKw >= 8.0
                onHandoffToLab(
                    "motor_vfd_cable_lab",
                    mapOf(
                        "tab" to "CABLE",
                        "source" to "MPPT String Lab",
                        "invKw" to fmt(acKw, 1),
                        "isThreePhase" to is3p.toString(),
                        "voltageV" to if (is3p) "400" else "230",
                        "pf" to "0.99"
                    )
                )
            }
            HandoffButton("Send to Solar ROI", "mppt_handoff_solar_roi") {
                onHandoffToLab("solar_roi_lab", mapOf("arrayKw" to fmt(result.arrayDcKw, 2)))
            }
            HandoffButton("Cable Tray Check", "mppt_handoff_busbar") {
                onHandoffToLab("busbar_tray_lab", mapOf("currentA" to fmt(result.iscDesignA, 1)))
            }
            HandoffButton("Lightning & Fault", "mppt_handoff_earthing") {
                onHandoffToLab("earthing_fault_lightning_lab", emptyMap())
            }
        }
    }

    SectionCard("PV Module Datasheet (STC)") {
        TwoColInputs("Voc (V)", modVoc, { modVoc = it }, "Vmp (V)", modVmp, { modVmp = it })
        TwoColInputs("Isc (A)", modIsc, { modIsc = it }, "Imp (A)", modImp, { modImp = it })
        TwoColInputs("Pmax (W)", modPmax, { modPmax = it }, "β Voc (%/°C)", betaVoc, { betaVoc = it })
        TwoColInputs("γ Pmp (%/°C)", gammaPmp, { gammaPmp = it }, "Min Amb (°C)", minAmb, { minAmb = it })
        TwoColInputs("Max Cell (°C)", maxCell, { maxCell = it }, "Series Ns", ns, { ns = it }, secondTag = "mppt_input_ns")
        TwoColInputs("Parallel Np", np, { np = it }, "Inv AC (kW)", invKw, { invKw = it })
    }

    SectionCard("Inverter MPPT Limits") {
        TwoColInputs("Start V (V)", invStart, { invStart = it }, "MPPT Min (V)", invMin, { invMin = it })
        TwoColInputs("MPPT Max (V)", invMax, { invMax = it }, "Abs Max DC (V)", invAbsMax, { invAbsMax = it })
        OutlinedTextField(
            value = invMaxI,
            onValueChange = { invMaxI = it },
            label = { Text("Max Input Current per MPPT (A)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save MPPT String Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSave = false },
            onConfirm = {
                val label = saveName.trim().ifBlank { "${ns}s${np}p String" }
                val payload = "MPPT_STR|$modVoc|$modVmp|$modIsc|$modPmax|$minAmb|$ns|$np|$invMin|$invMax|$invAbsMax"
                onSavePreset(MPPT_LAB_KEY, label, "${fmt(result.arrayDcKw, 1)} kWp · ${result.overallVerdict}", payload)
                saveName = ""
                showSave = false
            }
        )
    }
}

@Composable
private fun IvPvCurveSubPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val lab = LocalLabColors.current
    var voc by rememberSaveable { mutableStateOf("49.8") }
    var vmp by rememberSaveable { mutableStateOf("41.6") }
    var isc by rememberSaveable { mutableStateOf("13.9") }
    var imp by rememberSaveable { mutableStateOf("13.2") }
    var ns by rememberSaveable { mutableStateOf("10") }
    var irradiance by rememberSaveable { mutableStateOf("900") }
    var ambTemp by rememberSaveable { mutableStateOf("28") }
    var shadedMods by rememberSaveable { mutableStateOf("3") }
    var shadeRatio by rememberSaveable { mutableStateOf("35") }
    var bypassOn by rememberSaveable { mutableStateOf(true) }

    val result = remember(voc, vmp, isc, imp, ns, irradiance, ambTemp, shadedMods, shadeRatio, bypassOn) {
        MpptLabEngine.computeIvPvCurve(
            vocPerPanelV = voc.toDoubleOrNull() ?: 0.0,
            vmpPerPanelV = vmp.toDoubleOrNull() ?: 0.0,
            iscA = isc.toDoubleOrNull() ?: 0.0,
            impA = imp.toDoubleOrNull() ?: 0.0,
            seriesPanels = ns.toIntOrNull() ?: 1,
            irradianceWm2 = irradiance.toDoubleOrNull() ?: 900.0,
            ambientTempC = ambTemp.toDoubleOrNull() ?: 25.0,
            shadedModules = shadedMods.toIntOrNull() ?: 0,
            shadeIrradianceRatioPct = shadeRatio.toDoubleOrNull() ?: 35.0,
            bypassDiodesActive = bypassOn
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "GMPP" to "${fmt(result.gmppP, 0)} W @ ${fmt(result.gmppV, 1)} V",
                    "Fill Factor" to fmt(result.fillFactor, 3),
                    "Multi-Peak" to if (result.hasMultiplePeaks) "Yes (LMPP ${fmt(result.localPeakP, 0)} W)" else "No",
                    "Shade Loss" to "${fmt(result.shadeMismatchLossPct, 1)}%",
                    "Cell Temp" to "${fmt(result.cellTempC, 1)} °C"
                ),
                "FF = (Vmp·Imp)/(Voc·Isc); Tcell = Tamb + ((NOCT-20)/800)·G"
            )
        }
    }

    PresetChipsRow(
        presets = listOf(
            "Clear Sky" to { irradiance = "1000"; shadedMods = "0"; bypassOn = true },
            "Chimney Shade" to { irradiance = "900"; shadedMods = "3"; shadeRatio = "35"; bypassOn = true },
            "No Bypass Diode" to { irradiance = "900"; shadedMods = "3"; shadeRatio = "35"; bypassOn = false }
        ),
        tagPrefix = "mppt_iv_preset"
    )

    if (!result.isValid) {
        MpptWarningCard(result.warning)
    } else {
        IvPvShadingChart(result)

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("mppt_iv_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("GMPP Power", "${fmt(result.gmppP, 0)} W", "${fmt(result.gmppV, 1)} V · ${fmt(result.gmppI, 1)} A", Modifier.weight(1f))
                    MetricTile("Fill Factor", fmt(result.fillFactor, 3), "Tcell ${fmt(result.cellTempC, 1)} °C", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Shade Loss", "${fmt(result.shadeMismatchLossPct, 1)}%", "Ideal ${fmt(result.unshadedPmaxW, 0)} W", Modifier.weight(1f))
                    MetricTile(
                        "Multi-Peak",
                        if (result.hasMultiplePeaks) "+${fmt(result.gmpptRecoveryPct, 1)}% Recov" else "Single Peak",
                        if (result.hasMultiplePeaks) "LMPP ${fmt(result.localPeakP, 0)} W" else "No trap",
                        Modifier.weight(1f),
                        accent = if (result.hasMultiplePeaks) lab.warningColor else lab.logicHigh
                    )
                }
            }
        }
    }

    SectionCard("Irradiance & Partial Shading") {
        TwoColInputs("Irradiance (W/m²)", irradiance, { irradiance = it }, "Ambient (°C)", ambTemp, { ambTemp = it })
        TwoColInputs("Shaded Mods", shadedMods, { shadedMods = it }, "Shade G (%)", shadeRatio, { shadeRatio = it })
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bypass Diodes Active", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = bypassOn, onCheckedChange = { bypassOn = it }, modifier = Modifier.testTag("mppt_bypass_switch"))
        }
        TwoColInputs("Panel Voc (V)", voc, { voc = it }, "Panel Vmp (V)", vmp, { vmp = it })
        TwoColInputs("Isc (A)", isc, { isc = it }, "Series Panels", ns, { ns = it })
    }
}

@Composable
private fun TrackingAlgoSubPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val lab = LocalLabColors.current
    var selectedAlgoName by rememberSaveable { mutableStateOf(MpptAlgorithm.PERTURB_OBSERVE.name) }
    var stepSize by rememberSaveable { mutableStateOf("4.0") }
    var startG by rememberSaveable { mutableStateOf("950") }
    var cloudG by rememberSaveable { mutableStateOf("450") }
    var partialShade by rememberSaveable { mutableStateOf(true) }

    val algo = MpptAlgorithm.entries.firstOrNull { it.name == selectedAlgoName } ?: MpptAlgorithm.PERTURB_OBSERVE
    val result = remember(algo, stepSize, startG, cloudG, partialShade) {
        MpptLabEngine.simulateTrackingAlgorithm(
            algorithm = algo,
            vocPerPanelV = 49.8,
            vmpPerPanelV = 41.6,
            iscA = 13.9,
            impA = 13.2,
            seriesPanels = 10,
            stepSizeV = stepSize.toDoubleOrNull() ?: 4.0,
            startIrradianceWm2 = startG.toDoubleOrNull() ?: 950.0,
            cloudDropWm2 = cloudG.toDoubleOrNull() ?: 450.0,
            partialShadeActive = partialShade
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "Algorithm" to result.algorithm.shortLabel,
                    "Tracking η" to "${fmt(result.trackingEfficiencyPct, 1)}%",
                    "Steady Ripple" to "${fmt(result.steadyStateRipplePct, 2)}%",
                    "Settle Step" to "${result.settleStep} steps",
                    "Avg Harvest" to "${fmt(result.avgHarvestW, 0)} W"
                ),
                "P&O: sign(ΔP/ΔV) | IncCond: dI/dV = -I/V | GMPPT: periodic scan + P&O"
            )
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MpptAlgorithm.entries.forEach { item ->
            FilterChip(
                selected = algo == item,
                onClick = { selectedAlgoName = item.name },
                label = { Text(item.shortLabel, maxLines = 1) },
                modifier = Modifier.testTag("mppt_algo_${item.name.lowercase()}")
            )
        }
    }

    if (!result.isValid) {
        MpptWarningCard(result.warning)
    } else {
        TrackingAlgoChart(result)

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("mppt_tracking_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Tracking η", "${fmt(result.trackingEfficiencyPct, 1)}%", "Lost ${fmt(result.lostEnergyPct, 1)}%", Modifier.weight(1f), accent = lab.logicHigh)
                    MetricTile("Steady Ripple", "${fmt(result.steadyStateRipplePct, 2)}%", "Settle ${result.settleStep} steps", Modifier.weight(1f))
                }
                Text("Head-to-Head Comparison (Same Profile)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                result.comparisonSummary.forEach { (item, eff) ->
                    val barColor = if (item == algo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.label, style = MaterialTheme.typography.labelSmall, fontWeight = if (item == algo) FontWeight.Bold else FontWeight.Normal)
                            Text("${fmt(eff, 1)}%", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(
                            progress = { (eff / 100.0).toFloat().coerceIn(0f, 1f) },
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                    }
                }
            }
        }
    }

    SectionCard("Dynamic Profile & Step Size") {
        TwoColInputs("Step ΔV (V)", stepSize, { stepSize = it }, "Start G (W/m²)", startG, { startG = it })
        OutlinedTextField(
            value = cloudG,
            onValueChange = { cloudG = it },
            label = { Text("Cloud Drop Irradiance (W/m²)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Enable Partial Shade at Step 40", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = partialShade, onCheckedChange = { partialShade = it }, modifier = Modifier.testTag("mppt_shade_profile_switch"))
        }
    }
}

@Composable
private fun ChargeControllerSubPane(
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    val context = LocalContext.current
    var arrayW by rememberSaveable { mutableStateOf("2400") }
    var vmp by rememberSaveable { mutableStateOf("118") }
    var voc by rememberSaveable { mutableStateOf("142") }
    var batV by rememberSaveable { mutableStateOf("48") }
    var psh by rememberSaveable { mutableStateOf("4.8") }
    var ambTemp by rememberSaveable { mutableStateOf("32") }
    var minAmb by rememberSaveable { mutableStateOf("5") }
    var fswKhz by rememberSaveable { mutableStateOf("40") }
    var ripplePct by rememberSaveable { mutableStateOf("25") }
    var maxVin by rememberSaveable { mutableStateOf("200") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val result = remember(arrayW, vmp, voc, batV, psh, ambTemp, minAmb, fswKhz, ripplePct, maxVin) {
        MpptLabEngine.computeChargeController(
            arrayPowerW = arrayW.toDoubleOrNull() ?: 0.0,
            vmpStcV = vmp.toDoubleOrNull() ?: 0.0,
            vocStcV = voc.toDoubleOrNull() ?: 0.0,
            batteryNominalV = batV.toDoubleOrNull() ?: 48.0,
            peakSunHours = psh.toDoubleOrNull() ?: 4.8,
            ambientTempC = ambTemp.toDoubleOrNull() ?: 30.0,
            minAmbientC = minAmb.toDoubleOrNull() ?: 5.0,
            switchingFreqKhz = fswKhz.toDoubleOrNull() ?: 40.0,
            inductorRipplePct = ripplePct.toDoubleOrNull() ?: 25.0,
            controllerMaxVinV = maxVin.toDoubleOrNull() ?: 150.0
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "MPPT vs PWM" to "+${fmt(result.mpptGainPct, 1)}% gain",
                    "MPPT Charge I" to "${fmt(result.mpptChargeCurrentA, 1)} A",
                    "Controller" to "${result.recommendedControllerA} A (Breaker ${result.recommendedBatteryBreakerA} A)",
                    "Buck Inductor" to "${fmt(result.inductorUh, 1)} µH",
                    "η Estimated" to "${fmt(result.estimatedEfficiencyPct, 1)}%"
                ),
                "L = (Vin - Vout)·D / (ΔIL·fsw); Cin = Iout·D·(1-D) / (ΔVin·fsw)"
            )
        }
    }

    PresetChipsRow(
        presets = listOf(
            "12V RV 400W" to { arrayW = "400"; vmp = "38"; voc = "46"; batV = "12"; maxVin = "100"; fswKhz = "50" },
            "24V Cabin 1.2kW" to { arrayW = "1200"; vmp = "76"; voc = "92"; batV = "24"; maxVin = "150"; fswKhz = "40" },
            "48V Home 2.4kW" to { arrayW = "2400"; vmp = "118"; voc = "142"; batV = "48"; maxVin = "200"; fswKhz = "40" }
        ),
        tagPrefix = "mppt_ctrl_preset"
    )

    if (savedPresets.isNotEmpty()) {
        SavedPresetChipsRow(
            presets = savedPresets,
            onApply = { p ->
                val parts = p.data.split("|")
                if (parts.size >= 7) {
                    arrayW = parts[1]; vmp = parts[2]; voc = parts[3]; batV = parts[4]; fswKhz = parts[5]; maxVin = parts[6]
                }
            },
            onDelete = onDeletePreset
        )
    }

    if (!result.isValid) {
        MpptWarningCard(result.warning)
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, if (result.voltageLimitOk) MaterialTheme.colorScheme.outlineVariant else lab.faultColor),
            modifier = Modifier.fillMaxWidth().testTag("mppt_controller_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("MPPT vs PWM Harvest & Buck Stage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusBadge(
                        if (result.voltageLimitOk) "Voc OK" else "OVER Voc",
                        if (result.voltageLimitOk) lab.logicHigh else lab.faultColor
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("MPPT Output", "${fmt(result.mpptChargeCurrentA, 1)} A", "${fmt(result.mpptPowerToBatW, 0)} W · ${fmt(result.dailyMpptWh / 1000.0, 2)} kWh/d", Modifier.weight(1f), accent = lab.logicHigh)
                    MetricTile("PWM Output", "${fmt(result.pwmChargeCurrentA, 1)} A", "${fmt(result.pwmPowerToBatW, 0)} W (+${fmt(result.mpptGainPct, 1)}% MPPT)", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Controller", "${result.recommendedControllerA} A", "Bat Brk ${result.recommendedBatteryBreakerA} A", Modifier.weight(1f))
                    MetricTile("Buck Duty D", "${fmt(result.dutyCycle * 100.0, 1)}%", "η ${fmt(result.estimatedEfficiencyPct, 1)}%", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Inductor L", "${fmt(result.inductorUh, 1)} µH", "ΔIL ${fmt(result.rippleCurrentA, 1)} A", Modifier.weight(1f))
                    MetricTile("Cin / Cout", "${fmt(result.cinUf, 0)} / ${fmt(result.coutUf, 0)} µF", "PV ${fmt(result.recommendedPvCableMm2, 0)} mm²", Modifier.weight(1f))
                }
                Text(
                    "Voc(cold) ${fmt(result.vocColdV, 1)} V vs Max Vin ${maxVin} V · Losses: ${fmt(result.conductionLossW, 1)} W cond + ${fmt(result.switchingLossW, 1)} W sw",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }

        MpptActionRow(
            onCopy = {
                copyText(
                    context,
                    "MPPT Charge Controller",
                    "MPPT ${result.recommendedControllerA}A (${batV}V): ${fmt(result.mpptChargeCurrentA, 1)}A vs PWM ${fmt(result.pwmChargeCurrentA, 1)}A (+${fmt(result.mpptGainPct, 1)}%) | L=${fmt(result.inductorUh, 1)}µH"
                )
            },
            onSave = { showSave = true },
            saveTag = "mppt_save_ctrl_preset_btn"
        )

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HandoffButton("Open Buck / Battery Lab", "mppt_handoff_buck") {
                onHandoffToLab("buck_boost_battery_lab", mapOf("vin" to fmt(result.vmpHotV, 1), "vout" to batV))
            }
        }
    }

    SectionCard("Array, Battery & Buck Stage") {
        TwoColInputs("Array Wp (W)", arrayW, { arrayW = it }, "Battery Nom (V)", batV, { batV = it })
        TwoColInputs("Array Vmp (V)", vmp, { vmp = it }, "Array Voc (V)", voc, { voc = it })
        TwoColInputs("Ctrl Max Vin (V)", maxVin, { maxVin = it }, "PSH (h/day)", psh, { psh = it })
        TwoColInputs("Ambient (°C)", ambTemp, { ambTemp = it }, "Min Amb (°C)", minAmb, { minAmb = it })
        TwoColInputs("Buck fsw (kHz)", fswKhz, { fswKhz = it }, "Ripple ΔIL (%)", ripplePct, { ripplePct = it })
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save Charge Controller Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSave = false },
            onConfirm = {
                val label = saveName.trim().ifBlank { "${arrayW}W ${batV}V Ctrl" }
                val payload = "MPPT_CTRL|$arrayW|$vmp|$voc|$batV|$fswKhz|$maxVin"
                onSavePreset(MPPT_LAB_KEY, label, "${result.recommendedControllerA}A · +${fmt(result.mpptGainPct, 0)}% vs PWM", payload)
                saveName = ""
                showSave = false
            }
        )
    }
}

@Composable
private fun ClippingLossSubPane(
    savedPresets: List<SavedLabPreset>,
    initialPrefill: Map<String, String>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val context = LocalContext.current
    var dcKw by rememberSaveable { mutableStateOf("13.0") }
    var acKw by rememberSaveable { mutableStateOf("10.0") }
    var psh by rememberSaveable { mutableStateOf("5.2") }
    var ambTemp by rememberSaveable { mutableStateOf("30") }
    var bifacial by rememberSaveable { mutableStateOf("8") }
    var soiling by rememberSaveable { mutableStateOf("3") }
    var mismatch by rememberSaveable { mutableStateOf("2.5") }
    var mpptEff by rememberSaveable { mutableStateOf("99") }
    var invEff by rememberSaveable { mutableStateOf("97.5") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        initialPrefill["arrayKw"]?.let { dcKw = it }
    }

    val result = remember(dcKw, acKw, psh, ambTemp, bifacial, soiling, mismatch, mpptEff, invEff) {
        MpptLabEngine.computeClippingAndLoss(
            arrayDcKw = dcKw.toDoubleOrNull() ?: 0.0,
            inverterAcKw = acKw.toDoubleOrNull() ?: 0.0,
            peakSunHours = psh.toDoubleOrNull() ?: 5.0,
            ambientTempC = ambTemp.toDoubleOrNull() ?: 30.0,
            bifacialGainPct = bifacial.toDoubleOrNull() ?: 0.0,
            soilingPct = soiling.toDoubleOrNull() ?: 3.0,
            mismatchCablePct = mismatch.toDoubleOrNull() ?: 2.5,
            mpptEffPct = mpptEff.toDoubleOrNull() ?: 99.0,
            inverterEffPct = invEff.toDoubleOrNull() ?: 97.5
        )
    }

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "DC/AC Ratio" to fmt(result.dcAcRatio, 2),
                    "Clipping Loss" to "${fmt(result.clippingLossPct, 2)}%",
                    "Perf Ratio (PR)" to "${fmt(result.performanceRatioPct, 1)}%",
                    "Annual Yield" to "${fmt(result.annualYieldKwh, 0)} kWh",
                    "Specific Yield" to "${fmt(result.specificYieldKwhPerKwp, 0)} kWh/kWp"
                ),
                "PR = E_export / (P_dc·PSH·365·0.90); Clip = Σmax(0, P_dc_avail - P_ac_cap)·Δt"
            )
        }
    }

    PresetChipsRow(
        presets = listOf(
            "1.0× Balanced" to { dcKw = "10.0"; acKw = "10.0"; bifacial = "0" },
            "1.3× Sweet Spot" to { dcKw = "13.0"; acKw = "10.0"; bifacial = "8" },
            "1.6× Heavy Clip" to { dcKw = "16.0"; acKw = "10.0"; bifacial = "12" }
        ),
        tagPrefix = "mppt_clip_preset"
    )

    if (savedPresets.isNotEmpty()) {
        SavedPresetChipsRow(
            presets = savedPresets,
            onApply = { p ->
                val parts = p.data.split("|")
                if (parts.size >= 6) {
                    dcKw = parts[1]; acKw = parts[2]; psh = parts[3]; bifacial = parts[4]; soiling = parts[5]
                }
            },
            onDelete = onDeletePreset
        )
    }

    if (!result.isValid) {
        MpptWarningCard(result.warning)
    } else {
        DiurnalClippingChart(result, acKw.toDoubleOrNull() ?: 10.0)

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("mppt_clip_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("DC/AC Ratio", fmt(result.dcAcRatio, 2), "Eff DC ${fmt(result.effectiveDcKw, 1)} kW", Modifier.weight(1f))
                    MetricTile("Clipping Loss", "${fmt(result.clippingLossPct, 2)}%", "${fmt(result.dailyClippedKwh, 2)} kWh/d", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Annual Yield", "${fmt(result.annualYieldKwh / 1000.0, 2)} MWh", "${fmt(result.specificYieldKwhPerKwp, 0)} kWh/kWp", Modifier.weight(1f))
                    MetricTile("Perf Ratio (PR)", "${fmt(result.performanceRatioPct, 1)}%", "Temp -${fmt(result.tempDeratingPct, 1)}%", Modifier.weight(1f))
                }
                Text(result.sizingAdvice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        MpptActionRow(
            onCopy = {
                copyText(
                    context,
                    "MPPT Clipping & PR",
                    "DC/AC ${fmt(result.dcAcRatio, 2)} | Clip ${fmt(result.clippingLossPct, 2)}% | PR ${fmt(result.performanceRatioPct, 1)}% | Annual ${fmt(result.annualYieldKwh, 0)} kWh"
                )
            },
            onSave = { showSave = true },
            saveTag = "mppt_save_clip_preset_btn"
        )

        HandoffButton("Open Solar PV ROI Lab", "mppt_handoff_roi_from_clip") {
            onHandoffToLab("solar_roi_lab", mapOf("arrayKw" to dcKw, "prPct" to fmt(result.performanceRatioPct, 0)))
        }
    }

    SectionCard("Array, Inverter & Loss Budget") {
        TwoColInputs("Array DC (kWp)", dcKw, { dcKw = it }, "Inverter AC (kW)", acKw, { acKw = it })
        TwoColInputs("PSH (h/day)", psh, { psh = it }, "Ambient (°C)", ambTemp, { ambTemp = it })
        TwoColInputs("Bifacial Gain (%)", bifacial, { bifacial = it }, "Soiling (%)", soiling, { soiling = it })
        TwoColInputs("Mismatch/Cable (%)", mismatch, { mismatch = it }, "MPPT Eff (%)", mpptEff, { mpptEff = it })
        OutlinedTextField(
            value = invEff,
            onValueChange = { invEff = it },
            label = { Text("Inverter Euro/Max Efficiency (%)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save Clipping & PR Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSave = false },
            onConfirm = {
                val label = saveName.trim().ifBlank { "${dcKw}kWp / ${acKw}kW" }
                val payload = "MPPT_CLIP|$dcKw|$acKw|$psh|$bifacial|$soiling"
                onSavePreset(MPPT_LAB_KEY, label, "DC/AC ${fmt(result.dcAcRatio, 2)} · Clip ${fmt(result.clippingLossPct, 1)}%", payload)
                saveName = ""
                showSave = false
            }
        )
    }
}

@Composable
private fun PresetChipsRow(presets: List<Pair<String, () -> Unit>>, tagPrefix: String) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEachIndexed { idx, (label, action) ->
            AssistChip(
                onClick = action,
                label = { Text(label, maxLines = 1) },
                modifier = Modifier.testTag("${tagPrefix}_$idx")
            )
        }
    }
}

@Composable
private fun SavedPresetChipsRow(
    presets: List<SavedLabPreset>,
    onApply: (SavedLabPreset) -> Unit,
    onDelete: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { preset ->
            InputChip(
                selected = false,
                onClick = { onApply(preset) },
                label = { Text(preset.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = {
                    IconButton(
                        onClick = { onDelete(preset.id) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(16.dp))
                    }
                },
                modifier = Modifier.testTag("mppt_saved_preset_${preset.id}")
            )
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun TwoColInputs(
    labelA: String, valA: String, onA: (String) -> Unit,
    labelB: String, valB: String, onB: (String) -> Unit,
    firstTag: String? = null,
    secondTag: String? = null
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = valA,
            onValueChange = onA,
            label = { Text(labelA, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).then(if (firstTag != null) Modifier.testTag(firstTag) else Modifier)
        )
        OutlinedTextField(
            value = valB,
            onValueChange = onB,
            label = { Text(labelB, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).then(if (secondTag != null) Modifier.testTag(secondTag) else Modifier)
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StatusBadge(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = color.copy(alpha = 0.16f), border = BorderStroke(1.dp, color.copy(alpha = 0.5f))) {
        Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

@Composable
private fun MpptWarningCard(message: String) {
    val lab = LocalLabColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = lab.warningColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = "Input warning", tint = lab.warningColor)
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MpptActionRow(onCopy: () -> Unit, onSave: () -> Unit, saveTag: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f).testTag("mppt_copy_btn")) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Summary", maxLines = 1)
        }
        FilledTonalButton(onClick = onSave, modifier = Modifier.weight(1f).testTag(saveTag)) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Preset", maxLines = 1)
        }
    }
}

@Composable
private fun HandoffButton(label: String, tag: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1)
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}
