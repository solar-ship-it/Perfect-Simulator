package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.settings.PresetBackupCodec
import com.example.data.settings.SavedLabPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private val labDisplayNames = mapOf(
    "client_jobs_hub" to "Client Job Folders",
    "report_tools_hub" to "Report Tools",
    "solar_design_tools_hub" to "Solar Design Tools",
    "rcc_solar_layout_lab" to "RCC Roof Layout & Shade",
    "substation_protection_lab" to "Substation & Protection",
    "scada_telemetry_lab" to "IEC 61850 & Modbus SCADA",
    "cloud_sync_markup_lab" to "Project Review & Sign-Off",
    "solar_3d_rooftop_lab" to "3D Rooftop Solar Heatmap",
    "thermal_drone_inspector_lab" to "Thermal Drone Inspector",
    "bess_dispatch_lab" to "BESS Peak Shaving",
    "solar_boq_tender_lab" to "Tender BOQ Pricing",
    "site_inspection_inspector_lab" to "Site Inspector & Photos",
    "bd_solar_shadow_lab" to "BD Solar & Shadow",
    "solar_datasheet_lab" to "PV & Inverter Datasheets",
    "solar_boq_lab" to "Solar BOQ & PDF",
    "solar_audit_lab" to "Site Audit & Comm.",
    "dc_combiner_spd_lab" to "DC Combiner & SPD",
    "battery_bess_catalog_lab" to "Battery & BESS Catalog",
    "ev_charger_lab" to "EV Charger & DLM",
    "solar_pump_lab" to "Solar Pump & VFD",
    "iec_reference_lab" to "IEC / NEC Tables",
    "mppt_lab" to "MPPT & Solar Tracking",
    "lighting_protection_lab" to "Lighting & TCC",
    "three_phase_unbalance_lab" to "3φ Unbalance & Neutral",
    "busbar_tray_lab" to "Busbar & Cable Tray",
    "generator_ats_ups_lab" to "Gen, ATS & UPS",
    "earthing_fault_lightning_lab" to "Earthing & Fault",
    "apfc_reactor_lab" to "APFC & Reactor",
    "rlc_transient_lab" to "RC / RL / RLC",
    "motor_vfd_cable_lab" to "Motor, VFD & Cable",
    "buck_boost_battery_lab" to "Buck / Boost / Bat",
    "power_ldo_thermal_lab" to "Zener / LDO / Thermal",
    "smd_decoder_lab" to "SMD Decoder",
    "analog_555_led_opamp_lab" to "555 / LED / Op-Amp",
    "transformer_design_lab" to "Transformer",
    "ipc_2221_trace_lab" to "IPC-2221 Trace",
    "analog_filter_lab" to "Analog Filter",
    "resistor_code_lab" to "Resistor Code",
    "bjt_bias_lab" to "BJT Bias",
    "tx_line_match_lab" to "Tx Line & Z-Match",
    "bode_plot_lab" to "Bode Response",
    "thd_spectrum_lab" to "THD & Spectrum",
    "bess_lab" to "BESS Sizing",
    "solar_roi_lab" to "Solar PV ROI",
    "load_lab" to "Load & Bill",
    "monte_carlo_lab" to "Monte Carlo",
    "pcb_gerber_lab" to "PCB Gerber"
)

fun presetLabTitle(labKey: String): String =
    labDisplayNames[labKey] ?: labKey.replace('_', ' ').replaceFirstChar { it.uppercase() }

@Composable
fun PresetManagerSection(
    presets: List<SavedLabPreset>,
    onRenamePreset: (id: String, newLabel: String) -> Unit,
    onDeletePreset: (id: String) -> Unit,
    onClearPresets: (labKey: String?) -> Unit,
    onImportPresets: (List<SavedLabPreset>) -> Int = { 0 },
    onOpenLab: (labKey: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val labColors = LocalLabColors.current

    var search by remember { mutableStateOf("") }
    var selectedLabKey by remember { mutableStateOf<String?>(null) }
    var renamingPreset by remember { mutableStateOf<SavedLabPreset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var confirmClearScope by remember { mutableStateOf<Pair<Boolean, String?>?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonDraft by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val availableLabKeys = presets.map { it.labKey }.distinct().sortedBy { presetLabTitle(it) }
    if (selectedLabKey != null && selectedLabKey !in availableLabKeys) {
        selectedLabKey = null
    }

    val filtered = presets.filter { preset ->
        val labMatch = selectedLabKey == null || preset.labKey == selectedLabKey
        val q = search.trim()
        val textMatch = q.isEmpty() ||
            preset.label.contains(q, ignoreCase = true) ||
            preset.summary.contains(q, ignoreCase = true) ||
            presetLabTitle(preset.labKey).contains(q, ignoreCase = true)
        labMatch && textMatch
    }

    val exportJsonText = remember(filtered, presets) {
        val target = if (selectedLabKey != null) filtered else presets
        PresetBackupCodec.exportToJson(target)
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(exportJsonText.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                statusMessage = "Exported ${if (selectedLabKey != null) filtered.size else presets.size} preset(s) to JSON file."
                showExportDialog = false
            }.onFailure { err ->
                statusMessage = "Export failed: ${err.message ?: "error"}"
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            }.onSuccess { content ->
                importJsonDraft = content
                importError = null
            }.onFailure { err ->
                importError = "Unable to read file: ${err.message ?: "error"}"
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("settings_preset_manager_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Bookmarks, contentDescription = "Saved lab presets", tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Saved Lab Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${presets.size} saved across ${availableLabKeys.size} lab(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("preset_manager_count_text")
                        )
                    }
                }
                if (presets.isNotEmpty()) {
                    TextButton(
                        onClick = { confirmClearScope = true to selectedLabKey },
                        modifier = Modifier.testTag("preset_manager_clear_btn")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (selectedLabKey == null) "Clear All" else "Clear Lab")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showExportDialog = true },
                    enabled = presets.isNotEmpty(),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("preset_manager_export_btn")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export JSON", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = {
                        importError = null
                        showImportDialog = true
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("preset_manager_import_btn")
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import JSON", maxLines = 1)
                }
            }

            statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = labColors.logicHigh.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, labColors.logicHigh.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("preset_manager_status_text")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = labColors.logicHigh, modifier = Modifier.weight(1f))
                        IconButton(onClick = { statusMessage = null }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss status", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (presets.isEmpty()) {
                Text(
                    "No custom lab presets saved yet. Tap the bookmark icon inside any calculator lab or import a JSON backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("preset_manager_empty_text")
                )
            } else {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter presets by name or lab...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear filter")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("preset_manager_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedLabKey == null,
                        onClick = { selectedLabKey = null },
                        label = { Text("All (${presets.size})", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("preset_filter_all")
                    )
                    availableLabKeys.forEach { key ->
                        val count = presets.count { it.labKey == key }
                        FilterChip(
                            selected = selectedLabKey == key,
                            onClick = { selectedLabKey = key },
                            label = { Text("${presetLabTitle(key)} ($count)", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("preset_filter_$key")
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    Text(
                        "No presets match \"$search\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filtered.forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().testTag("mgr_preset_row_${preset.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            preset.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${presetLabTitle(preset.labKey)} • ${preset.summary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onOpenLab(preset.labKey) },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("mgr_open_lab_${preset.id}")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open ${presetLabTitle(preset.labKey)} lab",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    CopyIconButton(
                                        textToCopy = "${preset.label} (${presetLabTitle(preset.labKey)}): ${preset.summary}",
                                        contentDescription = "Copy ${preset.label}",
                                        testTag = "mgr_copy_preset_${preset.id}"
                                    )
                                    IconButton(
                                        onClick = {
                                            renamingPreset = preset
                                            renameText = preset.label
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("mgr_rename_preset_${preset.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename ${preset.label}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = { onDeletePreset(preset.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("mgr_delete_preset_${preset.id}")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${preset.label}", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        Dialog(
            onDismissRequest = { showExportDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.widthIn(min = 280.dp, max = 440.dp).padding(16.dp).testTag("preset_export_dialog")
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Export Lab Presets (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (selectedLabKey == null) "Backup all ${presets.size} saved lab presets as JSON."
                        else "Export ${filtered.size} preset(s) for ${presetLabTitle(selectedLabKey!!)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)
                    ) {
                        Text(
                            text = exportJsonText,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                                .testTag("preset_export_json_text")
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(exportJsonText))
                                statusMessage = "Copied presets JSON to clipboard."
                                showExportDialog = false
                            },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("preset_export_copy_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy JSON", maxLines = 1)
                        }
                        Button(
                            onClick = { saveBackupLauncher.launch("perfect_sim_presets.json") },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("preset_export_save_file_btn")
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save .json", maxLines = 1)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showExportDialog = false }) { Text("Close") }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        Dialog(
            onDismissRequest = { showImportDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.widthIn(min = 280.dp, max = 440.dp).padding(16.dp).testTag("preset_import_dialog")
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Import Lab Presets (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Paste exported preset JSON below or pick a .json backup file. Duplicates are skipped automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("preset_import_load_file_btn")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load .json File")
                    }
                    OutlinedTextField(
                        value = importJsonDraft,
                        onValueChange = { importJsonDraft = it; importError = null },
                        label = { Text("Presets JSON") },
                        placeholder = { Text("""{"presets":[{"labKey":"generator_ats_ups_lab","label":"Backup","summary":"...","data":"..."}]}""") },
                        textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier.fillMaxWidth().testTag("preset_import_json_input")
                    )
                    importError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("preset_import_error_text")
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val parsed = PresetBackupCodec.parseFromJson(importJsonDraft)
                                parsed.onSuccess { list ->
                                    val count = onImportPresets(list)
                                    statusMessage = if (count > 0) "Imported $count preset(s)." else "All ${list.size} preset(s) already exist."
                                    importJsonDraft = ""
                                    importError = null
                                    showImportDialog = false
                                }.onFailure { err ->
                                    importError = err.message ?: "Invalid preset JSON."
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("confirm_import_presets_btn")
                        ) {
                            Text("Import")
                        }
                    }
                }
            }
        }
    }

    renamingPreset?.let { target ->
        SaveLabPresetDialog(
            title = "Rename Preset",
            name = renameText,
            onNameChange = { renameText = it },
            onDismiss = { renamingPreset = null },
            onConfirm = {
                val clean = renameText.trim()
                if (clean.isNotEmpty()) onRenamePreset(target.id, clean)
                renamingPreset = null
            }
        )
    }

    confirmClearScope?.let { (_, labKey) ->
        Dialog(
            onDismissRequest = { confirmClearScope = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.widthIn(min = 280.dp, max = 400.dp).padding(16.dp)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (labKey == null) "Clear all saved presets?" else "Clear ${presetLabTitle(labKey)} presets?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (labKey == null) "This will permanently remove all ${presets.size} saved lab presets."
                        else "This will remove all saved presets for ${presetLabTitle(labKey)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { confirmClearScope = null }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onClearPresets(labKey)
                                confirmClearScope = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("confirm_clear_presets_btn")
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }
    }
}
