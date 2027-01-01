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
import com.example.data.storage.SingleLineDiagramPdfExporter
import com.example.data.storage.SldProjectMeta
import com.example.domain.calculators.SubstationProtectionEngine
import com.example.domain.calculators.SubstationProtectionInput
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
            initialPrefill["kva"]?.let { kvaText = it }
            initialPrefill["solarKwp"]?.let { solarKwpText = it }
            initialPrefill["htKv"]?.let { htKvText = it }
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
                    val meta = SldProjectMeta(
                        projectName = "${kvaText}kVA Substation & ${solarKwpText}kWp Solar",
                        transformerKva = kvaText.toDoubleOrNull() ?: 1000.0,
                        solarKwp = solarKwpText.toDoubleOrNull() ?: 500.0,
                        primaryKv = htKvText.toDoubleOrNull() ?: 11.0,
                        secondaryV = ltVText.toDoubleOrNull() ?: 415.0,
                        acbRatingA = result.ltAcbRatingA,
                        vcbRatingA = 630,
                        drawingNo = "SLD-SUB-${kvaText}"
                    )
                    val res = SingleLineDiagramPdfExporter.shareSldPdf(context, meta)
                    statusText = res.fold(
                        onSuccess = { "CAD SLD PDF exported: ${it.name}" },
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
        if (statusText.isNotBlank()) {
            Text(statusText, style = MaterialTheme.typography.labelSmall, color = cs.primary)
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
                        onHandoffToLab("solar_boq_lab", mapOf("arrayKw" to solarKwpText))
                    },
                    modifier = Modifier.weight(1f).testTag("sub_handoff_boq_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Handoff to BOQ", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onHandoffToLab("dc_combiner_spd_lab", emptyMap())
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("DC Combiner Lab", maxLines = 1)
                }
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
