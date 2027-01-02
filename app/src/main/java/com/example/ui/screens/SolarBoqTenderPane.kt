package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.storage.ClientJobStore
import com.example.data.storage.NetMeteringApplicationMeta
import com.example.data.storage.NetMeteringApprovalPdfExporter
import com.example.domain.calculators.BoqTenderPricingEngine
import com.example.domain.calculators.TenderBoqInput
import com.example.domain.calculators.TenderBoqLineItem
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

private const val TENDER_BOQ_FILE = "tender_boq_items.json"

private val BOQ_CATEGORIES = listOf(
    "Major Equipment",
    "Energy Storage",
    "Substation & HT/LT",
    "Balance of System",
    "Civil & RCC Works",
    "EPC Services"
)

private fun loadSavedBoqItems(context: Context): List<TenderBoqLineItem>? = runCatching {
    val f = File(context.filesDir, TENDER_BOQ_FILE)
    if (!f.exists()) return null
    val arr = JSONArray(f.readText(Charsets.UTF_8))
    if (arr.length() == 0) return null
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val qty = o.optDouble("qty", 1.0)
            val rate = o.optDouble("unitRateBdt", 0.0)
            add(
                TenderBoqLineItem(
                    id = o.optString("id", "boq_${i + 1}"),
                    category = o.optString("category", "Major Equipment"),
                    description = o.optString("description", "Line Item"),
                    qty = qty,
                    unit = o.optString("unit", "Lot"),
                    unitRateBdt = rate,
                    totalBdt = qty * rate
                )
            )
        }
    }
}.getOrNull()

private fun saveBoqItems(context: Context, items: List<TenderBoqLineItem>) {
    runCatching {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("category", item.category)
                    put("description", item.description)
                    put("qty", item.qty)
                    put("unit", item.unit)
                    put("unitRateBdt", item.unitRateBdt)
                }
            )
        }
        val target = File(context.filesDir, TENDER_BOQ_FILE)
        val tmp = File(context.filesDir, "$TENDER_BOQ_FILE.tmp")
        tmp.writeText(arr.toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(arr.toString(2), Charsets.UTF_8)
            tmp.delete()
        }
    }
}

@Composable
fun SolarBoqTenderPane(
    currency: AppCurrency = AppCurrency.BDT,
    initialPrefill: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var activeJob by remember { mutableStateOf(ClientJobStore.getActiveJob(context)) }
    var projectName by remember { mutableStateOf(activeJob?.clientName ?: "Rooftop Solar C&I Tender Project") }
    var capacityText by remember { mutableStateOf(activeJob?.let { String.format(Locale.US, "%.1f", it.systemKwp) } ?: "1000.0") }
    var inverterKwText by remember { mutableStateOf("800.0") }
    var txKvaText by remember {
        mutableStateOf(
            activeJob?.let {
                val tx = if (it.transformerKva > 0.0) it.transformerKva else ClientJobStore.recommendTransformerKva(it.systemKwp)
                String.format(Locale.US, "%.0f", tx)
            } ?: "1000.0"
        )
    }
    var battKwhText by remember { mutableStateOf("400.0") }
    var includeBatt by remember { mutableStateOf(true) }
    var panelWattText by remember { mutableStateOf(activeJob?.let { String.format(Locale.US, "%.0f", it.panelWatts) } ?: "580.0") }
    var shadeLossText by remember { mutableStateOf(activeJob?.let { String.format(Locale.US, "%.1f", it.shadeLossPct) } ?: "2.0") }
    var vatText by remember { mutableStateOf("15.0") }
    var contingencyText by remember { mutableStateOf("5.0") }
    var marginText by remember { mutableStateOf("12.0") }

    // Net-Metering Approval Metadata (auto-synced with Active Job & Substation handoff)
    var consumerAccountText by remember { mutableStateOf(activeJob?.consumerAccount?.takeIf { it.isNotBlank() } ?: "DESCO-CUST-889124") }
    var utilityProviderText by remember { mutableStateOf(activeJob?.utilityProvider?.takeIf { it.isNotBlank() } ?: "DESCO") }
    var substationNameText by remember { mutableStateOf(activeJob?.substationName?.takeIf { it.isNotBlank() } ?: "132/33/11kV Grid Substation") }
    var consumerCategoryText by remember { mutableStateOf(activeJob?.consumerCategory?.takeIf { it.isNotBlank() } ?: "HT-1 Industrial") }
    var siteAddressText by remember { mutableStateOf(activeJob?.siteLocation?.takeIf { it.isNotBlank() } ?: "Dhaka, Bangladesh") }
    var inverterModelText by remember { mutableStateOf(activeJob?.inverterModel?.takeIf { it.isNotBlank() } ?: "Huawei SUN2000-100KTL-M2") }
    var panelModelText by remember { mutableStateOf(activeJob?.panelModel?.takeIf { it.isNotBlank() } ?: "LONGi Hi-MO 7 585W TOPCon") }
    var engineerNameText by remember { mutableStateOf("Engr. M. Atikul Islam, PEng") }

    var statusMsg by remember { mutableStateOf<String?>(null) }
    var handoffBanner by remember { mutableStateOf("") }

    val input = remember(
        projectName, capacityText, inverterKwText, txKvaText, battKwhText,
        includeBatt, panelWattText, vatText, contingencyText, marginText
    ) {
        TenderBoqInput(
            projectName = projectName,
            systemCapacityKwp = capacityText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1000.0,
            inverterCapacityKw = inverterKwText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 800.0,
            transformerKva = txKvaText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1000.0,
            batteryStorageKwh = battKwhText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 400.0,
            includeBattery = includeBatt,
            panelWatt = panelWattText.toDoubleOrNull()?.coerceAtLeast(100.0) ?: 580.0,
            vatRatePct = vatText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 15.0,
            contingencyPct = contingencyText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 5.0,
            epcMarginPct = marginText.toDoubleOrNull()?.coerceIn(0.0, 60.0) ?: 12.0
        )
    }

    var editableItems by remember {
        mutableStateOf(loadSavedBoqItems(context) ?: BoqTenderPricingEngine.generate(input).items)
    }

    fun refreshItemsAndBanner(tags: List<String>) {
        val refreshedInput = TenderBoqInput(
            projectName = projectName,
            systemCapacityKwp = capacityText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1000.0,
            inverterCapacityKw = inverterKwText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 800.0,
            transformerKva = txKvaText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1000.0,
            batteryStorageKwh = battKwhText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 400.0,
            includeBattery = includeBatt,
            panelWatt = panelWattText.toDoubleOrNull()?.coerceAtLeast(100.0) ?: 580.0,
            vatRatePct = vatText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 15.0,
            contingencyPct = contingencyText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 5.0,
            epcMarginPct = marginText.toDoubleOrNull()?.coerceIn(0.0, 60.0) ?: 12.0
        )
        editableItems = BoqTenderPricingEngine.generate(refreshedInput).items
        if (tags.isNotEmpty()) handoffBanner = "Synced: ${tags.joinToString(" · ")}"
    }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            val tags = mutableListOf<String>()
            val cName = initialPrefill["clientName"].orEmpty()
            val site = initialPrefill["siteLocation"].orEmpty()
            if (site.isNotBlank()) siteAddressText = site
            if (cName.isNotBlank()) {
                projectName = if (site.isNotBlank()) "$cName — $site" else cName
                tags += cName
            }
            val kwpStr = initialPrefill["solarKwp"] ?: initialPrefill["arrayKw"]
            val explicitTx = (initialPrefill["transformerKva"] ?: initialPrefill["kva"])?.toDoubleOrNull()
            kwpStr?.toDoubleOrNull()?.let { kw ->
                capacityText = String.format(Locale.US, "%.1f", kw)
                val acKw = (initialPrefill["totalAcKw"] ?: initialPrefill["inverterKw"])?.toDoubleOrNull() ?: (kw * 0.85)
                inverterKwText = String.format(Locale.US, "%.1f", acKw)
                if (explicitTx == null) {
                    txKvaText = String.format(Locale.US, "%.0f", ClientJobStore.recommendTransformerKva(kw))
                }
                tags += "${capacityText} kWp"
            }
            explicitTx?.let { tx ->
                txKvaText = String.format(Locale.US, "%.0f", tx)
                tags += "${txKvaText} kVA TX"
            }
            initialPrefill["panelWatts"]?.takeIf { it.isNotBlank() }?.let { pw ->
                panelWattText = pw
            }
            initialPrefill["shadeLossPct"]?.takeIf { it.isNotBlank() }?.let { sh ->
                shadeLossText = sh
                tags += "Shade $sh%"
            }
            initialPrefill["utility"]?.takeIf { it.isNotBlank() }?.let { utilityProviderText = it; tags += it }
            initialPrefill["consumerAccount"]?.takeIf { it.isNotBlank() }?.let { consumerAccountText = it }
            initialPrefill["substationName"]?.takeIf { it.isNotBlank() }?.let { substationNameText = it }
            initialPrefill["consumerCategory"]?.takeIf { it.isNotBlank() }?.let { consumerCategoryText = it }
            initialPrefill["invModel"]?.takeIf { it.isNotBlank() }?.let { inverterModelText = it }
            initialPrefill["panelModel"]?.takeIf { it.isNotBlank() }?.let { panelModelText = it }
            initialPrefill["engineerName"]?.takeIf { it.isNotBlank() }?.let { engineerNameText = it }
            if (tags.isNotEmpty()) {
                refreshItemsAndBanner(tags)
            }
        }
    }
    var showItemEditor by remember { mutableStateOf(false) }
    var editingItemId by remember { mutableStateOf<String?>(null) }
    var editCat by remember { mutableStateOf(BOQ_CATEGORIES.first()) }
    var editDesc by remember { mutableStateOf("") }
    var editQty by remember { mutableStateOf("1") }
    var editUnit by remember { mutableStateOf("Lot") }
    var editRate by remember { mutableStateOf("0") }

    val result = remember(editableItems, input.systemCapacityKwp, input.vatRatePct, input.contingencyPct, input.epcMarginPct) {
        BoqTenderPricingEngine.recalculateFromItems(
            items = editableItems,
            systemCapacityKwp = input.systemCapacityKwp,
            vatRatePct = input.vatRatePct,
            contingencyPct = input.contingencyPct,
            epcMarginPct = input.epcMarginPct
        )
    }

    fun persistItems(next: List<TenderBoqLineItem>) {
        editableItems = next
        saveBoqItems(context, next)
    }

    fun openAddItem() {
        editingItemId = null
        editCat = BOQ_CATEGORIES[4]
        editDesc = ""
        editQty = "1"
        editUnit = "Lot"
        editRate = "150000"
        showItemEditor = true
    }

    fun openEditItem(item: TenderBoqLineItem) {
        editingItemId = item.id
        editCat = item.category
        editDesc = item.description
        editQty = String.format(Locale.US, "%.2f", item.qty).trimEnd('0').trimEnd('.')
        editUnit = item.unit
        editRate = String.format(Locale.US, "%.2f", item.unitRateBdt).trimEnd('0').trimEnd('.')
        showItemEditor = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("solar_boq_tender_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.RequestQuote, contentDescription = null, tint = labColors.warningColor, modifier = Modifier.size(26.dp))
                Column(Modifier.weight(1f)) {
                    Text("Automated Tender BOQ & Cost Estimator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Editable line items, VAT/margin & Net-Metering Approval PDF", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }

        activeJob?.let { job ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("tender_active_job_strip")
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.FolderShared, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${job.jobCode} · ${job.clientName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${String.format(Locale.US, "%.1f", job.systemKwp)} kWp · ${job.utilityProvider} · TX ${String.format(Locale.US, "%.0f", if (job.transformerKva > 0) job.transformerKva else ClientJobStore.recommendTransformerKva(job.systemKwp))} kVA",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            projectName = "${job.clientName} — ${job.siteLocation}"
                            capacityText = String.format(Locale.US, "%.1f", job.systemKwp)
                            val tx = if (job.transformerKva > 0.0) job.transformerKva else ClientJobStore.recommendTransformerKva(job.systemKwp)
                            txKvaText = String.format(Locale.US, "%.0f", tx)
                            inverterKwText = String.format(Locale.US, "%.1f", job.systemKwp * 0.85)
                            panelWattText = String.format(Locale.US, "%.0f", job.panelWatts)
                            shadeLossText = String.format(Locale.US, "%.1f", job.shadeLossPct)
                            utilityProviderText = job.utilityProvider
                            siteAddressText = job.siteLocation
                            if (job.consumerAccount.isNotBlank()) consumerAccountText = job.consumerAccount
                            if (job.substationName.isNotBlank()) substationNameText = job.substationName
                            if (job.consumerCategory.isNotBlank()) consumerCategoryText = job.consumerCategory
                            if (job.inverterModel.isNotBlank()) inverterModelText = job.inverterModel
                            if (job.panelModel.isNotBlank()) panelModelText = job.panelModel
                            refreshItemsAndBanner(listOf(job.jobCode, "${capacityText} kWp", "${txKvaText} kVA TX", job.utilityProvider))
                            statusMsg = "Loaded ${job.jobCode} (${job.clientName}) & Net-Metering specs."
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("tender_load_job_btn")
                    ) { Text("Load", maxLines = 1) }
                    TextButton(
                        onClick = {
                            activeJob = ClientJobStore.syncSizingToActiveJob(
                                context = context,
                                systemKwp = input.systemCapacityKwp,
                                transformerKva = input.transformerKva,
                                panelModel = panelModelText.trim(),
                                inverterModel = inverterModelText.trim(),
                                utilityProvider = utilityProviderText.trim(),
                                consumerAccount = consumerAccountText.trim(),
                                substationName = substationNameText.trim(),
                                consumerCategory = consumerCategoryText.trim()
                            )
                            statusMsg = "Synced Tender & Net-Metering specs back to ${job.jobCode}."
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("tender_sync_job_btn")
                    ) { Text("Sync", maxLines = 1) }
                }
            }
        }

        if (handoffBanner.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = labColors.logicHigh.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, labColors.logicHigh.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("tender_handoff_banner")
            ) {
                Text(
                    handoffBanner,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = labColors.logicHigh,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Action Buttons
        Button(
            onClick = {
                val branding = com.example.data.storage.CompanyBrandingStore.load(context)
                val epcContractor = branding.companyName.trim().ifBlank { "Licensed Solar EPC Contractor (SREDA Class-A)" }
                val meta = NetMeteringApplicationMeta(
                    applicantName = projectName.trim().ifBlank { "Solar PV Applicant" },
                    consumerAccountNumber = consumerAccountText.trim().ifBlank { "PENDING-A/C" },
                    utilityProvider = utilityProviderText.trim().ifBlank { "DESCO" },
                    substationName = substationNameText.trim().ifBlank { "${txKvaText}kVA Substation" },
                    transformerCapacityKva = input.transformerKva.coerceAtLeast(10.0),
                    solarCapacityKwp = input.systemCapacityKwp,
                    inverterBrandModel = inverterModelText.trim().ifBlank { "SREDA-Listed Grid-Tied Inverter" },
                    panelBrandModel = panelModelText.trim().ifBlank { "${panelWattText}W TOPCon PV Module" },
                    consumerCategory = consumerCategoryText.trim().ifBlank { "HT-1 Industrial" },
                    siteAddress = siteAddressText.trim().ifBlank { "Bangladesh" },
                    licensedEpcContractor = epcContractor,
                    engineerName = engineerNameText.trim().ifBlank { "Design Engineer" }
                )
                activeJob = ClientJobStore.syncSizingToActiveJob(
                    context = context,
                    systemKwp = input.systemCapacityKwp,
                    transformerKva = input.transformerKva,
                    utilityProvider = meta.utilityProvider,
                    consumerAccount = meta.consumerAccountNumber,
                    substationName = meta.substationName
                )
                NetMeteringApprovalPdfExporter.sharePdf(context, meta)
                statusMsg = "Exported Net-Metering PDF (${meta.utilityProvider}, ${String.format(Locale.US, "%.1f", meta.solarCapacityKwp)} kWp / ${String.format(Locale.US, "%.0f", meta.transformerCapacityKva)} kVA TX)."
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("tender_export_net_metering_pdf_btn")
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Export Net-Metering Application PDF", maxLines = 1)
        }

        // Inputs Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Project Sizing & Commercial Terms", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project / Client Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = capacityText,
                        onValueChange = { capacityText = it },
                        label = { Text("Solar (kWp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_capacity_input")
                    )
                    OutlinedTextField(
                        value = inverterKwText,
                        onValueChange = { inverterKwText = it },
                        label = { Text("Inverter (kW)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_inverter_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = txKvaText,
                        onValueChange = { txKvaText = it },
                        label = { Text("TX (kVA)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_tx_input")
                    )
                    OutlinedTextField(
                        value = panelWattText,
                        onValueChange = { panelWattText = it },
                        label = { Text("Module (W)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_panel_watt_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Include BESS Storage", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Switch(checked = includeBatt, onCheckedChange = { includeBatt = it })
                    if (includeBatt) {
                        OutlinedTextField(
                            value = battKwhText,
                            onValueChange = { battKwhText = it },
                            label = { Text("kWh") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(104.dp)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vatText,
                        onValueChange = { vatText = it },
                        label = { Text("VAT %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = contingencyText,
                        onValueChange = { contingencyText = it },
                        label = { Text("Conting. %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = marginText,
                        onValueChange = { marginText = it },
                        label = { Text("Margin %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = {
                        persistItems(BoqTenderPricingEngine.generate(input).items)
                        statusMsg = "Regenerated ${editableItems.size} default BOQ items from sizing parameters."
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("tender_regenerate_boq_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Regenerate Default Line Items", maxLines = 1)
                }
            }
        }

        // Net-Metering Approval Application Details Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("tender_net_metering_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Utility Net-Metering Approval Fields", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = utilityProviderText,
                        onValueChange = { utilityProviderText = it },
                        label = { Text("Utility (DESCO/BPDB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_utility_input")
                    )
                    OutlinedTextField(
                        value = consumerAccountText,
                        onValueChange = { consumerAccountText = it },
                        label = { Text("Consumer A/C No.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_consumer_acc_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = substationNameText,
                        onValueChange = { substationNameText = it },
                        label = { Text("Serving Substation") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f).testTag("tender_substation_input")
                    )
                    OutlinedTextField(
                        value = consumerCategoryText,
                        onValueChange = { consumerCategoryText = it },
                        label = { Text("Tariff Cat.") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inverterModelText,
                        onValueChange = { inverterModelText = it },
                        label = { Text("Inverter Model") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_inverter_model_input")
                    )
                    OutlinedTextField(
                        value = panelModelText,
                        onValueChange = { panelModelText = it },
                        label = { Text("PV Module Model") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = siteAddressText,
                        onValueChange = { siteAddressText = it },
                        label = { Text("Site Address") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                    OutlinedTextField(
                        value = engineerNameText,
                        onValueChange = { engineerNameText = it },
                        label = { Text("Design Engineer") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Summary KPI Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("tender_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Turnkey Tender Financial Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.warningColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1.2f)) {
                        Text("Grand Total (${currency.code})", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${String.format(Locale.US, "%,.0f", result.grandTotalBdt)} BDT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Unit Cost / Wp", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${String.format(Locale.US, "%.2f", result.costPerWattBdt)} BDT/Wp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.logicHigh, fontFamily = JetBrainsMonoFontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                        Text("Approx. USD", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("\$${String.format(Locale.US, "%.2f", result.costPerWpUsd)} /Wp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
                val shadePct = shadeLossText.toDoubleOrNull()?.coerceIn(0.0, 90.0) ?: 0.0
                val estAnnualYield = input.systemCapacityKwp * 4.7 * 365.0 * 0.80 * (1.0 - shadePct / 100.0)
                Text(
                    "Subtotal ${fmtBdt(result.subtotalBdt)}  •  VAT ${fmtBdt(result.vatBdt)}  •  Conting. ${fmtBdt(result.contingencyBdt)}  •  Margin ${fmtBdt(result.epcMarginBdt)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = cs.onSurfaceVariant
                )
                Text(
                    "Est. Net Annual Yield (${shadeLossText}% shade): ${String.format(Locale.US, "%,.0f", estAnnualYield)} kWh/yr",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = labColors.logicHigh
                )
            }
        }

        // Editable BOQ Line Items Section
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Editable Bill of Quantities (${result.items.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FilledTonalButton(
                        onClick = { openAddItem() },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("tender_add_item_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Item", maxLines = 1)
                    }
                }

                // Inline Expandable Add/Edit Item Card
                if (showItemEditor) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(1.5.dp, cs.primary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().testTag("tender_item_editor_card")
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (editingItemId == null) "Add BOQ Line Item" else "Edit BOQ Line Item",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BOQ_CATEGORIES.forEach { cat ->
                                    FilterChip(
                                        selected = editCat == cat,
                                        onClick = { editCat = cat },
                                        label = { Text(cat, maxLines = 1) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = editDesc,
                                onValueChange = { editDesc = it },
                                label = { Text("Item Description") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("tender_item_desc_input")
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editQty,
                                    onValueChange = { editQty = it },
                                    label = { Text("Qty") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(0.9f).testTag("tender_item_qty_input")
                                )
                                OutlinedTextField(
                                    value = editUnit,
                                    onValueChange = { editUnit = it },
                                    label = { Text("Unit") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f)
                                )
                                OutlinedTextField(
                                    value = editRate,
                                    onValueChange = { editRate = it },
                                    label = { Text("Rate (BDT)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1.3f).testTag("tender_item_rate_input")
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showItemEditor = false }) { Text("Cancel") }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val qty = editQty.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1.0
                                        val rate = editRate.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                        val rec = TenderBoqLineItem(
                                            id = editingItemId ?: "boq_${UUID.randomUUID().toString().take(8)}",
                                            category = editCat,
                                            description = editDesc.trim().ifBlank { "Custom BOQ Item" },
                                            qty = qty,
                                            unit = editUnit.trim().ifBlank { "Lot" },
                                            unitRateBdt = rate,
                                            totalBdt = qty * rate
                                        )
                                        val next = if (editingItemId == null) {
                                            editableItems + rec
                                        } else {
                                            editableItems.map { if (it.id == editingItemId) rec else it }
                                        }
                                        persistItems(next)
                                        showItemEditor = false
                                        statusMsg = if (editingItemId == null) "Added \"${rec.description}\"." else "Updated \"${rec.description}\"."
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("tender_item_save_btn")
                                ) {
                                    Text(if (editingItemId == null) "Save Item" else "Update Item")
                                }
                            }
                        }
                    }
                }

                result.items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().testTag("tender_item_${item.id}")
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    item.description,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${fmtBdt(item.totalBdt)} BDT",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = cs.primary
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${item.category} • ${String.format(Locale.US, "%,.0f", item.qty)} ${item.unit} × ${fmtBdt(item.unitRateBdt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { openEditItem(item) },
                                    modifier = Modifier.testTag("tender_edit_item_${item.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ${item.description}", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        persistItems(editableItems.filterNot { it.id == item.id })
                                        statusMsg = "Removed \"${item.description}\"."
                                    },
                                    modifier = Modifier.testTag("tender_delete_item_${item.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${item.description}", tint = cs.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        statusMsg?.let { msg ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = labColors.logicHigh.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth().testTag("tender_status_banner")
            ) {
                Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.labelMedium, color = labColors.logicHigh)
            }
        }
    }
}

private fun fmtBdt(v: Double): String = String.format(Locale.US, "%,.0f", v)
