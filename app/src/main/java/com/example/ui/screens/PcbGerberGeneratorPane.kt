package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.*
import com.example.domain.model.CircuitProject
import com.example.domain.registry.CircuitTemplates
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.io.File
import java.util.Locale

private enum class PcbInspectorTab(val label: String) {
    GERBER("Gerber / Drill"),
    NETLIST("Netlist"),
    FOOTPRINTS("BOM & Nets")
}

private const val PCB_GERBER_LAB_KEY = "pcb_gerber_lab"

@Composable
fun PcbGerberGeneratorPane(
    activeProject: CircuitProject = CircuitTemplates.rcLowPassFilter(),
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val labColors = LocalLabColors.current
    val labPresets = savedPresets.filter { it.labKey == PCB_GERBER_LAB_KEY }
    @Suppress("DEPRECATION")
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    var sourceMode by rememberSaveable { mutableStateOf("active") }
    var gridPitchMm by rememberSaveable { mutableDoubleStateOf(2.54) }
    var traceWidthMm by rememberSaveable { mutableDoubleStateOf(0.40) }
    var padDiamMm by rememberSaveable { mutableDoubleStateOf(1.80) }
    var drillDiamMm by rememberSaveable { mutableDoubleStateOf(0.90) }
    var includeSilk by rememberSaveable { mutableStateOf(true) }
    var includeMounting by rememberSaveable { mutableStateOf(true) }

    var showTopCu by rememberSaveable { mutableStateOf(true) }
    var showBotCu by rememberSaveable { mutableStateOf(true) }
    var showSilk by rememberSaveable { mutableStateOf(true) }
    var showDrill by rememberSaveable { mutableStateOf(true) }

    var activeTabName by rememberSaveable { mutableStateOf(PcbInspectorTab.GERBER.name) }
    var selectedGerberName by rememberSaveable { mutableStateOf(GerberLayer.F_CU.name) }
    var selectedNetlistName by rememberSaveable { mutableStateOf(NetlistFormat.KICAD.name) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    val selectedProject = remember(sourceMode, activeProject) {
        when (sourceMode) {
            "rc" -> CircuitTemplates.rcLowPassFilter()
            "psu" -> CircuitTemplates.regulated7805LinearPsu()
            "bjt" -> CircuitTemplates.npnTransistorLedDriver()
            else -> activeProject
        }
    }

    val fabConfig = remember(gridPitchMm, traceWidthMm, padDiamMm, drillDiamMm, includeSilk, includeMounting) {
        BoardFabConfig(
            gridPitchMm = gridPitchMm,
            traceWidthMm = traceWidthMm,
            padDiameterMm = padDiamMm,
            drillDiameterMm = drillDiamMm,
            includeSilkscreen = includeSilk,
            includeMountingHoles = includeMounting
        )
    }

    val pkg = remember(selectedProject, fabConfig) {
        PcbGerberEngine.generate(selectedProject, fabConfig)
    }

    val activeTab = PcbInspectorTab.entries.firstOrNull { it.name == activeTabName } ?: PcbInspectorTab.GERBER
    val selectedGerber = GerberLayer.entries.firstOrNull { it.name == selectedGerberName } ?: GerberLayer.F_CU
    val selectedNetlist = NetlistFormat.entries.firstOrNull { it.name == selectedNetlistName } ?: NetlistFormat.KICAD

    val activeCodeText = remember(pkg, activeTab, selectedGerber, selectedNetlist) {
        when (activeTab) {
            PcbInspectorTab.GERBER -> pkg.gerbers[selectedGerber].orEmpty()
            PcbInspectorTab.NETLIST -> pkg.netlists[selectedNetlist].orEmpty()
            PcbInspectorTab.FOOTPRINTS -> ""
        }
    }

    val safeBase = remember(pkg.projectName) {
        pkg.projectName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "pcb_board" }
    }

    val saveZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(PcbGerberEngine.bundleZipBytes(pkg))
                }
            }.onSuccess {
                statusMessage = "Saved Gerber + Netlist fabrication ZIP"
            }.onFailure { err ->
                statusMessage = "Save failed: ${err.message}"
            }
        }
    }

    val saveSingleFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null && activeCodeText.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(activeCodeText.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                statusMessage = "Saved fabrication file"
            }.onFailure { err ->
                statusMessage = "Save failed: ${err.message}"
            }
        }
    }

    fun shareFile(filename: String, mime: String, bytes: ByteArray) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, filename)
            outFile.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${pkg.projectName} — $filename")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share $filename").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            statusMessage = "Ready to share $filename"
        }.onFailure { err ->
            statusMessage = "Share failed: ${err.message}"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("pcb_gerber_generator_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Source Circuit Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Source Schematic",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        saveName = "${pkg.projectName} ${String.format(Locale.US, "%.2f", traceWidthMm)}mm"
                        showSaveDialog = true
                    },
                    modifier = Modifier.testTag("pcb_save_preset_btn")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save PCB Gerber preset")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = sourceMode == "active",
                    onClick = { sourceMode = "active" },
                    label = { Text("Active: ${activeProject.name}", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("pcb_source_active")
                )
                FilterChip(
                    selected = sourceMode == "rc",
                    onClick = { sourceMode = "rc" },
                    label = { Text("RC Filter", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("pcb_source_rc")
                )
                FilterChip(
                    selected = sourceMode == "psu",
                    onClick = { sourceMode = "psu" },
                    label = { Text("7805 PSU", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("pcb_source_psu")
                )
                FilterChip(
                    selected = sourceMode == "bjt",
                    onClick = { sourceMode = "bjt" },
                    label = { Text("BJT Driver", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("pcb_source_bjt")
                )
            }
            if (labPresets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    labPresets.forEach { preset ->
                        SavedPresetChipRow(
                            preset = preset,
                            onApply = {
                                val parts = preset.data.split("|")
                                if (parts.size >= 7) {
                                    sourceMode = parts[0]
                                    gridPitchMm = parts[1].toDoubleOrNull() ?: 2.54
                                    traceWidthMm = parts[2].toDoubleOrNull() ?: 0.40
                                    padDiamMm = parts[3].toDoubleOrNull() ?: 1.80
                                    drillDiamMm = parts[4].toDoubleOrNull() ?: 0.90
                                    includeSilk = parts[5].toBooleanStrictOrNull() ?: true
                                    includeMounting = parts[6].toBooleanStrictOrNull() ?: true
                                }
                            },
                            onDelete = { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 2. Fabrication Metrics Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
            border = BorderStroke(1.dp, labColors.logicHigh.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("pcb_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "BOARD DIMENSIONS (RS-274X + EXCELLON)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", pkg.boardWidthMm)} × ${String.format(Locale.US, "%.1f", pkg.boardHeightMm)} mm",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = labColors.logicHigh,
                            modifier = Modifier.testTag("pcb_board_size_text")
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val copyText = buildString {
                            appendLine("PCB Gerber Summary — ${pkg.projectName}")
                            appendLine("Board: ${String.format(Locale.US, "%.1f", pkg.boardWidthMm)} × ${String.format(Locale.US, "%.1f", pkg.boardHeightMm)} mm")
                            appendLine("Footprints: ${pkg.footprints.size} | Nets: ${pkg.nets.size} | Pads: ${pkg.pads.size} | Traces: ${pkg.traces.size}")
                            appendLine("Rules: Pitch ${gridPitchMm}mm | Trace ${traceWidthMm}mm | Pad ${padDiamMm}mm | Drill ${drillDiamMm}mm")
                        }.trim()
                        CopyIconButton(
                            textToCopy = copyText,
                            contentDescription = "Copy PCB Gerber summary",
                            testTag = "copy_pcb_result_btn"
                        )
                        Icon(
                            Icons.Default.DeveloperBoard,
                            contentDescription = null,
                            tint = labColors.logicHigh,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PcbMetricTile("Footprints", pkg.footprints.size.toString(), Modifier.weight(1f))
                    PcbMetricTile("Nets", pkg.nets.size.toString(), Modifier.weight(1f))
                    PcbMetricTile("Pads", pkg.pads.size.toString(), Modifier.weight(1f))
                    PcbMetricTile("Traces", pkg.traces.size.toString(), Modifier.weight(1f))
                }
            }
        }

        // 3. Interactive 2D Gerber Layer Stackup Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2D Gerber Fabrication Preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${pkg.pads.size + pkg.mountingHolesMm.size} drill hits",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = showTopCu, onClick = { showTopCu = !showTopCu }, label = { Text("F.Cu", maxLines = 1) })
                    FilterChip(selected = showBotCu, onClick = { showBotCu = !showBotCu }, label = { Text("B.Cu", maxLines = 1) })
                    FilterChip(selected = showSilk, onClick = { showSilk = !showSilk }, label = { Text("F.Silk", maxLines = 1) })
                    FilterChip(selected = showDrill, onClick = { showDrill = !showDrill }, label = { Text("Drill", maxLines = 1) })
                }

                PcbBoardPreviewCanvas(
                    pkg = pkg,
                    showTopCu = showTopCu,
                    showBotCu = showBotCu,
                    showSilk = showSilk,
                    showDrill = showDrill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .testTag("pcb_preview_canvas")
                )
            }
        }

        // 4. Fabrication Design Rules & Export Bundle Buttons
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Board Rules & Fabrication Export", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(2.54 to "2.54mm Pitch", 5.08 to "5.08mm Pitch").forEach { (p, lbl) ->
                        FilterChip(
                            selected = kotlin.math.abs(gridPitchMm - p) < 0.05,
                            onClick = { gridPitchMm = p },
                            label = { Text(lbl, maxLines = 1) }
                        )
                    }
                    listOf(0.25 to "0.25mm Trace", 0.40 to "0.40mm Trace", 0.80 to "0.80mm Trace").forEach { (w, lbl) ->
                        FilterChip(
                            selected = kotlin.math.abs(traceWidthMm - w) < 0.02,
                            onClick = { traceWidthMm = w },
                            label = { Text(lbl, maxLines = 1) }
                        )
                    }
                    FilterChip(
                        selected = includeMounting,
                        onClick = { includeMounting = !includeMounting },
                        label = { Text("M3 Mount Holes", maxLines = 1) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            shareFile(
                                filename = "${safeBase}_gerbers_netlists.zip",
                                mime = "application/zip",
                                bytes = PcbGerberEngine.bundleZipBytes(pkg)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pcb_export_zip_btn")
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Fab .ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { saveZipLauncher.launch("${safeBase}_gerbers_netlists.zip") },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pcb_save_zip_btn")
                    ) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save .ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = labColors.logicHigh,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
        }

        // 5. Gerber, Netlist & Footprints Inspector
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PcbInspectorTab.entries.forEachIndexed { idx, tab ->
                        SegmentedButton(
                            selected = activeTab == tab,
                            onClick = { activeTabName = tab.name },
                            shape = SegmentedButtonDefaults.itemShape(idx, PcbInspectorTab.entries.size),
                            modifier = Modifier.testTag("pcb_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                when (activeTab) {
                    PcbInspectorTab.GERBER -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GerberLayer.entries.forEach { layer ->
                                FilterChip(
                                    selected = selectedGerber == layer,
                                    onClick = { selectedGerberName = layer.name },
                                    label = { Text("${layer.shortName} (.${layer.extension})", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("pcb_layer_${layer.name.lowercase()}")
                                )
                            }
                        }
                        PcbCodeOutputBox(
                            filename = "${safeBase}_${selectedGerber.shortName}.${selectedGerber.extension}",
                            content = activeCodeText,
                            onCopy = {
                                clipboard.setText(AnnotatedString(activeCodeText))
                                statusMessage = "Copied ${selectedGerber.shortName} Gerber to clipboard"
                            },
                            onSave = {
                                saveSingleFileLauncher.launch("${safeBase}_${selectedGerber.shortName}.${selectedGerber.extension}")
                            },
                            onShare = {
                                shareFile(
                                    filename = "${safeBase}_${selectedGerber.shortName}.${selectedGerber.extension}",
                                    mime = "text/plain",
                                    bytes = activeCodeText.toByteArray(Charsets.UTF_8)
                                )
                            }
                        )
                    }

                    PcbInspectorTab.NETLIST -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NetlistFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = selectedNetlist == fmt,
                                    onClick = { selectedNetlistName = fmt.name },
                                    label = { Text(fmt.title, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("pcb_netfmt_${fmt.name.lowercase()}")
                                )
                            }
                        }
                        PcbCodeOutputBox(
                            filename = "${safeBase}.${selectedNetlist.extension}",
                            content = activeCodeText,
                            onCopy = {
                                clipboard.setText(AnnotatedString(activeCodeText))
                                statusMessage = "Copied ${selectedNetlist.title} to clipboard"
                            },
                            onSave = {
                                saveSingleFileLauncher.launch("${safeBase}.${selectedNetlist.extension}")
                            },
                            onShare = {
                                shareFile(
                                    filename = "${safeBase}.${selectedNetlist.extension}",
                                    mime = selectedNetlist.mimeType,
                                    bytes = activeCodeText.toByteArray(Charsets.UTF_8)
                                )
                            }
                        )
                    }

                    PcbInspectorTab.FOOTPRINTS -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().testTag("pcb_bom_nets_panel"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Footprints (${pkg.footprints.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            pkg.footprints.forEach { fp ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(8.dp)) {
                                        Text(
                                            "${fp.refDes} • ${fp.valueText} (${fp.pinCount}p)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                        Text(
                                            fp.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            HorizontalDivider()
                            Text("Electrical Nets (${pkg.nets.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            pkg.nets.forEach { net ->
                                Text(
                                    "${net.netName}: ${net.nodes.joinToString(", ") { "${it.first}.${it.second}" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save PCB Gerber Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val clean = saveName.trim().ifBlank { "${pkg.projectName} PCB" }
                val summary = "${String.format(Locale.US, "%.0f", pkg.boardWidthMm)}×${String.format(Locale.US, "%.0f", pkg.boardHeightMm)}mm • ${traceWidthMm}mm trace"
                val data = "$sourceMode|$gridPitchMm|$traceWidthMm|$padDiamMm|$drillDiamMm|$includeSilk|$includeMounting"
                onSavePreset(PCB_GERBER_LAB_KEY, clean, summary, data)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun PcbCodeOutputBox(
    filename: String,
    content: String,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = filename,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onCopy, modifier = Modifier.minimumInteractiveComponentSize().testTag("pcb_copy_code_btn")) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy code")
                }
                IconButton(onClick = onSave, modifier = Modifier.minimumInteractiveComponentSize().testTag("pcb_save_file_btn")) {
                    Icon(Icons.Default.SaveAlt, contentDescription = "Save file")
                }
                IconButton(onClick = onShare, modifier = Modifier.minimumInteractiveComponentSize().testTag("pcb_share_file_btn")) {
                    Icon(Icons.Default.Share, contentDescription = "Share file")
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            val previewLines = remember(content) {
                content.lineSequence().take(48).joinToString("\n")
            }
            Text(
                text = previewLines,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
                    .testTag("pcb_code_preview")
            )
        }
    }
}

@Composable
private fun PcbMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PcbBoardPreviewCanvas(
    pkg: PcbFabricationPackage,
    showTopCu: Boolean,
    showBotCu: Boolean,
    showSilk: Boolean,
    showDrill: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .background(Color(0xFF0A1412), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        val pad = 12f
        val availW = (size.width - pad * 2).coerceAtLeast(20f)
        val availH = (size.height - pad * 2).coerceAtLeast(20f)
        val scale = minOf(availW / pkg.boardWidthMm.toFloat(), availH / pkg.boardHeightMm.toFloat())
        val boardW = pkg.boardWidthMm.toFloat() * scale
        val boardH = pkg.boardHeightMm.toFloat() * scale
        val ox = (size.width - boardW) / 2f
        val oy = (size.height - boardH) / 2f

        fun sx(xMm: Double): Float = ox + xMm.toFloat() * scale
        fun sy(yMm: Double): Float = oy + boardH - yMm.toFloat() * scale // Cartesian Y-up

        // PCB Solder Mask Substrate
        drawRect(
            color = Color(0xFF0C3B2B),
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH)
        )
        // Edge.Cuts Yellow Outline
        drawRect(
            color = Color(0xFFFACC15),
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            style = Stroke(width = 2.4f)
        )

        // Bottom Copper Traces (Blue)
        if (showBotCu) {
            pkg.traces.filter { it.layer == GerberLayer.B_CU && it.pointsMm.size >= 2 }.forEach { tr ->
                val p = Path()
                tr.pointsMm.forEachIndexed { idx, (xm, ym) ->
                    val px = sx(xm)
                    val py = sy(ym)
                    if (idx == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                drawPath(
                    path = p,
                    color = Color(0xFF38BDF8),
                    style = Stroke(width = (tr.widthMm.toFloat() * scale).coerceAtLeast(2.2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        // Top Copper Traces (Red-Copper)
        if (showTopCu) {
            pkg.traces.filter { it.layer == GerberLayer.F_CU && it.pointsMm.size >= 2 }.forEach { tr ->
                val p = Path()
                tr.pointsMm.forEachIndexed { idx, (xm, ym) ->
                    val px = sx(xm)
                    val py = sy(ym)
                    if (idx == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                drawPath(
                    path = p,
                    color = Color(0xFFF97316),
                    style = Stroke(width = (tr.widthMm.toFloat() * scale).coerceAtLeast(2.5f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        // Silkscreen Component Courtyards & RefDes
        if (showSilk) {
            pkg.footprints.forEach { fp ->
                val x1 = sx(fp.centerXMm - fp.widthMm / 2.0)
                val y1 = sy(fp.centerYMm + fp.heightMm / 2.0)
                val wPx = fp.widthMm.toFloat() * scale
                val hPx = fp.heightMm.toFloat() * scale
                drawRect(
                    color = Color.White.copy(alpha = 0.72f),
                    topLeft = Offset(x1, y1),
                    size = Size(wPx, hPx),
                    style = Stroke(width = 1.3f)
                )
                val layout = textMeasurer.measure(
                    fp.refDes,
                    TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily),
                    maxLines = 1
                )
                drawText(layout, topLeft = Offset(sx(fp.centerXMm) - layout.size.width / 2f, (y1 - layout.size.height - 2f).coerceAtLeast(oy + 2f)))
            }
        }

        // Through-hole ENIG Gold Pads + Pin-1 Square + Drill Holes
        pkg.pads.forEach { pad ->
            val cx = sx(pad.xMm)
            val cy = sy(pad.yMm)
            val rPad = (pad.diameterMm.toFloat() * scale / 2f).coerceAtLeast(4f)
            if (showTopCu || showBotCu) {
                if (pad.isPinOne) {
                    drawRect(
                        color = Color(0xFFEAB308),
                        topLeft = Offset(cx - rPad, cy - rPad),
                        size = Size(rPad * 2f, rPad * 2f)
                    )
                } else {
                    drawCircle(
                        color = Color(0xFFEAB308),
                        radius = rPad,
                        center = Offset(cx, cy)
                    )
                }
            }
            if (showDrill) {
                val rDrill = (pad.drillMm.toFloat() * scale / 2f).coerceAtLeast(1.8f)
                drawCircle(
                    color = Color(0xFF0A1412),
                    radius = rDrill,
                    center = Offset(cx, cy)
                )
            }
        }

        // Corner Mounting Holes
        if (showDrill) {
            pkg.mountingHolesMm.forEach { (mx, my) ->
                val cx = sx(mx)
                val cy = sy(my)
                val rOuter = (2.4f * scale).coerceAtLeast(5.5f)
                val rInner = (1.6f * scale).coerceAtLeast(3.5f)
                drawCircle(color = Color(0xFFEAB308), radius = rOuter, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF0A1412), radius = rInner, center = Offset(cx, cy))
            }
        }
    }
}
