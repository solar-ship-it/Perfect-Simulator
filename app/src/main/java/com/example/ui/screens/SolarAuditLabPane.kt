package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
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
import com.example.data.storage.AuditCheckItem
import com.example.data.storage.AuditCheckStatus
import com.example.data.storage.AuditVerdict
import com.example.data.storage.ClientJobStore
import com.example.data.storage.LocalReportHistoryStore
import com.example.data.storage.SavedSiteAuditRecord
import com.example.data.storage.SiteAuditPdfExporter
import com.example.data.storage.StringTestRow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private fun defaultAuditChecklist(): List<AuditCheckItem> = listOf(
    AuditCheckItem("c1", "Structure", "Roof waterproofing & structural load checked", weight = 3, critical = true),
    AuditCheckItem("c2", "Structure", "Module clamps, rails & wind bracing torqued", weight = 2, critical = false),
    AuditCheckItem("c3", "Shading", "Parapet, tank & tree shadow sweep documented", weight = 1, critical = false),
    AuditCheckItem("c4", "DC Side", "MC4 connectors seated & polarized (+ / −)", weight = 3, critical = true),
    AuditCheckItem("c5", "DC Side", "DC gPV string fuses & isolator labeled", weight = 2, critical = false),
    AuditCheckItem("c6", "AC / Grid", "Bi-directional net meter CT & phase sequence verified", weight = 3, critical = true),
    AuditCheckItem("c7", "Protection", "DC & AC SPDs healthy (green flag indicator)", weight = 3, critical = true),
    AuditCheckItem("c8", "Protection", "Earthing pit continuity < 5 Ω (bonded frame & rails)", weight = 3, critical = true),
    AuditCheckItem("c9", "Safety", "Warning labels, SLD & rapid-shutdown decals posted", weight = 2, critical = false)
)

private fun defaultStringRows(): List<StringTestRow> = listOf(
    StringTestRow("s1", "STR-1", vocV = 612.0, vmpV = 508.0, iscA = 13.8, impA = 12.9, insulationMOhm = 180.0, polarityOk = true),
    StringTestRow("s2", "STR-2", vocV = 615.0, vmpV = 510.0, iscA = 13.9, impA = 13.0, insulationMOhm = 175.0, polarityOk = true)
)

@Composable
fun SolarAuditLabPane(
    initialPrefill: Map<String, String> = emptyMap(),
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Site Audit, 1=Commissioning, 2=History
    var recordId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var clientName by rememberSaveable { mutableStateOf("Green Roof Enterprise") }
    var siteAddress by rememberSaveable { mutableStateOf("Gulshan, Dhaka") }
    var roofType by rememberSaveable { mutableStateOf("RCC Concrete") }
    var utilityName by rememberSaveable { mutableStateOf("DESCO") }
    var meterLoadText by rememberSaveable { mutableStateOf("15") }
    var roofAreaText by rememberSaveable { mutableStateOf("110") }
    var tiltText by rememberSaveable { mutableStateOf("20") }
    var azimuthText by rememberSaveable { mutableStateOf("180") }
    var inspectorName by rememberSaveable { mutableStateOf("MD Atikul Islam") }
    var inverterSn by rememberSaveable { mutableStateOf("") }
    var netMeterSn by rememberSaveable { mutableStateOf("") }
    var earthPitText by rememberSaveable { mutableStateOf("1.8") }
    var insulText by rememberSaveable { mutableStateOf("120") }
    var acLnText by rememberSaveable { mutableStateOf("231") }
    var acLeText by rememberSaveable { mutableStateOf("230") }
    var acNeText by rememberSaveable { mutableStateOf("0.8") }
    var rcdTripText by rememberSaveable { mutableStateOf("24") }
    var notesText by rememberSaveable { mutableStateOf("") }

    var checklist by remember { mutableStateOf(defaultAuditChecklist()) }
    var stringRows by remember { mutableStateOf(defaultStringRows()) }
    var history by remember { mutableStateOf(LocalReportHistoryStore.listAudits(context)) }
    var activeJob by remember { mutableStateOf(ClientJobStore.getActiveJob(context)) }
    var contactEmail by rememberSaveable { mutableStateOf(activeJob?.contactEmail ?: "") }
    var plannedStringHint by rememberSaveable { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }

    fun applyJobToAudit(job: com.example.data.storage.ClientJobFolder) {
        clientName = job.clientName
        siteAddress = job.siteLocation
        utilityName = job.utilityProvider
        meterLoadText = audFmt(job.systemKwp, 1).removeSuffix(".0")
        contactEmail = job.contactEmail
        val plan = com.example.domain.reference.SolarEquipmentCatalog.recommendStringAndInverterForArray(
            targetKwp = job.systemKwp,
            panelWatts = job.panelWatts
        )
        plannedStringHint = "Target ${plan.nsPerString}s × ${plan.totalStrings}p (${audFmt(plan.panel.vocV * plan.nsPerString, 0)}V Voc / ${audFmt(plan.panel.iscA, 1)}A Isc)"
        statusMsg = "Loaded ${job.jobCode} (${job.clientName}, ${audFmt(job.systemKwp, 1)} kWp)."
    }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            initialPrefill["clientName"]?.takeIf { it.isNotBlank() }?.let { clientName = it }
            initialPrefill["siteLocation"]?.takeIf { it.isNotBlank() }?.let { siteAddress = it }
            initialPrefill["utility"]?.takeIf { it.isNotBlank() }?.let { utilityName = it }
            (initialPrefill["arrayKw"] ?: initialPrefill["solarKwp"])?.takeIf { it.isNotBlank() }?.let { meterLoadText = it }
            initialPrefill["contactEmail"]?.takeIf { it.isNotBlank() }?.let { contactEmail = it }
            val ns = initialPrefill["ns"]
            val np = initialPrefill["npTotal"] ?: initialPrefill["np"]
            val voc = initialPrefill["modVoc"] ?: initialPrefill["voc"]
            if (ns != null && np != null) {
                plannedStringHint = "Target ${ns}s × ${np}p${voc?.let { " (mod Voc ${it}V)" }.orEmpty()}"
            }
            statusMsg = "Loaded active client job parameters."
        }
    }

    var showAddCheck by remember { mutableStateOf(false) }
    var newChkSection by remember { mutableStateOf("Protection") }
    var newChkTitle by remember { mutableStateOf("") }
    var newChkWeight by remember { mutableIntStateOf(2) }
    var newChkCritical by remember { mutableStateOf(false) }
    var checklistFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, ISSUES, CRITICAL
    var expandedNoteId by remember { mutableStateOf<String?>(null) }

    var showAddString by remember { mutableStateOf(false) }
    var newStrLabel by remember { mutableStateOf("STR-3") }
    var newStrVoc by remember { mutableStateOf("612") }
    var newStrVmp by remember { mutableStateOf("508") }
    var newStrIsc by remember { mutableStateOf("13.8") }
    var newStrImp by remember { mutableStateOf("12.9") }
    var newStrIr by remember { mutableStateOf("160") }
    var newStrPolarityOk by remember { mutableStateOf(true) }

    // Barcode & QR Scanner state
    var showScanner by remember { mutableStateOf(false) }
    var scannerTarget by remember { mutableStateOf("INVERTER") } // INVERTER, NET_METER, STRING
    var scannedInput by remember { mutableStateOf("") }
    var hasCameraPermission by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusMsg = "Camera permission not granted. You can paste or type barcode serial directly."
        }
    }

    fun buildCurrentRecord(): SavedSiteAuditRecord = SavedSiteAuditRecord(
        id = recordId,
        createdAtMs = System.currentTimeMillis(),
        clientName = clientName.trim().ifBlank { "Solar Site" },
        siteAddress = siteAddress.trim(),
        roofType = roofType.trim(),
        utilityName = utilityName.trim(),
        meterLoadKw = meterLoadText.toDoubleOrNull() ?: 0.0,
        roofAreaSqm = roofAreaText.toDoubleOrNull() ?: 0.0,
        tiltDeg = tiltText.toDoubleOrNull() ?: 20.0,
        azimuthDeg = azimuthText.toDoubleOrNull() ?: 180.0,
        inspectorName = inspectorName.trim(),
        inverterSn = inverterSn.trim(),
        netMeterSn = netMeterSn.trim(),
        earthPitOhm = earthPitText.toDoubleOrNull() ?: 0.0,
        insulationMOhm = insulText.toDoubleOrNull() ?: 0.0,
        acLN = acLnText.toDoubleOrNull() ?: 0.0,
        acLE = acLeText.toDoubleOrNull() ?: 0.0,
        acNE = acNeText.toDoubleOrNull() ?: 0.0,
        rcdTripMs = rcdTripText.toDoubleOrNull() ?: 0.0,
        notes = notesText.trim(),
        checklist = checklist,
        strings = stringRows
    )

    fun loadRecord(rec: SavedSiteAuditRecord) {
        recordId = rec.id
        clientName = rec.clientName
        siteAddress = rec.siteAddress
        roofType = rec.roofType
        utilityName = rec.utilityName
        meterLoadText = audFmt(rec.meterLoadKw, 1).removeSuffix(".0")
        roofAreaText = audFmt(rec.roofAreaSqm, 1).removeSuffix(".0")
        tiltText = audFmt(rec.tiltDeg, 0)
        azimuthText = audFmt(rec.azimuthDeg, 0)
        inspectorName = rec.inspectorName
        inverterSn = rec.inverterSn
        netMeterSn = rec.netMeterSn
        earthPitText = audFmt(rec.earthPitOhm, 1)
        insulText = audFmt(rec.insulationMOhm, 0)
        acLnText = audFmt(rec.acLN, 0)
        acLeText = audFmt(rec.acLE, 0)
        acNeText = audFmt(rec.acNE, 1)
        rcdTripText = audFmt(rec.rcdTripMs, 0)
        notesText = rec.notes
        if (rec.checklist.isNotEmpty()) checklist = rec.checklist
        if (rec.strings.isNotEmpty()) stringRows = rec.strings
        activeTab = 0
        statusMsg = "Loaded saved audit for ${rec.clientName}."
    }

    val avgVoc = remember(stringRows) {
        stringRows.map { it.vocV }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
    }
    val liveRecord = remember(
        recordId, clientName, siteAddress, roofType, utilityName, meterLoadText,
        roofAreaText, tiltText, azimuthText, inspectorName, inverterSn, netMeterSn,
        earthPitText, insulText, acLnText, acLeText, acNeText, rcdTripText, notesText,
        checklist, stringRows
    ) { buildCurrentRecord() }
    val scoreSummary = remember(liveRecord) { LocalReportHistoryStore.evaluateAuditScore(liveRecord) }
    val flaggedStrings = scoreSummary.flaggedStringCount
    val passCnt = scoreSummary.passCount
    val failCnt = scoreSummary.failCount

    LaunchedEffect(clientName, scoreSummary.overallScorePct, scoreSummary.verdict, stringRows.size, earthPitText) {
        onReportSnapshot(
            listOf(
                "Audit Verdict" to "${scoreSummary.verdict.label} (${scoreSummary.overallScorePct}%)",
                "Client / Site" to "$clientName — $siteAddress",
                "Checklist Score" to "${scoreSummary.checklistScorePct}% (P:${passCnt} A:${scoreSummary.attnCount} F:${failCnt})",
                "Strings Logged" to "${stringRows.size} (Flagged: $flaggedStrings)",
                "Earth / RCD" to "${earthPitText} Ω • ${rcdTripText} ms"
            ),
            "IEC 62446 Audit Score: 75% Weighted Checklist + 25% Electrical Tests; Critical Fail triggers HOLD"
        )
    }

    Column(
        modifier = modifier.fillMaxSize().testTag("solar_audit_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tab switcher
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                label = { Text("Site Audit", maxLines = 1) },
                modifier = Modifier.weight(1f).testTag("audit_tab_site")
            )
            FilterChip(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                label = { Text("Commissioning", maxLines = 1) },
                modifier = Modifier.weight(1.25f).testTag("audit_tab_comm")
            )
            FilterChip(
                selected = activeTab == 2,
                onClick = {
                    history = LocalReportHistoryStore.listAudits(context)
                    activeTab = 2
                },
                label = { Text("History (${history.size})", maxLines = 1) },
                modifier = Modifier.weight(1.05f).testTag("audit_tab_history")
            )
        }

        // Action Bar
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = {
                    val rec = buildCurrentRecord()
                    val verdictTxt = "${scoreSummary.overallScorePct}/100 (${scoreSummary.verdict.label}) · ${stringRows.size} strings"
                    activeJob = ClientJobStore.syncSizingToActiveJob(
                        context = context,
                        linkedAuditId = rec.id,
                        linkedAuditSummary = verdictTxt
                    )
                    val res = SiteAuditPdfExporter.shareAuditPdf(context, rec)
                    statusMsg = res.fold(
                        onSuccess = { "Audit PDF exported & synced: ${it.name}" },
                        onFailure = { "PDF failed: ${it.message}" }
                    )
                },
                modifier = Modifier.weight(1.1f).minimumInteractiveComponentSize().testTag("audit_export_pdf_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("PDF", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    val summaryTxt = buildString {
                        appendLine("SOLAR SITE AUDIT [${scoreSummary.verdict.label} • ${scoreSummary.overallScorePct}%]")
                        appendLine("Client: $clientName ($siteAddress) • Utility: $utilityName")
                        appendLine("Checklist: ${scoreSummary.checklistScorePct}% (Pass $passCnt, Attn ${scoreSummary.attnCount}, Fail $failCnt, Crit Fails ${scoreSummary.criticalFailCount})")
                        appendLine("Electrical: ${scoreSummary.electricalChecksPassed}/${scoreSummary.electricalChecksTotal} passed | Earth ${earthPitText}Ω | IR ${insulText}MΩ | RCD ${rcdTripText}ms")
                        val failedItems = checklist.filter { it.status == AuditCheckStatus.FAIL || it.status == AuditCheckStatus.ATTENTION }
                        if (failedItems.isNotEmpty()) {
                            appendLine("Open Findings:")
                            failedItems.forEach { itItem ->
                                appendLine("- [${itItem.status.label}] ${itItem.section}: ${itItem.title}${if (itItem.note.isNotBlank()) " (${itItem.note})" else ""}")
                            }
                        }
                    }.trim()
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Site Audit Score Summary", summaryTxt))
                    statusMsg = "Audit score summary (${scoreSummary.overallScorePct}%) copied."
                },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("audit_copy_summary_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    val rec = buildCurrentRecord()
                    history = LocalReportHistoryStore.saveAudit(context, rec)
                    val verdictTxt = "${scoreSummary.overallScorePct}/100 (${scoreSummary.verdict.label}) · ${stringRows.size} strings"
                    activeJob = ClientJobStore.syncSizingToActiveJob(
                        context = context,
                        linkedAuditId = rec.id,
                        linkedAuditSummary = verdictTxt
                    )
                    statusMsg = "Saved audit (${scoreSummary.overallScorePct}% ${scoreSummary.verdict.label}) & synced to job."
                },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("audit_save_history_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", maxLines = 1)
            }
            IconButton(
                onClick = {
                    val subj = "Solar Site Audit [${scoreSummary.verdict.label} • ${scoreSummary.overallScorePct}%] - $clientName"
                    val body = buildString {
                        appendLine("SOLAR SITE AUDIT & COMMISSIONING REPORT")
                        appendLine("Client: $clientName ($siteAddress) | Utility: $utilityName")
                        appendLine("Inspector: $inspectorName | Verdict: ${scoreSummary.verdict.label} (${scoreSummary.overallScorePct}/100)")
                        appendLine("Checklist: ${scoreSummary.checklistScorePct}% (Pass $passCnt, Attn ${scoreSummary.attnCount}, Fail $failCnt)")
                        appendLine("Electrical Tests: ${scoreSummary.electricalChecksPassed}/${scoreSummary.electricalChecksTotal} passed | Earth ${earthPitText} Ω | IR ${insulText} MΩ | RCD ${rcdTripText} ms")
                    }.trim()
                    val recp = contactEmail.trim()
                    runCatching {
                        val mail = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:${Uri.encode(recp)}")
                            putExtra(Intent.EXTRA_SUBJECT, subj)
                            putExtra(Intent.EXTRA_TEXT, body)
                            if (recp.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recp))
                        }
                        val chooser = if (mail.resolveActivity(context.packageManager) != null) {
                            Intent.createChooser(mail, "Email Audit Report")
                        } else {
                            Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, subj)
                                putExtra(Intent.EXTRA_TEXT, body)
                            }, "Share Audit Summary")
                        }
                        context.startActivity(chooser.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                    }.onSuccess { statusMsg = "Prepared email summary for $clientName." }
                        .onFailure { statusMsg = "Email share failed: ${it.message}" }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("audit_email_btn")
            ) {
                Icon(Icons.Default.Email, contentDescription = "Email Audit Summary")
            }
        }
        if (statusMsg.isNotBlank()) {
            Text(statusMsg, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.testTag("audit_status_text"))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                0 -> {
                    activeJob?.let { job ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("audit_active_job_strip")
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                                            "${audFmt(job.systemKwp, 1)} kWp · ${job.utilityProvider}${if (job.linkedAuditSummary.isNotBlank()) " · ${job.linkedAuditSummary}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(
                                        onClick = { applyJobToAudit(job) },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("audit_load_job_btn")
                                    ) { Text("Load", maxLines = 1) }
                                    TextButton(
                                        onClick = {
                                            val rec = buildCurrentRecord()
                                            val verdictTxt = "${scoreSummary.overallScorePct}/100 (${scoreSummary.verdict.label}) · ${stringRows.size} strings"
                                            activeJob = ClientJobStore.syncSizingToActiveJob(
                                                context = context,
                                                utilityProvider = utilityName.trim(),
                                                linkedAuditId = rec.id,
                                                linkedAuditSummary = verdictTxt
                                            )
                                            statusMsg = "Synced audit ($verdictTxt) to ${job.jobCode}."
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("audit_sync_job_btn")
                                    ) { Text("Sync", maxLines = 1) }
                                }
                                if (plannedStringHint.isNotBlank()) {
                                    Text(
                                        plannedStringHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = cs.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Readiness Pass/Fail Score Hero Card
                    val verdictAccent = when (scoreSummary.verdict) {
                        AuditVerdict.PASS -> lab.logicHigh
                        AuditVerdict.CONDITIONAL -> lab.warningColor
                        AuditVerdict.FAIL -> cs.error
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = verdictAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("audit_score_card")
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Site Readiness Score", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    Text(
                                        "${scoreSummary.overallScorePct} / 100",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = verdictAccent,
                                        modifier = Modifier.testTag("audit_score_value")
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = verdictAccent,
                                    modifier = Modifier.testTag("audit_verdict_badge")
                                ) {
                                    Text(
                                        scoreSummary.verdict.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.surface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { (scoreSummary.overallScorePct / 100f).coerceIn(0f, 1f) },
                                color = verdictAccent,
                                trackColor = cs.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(7.dp)
                            )
                            Text(
                                "Checklist ${scoreSummary.checklistScorePct}% (Pass ${scoreSummary.passCount} · Attn ${scoreSummary.attnCount} · Fail ${scoreSummary.failCount} · Crit Fails ${scoreSummary.criticalFailCount}) | Electrical ${scoreSummary.electricalChecksPassed}/${scoreSummary.electricalChecksTotal}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = cs.onSurface
                            )
                            if (scoreSummary.electricalFailures.isNotEmpty()) {
                                Text(
                                    "Hold triggers: ${scoreSummary.electricalFailures.joinToString("; ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    AudCard("Site Survey Details") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name") }, singleLine = true, modifier = Modifier.weight(1f).testTag("audit_client_input"))
                            OutlinedTextField(value = siteAddress, onValueChange = { siteAddress = it }, label = { Text("Site Address") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = roofType, onValueChange = { roofType = it }, label = { Text("Roof Type") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = utilityName, onValueChange = { utilityName = it }, label = { Text("Utility (DPDC/DESCO)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudNum("Load (kW)", meterLoadText, { meterLoadText = it }, Modifier.weight(1f))
                            AudNum("Area (m²)", roofAreaText, { roofAreaText = it }, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudNum("Tilt (°)", tiltText, { tiltText = it }, Modifier.weight(1f))
                            AudNum("Azimuth (°)", azimuthText, { azimuthText = it }, Modifier.weight(1f))
                        }
                        OutlinedTextField(value = inspectorName, onValueChange = { inspectorName = it }, label = { Text("Inspector / Engineer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }

                    AudCard("Weighted Checklist (Score ${scoreSummary.checklistScorePct}%)") {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("ALL" to "All (${checklist.size})", "ISSUES" to "Fail/Attn (${scoreSummary.failCount + scoreSummary.attnCount})", "CRITICAL" to "Critical")
                                .forEach { (key, lbl) ->
                                    FilterChip(
                                        selected = checklistFilter == key,
                                        onClick = { checklistFilter = key },
                                        label = { Text(lbl, maxLines = 1) },
                                        modifier = Modifier.testTag("audit_chk_filter_${key.lowercase()}")
                                    )
                                }
                            AssistChip(
                                onClick = { showAddCheck = !showAddCheck },
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(if (showAddCheck) "Close" else "Add Item", maxLines = 1) },
                                modifier = Modifier.testTag("audit_add_check_btn")
                            )
                            AssistChip(
                                onClick = {
                                    checklist = checklist.map { it.copy(status = AuditCheckStatus.PASS) }
                                    statusMsg = "Marked all checklist items Pass."
                                },
                                label = { Text("All Pass", maxLines = 1) },
                                modifier = Modifier.testTag("audit_mark_all_pass_btn")
                            )
                        }

                        if (showAddCheck) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = cs.surface,
                                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth().testTag("audit_add_check_card")
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Add Custom Audit Check", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = newChkSection,
                                        onValueChange = { newChkSection = it },
                                        label = { Text("Section") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = newChkTitle,
                                        onValueChange = { newChkTitle = it },
                                        label = { Text("Inspection Requirement") },
                                        placeholder = { Text("e.g., Inverter clearance >= 500mm verified") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("audit_new_check_title")
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Weight:", style = MaterialTheme.typography.labelSmall)
                                        listOf(1 to "1× Minor", 2 to "2× Std", 3 to "3× High").forEach { (w, lbl) ->
                                            FilterChip(
                                                selected = newChkWeight == w,
                                                onClick = { newChkWeight = w },
                                                label = { Text(lbl, maxLines = 1) }
                                            )
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Safety Critical (Fail triggers HOLD)", style = MaterialTheme.typography.labelSmall)
                                        Switch(checked = newChkCritical, onCheckedChange = { newChkCritical = it })
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { showAddCheck = false }) { Text("Cancel") }
                                        Spacer(Modifier.width(6.dp))
                                        Button(
                                            onClick = {
                                                if (newChkTitle.isNotBlank()) {
                                                    checklist = checklist + AuditCheckItem(
                                                        id = "c_${UUID.randomUUID().toString().take(6)}",
                                                        section = newChkSection.trim().ifBlank { "Custom" },
                                                        title = newChkTitle.trim(),
                                                        status = AuditCheckStatus.PASS,
                                                        weight = newChkWeight,
                                                        critical = newChkCritical
                                                    )
                                                    newChkTitle = ""
                                                    showAddCheck = false
                                                }
                                            },
                                            modifier = Modifier.testTag("audit_confirm_add_check_btn")
                                        ) { Text("Add Check") }
                                    }
                                }
                            }
                        }

                        val visibleChecklist = checklist.filter { item ->
                            when (checklistFilter) {
                                "ISSUES" -> item.status == AuditCheckStatus.FAIL || item.status == AuditCheckStatus.ATTENTION
                                "CRITICAL" -> item.critical
                                else -> true
                            }
                        }
                        if (visibleChecklist.isEmpty()) {
                            Text(
                                "No items match this filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        visibleChecklist.forEachIndexed { visIdx, item ->
                            val idx = checklist.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${item.section}: ${item.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (item.critical) "CRIT·${item.weight}×" else "Wt ${item.weight}×",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = if (item.critical) cs.error else cs.onSurfaceVariant,
                                        fontWeight = if (item.critical) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AuditCheckStatus.entries.forEach { st ->
                                        FilterChip(
                                            selected = item.status == st,
                                            onClick = {
                                                checklist = checklist.toMutableList().apply { set(idx, item.copy(status = st)) }
                                                if (st == AuditCheckStatus.FAIL || st == AuditCheckStatus.ATTENTION) {
                                                    expandedNoteId = item.id
                                                }
                                            },
                                            label = { Text(st.label, maxLines = 1) },
                                            modifier = Modifier.testTag("audit_chk_${item.id}_${st.name.lowercase()}")
                                        )
                                    }
                                    TextButton(
                                        onClick = { expandedNoteId = if (expandedNoteId == item.id) null else item.id },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(if (item.note.isNotBlank()) "Note*" else "Note", maxLines = 1)
                                    }
                                }
                                if (expandedNoteId == item.id || item.note.isNotBlank()) {
                                    OutlinedTextField(
                                        value = item.note,
                                        onValueChange = { noteVal ->
                                            checklist = checklist.toMutableList().apply { set(idx, item.copy(note = noteVal)) }
                                        },
                                        label = { Text("Defect / Verification Note") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("audit_chk_note_${item.id}")
                                    )
                                }
                                if (visIdx < visibleChecklist.lastIndex) HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }

                    AudCard("Site Remarks & Observations") {
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            placeholder = { Text("e.g., Water tank casts partial shadow 15:30–17:00 on SW corner...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                1 -> {
                    if (flaggedStrings > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = lab.warningColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("audit_string_warning_card")
                        ) {
                            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WarningAmber, contentDescription = "String warning", tint = lab.warningColor)
                                Text(
                                    "$flaggedStrings string(s) flagged: check ΔVoc > 5%, IR < 1 MΩ, or reverse polarity.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("PV String Log (${stringRows.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                            newStrLabel = "STR-${stringRows.size + 1}"
                            showAddString = !showAddString
                        }, modifier = Modifier.testTag("audit_add_string_btn")) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showAddString) "Close" else "Add String")
                        }
                    }

                    if (showAddString) {
                        AudCard("Add PV String Test") {
                            OutlinedTextField(value = newStrLabel, onValueChange = { newStrLabel = it }, label = { Text("String Label") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("audit_new_str_label"))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AudNum("Voc (V)", newStrVoc, { newStrVoc = it }, Modifier.weight(1f).testTag("audit_new_str_voc"))
                                AudNum("Vmp (V)", newStrVmp, { newStrVmp = it }, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AudNum("Isc (A)", newStrIsc, { newStrIsc = it }, Modifier.weight(1f))
                                AudNum("Imp (A)", newStrImp, { newStrImp = it }, Modifier.weight(1f))
                                AudNum("IR (MΩ)", newStrIr, { newStrIr = it }, Modifier.weight(1f))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Polarity OK (+ / −)", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = newStrPolarityOk, onCheckedChange = { newStrPolarityOk = it })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showAddString = false }) { Text("Cancel") }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        stringRows = stringRows + StringTestRow(
                                            label = newStrLabel.trim().ifBlank { "STR-${stringRows.size + 1}" },
                                            vocV = newStrVoc.toDoubleOrNull() ?: 0.0,
                                            vmpV = newStrVmp.toDoubleOrNull() ?: 0.0,
                                            iscA = newStrIsc.toDoubleOrNull() ?: 0.0,
                                            impA = newStrImp.toDoubleOrNull() ?: 0.0,
                                            insulationMOhm = newStrIr.toDoubleOrNull() ?: 0.0,
                                            polarityOk = newStrPolarityOk
                                        )
                                        showAddString = false
                                    },
                                    modifier = Modifier.testTag("audit_confirm_add_str_btn")
                                ) { Text("Add") }
                            }
                        }
                    }

                    stringRows.forEachIndexed { idx, s ->
                        val spread = if (avgVoc > 1.0) abs(s.vocV - avgVoc) / avgVoc * 100.0 else 0.0
                        val flag = !s.polarityOk || s.insulationMOhm < 1.0 || spread > 5.0
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (flag) lab.warningColor else cs.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("audit_str_row_${s.id}")
                        ) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${s.label}  •  ${if (!s.polarityOk) "POLARITY FAIL" else if (s.insulationMOhm < 1.0) "LOW IR" else if (spread > 5.0) "ΔVoc ${audFmt(spread, 1)}%" else "PASS"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (flag) lab.warningColor else lab.logicHigh
                                    )
                                    Text(
                                        "Voc ${audFmt(s.vocV, 1)}V | Vmp ${audFmt(s.vmpV, 1)}V | Isc ${audFmt(s.iscA, 1)}A | IR ${audFmt(s.insulationMOhm, 0)}MΩ",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { stringRows = stringRows.filterIndexed { i, _ -> i != idx } },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete string", tint = cs.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    AudCard("Earthing, AC & RCD Tests") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudNum("Earth (Ω)", earthPitText, { earthPitText = it }, Modifier.weight(1f))
                            AudNum("AC IR (MΩ)", insulText, { insulText = it }, Modifier.weight(1f))
                            AudNum("RCD (ms)", rcdTripText, { rcdTripText = it }, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudNum("L-N (V)", acLnText, { acLnText = it }, Modifier.weight(1f))
                            AudNum("L-E (V)", acLeText, { acLeText = it }, Modifier.weight(1f))
                            AudNum("N-E (V)", acNeText, { acNeText = it }, Modifier.weight(1f))
                        }
                    }

                    AudCard("Equipment Serial Numbers") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = inverterSn,
                                onValueChange = { inverterSn = it },
                                label = { Text("Inverter S/N") },
                                placeholder = { Text("e.g. S5-GC50K-202611029") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("audit_inverter_sn_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    scannerTarget = "INVERTER"
                                    scannedInput = inverterSn
                                    showScanner = true
                                    cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("audit_scan_inverter_btn")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Scan", maxLines = 1)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = netMeterSn,
                                onValueChange = { netMeterSn = it },
                                label = { Text("Net Meter S/N") },
                                placeholder = { Text("e.g. DESCO-3P-AMR-2026-00481") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("audit_net_meter_sn_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    scannerTarget = "NET_METER"
                                    scannedInput = netMeterSn
                                    showScanner = true
                                    cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("audit_scan_meter_btn")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Scan", maxLines = 1)
                            }
                        }
                    }

                    if (showScanner) {
                        AudCard("Barcode & QR Equipment Scanner (${if (scannerTarget == "INVERTER") "Inverter" else if (scannerTarget == "NET_METER") "Net Meter" else "PV String"})") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = cs.surfaceVariant,
                                border = BorderStroke(1.dp, cs.outlineVariant),
                                modifier = Modifier.fillMaxWidth().height(90.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Viewfinder", tint = cs.primary, modifier = Modifier.size(28.dp))
                                        Text(
                                            if (hasCameraPermission) "Optical Scanner Active • Align Barcode / QR Code" else "Optical Viewfinder Ready • Enter or Pick Barcode",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = scannedInput,
                                onValueChange = { scannedInput = it },
                                label = { Text("Scanned Barcode / Serial String") },
                                placeholder = { Text("Paste barcode gun data or type serial...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("audit_scanned_barcode_input")
                            )

                            // Quick sample barcode selectors
                            Text("Sample SREDA Equipment Barcodes:", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "Solis 50K" to "S5-GC50K-202611029481",
                                    "Growatt MAX" to "MAX-100KTL3-X-8273948",
                                    "Huawei 100K" to "SUN2000-100KTL-M2-504921",
                                    "DESCO Net-Meter" to "DESCO-3P-AMR-2026-00481",
                                    "LONGi 580W" to "LR5-72HBD-580M-24109823",
                                    "Jinko 580W" to "JKM580N-72HL4-V-8947219"
                                ).forEach { (label, code) ->
                                    FilterChip(
                                        selected = scannedInput == code,
                                        onClick = { scannedInput = code },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("audit_sample_barcode_${label.replace(' ', '_')}")
                                    )
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showScanner = false }) { Text("Cancel") }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val clean = scannedInput.trim()
                                        when (scannerTarget) {
                                            "INVERTER" -> inverterSn = clean
                                            "NET_METER" -> netMeterSn = clean
                                            "STRING" -> newStrLabel = clean.take(12)
                                        }
                                        statusMsg = "Captured serial for $scannerTarget: $clean"
                                        showScanner = false
                                    },
                                    modifier = Modifier.testTag("audit_apply_scanned_serial_btn")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Apply Serial")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (history.isEmpty()) {
                        AudCard("No Saved Site Audits") {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.History, contentDescription = null, tint = cs.onSurfaceVariant)
                                Text(
                                    "Tap Save above to store site surveys and commissioning test logs locally on this device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        val fmtDate = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
                        history.forEach { rec ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.surfaceContainerLow,
                                border = BorderStroke(1.dp, cs.outlineVariant),
                                modifier = Modifier.fillMaxWidth().testTag("audit_history_row_${rec.id}")
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(rec.clientName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${rec.siteAddress.ifBlank { "Bangladesh" }} • ${rec.utilityName} • ${fmtDate.format(Date(rec.createdAtMs))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                    Text(
                                        "Strings: ${rec.strings.size}  •  Earth: ${audFmt(rec.earthPitOhm, 1)} Ω  •  Pass: ${rec.checklist.count { it.status == AuditCheckStatus.PASS }}/${rec.checklist.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(onClick = { loadRecord(rec) }, modifier = Modifier.weight(1f)) {
                                            Text("Load", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val res = SiteAuditPdfExporter.shareAuditPdf(context, rec)
                                                statusMsg = res.fold(
                                                    onSuccess = { "Re-exported ${it.name}" },
                                                    onFailure = { "Export failed: ${it.message}" }
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("PDF", maxLines = 1)
                                        }
                                        IconButton(
                                            onClick = { history = LocalReportHistoryStore.deleteAudit(context, rec.id) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete audit", tint = cs.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudCard(title: String, content: @Composable ColumnScope.() -> Unit) {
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
private fun AudNum(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

private fun audFmt(v: Double, digits: Int): String = String.format(Locale.US, "%.${digits}f", v)
