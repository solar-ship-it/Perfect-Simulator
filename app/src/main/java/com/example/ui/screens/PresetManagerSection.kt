package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.settings.SavedLabPreset
import com.example.ui.theme.JetBrainsMonoFontFamily

private val labDisplayNames = mapOf(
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
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var selectedLabKey by remember { mutableStateOf<String?>(null) }
    var renamingPreset by remember { mutableStateOf<SavedLabPreset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var confirmClearScope by remember { mutableStateOf<Pair<Boolean, String?>?>(null) }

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

            if (presets.isEmpty()) {
                Text(
                    "No custom lab presets saved yet. Tap the bookmark icon inside any calculator lab to save your favorite setups.",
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
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
