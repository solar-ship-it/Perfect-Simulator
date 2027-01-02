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
import androidx.compose.material.icons.filled.*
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
import com.example.data.storage.ClientJobFolder
import com.example.data.storage.ClientJobStatus
import com.example.data.storage.ClientJobStore
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class LinkedToolShortcut(
    val id: String,
    val label: String
)

private val LINKED_JOB_TOOLS = listOf(
    LinkedToolShortcut("rcc_solar_layout_lab", "RCC Layout"),
    LinkedToolShortcut("mppt_lab", "MPPT & Strings"),
    LinkedToolShortcut("dc_combiner_spd_lab", "DC Combiner & SPD"),
    LinkedToolShortcut("motor_vfd_cable_lab", "AC Breaker & Cable"),
    LinkedToolShortcut("substation_protection_lab", "Substation & SLD"),
    LinkedToolShortcut("bess_dispatch_lab", "BESS Peak Shaving"),
    LinkedToolShortcut("solar_roi_lab", "Solar ROI"),
    LinkedToolShortcut("solar_boq_lab", "Proposal BOQ"),
    LinkedToolShortcut("solar_boq_tender_lab", "Tender & Net-Meter"),
    LinkedToolShortcut("solar_audit_lab", "Site Audit"),
    LinkedToolShortcut("solar_pump_lab", "Solar Pump"),
    LinkedToolShortcut("cloud_sync_markup_lab", "Review & Sign-Off")
)

@Composable
fun ClientJobsHubPane(
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    onActiveJobChanged: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lab = LocalLabColors.current

    var jobs by remember { mutableStateOf(ClientJobStore.loadJobs(context)) }
    var activeJob by remember { mutableStateOf(ClientJobStore.getActiveJob(context)) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var statusFilterName by rememberSaveable { mutableStateOf("ALL") }
    var statusMessage by remember { mutableStateOf("") }

    // Inline editor state (never AlertDialog with TextFields)
    var showEditor by remember { mutableStateOf(false) }
    var editJobId by remember { mutableStateOf<String?>(null) }
    var editCode by remember { mutableStateOf("") }
    var editClient by remember { mutableStateOf("") }
    var editSite by remember { mutableStateOf("") }
    var editContact by remember { mutableStateOf("") }
    var editEmail by remember { mutableStateOf("") }
    var editUtility by remember { mutableStateOf("DESCO") }
    var editKwp by remember { mutableStateOf("50.0") }
    var editShade by remember { mutableStateOf("3.5") }
    var editPanelW by remember { mutableStateOf("585") }
    var editPanelModel by remember { mutableStateOf("N-Type TOPCon Bifacial 585W") }
    var editInvModel by remember { mutableStateOf("Grid-Tied String Inverter") }
    var editTxKva by remember { mutableStateOf("500") }
    var editConsumerAcc by remember { mutableStateOf("") }
    var editSubName by remember { mutableStateOf("") }
    var editStatus by remember { mutableStateOf(ClientJobStatus.DESIGN) }
    var editNotes by remember { mutableStateOf("") }

    fun refreshJobs(msg: String = "") {
        jobs = ClientJobStore.loadJobs(context)
        activeJob = ClientJobStore.getActiveJob(context)
        if (msg.isNotBlank()) statusMessage = msg
        onActiveJobChanged()
    }

    fun openNewEditor() {
        editJobId = null
        editCode = "JOB-2026-${(jobs.size + 21).toString().padStart(3, '0')}"
        editClient = ""
        editSite = "Dhaka, Bangladesh"
        editContact = ""
        editEmail = ""
        editUtility = "DESCO"
        editKwp = "50.0"
        editShade = "3.0"
        editPanelW = "585"
        editPanelModel = "N-Type TOPCon Bifacial 585W"
        editInvModel = "Grid-Tied String Inverter"
        editTxKva = "100"
        editConsumerAcc = ""
        editSubName = ""
        editStatus = ClientJobStatus.SURVEY
        editNotes = ""
        showEditor = true
    }

    fun openEditEditor(job: ClientJobFolder) {
        editJobId = job.id
        editCode = job.jobCode
        editClient = job.clientName
        editSite = job.siteLocation
        editContact = job.contactPerson
        editEmail = job.contactEmail
        editUtility = job.utilityProvider
        editKwp = String.format(Locale.US, "%.1f", job.systemKwp)
        editShade = String.format(Locale.US, "%.1f", job.shadeLossPct)
        editPanelW = String.format(Locale.US, "%.0f", job.panelWatts)
        editPanelModel = job.panelModel
        editInvModel = job.inverterModel
        editTxKva = String.format(Locale.US, "%.0f", if (job.transformerKva > 0.0) job.transformerKva else ClientJobStore.recommendTransformerKva(job.systemKwp))
        editConsumerAcc = job.consumerAccount
        editSubName = job.substationName
        editStatus = job.status
        editNotes = job.notes
        showEditor = true
    }

    val filteredJobs = remember(jobs, searchQuery, statusFilterName) {
        val q = searchQuery.trim()
        val stFilter = ClientJobStatus.entries.firstOrNull { it.name == statusFilterName }
        jobs.filter { j ->
            (stFilter == null || j.status == stFilter) &&
                (q.isEmpty() ||
                    j.clientName.contains(q, true) ||
                    j.jobCode.contains(q, true) ||
                    j.siteLocation.contains(q, true) ||
                    j.utilityProvider.contains(q, true))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
            .testTag("client_jobs_hub_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Job Folder Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.primaryContainer.copy(alpha = 0.38f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("active_client_job_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.FolderShared, contentDescription = null, tint = cs.primary, modifier = Modifier.size(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            activeJob?.let { "ACTIVE JOB • ${it.jobCode}" } ?: "CLIENT JOB FOLDERS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        Text(
                            activeJob?.clientName ?: "Create a client job folder to link all tools",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        activeJob?.let { job ->
                            Text(
                                "${job.siteLocation} · ${job.utilityProvider} · ${job.status.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { if (showEditor) showEditor = false else openNewEditor() },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("job_create_btn")
                    ) {
                        Icon(if (showEditor) Icons.Default.Close else Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showEditor) "Close" else "New Job", maxLines = 1)
                    }
                }

                activeJob?.let { job ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JobMetricPill("Capacity", "${String.format(Locale.US, "%.1f", job.systemKwp)} kWp", Modifier.weight(1f).fillMaxHeight())
                        val txVal = if (job.transformerKva > 0.0) job.transformerKva else ClientJobStore.recommendTransformerKva(job.systemKwp)
                        JobMetricPill("TX / Shade", "${String.format(Locale.US, "%.0f", txVal)}kVA · ${String.format(Locale.US, "%.0f", job.shadeLossPct)}%", Modifier.weight(1.15f).fillMaxHeight())
                        JobMetricPill("Module", "${String.format(Locale.US, "%.0f", job.panelWatts)} Wp", Modifier.weight(0.9f).fillMaxHeight())
                    }
                    if (job.linkedSubstationSummary.isNotBlank()) {
                        Text(
                            "Substation: ${job.linkedSubstationSummary}${if (job.consumerAccount.isNotBlank()) " · A/C ${job.consumerAccount}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (job.consumerAccount.isNotBlank() || job.substationName.isNotBlank()) {
                        Text(
                            "Net-Meter A/C: ${job.consumerAccount.ifBlank { "Pending" }} · ${job.substationName.ifBlank { job.utilityProvider }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (job.linkedAuditSummary.isNotBlank()) {
                        Text(
                            "Site Audit: ${job.linkedAuditSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = lab.logicHigh,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("job_linked_audit_summary")
                        )
                    }

                    // One-Tap Copy & Email Client Actions
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val text = ClientJobStore.formatJobSummary(job)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Client Job Dossier", text))
                                statusMessage = "Copied ${job.jobCode} summary to clipboard."
                            },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("job_copy_summary_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Dossier", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                ClientJobStore.shareJobEmailIntent(context, job)
                                    .onSuccess { statusMessage = "Prepared email dossier for ${job.clientName}." }
                                    .onFailure { statusMessage = "Email share failed: ${it.message}" }
                            },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("job_email_share_btn")
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Email Client", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Text("Open Linked Engineering Tool (Auto-Prefilled)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val prefill = remember(job) { ClientJobStore.buildPrefillMap(job) }
                        LINKED_JOB_TOOLS.forEach { tool ->
                            AssistChip(
                                onClick = { onHandoffToLab(tool.id, prefill) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(tool.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("job_launch_${tool.id}")
                            )
                        }
                    }
                }
            }
        }

        if (statusMessage.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = lab.logicHigh.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, lab.logicHigh.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("job_status_banner")
            ) {
                Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = lab.logicHigh, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }

        // Inline Job Folder Editor
        if (showEditor) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surface,
                border = BorderStroke(1.5.dp, cs.primary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().testTag("job_editor_card")
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (editJobId == null) "Create Client Job Folder" else "Edit Job Folder",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editCode,
                            onValueChange = { editCode = it },
                            label = { Text("Job Code") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f).testTag("job_code_input")
                        )
                        OutlinedTextField(
                            value = editUtility,
                            onValueChange = { editUtility = it },
                            label = { Text("Utility") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    OutlinedTextField(
                        value = editClient,
                        onValueChange = { editClient = it },
                        label = { Text("Client / Company Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("job_client_input")
                    )
                    OutlinedTextField(
                        value = editSite,
                        onValueChange = { editSite = it },
                        label = { Text("Site Location / City") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("job_site_input")
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editContact,
                            onValueChange = { editContact = it },
                            label = { Text("Contact Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editEmail,
                            onValueChange = { editEmail = it },
                            label = { Text("Client Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("job_email_input")
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editKwp,
                            onValueChange = { editKwp = it },
                            label = { Text("Size (kWp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("job_kwp_input")
                        )
                        OutlinedTextField(
                            value = editShade,
                            onValueChange = { editShade = it },
                            label = { Text("Shade (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("job_shade_input")
                        )
                        OutlinedTextField(
                            value = editPanelW,
                            onValueChange = { editPanelW = it },
                            label = { Text("Panel (Wp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = editPanelModel,
                        onValueChange = { editPanelModel = it },
                        label = { Text("PV Module Model") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editInvModel,
                            onValueChange = { editInvModel = it },
                            label = { Text("Inverter Model") },
                            singleLine = true,
                            modifier = Modifier.weight(1.5f)
                        )
                        OutlinedTextField(
                            value = editTxKva,
                            onValueChange = { editTxKva = it },
                            label = { Text("TX (kVA)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f).testTag("job_tx_kva_input")
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editConsumerAcc,
                            onValueChange = { editConsumerAcc = it },
                            label = { Text("Meter A/C No.") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("job_consumer_acc_input")
                        )
                        OutlinedTextField(
                            value = editSubName,
                            onValueChange = { editSubName = it },
                            label = { Text("Grid Substation") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f).testTag("job_substation_name_input")
                        )
                    }
                    Text("Project Stage", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ClientJobStatus.entries.forEach { st ->
                            FilterChip(
                                selected = editStatus == st,
                                onClick = { editStatus = st },
                                label = { Text(st.label, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text("Site / Engineering Notes") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showEditor = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val existing = jobs.firstOrNull { it.id == editJobId }
                                val entry = ClientJobFolder(
                                    id = editJobId ?: "job_${UUID.randomUUID().toString().take(8)}",
                                    jobCode = editCode.trim().ifBlank { "JOB-${jobs.size + 1}" },
                                    clientName = editClient.trim().ifBlank { "New Solar Client" },
                                    siteLocation = editSite.trim().ifBlank { "Dhaka, Bangladesh" },
                                    contactPerson = editContact.trim(),
                                    contactEmail = editEmail.trim(),
                                    utilityProvider = editUtility.trim().ifBlank { "DESCO" },
                                    systemKwp = editKwp.toDoubleOrNull()?.coerceAtLeast(0.5) ?: 50.0,
                                    shadeLossPct = editShade.toDoubleOrNull()?.coerceIn(0.0, 90.0) ?: 2.0,
                                    panelWatts = editPanelW.toDoubleOrNull()?.coerceIn(100.0, 900.0) ?: 585.0,
                                    panelModel = editPanelModel.trim(),
                                    inverterModel = editInvModel.trim(),
                                    status = editStatus,
                                    notes = editNotes.trim(),
                                    linkedRccLayoutName = existing?.linkedRccLayoutName.orEmpty(),
                                    linkedProposalId = existing?.linkedProposalId.orEmpty(),
                                    linkedAuditId = existing?.linkedAuditId.orEmpty(),
                                    transformerKva = editTxKva.toDoubleOrNull()?.coerceAtLeast(0.0) ?: existing?.transformerKva ?: 0.0,
                                    linkedSubstationSummary = existing?.linkedSubstationSummary.orEmpty(),
                                    consumerAccount = editConsumerAcc.trim(),
                                    substationName = editSubName.trim(),
                                    consumerCategory = existing?.consumerCategory ?: "HT-1 Industrial",
                                    linkedAuditSummary = existing?.linkedAuditSummary.orEmpty(),
                                    updatedAtMs = System.currentTimeMillis()
                                )
                                ClientJobStore.upsertJob(context, entry)
                                ClientJobStore.setActiveJob(context, entry.id)
                                showEditor = false
                                refreshJobs("Saved & activated job ${entry.jobCode} (${entry.clientName}).")
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("job_save_btn")
                        ) {
                            Text("Save Job Folder")
                        }
                    }
                }
            }
        }

        // Search & Filter
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search client name, job code, city or utility...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("job_search_input")
        )

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = statusFilterName == "ALL",
                onClick = { statusFilterName = "ALL" },
                label = { Text("All (${jobs.size})", maxLines = 1) },
                modifier = Modifier.testTag("job_filter_all")
            )
            ClientJobStatus.entries.forEach { st ->
                val count = jobs.count { it.status == st }
                FilterChip(
                    selected = statusFilterName == st.name,
                    onClick = { statusFilterName = st.name },
                    label = { Text("${st.label} ($count)", maxLines = 1) },
                    modifier = Modifier.testTag("job_filter_${st.name.lowercase()}")
                )
            }
        }

        if (filteredJobs.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No client job folders match your filter. Tap New Job to create one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
            filteredJobs.forEach { job ->
                val isActive = job.id == activeJob?.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isActive) cs.primaryContainer.copy(alpha = 0.2f) else cs.surface,
                    border = BorderStroke(1.dp, if (isActive) cs.primary else cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("job_card_${job.id}")
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        job.jobCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = cs.surfaceVariant
                                    ) {
                                        Text(
                                            job.status.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    job.clientName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${job.siteLocation} · ${job.utilityProvider} · ${dateFmt.format(Date(job.updatedAtMs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            "${String.format(Locale.US, "%.1f", job.systemKwp)} kWp (${String.format(Locale.US, "%.0f", job.panelWatts)}W) · Shade ${String.format(Locale.US, "%.1f", job.shadeLossPct)}% · ${job.panelModel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (job.notes.isNotBlank()) {
                            Text(
                                job.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isActive) {
                                AssistChip(
                                    onClick = {},
                                    leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = lab.logicHigh) },
                                    label = { Text("Active Folder", maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                FilledTonalButton(
                                    onClick = {
                                        ClientJobStore.setActiveJob(context, job.id)
                                        refreshJobs("Activated ${job.jobCode} (${job.clientName}).")
                                    },
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("job_activate_${job.id}")
                                ) {
                                    Text("Set Active", maxLines = 1)
                                }
                            }
                            IconButton(
                                onClick = { openEditEditor(job) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("job_edit_${job.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${job.clientName}", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    ClientJobStore.deleteJob(context, job.id)
                                    refreshJobs("Deleted ${job.jobCode}.")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("job_delete_${job.id}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${job.clientName}", tint = cs.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JobMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
