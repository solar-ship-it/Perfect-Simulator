package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.THERMAL_DEFECT_PRESETS
import com.example.data.storage.ThermalAnomalyRecord
import com.example.data.storage.ThermalInspectionMeta
import com.example.data.storage.ThermalInspectionPdfExporter
import com.example.data.storage.ThermalSeverity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale
import java.util.UUID

@Composable
fun ThermalDroneInspectorPane(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    val initialState = remember { ThermalInspectionPdfExporter.loadState(context) }
    var meta by remember { mutableStateOf(initialState.first) }
    var anomalies by remember { mutableStateOf(initialState.second) }

    var showMetaEditor by remember { mutableStateOf(false) }
    var showAnomalyEditor by remember { mutableStateOf(false) }
    var editingAnomalyId by remember { mutableStateOf<String?>(null) }

    // Inline editor fields (never AlertDialog with multiline OutlinedTextField)
    var editStringId by remember { mutableStateOf("STRING-01") }
    var editDefectType by remember { mutableStateOf(THERMAL_DEFECT_PRESETS.first().label) }
    var editMaxTempStr by remember { mutableStateOf("72.5") }
    var editDeltaTStr by remember { mutableStateOf("25.0") }
    var editManualDeltaT by remember { mutableStateOf(false) }
    var editAction by remember { mutableStateOf(THERMAL_DEFECT_PRESETS.first().defaultAction) }
    var editPhotoUri by remember { mutableStateOf("") }

    var statusMsg by remember { mutableStateOf("") }
    var lastExportedFileName by remember { mutableStateOf("") }
    var severityFilter by remember { mutableStateOf<ThermalSeverity?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            editPhotoUri = uri.toString()
            statusMsg = "IR photo attached to anomaly."
        }
    }

    fun persist(nextMeta: ThermalInspectionMeta = meta, nextList: List<ThermalAnomalyRecord> = anomalies) {
        meta = nextMeta
        anomalies = nextList
        ThermalInspectionPdfExporter.saveState(context, nextMeta, nextList)
    }

    fun openAddEditor() {
        editingAnomalyId = null
        editStringId = String.format(Locale.US, "STRING-%02d", anomalies.size + 1)
        val preset = THERMAL_DEFECT_PRESETS.first()
        editDefectType = preset.label
        editMaxTempStr = fmtT(meta.ambientTempC + 24.0)
        editDeltaTStr = "24.0"
        editManualDeltaT = false
        editAction = preset.defaultAction
        editPhotoUri = ""
        showAnomalyEditor = true
    }

    fun openEditEditor(a: ThermalAnomalyRecord) {
        editingAnomalyId = a.id
        editStringId = a.stringId
        editDefectType = a.defectType
        editMaxTempStr = fmtT(a.maxTempC)
        editDeltaTStr = fmtT(a.deltaTC)
        editManualDeltaT = true
        editAction = a.action
        editPhotoUri = a.photoUri
        showAnomalyEditor = true
    }

    val computedDeltaT = remember(editMaxTempStr, editDeltaTStr, editManualDeltaT, meta.ambientTempC) {
        if (editManualDeltaT) {
            editDeltaTStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        } else {
            val maxT = editMaxTempStr.toDoubleOrNull() ?: meta.ambientTempC
            (maxT - meta.ambientTempC).coerceAtLeast(0.0)
        }
    }
    val previewSeverity = ThermalSeverity.classifyDeltaT(computedDeltaT)

    fun severityTint(sev: ThermalSeverity): Color = when (sev) {
        ThermalSeverity.CRITICAL -> cs.error
        ThermalSeverity.MAJOR -> labColors.warningColor
        ThermalSeverity.MINOR -> cs.tertiary
        ThermalSeverity.NORMAL -> labColors.logicHigh
    }

    val visibleAnomalies = remember(anomalies, severityFilter) {
        if (severityFilter == null) anomalies else anomalies.filter { it.severity == severityFilter }
    }

    val critCount = anomalies.count { it.severity == ThermalSeverity.CRITICAL }
    val majorCount = anomalies.count { it.severity == ThermalSeverity.MAJOR }
    val maxCoreTemp = anomalies.maxOfOrNull { it.maxTempC } ?: meta.ambientTempC
    val maxDeltaT = anomalies.maxOfOrNull { it.deltaTC } ?: 0.0

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("thermal_drone_inspector_pane"),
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
                Icon(Icons.Default.Thermostat, contentDescription = null, tint = cs.error, modifier = Modifier.size(26.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Thermal Drone Inspection & Thermography",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "IEC TS 62446-3 Delta-T rules, anomaly editor & branded PDF report",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }

        // Summary KPI Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.error.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("thermal_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "Thermography Scan Summary",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${fmtT(meta.ambientTempC)}°C • ${String.format(Locale.US, "%.0f", meta.irradianceWm2)} W/m²",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1.2f)) {
                        Text("Anomalies", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${anomalies.size} ($critCount Crit / $majorCount Maj)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Max Core Temp", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${fmtT(maxCoreTemp)} °C",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.error,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(Modifier.weight(0.95f), horizontalAlignment = Alignment.End) {
                        Text("Max Delta-T", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "+${fmtT(maxDeltaT)} ΔT",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = labColors.warningColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    "IEC TS 62446-3 Rules: Normal <10°C • Minor 10–19.9°C • Major 20–29.9°C • Critical ≥30°C",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }

        // Action Bar: Add Anomaly, Site Meta, Export Branded PDF
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { if (showAnomalyEditor && editingAnomalyId == null) showAnomalyEditor = false else openAddEditor() },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("thermal_add_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Hotspot", maxLines = 1)
            }
            OutlinedButton(
                onClick = { showMetaEditor = !showMetaEditor },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("thermal_meta_toggle_btn")
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Site Info", maxLines = 1)
            }
        }

        Button(
            onClick = {
                val branding = CompanyBrandingStore.load(context)
                val logo = CompanyBrandingStore.loadLogoBitmap(context, branding)
                runCatching {
                    val file = ThermalInspectionPdfExporter.exportPdfToFile(
                        context = context,
                        meta = meta,
                        anomalies = anomalies,
                        branding = branding,
                        logoBitmap = logo
                    )
                    lastExportedFileName = file.name
                    statusMsg = "Saved PDF: ${file.name}"
                    ThermalInspectionPdfExporter.sharePdf(
                        context = context,
                        file = file,
                        subject = "Thermal Inspection Report - ${meta.clientName}"
                    )
                }.onFailure { err ->
                    statusMsg = "PDF export failed: ${err.message ?: "error"}"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = cs.error),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("thermal_export_pdf_btn")
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Export Branded PDF Report", maxLines = 1)
        }

        if (statusMsg.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cs.primaryContainer.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("thermal_status_banner")
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                    Text(
                        statusMsg + if (lastExportedFileName.isNotBlank() && !statusMsg.contains(lastExportedFileName)) "" else "",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Expandable Site & Environmental Metadata Editor
        if (showMetaEditor) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("thermal_meta_card")
            ) {
                var cName by remember(meta) { mutableStateOf(meta.clientName) }
                var sAddr by remember(meta) { mutableStateOf(meta.siteAddress) }
                var insp by remember(meta) { mutableStateOf(meta.inspectorName) }
                var amb by remember(meta) { mutableStateOf(fmtT(meta.ambientTempC)) }
                var irr by remember(meta) { mutableStateOf(String.format(Locale.US, "%.0f", meta.irradianceWm2)) }
                var emis by remember(meta) { mutableStateOf(String.format(Locale.US, "%.2f", meta.emissivity)) }
                var drone by remember(meta) { mutableStateOf(meta.droneModel) }

                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Site & Scan Conditions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = cName, onValueChange = { cName = it }, label = { Text("Client / Plant") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sAddr, onValueChange = { sAddr = it }, label = { Text("Site Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = insp, onValueChange = { insp = it }, label = { Text("Inspector Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amb,
                            onValueChange = { amb = it },
                            label = { Text("Ambient °C") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = irr,
                            onValueChange = { irr = it },
                            label = { Text("Irradiance W/m²") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = emis,
                            onValueChange = { emis = it },
                            label = { Text("ε") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    OutlinedTextField(value = drone, onValueChange = { drone = it }, label = { Text("Drone / IR Camera") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showMetaEditor = false }) { Text("Close") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val nextMeta = meta.copy(
                                    clientName = cName.trim().ifBlank { meta.clientName },
                                    siteAddress = sAddr.trim(),
                                    inspectorName = insp.trim(),
                                    ambientTempC = amb.toDoubleOrNull()?.coerceIn(-10.0, 60.0) ?: meta.ambientTempC,
                                    irradianceWm2 = irr.toDoubleOrNull()?.coerceIn(100.0, 1400.0) ?: meta.irradianceWm2,
                                    emissivity = emis.toDoubleOrNull()?.coerceIn(0.1, 1.0) ?: meta.emissivity,
                                    droneModel = drone.trim()
                                )
                                persist(nextMeta = nextMeta)
                                showMetaEditor = false
                                statusMsg = "Scan metadata saved."
                            },
                            modifier = Modifier.testTag("thermal_meta_save_btn")
                        ) {
                            Text("Save Site Info")
                        }
                    }
                }
            }
        }

        // Inline Expandable Add / Edit Anomaly Card (safe across Compose & Robolectric)
        if (showAnomalyEditor) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surface,
                border = BorderStroke(1.5.dp, severityTint(previewSeverity).copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth().testTag("thermal_editor_card")
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (editingAnomalyId == null) "Add Thermal Hotspot" else "Edit Thermal Hotspot",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        SeverityBadge(previewSeverity, severityTint(previewSeverity))
                    }

                    OutlinedTextField(
                        value = editStringId,
                        onValueChange = { editStringId = it },
                        label = { Text("String / Combiner ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("thermal_edit_string_input")
                    )

                    Text("Defect Preset", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        THERMAL_DEFECT_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = editDefectType == preset.label,
                                onClick = {
                                    editDefectType = preset.label
                                    editAction = preset.defaultAction
                                },
                                label = { Text(preset.label, maxLines = 1) }
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editMaxTempStr,
                            onValueChange = {
                                editMaxTempStr = it
                                if (!editManualDeltaT) {
                                    val t = it.toDoubleOrNull() ?: meta.ambientTempC
                                    editDeltaTStr = fmtT((t - meta.ambientTempC).coerceAtLeast(0.0))
                                }
                            },
                            label = { Text("Max Temp (°C)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("thermal_edit_max_temp_input")
                        )
                        OutlinedTextField(
                            value = if (editManualDeltaT) editDeltaTStr else fmtT(computedDeltaT),
                            onValueChange = {
                                editManualDeltaT = true
                                editDeltaTStr = it
                            },
                            label = { Text("Delta-T (°C)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("thermal_edit_delta_t_input")
                        )
                    }

                    Text(
                        "Auto-classified: ${previewSeverity.iecClass}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = severityTint(previewSeverity)
                    )

                    OutlinedTextField(
                        value = editAction,
                        onValueChange = { editAction = it },
                        label = { Text("Recommended Corrective Action") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("thermal_edit_action_input")
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("thermal_attach_photo_btn")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (editPhotoUri.isBlank()) "Attach IR Photo" else "Photo Attached", maxLines = 1)
                        }
                        if (editPhotoUri.isNotBlank()) {
                            TextButton(onClick = { editPhotoUri = "" }) { Text("Clear") }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAnomalyEditor = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val maxT = editMaxTempStr.toDoubleOrNull() ?: (meta.ambientTempC + computedDeltaT)
                                val record = ThermalAnomalyRecord(
                                    id = editingAnomalyId ?: "th_${UUID.randomUUID().toString().take(8)}",
                                    stringId = editStringId.trim().ifBlank { "STRING-XX" },
                                    defectType = editDefectType.trim().ifBlank { "Hotspot" },
                                    maxTempC = maxT,
                                    deltaTC = computedDeltaT,
                                    severity = previewSeverity,
                                    action = editAction.trim().ifBlank { "Inspect string and re-scan." },
                                    photoUri = editPhotoUri
                                )
                                val nextList = if (editingAnomalyId == null) {
                                    listOf(record) + anomalies
                                } else {
                                    anomalies.map { if (it.id == editingAnomalyId) record else it }
                                }
                                persist(nextList = nextList)
                                showAnomalyEditor = false
                                statusMsg = if (editingAnomalyId == null) {
                                    "Added ${record.stringId} (${record.severity.label})."
                                } else {
                                    "Updated ${record.stringId}."
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("thermal_save_anomaly_btn")
                        ) {
                            Text(if (editingAnomalyId == null) "Save Hotspot" else "Update Hotspot")
                        }
                    }
                }
            }
        }

        // Severity Filter Chips
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = severityFilter == null,
                onClick = { severityFilter = null },
                label = { Text("All (${anomalies.size})", maxLines = 1) },
                modifier = Modifier.testTag("thermal_filter_all")
            )
            ThermalSeverity.entries.forEach { sev ->
                val count = anomalies.count { it.severity == sev }
                FilterChip(
                    selected = severityFilter == sev,
                    onClick = { severityFilter = if (severityFilter == sev) null else sev },
                    label = { Text("${sev.label} ($count)", maxLines = 1) },
                    modifier = Modifier.testTag("thermal_filter_${sev.name.lowercase()}")
                )
            }
        }

        // Anomaly List
        if (visibleAnomalies.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No hotspots match the current filter. Tap Add Hotspot to log a thermal finding.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleAnomalies.forEach { a ->
                    val tint = severityTint(a.severity)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cs.surface,
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().testTag("thermal_anomaly_${a.id}")
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${a.stringId} • ${a.defectType}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                SeverityBadge(a.severity, tint)
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${fmtT(a.maxTempC)} °C  (+${fmtT(a.deltaTC)} ΔT)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tint,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                                if (a.photoUri.isNotBlank()) {
                                    Text(
                                        "IR Photo Attached",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.primary
                                    )
                                }
                            }
                            Text(
                                "Action: ${a.action}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(
                                    onClick = { openEditEditor(a) },
                                    modifier = Modifier.testTag("thermal_edit_btn_${a.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ${a.stringId}", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        persist(nextList = anomalies.filterNot { it.id == a.id })
                                        statusMsg = "Deleted ${a.stringId}."
                                    },
                                    modifier = Modifier.testTag("thermal_delete_btn_${a.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${a.stringId}", tint = cs.error, modifier = Modifier.size(18.dp))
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
private fun SeverityBadge(severity: ThermalSeverity, tint: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f))
    ) {
        Text(
            text = severity.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun fmtT(v: Double): String = String.format(Locale.US, "%.1f", v)
