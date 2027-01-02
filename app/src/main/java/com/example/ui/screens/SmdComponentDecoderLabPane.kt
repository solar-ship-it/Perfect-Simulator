package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.SmdComponentDecoderEngine
import com.example.domain.calculators.SmdComponentDecoderEngine.SmdMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun SmdComponentDecoderLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var modeName by rememberSaveable { mutableStateOf(SmdMode.CAPACITOR.name) }
    var capCode by rememberSaveable { mutableStateOf("104") }
    var indCode by rememberSaveable { mutableStateOf("4R7") }
    var fuseCode by rememberSaveable { mutableStateOf("G") }
    var revPfText by rememberSaveable { mutableStateOf("100000") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val mode = SmdMode.valueOf(modeName)
    val myPresets = remember(savedPresets) { savedPresets.filter { it.labKey == "smd_decoder_lab" } }

    val capRes = remember(capCode) { SmdComponentDecoderEngine.decodeCapacitor(capCode) }
    val indRes = remember(indCode) { SmdComponentDecoderEngine.decodeInductor(indCode) }
    val fuseRes = remember(fuseCode) { SmdComponentDecoderEngine.decodeFuse(fuseCode) }
    val revCode = remember(revPfText) {
        revPfText.toDoubleOrNull()?.let { SmdComponentDecoderEngine.encodeCapacitorPfToCode(it) } ?: "—"
    }

    LaunchedEffect(mode, capRes, indRes, fuseRes) {
        when (mode) {
            SmdMode.CAPACITOR -> if (capRes.isValid) {
                onReportSnapshot(
                    listOf(
                        "Type" to "SMD Capacitor",
                        "Marking Code" to capRes.inputCode,
                        "Scheme" to capRes.scheme,
                        "Primary Value" to capRes.formattedPrimary,
                        "pF / nF / µF" to "${capRes.pfText} | ${capRes.nfText} | ${capRes.ufText}"
                    ),
                    "3-digit code: AB × 10^C pF"
                )
            }
            SmdMode.INDUCTOR -> if (indRes.isValid) {
                onReportSnapshot(
                    listOf(
                        "Type" to "SMD Inductor",
                        "Marking Code" to indRes.inputCode,
                        "Scheme" to indRes.scheme,
                        "Primary Value" to indRes.formattedPrimary,
                        "nH / µH / mH" to "${indRes.nhText} | ${indRes.uhText} | ${indRes.mhText}"
                    ),
                    "3-digit code: AB × 10^C µH | R = decimal point"
                )
            }
            SmdMode.FUSE -> if (fuseRes.isValid) {
                onReportSnapshot(
                    listOf(
                        "Type" to "SMD Fuse",
                        "Marking Code" to fuseRes.inputCode,
                        "Rating" to fuseRes.ratingText,
                        "Characteristic" to fuseRes.characteristic
                    ),
                    fuseRes.note
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("smd_decoder_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Pinned mode selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmdMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { modeName = m.name },
                    label = { Text(m.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("smd_tab_${m.name.lowercase()}")
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live SMD package visual badge
            val activeCode = when (mode) {
                SmdMode.CAPACITOR -> capCode.ifBlank { "104" }
                SmdMode.INDUCTOR -> indCode.ifBlank { "4R7" }
                SmdMode.FUSE -> fuseCode.ifBlank { "G" }
            }
            val bodyAccent = when (mode) {
                SmdMode.CAPACITOR -> labColors.warningColor
                SmdMode.INDUCTOR -> labColors.currentFlow
                SmdMode.FUSE -> labColors.logicHigh
            }
            SmdBodyPreview(marking = activeCode.uppercase(), accentColor = bodyAccent, subtitle = mode.label)

            // Input field + Save custom preset action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = when (mode) {
                        SmdMode.CAPACITOR -> capCode
                        SmdMode.INDUCTOR -> indCode
                        SmdMode.FUSE -> fuseCode
                    },
                    onValueChange = { input ->
                        when (mode) {
                            SmdMode.CAPACITOR -> capCode = input.take(6)
                            SmdMode.INDUCTOR -> indCode = input.take(6)
                            SmdMode.FUSE -> fuseCode = input.take(6)
                        }
                    },
                    label = {
                        Text(
                            when (mode) {
                                SmdMode.CAPACITOR -> "Capacitor Code (104, 4R7, S4)"
                                SmdMode.INDUCTOR -> "Inductor Code (100, 4R7, 221)"
                                SmdMode.FUSE -> "Fuse Code (A–Z, 050, 2A)"
                            }
                        )
                    },
                    trailingIcon = {
                        val cur = when (mode) {
                            SmdMode.CAPACITOR -> capCode
                            SmdMode.INDUCTOR -> indCode
                            SmdMode.FUSE -> fuseCode
                        }
                        if (cur.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    when (mode) {
                                        SmdMode.CAPACITOR -> capCode = ""
                                        SmdMode.INDUCTOR -> indCode = ""
                                        SmdMode.FUSE -> fuseCode = ""
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear code")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("smd_code_input")
                )
                IconButton(
                    onClick = {
                        saveName = "${mode.label} ${activeCode.uppercase()}"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("smd_save_preset_btn")
                ) {
                    Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = "Save custom preset",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Worked preset chips
            val builtIns = when (mode) {
                SmdMode.CAPACITOR -> SmdComponentDecoderEngine.capacitorPresets
                SmdMode.INDUCTOR -> SmdComponentDecoderEngine.inductorPresets
                SmdMode.FUSE -> SmdComponentDecoderEngine.fusePresets
            }
            Text("Worked Examples", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                builtIns.forEach { preset ->
                    AssistChip(
                        onClick = {
                            when (mode) {
                                SmdMode.CAPACITOR -> capCode = preset.code
                                SmdMode.INDUCTOR -> indCode = preset.code
                                SmdMode.FUSE -> fuseCode = preset.code
                            }
                        },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("smd_preset_${preset.id}")
                    )
                }
            }

            // Custom saved presets section
            if (myPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    myPresets.forEach { p ->
                        SavedPresetChipRow(
                            preset = p,
                            onApply = {
                                val parts = p.data.split('|')
                                if (parts.size >= 2) {
                                    modeName = parts[0]
                                    when (SmdMode.entries.firstOrNull { it.name == parts[0] }) {
                                        SmdMode.CAPACITOR -> capCode = parts[1]
                                        SmdMode.INDUCTOR -> indCode = parts[1]
                                        SmdMode.FUSE -> fuseCode = parts[1]
                                        null -> Unit
                                    }
                                }
                            },
                            onDelete = { onDeletePreset(p.id) }
                        )
                    }
                }
            }

            // Decoded output card
            when (mode) {
                SmdMode.CAPACITOR -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().testTag("smd_result_card")
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(capRes.scheme.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        capRes.formattedPrimary,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (capRes.isValid) labColors.warningColor else MaterialTheme.colorScheme.error
                                    )
                                }
                                if (capRes.isValid) {
                                    CopyIconButton(
                                        textToCopy = "SMD Cap ${capRes.inputCode}: ${capRes.formattedPrimary} (${capRes.pfText} / ${capRes.nfText} / ${capRes.ufText})",
                                        contentDescription = "Copy decoded capacitance",
                                        testTag = "copy_smd_result_btn"
                                    )
                                }
                            }
                            if (capRes.isValid) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyableMonoRow("Picofarads", capRes.pfText)
                                CopyableMonoRow("Nanofarads", capRes.nfText)
                                CopyableMonoRow("Microfarads", capRes.ufText)
                            }
                            if (capRes.note.isNotBlank()) {
                                Text(capRes.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Reverse pF -> 3-digit encoder
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Reverse Encoder (pF → SMD Code)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = revPfText,
                                    onValueChange = { revPfText = it },
                                    label = { Text("Capacitance (pF)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        revCode,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // Tantalum voltage reference
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tantalum Voltage Letter Codes", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SmdComponentDecoderEngine.tantalumVoltageCodes.forEach { vc ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            "${vc.code} = ${vc.voltage}",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SmdMode.INDUCTOR -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().testTag("smd_result_card")
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(indRes.scheme.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        indRes.formattedPrimary,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (indRes.isValid) labColors.currentFlow else MaterialTheme.colorScheme.error
                                    )
                                }
                                if (indRes.isValid) {
                                    CopyIconButton(
                                        textToCopy = "SMD Inductor ${indRes.inputCode}: ${indRes.formattedPrimary} (${indRes.nhText} / ${indRes.uhText} / ${indRes.mhText})",
                                        contentDescription = "Copy decoded inductance",
                                        testTag = "copy_smd_result_btn"
                                    )
                                }
                            }
                            if (indRes.isValid) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyableMonoRow("Nanohenries", indRes.nhText)
                                CopyableMonoRow("Microhenries", indRes.uhText)
                                CopyableMonoRow("Millihenries", indRes.mhText)
                            }
                            if (indRes.note.isNotBlank()) {
                                Text(indRes.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                SmdMode.FUSE -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().testTag("smd_result_card")
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(fuseRes.characteristic.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        fuseRes.ratingText,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (fuseRes.isValid) labColors.logicHigh else MaterialTheme.colorScheme.error
                                    )
                                }
                                if (fuseRes.isValid) {
                                    CopyIconButton(
                                        textToCopy = "SMD Fuse '${fuseRes.inputCode}': ${fuseRes.ratingText} — ${fuseRes.characteristic}",
                                        contentDescription = "Copy fuse rating",
                                        testTag = "copy_smd_result_btn"
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Default.Lightbulb, contentDescription = null, tint = labColors.warningColor, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                Text(fuseRes.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Package size quick table
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Common SMD Packages (Imperial / Metric)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            SmdComponentDecoderEngine.packageSizes.forEach { pkg ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${pkg.code} (${pkg.metric})",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        pkg.typicalRating,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(min = 280.dp, max = 420.dp),
            title = { Text("Save Custom SMD Preset") },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("save_preset_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = saveName.trim()
                        if (trimmed.isNotEmpty()) {
                            val code = when (mode) {
                                SmdMode.CAPACITOR -> capCode.trim().uppercase()
                                SmdMode.INDUCTOR -> indCode.trim().uppercase()
                                SmdMode.FUSE -> fuseCode.trim().uppercase()
                            }
                            val summary = when (mode) {
                                SmdMode.CAPACITOR -> "${capRes.inputCode} → ${capRes.formattedPrimary}"
                                SmdMode.INDUCTOR -> "${indRes.inputCode} → ${indRes.formattedPrimary}"
                                SmdMode.FUSE -> "${fuseRes.inputCode} → ${fuseRes.ratingText}"
                            }
                            onSavePreset("smd_decoder_lab", trimmed, summary, "${mode.name}|$code")
                        }
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("confirm_save_preset_btn")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SmdBodyPreview(marking: String, accentColor: androidx.compose.ui.graphics.Color, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 56.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                )
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = BorderStroke(1.5.dp, accentColor),
                    modifier = Modifier.size(width = 128.dp, height = 56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = marking,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 56.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                )
            }
            Text(
                text = "SMD $subtitle Marking",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SavedPresetChipRow(
    preset: SavedLabPreset,
    onApply: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onApply,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth().testTag("saved_preset_row_${preset.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(preset.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    preset.summary,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_saved_preset_${preset.id}")
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete ${preset.label}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SaveLabPresetDialog(
    title: String,
    name: String,
    onNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(min = 280.dp, max = 420.dp),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text("Preset Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("save_preset_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_save_preset_btn")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
