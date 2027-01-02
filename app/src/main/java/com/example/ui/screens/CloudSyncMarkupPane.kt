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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.storage.ClientJobStore
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.MarkupDiscipline
import com.example.data.storage.MarkupSeverity
import com.example.data.storage.ProjectMarkupItem
import com.example.data.storage.ProjectReviewSession
import com.example.data.storage.ReviewMarkupPdfExporter
import com.example.data.storage.ReviewSignOffStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.UUID

private enum class MarkupFilterMode(val label: String) {
    ALL("All"),
    OPEN("Open"),
    RESOLVED("Resolved"),
    BLOCKERS("Blockers")
}

@Composable
fun CloudSyncMarkupPane(
    initialPrefill: Map<String, String> = emptyMap(),
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    val initialState = remember { ReviewMarkupPdfExporter.load(context) }
    var session by remember { mutableStateOf(initialState.session) }
    var items by remember { mutableStateOf(initialState.items) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterModeName by rememberSaveable { mutableStateOf(MarkupFilterMode.ALL.name) }
    var statusMessage by remember { mutableStateOf("") }
    var showSessionMeta by remember { mutableStateOf(false) }

    // Inline Add/Edit Markup state (never AlertDialog)
    var showEditor by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editRef by remember { mutableStateOf("SLD-E-01") }
    var editDiscipline by remember { mutableStateOf(MarkupDiscipline.ELECTRICAL) }
    var editSeverity by remember { mutableStateOf(MarkupSeverity.MAJOR) }
    var editAuthor by remember { mutableStateOf(session.reviewerName) }
    var editComment by remember { mutableStateOf("") }
    var editResolution by remember { mutableStateOf("") }

    fun persist(nextSession: ProjectReviewSession = session, nextItems: List<ProjectMarkupItem> = items) {
        val saved = ReviewMarkupPdfExporter.save(context, nextSession, nextItems)
        session = saved.session
        items = saved.items
    }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            val client = initialPrefill["clientName"].orEmpty()
            val code = initialPrefill["jobCode"].orEmpty()
            val email = initialPrefill["contactEmail"].orEmpty()
            val kw = initialPrefill["arrayKw"].orEmpty()
            if (client.isNotBlank() || code.isNotBlank()) {
                val updated = session.copy(
                    projectName = if (client.isNotBlank()) {
                        if (kw.isNotBlank()) "$client ($kw kWp PV)" else client
                    } else session.projectName,
                    jobCode = code.ifBlank { session.jobCode },
                    recipientEmail = email.ifBlank { session.recipientEmail }
                )
                persist(nextSession = updated)
                statusMessage = "Linked active job ${updated.jobCode} (${updated.projectName})."
            }
        }
    }

    val openCount = remember(items) { items.count { !it.resolved } }
    val resolvedCount = remember(items) { items.count { it.resolved } }
    val blockerCount = remember(items) { items.count { !it.resolved && it.severity == MarkupSeverity.BLOCKER } }

    LaunchedEffect(session, items.size, openCount, blockerCount) {
        onReportSnapshot(
            listOf(
                "Project" to "${session.jobCode} · ${session.projectName}",
                "Revision" to session.revision,
                "Sign-Off Status" to session.signOffStatus.label,
                "Markup Balance" to "${items.size} total ($openCount open, $blockerCount blockers)",
                "Lead Reviewer" to session.reviewerName
            ),
            "Engineering Review Sign-Off: ${session.signOffStatus.label} (${session.revision})"
        )
    }

    val filterMode = MarkupFilterMode.entries.firstOrNull { it.name == filterModeName } ?: MarkupFilterMode.ALL
    val filteredItems = remember(items, searchQuery, filterMode) {
        val q = searchQuery.trim()
        items.filter { item ->
            val modeMatch = when (filterMode) {
                MarkupFilterMode.ALL -> true
                MarkupFilterMode.OPEN -> !item.resolved
                MarkupFilterMode.RESOLVED -> item.resolved
                MarkupFilterMode.BLOCKERS -> !item.resolved && item.severity == MarkupSeverity.BLOCKER
            }
            modeMatch && (q.isEmpty() ||
                item.drawingRef.contains(q, true) ||
                item.comment.contains(q, true) ||
                item.author.contains(q, true) ||
                item.discipline.label.contains(q, true))
        }
    }

    fun openAddEditor() {
        editingId = null
        editRef = "RCC-PV-${items.size + 1}"
        editDiscipline = MarkupDiscipline.SOLAR_PV
        editSeverity = MarkupSeverity.MAJOR
        editAuthor = session.reviewerName
        editComment = ""
        editResolution = ""
        showEditor = true
    }

    fun openEditEditor(item: ProjectMarkupItem) {
        editingId = item.id
        editRef = item.drawingRef
        editDiscipline = item.discipline
        editSeverity = item.severity
        editAuthor = item.author
        editComment = item.comment
        editResolution = item.resolutionNote
        showEditor = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("cloud_sync_markup_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Sign-Off Decision Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, tint = cs.primary, modifier = Modifier.size(26.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Project Review & PDF Sign-Off Log",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${session.jobCode} (${session.revision}) · ${session.projectName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val activeJob = ClientJobStore.getActiveJob(context)
                            if (activeJob != null) {
                                val next = session.copy(
                                    projectName = "${activeJob.clientName} (${String.format(java.util.Locale.US, "%.1f", activeJob.systemKwp)} kWp)",
                                    jobCode = activeJob.jobCode,
                                    recipientEmail = activeJob.contactEmail.ifBlank { session.recipientEmail }
                                )
                                persist(nextSession = next)
                                statusMessage = "Synced active job folder ${activeJob.jobCode}."
                            } else {
                                statusMessage = "No active client job folder found."
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("markup_sync_job_btn")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync Job", maxLines = 1)
                    }
                }

                // Live KPI strip
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReviewKpiPill("Total", "${items.size}", cs.primary, Modifier.weight(1f).fillMaxHeight())
                    ReviewKpiPill("Open", "$openCount", labColors.warningColor, Modifier.weight(1f).fillMaxHeight())
                    ReviewKpiPill("Blockers", "$blockerCount", cs.error, Modifier.weight(1f).fillMaxHeight())
                    ReviewKpiPill("Resolved", "$resolvedCount", labColors.logicHigh, Modifier.weight(1f).fillMaxHeight())
                }

                // Sign-off status chips
                Text("Sign-Off Verdict", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReviewSignOffStatus.entries.forEach { st ->
                        FilterChip(
                            selected = session.signOffStatus == st,
                            onClick = {
                                persist(nextSession = session.copy(signOffStatus = st))
                                statusMessage = "Sign-off updated to ${st.label}."
                            },
                            label = { Text(st.label, maxLines = 1) },
                            modifier = Modifier.testTag("markup_signoff_${st.name.lowercase()}")
                        )
                    }
                }

                // Primary Deliverables: Copy Summary, Email Share, Export Sign-Off PDF
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val summary = ReviewMarkupPdfExporter.buildTextSummary(session, items)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Review Sign-Off Summary", summary))
                            statusMessage = "Copied review summary (${items.size} markups) to clipboard."
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("markup_copy_summary_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = {
                            runCatching {
                                val branding = CompanyBrandingStore.load(context)
                                val logo = CompanyBrandingStore.loadLogoBitmap(context, branding)
                                val pdf = ReviewMarkupPdfExporter.exportPdfToFile(context, session, items, branding, logo)
                                ReviewMarkupPdfExporter.shareEmail(context, session, items, pdf).getOrThrow()
                                statusMessage = "Opened email share with Sign-Off PDF (${pdf.name})."
                            }.onFailure { err ->
                                statusMessage = "Email share failed: ${err.message ?: "error"}"
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1.05f).minimumInteractiveComponentSize().testTag("markup_email_share_btn")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Email", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = {
                            runCatching {
                                val branding = CompanyBrandingStore.load(context)
                                val logo = CompanyBrandingStore.loadLogoBitmap(context, branding)
                                val pdf = ReviewMarkupPdfExporter.exportPdfToFile(context, session, items, branding, logo)
                                statusMessage = "Generated Sign-Off PDF: ${pdf.name}"
                                ReviewMarkupPdfExporter.sharePdf(context, pdf, "Project Review Sign-Off - ${session.jobCode}")
                            }.onFailure { err ->
                                statusMessage = "PDF export failed: ${err.message ?: "error"}"
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1.25f).minimumInteractiveComponentSize().testTag("markup_export_pdf_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sign-Off PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (statusMessage.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = labColors.logicHigh.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, labColors.logicHigh.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("markup_status_banner")
            ) {
                Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = labColors.logicHigh, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }

        // Collapsible Review Session Metadata
        Surface(
            onClick = { showSessionMeta = !showSessionMeta },
            shape = RoundedCornerShape(12.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("markup_meta_toggle_btn")
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Badge, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Column(Modifier.weight(1f)) {
                    Text("Sign-Off Metadata & Reviewer Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text("${session.reviewerName} · ${session.revision}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(if (showSessionMeta) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
        }

        if (showSessionMeta) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("markup_meta_card")
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = session.projectName,
                        onValueChange = { persist(nextSession = session.copy(projectName = it)) },
                        label = { Text("Project Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = session.jobCode,
                            onValueChange = { persist(nextSession = session.copy(jobCode = it)) },
                            label = { Text("Job Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = session.revision,
                            onValueChange = { persist(nextSession = session.copy(revision = it)) },
                            label = { Text("Revision") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = session.reviewerName,
                            onValueChange = { persist(nextSession = session.copy(reviewerName = it)) },
                            label = { Text("PE / Lead Reviewer") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = session.recipientEmail,
                            onValueChange = { persist(nextSession = session.copy(recipientEmail = it)) },
                            label = { Text("Share To Email") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = session.signOffNotes,
                        onValueChange = { persist(nextSession = session.copy(signOffNotes = it)) },
                        label = { Text("Sign-Off Conditions / Remarks") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Toolbar: Search + Add Markup
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search ref, comment, author...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("markup_search_input")
            )
            Button(
                onClick = { if (showEditor) showEditor = false else openAddEditor() },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("markup_add_btn")
            ) {
                Icon(if (showEditor) Icons.Default.Close else Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showEditor) "Close" else "Add", maxLines = 1)
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MarkupFilterMode.entries.forEach { mode ->
                FilterChip(
                    selected = filterMode == mode,
                    onClick = { filterModeName = mode.name },
                    label = { Text(mode.label, maxLines = 1) },
                    modifier = Modifier.testTag("markup_filter_${mode.name.lowercase()}")
                )
            }
        }

        // Inline Add / Edit Markup Editor
        if (showEditor) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surface,
                border = BorderStroke(1.5.dp, cs.primary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().testTag("markup_editor_card")
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (editingId == null) "Log New Review Markup" else "Edit Review Markup",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editRef,
                            onValueChange = { editRef = it },
                            label = { Text("Sheet / Drawing Ref") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("markup_ref_input")
                        )
                        OutlinedTextField(
                            value = editAuthor,
                            onValueChange = { editAuthor = it },
                            label = { Text("Author") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Discipline", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarkupDiscipline.entries.forEach { d ->
                            FilterChip(
                                selected = editDiscipline == d,
                                onClick = { editDiscipline = d },
                                label = { Text(d.label, maxLines = 1) }
                            )
                        }
                    }
                    Text("Severity", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarkupSeverity.entries.forEach { s ->
                            FilterChip(
                                selected = editSeverity == s,
                                onClick = { editSeverity = s },
                                label = { Text(s.label, maxLines = 1) },
                                modifier = Modifier.testTag("markup_sev_${s.name.lowercase()}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editComment,
                        onValueChange = { editComment = it },
                        label = { Text("Review Comment / Action Required") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("cloud_markup_input")
                    )
                    OutlinedTextField(
                        value = editResolution,
                        onValueChange = { editResolution = it },
                        label = { Text("Resolution Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showEditor = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (editComment.isNotBlank()) {
                                    val rec = ProjectMarkupItem(
                                        id = editingId ?: "mk_${System.currentTimeMillis()}",
                                        drawingRef = editRef.trim().ifBlank { "GEN-01" },
                                        discipline = editDiscipline,
                                        severity = editSeverity,
                                        author = editAuthor.trim().ifBlank { session.reviewerName },
                                        role = "Reviewer",
                                        comment = editComment.trim(),
                                        resolutionNote = editResolution.trim(),
                                        resolved = editResolution.isNotBlank() && editingId != null && (items.firstOrNull { it.id == editingId }?.resolved ?: false),
                                        updatedAtMs = System.currentTimeMillis()
                                    )
                                    val next = if (editingId == null) listOf(rec) + items else items.map { if (it.id == editingId) rec else it }
                                    persist(nextItems = next)
                                    showEditor = false
                                    statusMessage = if (editingId == null) "Added markup ${rec.drawingRef}." else "Updated markup ${rec.drawingRef}."
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("markup_save_btn")
                        ) { Text("Save Markup") }
                    }
                }
            }
        }

        // Markup Items List
        if (filteredItems.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No review markups match the current filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            filteredItems.forEach { item ->
                val sevColor = when (item.severity) {
                    MarkupSeverity.BLOCKER -> cs.error
                    MarkupSeverity.MAJOR -> labColors.warningColor
                    MarkupSeverity.MINOR -> cs.primary
                    MarkupSeverity.INFO -> cs.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, if (item.resolved) labColors.logicHigh.copy(alpha = 0.5f) else sevColor.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("markup_card_${item.id}")
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = cs.surfaceVariant
                            ) {
                                Text(
                                    item.drawingRef,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = sevColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    item.severity.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = sevColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                item.discipline.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(item.comment, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Logged by ${item.author} (${item.role})",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )

                        if (item.resolutionNote.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = labColors.logicHigh.copy(alpha = 0.1f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Resolution: ${item.resolutionNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = labColors.logicHigh,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val next = items.map {
                                        if (it.id == item.id) it.copy(resolved = !it.resolved, updatedAtMs = System.currentTimeMillis())
                                        else it
                                    }
                                    persist(nextItems = next)
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("markup_toggle_resolve_${item.id}")
                            ) {
                                Icon(
                                    if (item.resolved) Icons.Default.Replay else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (item.resolved) "Reopen" else "Resolve", maxLines = 1)
                            }
                            IconButton(
                                onClick = { openEditEditor(item) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("markup_edit_${item.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${item.drawingRef}", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    persist(nextItems = items.filterNot { it.id == item.id })
                                    statusMessage = "Removed markup ${item.drawingRef}."
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("markup_delete_${item.id}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${item.drawingRef}", tint = cs.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewKpiPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        }
    }
}
