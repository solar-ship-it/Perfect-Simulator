package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.ResistorBandColor
import com.example.domain.calculators.ResistorCalcTab
import com.example.domain.calculators.ResistorCodeEngine
import com.example.domain.calculators.ResistorDecodedResult
import com.example.domain.calculators.ResistorPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

private const val RESISTOR_CODE_LAB_KEY = "resistor_code_lab"

@Composable
fun ResistorCodePane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == RESISTOR_CODE_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("4b_4k7_5pct") }
    var tabName by rememberSaveable { mutableStateOf(ResistorCalcTab.BAND_4.name) }

    var band1Name by rememberSaveable { mutableStateOf(ResistorBandColor.YELLOW.name) }
    var band2Name by rememberSaveable { mutableStateOf(ResistorBandColor.VIOLET.name) }
    var band3Name by rememberSaveable { mutableStateOf(ResistorBandColor.BLACK.name) }
    var multName by rememberSaveable { mutableStateOf(ResistorBandColor.RED.name) }
    var tolName by rememberSaveable { mutableStateOf(ResistorBandColor.GOLD.name) }
    var activeSlotIndex by rememberSaveable { mutableIntStateOf(0) }

    var smdText by rememberSaveable { mutableStateOf("472") }
    var valueLookupText by rememberSaveable { mutableStateOf("4.7k") }

    val activeTab = ResistorCalcTab.entries.firstOrNull { it.name == tabName } ?: ResistorCalcTab.BAND_4
    val b1 = ResistorBandColor.valueOf(band1Name)
    val b2 = ResistorBandColor.valueOf(band2Name)
    val b3 = ResistorBandColor.valueOf(band3Name)
    val mult = ResistorBandColor.valueOf(multName)
    val tol = ResistorBandColor.valueOf(tolName)

    fun applyPreset(preset: ResistorPreset) {
        selectedPresetId = preset.id
        tabName = preset.tab.name
        smdText = preset.smdMarking
        activeSlotIndex = 0
        if (preset.bands.size == 4) {
            band1Name = preset.bands[0].name
            band2Name = preset.bands[1].name
            multName = preset.bands[2].name
            tolName = preset.bands[3].name
        } else if (preset.bands.size == 5) {
            band1Name = preset.bands[0].name
            band2Name = preset.bands[1].name
            band3Name = preset.bands[2].name
            multName = preset.bands[3].name
            tolName = preset.bands[4].name
        }
    }

    val decoded: ResistorDecodedResult? = remember(activeTab, b1, b2, b3, mult, tol, smdText) {
        when (activeTab) {
            ResistorCalcTab.BAND_4 -> ResistorCodeEngine.decode4Band(b1, b2, mult, tol)
            ResistorCalcTab.BAND_5 -> ResistorCodeEngine.decode5Band(b1, b2, b3, mult, tol)
            ResistorCalcTab.SMD -> ResistorCodeEngine.decodeSmdMarking(smdText)
        }
    }

    val smdSuggestions = remember(decoded) {
        decoded?.let { ResistorCodeEngine.encodeSmdFromOhms(it.ohms) }
    }

    val accentColor = if (decoded != null) labColors.voltagePositive else MaterialTheme.colorScheme.error

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("resistor_code_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Presets Strip
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Common Resistor Presets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = decoded?.let { "${ResistorCodeEngine.formatOhms(it.ohms)} (${activeTab.label})" } ?: "SMD $smdText"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("res_save_preset_btn")
                ) {
                    Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = "Save custom resistor preset",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ResistorCodeEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("res_preset_${preset.id}")
                    )
                }
            }
            if (customPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customPresets.forEach { preset ->
                        SavedPresetChipRow(
                            preset = preset,
                            onApply = {
                                val parts = preset.data.split('|')
                                if (parts.size >= 7) {
                                    selectedPresetId = preset.id
                                    tabName = parts[0]
                                    band1Name = parts[1]
                                    band2Name = parts[2]
                                    band3Name = parts[3]
                                    multName = parts[4]
                                    tolName = parts[5]
                                    smdText = parts[6]
                                    activeSlotIndex = 0
                                }
                            },
                            onDelete = { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 2. Mode Switcher Tabs
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ResistorCalcTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = {
                        tabName = tab.name
                        if (tab == ResistorCalcTab.BAND_4 && activeSlotIndex > 3) activeSlotIndex = 0
                    },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("res_tab_${tab.name.lowercase()}")
                )
            }
        }

        // 3. Hero Decoded Value Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = accentColor.copy(alpha = 0.11f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("res_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = decoded?.eiaOrCodeType?.uppercase(Locale.US) ?: "INVALID SMD CODE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (decoded != null) {
                                val tolLabel = if (decoded.tolerancePct > 0.0) " ±${trimZero(decoded.tolerancePct)}%" else ""
                                "${ResistorCodeEngine.formatOhms(decoded.ohms)}$tolLabel"
                            } else {
                                "Unrecognized code \"$smdText\""
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.testTag("res_primary_result_text")
                        )
                    }
                    if (decoded != null) {
                        val tolLabel = if (decoded.tolerancePct > 0.0) " ±${trimZero(decoded.tolerancePct)}%" else ""
                        CopyIconButton(
                            textToCopy = "${ResistorCodeEngine.formatOhms(decoded.ohms)}$tolLabel (${decoded.eiaOrCodeType}, Range ${ResistorCodeEngine.formatOhms(decoded.minOhms)}–${ResistorCodeEngine.formatOhms(decoded.maxOhms)})",
                            contentDescription = "Copy resistor decoded summary",
                            testTag = "copy_res_result_btn"
                        )
                    }
                }
                if (decoded != null) {
                    Text(
                        text = "${decoded.standardNote}  •  Range: ${ResistorCodeEngine.formatOhms(decoded.minOhms)} – ${ResistorCodeEngine.formatOhms(decoded.maxOhms)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (smdSuggestions != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val eiaTxt = smdSuggestions.eia96Code ?: "N/A"
                        Text(
                            text = "SMD Equivalents: 3-Digit [${smdSuggestions.code3Digit}]  •  4-Digit [${smdSuggestions.code4Digit}]  •  EIA-96 [$eiaTxt]",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 4. Visual Resistor Body / SMD Package Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (activeTab == ResistorCalcTab.SMD) "SMD Chip Marking Preview" else "Axial Resistor Color Body",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val bandsForPreview = when (activeTab) {
                    ResistorCalcTab.BAND_4 -> listOf(b1, b2, mult, tol)
                    ResistorCalcTab.BAND_5 -> listOf(b1, b2, b3, mult, tol)
                    ResistorCalcTab.SMD -> emptyList()
                }
                ResistorVisualCanvas(
                    tab = activeTab,
                    bands = bandsForPreview,
                    smdCode = smdText.trim().uppercase(Locale.US),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .testTag("res_visual_canvas")
                )
            }
        }

        // 5. Mode-specific Interactive Controls
        if (activeTab == ResistorCalcTab.BAND_4 || activeTab == ResistorCalcTab.BAND_5) {
            val slotLabels = if (activeTab == ResistorCalcTab.BAND_4) {
                listOf("Band 1", "Band 2", "Multiplier", "Tolerance")
            } else {
                listOf("Band 1", "Band 2", "Band 3", "Multiplier", "Tolerance")
            }
            val currentSlotColors = if (activeTab == ResistorCalcTab.BAND_4) {
                listOf(b1, b2, mult, tol)
            } else {
                listOf(b1, b2, b3, mult, tol)
            }
            val safeSlot = activeSlotIndex.coerceIn(0, slotLabels.lastIndex)

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.ColorLens, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Select Band & Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    // Band Slot Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        slotLabels.forEachIndexed { idx, label ->
                            val bandColor = currentSlotColors[idx]
                            FilterChip(
                                selected = safeSlot == idx,
                                onClick = { activeSlotIndex = idx },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(bandColor.argbHex))
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                                    )
                                },
                                label = { Text("$label: ${bandColor.shortCode}", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("res_slot_$idx")
                            )
                        }
                    }

                    // Eligible Colors for the Active Slot
                    val isMultSlot = (activeTab == ResistorCalcTab.BAND_4 && safeSlot == 2) || (activeTab == ResistorCalcTab.BAND_5 && safeSlot == 3)
                    val isTolSlot = (activeTab == ResistorCalcTab.BAND_4 && safeSlot == 3) || (activeTab == ResistorCalcTab.BAND_5 && safeSlot == 4)
                    val choices = when {
                        safeSlot == 0 -> ResistorBandColor.firstDigitOptions
                        isMultSlot -> ResistorBandColor.multiplierOptions
                        isTolSlot -> ResistorBandColor.toleranceOptions
                        else -> ResistorBandColor.digitOptions
                    }
                    val currentChoice = currentSlotColors[safeSlot]

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        choices.chunked(3).forEach { rowColors ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowColors.forEach { swatch ->
                                    val isSelected = swatch == currentChoice
                                    val roleSub = when {
                                        isMultSlot -> formatMultiplierShort(swatch.multiplier ?: 1.0)
                                        isTolSlot -> "±${trimZero(swatch.tolerancePct ?: 5.0)}%"
                                        else -> "${swatch.digit ?: 0}"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(swatch.argbHex),
                                        border = BorderStroke(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                when {
                                                    safeSlot == 0 -> band1Name = swatch.name
                                                    safeSlot == 1 -> band2Name = swatch.name
                                                    activeTab == ResistorCalcTab.BAND_5 && safeSlot == 2 -> band3Name = swatch.name
                                                    isMultSlot -> multName = swatch.name
                                                    isTolSlot -> tolName = swatch.name
                                                }
                                            }
                                            .testTag("res_swatch_${swatch.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val textColor = if (swatch.needsDarkText) Color(0xFF111827) else Color.White
                                            Text(
                                                text = swatch.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = textColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = roleSub,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = textColor.copy(alpha = 0.9f)
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowColors.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Reverse Lookup: Ohms -> Color Bands
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = valueLookupText,
                            onValueChange = { valueLookupText = it },
                            label = { Text("Value → Bands (e.g. 4.7k, 330, 1M)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("res_value_encode_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val parsed = ResistorCodeEngine.parseResistanceInput(valueLookupText) ?: return@FilledTonalButton
                                if (activeTab == ResistorCalcTab.BAND_4) {
                                    val encoded = ResistorCodeEngine.encodeTo4Band(parsed, tol)
                                    band1Name = encoded[0].name
                                    band2Name = encoded[1].name
                                    multName = encoded[2].name
                                } else {
                                    val encoded = ResistorCodeEngine.encodeTo5Band(parsed, tol)
                                    band1Name = encoded[0].name
                                    band2Name = encoded[1].name
                                    band3Name = encoded[2].name
                                    multName = encoded[3].name
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("res_value_encode_btn")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Encode")
                        }
                    }
                }
            }
        } else {
            // SMD Decoder & Reverse Encoder Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("SMD Marking Decoder & Encoder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = smdText,
                        onValueChange = { if (it.length <= 6) smdText = it },
                        label = { Text("SMD Marking Code (3-digit, 4-digit, R, or EIA-96)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("res_smd_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("472", "103", "1002", "01C", "68X", "4R7", "R22", "000").forEach { sample ->
                            FilterChip(
                                selected = smdText.trim().equals(sample, ignoreCase = true),
                                onClick = { smdText = sample },
                                label = { Text(sample, fontFamily = JetBrainsMonoFontFamily, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("res_smd_chip_${sample.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = valueLookupText,
                            onValueChange = { valueLookupText = it },
                            label = { Text("Value → SMD (e.g. 10k, 49.9)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("res_smd_encode_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val parsed = ResistorCodeEngine.parseResistanceInput(valueLookupText) ?: return@FilledTonalButton
                                val sug = ResistorCodeEngine.encodeSmdFromOhms(parsed)
                                smdText = sug.eia96Code ?: sug.code4Digit
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("res_smd_encode_btn")
                        ) {
                            Text("To SMD")
                        }
                    }

                    Text(
                        "Packages: 0402 (0.063W, 50V) • 0603 (0.10W, 75V) • 0805 (0.125W, 150V) • 1206 (0.25W, 200V)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Resistor Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { decoded?.let { ResistorCodeEngine.formatOhms(it.ohms) } ?: "Resistor" }
                val summary = if (decoded != null) "${ResistorCodeEngine.formatOhms(decoded.ohms)} • ${activeTab.label}" else smdText
                onSavePreset(
                    RESISTOR_CODE_LAB_KEY,
                    label,
                    summary,
                    "$tabName|$band1Name|$band2Name|$band3Name|$multName|$tolName|$smdText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun ResistorVisualCanvas(
    tab: ResistorCalcTab,
    bands: List<ResistorBandColor>,
    smdCode: String,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val leadColor = Color(0xFFB4BCC8)
    val bodyColor = if (tab == ResistorCalcTab.BAND_5) Color(0xFF4C8BB5) else Color(0xFFE3BA7E)
    val bodyStroke = if (tab == ResistorCalcTab.BAND_5) Color(0xFF2B597A) else Color(0xFFB88A4E)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.5f

        if (tab == ResistorCalcTab.SMD) {
            val chipW = (w * 0.58f).coerceIn(130.dp.toPx(), 240.dp.toPx())
            val chipH = h * 0.66f
            val left = (w - chipW) * 0.5f
            val top = cy - chipH * 0.5f
            val termW = chipW * 0.16f

            // Solder pads / silver terminations
            drawRoundRect(
                color = leadColor,
                topLeft = Offset(left, top),
                size = Size(chipW, chipH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            // Matte black ceramic core
            drawRect(
                color = Color(0xFF1D2025),
                topLeft = Offset(left + termW, top),
                size = Size(chipW - termW * 2f, chipH)
            )
            drawRoundRect(
                color = Color(0xFF4B5563),
                topLeft = Offset(left, top),
                size = Size(chipW, chipH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = Stroke(1.5.dp.toPx())
            )

            val label = smdCode.ifBlank { "---" }
            val textLayout = textMeasurer.measure(
                text = label,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 24.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(
                textLayout,
                topLeft = Offset(w * 0.5f - textLayout.size.width * 0.5f, cy - textLayout.size.height * 0.5f)
            )
        } else {
            val bodyW = (w * 0.66f).coerceIn(140.dp.toPx(), 300.dp.toPx())
            val bodyH = h * 0.54f
            val bodyLeft = (w - bodyW) * 0.5f
            val bodyTop = cy - bodyH * 0.5f

            // Metallic leads
            drawLine(leadColor, Offset(w * 0.06f, cy), Offset(bodyLeft, cy), strokeWidth = 5.dp.toPx())
            drawLine(leadColor, Offset(bodyLeft + bodyW, cy), Offset(w * 0.94f, cy), strokeWidth = 5.dp.toPx())

            // Axial ceramic body
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            )
            drawRoundRect(
                color = bodyStroke,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(1.6.dp.toPx())
            )

            val bandW = if (bands.size == 5) bodyW * 0.075f else bodyW * 0.088f
            val fractions = if (bands.size == 5) {
                listOf(0.18f, 0.32f, 0.46f, 0.60f, 0.82f)
            } else {
                listOf(0.20f, 0.36f, 0.52f, 0.80f)
            }

            bands.forEachIndexed { idx, color ->
                val x = bodyLeft + bodyW * fractions[idx] - bandW * 0.5f
                drawRect(
                    color = Color(color.argbHex),
                    topLeft = Offset(x, bodyTop + 1.5.dp.toPx()),
                    size = Size(bandW, bodyH - 3.dp.toPx())
                )
            }
        }
    }
}

private fun formatMultiplierShort(m: Double): String = when {
    m >= 1_000_000_000.0 -> "×1G"
    m >= 1_000_000.0 -> "×${(m / 1_000_000.0).toInt()}M"
    m >= 1_000.0 -> "×${(m / 1_000.0).toInt()}k"
    m >= 1.0 -> "×${m.toInt()}"
    else -> "×$m"
}

private fun trimZero(v: Double): String =
    String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
