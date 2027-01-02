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
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WarningAmber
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
import com.example.data.storage.ClientJobStore
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.NetMeteringApplicationMeta
import com.example.data.storage.NetMeteringApprovalPdfExporter
import com.example.data.storage.SingleLineDiagramPdfExporter
import com.example.data.storage.SldProjectMeta
import com.example.domain.calculators.SubstationProtectionEngine
import com.example.domain.calculators.SubstationProtectionInput
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

private const val SUB_LAB_KEY = "substation_protection_lab"

@Composable
fun SubstationProtectionLabPane(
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

    var activeJob by remember { mutableStateOf(ClientJobStore.getActiveJob(context)) }
    var jobCode by rememberSaveable { mutableStateOf(activeJob?.jobCode ?: "SLD-UTL-001") }
    var clientName by rememberSaveable { mutableStateOf(activeJob?.clientName ?: "Industrial Plant") }
    var siteAddress by rememberSaveable { mutableStateOf(activeJob?.siteLocation ?: "Dhaka, Bangladesh") }
    var utilityName by rememberSaveable { mutableStateOf(activeJob?.utilityProvider ?: "DESCO / BPDB") }
    var substationName by rememberSaveable { mutableStateOf(activeJob?.substationName?.takeIf { it.isNotBlank() } ?: "Tongi 132/33/11kV Grid Substation") }
    var consumerAccount by rememberSaveable { mutableStateOf(activeJob?.consumerAccount?.takeIf { it.isNotBlank() } ?: "DESCO-CUST-889124") }
    var inverterLabel by rememberSaveable { mutableStateOf(activeJob?.inverterModel ?: "3φ Grid-Tied String Inverter") }
    var panelModel by rememberSaveable { mutableStateOf(activeJob?.panelModel ?: "N-Type TOPCon 585W") }
    var kvaText by rememberSaveable { mutableStateOf("1000") }
    var htKvText by rememberSaveable { mutableStateOf("11") }
    var ltVText by rememberSaveable { mutableStateOf("415") }
    var zText by rememberSaveable { mutableStateOf("5.0") }
    var solarKwpText by rememberSaveable { mutableStateOf("500") }
    var exportPermitted by rememberSaveable { mutableStateOf(true) }
    var revLimitText by rememberSaveable { mutableStateOf("5") }
    var clearTimeText by rememberSaveable { mutableStateOf("0.5") }
    var statusText by remember { mutableStateOf("") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            initialPrefill["kva"]?.takeIf { it.isNotBlank() }?.let { kvaText = it }
            (initialPrefill["solarKwp"] ?: initialPrefill["arrayKw"])?.takeIf { it.isNotBlank() }?.let { solarKwpText = it }
            initialPrefill["htKv"]?.takeIf { it.isNotBlank() }?.let { htKvText = it }
            initialPrefill["jobCode"]?.takeIf { it.isNotBlank() }?.let { jobCode = it }
            initialPrefill["clientName"]?.takeIf { it.isNotBlank() }?.let { clientName = it }
            initialPrefill["siteLocation"]?.takeIf { it.isNotBlank() }?.let { siteAddress = it }
            initialPrefill["utility"]?.takeIf { it.isNotBlank() }?.let { utilityName = it }
            initialPrefill["substationName"]?.takeIf { it.isNotBlank() }?.let { substationName = it }
            initialPrefill["consumerAccount"]?.takeIf { it.isNotBlank() }?.let { consumerAccount = it }
            initialPrefill["invModel"]?.takeIf { it.isNotBlank() }?.let { inverterLabel = it }
            initialPrefill["panelModel"]?.takeIf { it.isNotBlank() }?.let { panelModel = it }
            statusText = "Loaded ${clientName} (${solarKwpText} kWp / ${kvaText} kVA TX)."
        }
    }

    val result = remember(
        kvaText, htKvText, ltVText, zText, solarKwpText,
        exportPermitted, revLimitText, clearTimeText
    ) {
        SubstationProtectionEngine.calculate(
            SubstationProtectionInput(
                transformerKva = kvaText.toDoubleOrNull() ?: 1000.0,
                primaryKv = htKvText.toDoubleOrNull() ?: 11.0,
                secondaryV = ltVText.toDoubleOrNull() ?: 415.0,
                percentZ = zText.toDoubleOrNull() ?: 5.0,
                solarKwp = solarKwpText.toDoubleOrNull() ?: 500.0,
                isExportPermitted = exportPermitted,
                reversePowerLimitPct = revLimitText.toDoubleOrNull() ?: 5.0,
                faultClearanceTimeSec = clearTimeText.toDoubleOrNull() ?: 0.5
            )
        )
    }

    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == SUB_LAB_KEY } }

    LaunchedEffect(result) {
        onReportSnapshot(
            listOf(
                "Transformer" to "${kvaText} kVA (${htKvText}kV / ${ltVText}V, ${zText}%Z)",
                "HT Protection" to "FLA ${subFmt(result.flaHtA, 1)}A • CT ${result.htCtRatio} • VCB ${result.vcbBreakingKa}kA",
                "LT Incomer ACB" to "${result.ltAcbRatingA} A (${result.ltAcbIcuKa}kA Icu)",
                "Prospective Fault" to "${subFmt(result.iscLtKa, 1)} kA LT • ${subFmt(result.faultMva, 1)} MVA",
                "Solar Net-Metering" to "${solarKwpText} kWp (${subFmt(result.solarToTransformerRatioPct, 1)}% of TX)",
                "50/51 Relay" to "OC ${subFmt(result.overcurrentPickupA, 1)}A • EF ${subFmt(result.earthFaultPickupA, 1)}A"
            ),
            "FLA = kVA/(√3·V) | Isc = FLA/(%Z/100) | S = (Isc·√t)/k"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
            .testTag("substation_protection_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Client Job Sync Strip
        activeJob?.let { job ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("sub_active_job_strip")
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
                            "Solar ${subFmt(job.systemKwp, 1)} kWp · TX ${subFmt(if (job.transformerKva > 0) job.transformerKva else ClientJobStore.recommendTransformerKva(job.systemKwp), 0)} kVA · ${job.utilityProvider}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            val recTx = if (job.transformerKva > 0.0) job.transformerKva else ClientJobStore.recommendTransformerKva(job.systemKwp)
                            kvaText = subFmt(recTx, 0)
                            solarKwpText = subFmt(job.systemKwp, 1)
                            jobCode = job.jobCode
                            clientName = job.clientName
                            siteAddress = job.siteLocation
                            utilityName = job.utilityProvider
                            if (job.substationName.isNotBlank()) substationName = job.substationName
                            if (job.consumerAccount.isNotBlank()) consumerAccount = job.consumerAccount
                            inverterLabel = job.inverterModel
                            panelModel = job.panelModel
                            statusText = "Loaded job ${job.jobCode} (${solarKwpText} kWp, ${kvaText} kVA TX)."
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("sub_load_job_btn")
                    ) { Text("Load", maxLines = 1) }
                    TextButton(
                        onClick = {
                            val txVal = kvaText.toDoubleOrNull() ?: 1000.0
                            val summary = "${kvaText}kVA · ACB ${result.ltAcbRatingA}A · VCB ${result.vcbBreakingKa}kA"
                            activeJob = ClientJobStore.syncSizingToActiveJob(
                                context = context,
                                systemKwp = solarKwpText.toDoubleOrNull(),
                                transformerKva = txVal,
                                linkedSubstationSummary = summary,
                                consumerAccount = consumerAccount.trim(),
                                substationName = substationName.trim(),
                                utilityProvider = utilityName.trim()
                            )
                            statusText = "Synced ${kvaText} kVA substation & SLD to ${job.jobCode}."
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("sub_sync_job_btn")
                    ) { Text("Sync TX", maxLines = 1) }
                }
            }
        }

        // Quick options
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = exportPermitted,
                onClick = { exportPermitted = true },
                label = { Text("Net-Metering Export", maxLines = 1) },
                modifier = Modifier.testTag("sub_export_chip")
            )
            FilterChip(
                selected = !exportPermitted,
                onClick = { exportPermitted = false },
                label = { Text("Zero-Export (32R)", maxLines = 1) },
                modifier = Modifier.testTag("sub_zero_chip")
            )
        }

        if (labPresets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                labPresets.forEach { p ->
                    InputChip(
                        selected = false,
                        onClick = {
                            val parts = p.data.split("|")
                            if (parts.size >= 4) {
                                kvaText = parts[1]; htKvText = parts[2]; solarKwpText = parts[3]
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

        // Summary Hero Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("sub_summary_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Substation & Protection Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${subFmt(result.solarToTransformerRatioPct, 1)}% Solar/TX",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (result.solarToTransformerRatioPct > 70.0) lab.warningColor else cs.primary
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubMetric("HT FLA (11kV)", "${subFmt(result.flaHtA, 1)} A", "CT ${result.htCtRatio}", Modifier.weight(1f))
                    SubMetric("LT FLA (415V)", "${subFmt(result.flaLtA, 0)} A", "ACB ${result.ltAcbRatingA} A", Modifier.weight(1f))
                    SubMetric("Fault Level", "${subFmt(result.iscLtKa, 1)} kA", "${subFmt(result.faultMva, 0)} MVA", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubMetric("51 Overcurrent", "${subFmt(result.overcurrentPickupA, 1)} A", "TMS 0.15", Modifier.weight(1f))
                    SubMetric("51N Earth Fault", "${subFmt(result.earthFaultPickupA, 1)} A", "15% In", Modifier.weight(1f))
                    SubMetric("Cu Earth Strip", "${subFmt(result.minEarthCuMm2, 0)} mm²", "t=${clearTimeText}s", Modifier.weight(1f))
                }
            }
        }

        // Compliance Warnings
        if (result.warnings.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = lab.warningColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("sub_warnings_card")
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.WarningAmber, contentDescription = "Warning", tint = lab.warningColor, modifier = Modifier.size(16.dp))
                        Text("Substation Compliance Checks", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = lab.warningColor)
                    }
                    result.warnings.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                    }
                }
            }
        }

        // Action Buttons: Export SLD PDF, Copy, Save
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val txVal = kvaText.toDoubleOrNull() ?: 1000.0
                    val kwpVal = solarKwpText.toDoubleOrNull() ?: 500.0
                    val cleanDrawNo = "SLD-${jobCode.take(12).ifBlank { "UTL-${kvaText}" }}"
                    val meta = SldProjectMeta(
                        projectName = "${kvaText}kVA Substation & ${solarKwpText}kWp Solar",
                        clientName = clientName.ifBlank { "Industrial Plant" },
                        siteAddress = siteAddress.ifBlank { "Dhaka, Bangladesh" },
                        utilityName = utilityName.ifBlank { "DESCO / BPDB" },
                        transformerKva = txVal,
                        solarKwp = kwpVal,
                        primaryKv = htKvText.toDoubleOrNull() ?: 11.0,
                        secondaryV = ltVText.toDoubleOrNull() ?: 415.0,
                        percentZ = zText.toDoubleOrNull() ?: 5.0,
                        acbRatingA = result.ltAcbRatingA,
                        vcbRatingA = 630,
                        inverterLabel = inverterLabel,
                        drawingNo = cleanDrawNo
                    )
                    ClientJobStore.syncSizingToActiveJob(
                        context = context,
                        systemKwp = kwpVal,
                        transformerKva = txVal,
                        linkedSubstationSummary = "${kvaText}kVA · ACB ${result.ltAcbRatingA}A · VCB ${result.vcbBreakingKa}kA",
                        substationName = substationName.trim(),
                        consumerAccount = consumerAccount.trim()
                    )?.let { activeJob = it }
                    val res = SingleLineDiagramPdfExporter.shareSldPdf(context, meta, protection = result)
                    statusText = res.fold(
                        onSuccess = { "2-page SLD & Schedule PDF exported: ${it.name}" },
                        onFailure = { "SLD export failed: ${it.message}" }
                    )
                },
                modifier = Modifier.weight(1.4f).testTag("sub_export_sld_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export CAD SLD", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    val sb = StringBuilder("11kV/400V Substation & Protection Sizing (${kvaText}kVA)\n")
                    sb.appendLine("HT FLA: ${subFmt(result.flaHtA, 1)} A | CT: ${result.htCtRatio} | VCB: ${result.vcbBreakingKa} kA")
                    sb.appendLine("LT FLA: ${subFmt(result.flaLtA, 0)} A | ACB: ${result.ltAcbRatingA} A (${result.ltAcbIcuKa} kA Icu)")
                    sb.appendLine("Prospective Fault: ${subFmt(result.iscLtKa, 1)} kA (${subFmt(result.faultMva, 0)} MVA)")
                    sb.appendLine("Solar Net-Metering: ${solarKwpText} kWp (${subFmt(result.solarToTransformerRatioPct, 1)}% of TX)")
                    sb.appendLine("Relays: 51 OC=${subFmt(result.overcurrentPickupA, 1)}A, 51N EF=${subFmt(result.earthFaultPickupA, 1)}A")
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                        ?.setPrimaryClip(ClipData.newPlainText("Substation Summary", sb.toString()))
                    statusText = "Substation summary copied to clipboard."
                },
                modifier = Modifier.weight(1f).testTag("sub_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", maxLines = 1)
            }
            IconButton(onClick = { showSave = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("sub_save_preset_btn")) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save substation preset")
            }
        }
        FilledTonalButton(
            onClick = {
                val txVal = kvaText.toDoubleOrNull() ?: 1000.0
                val kwpVal = solarKwpText.toDoubleOrNull() ?: 500.0
                val branding = CompanyBrandingStore.load(context)
                val catPlan = SolarEquipmentCatalog.recommendStringAndInverterForArray(kwpVal)
                val resolvedInv = inverterLabel.takeIf { it.isNotBlank() && it != "Grid-Tied String Inverter" }
                    ?: "${catPlan.inverterDisplayName} (VCB ${result.vcbBreakingKa}kA / ACB ${result.ltAcbRatingA}A)"
                val resolvedPanel = panelModel.takeIf { it.isNotBlank() } ?: "${catPlan.panel.brand} ${catPlan.panel.model}"
                val meta = NetMeteringApplicationMeta(
                    applicantName = clientName.ifBlank { "Industrial Plant" },
                    consumerAccountNumber = consumerAccount.trim().ifBlank { "PENDING-A/C" },
                    utilityProvider = utilityName.trim().ifBlank { "DESCO / BPDB" },
                    substationName = substationName.trim().ifBlank { "${kvaText}kVA Substation" },
                    transformerCapacityKva = txVal,
                    solarCapacityKwp = kwpVal,
                    inverterBrandModel = resolvedInv,
                    panelBrandModel = resolvedPanel,
                    siteAddress = siteAddress.trim().ifBlank { "Dhaka, Bangladesh" },
                    licensedEpcContractor = branding.companyName.trim().ifBlank { "Licensed Solar EPC Contractor (SREDA Class-A)" }
                )
                ClientJobStore.syncSizingToActiveJob(
                    context = context,
                    systemKwp = kwpVal,
                    transformerKva = txVal,
                    linkedSubstationSummary = "${kvaText}kVA · ACB ${result.ltAcbRatingA}A · VCB ${result.vcbBreakingKa}kA",
                    substationName = meta.substationName,
                    consumerAccount = meta.consumerAccountNumber,
                    utilityProvider = meta.utilityProvider
                )?.let { activeJob = it }
                NetMeteringApprovalPdfExporter.sharePdf(context, meta)
                statusText = "Net-Metering Application PDF exported from Substation (${subFmt(kwpVal, 0)} kWp / ${subFmt(txVal, 0)} kVA)."
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sub_export_net_metering_btn")
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Export Net-Metering Approval PDF (Auto-Filled)", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (statusText.isNotBlank()) {
            Text(statusText, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.testTag("sub_status_text"))
        }

        // Transformer & Grid Inputs
        SubCard("Transformer & Grid Parameters") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubNum("Rating (kVA)", kvaText, { kvaText = it }, Modifier.weight(1f).testTag("sub_kva_input"))
                SubNum("% Impedance (%Z)", zText, { zText = it }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubNum("Primary (kV)", htKvText, { htKvText = it }, Modifier.weight(1f))
                SubNum("Secondary (V)", ltVText, { ltVText = it }, Modifier.weight(1f))
                SubNum("Fault Time (s)", clearTimeText, { clearTimeText = it }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = substationName,
                    onValueChange = { substationName = it },
                    label = { Text("Grid Substation") },
                    singleLine = true,
                    modifier = Modifier.weight(1.25f).testTag("sub_name_input")
                )
                OutlinedTextField(
                    value = consumerAccount,
                    onValueChange = { consumerAccount = it },
                    label = { Text("Meter A/C No.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("sub_consumer_ac_input")
                )
            }
        }

        // Solar Net-Metering Inputs
        SubCard("Solar PV Net-Metering Interconnection") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubNum("Solar (kWp)", solarKwpText, { solarKwpText = it }, Modifier.weight(1.2f).testTag("sub_solar_input"))
                if (!exportPermitted) {
                    SubNum("Rev Limit (%)", revLimitText, { revLimitText = it }, Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onHandoffToLab(
                            "solar_boq_lab",
                            mapOf(
                                "arrayKw" to solarKwpText,
                                "clientName" to clientName,
                                "siteLocation" to siteAddress
                            )
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("sub_handoff_boq_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Proposal BOQ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        val kwp = solarKwpText.toDoubleOrNull() ?: 500.0
                        val acKw = (kwp / 1.1).coerceAtLeast(1.0)
                        onHandoffToLab(
                            "motor_vfd_cable_lab",
                            mapOf(
                                "tab" to "CABLE",
                                "invKw" to subFmt(acKw, 1),
                                "voltageV" to ltVText,
                                "isThreePhase" to "true",
                                "source" to "Substation PV Incomer"
                            )
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("sub_handoff_ac_cable_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AC Feeder & MCCB", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onHandoffToLab("dc_combiner_spd_lab", mapOf("arrayKw" to solarKwpText, "source" to "Substation $jobCode"))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("DC Combiner", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        val kvaVal = kvaText.toDoubleOrNull() ?: 1000.0
                        onHandoffToLab(
                            "bess_dispatch_lab",
                            mapOf(
                                "solarKwp" to solarKwpText,
                                "peakLoadKw" to subFmt(kvaVal * 0.72, 0),
                                "clientName" to clientName,
                                "jobCode" to jobCode,
                                "source" to "Substation $jobCode"
                            )
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("sub_handoff_bess_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("BESS Shaving", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedButton(
                onClick = {
                    onHandoffToLab(
                        "solar_boq_tender_lab",
                        mapOf(
                            "arrayKw" to solarKwpText,
                            "solarKwp" to solarKwpText,
                            "kva" to kvaText,
                            "transformerKva" to kvaText,
                            "utility" to utilityName,
                            "clientName" to clientName,
                            "siteLocation" to siteAddress,
                            "substationName" to substationName,
                            "consumerAccount" to consumerAccount,
                            "invModel" to inverterLabel,
                            "panelModel" to panelModel,
                            "source" to "Substation $jobCode"
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sub_handoff_net_metering_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Tender & Net-Metering Approval", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Protection Relay Sizing Details
        SubCard("Protection Relay & Conductor Settings") {
            SubKvRow("HT Protection CT Ratio", "${result.htCtRatio} (Class 5P10 / 5P20)")
            SubKvRow("HT Metering CT Ratio", "${result.htMeteringCtRatio} (Class 0.2S)")
            SubKvRow("11kV VCB Breaking", "${result.vcbBreakingKa} kA (IEC 62271)")
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
            SubKvRow("ANSI 51 Overcurrent Pickup", "${subFmt(result.overcurrentPickupA, 1)} A (TMS 0.15)")
            SubKvRow("ANSI 50N/51N Earth Fault", "${subFmt(result.earthFaultPickupA, 1)} A")
            SubKvRow("ANSI 50 Instantaneous Trip", "${subFmt(result.instantaneousTripA, 0)} A")
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
            SubKvRow("Main LT Incomer ACB", "${result.ltAcbRatingA} A 4P (${result.ltAcbIcuKa}kA Icu)")
            SubKvRow("Min Copper Earthing Strip", "${subFmt(result.minEarthCuMm2, 0)} mm² (${subFmt(result.minEarthAlMm2, 0)} mm² Al)")
        }
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save Substation Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSave = false },
            onConfirm = {
                val lbl = saveName.trim().ifBlank { "${kvaText}kVA ${htKvText}kV Substation" }
                onSavePreset(
                    SUB_LAB_KEY,
                    lbl,
                    "ACB ${result.ltAcbRatingA}A · Solar ${solarKwpText}kWp (${subFmt(result.solarToTransformerRatioPct, 0)}%)",
                    "SUB|$kvaText|$htKvText|$solarKwpText"
                )
                saveName = ""; showSave = false
            }
        )
    }
}

@Composable
private fun SubCard(title: String, content: @Composable ColumnScope.() -> Unit) {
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
private fun SubMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SubNum(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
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
private fun SubKvRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
    }
}

private fun subFmt(v: Double, digits: Int): String = String.format(Locale.US, "%.${digits}f", v)
