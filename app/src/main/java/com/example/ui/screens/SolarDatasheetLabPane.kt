package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import com.example.domain.reference.InverterKind
import com.example.domain.reference.SolarDirectoryTab
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.domain.reference.SolarInverterDatasheet
import com.example.domain.reference.SolarPanelDatasheet
import com.example.domain.reference.SredaApprovedModels
import com.example.domain.reference.SredaStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

@Composable
fun SolarDatasheetLabPane(
    initialPrefill: Map<String, String> = emptyMap(),
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current

    var tabName by rememberSaveable { mutableStateOf(SolarDirectoryTab.PANELS.name) }
    var search by rememberSaveable { mutableStateOf("") }
    var sredaOnly by rememberSaveable { mutableStateOf(false) }
    var panelBrand by rememberSaveable { mutableStateOf("All") }
    var inverterBrand by rememberSaveable { mutableStateOf("All") }
    var inverterKindFilter by rememberSaveable { mutableStateOf("All") }
    var phaseFilter by rememberSaveable { mutableStateOf("All") }

    var selectedPanelId by rememberSaveable { mutableStateOf(SolarEquipmentCatalog.panels.first().id) }
    var selectedInverterId by rememberSaveable { mutableStateOf(SolarEquipmentCatalog.inverters.first().id) }
    var detailPanel by remember { mutableStateOf<SolarPanelDatasheet?>(null) }
    var detailInverter by remember { mutableStateOf<SolarInverterDatasheet?>(null) }

    LaunchedEffect(initialPrefill) {
        val hintTab = initialPrefill["tab"]
        if (hintTab != null && SolarDirectoryTab.entries.any { it.name == hintTab }) tabName = hintTab
        initialPrefill["query"]?.let { if (it.isNotBlank()) search = it }
    }

    val activeTab = SolarDirectoryTab.entries.firstOrNull { it.name == tabName } ?: SolarDirectoryTab.PANELS

    val filteredPanels = remember(search, panelBrand, sredaOnly) {
        val q = search.trim()
        SolarEquipmentCatalog.panels.filter { p ->
            (panelBrand == "All" || p.brand == panelBrand) &&
                (!sredaOnly || p.sredaStatus == SredaStatus.LISTED_BRAND) &&
                (q.isEmpty() || p.brand.contains(q, true) || p.model.contains(q, true) ||
                    p.series.contains(q, true) || p.cellTech.contains(q, true) || "${p.pmaxW.toInt()}w".contains(q, true))
        }
    }

    val filteredInverters = remember(search, inverterBrand, inverterKindFilter, phaseFilter, sredaOnly) {
        val q = search.trim()
        SolarEquipmentCatalog.inverters.filter { inv ->
            (inverterBrand == "All" || inv.brand == inverterBrand) &&
                (inverterKindFilter == "All" || inv.kind.label == inverterKindFilter) &&
                (phaseFilter == "All" || inv.phaseLabel == phaseFilter) &&
                (!sredaOnly || inv.sredaStatus == SredaStatus.LISTED_BRAND) &&
                (q.isEmpty() || inv.brand.contains(q, true) || inv.model.contains(q, true) ||
                    inv.series.contains(q, true) || inv.kind.label.contains(q, true) ||
                    inv.ipRating.contains(q, true) || "${inv.ratedAcKw.toInt()}k".contains(q, true))
        }
    }

    val matchPanel = SolarEquipmentCatalog.panels.firstOrNull { it.id == selectedPanelId } ?: SolarEquipmentCatalog.panels.first()
    val matchInverter = SolarEquipmentCatalog.inverters.firstOrNull { it.id == selectedInverterId } ?: SolarEquipmentCatalog.inverters.first()
    val matchResult = remember(matchPanel, matchInverter) {
        SolarEquipmentCatalog.matchPanelToInverter(matchPanel, matchInverter)
    }

    LaunchedEffect(activeTab, filteredPanels.size, filteredInverters.size) {
        onReportSnapshot(
            listOf(
                "Panel Brands" to "${SolarEquipmentCatalog.panelBrands.size} (${SolarEquipmentCatalog.panels.size} models)",
                "Inverter Brands" to "${SolarEquipmentCatalog.inverterBrands.size} (${SolarEquipmentCatalog.inverters.size} models)",
                "Match Selection" to "${matchPanel.model} + ${matchInverter.model}",
                "Match Verdict" to "${matchResult.verdict} (${matchResult.nsRecommended}/str)"
            ),
            "SREDA Net Metering: BDS IEC 61215/61730 (PV) | BDS IEC 61727/62116/62109 (Inverter)"
        )
    }

    fun sendToMppt(p: SolarPanelDatasheet, inv: SolarInverterDatasheet, ns: Int, np: Int) {
        onHandoffToLab(
            "mppt_lab",
            mapOf(
                "tab" to "STRING_WINDOW",
                "modVoc" to sdFmt(p.vocV, 2),
                "modVmp" to sdFmt(p.vmpV, 2),
                "modIsc" to sdFmt(p.iscA, 2),
                "modImp" to sdFmt(p.impA, 2),
                "modPmax" to sdFmt(p.pmaxW, 0),
                "betaVoc" to sdFmt(p.tempCoeffVocPctPerC, 2),
                "gammaPmp" to sdFmt(p.tempCoeffPmpPctPerC, 2),
                "invStart" to sdFmt(inv.startupV, 0),
                "invMin" to sdFmt(inv.mpptMinV, 0),
                "invMax" to sdFmt(inv.mpptMaxV, 0),
                "invAbsMax" to sdFmt(inv.maxDcInputV, 0),
                "invMaxI" to sdFmt(inv.maxInputCurrentPerMpptA, 1),
                "invKw" to sdFmt(inv.ratedAcKw, 1),
                "ns" to ns.toString(),
                "np" to np.toString()
            )
        )
    }

    Column(
        modifier = modifier.fillMaxSize().testTag("solar_datasheet_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tab bar
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SolarDirectoryTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("sd_tab_${tab.name.lowercase()}")
                )
            }
            FilterChip(
                selected = sredaOnly,
                onClick = { sredaOnly = !sredaOnly },
                leadingIcon = {
                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("SREDA Only", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("sd_sreda_only_chip")
            )
        }

        if (activeTab != SolarDirectoryTab.SREDA_MATCH) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text(
                        if (activeTab == SolarDirectoryTab.PANELS) "Search LONGi, Jinko, TW, JA, Omera, 580W..."
                        else "Search Solis, Growatt, Deye, Huawei, Hybrid..."
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("sd_search_input")
            )
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                SolarDirectoryTab.PANELS -> {
                    // Brand chips
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (listOf("All") + SolarEquipmentCatalog.panelBrands).forEach { b ->
                            FilterChip(
                                selected = panelBrand == b,
                                onClick = { panelBrand = b },
                                label = { Text(b, maxLines = 1) },
                                modifier = Modifier.testTag("sd_panel_brand_${b.lowercase().replace(' ', '_')}")
                            )
                        }
                    }
                    Text(
                        "${filteredPanels.size} solar modules • Tap card for full datasheet or load in MPPT Lab",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    if (filteredPanels.isEmpty()) {
                        SdEmptyState("No solar panels match your filter.")
                    } else {
                        filteredPanels.forEach { panel ->
                            PanelDatasheetCard(
                                panel = panel,
                                onOpenDetail = { detailPanel = panel },
                                onSelectForMatch = {
                                    selectedPanelId = panel.id
                                    tabName = SolarDirectoryTab.SREDA_MATCH.name
                                }
                            )
                        }
                    }
                }

                SolarDirectoryTab.INVERTERS -> {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (listOf("All") + SolarEquipmentCatalog.inverterBrands).forEach { b ->
                            FilterChip(
                                selected = inverterBrand == b,
                                onClick = { inverterBrand = b },
                                label = { Text(b, maxLines = 1) },
                                modifier = Modifier.testTag("sd_inv_brand_${b.lowercase().replace(' ', '_')}")
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (listOf("All") + InverterKind.entries.map { it.label }).forEach { k ->
                            FilterChip(
                                selected = inverterKindFilter == k,
                                onClick = { inverterKindFilter = k },
                                label = { Text(k, maxLines = 1) }
                            )
                        }
                        listOf("All", "1Φ", "3Φ").forEach { ph ->
                            FilterChip(
                                selected = phaseFilter == ph,
                                onClick = { phaseFilter = ph },
                                label = { Text(if (ph == "All") "All Φ" else ph, maxLines = 1) }
                            )
                        }
                    }
                    Text(
                        "${filteredInverters.size} inverters across ${SolarEquipmentCatalog.inverterBrands.size} BD brands",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    if (filteredInverters.isEmpty()) {
                        SdEmptyState("No inverters match your filter.")
                    } else {
                        filteredInverters.forEach { inv ->
                            InverterDatasheetCard(
                                inv = inv,
                                onOpenDetail = { detailInverter = inv },
                                onSelectForMatch = {
                                    selectedInverterId = inv.id
                                    tabName = SolarDirectoryTab.SREDA_MATCH.name
                                }
                            )
                        }
                    }
                }

                SolarDirectoryTab.SREDA_MATCH -> {
                    // Quick Panel ↔ Inverter String Compatibility Matcher
                    val verdictColor = when (matchResult.verdict) {
                        "COMPATIBLE" -> lab.logicHigh
                        "INCOMPATIBLE" -> lab.faultColor
                        else -> lab.warningColor
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = verdictColor.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("sd_match_card")
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Quick String Compatibility", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(matchResult.verdict, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = verdictColor)
                            }
                            Text(
                                "Panel: ${matchPanel.brand} ${matchPanel.model} (${sdFmt(matchPanel.pmaxW, 0)}W)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SolarEquipmentCatalog.panels.forEach { p ->
                                    FilterChip(
                                        selected = p.id == selectedPanelId,
                                        onClick = { selectedPanelId = p.id },
                                        label = { Text("${p.brand.substringBefore(' ')} ${sdFmt(p.pmaxW, 0)}W", maxLines = 1) }
                                    )
                                }
                            }
                            Text(
                                "Inverter: ${matchInverter.brand} ${matchInverter.model} (${sdFmt(matchInverter.ratedAcKw, 1)} kW ${matchInverter.phaseLabel})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SolarEquipmentCatalog.inverters.forEach { inv ->
                                    FilterChip(
                                        selected = inv.id == selectedInverterId,
                                        onClick = { selectedInverterId = inv.id },
                                        label = { Text("${inv.brand} ${sdFmt(inv.ratedAcKw, 0)}k ${inv.phaseLabel}", maxLines = 1) }
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SdMetric("Safe String Ns", if (matchResult.isCompatible) "${matchResult.nsMinMpptHot}–${matchResult.nsMaxVocCold}" else "None", "Rec ${matchResult.nsRecommended}/str", Modifier.weight(1f), accent = verdictColor)
                                SdMetric("Array DC/AC", "${sdFmt(matchResult.recommendedArrayKw, 1)} kWp", "Ratio ${sdFmt(matchResult.dcAcRatio, 2)}", Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SdMetric("Voc @ 5°C", "${sdFmt(matchResult.vocColdV, 1)} V", "Max ${sdFmt(matchInverter.maxDcInputV, 0)} V", Modifier.weight(1f))
                                SdMetric("Vmp @ 65°C", "${sdFmt(matchResult.vmpHotV, 1)} V", "MPPT ${sdFmt(matchInverter.mpptMinV, 0)}–${sdFmt(matchInverter.mpptMaxV, 0)} V", Modifier.weight(1f))
                            }
                            Text(matchResult.notes, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            Button(
                                onClick = {
                                    sendToMppt(
                                        matchPanel, matchInverter,
                                        matchResult.nsRecommended,
                                        matchResult.parallelStringsPerMppt
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("sd_send_match_mppt_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Pair in MPPT String Lab", maxLines = 1)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onHandoffToLab(
                                            "solar_roi_lab",
                                            mapOf(
                                                "arrayKw" to sdFmt(matchResult.recommendedArrayKw, 1),
                                                "panelModel" to "${matchPanel.brand} ${matchPanel.model}",
                                                "invModel" to "${matchInverter.brand} ${matchInverter.model}"
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f).testTag("sd_send_match_roi_btn")
                                ) { Text("Send to Solar ROI", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                OutlinedButton(
                                    onClick = {
                                        onHandoffToLab(
                                            "solar_boq_lab",
                                            mapOf(
                                                "arrayKw" to sdFmt(matchResult.recommendedArrayKw, 1),
                                                "panelWatts" to sdFmt(matchPanel.pmaxW, 0),
                                                "panelModel" to "${matchPanel.brand} ${matchPanel.model}",
                                                "invModel" to "${matchInverter.brand} ${matchInverter.model}"
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f).testTag("sd_send_match_boq_btn")
                                ) { Text("Build BOQ PDF", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }

                    // SREDA Compliance Matrix
                    Text("Bangladesh SREDA Enlistment Overview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(SolarEquipmentCatalog.SREDA_PORTAL_NOTE, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Modules" to SredaApprovedModels.URL_APPROVED_MODULES,
                            "1Φ Inverters" to SredaApprovedModels.URL_APPROVED_1PH_INVERTERS,
                            "3Φ Inverters" to SredaApprovedModels.URL_APPROVED_3PH_INVERTERS
                        ).forEach { (label, url) ->
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).testTag("sd_open_sreda_${label.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    SolarEquipmentCatalog.brandComplianceSummary.forEach { row ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.8f)),
                            modifier = Modifier.fillMaxWidth().testTag("sd_sreda_row_${row.brand.lowercase().replace(' ', '_')}")
                        ) {
                            Row(
                                Modifier.padding(10.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${row.brand} · ${row.category} (${row.modelCount})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(row.note, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(8.dp))
                                SredaBadge(row.sredaStatus)
                            }
                        }
                    }
                }
            }
        }
    }

    detailPanel?.let { p ->
        AlertDialog(
            onDismissRequest = { detailPanel = null },
            title = { Text("${p.brand} ${p.model}", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SredaBadge(p.sredaStatus)
                    Text("${p.series} • ${p.cellTech} • ${p.cellCount} cells", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    HorizontalDivider()
                    SdDetailRow("Pmax (STC)", "${sdFmt(p.pmaxW, 0)} W")
                    SdDetailRow("Voc / Vmp", "${sdFmt(p.vocV, 2)} V / ${sdFmt(p.vmpV, 2)} V")
                    SdDetailRow("Isc / Imp", "${sdFmt(p.iscA, 2)} A / ${sdFmt(p.impA, 2)} A")
                    SdDetailRow("Efficiency", "${sdFmt(p.efficiencyPct, 2)} %")
                    SdDetailRow("Temp Coeff Voc / Pmp", "${sdFmt(p.tempCoeffVocPctPerC, 2)} / ${sdFmt(p.tempCoeffPmpPctPerC, 2)} %/°C")
                    SdDetailRow("Dimensions / Weight", "${p.dimensionsMm} mm · ${sdFmt(p.weightKg, 1)} kg")
                    SdDetailRow("Max System Voltage", "${p.maxSystemV} V DC")
                    SdDetailRow("Bifacial / Warranty", "${if (p.bifacial) "Yes" else "No"} · ${p.warrantyProductYr}y / ${p.warrantyPerfYr}y")
                    SdDetailRow("Standards", p.standards)
                    Text(p.bdOriginNote, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text(p.sredaStatus.detail, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val m = SolarEquipmentCatalog.matchPanelToInverter(p, matchInverter)
                    detailPanel = null
                    sendToMppt(p, matchInverter, m.nsRecommended, m.parallelStringsPerMppt)
                }) { Text("Use in MPPT Lab") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        copyText(context, "${p.brand} ${p.model}", "${p.pmaxW.toInt()}W | Voc ${p.vocV}V | Vmp ${p.vmpV}V | Isc ${p.iscA}A | Imp ${p.impA}A | Eff ${p.efficiencyPct}% | ${p.sredaStatus.badge}")
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                    TextButton(onClick = { detailPanel = null }) { Text("Close") }
                }
            }
        )
    }

    detailInverter?.let { inv ->
        AlertDialog(
            onDismissRequest = { detailInverter = null },
            title = { Text("${inv.brand} ${inv.model}", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SredaBadge(inv.sredaStatus)
                    Text("${inv.series} • ${inv.kind.label} • ${inv.phaseLabel}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    HorizontalDivider()
                    SdDetailRow("Rated AC / Max PV", "${sdFmt(inv.ratedAcKw, 1)} kW / ${sdFmt(inv.maxPvKw, 1)} kWp")
                    SdDetailRow("Max DC / Startup", "${sdFmt(inv.maxDcInputV, 0)} V / ${sdFmt(inv.startupV, 0)} V")
                    SdDetailRow("MPPT Window", "${sdFmt(inv.mpptMinV, 0)}–${sdFmt(inv.mpptMaxV, 0)} V")
                    SdDetailRow("MPPTs / Strings", "${inv.mpptCount} MPPT (${inv.stringsPerMppt} str each)")
                    SdDetailRow("Max Input Current", "${sdFmt(inv.maxInputCurrentPerMpptA, 1)} A / MPPT")
                    SdDetailRow("Max Efficiency", "${sdFmt(inv.maxEfficiencyPct, 1)} %")
                    SdDetailRow("Battery", inv.batteryVoltageNote)
                    SdDetailRow("Enclosure / Warranty", "${inv.ipRating} · ${inv.warrantyYr} yr")
                    SdDetailRow("Standards", inv.standards)
                    Text(inv.bdAvailabilityNote, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text(inv.sredaStatus.detail, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val m = SolarEquipmentCatalog.matchPanelToInverter(matchPanel, inv)
                    detailInverter = null
                    sendToMppt(matchPanel, inv, m.nsRecommended, m.parallelStringsPerMppt)
                }) { Text("Use in MPPT Lab") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        copyText(context, "${inv.brand} ${inv.model}", "${inv.ratedAcKw}kW ${inv.phaseLabel} ${inv.kind.label} | MPPT ${inv.mpptMinV}-${inv.mpptMaxV}V | Max ${inv.maxDcInputV}V | Imax ${inv.maxInputCurrentPerMpptA}A | ${inv.ipRating} | ${inv.sredaStatus.badge}")
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                    TextButton(onClick = { detailInverter = null }) { Text("Close") }
                }
            }
        )
    }
}

@Composable
private fun PanelDatasheetCard(
    panel: SolarPanelDatasheet,
    onOpenDetail: () -> Unit,
    onSelectForMatch: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onOpenDetail,
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("sd_panel_card_${panel.id}")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${panel.brand} · ${panel.model}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${panel.series} · ${panel.cellTech}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                SredaBadge(panel.sredaStatus)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SdMetric("Power", "${sdFmt(panel.pmaxW, 0)} W", "${sdFmt(panel.efficiencyPct, 1)}% η", Modifier.weight(1f), accent = cs.primary)
                SdMetric("Voc / Vmp", "${sdFmt(panel.vocV, 1)}V", "Vmp ${sdFmt(panel.vmpV, 1)}V", Modifier.weight(1f))
                SdMetric("Isc / Imp", "${sdFmt(panel.iscA, 1)}A", "Imp ${sdFmt(panel.impA, 1)}A", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${panel.dimensionsMm} mm · ${if (panel.bifacial) "Bifacial" else "Monofacial"}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                TextButton(onClick = onSelectForMatch) { Text("Match Inverter") }
            }
        }
    }
}

@Composable
private fun InverterDatasheetCard(
    inv: SolarInverterDatasheet,
    onOpenDetail: () -> Unit,
    onSelectForMatch: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onOpenDetail,
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("sd_inv_card_${inv.id}")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${inv.brand} · ${inv.model}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${inv.kind.label} · ${inv.phaseLabel} · ${inv.ipRating} · ${inv.batteryVoltageNote}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                SredaBadge(inv.sredaStatus)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SdMetric("AC / Max PV", "${sdFmt(inv.ratedAcKw, 1)}kW", "PV ${sdFmt(inv.maxPvKw, 1)}kWp", Modifier.weight(1f), accent = cs.primary)
                SdMetric("MPPT", "${sdFmt(inv.mpptMinV, 0)}–${sdFmt(inv.mpptMaxV, 0)}V", "Max ${sdFmt(inv.maxDcInputV, 0)}V", Modifier.weight(1f))
                SdMetric("Tracker", "${inv.mpptCount} MPPT", "${sdFmt(inv.maxInputCurrentPerMpptA, 1)}A · ${sdFmt(inv.maxEfficiencyPct, 1)}%", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(inv.bdAvailabilityNote, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                TextButton(onClick = onSelectForMatch) { Text("Match Panel") }
            }
        }
    }
}

@Composable
private fun SredaBadge(status: SredaStatus) {
    val lab = LocalLabColors.current
    val tint = when (status) {
        SredaStatus.LISTED_BRAND -> lab.logicHigh
        SredaStatus.VERIFY_MODEL -> lab.warningColor
        SredaStatus.NOT_LISTED -> MaterialTheme.colorScheme.outline
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Text(
            text = status.badge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SdMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(shape = RoundedCornerShape(9.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)), modifier = modifier) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SdDetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SdEmptyState(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun sdFmt(v: Double, digits: Int): String = String.format(Locale.US, "%.${digits}f", v)
