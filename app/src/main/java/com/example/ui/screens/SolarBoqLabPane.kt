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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.data.storage.LocalReportHistoryStore
import com.example.data.storage.SavedProposalRecord
import com.example.data.storage.SolarBoqPdfExporter
import com.example.data.storage.SolarProposalMeta
import com.example.domain.calculators.BoqCategory
import com.example.domain.calculators.BoqLineItem
import com.example.domain.calculators.SolarBoqEngine
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val BOQ_LAB_KEY = "solar_boq_lab"

@Composable
fun SolarBoqLabPane(
    currency: AppCurrency = AppCurrency.BDT,
    onSelectCurrency: (AppCurrency) -> Unit = {},
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current

    var activeCurrency by remember(currency) { mutableStateOf(currency) }
    var clientName by rememberSaveable { mutableStateOf("Green Roof Enterprise") }
    var siteLocation by rememberSaveable { mutableStateOf("Dhaka, Bangladesh") }
    var systemKwText by rememberSaveable { mutableStateOf("10") }
    var panelWattsText by rememberSaveable { mutableStateOf("580") }
    var panelModelText by rememberSaveable { mutableStateOf("N-Type TOPCon Bifacial") }
    var inverterModelText by rememberSaveable { mutableStateOf("Grid-Tied String Inverter") }
    var batteryKwhText by rememberSaveable { mutableStateOf("0") }
    var batteryModelText by rememberSaveable { mutableStateOf("48V 100Ah LFP Module") }
    var includeNetMeter by rememberSaveable { mutableStateOf(true) }
    var pshText by rememberSaveable { mutableStateOf("4.7") }
    var shadeLossText by rememberSaveable { mutableStateOf("2.0") }
    var tariffText by rememberSaveable { mutableStateOf(currency.defaultTariffPerKwh.toString()) }
    var discountText by rememberSaveable { mutableStateOf("0") }
    var marginText by rememberSaveable { mutableStateOf("8") }
    var vatText by rememberSaveable { mutableStateOf("5") }
    var prefillBadge by rememberSaveable { mutableStateOf("") }
    var pdfStatus by remember { mutableStateOf("") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var showAddItem by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("") }
    var customSpec by remember { mutableStateOf("") }
    var customQty by remember { mutableStateOf("1") }
    var customUnit by remember { mutableStateOf("lot") }
    var customRate by remember { mutableStateOf("15000") }
    var proposalHistory by remember { mutableStateOf(LocalReportHistoryStore.listProposals(context)) }
    var showHistory by remember { mutableStateOf(false) }

    var items by remember {
        mutableStateOf(
            SolarBoqEngine.generateDefaultItems(
                systemKw = 10.0,
                panelWatts = 580.0,
                currency = activeCurrency
            )
        )
    }

    fun regenerateItems(cur: AppCurrency = activeCurrency) {
        items = SolarBoqEngine.generateDefaultItems(
            systemKw = systemKwText.toDoubleOrNull() ?: 10.0,
            panelWatts = panelWattsText.toDoubleOrNull() ?: 580.0,
            panelModel = panelModelText.ifBlank { "N-Type TOPCon Bifacial" },
            inverterModel = inverterModelText.ifBlank { "Grid-Tied String Inverter" },
            batteryKwh = batteryKwhText.toDoubleOrNull() ?: 0.0,
            batteryModel = batteryModelText.ifBlank { "48V LFP Pack" },
            includeNetMeter = includeNetMeter,
            currency = cur
        )
    }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            val tags = mutableListOf<String>()
            initialPrefill["clientName"]?.takeIf { it.isNotBlank() }?.let { clientName = it; tags += it }
            initialPrefill["siteLocation"]?.takeIf { it.isNotBlank() }?.let { siteLocation = it }
            initialPrefill["arrayKw"]?.let { systemKwText = it; tags += "${it} kWp" }
            initialPrefill["panelWatts"]?.let { panelWattsText = it }
            initialPrefill["panelModel"]?.let { panelModelText = it; tags += it }
            initialPrefill["invModel"]?.let { inverterModelText = it }
            initialPrefill["batteryKwh"]?.let { batteryKwhText = it; tags += "${it} kWh BESS" }
            initialPrefill["batteryModel"]?.let { batteryModelText = it }
            initialPrefill["city"]?.takeIf { it.isNotBlank() }?.let {
                if (initialPrefill["siteLocation"].isNullOrBlank()) siteLocation = "$it, Bangladesh"
                tags += it
            }
            initialPrefill["psh"]?.let { pshText = it; tags += "PSH $it" }
            initialPrefill["shadeLossPct"]?.let { shadeLossText = it; tags += "Shade $it%" }
            if (tags.isNotEmpty()) {
                prefillBadge = "Loaded: ${tags.joinToString(" · ")}"
                regenerateItems()
            }
        }
    }

    val summary = remember(items, systemKwText, discountText, marginText, vatText, pshText, shadeLossText, tariffText) {
        SolarBoqEngine.calculate(
            items = items,
            systemKw = systemKwText.toDoubleOrNull() ?: 10.0,
            discountPct = discountText.toDoubleOrNull() ?: 0.0,
            marginPct = marginText.toDoubleOrNull() ?: 0.0,
            vatPct = vatText.toDoubleOrNull() ?: 0.0,
            peakSunHours = pshText.toDoubleOrNull() ?: 4.7,
            shadeLossPct = shadeLossText.toDoubleOrNull() ?: 0.0,
            tariffPerKwh = tariffText.toDoubleOrNull() ?: activeCurrency.defaultTariffPerKwh
        )
    }

    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == BOQ_LAB_KEY } }

    LaunchedEffect(summary, activeCurrency, siteLocation) {
        onReportSnapshot(
            listOf(
                "Client / Site" to "$clientName — $siteLocation",
                "System Size" to "${boqFmt(systemKwText.toDoubleOrNull() ?: 10.0, 1)} kWp",
                "Grand Total" to activeCurrency.formatAmount(summary.grandTotal),
                "Cost per Wp" to "${activeCurrency.unitSymbol}${boqFmt(summary.costPerWp, 1)}/Wp",
                "Est. Payback" to "${boqFmt(summary.estSimplePaybackYr, 1)} yrs"
            ),
            "Grand Total = (Equipment + BOS + Services − Discount + Margin) × (1 + VAT%)"
        )
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp).testTag("solar_boq_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Currency selector + regenerate
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppCurrency.entries.forEach { cur ->
                FilterChip(
                    selected = activeCurrency == cur,
                    onClick = {
                        activeCurrency = cur
                        tariffText = cur.defaultTariffPerKwh.toString()
                        onSelectCurrency(cur)
                        regenerateItems(cur)
                    },
                    label = { Text("${cur.code} (${cur.unitSymbol})", maxLines = 1) },
                    modifier = Modifier.testTag("boq_cur_${cur.code.lowercase()}")
                )
            }
            FilterChip(
                selected = includeNetMeter,
                onClick = {
                    includeNetMeter = !includeNetMeter
                    regenerateItems()
                },
                label = { Text("Net Meter", maxLines = 1) }
            )
        }

        if (prefillBadge.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = lab.logicHigh.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, lab.logicHigh.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(prefillBadge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = lab.logicHigh, modifier = Modifier.padding(10.dp))
            }
        }

        if (labPresets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                labPresets.forEach { p ->
                    InputChip(
                        selected = false,
                        onClick = {
                            val parts = p.data.split("|")
                            if (parts.size >= 5) {
                                systemKwText = parts[1]; discountText = parts[2]; marginText = parts[3]; vatText = parts[4]
                                regenerateItems()
                            }
                        },
                        label = { Text(p.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingIcon = {
                            IconButton(onClick = { onDeletePreset(p.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(16.dp))
                            }
                        }
                    )
                }
            }
        }

        // Summary KPI Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("boq_summary_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Turnkey Proposal Total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${activeCurrency.unitSymbol}${boqFmt(summary.costPerWp, 1)}/Wp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary
                    )
                }
                Text(
                    activeCurrency.formatAmount(summary.grandTotal),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoqMetric("Annual Yield", "${String.format(Locale.US, "%,.0f", summary.estAnnualYieldKwh)} kWh", "Shade ${shadeLossText}%", Modifier.weight(1f))
                    BoqMetric("Est. Payback", "${boqFmt(summary.estSimplePaybackYr, 1)} yrs", "${activeCurrency.formatAmount(summary.estAnnualSavings)}/yr", Modifier.weight(1f))
                }
            }
        }

        // Primary Actions: Export Proposal PDF, Copy, Save
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val meta = SolarProposalMeta(
                        clientName = clientName,
                        siteLocation = siteLocation,
                        systemKw = systemKwText.toDoubleOrNull() ?: 10.0,
                        currency = activeCurrency,
                        peakSunHours = pshText.toDoubleOrNull() ?: 4.7,
                        shadeLossPct = shadeLossText.toDoubleOrNull() ?: 0.0,
                        discountPct = discountText.toDoubleOrNull() ?: 0.0,
                        marginPct = marginText.toDoubleOrNull() ?: 0.0,
                        vatPct = vatText.toDoubleOrNull() ?: 0.0
                    )
                    val res = SolarBoqPdfExporter.shareProposalPdf(context, meta, summary)
                    pdfStatus = res.fold(
                        onSuccess = { "Proposal PDF exported: ${it.name}" },
                        onFailure = { "PDF export failed: ${it.message}" }
                    )
                },
                modifier = Modifier.weight(1.4f).testTag("boq_export_pdf_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Proposal PDF", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    val rec = SavedProposalRecord(
                        clientName = clientName.trim().ifBlank { "Valued Client" },
                        siteLocation = siteLocation.trim().ifBlank { "Bangladesh" },
                        systemKw = systemKwText.toDoubleOrNull() ?: 10.0,
                        panelWatts = panelWattsText.toDoubleOrNull() ?: 580.0,
                        panelModel = panelModelText,
                        inverterModel = inverterModelText,
                        batteryKwh = batteryKwhText.toDoubleOrNull() ?: 0.0,
                        batteryModel = batteryModelText,
                        includeNetMeter = includeNetMeter,
                        currencyCode = activeCurrency.code,
                        grandTotal = summary.grandTotal,
                        psh = pshText.toDoubleOrNull() ?: 4.7,
                        shadeLossPct = shadeLossText.toDoubleOrNull() ?: 0.0,
                        discountPct = discountText.toDoubleOrNull() ?: 0.0,
                        marginPct = marginText.toDoubleOrNull() ?: 0.0,
                        vatPct = vatText.toDoubleOrNull() ?: 0.0,
                        tariffPerKwh = tariffText.toDoubleOrNull() ?: activeCurrency.defaultTariffPerKwh,
                        items = items
                    )
                    proposalHistory = LocalReportHistoryStore.saveProposal(context, rec)
                    pdfStatus = "Proposal saved locally (${proposalHistory.size} in history)."
                },
                modifier = Modifier.weight(0.95f).testTag("boq_save_history_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", maxLines = 1)
            }
            IconButton(
                onClick = {
                    val sb = StringBuilder("Solar BOQ (${systemKwText} kWp - $clientName)\n")
                    items.forEach { sb.append("- ${it.title}: ${it.quantity} ${it.unit} x ${activeCurrency.formatAmount(it.unitPrice)} = ${activeCurrency.formatAmount(it.lineTotal)}\n") }
                    sb.append("Grand Total: ${activeCurrency.formatAmount(summary.grandTotal)} | Payback: ${boqFmt(summary.estSimplePaybackYr, 1)} yrs")
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                        ?.setPrimaryClip(ClipData.newPlainText("Solar BOQ", sb.toString()))
                    pdfStatus = "BOQ summary copied to clipboard."
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("boq_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy BOQ summary")
            }
            IconButton(onClick = { showSave = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("boq_save_preset_btn")) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save BOQ preset")
            }
        }
        if (pdfStatus.isNotBlank()) {
            Text(pdfStatus, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.testTag("boq_status_text"))
        }

        // Saved Proposal History toggle
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    proposalHistory = LocalReportHistoryStore.listProposals(context)
                    showHistory = !showHistory
                },
                modifier = Modifier.testTag("boq_toggle_history_btn")
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (showHistory) "Hide History (${proposalHistory.size})" else "Saved Proposals (${proposalHistory.size})")
            }
        }

        if (showHistory) {
            BoqCard("Saved Proposal History") {
                if (proposalHistory.isEmpty()) {
                    Text(
                        "No proposals saved yet. Tap Save to keep a local record you can reload or re-export later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                } else {
                    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
                    proposalHistory.forEach { rec ->
                        val recCur = AppCurrency.entries.firstOrNull { it.code == rec.currencyCode } ?: activeCurrency
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cs.surface,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().testTag("boq_history_row_${rec.id}")
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(rec.clientName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "${rec.siteLocation} • ${boqFmt(rec.systemKw, 1)} kWp • ${dateFmt.format(Date(rec.createdAtMs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                                Text(
                                    recCur.formatAmount(rec.grandTotal),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            clientName = rec.clientName
                                            siteLocation = rec.siteLocation
                                            systemKwText = boqFmt(rec.systemKw, 1).removeSuffix(".0")
                                            panelWattsText = boqFmt(rec.panelWatts, 0)
                                            panelModelText = rec.panelModel
                                            inverterModelText = rec.inverterModel
                                            batteryKwhText = boqFmt(rec.batteryKwh, 1).removeSuffix(".0")
                                            batteryModelText = rec.batteryModel
                                            includeNetMeter = rec.includeNetMeter
                                            activeCurrency = recCur
                                            onSelectCurrency(recCur)
                                            pshText = boqFmt(rec.psh, 1)
                                            shadeLossText = boqFmt(rec.shadeLossPct, 1)
                                            discountText = boqFmt(rec.discountPct, 1).removeSuffix(".0")
                                            marginText = boqFmt(rec.marginPct, 1).removeSuffix(".0")
                                            vatText = boqFmt(rec.vatPct, 1).removeSuffix(".0")
                                            tariffText = rec.tariffPerKwh.toString()
                                            if (rec.items.isNotEmpty()) items = rec.items
                                            showHistory = false
                                            pdfStatus = "Loaded proposal for ${rec.clientName}."
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Load", maxLines = 1) }
                                    OutlinedButton(
                                        onClick = {
                                            val meta = SolarProposalMeta(
                                                clientName = rec.clientName,
                                                siteLocation = rec.siteLocation,
                                                systemKw = rec.systemKw,
                                                currency = recCur,
                                                peakSunHours = rec.psh,
                                                shadeLossPct = rec.shadeLossPct,
                                                discountPct = rec.discountPct,
                                                marginPct = rec.marginPct,
                                                vatPct = rec.vatPct
                                            )
                                            val sum = SolarBoqEngine.calculate(
                                                items = rec.items,
                                                systemKw = rec.systemKw,
                                                discountPct = rec.discountPct,
                                                marginPct = rec.marginPct,
                                                vatPct = rec.vatPct,
                                                peakSunHours = rec.psh,
                                                shadeLossPct = rec.shadeLossPct,
                                                tariffPerKwh = rec.tariffPerKwh
                                            )
                                            val res = SolarBoqPdfExporter.shareProposalPdf(context, meta, sum)
                                            pdfStatus = res.fold(
                                                onSuccess = { "Re-exported ${it.name}" },
                                                onFailure = { "Export failed: ${it.message}" }
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("PDF", maxLines = 1) }
                                    IconButton(
                                        onClick = { proposalHistory = LocalReportHistoryStore.deleteProposal(context, rec.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete proposal", tint = cs.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Project & Pricing Parameters
        BoqCard("Client, System & Pricing") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = siteLocation, onValueChange = { siteLocation = it }, label = { Text("Site City") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BoqNum("Size (kWp)", systemKwText, { systemKwText = it }, Modifier.weight(1f))
                BoqNum("Panel (W)", panelWattsText, { panelWattsText = it }, Modifier.weight(1f))
                BoqNum("BESS (kWh)", batteryKwhText, { batteryKwhText = it }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BoqNum("PSH (h/d)", pshText, { pshText = it }, Modifier.weight(1f))
                BoqNum("Shade (%)", shadeLossText, { shadeLossText = it }, Modifier.weight(1f))
                BoqNum("Tariff", tariffText, { tariffText = it }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BoqNum("Discount %", discountText, { discountText = it }, Modifier.weight(1f))
                BoqNum("Margin %", marginText, { marginText = it }, Modifier.weight(1f))
                BoqNum("VAT %", vatText, { vatText = it }, Modifier.weight(1f))
            }
            FilledTonalButton(onClick = { regenerateItems() }, modifier = Modifier.fillMaxWidth().testTag("boq_regenerate_btn")) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Recalculate Default BOQ Quantities", maxLines = 1)
            }
        }

        // Itemized BOQ Lines
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Itemized BOQ (${items.size} items)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            TextButton(onClick = { showAddItem = !showAddItem }, modifier = Modifier.testTag("boq_add_item_btn")) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showAddItem) "Close" else "Add Item")
            }
        }

        if (showAddItem) {
            BoqCard("Add Custom BOQ Item") {
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    placeholder = { Text("Item Title (e.g., Surge Arrester)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("boq_custom_title_input")
                )
                OutlinedTextField(
                    value = customSpec,
                    onValueChange = { customSpec = it },
                    placeholder = { Text("Specification") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoqNum("Qty", customQty, { customQty = it }, Modifier.weight(1f))
                    OutlinedTextField(
                        value = customUnit,
                        onValueChange = { customUnit = it },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    BoqNum("Rate (${activeCurrency.unitSymbol})", customRate, { customRate = it }, Modifier.weight(1.2f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showAddItem = false }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val t = customTitle.trim().ifBlank { "Custom BOS Item" }
                            items = items + BoqLineItem(
                                id = "custom_${System.currentTimeMillis()}",
                                title = t,
                                spec = customSpec.ifBlank { "Custom project addition" },
                                category = BoqCategory.BOS,
                                unit = customUnit.ifBlank { "lot" },
                                quantity = customQty.toDoubleOrNull() ?: 1.0,
                                unitPrice = customRate.toDoubleOrNull() ?: 0.0
                            )
                            customTitle = ""; customSpec = ""; showAddItem = false
                        },
                        modifier = Modifier.testTag("boq_add_confirm_btn")
                    ) { Text("Add") }
                }
            }
        }

        items.forEachIndexed { idx, item ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("boq_item_${item.id}")
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("${item.category.label} · ${item.spec}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(
                            onClick = { items = items.filterIndexed { i, _ -> i != idx } },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove item", tint = cs.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BoqNum(
                            label = "Qty (${item.unit})",
                            value = if (item.quantity == item.quantity.toInt().toDouble()) item.quantity.toInt().toString() else boqFmt(item.quantity, 1),
                            onChange = { txt ->
                                val v = txt.toDoubleOrNull() ?: 0.0
                                items = items.toMutableList().apply { set(idx, item.copy(quantity = v)) }
                            },
                            modifier = Modifier.weight(0.9f)
                        )
                        BoqNum(
                            label = "Rate (${activeCurrency.unitSymbol})",
                            value = if (item.unitPrice == item.unitPrice.toInt().toDouble()) item.unitPrice.toInt().toString() else boqFmt(item.unitPrice, 1),
                            onChange = { txt ->
                                val v = txt.toDoubleOrNull() ?: 0.0
                                items = items.toMutableList().apply { set(idx, item.copy(unitPrice = v)) }
                            },
                            modifier = Modifier.weight(1.1f)
                        )
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                            Text("Amount", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text(
                                activeCurrency.formatAmount(item.lineTotal),
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Breakdown Totals
        BoqCard("Cost Breakdown") {
            BoqTotRow("Equipment Subtotal", activeCurrency.formatAmount(summary.equipmentSubtotal))
            BoqTotRow("BOS & Protection", activeCurrency.formatAmount(summary.bosSubtotal))
            BoqTotRow("Metering & Services", activeCurrency.formatAmount(summary.servicesSubtotal))
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
            if (summary.discountAmount > 0.0) BoqTotRow("Discount (${discountText}%)", "- ${activeCurrency.formatAmount(summary.discountAmount)}")
            if (summary.marginAmount > 0.0) BoqTotRow("EPC Margin (${marginText}%)", activeCurrency.formatAmount(summary.marginAmount))
            BoqTotRow("VAT / Tax (${vatText}%)", activeCurrency.formatAmount(summary.vatAmount))
            BoqTotRow("Grand Total", activeCurrency.formatAmount(summary.grandTotal), bold = true)
        }

        OutlinedButton(
            onClick = {
                onHandoffToLab(
                    "solar_roi_lab",
                    mapOf(
                        "clientName" to clientName,
                        "siteLocation" to siteLocation,
                        "arrayKw" to systemKwText,
                        "psh" to pshText,
                        "shadeLossPct" to shadeLossText,
                        "installCost" to summary.grandTotal.toInt().toString()
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("boq_handoff_roi_btn")
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Send Turnkey Cost to Solar PV ROI", maxLines = 1)
        }
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save Solar BOQ Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSave = false },
            onConfirm = {
                val lbl = saveName.trim().ifBlank { "$clientName ${systemKwText}kWp" }
                onSavePreset(BOQ_LAB_KEY, lbl, "${systemKwText}kWp · ${activeCurrency.formatAmount(summary.grandTotal)}", "BOQ|$systemKwText|$discountText|$marginText|$vatText")
                saveName = ""; showSave = false
            }
        )
    }
}

@Composable
private fun BoqCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun BoqMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(9.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), modifier = modifier) {
        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BoqNum(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
private fun BoqTotRow(label: String, value: String, bold: Boolean = false) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun boqFmt(v: Double, digits: Int) = String.format(Locale.US, "%.${digits}f", v)
